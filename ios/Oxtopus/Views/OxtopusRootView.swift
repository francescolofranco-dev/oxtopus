import OxtopusCore
import SwiftUI
import UIKit
import UserNotifications

struct OxtopusRootView: View {
    @Environment(\.colorScheme) private var systemColorScheme
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var scenePhase
    let viewModel: OxtopusViewModel
    @Binding var incomingInviteURI: String?
    @Binding var incomingTripShareToken: String?

    @State private var currentTab: MainTab = .home
    @State private var selectedTripId: Int64?
    @State private var showTripSettings = false
    @State private var showTripActivityLog = false
    @State private var showNotificationSettings = false
    @State private var viewingProfileTarget: ProfileTarget?

    @State private var showExpenseScreen = false
    @State private var expenseInitialGroupId: Int64?
    @State private var editingExpense: ActivityItemUiModel?

    @State private var showCreateTripSheet = false
    @State private var showTripSettlementsSheet = false

    @State private var selectedActivityDetail: ActivityItemUiModel?
    @State private var shareTripPayload: SharedTripPayload?

    @State private var joinSheetRequest: JoinSheetRequest?
    @State private var didApplyScreenshotRoute = false

    @State private var activeFeedbackToast: FeedbackToastState?
    @State private var feedbackToastTask: Task<Void, Never>?
    @State private var highlightedExpenseId: Int64?
    @State private var highlightExpenseTask: Task<Void, Never>?

    @State private var reviewPromptState: ReviewPromptState = ReviewPromptStore.load()
    @State private var showRateAppSheet = false
    @State private var showTipJarSheet = false
    @State private var reviewPromptTask: Task<Void, Never>?
    @State private var didResolveRatePrompt = false

    @State private var pendingOnboardingAction: OnboardingCompletionAction?
    @State private var showOnboardingWizard = false

    private struct FeedbackToastState: Identifiable, Equatable {
        let id = UUID()
        let title: String
        let subtitle: String?
    }

    private struct JoinSheetRequest: Identifiable {
        let id = UUID()
        let payload: SharedTripPayload?
        let error: String?
    }
    @State private var didCheckInitialNotificationPermission = false

    struct ProfileTarget: Identifiable {
        let id = UUID()
        let member: Member
        let contextTripId: Int64?
    }

    private var activeColors: OxtopusColors {
        switch viewModel.uiState.preferences.themeMode {
        case .light: return .light
        case .dark: return .dark
        case .system: return systemColorScheme == .dark ? .dark : .light
        }
    }

    private var preferredColorScheme: ColorScheme? {
        switch viewModel.uiState.preferences.themeMode {
        case .light: return .light
        case .dark: return .dark
        case .system: return nil
        }
    }

    var body: some View {
        let colors = activeColors
        let uiState = viewModel.uiState

        Group {
            if !uiState.isLoaded || uiState.currentUser == nil {
                ZStack {
                    colors.bg.ignoresSafeArea()
                    ProgressView().tint(colors.primary)
                }
            } else if ProfileHelper.needsDisplayName(uiState.preferences.userName) {
                OnboardingWizardView(
                    initialName: uiState.preferences.userName,
                    needsDisplayName: true,
                    hasIncomingInvite: !(incomingInviteURI ?? "").isEmpty,
                    isReplay: false,
                    onComplete: { chosenName, action in
                        pendingOnboardingAction = action
                        if let chosenName, !chosenName.isEmpty {
                            viewModel.updateUserName(chosenName)
                        }
                    }
                )
            } else {
                let currentUser = uiState.currentUser!
                let selectedDetail = currentTab == .home ? selectedTripId.flatMap { uiState.groupDetails[$0] } : nil

                TabView(selection: $currentTab) {
                    ZStack(alignment: .bottom) {
                        homeTabContent(uiState: uiState, currentUser: currentUser, selectedDetail: selectedDetail, colors: colors)

                        if let toast = activeFeedbackToast {
                            let hasBottomFab = (selectedDetail != nil && !showTripSettings && !showTripActivityLog) ||
                                (selectedDetail == nil && !uiState.groups.isEmpty)
                            ConfirmationToast(
                                title: toast.title,
                                subtitle: toast.subtitle,
                                onDismiss: dismissFeedbackToast
                            )
                            .padding(.horizontal, 18)
                            .padding(.bottom, hasBottomFab ? 82 : 18)
                            .transition(.move(edge: .bottom).combined(with: .opacity))
                            .zIndex(10)
                        }
                    }
                    .animation(.spring(response: 0.32, dampingFraction: 0.86), value: activeFeedbackToast?.id)
                    .toolbarBackground(colors.card, for: .tabBar)
                    .toolbarBackground(.visible, for: .tabBar)
                    .tabItem {
                        Label("Trips", systemImage: "airplane")
                    }
                    .tag(MainTab.home)

                    Group {
                        if showNotificationSettings {
                            NotificationSettingsView(
                                preferences: uiState.preferences,
                                onBack: { showNotificationSettings = false },
                                onTogglePushNotifications: viewModel.updatePushNotificationsEnabled,
                                onToggleEmailNotifications: viewModel.updateEmailNotificationsEnabled,
                                onTogglePushNotificationEvent: { viewModel.updatePushNotificationPreference(event: $0, enabled: $1) },
                                onToggleEmailNotificationEvent: { viewModel.updateEmailNotificationPreference(event: $0, enabled: $1) }
                            )
                        } else {
                            ScrollView {
                                VStack(alignment: .leading, spacing: 0) {
                                    TopBrandBar(
                                        initials: currentUser.initials,
                                        avatarPhotoPath: uiState.preferences.avatarPhotoPath
                                    ) {
                                        viewingProfileTarget = ProfileTarget(member: currentUser, contextTripId: selectedTripId)
                                    }
                                    SettingsView(
                                        uiState: uiState,
                                        hasReviewedApp: reviewPromptState.hasReviewed,
                                        onRateApp: {
                                            let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
                                            let updated = ReviewPromptPolicy.markReviewed(state: reviewPromptState, nowEpochMs: nowMs)
                                            reviewPromptState = updated
                                            ReviewPromptStore.save(updated)
                                            openURL(ReviewPromptStore.appStoreReviewURL)
                                        },
                                        onOpenTipJar: { showTipJarSheet = true },
                                        onUpdateTheme: viewModel.updateThemeMode,
                                        onUpdateDefaultSplit: viewModel.updateDefaultSplitType,
                                        onToggleSimplifyDebts: viewModel.updateSimplifyDebts,
                                        onOpenNotificationSettings: { showNotificationSettings = true },
                                        onOpenOnboardingWizard: { showOnboardingWizard = true }
                                    )
                                }
                                .padding(.horizontal, 22)
                                .padding(.vertical, 18)
                            }
                            .background(colors.bg.ignoresSafeArea())
                        }
                    }
                    .toolbarBackground(colors.card, for: .tabBar)
                    .toolbarBackground(.visible, for: .tabBar)
                    .tabItem {
                        Label("Settings", systemImage: "gearshape.fill")
                    }
                    .tag(MainTab.settings)
                }
                .fullScreenCover(isPresented: $showExpenseScreen) {
                    if let targetId = editingExpense?.groupId ?? expenseInitialGroupId ?? selectedTripId,
                       let trip = uiState.groupDetails[targetId]?.summary {
                        AddEditExpenseView(
                            trip: trip,
                            editingExpense: editingExpense,
                            defaultSplitType: uiState.preferences.defaultSplitType,
                            onDismiss: {
                                showExpenseScreen = false
                                editingExpense = nil
                            },
                            onSave: { id, groupId, desc, totalCents, payerId, splitType, icon, splits, notes, receiptPath, createdAt, currency in
                                let feedback = ExpenseComposerHelper.formatExpenseSavedFeedback(
                                    isEditing: id != nil,
                                    description: desc,
                                    amountCents: totalCents,
                                    currency: currency
                                )
                                let generator = UINotificationFeedbackGenerator()
                                generator.notificationOccurred(.success)
                                viewModel.saveExpense(
                                    expenseId: id,
                                    groupId: groupId,
                                    description: desc,
                                    totalAmountCents: totalCents,
                                    paidByMemberId: payerId,
                                    splitType: splitType,
                                    categoryIconKey: icon,
                                    splitsByMember: splits,
                                    notes: notes,
                                    receiptPhotoPath: receiptPath,
                                    createdAtEpochMs: createdAt,
                                    currency: currency,
                                    onSaved: { savedId in
                                        highlightSavedExpense(savedId)
                                    }
                                )
                                showExpenseScreen = false
                                editingExpense = nil
                                showFeedbackToast(title: feedback.title, subtitle: feedback.subtitle)
                                if id == nil {
                                    recordReviewPositiveAction(isSettlement: false)
                                }
                            }
                        )
                        .preferredColorScheme(preferredColorScheme)
                        .tint(colors.primary)
                    }
                }
                .fullScreenCover(item: $viewingProfileTarget) { target in
                    let liveMember = uiState.allMembers.first { $0.id == target.member.id } ?? target.member
                    let contextDetail = target.contextTripId.flatMap { uiState.groupDetails[$0] }
                    let contextTrip = contextDetail?.summary
                    let isSelf = liveMember.isCurrentUser || (
                        contextTrip != nil &&
                        liveMember.id == contextTrip?.identityMemberId &&
                        liveMember.name.caseInsensitiveCompare(uiState.preferences.userName) == .orderedSame
                    )
                    MemberProfileView(
                        member: liveMember,
                        isSelf: isSelf,
                        userEmail: uiState.preferences.userEmail,
                        contextTripDetail: contextDetail,
                        allTrips: uiState.groups,
                        onDismiss: { viewingProfileTarget = nil },
                        onOpenTrip: { tripId in
                            viewingProfileTarget = nil
                            selectedTripId = tripId
                            currentTab = .home
                        },
                        onSaveSelfPhoto: isSelf ? { savedPath in
                            let old = uiState.preferences.avatarPhotoPath
                            viewModel.updateAvatarPhoto(savedPath)
                            PhotoStorageService.deletePhotoIfInternal(old)
                        } : nil,
                        onRemoveSelfPhoto: isSelf ? {
                            let old = uiState.preferences.avatarPhotoPath
                            viewModel.updateAvatarPhoto(nil)
                            PhotoStorageService.deletePhotoIfInternal(old)
                        } : nil,
                        onSaveSelfProfile: isSelf ? { updatedName, updatedEmail in
                            viewModel.updateUserProfile(name: updatedName, email: updatedEmail)
                        } : nil,
                        onRemoveFromTrip: (!isSelf && contextDetail != nil) ? {
                            if let groupId = contextDetail?.summary.id {
                                viewModel.removeMemberFromTrip(groupId: groupId, memberId: liveMember.id)
                            }
                            viewingProfileTarget = nil
                        } : nil
                    )
                    .preferredColorScheme(preferredColorScheme)
                    .tint(colors.primary)
                }
                .sheet(isPresented: $showCreateTripSheet) {
                    CreateTripSheet(
                        onDismiss: { showCreateTripSheet = false },
                        onSave: { name, currency, customPhotoPath in
                            viewModel.saveGroup(
                                groupId: nil,
                                name: name,
                                currency: currency,
                                simplifyDebts: uiState.preferences.simplifyDebts,
                                customPhotoPath: customPhotoPath
                            ) { savedId in
                                selectedTripId = savedId
                                currentTab = .home
                            }
                            showCreateTripSheet = false
                        }
                    )
                    .preferredColorScheme(preferredColorScheme)
                    .tint(colors.primary)
                }
                .sheet(item: Binding(
                    get: { shareTripPayload.map { SharedPayloadBox(payload: $0) } },
                    set: { if $0 == nil { shareTripPayload = nil } }
                )) { box in
                    ShareTripLinkSheet(
                        payload: box.payload,
                        onDismiss: { shareTripPayload = nil }
                    )
                    .preferredColorScheme(preferredColorScheme)
                    .tint(colors.primary)
                }
                .sheet(item: $selectedActivityDetail) { detail in
                    let liveDetail = uiState.groupDetails[detail.groupId]?
                        .activities
                        .first { $0.id == detail.id } ?? detail
                    ExpenseDetailSheet(
                        item: liveDetail,
                        currency: liveDetail.currency,
                        onDismiss: { selectedActivityDetail = nil },
                        onEdit: {
                            selectedActivityDetail = nil
                            editingExpense = liveDetail
                            expenseInitialGroupId = liveDetail.groupId
                            showExpenseScreen = true
                        },
                        onDelete: {
                            viewModel.deleteExpense(expenseId: liveDetail.id)
                            selectedActivityDetail = nil
                        },
                        onClickMember: { member in
                            selectedActivityDetail = nil
                            viewingProfileTarget = ProfileTarget(member: member, contextTripId: liveDetail.groupId)
                        }
                    )
                    .preferredColorScheme(preferredColorScheme)
                    .tint(colors.primary)
                }
            }
        }
        .sheet(item: $joinSheetRequest) { request in
            JoinTripLinkSheet(
                initialPayload: request.payload,
                defaultUserName: uiState.preferences.userName,
                initialError: request.error,
                findExistingGroupId: viewModel.findGroupIdByShareToken,
                onOpenExistingTrip: { existingId in
                    joinSheetRequest = nil
                    showTripSettings = false
                    showTripActivityLog = false
                    selectedTripId = existingId
                    currentTab = .home
                },
                onDismiss: {
                    joinSheetRequest = nil
                },
                onJoinTrip: { payload, claimedSyncKey, newName, newColor in
                    viewModel.joinSharedTrip(
                        payload: payload,
                        claimedMemberSyncKey: claimedSyncKey,
                        newMemberName: newName,
                        newMemberColor: newColor
                    ) { joinedId in
                        joinSheetRequest = nil
                        selectedTripId = joinedId
                        currentTab = .home
                    }
                }
            )
            .environment(\.oxtopusColors, colors)
            .preferredColorScheme(preferredColorScheme)
            .tint(colors.primary)
        }
        .sheet(isPresented: $showRateAppSheet, onDismiss: {
            if !didResolveRatePrompt {
                let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
                let updated = ReviewPromptPolicy.markDismissed(state: reviewPromptState, nowEpochMs: nowMs)
                reviewPromptState = updated
                ReviewPromptStore.save(updated)
            }
            didResolveRatePrompt = false
        }) {
            RateAppPromptSheet(
                onRateNow: {
                    didResolveRatePrompt = true
                    showRateAppSheet = false
                    let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
                    let updated = ReviewPromptPolicy.markReviewed(state: reviewPromptState, nowEpochMs: nowMs)
                    reviewPromptState = updated
                    ReviewPromptStore.save(updated)
                    openURL(ReviewPromptStore.appStoreReviewURL)
                },
                onDismissLater: {
                    didResolveRatePrompt = true
                    showRateAppSheet = false
                    let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
                    let updated = ReviewPromptPolicy.markDismissed(state: reviewPromptState, nowEpochMs: nowMs)
                    reviewPromptState = updated
                    ReviewPromptStore.save(updated)
                },
                onAlreadyRated: {
                    didResolveRatePrompt = true
                    showRateAppSheet = false
                    let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
                    let updated = ReviewPromptPolicy.markReviewed(state: reviewPromptState, nowEpochMs: nowMs)
                    reviewPromptState = updated
                    ReviewPromptStore.save(updated)
                }
            )
            .presentationDetents([.height(340)])
            .presentationDragIndicator(.visible)
            .presentationBackground(colors.card)
            .environment(\.oxtopusColors, colors)
            .preferredColorScheme(preferredColorScheme)
            .tint(colors.primary)
        }
        .sheet(isPresented: $showTipJarSheet) {
            TipJarSheet { tier in
                let generator = UINotificationFeedbackGenerator()
                generator.notificationOccurred(.success)
                showFeedbackToast(title: "Thank you for the coffee!", subtitle: tier.title)
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
            .presentationBackground(colors.card)
            .environment(\.oxtopusColors, colors)
            .preferredColorScheme(preferredColorScheme)
            .tint(colors.primary)
        }
        .fullScreenCover(isPresented: $showOnboardingWizard) {
            OnboardingWizardView(
                initialName: uiState.preferences.userName,
                needsDisplayName: false,
                hasIncomingInvite: false,
                isReplay: true,
                onComplete: { _, action in
                    showOnboardingWizard = false
                    guard action != .explore else { return }
                    Task { @MainActor in
                        try? await Task.sleep(for: .milliseconds(250))
                        currentTab = .home
                        selectedTripId = nil
                        switch action {
                        case .createTrip:
                            showCreateTripSheet = true
                        case .joinViaLink:
                            joinSheetRequest = JoinSheetRequest(payload: nil, error: nil)
                        case .explore:
                            break
                        }
                    }
                },
                onDismissReplay: {
                    showOnboardingWizard = false
                }
            )
            .environment(\.oxtopusColors, colors)
            .preferredColorScheme(preferredColorScheme)
            .tint(colors.primary)
        }
        .environment(\.oxtopusColors, colors)
        .preferredColorScheme(preferredColorScheme)
        .tint(colors.primary)
        .onChange(of: selectedTripId) { _, _ in
            showTripSettings = false
            showTripActivityLog = false
            showTripSettlementsSheet = false
        }
        .onChange(of: currentTab) { _, newTab in
            if newTab != .settings {
                showNotificationSettings = false
            }
        }
        .onChange(of: incomingInviteURI, initial: true) { _, uri in
            handleIncomingInvite(uri)
        }
        .onChange(of: incomingTripShareToken) { _, token in
            handleIncomingTripToken(token)
        }
        .onChange(of: viewModel.uiState.isLoaded) { _, loaded in
            if loaded {
                handleIncomingInvite(incomingInviteURI)
                handleIncomingTripToken(incomingTripShareToken)
                Task {
                    await applyScreenshotRouteIfNeeded()
                    await requestInitialNotificationPermissionIfNeeded()
                }
            }
        }
        .onChange(of: ProfileHelper.needsDisplayName(viewModel.uiState.preferences.userName)) { _, needsName in
            if !needsName {
                handleIncomingInvite(incomingInviteURI)
                handleIncomingTripToken(incomingTripShareToken)
                if let action = pendingOnboardingAction {
                    pendingOnboardingAction = nil
                    if action != .explore {
                        Task { @MainActor in
                            await Task.yield()
                            currentTab = .home
                            selectedTripId = nil
                            switch action {
                            case .createTrip:
                                showCreateTripSheet = true
                            case .joinViaLink:
                                joinSheetRequest = JoinSheetRequest(payload: nil, error: nil)
                            case .explore:
                                break
                            }
                        }
                    }
                }
                Task {
                    await requestInitialNotificationPermissionIfNeeded()
                }
            }
        }
        .task {
            await applyScreenshotRouteIfNeeded()
            await requestInitialNotificationPermissionIfNeeded()
        }
        .onChange(of: scenePhase) { _, newPhase in
            if newPhase == .active {
                Task {
                    await reconcileNotificationAuthorizationStatus()
                }
            }
        }
    }

    @MainActor
    private func reconcileNotificationAuthorizationStatus() async {
        guard didCheckInitialNotificationPermission, viewModel.uiState.isLoaded else { return }
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        if settings.authorizationStatus == .denied && viewModel.uiState.preferences.pushNotificationsEnabled {
            viewModel.updatePushNotificationsEnabled(false)
        }
    }

    @MainActor
    private func requestInitialNotificationPermissionIfNeeded() async {
        guard !didCheckInitialNotificationPermission,
              viewModel.uiState.isLoaded,
              !ProfileHelper.needsDisplayName(viewModel.uiState.preferences.userName) else { return }
        #if DEBUG
        guard ScreenshotDemoConfig.fromProcessArguments() == nil else { return }
        #endif
        didCheckInitialNotificationPermission = true

        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        switch settings.authorizationStatus {
        case .notDetermined:
            let granted = (try? await center.requestAuthorization(options: [.alert, .badge, .sound])) ?? false
            if granted {
                UIApplication.shared.registerForRemoteNotifications()
            }
            viewModel.updatePushNotificationsEnabled(granted)
        case .authorized, .provisional, .ephemeral:
            if viewModel.uiState.preferences.pushNotificationsEnabled {
                UIApplication.shared.registerForRemoteNotifications()
            }
        case .denied:
            if viewModel.uiState.preferences.pushNotificationsEnabled {
                viewModel.updatePushNotificationsEnabled(false)
            }
        @unknown default:
            break
        }
    }

    @MainActor
    private func applyScreenshotRouteIfNeeded() async {
        #if DEBUG
        guard !didApplyScreenshotRoute, viewModel.uiState.isLoaded,
              let demo = ScreenshotDemoConfig.fromProcessArguments() else { return }
        didApplyScreenshotRoute = true
        switch demo.screen {
        case .home:
            currentTab = .home
            selectedTripId = nil
        case .tripDetail, .tripDetailDark:
            currentTab = .home
            selectedTripId = 1
        case .activityLog, .activityLogDark:
            currentTab = .home
            selectedTripId = 1
            try? await Task.sleep(for: .milliseconds(350))
            showTripActivityLog = true
        case .addExpense:
            currentTab = .home
            selectedTripId = 1
            try? await Task.sleep(for: .milliseconds(350))
            expenseInitialGroupId = 1
            editingExpense = viewModel.uiState.groupDetails[1]?.activities.first
            showExpenseScreen = true
        case .settleUp:
            currentTab = .home
            selectedTripId = 1
            try? await Task.sleep(for: .milliseconds(350))
            showTripSettlementsSheet = true
        case .shareLink:
            currentTab = .home
            selectedTripId = 1
            try? await Task.sleep(for: .milliseconds(350))
            shareTripPayload = viewModel.generateSharePayload(groupId: 1)
        case .walkthrough:
            currentTab = .home
            selectedTripId = nil
            try? await Task.sleep(for: .seconds(3))

            selectedTripId = 1
            try? await Task.sleep(for: .seconds(3))

            expenseInitialGroupId = 1
            editingExpense = nil
            showExpenseScreen = true
            try? await Task.sleep(for: .seconds(3))
            showExpenseScreen = false
            try? await Task.sleep(for: .milliseconds(800))

            showTripSettlementsSheet = true
            try? await Task.sleep(for: .seconds(3))
            showTripSettlementsSheet = false
            try? await Task.sleep(for: .milliseconds(800))

            shareTripPayload = viewModel.generateSharePayload(groupId: 1)
            try? await Task.sleep(for: .seconds(3))
            shareTripPayload = nil
            try? await Task.sleep(for: .milliseconds(800))

            currentTab = .settings
            try? await Task.sleep(for: .milliseconds(2500))

            currentTab = .home
            selectedTripId = nil
            try? await Task.sleep(for: .milliseconds(1500))
        }
        #endif
    }

    @ViewBuilder
    private func homeTabContent(
        uiState: OxtopusUiState,
        currentUser: Member,
        selectedDetail: GroupDetailUiModel?,
        colors: OxtopusColors
    ) -> some View {
        if let selectedDetail, showTripSettings {
            TripSettingsView(
                detail: selectedDetail,
                onBack: { showTripSettings = false },
                onSaveTripDetails: { name, currency, customPhotoPath in
                    viewModel.saveGroup(
                        groupId: selectedDetail.summary.id,
                        name: name,
                        currency: currency,
                        simplifyDebts: selectedDetail.summary.simplifyDebts,
                        customPhotoPath: customPhotoPath
                    )
                },
                onInviteViaLink: {
                    shareTripPayload = viewModel.generateSharePayload(groupId: selectedDetail.summary.id)
                },
                onClickMember: { member in
                    viewingProfileTarget = ProfileTarget(member: member, contextTripId: selectedDetail.summary.id)
                },
                onToggleSimplifyDebts: { enabled in
                    viewModel.toggleTripSimplifyDebts(groupId: selectedDetail.summary.id, enabled: enabled)
                },
                onSwitchIdentity: { memberId in
                    viewModel.switchGroupIdentity(groupId: selectedDetail.summary.id, memberId: memberId)
                },
                onSettleWholeTrip: {
                    let generator = UINotificationFeedbackGenerator()
                    generator.notificationOccurred(.success)
                    viewModel.settleWholeTrip(groupId: selectedDetail.summary.id)
                    showFeedbackToast(title: "Trip settled", subtitle: selectedDetail.summary.name)
                    recordReviewPositiveAction(isSettlement: true)
                },
                onReopenTrip: {
                    viewModel.reopenTrip(groupId: selectedDetail.summary.id)
                    showFeedbackToast(title: "Trip reopened", subtitle: selectedDetail.summary.name)
                },
                onLeaveTrip: {
                    viewModel.leaveGroup(groupId: selectedDetail.summary.id)
                    showTripSettings = false
                    selectedTripId = nil
                },
                onDeleteTrip: {
                    viewModel.deleteGroup(groupId: selectedDetail.summary.id)
                    showTripSettings = false
                    selectedTripId = nil
                },
                onFetchExchangeRates: {
                    await viewModel.fetchExchangeRates()
                },
                onConvertTripToCurrency: { targetCurrency, rates in
                    viewModel.convertTripToCurrency(
                        groupId: selectedDetail.summary.id,
                        targetCurrency: targetCurrency,
                        rates: rates
                    )
                }
            )
        } else if let selectedDetail, showTripActivityLog {
            TripActivityLogView(
                detail: selectedDetail,
                onBack: { showTripActivityLog = false },
                onClickExpense: { selectedActivityDetail = $0 }
            )
        } else if let selectedDetail {
            TripDetailView(
                detail: selectedDetail,
                onBack: {
                    showTripSettlementsSheet = false
                    selectedTripId = nil
                },
                onAddExpense: {
                    editingExpense = nil
                    expenseInitialGroupId = selectedDetail.summary.id
                    showExpenseScreen = true
                },
                onShareTrip: {
                    shareTripPayload = viewModel.generateSharePayload(groupId: selectedDetail.summary.id)
                },
                onOpenTripSettings: { showTripSettings = true },
                onOpenActivityLog: { showTripActivityLog = true },
                onSettleMyPart: {
                    let generator = UINotificationFeedbackGenerator()
                    generator.notificationOccurred(.success)
                    viewModel.settleMyPart(groupId: selectedDetail.summary.id)
                    showFeedbackToast(title: "Your part settled", subtitle: selectedDetail.summary.name)
                    recordReviewPositiveAction(isSettlement: true)
                },
                onSettleWholeTrip: {
                    let generator = UINotificationFeedbackGenerator()
                    generator.notificationOccurred(.success)
                    viewModel.settleWholeTrip(groupId: selectedDetail.summary.id)
                    showFeedbackToast(title: "Trip settled", subtitle: selectedDetail.summary.name)
                    recordReviewPositiveAction(isSettlement: true)
                },
                onReopenTrip: {
                    viewModel.reopenTrip(groupId: selectedDetail.summary.id)
                    showFeedbackToast(title: "Trip reopened", subtitle: selectedDetail.summary.name)
                },
                onClickActivity: { selectedActivityDetail = $0 },
                onClickMember: { member in
                    viewingProfileTarget = ProfileTarget(member: member, contextTripId: selectedDetail.summary.id)
                },
                onFetchExchangeRates: {
                    await viewModel.fetchExchangeRates()
                },
                onConvertTripToCurrency: { targetCurrency, rates in
                    viewModel.convertTripToCurrency(
                        groupId: selectedDetail.summary.id,
                        targetCurrency: targetCurrency,
                        rates: rates
                    )
                },
                highlightedExpenseId: highlightedExpenseId,
                showSettlementsSheet: $showTripSettlementsSheet
            )
        } else {
            ZStack(alignment: .bottomTrailing) {
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        TopBrandBar(
                            initials: currentUser.initials,
                            avatarPhotoPath: uiState.preferences.avatarPhotoPath
                        ) {
                            viewingProfileTarget = ProfileTarget(member: currentUser, contextTripId: selectedTripId)
                        }
                        HomeView(
                            uiState: uiState,
                            onOpenTrip: { tripId in
                                showTripSettings = false
                                selectedTripId = tripId
                            },
                            onAddExpenseInTrip: { tripId in
                                selectedTripId = tripId
                                editingExpense = nil
                                expenseInitialGroupId = tripId
                                showExpenseScreen = true
                            },
                            onShareTrip: { tripId in
                                shareTripPayload = viewModel.generateSharePayload(groupId: tripId)
                            },
                            onNewTrip: { showCreateTripSheet = true },
                            onJoinByLink: {
                                joinSheetRequest = JoinSheetRequest(payload: nil, error: nil)
                            },
                            onOpenOnboardingWizard: { showOnboardingWizard = true }
                        )
                    }
                    .padding(.horizontal, 22)
                    .padding(.vertical, 18)
                }
                .background(colors.bg.ignoresSafeArea())

                if !uiState.groups.isEmpty {
                    Button {
                        showCreateTripSheet = true
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "plus")
                                .font(.system(size: 15, weight: .bold))
                            Text("New trip")
                                .font(.system(size: 15, weight: .bold))
                        }
                        .foregroundStyle(colors.onPrimary)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 14)
                        .background(colors.primary)
                        .clipShape(Capsule())
                        .shadow(color: Color.black.opacity(0.18), radius: 8, y: 4)
                    }
                    .buttonStyle(.plain)
                    .padding(.trailing, 20)
                    .padding(.bottom, 18)
                }
            }
        }
    }

    private func showFeedbackToast(title: String, subtitle: String?) {
        feedbackToastTask?.cancel()
        let toast = FeedbackToastState(title: title, subtitle: subtitle)
        feedbackToastTask = Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(160))
            guard !Task.isCancelled else { return }
            withAnimation(.spring(response: 0.32, dampingFraction: 0.86)) {
                activeFeedbackToast = toast
            }
            let announcement = if let subtitle, !subtitle.isEmpty {
                "\(title), \(subtitle)"
            } else {
                title
            }
            UIAccessibility.post(notification: .announcement, argument: announcement)
            try? await Task.sleep(for: .milliseconds(3200))
            guard !Task.isCancelled else { return }
            withAnimation(.easeOut(duration: 0.2)) {
                if activeFeedbackToast?.id == toast.id {
                    activeFeedbackToast = nil
                }
            }
        }
    }

    private func dismissFeedbackToast() {
        feedbackToastTask?.cancel()
        withAnimation(.easeOut(duration: 0.2)) {
            activeFeedbackToast = nil
        }
    }

    private func highlightSavedExpense(_ expenseId: Int64) {
        highlightExpenseTask?.cancel()
        highlightedExpenseId = expenseId
        highlightExpenseTask = Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(2200))
            guard !Task.isCancelled else { return }
            if highlightedExpenseId == expenseId {
                highlightedExpenseId = nil
            }
        }
    }

    private func recordReviewPositiveAction(isSettlement: Bool) {
        #if DEBUG
        if ScreenshotDemoConfig.fromProcessArguments() != nil {
            return
        }
        #endif
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let evaluation = ReviewPromptPolicy.recordPositiveAction(
            state: reviewPromptState,
            isSettlement: isSettlement,
            nowEpochMs: nowMs
        )
        reviewPromptState = evaluation.updatedState
        ReviewPromptStore.save(evaluation.updatedState)
        guard evaluation.shouldPrompt else { return }

        reviewPromptTask?.cancel()
        reviewPromptTask = Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(1200))
            guard !Task.isCancelled, !reviewPromptState.hasReviewed else { return }
            didResolveRatePrompt = false
            showRateAppSheet = true
        }
    }

    private func handleIncomingInvite(_ uri: String?) {
        guard viewModel.uiState.isLoaded,
              viewModel.uiState.currentUser != nil,
              !ProfileHelper.needsDisplayName(viewModel.uiState.preferences.userName),
              let uri, !uri.isEmpty else { return }
        switch InviteLinkCodec.decodeFromAnyText(uri) {
        case .success(let decoded):
            incomingInviteURI = nil
            if let existingGroupId = viewModel.findGroupIdByShareToken(decoded.shareToken) {
                showExpenseScreen = false
                editingExpense = nil
                viewingProfileTarget = nil
                selectedActivityDetail = nil
                shareTripPayload = nil
                joinSheetRequest = nil
                showTripSettings = false
                showTripActivityLog = false
                currentTab = .home
                selectedTripId = existingGroupId
            } else {
                Task { @MainActor in
                    await Task.yield()
                    joinSheetRequest = JoinSheetRequest(payload: decoded, error: nil)
                }
            }
        case .error(let msg):
            incomingInviteURI = nil
            Task { @MainActor in
                await Task.yield()
                joinSheetRequest = JoinSheetRequest(payload: nil, error: msg)
            }
        }
    }

    private func handleIncomingTripToken(_ token: String?) {
        guard viewModel.uiState.isLoaded,
              !ProfileHelper.needsDisplayName(viewModel.uiState.preferences.userName),
              let token, !token.isEmpty else { return }
        if let targetId = viewModel.findGroupIdByShareToken(token) {
            showExpenseScreen = false
            editingExpense = nil
            viewingProfileTarget = nil
            selectedActivityDetail = nil
            shareTripPayload = nil
            joinSheetRequest = nil
            showTripSettings = false
            showTripActivityLog = false
            currentTab = .home
            selectedTripId = targetId
        }
        incomingTripShareToken = nil
    }
}

private struct SharedPayloadBox: Identifiable {
    let id = UUID()
    let payload: SharedTripPayload
}
