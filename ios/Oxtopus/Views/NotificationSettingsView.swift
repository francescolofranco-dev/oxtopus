import OxtopusCore
import SwiftUI
import UIKit
import UserNotifications

private enum NotificationChannel: String, CaseIterable {
    case push = "Push"
    case email = "Email"
}

struct NotificationSettingsView: View {
    @Environment(\.oxtopusColors) private var c
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var scenePhase

    let preferences: UserPreferences
    let onBack: () -> Void
    let onTogglePushNotifications: (Bool) -> Void
    let onToggleEmailNotifications: (Bool) -> Void
    let onTogglePushNotificationEvent: (NotificationEventType, Bool) -> Void
    let onToggleEmailNotificationEvent: (NotificationEventType, Bool) -> Void

    @State private var selectedChannel: NotificationChannel = .push
    @State private var showNotificationsDeniedAlert = false
    @State private var pendingEnableFromSystemSettings = false

    var body: some View {
        let totalEvents = NotificationEventType.allCases.count
        let trimmedEmail = preferences.userEmail.trimmingCharacters(in: .whitespacesAndNewlines)
        let isPushTab = selectedChannel == .push
        let channelMasterEnabled = isPushTab ? preferences.pushNotificationsEnabled : preferences.emailNotificationsEnabled
        let activePrefs = isPushTab ? preferences.pushNotificationPreferences : preferences.emailNotificationPreferences
        let pushChipLabel = preferences.pushNotificationsEnabled
            ? "Push · \(preferences.pushNotificationPreferences.enabledCount)/\(totalEvents)"
            : "Push · Off"
        let emailChipLabel = preferences.emailNotificationsEnabled
            ? "Email · \(preferences.emailNotificationPreferences.enabledCount)/\(totalEvents)"
            : "Email · Off"

        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 12) {
                    Button(action: onBack) {
                        ZStack {
                            Circle().fill(c.card)
                            Circle().stroke(c.line, lineWidth: 1)
                            Image(systemName: "arrow.left")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundStyle(c.ink)
                        }
                        .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Back")

                    VStack(alignment: .leading, spacing: 2) {
                        Text("Notifications")
                            .font(.system(size: 21, weight: .bold))
                            .foregroundStyle(c.ink)
                            .lineLimit(1)
                        Text("Choose how and when Oxtopus alerts you")
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)
                            .lineLimit(1)
                    }

                    Spacer()
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 12)

                VStack(alignment: .leading, spacing: 0) {
                    SectionHeader(title: "Channels")

                    CardListContainer {
                        HStack(spacing: 12) {
                            settingsIconBadge(systemName: "bell.fill", colorTheme: .coral)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Push notifications")
                                    .font(.system(size: 14, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text(preferences.pushNotificationsEnabled
                                    ? "\(preferences.pushNotificationPreferences.enabledCount) of \(totalEvents) alerts enabled"
                                    : "Real-time alerts on this device")
                                    .font(.system(size: 12))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                            Toggle("", isOn: Binding(
                                get: { preferences.pushNotificationsEnabled },
                                set: { handlePushMasterToggle($0) }
                            ))
                            .labelsHidden()
                            .tint(c.primary)
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)

                        Divider().overlay(c.line)

                        HStack(spacing: 12) {
                            settingsIconBadge(systemName: "envelope.fill", colorTheme: .sky)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Email alerts")
                                    .font(.system(size: 14, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text(trimmedEmail.isEmpty
                                    ? "Add an optional email in Profile to receive email alerts"
                                    : (preferences.emailNotificationsEnabled
                                        ? "\(preferences.emailNotificationPreferences.enabledCount) of \(totalEvents) alerts enabled · \(trimmedEmail)"
                                        : "Email alerts paused for \(trimmedEmail)"))
                                    .font(.system(size: 12))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                            Toggle("", isOn: Binding(
                                get: { preferences.emailNotificationsEnabled },
                                set: { onToggleEmailNotifications($0) }
                            ))
                            .labelsHidden()
                            .tint(c.primary)
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                    }

                    SectionHeader(title: "Alert types")

                    CardListContainer {
                        HStack(spacing: 8) {
                            channelChip(label: pushChipLabel, selected: isPushTab) {
                                selectedChannel = .push
                            }
                            channelChip(label: emailChipLabel, selected: !isPushTab) {
                                selectedChannel = .email
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 12)

                        ForEach(NotificationEventType.allCases) { event in
                            Divider().overlay(c.line)
                            HStack(spacing: 12) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(event.label)
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundStyle(c.ink)
                                    Text(event.description)
                                        .font(.system(size: 12))
                                        .foregroundStyle(c.muted)
                                }
                                .opacity(channelMasterEnabled ? 1.0 : 0.5)
                                Spacer()
                                Toggle("", isOn: Binding(
                                    get: { activePrefs.isEnabled(event) },
                                    set: { enabled in
                                        if isPushTab {
                                            onTogglePushNotificationEvent(event, enabled)
                                        } else {
                                            onToggleEmailNotificationEvent(event, enabled)
                                        }
                                    }
                                ))
                                .labelsHidden()
                                .tint(c.primary)
                                .disabled(!channelMasterEnabled)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                        }
                    }
                }
                .padding(.horizontal, 22)
                .padding(.bottom, 30)
            }
        }
        .background(c.bg.ignoresSafeArea())
        .alert("Notifications Disabled", isPresented: $showNotificationsDeniedAlert) {
            Button("Open Settings") {
                if let url = URL(string: UIApplication.openNotificationSettingsURLString)
                    ?? URL(string: UIApplication.openSettingsURLString) {
                    openURL(url)
                }
            }
            Button("Cancel", role: .cancel) {
                pendingEnableFromSystemSettings = false
            }
        } message: {
            Text("Push notifications are turned off for Oxtopus in iOS Settings. Enable them there to receive real-time trip alerts.")
        }
        .task {
            await syncNotificationPermissionStatus()
        }
        .onChange(of: scenePhase) { _, newPhase in
            if newPhase == .active {
                Task {
                    await syncNotificationPermissionStatus()
                }
            }
        }
    }

    private func settingsIconBadge(systemName: String, colorTheme: GroupThemeColor) -> some View {
        let colors = c.tileColors(for: colorTheme)
        return ZStack {
            RoundedRectangle(cornerRadius: 11, style: .continuous)
                .fill(colors.bg)
            Image(systemName: systemName)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(colors.fg)
        }
        .frame(width: 36, height: 36)
    }

    private func channelChip(label: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.system(size: 13, weight: .bold))
                .foregroundStyle(selected ? c.primary : c.muted)
                .lineLimit(1)
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(selected ? c.mint : c.bg)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .stroke(selected ? c.primary : c.line, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }

    private func handlePushMasterToggle(_ enabled: Bool) {
        if enabled {
            Task {
                let center = UNUserNotificationCenter.current()
                let settings = await center.notificationSettings()
                switch settings.authorizationStatus {
                case .notDetermined:
                    let granted = (try? await center.requestAuthorization(options: [.alert, .badge, .sound])) ?? false
                    await MainActor.run {
                        if granted {
                            UIApplication.shared.registerForRemoteNotifications()
                        }
                        onTogglePushNotifications(granted)
                    }
                case .authorized, .provisional, .ephemeral:
                    await MainActor.run {
                        UIApplication.shared.registerForRemoteNotifications()
                        onTogglePushNotifications(true)
                    }
                case .denied:
                    await MainActor.run {
                        onTogglePushNotifications(false)
                        pendingEnableFromSystemSettings = true
                        showNotificationsDeniedAlert = true
                    }
                @unknown default:
                    let granted = (try? await center.requestAuthorization(options: [.alert, .badge, .sound])) ?? false
                    await MainActor.run {
                        if granted {
                            UIApplication.shared.registerForRemoteNotifications()
                        }
                        onTogglePushNotifications(granted)
                    }
                }
            }
        } else {
            pendingEnableFromSystemSettings = false
            onTogglePushNotifications(false)
        }
    }

    @MainActor
    private func syncNotificationPermissionStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        switch settings.authorizationStatus {
        case .denied:
            pendingEnableFromSystemSettings = false
            if preferences.pushNotificationsEnabled {
                onTogglePushNotifications(false)
            }
        case .authorized, .provisional, .ephemeral:
            if pendingEnableFromSystemSettings {
                pendingEnableFromSystemSettings = false
                UIApplication.shared.registerForRemoteNotifications()
                onTogglePushNotifications(true)
            } else if preferences.pushNotificationsEnabled {
                UIApplication.shared.registerForRemoteNotifications()
            }
        case .notDetermined:
            break
        @unknown default:
            break
        }
    }
}
