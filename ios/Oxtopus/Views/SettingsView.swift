import OxtopusCore
import SwiftUI
import UIKit
import UserNotifications

struct SettingsView: View {
    @Environment(\.oxtopusColors) private var c
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var scenePhase
    let uiState: OxtopusUiState
    let hasReviewedApp: Bool
    let onRateApp: () -> Void
    let onOpenTipJar: () -> Void
    let onUpdateTheme: (ThemeMode) -> Void
    let onUpdateDefaultSplit: (SplitType) -> Void
    let onToggleSimplifyDebts: (Bool) -> Void
    let onTogglePushNotifications: (Bool) -> Void
    let onToggleEmailNotifications: (Bool) -> Void
    var onOpenProfile: (() -> Void)? = nil

    @State private var showThemeDialog = false
    @State private var showDefaultSplitDialog = false
    @State private var showNotificationsDeniedAlert = false
    @State private var pendingEnableFromSystemSettings = false

    private var appVersion: String {
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0"
    }

    var body: some View {
        let prefs = uiState.preferences

        VStack(alignment: .leading, spacing: 0) {
            ScreenHeader(
                eyebrow: "Preferences",
                title: "Settings",
                subtitle: "Personalize your trip defaults and preferences."
            )

            SectionHeader(title: "General")

            CardListContainer {
                preferenceRow(
                    icon: "circle.lefthalf.filled",
                    colorTheme: .lilac,
                    title: "Appearance",
                    subtitle: prefs.themeMode.label,
                    trailing: "Change"
                ) {
                    showThemeDialog = true
                }
                Divider().overlay(c.line)
                preferenceRow(
                    icon: "chart.pie.fill",
                    colorTheme: .mint,
                    title: "Default split",
                    subtitle: prefs.defaultSplitType.defaultSummary,
                    trailing: "Change"
                ) {
                    showDefaultSplitDialog = true
                }
                Divider().overlay(c.line)
                HStack(spacing: 12) {
                    settingsIconBadge(systemName: "arrow.triangle.branch", colorTheme: .sky)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Simplify trip debts (default)")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(c.ink)
                        Text("Enabled by default for newly created trips — can be overridden per trip")
                            .font(.system(size: 12))
                            .foregroundStyle(c.muted)
                    }
                    Spacer()
                    Toggle("", isOn: Binding(
                        get: { prefs.simplifyDebts },
                        set: { onToggleSimplifyDebts($0) }
                    ))
                    .labelsHidden()
                    .tint(c.primary)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }

            SectionHeader(title: "Notifications")

            let totalNotificationEvents = NotificationEventType.allCases.count

            CardListContainer {
                HStack(spacing: 12) {
                    settingsIconBadge(systemName: "bell.fill", colorTheme: .coral)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Push notifications")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(c.ink)
                        Text(prefs.pushNotificationsEnabled
                            ? "\(prefs.pushNotificationPreferences.enabledCount) of \(totalNotificationEvents) alerts enabled"
                            : "Real-time alerts when someone adds an expense, settles up, or joins")
                            .font(.system(size: 12))
                            .foregroundStyle(c.muted)
                    }
                    Spacer()
                    Toggle("", isOn: Binding(
                        get: { prefs.pushNotificationsEnabled },
                        set: { enabled in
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
                        let trimmedEmail = prefs.userEmail.trimmingCharacters(in: .whitespacesAndNewlines)
                        Text(trimmedEmail.isEmpty
                            ? "Add an optional email in Profile to receive email alerts"
                            : (prefs.emailNotificationsEnabled
                                ? "\(prefs.emailNotificationPreferences.enabledCount) of \(totalNotificationEvents) alerts enabled · \(prefs.userEmail)"
                                : "Email alerts paused for \(prefs.userEmail)"))
                            .font(.system(size: 12))
                            .foregroundStyle(c.muted)
                    }
                    Spacer()
                    Toggle("", isOn: Binding(
                        get: { prefs.emailNotificationsEnabled },
                        set: { onToggleEmailNotifications($0) }
                    ))
                    .labelsHidden()
                    .tint(c.primary)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)

                if let onOpenProfile {
                    Divider().overlay(c.line)
                    preferenceRow(
                        icon: "slider.horizontal.3",
                        colorTheme: .mint,
                        title: "Customize notifications",
                        subtitle: "Choose which push and email alerts you receive",
                        trailing: "Profile",
                        action: onOpenProfile
                    )
                }
            }

            SectionHeader(title: "About")

            CardListContainer {
                preferenceRow(
                    icon: "star.fill",
                    colorTheme: .sand,
                    title: "Rate Oxtopus",
                    subtitle: hasReviewedApp
                        ? "Thanks for supporting Oxtopus"
                        : "Enjoying Oxtopus? Leave a review on the App Store",
                    trailing: hasReviewedApp ? "Open" : "Rate",
                    action: onRateApp
                )
                Divider().overlay(c.line)
                preferenceRow(
                    icon: "cup.and.saucer.fill",
                    colorTheme: .coral,
                    title: "Buy me a coffee",
                    subtitle: "Support independent development with an optional tip",
                    trailing: "Tip",
                    action: onOpenTipJar
                )
                Divider().overlay(c.line)
                preferenceRow(
                    icon: "lock.shield.fill",
                    colorTheme: .lilac,
                    title: "Privacy policy",
                    subtitle: "lofrancolabs.dev/privacy.html",
                    trailing: "Open"
                ) {
                    if let url = URL(string: "https://lofrancolabs.dev/privacy.html") {
                        openURL(url)
                    }
                }
            }

            Text(uiState.isCloudSyncConnected
                ? "Oxtopus v\(appVersion) · Cloud sync active"
                : "Oxtopus v\(appVersion) · Offline-first · Connect Firebase for live sync")
                .font(.system(size: 11))
                .foregroundStyle(c.muted)
                .frame(maxWidth: .infinity, alignment: .center)
                .padding(.top, 20)
                .padding(.bottom, 30)
        }
        .sheet(isPresented: $showThemeDialog) {
            NavigationStack {
                VStack(spacing: 10) {
                    ForEach(ThemeMode.allCases, id: \.rawValue) { mode in
                        let selected = mode == prefs.themeMode
                        Button {
                            onUpdateTheme(mode)
                            showThemeDialog = false
                        } label: {
                            HStack {
                                Text(mode.label)
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundStyle(c.ink)
                                Spacer()
                                if selected {
                                    Image(systemName: "checkmark")
                                        .foregroundStyle(c.primary)
                                }
                            }
                            .padding(14)
                            .background(selected ? c.mint : c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .stroke(selected ? c.primary : c.line, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                    Spacer()
                }
                .padding(20)
                .background(c.card.ignoresSafeArea())
                .navigationTitle("Appearance")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close") { showThemeDialog = false }
                    }
                }
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
            .presentationBackground(c.card)
        }
        .sheet(isPresented: $showDefaultSplitDialog) {
            NavigationStack {
                VStack(alignment: .leading, spacing: 10) {
                    Text("New expenses you add will default to this setting. This is a personal preference, not trip-wide.")
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)
                        .padding(.bottom, 4)

                    ForEach(SplitType.allCases, id: \.rawValue) { mode in
                        let selected = mode == prefs.defaultSplitType
                        Button {
                            onUpdateDefaultSplit(mode)
                            showDefaultSplitDialog = false
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(mode.defaultSummary)
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundStyle(c.ink)
                                    Text(mode.defaultDescription)
                                        .font(.system(size: 12))
                                        .foregroundStyle(c.muted)
                                }
                                Spacer()
                                if selected {
                                    Image(systemName: "checkmark")
                                        .foregroundStyle(c.primary)
                                }
                            }
                            .padding(14)
                            .background(selected ? c.mint : c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .stroke(selected ? c.primary : c.line, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                    Spacer()
                }
                .padding(20)
                .background(c.card.ignoresSafeArea())
                .navigationTitle("Default split")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close") { showDefaultSplitDialog = false }
                    }
                }
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
            .presentationBackground(c.card)
        }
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

    @MainActor
    private func syncNotificationPermissionStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        switch settings.authorizationStatus {
        case .denied:
            pendingEnableFromSystemSettings = false
            if uiState.preferences.pushNotificationsEnabled {
                onTogglePushNotifications(false)
            }
        case .authorized, .provisional, .ephemeral:
            if pendingEnableFromSystemSettings {
                pendingEnableFromSystemSettings = false
                UIApplication.shared.registerForRemoteNotifications()
                onTogglePushNotifications(true)
            } else if uiState.preferences.pushNotificationsEnabled {
                UIApplication.shared.registerForRemoteNotifications()
            }
        case .notDetermined:
            break
        @unknown default:
            break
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

    private func preferenceRow(
        icon: String,
        colorTheme: GroupThemeColor,
        title: String,
        subtitle: String,
        trailing: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                settingsIconBadge(systemName: icon, colorTheme: colorTheme)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(c.ink)
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                }
                Spacer()
                Text(trailing)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(c.primary)
            }
            .padding(16)
        }
        .buttonStyle(.plain)
    }
}
