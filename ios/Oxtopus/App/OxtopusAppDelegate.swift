import Foundation
import os
import UIKit
import UserNotifications

#if canImport(FirebaseCore)
import FirebaseCore
#endif
#if canImport(FirebaseMessaging)
import FirebaseMessaging
#endif

extension Notification.Name {
    static let oxtopusDidReceiveFcmToken = Notification.Name("oxtopusDidReceiveFcmToken")
    static let oxtopusDidOpenTripNotification = Notification.Name("oxtopusDidOpenTripNotification")
}

@MainActor
final class OxtopusAppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {

    private static let logger = Logger(subsystem: "dev.lofrancolabs.oxtopus", category: "OxtopusPush")

    private(set) var latestFcmToken: String?
    private var pendingTripShareToken: String?

    func consumePendingTripShareToken() -> String? {
        defer { pendingTripShareToken = nil }
        return pendingTripShareToken
    }

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        #if canImport(FirebaseCore)
        if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil,
           FirebaseApp.app() == nil {
            FirebaseApp.configure()
        }
        #endif

        UNUserNotificationCenter.current().delegate = self

        #if canImport(FirebaseMessaging)
        if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            Messaging.messaging().delegate = self
        }
        #endif

        application.registerForRemoteNotifications()

        return true
    }

    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        Self.logger.info("Registered for APNs remote notifications (tokenBytes=\(deviceToken.count, privacy: .public))")
        #if canImport(FirebaseMessaging)
        if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            Messaging.messaging().setAPNSToken(deviceToken, type: .unknown)
            fetchAndBroadcastFcmToken(attempt: 1)
        }
        #endif
    }

    func application(
        _ application: UIApplication,
        didFailToRegisterForRemoteNotificationsWithError error: Error
    ) {
        Self.logger.error("Failed to register for APNs remote notifications: \(error.localizedDescription, privacy: .public)")
    }

    func application(
        _ application: UIApplication,
        didReceiveRemoteNotification userInfo: [AnyHashable: Any],
        fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void
    ) {
        #if canImport(FirebaseCore) && canImport(FirebaseMessaging)
        if FirebaseApp.app() != nil {
            Messaging.messaging().appDidReceiveMessage(userInfo)
        }
        #endif
        completionHandler(.newData)
    }

    private func fetchAndBroadcastFcmToken(attempt: Int) {
        #if canImport(FirebaseMessaging)
        Messaging.messaging().token { [weak self] token, error in
            if let token, !token.isEmpty {
                Task { @MainActor [weak self] in
                    self?.latestFcmToken = token
                    Self.logger.info("Fetched FCM token (attempt=\(attempt, privacy: .public))")
                    NotificationCenter.default.post(
                        name: .oxtopusDidReceiveFcmToken,
                        object: nil,
                        userInfo: ["token": token]
                    )
                }
                return
            }

            if let error {
                Self.logger.warning("Failed to fetch FCM token (attempt=\(attempt, privacy: .public)): \(error.localizedDescription, privacy: .public)")
            } else {
                Self.logger.warning("Fetched empty FCM token (attempt=\(attempt, privacy: .public))")
            }

            guard attempt < 3 else { return }
            Task { @MainActor [weak self] in
                try? await Task.sleep(for: .seconds(Double(attempt) * 2))
                self?.fetchAndBroadcastFcmToken(attempt: attempt + 1)
            }
        }
        #endif
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        #if canImport(FirebaseCore) && canImport(FirebaseMessaging)
        if FirebaseApp.app() != nil {
            Messaging.messaging().appDidReceiveMessage(notification.request.content.userInfo)
        }
        #endif
        let pushEnabled = (UserDefaults.standard.object(forKey: "oxtopus_push_notifications_enabled") as? Bool) ?? true
        return pushEnabled ? [.banner, .sound, .badge] : []
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let userInfo = response.notification.request.content.userInfo
        #if canImport(FirebaseCore) && canImport(FirebaseMessaging)
        if FirebaseApp.app() != nil {
            Messaging.messaging().appDidReceiveMessage(userInfo)
        }
        #endif
        if let shareToken = userInfo["shareToken"] as? String, !shareToken.isEmpty {
            await MainActor.run {
                self.pendingTripShareToken = shareToken
                NotificationCenter.default.post(
                    name: .oxtopusDidOpenTripNotification,
                    object: nil,
                    userInfo: ["shareToken": shareToken]
                )
            }
        }
    }
}

#if canImport(FirebaseMessaging)
extension OxtopusAppDelegate: MessagingDelegate {
    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard let token = fcmToken, !token.isEmpty else { return }
        Task { @MainActor [weak self] in
            self?.latestFcmToken = token
            Self.logger.info("MessagingDelegate received FCM registration token")
            NotificationCenter.default.post(
                name: .oxtopusDidReceiveFcmToken,
                object: nil,
                userInfo: ["token": token]
            )
        }
    }
}
#endif
