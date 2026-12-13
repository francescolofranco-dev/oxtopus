import Foundation
import OxtopusCore

actor TripSyncCoordinator {
    private let store: OxtopusLocalStore
    private let backend: CloudBackendClient
    private let onStateChanged: @Sendable () async -> Void
    private let onConnectionChanged: @Sendable (Bool) async -> Void

    private var cachedUid: String?
    private var observerTasks: [String: (id: UUID, task: Task<Void, Never>)] = [:]
    private var lastSyncedDisplayName: String?
    private var lastSyncedAvatarStoragePath: String?

    init(
        store: OxtopusLocalStore,
        backend: CloudBackendClient,
        onConnectionChanged: @escaping @Sendable (Bool) async -> Void,
        onStateChanged: @escaping @Sendable () async -> Void
    ) {
        self.store = store
        self.backend = backend
        self.onConnectionChanged = onConnectionChanged
        self.onStateChanged = onStateChanged
    }

    func start() async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn() else { return }
        await onConnectionChanged(true)

        let prefsRecord = await store.getPreferencesRecord()
        let prefs = UserPreferences(
            userName: prefsRecord.userName,
            userEmail: prefsRecord.userEmail,
            avatarPhotoPath: prefsRecord.avatarPhotoPath,
            themeMode: ThemeMode.fromName(prefsRecord.themeMode),
            simplifyDebts: prefsRecord.simplifyDebts,
            defaultSplitType: SplitType.fromName(prefsRecord.defaultSplitType),
            pushNotificationsEnabled: prefsRecord.pushNotificationsEnabled,
            emailNotificationsEnabled: prefsRecord.emailNotificationsEnabled,
            pushNotificationPreferences: prefsRecord.pushNotificationPreferences,
            emailNotificationPreferences: prefsRecord.emailNotificationPreferences
        )

        if prefs.pushNotificationsEnabled,
           let fcmToken = await backend.getCurrentFcmToken() {
            await backend.registerFcmToken(uid: uid, token: fcmToken)
        }

        await syncUserProfileInternal(uid: uid, preferences: prefs, avatarStoragePath: prefsRecord.avatarStoragePath)
        let trimmedName = prefs.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        lastSyncedDisplayName = trimmedName.isEmpty ? "Friend" : trimmedName
        lastSyncedAvatarStoragePath = prefsRecord.avatarStoragePath

        let groups = await store.getAllGroupRecords()
        for group in groups where group.shareToken.count >= 10 {
            ensureObservingTrip(shareToken: group.shareToken)
            if await backend.tripExists(shareToken: group.shareToken) == false {
                await pushFullGroupInternal(uid: uid, groupId: group.id)
            }
        }
    }

    func onAppForegrounded(fallbackFcmToken: String? = nil) async {
        guard backend.isAvailable else { return }
        if cachedUid == nil {
            await start()
            return
        }
        guard let uid = await ensureSignedIn() else { return }
        let prefsRecord = await store.getPreferencesRecord()
        if prefsRecord.pushNotificationsEnabled {
            if let fallbackFcmToken, !fallbackFcmToken.isEmpty {
                await backend.registerFcmToken(uid: uid, token: fallbackFcmToken)
            }
            if let fcmToken = await backend.getCurrentFcmToken() {
                await backend.registerFcmToken(uid: uid, token: fcmToken)
            }
        }
        let groups = await store.getAllGroupRecords()
        for group in groups where group.shareToken.count >= 10 {
            ensureObservingTrip(shareToken: group.shareToken)
        }
    }

    func registerFcmToken(_ token: String) async {
        guard backend.isAvailable, !token.isEmpty else { return }
        guard let uid = await ensureSignedIn() else { return }
        await backend.registerFcmToken(uid: uid, token: token)
    }

    func refreshFcmToken() async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn() else { return }
        if let fcmToken = await backend.getCurrentFcmToken() {
            await backend.registerFcmToken(uid: uid, token: fcmToken)
        }
    }

    func onGroupSaved(groupId: Int64, isNewTrip: Bool = false) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              var group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }

        if (group.customPhotoPath ?? "").isEmpty, !(group.coverPhotoStoragePath ?? "").isEmpty {
            await store.updateGroupCoverPaths(groupId: groupId, customPhotoPath: nil, coverStoragePath: nil)
            if let refreshed = await store.getGroupRecord(id: groupId) {
                group = refreshed
            }
        }

        let shouldPushFull: Bool
        if isNewTrip {
            shouldPushFull = true
        } else {
            shouldPushFull = (await backend.tripExists(shareToken: group.shareToken)) == false
        }
        if shouldPushFull {
            await pushFullGroupInternal(uid: uid, groupId: groupId)
        } else {
            await pushTripMetadataInternal(uid: uid, group: group)
            await pushRecentActivityLogsInternal(uid: uid, shareToken: group.shareToken, groupId: groupId, limit: 3)
        }

        if let localPath = group.customPhotoPath, !localPath.isEmpty,
           (group.coverPhotoStoragePath ?? "").isEmpty,
           let compressed = PhotoStorageService.compressFileToMaxBytes(sourcePath: localPath, maxBytes: CloudStoragePaths.maxCoverBytes) {
            let storagePath = CloudStoragePaths.coverPath(shareToken: group.shareToken, fileId: UUID().uuidString.lowercased())
            if await backend.uploadCompressedPhoto(storagePath: storagePath, jpegBytes: compressed) {
                await store.updateGroupCoverPaths(groupId: groupId, customPhotoPath: localPath, coverStoragePath: storagePath)
                if let updatedGroup = await store.getGroupRecord(id: groupId) {
                    await pushTripMetadataInternal(uid: uid, group: updatedGroup)
                }
            }
        }

        ensureObservingTrip(shareToken: group.shareToken)
    }

    func onExpenseSaved(groupId: Int64, expenseId: Int64, silentUpdate: Bool = false) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }

        if (await backend.tripExists(shareToken: group.shareToken)) == false {
            await pushFullGroupInternal(uid: uid, groupId: groupId)
        } else {
            await pushTripMetadataInternal(uid: uid, group: group)
        }
        await pushExpenseInternal(uid: uid, groupId: groupId, expenseId: expenseId, silentUpdate: silentUpdate)
        await pushRecentActivityLogsInternal(uid: uid, shareToken: group.shareToken, groupId: groupId, limit: 5)
        ensureObservingTrip(shareToken: group.shareToken)
    }

    private func pushExpenseInternal(
        uid: String,
        groupId: Int64,
        expenseId: Int64,
        silentUpdate: Bool = false
    ) async {
        guard let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10,
              var expense = await store.getExpenseRecord(id: expenseId) else { return }

        if let localPath = expense.receiptPhotoPath, !localPath.isEmpty,
           (expense.receiptPhotoStoragePath ?? "").isEmpty,
           let compressed = PhotoStorageService.compressFileToMaxBytes(sourcePath: localPath, maxBytes: CloudStoragePaths.maxReceiptBytes) {
            let storagePath = CloudStoragePaths.receiptPath(
                shareToken: group.shareToken,
                expenseSyncKey: expense.syncKey,
                fileId: UUID().uuidString.lowercased()
            )
            if await backend.uploadCompressedPhoto(storagePath: storagePath, jpegBytes: compressed) {
                await store.updateExpenseReceiptPaths(expenseId: expenseId, receiptPhotoPath: localPath, receiptStoragePath: storagePath)
                if let refreshed = await store.getExpenseRecord(id: expenseId) {
                    expense = refreshed
                }
            }
        } else if (expense.receiptPhotoPath ?? "").isEmpty, !(expense.receiptPhotoStoragePath ?? "").isEmpty {
            await store.updateExpenseReceiptPaths(expenseId: expenseId, receiptPhotoPath: nil, receiptStoragePath: nil)
            if let refreshed = await store.getExpenseRecord(id: expenseId) {
                expense = refreshed
            }
        }

        let members = await store.getMembersForGroup(groupId: groupId)
        let syncById = Dictionary(uniqueKeysWithValues: members.map { ($0.id, $0.syncKey) })
        let resolvedPayerSyncKey: String?
        if let fromGroup = syncById[expense.paidByMemberId] {
            resolvedPayerSyncKey = fromGroup
        } else {
            resolvedPayerSyncKey = await store.getMemberRecord(id: expense.paidByMemberId)?.syncKey
        }
        guard let payerSyncKey = resolvedPayerSyncKey else {
            return
        }

        let actorName = await store.resolveActorName(identityMemberId: group.identityMemberId)
        let cloudExpense = CloudExpenseDoc(
            syncKey: expense.syncKey,
            description: expense.description,
            totalAmountCents: expense.totalAmountCents,
            paidByMemberSyncKey: payerSyncKey,
            splitType: expense.splitType,
            categoryIconKey: expense.categoryIconKey,
            isSettlement: expense.isSettlement,
            createdAtEpochMs: expense.createdAtEpochMs,
            updatedAtEpochMs: expense.updatedAtEpochMs,
            notes: expense.notes,
            splits: expense.splits.compactMap { split in
                guard let sync = syncById[split.memberId] else { return nil }
                return CloudSplitDoc(memberSyncKey: sync, owedAmountCents: split.owedAmountCents)
            }.sorted { $0.memberSyncKey < $1.memberSyncKey },
            receiptPhotoStoragePath: expense.receiptPhotoStoragePath,
            deleted: false,
            actorUid: uid,
            actorName: actorName,
            currencyCode: expense.currencyCode,
            silentUpdate: silentUpdate
        )

        await backend.pushExpense(shareToken: group.shareToken, expense: cloudExpense)
    }

    func onExpenseDeleted(
        shareToken: String,
        deletedExpense: ExpenseRecord,
        paidByMemberSyncKey: String,
        actorName: String
    ) async {
        guard backend.isAvailable, shareToken.count >= 10 else { return }
        guard let uid = await ensureSignedIn() else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)
        let cloudExpense = CloudExpenseDoc(
            syncKey: deletedExpense.syncKey,
            description: deletedExpense.description,
            totalAmountCents: deletedExpense.totalAmountCents,
            paidByMemberSyncKey: paidByMemberSyncKey,
            splitType: deletedExpense.splitType,
            categoryIconKey: deletedExpense.categoryIconKey,
            isSettlement: deletedExpense.isSettlement,
            createdAtEpochMs: deletedExpense.createdAtEpochMs,
            updatedAtEpochMs: now,
            notes: deletedExpense.notes,
            splits: [],
            receiptPhotoStoragePath: deletedExpense.receiptPhotoStoragePath,
            deleted: true,
            deletedByUid: uid,
            deletedByName: actorName,
            actorUid: uid,
            actorName: actorName,
            currencyCode: deletedExpense.currencyCode
        )
        await backend.softDeleteExpense(shareToken: shareToken, expense: cloudExpense, actorUid: uid, actorName: actorName)
        if deletedExpense.isSettlement,
           let group = await store.getGroupRecord(id: deletedExpense.groupId) {
            await pushTripMetadataInternal(uid: uid, group: group)
        }
        await pushRecentActivityLogsInternal(uid: uid, shareToken: shareToken, groupId: deletedExpense.groupId, limit: 5)
    }

    func onTripSettlementChanged(groupId: Int64) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }
        await pushTripMetadataInternal(uid: uid, group: group)
        await pushRecentActivityLogsInternal(uid: uid, shareToken: group.shareToken, groupId: groupId, limit: 5)
    }

    func onTripSettled(groupId: Int64, settlementExpenseIds: [Int64]) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }
        if (await backend.tripExists(shareToken: group.shareToken)) == false {
            await pushFullGroupInternal(uid: uid, groupId: groupId)
            ensureObservingTrip(shareToken: group.shareToken)
            return
        }
        for expenseId in settlementExpenseIds {
            await pushExpenseInternal(uid: uid, groupId: groupId, expenseId: expenseId, silentUpdate: false)
        }
        await pushTripMetadataInternal(uid: uid, group: group)
        await pushRecentActivityLogsInternal(uid: uid, shareToken: group.shareToken, groupId: groupId, limit: 5)
        ensureObservingTrip(shareToken: group.shareToken)
    }

    func onCurrencyConverted(groupId: Int64, updatedExpenseIds: [Int64]) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }
        if (await backend.tripExists(shareToken: group.shareToken)) == false {
            await pushFullGroupInternal(uid: uid, groupId: groupId)
            ensureObservingTrip(shareToken: group.shareToken)
            return
        }
        await pushTripMetadataInternal(uid: uid, group: group)
        for expenseId in updatedExpenseIds {
            await pushExpenseInternal(uid: uid, groupId: groupId, expenseId: expenseId, silentUpdate: true)
        }
        await pushRecentActivityLogsInternal(uid: uid, shareToken: group.shareToken, groupId: groupId, limit: 5)
        ensureObservingTrip(shareToken: group.shareToken)
    }

    func onMemberRemoved(groupId: Int64, shareToken: String, memberSyncKey: String) async {
        guard backend.isAvailable, shareToken.count >= 10, !memberSyncKey.isEmpty else { return }
        guard let uid = await ensureSignedIn() else { return }
        await backend.removeMember(shareToken: shareToken, memberSyncKey: memberSyncKey)
        await pushRecentActivityLogsInternal(uid: uid, shareToken: shareToken, groupId: groupId, limit: 3)
    }

    func onGroupLeft(shareToken: String) async {
        guard backend.isAvailable, shareToken.count >= 10 else { return }
        stopObservingTrip(shareToken: shareToken)
        guard await ensureSignedIn() != nil else { return }
        await backend.leaveTrip(shareToken: shareToken)
    }

    func onGroupDeleted(shareToken: String) async {
        guard backend.isAvailable, shareToken.count >= 10 else { return }
        stopObservingTrip(shareToken: shareToken)
        guard await ensureSignedIn() != nil else { return }
        await backend.deleteTrip(shareToken: shareToken)
    }

    func onUserProfileUpdated(_ preferences: UserPreferences) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn() else { return }
        var avatarStoragePath = await store.getPreferencesRecord().avatarStoragePath

        if let localPath = preferences.avatarPhotoPath, !localPath.isEmpty,
           (avatarStoragePath ?? "").isEmpty {
            if let compressed = PhotoStorageService.compressFileToMaxBytes(sourcePath: localPath, maxBytes: CloudStoragePaths.maxAvatarBytes) {
                let candidatePath = CloudStoragePaths.avatarPath(uid: uid, fileId: UUID().uuidString.lowercased())
                if await backend.uploadCompressedPhoto(storagePath: candidatePath, jpegBytes: compressed) {
                    avatarStoragePath = candidatePath
                    await store.updateUserAvatarStoragePath(candidatePath)
                    if let me = await store.getCurrentUserRecord() {
                        await store.updateMemberAvatarPaths(memberId: me.id, avatarPhotoPath: localPath, avatarStoragePath: candidatePath)
                    }
                }
            }
        } else if (preferences.avatarPhotoPath ?? "").isEmpty, avatarStoragePath != nil {
            avatarStoragePath = nil
            await store.updateUserAvatarStoragePath(nil)
            if let me = await store.getCurrentUserRecord() {
                await store.updateMemberAvatarPaths(memberId: me.id, avatarPhotoPath: nil, avatarStoragePath: nil)
            }
        }

        await syncUserProfileInternal(uid: uid, preferences: preferences, avatarStoragePath: avatarStoragePath)
        if preferences.pushNotificationsEnabled,
           let fcmToken = await backend.getCurrentFcmToken() {
            await backend.registerFcmToken(uid: uid, token: fcmToken)
        }

        let cleanName = preferences.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedName = cleanName.isEmpty ? "Friend" : cleanName
        let memberFieldsChanged =
            lastSyncedDisplayName != resolvedName || lastSyncedAvatarStoragePath != avatarStoragePath
        lastSyncedDisplayName = resolvedName
        lastSyncedAvatarStoragePath = avatarStoragePath

        guard memberFieldsChanged else { return }

        let currentUser = await store.getCurrentUserRecord()
        let groups = await store.getAllGroupRecords()
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)
        for group in groups where group.shareToken.count >= 10 {
            let identityId = group.identityMemberId ?? currentUser?.id
            let members = await store.getMembersForGroup(groupId: group.id)
            guard let identityMember = members.first(where: { $0.id == identityId }) else { continue }
            await backend.upsertMember(
                shareToken: group.shareToken,
                member: CloudMemberDoc(
                    syncKey: identityMember.syncKey,
                    name: cleanName.isEmpty ? identityMember.name : cleanName,
                    avatarColorKey: identityMember.avatarColorKey,
                    avatarStoragePath: avatarStoragePath,
                    claimedByUid: uid,
                    updatedAtEpochMs: now
                )
            )
        }
    }

    func onIdentitySwitched(
        groupId: Int64,
        previousMemberSyncKey: String?,
        newMemberSyncKey: String
    ) async {
        guard backend.isAvailable else { return }
        guard let uid = await ensureSignedIn(),
              let group = await store.getGroupRecord(id: groupId),
              group.shareToken.count >= 10 else { return }

        if let previousMemberSyncKey, !previousMemberSyncKey.isEmpty, previousMemberSyncKey != newMemberSyncKey {
            await backend.clearMemberClaim(shareToken: group.shareToken, memberSyncKey: previousMemberSyncKey)
        }
        let members = await store.getMembersForGroup(groupId: groupId)
        guard let newMember = members.first(where: { $0.syncKey == newMemberSyncKey }) else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)
        await backend.upsertMember(
            shareToken: group.shareToken,
            member: CloudMemberDoc(
                syncKey: newMember.syncKey,
                name: newMember.name,
                avatarColorKey: newMember.avatarColorKey,
                avatarStoragePath: newMember.avatarStoragePath,
                claimedByUid: uid,
                updatedAtEpochMs: now
            )
        )
    }

    func onJoinedViaLink(
        groupId: Int64,
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor
    ) async {
        guard backend.isAvailable, shareToken.count >= 10 else {
            await store.recordLocalMemberJoined(
                groupId: groupId,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName
            )
            await onStateChanged()
            return
        }
        guard let uid = await ensureSignedIn() else {
            await store.recordLocalMemberJoined(
                groupId: groupId,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName
            )
            await onStateChanged()
            return
        }
        let group = await store.getGroupRecord(id: groupId)
        var newMemberSyncKey: String?
        if claimedMemberSyncKey == nil,
           let newMemberName, !newMemberName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
           let identityId = group?.identityMemberId {
            newMemberSyncKey = await store.getMemberRecord(id: identityId)?.syncKey
        }

        let joinResult = await backend.joinTrip(
            shareToken: shareToken,
            claimedMemberSyncKey: claimedMemberSyncKey,
            newMemberName: newMemberName,
            newMemberColor: newMemberColor.rawValue,
            newMemberSyncKey: newMemberSyncKey
        )
        switch joinResult {
        case .success(let remoteSnapshot):
            await applyRemoteSnapshotAndDownloadPhotos(remoteSnapshot)
        case .notFound:
            await store.recordLocalMemberJoined(
                groupId: groupId,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName
            )
            await onStateChanged()
            await pushFullGroupInternal(uid: uid, groupId: groupId)
        case .error:
            await store.recordLocalMemberJoined(
                groupId: groupId,
                claimedMemberSyncKey: claimedMemberSyncKey,
                newMemberName: newMemberName
            )
            await onStateChanged()
        }
        ensureObservingTrip(shareToken: shareToken)
    }

    private func pushRecentActivityLogsInternal(
        uid: String,
        shareToken: String,
        groupId: Int64,
        limit: Int
    ) async {
        let recent = await store.getRecentActivityLogsForGroup(groupId: groupId, limit: limit)
        for log in recent {
            await backend.pushActivityLog(shareToken: shareToken, log: toCloudDoc(log, uid: uid))
        }
    }

    private func toCloudDoc(_ record: TripActivityLogRecord, uid: String?) -> CloudActivityLogDoc {
        CloudActivityLogDoc(
            syncKey: record.syncKey,
            eventType: record.eventType,
            actorMemberSyncKey: record.actorMemberSyncKey,
            actorUid: uid,
            actorName: record.actorName,
            title: record.title,
            detail: record.detail,
            amountCents: record.amountCents,
            currencyCode: record.currencyCode,
            relatedExpenseSyncKey: record.relatedExpenseSyncKey,
            createdAtEpochMs: record.createdAtEpochMs
        )
    }

    // MARK: - Private Helpers

    private func ensureSignedIn() async -> String? {
        if let cachedUid { return cachedUid }
        let uid = await backend.ensureSignedIn()
        if let uid {
            cachedUid = uid
            await onConnectionChanged(true)
        }
        return uid
    }

    private func syncUserProfileInternal(uid: String, preferences: UserPreferences, avatarStoragePath: String?) async {
        let trimmedName = preferences.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        await backend.syncUserProfile(
            CloudUserProfile(
                uid: uid,
                displayName: trimmedName.isEmpty ? "Friend" : trimmedName,
                email: preferences.userEmail.trimmingCharacters(in: .whitespacesAndNewlines),
                avatarStoragePath: avatarStoragePath,
                pushNotificationsEnabled: preferences.pushNotificationsEnabled,
                emailNotificationsEnabled: preferences.emailNotificationsEnabled,
                pushNotificationPreferences: preferences.pushNotificationPreferences.toWireDictionary(),
                emailNotificationPreferences: preferences.emailNotificationPreferences.toWireDictionary()
            )
        )
    }

    private func pushTripMetadataInternal(uid: String, group: ExpenseGroupRecord) async {
        let actorName = await store.resolveActorName(identityMemberId: group.identityMemberId)
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)
        await backend.pushTripMetadata(
            CloudTripDoc(
                shareToken: group.shareToken,
                name: group.name,
                iconKey: group.iconKey,
                colorKey: group.colorKey,
                currencyCode: group.currencyCode,
                simplifyDebts: group.simplifyDebts,
                isManuallySettled: group.isManuallySettled,
                coverPhotoStoragePath: group.coverPhotoStoragePath,
                createdAtEpochMs: group.createdAtEpochMs,
                updatedAtEpochMs: now,
                memberUids: [uid],
                lastActorUid: uid,
                lastActorName: actorName
            ),
            actorUid: uid
        )
    }

    private func pushFullGroupInternal(uid: String, groupId: Int64) async {
        guard let group = await store.getGroupRecord(id: groupId), group.shareToken.count >= 10 else { return }
        let members = await store.getMembersForGroup(groupId: groupId)
        let prefsAvatarStoragePath = await store.getPreferencesRecord().avatarStoragePath
        let currentUser = await store.getCurrentUserRecord()
        let identityId = group.identityMemberId ?? currentUser?.id
        let actorName = await store.resolveActorName(identityMemberId: identityId)
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)

        let membersById = Dictionary(uniqueKeysWithValues: members.map { ($0.id, $0) })
        let cloudMembers = members.map { m in
            let isSelfInTrip = m.id == identityId || m.isCurrentUser
            return CloudMemberDoc(
                syncKey: m.syncKey,
                name: m.name,
                avatarColorKey: m.avatarColorKey,
                avatarStoragePath: isSelfInTrip ? (prefsAvatarStoragePath ?? m.avatarStoragePath) : m.avatarStoragePath,
                claimedByUid: isSelfInTrip ? uid : nil,
                updatedAtEpochMs: now
            )
        }

        let expenses = await store.getExpensesForGroup(groupId: groupId)
        let cloudExpenses: [CloudExpenseDoc] = expenses.compactMap { exp in
            guard let payerSyncKey = membersById[exp.paidByMemberId]?.syncKey else { return nil }
            return CloudExpenseDoc(
                syncKey: exp.syncKey,
                description: exp.description,
                totalAmountCents: exp.totalAmountCents,
                paidByMemberSyncKey: payerSyncKey,
                splitType: exp.splitType,
                categoryIconKey: exp.categoryIconKey,
                isSettlement: exp.isSettlement,
                createdAtEpochMs: exp.createdAtEpochMs,
                updatedAtEpochMs: exp.updatedAtEpochMs,
                notes: exp.notes,
                splits: exp.splits.compactMap { split in
                    guard let sync = membersById[split.memberId]?.syncKey else { return nil }
                    return CloudSplitDoc(memberSyncKey: sync, owedAmountCents: split.owedAmountCents)
                }.sorted { $0.memberSyncKey < $1.memberSyncKey },
                receiptPhotoStoragePath: exp.receiptPhotoStoragePath,
                deleted: false,
                actorUid: uid,
                actorName: actorName,
                currencyCode: exp.currencyCode
            )
        }

        let cloudTrip = CloudTripDoc(
            shareToken: group.shareToken,
            name: group.name,
            iconKey: group.iconKey,
            colorKey: group.colorKey,
            currencyCode: group.currencyCode,
            simplifyDebts: group.simplifyDebts,
            isManuallySettled: group.isManuallySettled,
            coverPhotoStoragePath: group.coverPhotoStoragePath,
            createdAtEpochMs: group.createdAtEpochMs,
            updatedAtEpochMs: now,
            memberUids: [uid],
            lastActorUid: uid,
            lastActorName: actorName
        )

        let activityLogs = await store.getActivityLogsForGroup(groupId: groupId)
        let cloudActivityLogs = activityLogs.map { toCloudDoc($0, uid: uid) }

        await backend.pushTripSnapshot(
            CloudTripSnapshot(
                trip: cloudTrip,
                members: cloudMembers,
                expenses: cloudExpenses,
                activityLogs: cloudActivityLogs
            ),
            actorUid: uid
        )
    }

    private func ensureObservingTrip(shareToken: String) {
        guard observerTasks[shareToken] == nil else { return }
        let taskId = UUID()
        let task = Task { [weak self] in
            guard let self else { return }
            let backoffSeconds: [UInt64] = [2, 5, 10]
            var failedAttempts = 0
            while !Task.isCancelled,
                  self.backend.isAvailable,
                  await self.store.getGroupRecord(shareToken: shareToken) != nil {
                let stream = self.backend.observeTrip(shareToken: shareToken)
                for await snapshot in stream {
                    failedAttempts = 0
                    await self.applyRemoteSnapshotAndDownloadPhotos(snapshot)
                }
                if Task.isCancelled || failedAttempts >= backoffSeconds.count {
                    break
                }
                let delaySeconds = backoffSeconds[failedAttempts]
                failedAttempts += 1
                try? await Task.sleep(for: .seconds(delaySeconds))
            }
            await self.clearObserverTask(shareToken: shareToken, id: taskId)
        }
        observerTasks[shareToken] = (id: taskId, task: task)
    }

    private func clearObserverTask(shareToken: String, id: UUID) {
        if observerTasks[shareToken]?.id == id {
            observerTasks.removeValue(forKey: shareToken)
        }
    }

    private func stopObservingTrip(shareToken: String) {
        observerTasks.removeValue(forKey: shareToken)?.task.cancel()
    }

    private func applyRemoteSnapshotAndDownloadPhotos(_ snapshot: CloudTripSnapshot) async {
        let pending = await store.applyRemoteSnapshot(snapshot, currentUid: cachedUid) { storagePath in
            PhotoStorageService.existingCachedCloudPhotoPath(storagePath: storagePath)
        }
        await onStateChanged()

        for item in pending {
            Task { [weak self] in
                guard let self else { return }
                let targetURL = PhotoStorageService.cachedCloudPhotoURL(storagePath: item.storagePath)
                if await self.backend.downloadPhotoToFile(storagePath: item.storagePath, targetURL: targetURL) {
                    switch item.kind {
                    case .memberAvatar(let memberId):
                        await self.store.updateMemberAvatarPaths(
                            memberId: memberId,
                            avatarPhotoPath: targetURL.path,
                            avatarStoragePath: item.storagePath
                        )
                    case .groupCover(let groupId):
                        await self.store.updateGroupCoverPaths(
                            groupId: groupId,
                            customPhotoPath: targetURL.path,
                            coverStoragePath: item.storagePath
                        )
                    case .expenseReceipt(let expenseId):
                        await self.store.updateExpenseReceiptPaths(
                            expenseId: expenseId,
                            receiptPhotoPath: targetURL.path,
                            receiptStoragePath: item.storagePath
                        )
                    }
                    await self.onStateChanged()
                }
            }
        }
    }
}
