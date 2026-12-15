import Foundation

public struct PendingPhotoDownload: Sendable {
    public let storagePath: String
    public let kind: Kind

    public enum Kind: Sendable {
        case memberAvatar(memberId: Int64)
        case groupCover(groupId: Int64)
        case expenseReceipt(expenseId: Int64)
    }

    public init(storagePath: String, kind: Kind) {
        self.storagePath = storagePath
        self.kind = kind
    }
}

public actor OxtopusLocalStore {
    public static let defaultUserName = "You"

    private let storageURL: URL?
    private var snapshot: OxtopusDatabaseSnapshot

    public init(storageURL: URL? = nil) {
        self.storageURL = storageURL
        if let url = storageURL,
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode(OxtopusDatabaseSnapshot.self, from: data) {
            self.snapshot = decoded
        } else {
            self.snapshot = OxtopusDatabaseSnapshot()
        }
    }

    public init(initialSnapshot: OxtopusDatabaseSnapshot) {
        self.storageURL = nil
        self.snapshot = initialSnapshot
    }

    public static func defaultStorageURL() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent("Oxtopus", isDirectory: true)
            .appendingPathComponent("oxtopus_db.json")
    }

    private func persist() {
        guard let url = storageURL else { return }
        do {
            try FileManager.default.createDirectory(
                at: url.deletingLastPathComponent(),
                withIntermediateDirectories: true
            )
            let data = try JSONEncoder().encode(snapshot)
            try data.write(to: url, options: .atomic)
        } catch {
            // Keep in-memory state consistent even if disk write fails transiently
        }
    }

    private static func nowEpochMs() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000.0)
    }

    // MARK: - Seeding & Projection

    public func ensureSeeded() {
        if snapshot.members.isEmpty {
            let currentUser = MemberRecord(
                id: allocateMemberId(),
                name: snapshot.preferences.userName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    ? Self.defaultUserName
                    : snapshot.preferences.userName,
                isCurrentUser: true,
                avatarColorKey: "SAND",
                syncKey: InviteLinkCodec.generateCompactSyncKey()
            )
            snapshot.members = [currentUser]
            snapshot.groups = []
            snapshot.expenses = []
            persist()
        }
    }

    public func buildUiState(isCloudSyncConnected: Bool = false) -> OxtopusUiState {
        if snapshot.members.isEmpty {
            return OxtopusUiState(isLoaded: false, isCloudSyncConnected: isCloudSyncConnected)
        }

        let preferences = mapPreferences(snapshot.preferences)
        let defaultCurrentUserId = snapshot.members.first(where: { $0.isCurrentUser })?.id ?? snapshot.members[0].id

        var groupsById: [Int64: ExpenseGroupRecord] = [:]
        var groupMemberIds: [Int64: [Int64]] = [:]
        var identityMemberIdByGroup: [Int64: Int64] = [:]
        var simplifyDebtsByGroup: [Int64: Bool] = [:]

        for group in snapshot.groups {
            groupsById[group.id] = group
            groupMemberIds[group.id] = group.memberIds
            if let candidateId = group.identityMemberId, group.memberIds.contains(candidateId) {
                identityMemberIdByGroup[group.id] = candidateId
            } else {
                identityMemberIdByGroup[group.id] = defaultCurrentUserId
            }
            simplifyDebtsByGroup[group.id] = group.simplifyDebts
        }

        let claimedSelfIds = Set(identityMemberIdByGroup.values)
        let members: [Member] = snapshot.members.map { entity in
            let isClaimedSelf = claimedSelfIds.contains(entity.id) &&
                entity.name.caseInsensitiveCompare(preferences.userName) == .orderedSame
            return Member(
                id: entity.id,
                name: entity.name,
                isCurrentUser: entity.isCurrentUser,
                avatarColorKey: GroupThemeColor.fromName(entity.avatarColorKey, default: .sand),
                syncKey: entity.syncKey,
                avatarPhotoPath: (entity.isCurrentUser || isClaimedSelf)
                    ? (preferences.avatarPhotoPath ?? entity.avatarPhotoPath)
                    : entity.avatarPhotoPath
            )
        }

        let membersById = Dictionary(uniqueKeysWithValues: members.map { ($0.id, $0) })
        let currentUser = members.first(where: { $0.isCurrentUser }) ?? members[0]

        var entriesByGroup: [Int64: [LedgerEntry]] = [:]
        for exp in snapshot.expenses {
            let groupFallback = groupsById[exp.groupId]?.currencyCode ?? "EUR"
            let expCurrency = CurrencyOption.fromCode(exp.currencyCode ?? groupFallback)
            let entry = LedgerEntry(
                id: exp.id,
                groupId: exp.groupId,
                paidByMemberId: exp.paidByMemberId,
                totalAmountCents: exp.totalAmountCents,
                isSettlement: exp.isSettlement,
                splits: exp.splits.map { LedgerSplit(memberId: $0.memberId, owedAmountCents: $0.owedAmountCents) },
                currency: expCurrency
            )
            entriesByGroup[exp.groupId, default: []].append(entry)
        }

        let ledger = BalanceCalculator.computeGlobalLedger(
            groupMembers: groupMemberIds,
            entriesByGroup: entriesByGroup,
            membersById: membersById,
            currentUserId: currentUser.id,
            simplifyDebts: preferences.simplifyDebts,
            identityMemberIdByGroup: identityMemberIdByGroup,
            simplifyDebtsByGroup: simplifyDebtsByGroup
        )

        let sortedExpenses = snapshot.expenses.sorted {
            if $0.createdAtEpochMs != $1.createdAtEpochMs {
                return $0.createdAtEpochMs > $1.createdAtEpochMs
            }
            return $0.id > $1.id
        }

        let allActivities: [ActivityItemUiModel] = sortedExpenses.map { expense in
            let group = groupsById[expense.groupId]
            let groupName = group?.name ?? "Trip"
            let tripCurrency = CurrencyOption.fromCode(expense.currencyCode ?? group?.currencyCode ?? "EUR")
            let groupIdentityId = identityMemberIdByGroup[expense.groupId] ?? currentUser.id
            let payer = membersById[expense.paidByMemberId]
            let payerName = payer?.name ?? "Another member"

            let ledgerEntry = LedgerEntry(
                id: expense.id,
                groupId: expense.groupId,
                paidByMemberId: expense.paidByMemberId,
                totalAmountCents: expense.totalAmountCents,
                isSettlement: expense.isSettlement,
                splits: expense.splits.map { LedgerSplit(memberId: $0.memberId, owedAmountCents: $0.owedAmountCents) }
            )
            let deltaCents = BalanceCalculator.transactionDeltaForMember(entry: ledgerEntry, memberId: groupIdentityId)

            let paidByLabel: String
            if expense.isSettlement {
                let receiverId = expense.splits.first?.memberId
                let receiverName = receiverId.flatMap { membersById[$0]?.firstName } ?? "member"
                if expense.paidByMemberId == groupIdentityId {
                    paidByLabel = "You paid \(receiverName)"
                } else if receiverId == groupIdentityId {
                    paidByLabel = "\(payer?.firstName ?? payerName) paid you"
                } else {
                    paidByLabel = "\(payer?.firstName ?? payerName) paid \(receiverName)"
                }
            } else {
                paidByLabel = expense.paidByMemberId == groupIdentityId ? "You paid" : "\(payerName) paid"
            }

            let shares = expense.splits.compactMap { split -> MemberShareDetail? in
                guard let member = membersById[split.memberId] else { return nil }
                return MemberShareDetail(member: member, owedAmountCents: split.owedAmountCents)
            }

            return ActivityItemUiModel(
                id: expense.id,
                groupId: expense.groupId,
                groupName: groupName,
                description: expense.description,
                totalAmountCents: expense.totalAmountCents,
                currentUserDeltaCents: deltaCents,
                paidByMemberId: expense.paidByMemberId,
                paidByName: payerName,
                paidByLabel: paidByLabel,
                splitType: SplitType.fromName(expense.splitType),
                categoryIcon: expense.isSettlement ? .check : IconKey.fromName(expense.categoryIconKey, default: .receipt),
                isSettlement: expense.isSettlement,
                createdAtEpochMs: expense.createdAtEpochMs,
                notes: expense.notes,
                shares: shares,
                syncKey: expense.syncKey,
                currency: tripCurrency,
                receiptPhotoPath: expense.receiptPhotoPath
            )
        }

        let activitiesByGroup = Dictionary(grouping: allActivities, by: \.groupId)

        let groupSummaries: [GroupSummary] = snapshot.groups.map { g in
            let gMembers = g.memberIds.compactMap { membersById[$0] }
            let identityId = identityMemberIdByGroup[g.id] ?? currentUser.id
            let identityName = membersById[identityId]?.name ?? currentUser.name
            let groupActivities = activitiesByGroup[g.id] ?? []
            let nonSettlement = groupActivities.filter { !$0.isSettlement }
            let totalSpentCents = nonSettlement.reduce(Int64(0)) { $0 + $1.totalAmountCents }
            let youPaidCents = nonSettlement
                .filter { $0.paidByMemberId == identityId }
                .reduce(Int64(0)) { $0 + $1.totalAmountCents }
            let expenseCount = groupActivities.count
            let groupTransfers = ledger.groupSuggestedTransfers[g.id] ?? []
            let latestActivityEpochMs = max(
                g.createdAtEpochMs,
                groupActivities.map(\.createdAtEpochMs).max() ?? 0
            )
            let dateRangeLabel = TripDateFormatter.formatTripDateRange(
                createdAtEpochMs: g.createdAtEpochMs,
                activityEpochs: groupActivities.map(\.createdAtEpochMs)
            )
            let isSettled = BalanceCalculator.isGroupSettled(
                expenseCount: expenseCount,
                suggestedTransfers: groupTransfers,
                memberCount: gMembers.count,
                isManuallySettled: g.isManuallySettled
            )
            let gCurrency = CurrencyOption.fromCode(g.currencyCode)
            var totalSpentByCurrency: [CurrencyOption: Int64] = [:]
            var youPaidByCurrency: [CurrencyOption: Int64] = [:]
            for act in nonSettlement {
                totalSpentByCurrency[act.currency, default: 0] += act.totalAmountCents
                if act.paidByMemberId == identityId {
                    youPaidByCurrency[act.currency, default: 0] += act.totalAmountCents
                }
            }
            let currentUserBalancesByCurrency = ledger.currentUserGroupBalancesByCurrency[g.id] ?? [:]
            var seenCurrencies = Set(groupActivities.map(\.currency))
            seenCurrencies.insert(gCurrency)
            let currenciesUsed = seenCurrencies.sorted { lhs, rhs in
                if lhs == gCurrency && rhs != gCurrency { return true }
                if rhs == gCurrency && lhs != gCurrency { return false }
                return lhs.code < rhs.code
            }
            return GroupSummary(
                id: g.id,
                name: g.name,
                icon: .plane,
                colorTheme: GroupThemeColor.fromName(g.colorKey, default: .mint),
                members: gMembers,
                currentUserBalanceCents: ledger.currentUserGroupBalances[g.id] ?? 0,
                expenseCount: expenseCount,
                shareToken: g.shareToken,
                identityMemberId: identityId,
                identityMemberName: identityName,
                isSettled: isSettled,
                latestActivityEpochMs: latestActivityEpochMs,
                currency: gCurrency,
                simplifyDebts: g.simplifyDebts,
                customPhotoPath: g.customPhotoPath,
                owedToYouCents: ledger.groupOwedToYouCents[g.id] ?? 0,
                youOweCents: ledger.groupYouOweCents[g.id] ?? 0,
                totalSpentCents: totalSpentCents,
                youPaidCents: youPaidCents,
                dateRangeLabel: dateRangeLabel,
                isManuallySettled: g.isManuallySettled,
                totalSpentByCurrency: totalSpentByCurrency,
                youPaidByCurrency: youPaidByCurrency,
                currentUserBalancesByCurrency: currentUserBalancesByCurrency,
                currenciesUsed: currenciesUsed
            )
        }.sorted { lhs, rhs in
            if lhs.latestActivityEpochMs != rhs.latestActivityEpochMs {
                return lhs.latestActivityEpochMs > rhs.latestActivityEpochMs
            }
            return lhs.id > rhs.id
        }

        let recordedLogsByGroup: [Int64: [RecordedTripActivityLog]] = Dictionary(
            grouping: snapshot.activityLogs.map { rec in
                RecordedTripActivityLog(
                    syncKey: rec.syncKey,
                    groupId: rec.groupId,
                    eventType: TripActivityEventType.fromWireKey(rec.eventType),
                    actorMemberSyncKey: rec.actorMemberSyncKey,
                    actorName: rec.actorName,
                    title: rec.title,
                    detail: rec.detail,
                    amountCents: rec.amountCents,
                    currencyCode: rec.currencyCode,
                    relatedExpenseSyncKey: rec.relatedExpenseSyncKey,
                    createdAtEpochMs: rec.createdAtEpochMs
                )
            },
            by: \.groupId
        )

        let groupDetails = Dictionary(uniqueKeysWithValues: groupSummaries.map { summary in
            let groupActivities = activitiesByGroup[summary.id] ?? []
            let tripCreatedAt = groupsById[summary.id]?.createdAtEpochMs ?? 0
            let displayLogs = TripActivityLogHelper.buildDisplayLogs(
                groupId: summary.id,
                tripName: summary.name,
                tripCreatedAtEpochMs: tripCreatedAt,
                tripCurrency: summary.currency,
                members: summary.members,
                identityMemberId: summary.identityMemberId,
                activities: groupActivities,
                recordedLogs: recordedLogsByGroup[summary.id] ?? []
            )
            return (
                summary.id,
                GroupDetailUiModel(
                    summary: summary,
                    memberBalances: ledger.groupNetBalancesByMember[summary.id] ?? [:],
                    suggestedTransfers: ledger.groupSuggestedTransfers[summary.id] ?? [],
                    activities: groupActivities,
                    memberBalancesByCurrency: ledger.groupNetBalancesByCurrency[summary.id] ?? [:],
                    activityLogs: displayLogs
                )
            )
        })

        return OxtopusUiState(
            isLoaded: true,
            isCloudSyncConnected: isCloudSyncConnected,
            preferences: preferences,
            currentUser: currentUser,
            allMembers: members,
            groups: groupSummaries,
            groupDetails: groupDetails
        )
    }

    // MARK: - Queries

    public func getPreferencesRecord() -> UserPreferencesRecord {
        snapshot.preferences
    }

    public func getCurrentUserRecord() -> MemberRecord? {
        snapshot.members.first(where: { $0.isCurrentUser }) ?? snapshot.members.first
    }

    public func getAllGroupRecords() -> [ExpenseGroupRecord] {
        snapshot.groups
    }

    public func getGroupRecord(id: Int64) -> ExpenseGroupRecord? {
        snapshot.groups.first(where: { $0.id == id })
    }

    public func getGroupRecord(shareToken: String) -> ExpenseGroupRecord? {
        snapshot.groups.first(where: { $0.shareToken == shareToken })
    }

    public func getMemberRecord(id: Int64) -> MemberRecord? {
        snapshot.members.first(where: { $0.id == id })
    }

    public func getMembersForGroup(groupId: Int64) -> [MemberRecord] {
        guard let group = getGroupRecord(id: groupId) else { return [] }
        let set = Set(group.memberIds)
        return snapshot.members.filter { set.contains($0.id) }
    }

    public func getExpenseRecord(id: Int64) -> ExpenseRecord? {
        snapshot.expenses.first(where: { $0.id == id })
    }

    public func getExpensesForGroup(groupId: Int64) -> [ExpenseRecord] {
        snapshot.expenses.filter { $0.groupId == groupId }
    }

    public func getActivityLogsForGroup(groupId: Int64) -> [TripActivityLogRecord] {
        snapshot.activityLogs
            .filter { $0.groupId == groupId }
            .sorted { lhs, rhs in
                if lhs.createdAtEpochMs != rhs.createdAtEpochMs {
                    return lhs.createdAtEpochMs > rhs.createdAtEpochMs
                }
                return lhs.id > rhs.id
            }
    }

    public func getRecentActivityLogsForGroup(groupId: Int64, limit: Int) -> [TripActivityLogRecord] {
        Array(getActivityLogsForGroup(groupId: groupId).prefix(max(0, limit)))
    }

    public func recordLocalMemberJoined(
        groupId: Int64,
        claimedMemberSyncKey: String?,
        newMemberName: String?
    ) {
        guard let group = getGroupRecord(id: groupId) else { return }
        let identityMember = group.identityMemberId.flatMap { getMemberRecord(id: $0) }
        let memberSyncKey = claimedMemberSyncKey ?? identityMember?.syncKey
        let trimmedNew = (newMemberName ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let memberName: String = {
            if !trimmedNew.isEmpty { return trimmedNew }
            if let name = identityMember?.name.trimmingCharacters(in: .whitespacesAndNewlines), !name.isEmpty {
                return name
            }
            return resolveActorName(identityMemberId: group.identityMemberId)
        }()
        appendActivityLog(
            groupId: groupId,
            eventType: .memberJoined,
            title: memberName,
            detail: "Joined via invite link",
            createdAtEpochMs: Self.nowEpochMs(),
            actorMemberSyncKeyOverride: memberSyncKey,
            actorNameOverride: memberName
        )
        persist()
    }

    public func getGroupCleanupPhotoPaths(groupId: Int64) -> [String] {
        var paths: [String] = []
        if let cover = getGroupRecord(id: groupId)?.customPhotoPath {
            paths.append(cover)
        }
        for exp in snapshot.expenses where exp.groupId == groupId {
            if let receipt = exp.receiptPhotoPath {
                paths.append(receipt)
            }
        }
        return paths
    }

    // MARK: - Mutations

    @discardableResult
    public func saveGroup(
        groupId: Int64?,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Bool,
        customPhotoPath: String?
    ) -> Int64 {
        let currentUser = getCurrentUserRecord()
        let existing = groupId.flatMap { getGroupRecord(id: $0) }
        let finalMembers: [Int64]
        if let existing, !existing.memberIds.isEmpty {
            finalMembers = existing.memberIds
        } else if let currentUser {
            finalMembers = [currentUser.id]
        } else {
            finalMembers = []
        }

        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedIcon = TripIconResolver.resolveFromName(trimmedName)
        let coverPhotoChanged = existing?.customPhotoPath != customPhotoPath
        let now = Self.nowEpochMs()

        let id = existing?.id ?? allocateGroupId()
        let record = ExpenseGroupRecord(
            id: id,
            name: trimmedName,
            iconKey: resolvedIcon.rawValue,
            colorKey: GroupThemeColor.mint.rawValue,
            createdAtEpochMs: existing?.createdAtEpochMs ?? now,
            shareToken: existing?.shareToken ?? InviteLinkCodec.generateSecureShareToken(),
            identityMemberId: existing?.identityMemberId ?? currentUser?.id,
            currencyCode: currency.code,
            simplifyDebts: simplifyDebts,
            customPhotoPath: customPhotoPath,
            coverPhotoStoragePath: coverPhotoChanged ? nil : existing?.coverPhotoStoragePath,
            isManuallySettled: existing?.isManuallySettled ?? false,
            updatedAtEpochMs: now,
            memberIds: finalMembers
        )

        if let idx = snapshot.groups.firstIndex(where: { $0.id == id }) {
            snapshot.groups[idx] = record
        } else {
            snapshot.groups.append(record)
        }

        if existing == nil {
            appendActivityLog(
                groupId: id,
                eventType: .tripCreated,
                title: trimmedName,
                detail: "Default currency \(currency.code)",
                createdAtEpochMs: now
            )
        } else if let existing {
            let detail = TripActivityLogHelper.buildTripUpdatedDetail(
                beforeName: existing.name,
                afterName: trimmedName,
                beforeCurrency: CurrencyOption.fromCode(existing.currencyCode),
                afterCurrency: currency,
                beforeSimplifyDebts: existing.simplifyDebts,
                afterSimplifyDebts: simplifyDebts,
                beforeCoverPhotoPath: existing.customPhotoPath,
                afterCoverPhotoPath: customPhotoPath
            )
            if !detail.isEmpty {
                appendActivityLog(
                    groupId: id,
                    eventType: .tripUpdated,
                    title: trimmedName,
                    detail: detail,
                    createdAtEpochMs: now
                )
            }
        }
        persist()
        return id
    }

    public func toggleTripSimplifyDebts(groupId: Int64, enabled: Bool) {
        guard let idx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return }
        guard snapshot.groups[idx].simplifyDebts != enabled else { return }
        let now = Self.nowEpochMs()
        snapshot.groups[idx].simplifyDebts = enabled
        snapshot.groups[idx].updatedAtEpochMs = now
        appendActivityLog(
            groupId: groupId,
            eventType: .tripUpdated,
            title: snapshot.groups[idx].name,
            detail: enabled ? "Simplify debts turned on" : "Simplify debts turned off",
            createdAtEpochMs: now
        )
        persist()
    }

    public func switchGroupIdentity(groupId: Int64, memberId: Int64) {
        guard let idx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return }
        snapshot.groups[idx].identityMemberId = memberId
        persist()
    }

    @discardableResult
    public func importOrMergeSharedTrip(
        payload: SharedTripPayload,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor
    ) -> Int64 {
        if let existingGroup = getGroupRecord(shareToken: payload.shareToken) {
            return existingGroup.id
        }

        var memberIdsBySyncKey: [String: Int64] = [:]
        for sharedMember in payload.members {
            if let idx = snapshot.members.firstIndex(where: { $0.syncKey == sharedMember.syncKey }) {
                if snapshot.members[idx].name != sharedMember.name {
                    snapshot.members[idx].name = sharedMember.name
                }
                memberIdsBySyncKey[sharedMember.syncKey] = snapshot.members[idx].id
            } else {
                let id = allocateMemberId()
                let cleanName = sharedMember.name.trimmingCharacters(in: .whitespacesAndNewlines)
                let member = MemberRecord(
                    id: id,
                    name: cleanName.isEmpty ? "Friend" : cleanName,
                    isCurrentUser: false,
                    avatarColorKey: sharedMember.avatarColorKey,
                    syncKey: sharedMember.syncKey
                )
                snapshot.members.append(member)
                memberIdsBySyncKey[sharedMember.syncKey] = id
            }
        }

        let currentUser = getCurrentUserRecord()
        var chosenIdentityId: Int64? = claimedMemberSyncKey.flatMap { memberIdsBySyncKey[$0] }

        let trimmedNewName = (newMemberName ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if chosenIdentityId == nil && !trimmedNewName.isEmpty {
            let newId = allocateMemberId()
            let newSyncKey = InviteLinkCodec.generateCompactSyncKey()
            let newMember = MemberRecord(
                id: newId,
                name: trimmedNewName,
                isCurrentUser: false,
                avatarColorKey: newMemberColor.rawValue,
                syncKey: newSyncKey
            )
            snapshot.members.append(newMember)
            chosenIdentityId = newId

            if snapshot.preferences.userName == Self.defaultUserName {
                if let cur = currentUser,
                   let idx = snapshot.members.firstIndex(where: { $0.id == cur.id }) {
                    snapshot.members[idx].name = trimmedNewName
                }
                snapshot.preferences.userName = trimmedNewName
            }
        }

        let groupIdentityId = chosenIdentityId ?? currentUser?.id
        let resolvedTripName = payload.groupName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? "Shared trip"
            : payload.groupName.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedCurrency = CurrencyOption.fromCode(payload.currencyCode).code

        var allGroupMemberIds = Array(memberIdsBySyncKey.values)
        if let groupIdentityId, !allGroupMemberIds.contains(groupIdentityId) {
            allGroupMemberIds.append(groupIdentityId)
        }

        let now = Self.nowEpochMs()
        let localGroupId = allocateGroupId()
        let groupRecord = ExpenseGroupRecord(
            id: localGroupId,
            name: resolvedTripName,
            iconKey: TripIconResolver.resolveFromName(resolvedTripName).rawValue,
            colorKey: GroupThemeColor.mint.rawValue,
            createdAtEpochMs: now,
            shareToken: payload.shareToken,
            identityMemberId: groupIdentityId,
            currencyCode: resolvedCurrency,
            simplifyDebts: payload.simplifyDebts,
            customPhotoPath: nil,
            coverPhotoStoragePath: nil,
            isManuallySettled: false,
            updatedAtEpochMs: now,
            memberIds: allGroupMemberIds
        )

        snapshot.groups.append(groupRecord)

        for sharedExpense in payload.expenses {
            guard let payerId = memberIdsBySyncKey[sharedExpense.paidByMemberSyncKey] else { continue }
            var splits: [ExpenseSplitRecord] = []
            for split in sharedExpense.splits where split.owedAmountCents > 0 {
                if let memberId = memberIdsBySyncKey[split.memberSyncKey] {
                    splits.append(ExpenseSplitRecord(memberId: memberId, owedAmountCents: split.owedAmountCents))
                }
            }
            if splits.isEmpty { continue }

            let existingIdx = snapshot.expenses.firstIndex {
                $0.groupId == localGroupId && $0.syncKey == sharedExpense.syncKey
            }
            let expId = existingIdx.map { snapshot.expenses[$0].id } ?? allocateExpenseId()
            let record = ExpenseRecord(
                id: expId,
                groupId: localGroupId,
                description: sharedExpense.description,
                totalAmountCents: sharedExpense.totalAmountCents,
                paidByMemberId: payerId,
                splitType: sharedExpense.splitType,
                categoryIconKey: sharedExpense.categoryIconKey,
                isSettlement: sharedExpense.isSettlement,
                createdAtEpochMs: sharedExpense.createdAtEpochMs,
                notes: sharedExpense.notes,
                syncKey: sharedExpense.syncKey,
                receiptPhotoPath: existingIdx.flatMap { snapshot.expenses[$0].receiptPhotoPath },
                receiptPhotoStoragePath: existingIdx.flatMap { snapshot.expenses[$0].receiptPhotoStoragePath },
                updatedAtEpochMs: now,
                splits: splits
            )
            if let existingIdx {
                snapshot.expenses[existingIdx] = record
            } else {
                snapshot.expenses.append(record)
            }
        }

        persist()
        return localGroupId
    }

    public func removeMemberFromGroup(groupId: Int64, memberId: Int64) {
        guard let idx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return }
        let removedMember = getMemberRecord(id: memberId)
        let now = Self.nowEpochMs()
        snapshot.groups[idx].memberIds.removeAll { $0 == memberId }
        snapshot.groups[idx].updatedAtEpochMs = now
        if let removedMember {
            appendActivityLog(
                groupId: groupId,
                eventType: .memberRemoved,
                title: removedMember.name,
                detail: "Removed from trip",
                createdAtEpochMs: now
            )
        }
        persist()
    }

    public func leaveGroup(groupId: Int64) {
        snapshot.groups.removeAll { $0.id == groupId }
        snapshot.expenses.removeAll { $0.groupId == groupId }
        snapshot.activityLogs.removeAll { $0.groupId == groupId }
        persist()
    }

    public func deleteGroup(groupId: Int64) {
        guard let group = getGroupRecord(id: groupId), group.memberIds.count <= 1 else { return }
        snapshot.groups.removeAll { $0.id == groupId }
        snapshot.expenses.removeAll { $0.groupId == groupId }
        snapshot.activityLogs.removeAll { $0.groupId == groupId }
        persist()
    }

    @discardableResult
    public func saveExpense(
        expenseId: Int64?,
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
        currency: CurrencyOption? = nil
    ) -> Int64 {
        let group = getGroupRecord(id: groupId)
        let existing = expenseId.flatMap { getExpenseRecord(id: $0) }
        let groupCurrency = group?.currencyCode ?? CurrencyOption.eur.code
        let resolvedCurrencyCode = currency?.code ?? existing?.currencyCode ?? groupCurrency
        let receiptChanged = existing?.receiptPhotoPath != receiptPhotoPath
        let now = Self.nowEpochMs()
        let resolvedCreatedAt = createdAtEpochMs ?? existing?.createdAtEpochMs ?? now
        let id = existing?.id ?? allocateExpenseId()
        let syncKey = existing?.syncKey ?? InviteLinkCodec.generateCompactSyncKey()
        let trimmedDescription = description.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)
        let splits = splitsByMember
            .sorted { $0.key < $1.key }
            .map { ExpenseSplitRecord(memberId: $0.key, owedAmountCents: $0.value) }

        let record = ExpenseRecord(
            id: id,
            groupId: groupId,
            description: trimmedDescription,
            totalAmountCents: totalAmountCents,
            paidByMemberId: paidByMemberId,
            splitType: splitType.rawValue,
            categoryIconKey: categoryIconKey.rawValue,
            isSettlement: false,
            createdAtEpochMs: resolvedCreatedAt,
            notes: trimmedNotes,
            syncKey: syncKey,
            receiptPhotoPath: receiptPhotoPath,
            receiptPhotoStoragePath: receiptChanged ? nil : existing?.receiptPhotoStoragePath,
            updatedAtEpochMs: now,
            currencyCode: resolvedCurrencyCode,
            splits: splits
        )

        if let idx = snapshot.expenses.firstIndex(where: { $0.id == id }) {
            snapshot.expenses[idx] = record
        } else {
            snapshot.expenses.append(record)
        }

        let payer = getMemberRecord(id: paidByMemberId)
        let (actorSyncKey, _) = resolveActorForGroup(group)
        if existing == nil {
            let detail = TripActivityLogHelper.buildExpenseAddedDetail(
                payerName: payer?.name ?? "",
                payerIsActor: payer?.syncKey != nil && !payer!.syncKey.isEmpty && payer?.syncKey == actorSyncKey,
                splitType: splitType,
                hasReceipt: !(receiptPhotoPath ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            )
            appendActivityLog(
                groupId: groupId,
                eventType: .expenseAdded,
                title: trimmedDescription,
                detail: detail,
                amountCents: totalAmountCents,
                currencyCode: resolvedCurrencyCode,
                relatedExpenseSyncKey: syncKey,
                createdAtEpochMs: now
            )
            if let gIdx = snapshot.groups.firstIndex(where: { $0.id == groupId }) {
                let wasManuallySettled = snapshot.groups[gIdx].isManuallySettled
                snapshot.groups[gIdx].isManuallySettled = false
                snapshot.groups[gIdx].updatedAtEpochMs = now
                if wasManuallySettled {
                    appendActivityLog(
                        groupId: groupId,
                        eventType: .tripReopened,
                        title: snapshot.groups[gIdx].name,
                        detail: "Reopened after adding an expense",
                        createdAtEpochMs: now + 1
                    )
                }
            }
        } else if let existing {
            let beforePayer = getMemberRecord(id: existing.paidByMemberId)
            let beforeSplits = Dictionary(uniqueKeysWithValues: existing.splits.map { ($0.memberId, $0.owedAmountCents) })
            let detail = TripActivityLogHelper.buildExpenseUpdatedDetail(
                beforeDescription: existing.description,
                afterDescription: trimmedDescription,
                beforeAmountCents: existing.totalAmountCents,
                afterAmountCents: totalAmountCents,
                beforeCurrency: CurrencyOption.fromCode(existing.currencyCode ?? groupCurrency),
                afterCurrency: CurrencyOption.fromCode(resolvedCurrencyCode),
                beforePayerMemberId: existing.paidByMemberId,
                afterPayerMemberId: paidByMemberId,
                beforePayerName: beforePayer?.name ?? "Member",
                afterPayerName: payer?.name ?? "Member",
                beforeSplitType: SplitType.fromName(existing.splitType),
                afterSplitType: splitType,
                beforeSplits: beforeSplits,
                afterSplits: splitsByMember,
                beforeNotes: existing.notes,
                afterNotes: trimmedNotes,
                beforeReceiptPath: existing.receiptPhotoPath,
                afterReceiptPath: receiptPhotoPath,
                beforeCreatedAtEpochMs: existing.createdAtEpochMs,
                afterCreatedAtEpochMs: resolvedCreatedAt
            )
            if !detail.isEmpty {
                appendActivityLog(
                    groupId: groupId,
                    eventType: .expenseUpdated,
                    title: trimmedDescription,
                    detail: detail,
                    amountCents: totalAmountCents,
                    currencyCode: resolvedCurrencyCode,
                    relatedExpenseSyncKey: syncKey,
                    createdAtEpochMs: now
                )
            }
        }

        persist()
        return id
    }

    @discardableResult
    public func recordSettlements(
        groupId: Int64,
        transfers: [SuggestedTransfer],
        description: String = "Settled up",
        notes: String = "Settled outside Oxtopus",
        markTripSettled: Bool = false
    ) -> [Int64] {
        let baseTime = Self.nowEpochMs()
        var insertedIds: [Int64] = []
        for (index, transfer) in transfers.enumerated() {
            if transfer.amountCents > 0 && transfer.fromMemberId != transfer.toMemberId {
                let id = allocateExpenseId()
                let syncKey = InviteLinkCodec.generateCompactSyncKey()
                let ts = baseTime + Int64(index)
                let record = ExpenseRecord(
                    id: id,
                    groupId: groupId,
                    description: description,
                    totalAmountCents: transfer.amountCents,
                    paidByMemberId: transfer.fromMemberId,
                    splitType: SplitType.exact.rawValue,
                    categoryIconKey: IconKey.check.rawValue,
                    isSettlement: true,
                    createdAtEpochMs: ts,
                    notes: notes.trimmingCharacters(in: .whitespacesAndNewlines),
                    syncKey: syncKey,
                    updatedAtEpochMs: ts,
                    currencyCode: transfer.currency.code,
                    splits: [ExpenseSplitRecord(memberId: transfer.toMemberId, owedAmountCents: transfer.amountCents)]
                )
                snapshot.expenses.append(record)
                insertedIds.append(id)
                appendActivityLog(
                    groupId: groupId,
                    eventType: .settlementRecorded,
                    title: description,
                    detail: "\(TripDateFormatter.shortMemberName(transfer.fromMemberName)) → \(TripDateFormatter.shortMemberName(transfer.toMemberName))",
                    amountCents: transfer.amountCents,
                    currencyCode: transfer.currency.code,
                    relatedExpenseSyncKey: syncKey,
                    createdAtEpochMs: ts
                )
            }
        }
        if markTripSettled, let gIdx = snapshot.groups.firstIndex(where: { $0.id == groupId }) {
            let wasManuallySettled = snapshot.groups[gIdx].isManuallySettled
            snapshot.groups[gIdx].isManuallySettled = true
            snapshot.groups[gIdx].updatedAtEpochMs = baseTime
            if !wasManuallySettled {
                appendActivityLog(
                    groupId: groupId,
                    eventType: .tripSettled,
                    title: snapshot.groups[gIdx].name,
                    detail: "All balances marked settled",
                    createdAtEpochMs: baseTime + Int64(transfers.count) + 1
                )
            }
        }
        persist()
        return insertedIds
    }

    public func setTripManuallySettled(groupId: Int64, settled: Bool) {
        guard let gIdx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return }
        guard snapshot.groups[gIdx].isManuallySettled != settled else { return }
        let now = Self.nowEpochMs()
        snapshot.groups[gIdx].isManuallySettled = settled
        snapshot.groups[gIdx].updatedAtEpochMs = now
        appendActivityLog(
            groupId: groupId,
            eventType: settled ? .tripSettled : .tripReopened,
            title: snapshot.groups[gIdx].name,
            detail: settled ? "All balances marked settled" : "Trip moved back to open",
            createdAtEpochMs: now
        )
        persist()
    }

    public func deleteExpense(expenseId: Int64) {
        guard let existing = getExpenseRecord(id: expenseId) else { return }
        let group = getGroupRecord(id: existing.groupId)
        let payer = getMemberRecord(id: existing.paidByMemberId)
        let resolvedCurrencyCode = existing.currencyCode ?? group?.currencyCode ?? CurrencyOption.eur.code
        let now = Self.nowEpochMs()
        snapshot.expenses.removeAll { $0.id == expenseId }
        appendActivityLog(
            groupId: existing.groupId,
            eventType: .expenseDeleted,
            title: existing.description,
            detail: existing.isSettlement
                ? "Settlement removed"
                : (payer.map { "Was paid by \(TripDateFormatter.shortMemberName($0.name))" } ?? ""),
            amountCents: existing.totalAmountCents,
            currencyCode: resolvedCurrencyCode,
            relatedExpenseSyncKey: existing.syncKey,
            createdAtEpochMs: now
        )
        if existing.isSettlement,
           let gIdx = snapshot.groups.firstIndex(where: { $0.id == existing.groupId }) {
            let wasManuallySettled = snapshot.groups[gIdx].isManuallySettled
            snapshot.groups[gIdx].isManuallySettled = false
            snapshot.groups[gIdx].updatedAtEpochMs = now
            if wasManuallySettled {
                appendActivityLog(
                    groupId: existing.groupId,
                    eventType: .tripReopened,
                    title: snapshot.groups[gIdx].name,
                    detail: "Reopened after removing a settlement",
                    createdAtEpochMs: now + 1
                )
            }
        }
        persist()
    }

    public func updatePreferences(_ preferences: UserPreferences) {
        let trimmedName = preferences.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedName = trimmedName.isEmpty ? Self.defaultUserName : trimmedName
        if let idx = snapshot.members.firstIndex(where: { $0.isCurrentUser }) {
            snapshot.members[idx].name = resolvedName
        }

        let photoChanged = snapshot.preferences.avatarPhotoPath != preferences.avatarPhotoPath
        snapshot.preferences = UserPreferencesRecord(
            userName: resolvedName,
            userEmail: preferences.userEmail.trimmingCharacters(in: .whitespacesAndNewlines),
            currencyCode: snapshot.preferences.currencyCode,
            themeMode: preferences.themeMode.rawValue,
            simplifyDebts: preferences.simplifyDebts,
            avatarPhotoPath: preferences.avatarPhotoPath,
            avatarStoragePath: photoChanged ? nil : snapshot.preferences.avatarStoragePath,
            defaultSplitType: preferences.defaultSplitType.rawValue,
            pushNotificationsEnabled: preferences.pushNotificationsEnabled,
            emailNotificationsEnabled: preferences.emailNotificationsEnabled,
            pushNotificationPreferences: preferences.pushNotificationPreferences,
            emailNotificationPreferences: preferences.emailNotificationPreferences
        )
        persist()
    }

    @discardableResult
    public func convertTripExpensesToCurrency(
        groupId: Int64,
        targetCurrency: CurrencyOption,
        rates: ExchangeRateTable
    ) -> [Int64] {
        guard let gIdx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return [] }
        let originalCurrencyCode = snapshot.groups[gIdx].currencyCode
        let groupName = snapshot.groups[gIdx].name
        let groupFallbackCurrency = CurrencyOption.fromCode(originalCurrencyCode)
        let now = Self.nowEpochMs()
        if originalCurrencyCode != targetCurrency.code {
            snapshot.groups[gIdx].currencyCode = targetCurrency.code
            snapshot.groups[gIdx].updatedAtEpochMs = now
        }

        var updatedIds: [Int64] = []
        for idx in snapshot.expenses.indices where snapshot.expenses[idx].groupId == groupId {
            let exp = snapshot.expenses[idx]
            let sourceCurrency = exp.currencyCode.map { CurrencyOption.fromCode($0) } ?? groupFallbackCurrency
            if sourceCurrency == targetCurrency && exp.currencyCode == targetCurrency.code {
                continue
            }
            var splitMap: [Int64: Int64] = [:]
            for split in exp.splits {
                splitMap[split.memberId] = split.owedAmountCents
            }
            let (convertedTotal, convertedSplits) = CurrencyConverter.convertExpenseSplits(
                totalAmountCents: exp.totalAmountCents,
                splits: splitMap,
                from: sourceCurrency,
                to: targetCurrency,
                table: rates
            )
            snapshot.expenses[idx].totalAmountCents = convertedTotal
            snapshot.expenses[idx].currencyCode = targetCurrency.code
            snapshot.expenses[idx].updatedAtEpochMs = now
            snapshot.expenses[idx].splits = convertedSplits
                .sorted { $0.key < $1.key }
                .map { ExpenseSplitRecord(memberId: $0.key, owedAmountCents: $0.value) }
            updatedIds.append(exp.id)
        }
        if !updatedIds.isEmpty || originalCurrencyCode != targetCurrency.code {
            let entryWord = updatedIds.count == 1 ? "entry" : "entries"
            let detail = !updatedIds.isEmpty
                ? "\(updatedIds.count) \(entryWord) converted to \(targetCurrency.code)"
                : "Currency \(originalCurrencyCode) → \(targetCurrency.code)"
            appendActivityLog(
                groupId: groupId,
                eventType: .currencyConverted,
                title: groupName,
                detail: detail,
                currencyCode: targetCurrency.code,
                createdAtEpochMs: now
            )
        }
        persist()
        return updatedIds
    }

    // MARK: - Cloud Sync Helpers

    public func updateGroupCoverPaths(groupId: Int64, customPhotoPath: String?, coverStoragePath: String?) {
        guard let idx = snapshot.groups.firstIndex(where: { $0.id == groupId }) else { return }
        snapshot.groups[idx].customPhotoPath = customPhotoPath
        snapshot.groups[idx].coverPhotoStoragePath = coverStoragePath
        persist()
    }

    public func updateExpenseReceiptPaths(expenseId: Int64, receiptPhotoPath: String?, receiptStoragePath: String?) {
        guard let idx = snapshot.expenses.firstIndex(where: { $0.id == expenseId }) else { return }
        snapshot.expenses[idx].receiptPhotoPath = receiptPhotoPath
        snapshot.expenses[idx].receiptPhotoStoragePath = receiptStoragePath
        persist()
    }

    public func updateMemberAvatarPaths(memberId: Int64, avatarPhotoPath: String?, avatarStoragePath: String?) {
        guard let idx = snapshot.members.firstIndex(where: { $0.id == memberId }) else { return }
        snapshot.members[idx].avatarPhotoPath = avatarPhotoPath
        snapshot.members[idx].avatarStoragePath = avatarStoragePath
        persist()
    }

    public func updateUserAvatarStoragePath(_ storagePath: String?) {
        snapshot.preferences.avatarStoragePath = storagePath
        persist()
    }

    public func resolveActorName(identityMemberId: Int64?) -> String {
        let prefsName = snapshot.preferences.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !prefsName.isEmpty && prefsName.caseInsensitiveCompare("You") != .orderedSame {
            return prefsName
        }
        if let id = identityMemberId,
           let m = getMemberRecord(id: id) {
            let memberName = m.name.trimmingCharacters(in: .whitespacesAndNewlines)
            if !memberName.isEmpty { return memberName }
        }
        return "Someone"
    }

    public func applyRemoteSnapshot(
        _ remote: CloudTripSnapshot,
        currentUid: String?,
        cachedFileExists: (String) -> String?
    ) -> [PendingPhotoDownload] {
        var pendingDownloads: [PendingPhotoDownload] = []
        let existingGroup = getGroupRecord(shareToken: remote.trip.shareToken)
        let currentUser = getCurrentUserRecord()

        var memberIdsBySyncKey: [String: Int64] = [:]
        for remoteMember in remote.members {
            let memberId: Int64
            if let idx = snapshot.members.firstIndex(where: { $0.syncKey == remoteMember.syncKey }) {
                var existing = snapshot.members[idx]
                if existing.name != remoteMember.name ||
                    existing.avatarColorKey != remoteMember.avatarColorKey ||
                    existing.avatarStoragePath != remoteMember.avatarStoragePath {
                    existing.name = remoteMember.name
                    existing.avatarColorKey = remoteMember.avatarColorKey
                    existing.avatarStoragePath = remoteMember.avatarStoragePath
                    snapshot.members[idx] = existing
                }
                memberId = existing.id
            } else {
                memberId = allocateMemberId()
                snapshot.members.append(
                    MemberRecord(
                        id: memberId,
                        name: remoteMember.name,
                        isCurrentUser: false,
                        avatarColorKey: remoteMember.avatarColorKey,
                        syncKey: remoteMember.syncKey,
                        avatarStoragePath: remoteMember.avatarStoragePath
                    )
                )
            }
            memberIdsBySyncKey[remoteMember.syncKey] = memberId

            if let storagePath = remoteMember.avatarStoragePath, !storagePath.isEmpty {
                if let cachedPath = cachedFileExists(storagePath) {
                    if getMemberRecord(id: memberId)?.avatarPhotoPath != cachedPath {
                        if let mIdx = snapshot.members.firstIndex(where: { $0.id == memberId }) {
                            snapshot.members[mIdx].avatarPhotoPath = cachedPath
                            snapshot.members[mIdx].avatarStoragePath = storagePath
                        }
                    }
                } else {
                    pendingDownloads.append(PendingPhotoDownload(storagePath: storagePath, kind: .memberAvatar(memberId: memberId)))
                }
            } else if let mIdx = snapshot.members.firstIndex(where: { $0.id == memberId }),
                      snapshot.members[mIdx].avatarStoragePath != nil {
                snapshot.members[mIdx].avatarPhotoPath = nil
                snapshot.members[mIdx].avatarStoragePath = nil
            }
        }

        let claimedMemberId: Int64? = currentUid.flatMap { uid in
            remote.members
                .first(where: { !$0.leftTrip && $0.claimedByUid == uid })
                .flatMap { memberIdsBySyncKey[$0.syncKey] }
        }
        let resolvedIdentityId = claimedMemberId ?? existingGroup?.identityMemberId ?? currentUser?.id

        let activeMemberIds = remote.members
            .filter { !$0.leftTrip }
            .compactMap { memberIdsBySyncKey[$0.syncKey] }

        var allMemberIds: [Int64] = []
        if activeMemberIds.isEmpty, let existingGroup {
            allMemberIds.append(contentsOf: existingGroup.memberIds)
        }
        allMemberIds.append(contentsOf: activeMemberIds)
        if let resolvedIdentityId, !allMemberIds.contains(resolvedIdentityId) {
            allMemberIds.append(resolvedIdentityId)
        }
        var seenMemberIds = Set<Int64>()
        allMemberIds = allMemberIds.filter { seenMemberIds.insert($0).inserted }

        let trimmedRemoteName = remote.trip.name.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedName = trimmedRemoteName.isEmpty ? "Shared trip" : trimmedRemoteName
        let resolvedIcon = TripIconResolver.resolveFromName(resolvedName).rawValue
        let resolvedCurrency = CurrencyOption.fromCode(remote.trip.currencyCode).code

        let localGroupId = existingGroup?.id ?? allocateGroupId()
        var groupRecord = ExpenseGroupRecord(
            id: localGroupId,
            name: resolvedName,
            iconKey: resolvedIcon,
            colorKey: remote.trip.colorKey,
            createdAtEpochMs: existingGroup?.createdAtEpochMs ?? (remote.trip.createdAtEpochMs > 0 ? remote.trip.createdAtEpochMs : Self.nowEpochMs()),
            shareToken: remote.trip.shareToken,
            identityMemberId: resolvedIdentityId,
            currencyCode: resolvedCurrency,
            simplifyDebts: remote.trip.simplifyDebts,
            customPhotoPath: existingGroup?.customPhotoPath,
            coverPhotoStoragePath: remote.trip.coverPhotoStoragePath,
            isManuallySettled: remote.trip.isManuallySettled,
            updatedAtEpochMs: remote.trip.updatedAtEpochMs,
            memberIds: allMemberIds
        )

        if let coverPath = remote.trip.coverPhotoStoragePath, !coverPath.isEmpty {
            if let cachedPath = cachedFileExists(coverPath) {
                groupRecord.customPhotoPath = cachedPath
                groupRecord.coverPhotoStoragePath = coverPath
            } else {
                pendingDownloads.append(PendingPhotoDownload(storagePath: coverPath, kind: .groupCover(groupId: localGroupId)))
            }
        } else if existingGroup?.coverPhotoStoragePath != nil && remote.trip.coverPhotoStoragePath == nil {
            groupRecord.customPhotoPath = nil
            groupRecord.coverPhotoStoragePath = nil
        }

        if let idx = snapshot.groups.firstIndex(where: { $0.id == localGroupId }) {
            snapshot.groups[idx] = groupRecord
        } else {
            snapshot.groups.append(groupRecord)
        }

        for remoteExpense in remote.expenses {
            let existingIdx = snapshot.expenses.firstIndex {
                $0.groupId == localGroupId && $0.syncKey == remoteExpense.syncKey
            }
            if remoteExpense.deleted {
                if let existingIdx {
                    snapshot.expenses.remove(at: existingIdx)
                }
                continue
            }

            if let existingIdx, snapshot.expenses[existingIdx].updatedAtEpochMs > remoteExpense.updatedAtEpochMs {
                continue
            }

            guard let payerId = memberIdsBySyncKey[remoteExpense.paidByMemberSyncKey] else { continue }
            var splits: [ExpenseSplitRecord] = []
            for split in remoteExpense.splits where split.owedAmountCents > 0 {
                if let memberId = memberIdsBySyncKey[split.memberSyncKey] {
                    splits.append(ExpenseSplitRecord(memberId: memberId, owedAmountCents: split.owedAmountCents))
                }
            }
            if splits.isEmpty { continue }

            let savedExpenseId = existingIdx.map { snapshot.expenses[$0].id } ?? allocateExpenseId()
            var expRecord = ExpenseRecord(
                id: savedExpenseId,
                groupId: localGroupId,
                description: remoteExpense.description,
                totalAmountCents: remoteExpense.totalAmountCents,
                paidByMemberId: payerId,
                splitType: remoteExpense.splitType,
                categoryIconKey: remoteExpense.categoryIconKey,
                isSettlement: remoteExpense.isSettlement,
                createdAtEpochMs: remoteExpense.createdAtEpochMs,
                notes: remoteExpense.notes,
                syncKey: remoteExpense.syncKey,
                receiptPhotoPath: existingIdx.flatMap { snapshot.expenses[$0].receiptPhotoPath },
                receiptPhotoStoragePath: remoteExpense.receiptPhotoStoragePath,
                updatedAtEpochMs: remoteExpense.updatedAtEpochMs,
                currencyCode: remoteExpense.currencyCode ?? existingIdx.flatMap { snapshot.expenses[$0].currencyCode },
                splits: splits
            )

            if let receiptPath = remoteExpense.receiptPhotoStoragePath, !receiptPath.isEmpty {
                if let cachedPath = cachedFileExists(receiptPath) {
                    expRecord.receiptPhotoPath = cachedPath
                    expRecord.receiptPhotoStoragePath = receiptPath
                } else {
                    pendingDownloads.append(PendingPhotoDownload(storagePath: receiptPath, kind: .expenseReceipt(expenseId: savedExpenseId)))
                }
            } else if let existingIdx, snapshot.expenses[existingIdx].receiptPhotoStoragePath != nil {
                expRecord.receiptPhotoPath = nil
                expRecord.receiptPhotoStoragePath = nil
            }

            if let existingIdx {
                snapshot.expenses[existingIdx] = expRecord
            } else {
                snapshot.expenses.append(expRecord)
            }
        }

        if !remote.activityLogs.isEmpty {
            var existingKeys = Set(
                snapshot.activityLogs
                    .filter { $0.groupId == localGroupId }
                    .map(\.syncKey)
            )
            for remoteLog in remote.activityLogs {
                guard !existingKeys.contains(remoteLog.syncKey) else { continue }
                existingKeys.insert(remoteLog.syncKey)
                snapshot.activityLogs.append(
                    TripActivityLogRecord(
                        id: allocateActivityLogId(),
                        groupId: localGroupId,
                        syncKey: remoteLog.syncKey,
                        eventType: remoteLog.eventType,
                        actorMemberSyncKey: remoteLog.actorMemberSyncKey,
                        actorName: remoteLog.actorName,
                        title: remoteLog.title,
                        detail: remoteLog.detail,
                        amountCents: remoteLog.amountCents,
                        currencyCode: remoteLog.currencyCode,
                        relatedExpenseSyncKey: remoteLog.relatedExpenseSyncKey,
                        createdAtEpochMs: remoteLog.createdAtEpochMs
                    )
                )
            }
        }

        persist()
        return pendingDownloads
    }

    public func generateSharePayload(groupId: Int64, isCloudSyncConnected: Bool = false) -> SharedTripPayload? {
        let state = buildUiState(isCloudSyncConnected: isCloudSyncConnected)
        guard let detail = state.groupDetails[groupId] else { return nil }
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
            guard let payer = membersById[activity.paidByMemberId] else { return nil }
            let payerSyncKey = payer.syncKey.isEmpty ? "member-\(payer.id)" : payer.syncKey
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

    // MARK: - Private Helpers

    private func allocateMemberId() -> Int64 {
        let id = snapshot.nextMemberId
        snapshot.nextMemberId += 1
        return id
    }

    private func allocateGroupId() -> Int64 {
        let id = snapshot.nextGroupId
        snapshot.nextGroupId += 1
        return id
    }

    private func allocateExpenseId() -> Int64 {
        let id = snapshot.nextExpenseId
        snapshot.nextExpenseId += 1
        return id
    }

    private func allocateActivityLogId() -> Int64 {
        let id = snapshot.nextActivityLogId
        snapshot.nextActivityLogId += 1
        return id
    }

    private func resolveActorForGroup(_ group: ExpenseGroupRecord?) -> (syncKey: String?, name: String) {
        let identityMember = group?.identityMemberId.flatMap { getMemberRecord(id: $0) } ?? getCurrentUserRecord()
        let actorName = resolveActorName(identityMemberId: identityMember?.id)
        let syncKey = (identityMember?.syncKey.isEmpty == false) ? identityMember?.syncKey : nil
        return (syncKey, actorName)
    }

    private func appendActivityLog(
        groupId: Int64,
        eventType: TripActivityEventType,
        title: String,
        detail: String = "",
        amountCents: Int64? = nil,
        currencyCode: String? = nil,
        relatedExpenseSyncKey: String? = nil,
        createdAtEpochMs: Int64,
        actorMemberSyncKeyOverride: String? = nil,
        actorNameOverride: String? = nil
    ) {
        let group = getGroupRecord(id: groupId)
        let resolved = resolveActorForGroup(group)
        let record = TripActivityLogRecord(
            id: allocateActivityLogId(),
            groupId: groupId,
            syncKey: InviteLinkCodec.generateCompactSyncKey(),
            eventType: eventType.wireKey,
            actorMemberSyncKey: actorMemberSyncKeyOverride ?? resolved.syncKey,
            actorName: actorNameOverride ?? resolved.name,
            title: title,
            detail: detail,
            amountCents: amountCents,
            currencyCode: currencyCode,
            relatedExpenseSyncKey: relatedExpenseSyncKey,
            createdAtEpochMs: createdAtEpochMs
        )
        snapshot.activityLogs.append(record)
    }

    private func mapPreferences(_ record: UserPreferencesRecord) -> UserPreferences {
        UserPreferences(
            userName: record.userName,
            userEmail: record.userEmail,
            avatarPhotoPath: record.avatarPhotoPath,
            themeMode: ThemeMode.fromName(record.themeMode),
            simplifyDebts: record.simplifyDebts,
            defaultSplitType: SplitType.fromName(record.defaultSplitType),
            pushNotificationsEnabled: record.pushNotificationsEnabled,
            emailNotificationsEnabled: record.emailNotificationsEnabled,
            pushNotificationPreferences: record.pushNotificationPreferences,
            emailNotificationPreferences: record.emailNotificationPreferences
        )
    }
}
