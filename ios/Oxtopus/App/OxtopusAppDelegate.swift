import Foundation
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

    private(set) var latestFcmToken: String?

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

        return true
    }

    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        #if canImport(FirebaseMessaging)
        if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            Messaging.messaging().apnsToken = deviceToken
            Messaging.messaging().token { [weak self] token, _ in
                guard let token, !token.isEmpty else { return }
                Task { @MainActor [weak self] in
                    self?.latestFcmToken = token
                    NotificationCenter.default.post(
                        name: .oxtopusDidReceiveFcmToken,
                        object: nil,
                        userInfo: ["token": token]
                    )
                }
            }
        }
        #endif
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .badge]
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let userInfo = response.notification.request.content.userInfo
        if let shareToken = userInfo["shareToken"] as? String, !shareToken.isEmpty {
            await MainActor.run {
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
            NotificationCenter.default.post(
                name: .oxtopusDidReceiveFcmToken,
                object: nil,
                userInfo: ["token": token]
            )
        }
    }
}
#endif
