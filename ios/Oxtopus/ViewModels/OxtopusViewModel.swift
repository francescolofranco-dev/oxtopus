import Foundation
import Observation
import OxtopusCore

@MainActor
@Observable
final class OxtopusViewModel {
    private let store: OxtopusLocalStore
    private let syncCoordinator: TripSyncCoordinator
    private let exchangeRateService = ExchangeRateService()
    private var isCloudConnected = false
    private var joiningShareTokens: Set<String> = []

    private(set) var uiState: OxtopusUiState = OxtopusUiState(isLoaded: false)

    init(
        store: OxtopusLocalStore = OxtopusLocalStore(storageURL: OxtopusLocalStore.defaultStorageURL()),
        backend: CloudBackendClient = FirebaseCloudBackendClient()
    ) {
        self.store = store
        var refreshBox: (@Sendable () async -> Void)?
        var connectionBox: (@Sendable (Bool) async -> Void)?

        self.syncCoordinator = TripSyncCoordinator(
            store: store,
            backend: backend,
            onConnectionChanged: { connected in
                await connectionBox?(connected)
            },
            onStateChanged: {
                await refreshBox?()
            }
        )

        refreshBox = { [weak self] in
            await self?.refreshUiState()
        }
        connectionBox = { [weak self] connected in
            await MainActor.run {
                self?.isCloudConnected = connected
            }
            await self?.refreshUiState()
        }

        Task {
            await store.ensureSeeded()
            await refreshUiState()
            await syncCoordinator.start()
        }
    }

    func refreshUiState() async {
        let state = await store.buildUiState(isCloudSyncConnected: isCloudConnected)
        UserDefaults.standard.set(state.preferences.pushNotificationsEnabled, forKey: "oxtopus_push_notifications_enabled")
        uiState = state
    }

    func onAppForegrounded(fallbackFcmToken: String? = nil) {
        Task {
            await syncCoordinator.onAppForegrounded(fallbackFcmToken: fallbackFcmToken)
        }
    }

    func registerFcmToken(_ token: String) {
        Task {
            await syncCoordinator.registerFcmToken(token)
        }
    }

    func refreshFcmToken(fallbackToken: String? = nil) {
        Task {
            if let fallbackToken, !fallbackToken.isEmpty {
                await syncCoordinator.registerFcmToken(fallbackToken)
            }
            await syncCoordinator.refreshFcmToken()
        }
    }

    func saveExpense(
        expenseId: Int64? = nil,
        groupId: Int64,
        description: String,
        totalAmountCents: Int64,
        paidByMemberId: Int64,
        splitType: SplitType,
        categoryIconKey: IconKey = .receipt,
        splitsByMember: [Int64: Int64],
        notes: String = "",
        receiptPhotoPath: String? = nil,
        createdAtEpochMs: Int64? = nil,
        currency: CurrencyOption? = nil,
        onSaved: ((Int64) -> Void)? = nil
    ) {
        Task {
            let savedId = await store.saveExpense(
                expenseId: expenseId,
                groupId: groupId,
                description: description,
                totalAmountCents: totalAmountCents,
                paidByMemberId: paidByMemberId,
                splitType: splitType,
                categoryIconKey: categoryIconKey,
                splitsByMember: splitsByMember,
                notes: notes,
                receiptPhotoPath: receiptPhotoPath,
                createdAtEpochMs: createdAtEpochMs,
                currency: currency
            )
            await refreshUiState()
            onSaved?(savedId)
            await syncCoordinator.onExpenseSaved(groupId: groupId, expenseId: savedId)
        }
    }

    func deleteExpense(expenseId: Int64) {
        Task {
            let existingExpense = await store.getExpenseRecord(id: expenseId)
            let group = if let exp = existingExpense { await store.getGroupRecord(id: exp.groupId) } else { nil as ExpenseGroupRecord? }
            let payerSyncKey = if let exp = existingExpense { await store.getMemberRecord(id: exp.paidByMemberId)?.syncKey ?? "" } else { "" }
            let receiptPath = existingExpense?.receiptPhotoPath

            await store.deleteExpense(expenseId: expenseId)
            PhotoStorageService.deletePhotoIfInternal(receiptPath)
            await refreshUiState()

            if let existingExpense, let group, !payerSyncKey.isEmpty {
                let actorName = uiState.preferences.userName.isEmpty ? "Someone" : uiState.preferences.userName
                await syncCoordinator.onExpenseDeleted(
                    shareToken: group.shareToken,
                    deletedExpense: existingExpense,
                    paidByMemberSyncKey: payerSyncKey,
                    actorName: actorName
                )
            }
        }
    }

    func saveGroup(
        groupId: Int64? = nil,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Bool,
        customPhotoPath: String?,
        onSaved: ((Int64) -> Void)? = nil
    ) {
        Task {
            let savedId = await store.saveGroup(
                groupId: groupId,
                name: name,
                currency: currency,
                simplifyDebts: simplifyDebts,
                customPhotoPath: customPhotoPath
            )
            await refreshUiState()
            onSaved?(savedId)
            await syncCoordinator.onGroupSaved(groupId: savedId, isNewTrip: groupId == nil)
        }
    }

    func deleteGroup(groupId: Int64) {
        Task {
            let memberCount = uiState.groupDetails[groupId]?.summary.members.count ?? 0
            if memberCount <= 1 {
                let shareToken = await store.getGroupRecord(id: groupId)?.shareToken
                let paths = await store.getGroupCleanupPhotoPaths(groupId: groupId)
                await store.deleteGroup(groupId: groupId)
                paths.forEach { PhotoStorageService.deletePhotoIfInternal($0) }
                await refreshUiState()
                if let shareToken, !shareToken.isEmpty {
                    await syncCoordinator.onGroupDeleted(shareToken: shareToken)
                }
            }
        }
    }

    func removeMemberFromTrip(groupId: Int64, memberId: Int64) {
        Task {
            let shareToken = await store.getGroupRecord(id: groupId)?.shareToken
            let memberSyncKey = await store.getMemberRecord(id: memberId)?.syncKey
            await store.removeMemberFromGroup(groupId: groupId, memberId: memberId)
            await refreshUiState()
            if let shareToken, !shareToken.isEmpty, let memberSyncKey, !memberSyncKey.isEmpty {
                await syncCoordinator.onMemberRemoved(groupId: groupId, shareToken: shareToken, memberSyncKey: memberSyncKey)
            }
        }
    }

    func leaveGroup(groupId: Int64) {
        Task {
            guard let detail = uiState.groupDetails[groupId] else { return }
            if case .allowed = TripAdminRules.checkCanLeaveTrip(detail: detail) {
                let shareToken = detail.summary.shareToken
                let paths = await store.getGroupCleanupPhotoPaths(groupId: groupId)
                await store.leaveGroup(groupId: groupId)
                paths.forEach { PhotoStorageService.deletePhotoIfInternal($0) }
                await refreshUiState()
                await syncCoordinator.onGroupLeft(shareToken: shareToken)
            }
        }
    }

    func toggleTripSimplifyDebts(groupId: Int64, enabled: Bool) {
        Task {
            await store.toggleTripSimplifyDebts(groupId: groupId, enabled: enabled)
            await refreshUiState()
            await syncCoordinator.onGroupSaved(groupId: groupId)
        }
    }

    func fetchExchangeRates(forceRefresh: Bool = false) async -> ExchangeRateTable {
        await exchangeRateService.getRates(forceRefresh: forceRefresh)
    }

    func convertTripToCurrency(
        groupId: Int64,
        targetCurrency: CurrencyOption,
        rates: ExchangeRateTable,
        onComplete: @escaping () -> Void = {}
    ) {
        Task {
            let updatedIds = await store.convertTripExpensesToCurrency(
                groupId: groupId,
                targetCurrency: targetCurrency,
                rates: rates
            )
            await refreshUiState()
            await syncCoordinator.onCurrencyConverted(groupId: groupId, updatedExpenseIds: updatedIds)
            onComplete()
        }
    }

    func settleMyPart(groupId: Int64) {
        guard let detail = uiState.groupDetails[groupId] else { return }
        let myTransfers = detail.suggestedTransfers.filter { $0.involvesCurrentUser }
        guard !myTransfers.isEmpty else { return }
        Task {
            let savedIds = await store.recordSettlements(
                groupId: groupId,
                transfers: myTransfers,
                description: "Settled up",
                notes: "Settled outside Oxtopus",
                markTripSettled: false
            )
            await refreshUiState()
            for id in savedIds {
                await syncCoordinator.onExpenseSaved(groupId: groupId, expenseId: id)
            }
        }
    }

    func settleWholeTrip(groupId: Int64) {
        guard let detail = uiState.groupDetails[groupId] else { return }
        Task {
            let savedIds = await store.recordSettlements(
                groupId: groupId,
                transfers: detail.suggestedTransfers,
                description: "Trip settlement",
                notes: "All remaining payments sorted out outside Oxtopus",
                markTripSettled: true
            )
            await refreshUiState()
            await syncCoordinator.onTripSettled(groupId: groupId, settlementExpenseIds: savedIds)
        }
    }

    func reopenTrip(groupId: Int64) {
        Task {
            await store.setTripManuallySettled(groupId: groupId, settled: false)
            await refreshUiState()
            await syncCoordinator.onTripSettlementChanged(groupId: groupId)
        }
    }

    func updateUserName(_ name: String) {
        var prefs = uiState.preferences
        prefs.userName = name
        updatePreferences(prefs)
    }

    func updateUserProfile(name: String, email: String) {
        var prefs = uiState.preferences
        prefs.userName = name
        prefs.userEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        updatePreferences(prefs)
    }

    func updateAvatarPhoto(_ path: String?) {
        var prefs = uiState.preferences
        prefs.avatarPhotoPath = path
        updatePreferences(prefs)
    }

    func updateThemeMode(_ themeMode: ThemeMode) {
        var prefs = uiState.preferences
        prefs.themeMode = themeMode
        updatePreferences(prefs)
    }

    func updateSimplifyDebts(_ enabled: Bool) {
        var prefs = uiState.preferences
        prefs.simplifyDebts = enabled
        updatePreferences(prefs)
    }

    func updateDefaultSplitType(_ splitType: SplitType) {
        var prefs = uiState.preferences
        prefs.defaultSplitType = splitType
        updatePreferences(prefs)
    }

    func updatePushNotificationsEnabled(_ enabled: Bool) {
        var prefs = uiState.preferences
        prefs.pushNotificationsEnabled = enabled
        updatePreferences(prefs)
    }

    func updateEmailNotificationsEnabled(_ enabled: Bool) {
        var prefs = uiState.preferences
        prefs.emailNotificationsEnabled = enabled
        updatePreferences(prefs)
    }

    func updatePushNotificationPreference(event: NotificationEventType, enabled: Bool) {
        var prefs = uiState.preferences
        prefs.pushNotificationPreferences = prefs.pushNotificationPreferences.withEvent(event, enabled: enabled)
        updatePreferences(prefs)
    }

    func updateEmailNotificationPreference(event: NotificationEventType, enabled: Bool) {
        var prefs = uiState.preferences
        prefs.emailNotificationPreferences = prefs.emailNotificationPreferences.withEvent(event, enabled: enabled)
        updatePreferences(prefs)
    }

    func switchGroupIdentity(groupId: Int64, memberId: Int64) {
        Task {
            let previousIdentityId = await store.getGroupRecord(id: groupId)?.identityMemberId
            let previousSyncKey = if let previousIdentityId {
                await store.getMemberRecord(id: previousIdentityId)?.syncKey
            } else {
                nil as String?
            }
            await store.switchGroupIdentity(groupId: groupId, memberId: memberId)
            await refreshUiState()
            if let newSyncKey = await store.getMemberRecord(id: memberId)?.syncKey, !newSyncKey.isEmpty {
                await syncCoordinator.onIdentitySwitched(
                    groupId: groupId,
                    previousMemberSyncKey: previousSyncKey,
                    newMemberSyncKey: newSyncKey
                )
            }
        }
    }

    func findGroupIdByShareToken(_ shareToken: String) -> Int64? {
        uiState.groups.first(where: { $0.shareToken == shareToken })?.id
    }

    func generateSharePayload(groupId: Int64) -> SharedTripPayload? {
        guard let detail = uiState.groupDetails[groupId] else { return nil }
        let group = detail.summary
        let membersById = Dictionary(uniqueKeysWithValues: group.members.map { ($0.id, $0) })

        let sharedMembers = group.members.map { member in
            SharedMemberPayload(
                syncKey: member.syncKey.isEmpty ? "member-\(member.id)" : member.syncKey,
                name: member.name,
                avatarColorKey: member.avatarColorKey.rawValue
            )
        }

        let sharedExpenses: [SharedExpensePayload] = detail.activities.compactMap { activity in
            guard let payerSyncKey = membersById[activity.paidByMemberId]?.syncKey else { return nil }
            return SharedExpensePayload(
                syncKey: activity.syncKey.isEmpty ? "exp-\(activity.id)" : activity.syncKey,
                description: activity.description,
                totalAmountCents: activity.totalAmountCents,
                paidByMemberSyncKey: payerSyncKey,
                splitType: activity.splitType.rawValue,
                categoryIconKey: activity.categoryIcon.rawValue,
                isSettlement: activity.isSettlement,
                createdAtEpochMs: activity.createdAtEpochMs,
                notes: activity.notes,
                splits: activity.shares.map { share in
                    SharedSplitPayload(
                        memberSyncKey: share.member.syncKey.isEmpty ? "member-\(share.member.id)" : share.member.syncKey,
                        owedAmountCents: share.owedAmountCents
                    )
                }
            )
        }

        return SharedTripPayload(
            shareToken: group.shareToken.isEmpty ? "trip-\(group.id)" : group.shareToken,
            groupName: group.name,
            iconKey: group.icon.rawValue,
            colorKey: group.colorTheme.rawValue,
            currencyCode: group.currency.code,
            sharedByName: group.identityMemberName,
            members: sharedMembers,
            expenses: sharedExpenses,
            simplifyDebts: group.simplifyDebts
        )
    }

    func joinSharedTrip(
        payload: SharedTripPayload,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor,
        onJoined: @escaping (Int64) -> Void
    ) {
        guard joiningShareTokens.insert(payload.shareToken).inserted else { return }
        Task {
            defer { joiningShareTokens.remove(payload.shareToken) }
            if let existingGroup = await store.getGroupRecord(shareToken: payload.shareToken) {
                onJoined(existingGroup.id)
                return
            }
            let groupId = await store.importOrMergeSharedTrip(
                payload: payload,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName,
                newMemberColor: newMemberColor
            )
            await refreshUiState()
            onJoined(groupId)
            await syncCoordinator.onJoinedViaLink(
                groupId: groupId,
                shareToken: payload.shareToken,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName,
                newMemberColor: newMemberColor
            )
        }
    }

    private func updatePreferences(_ preferences: UserPreferences) {
        Task {
            await store.updatePreferences(preferences)
            await refreshUiState()
            await syncCoordinator.onUserProfileUpdated(preferences)
        }
    }
}
