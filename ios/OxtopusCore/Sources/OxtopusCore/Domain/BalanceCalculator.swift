import Foundation

public struct LedgerSplit: Equatable, Sendable {
    public let memberId: Int64
    public let owedAmountCents: Int64

    public init(memberId: Int64, owedAmountCents: Int64) {
        self.memberId = memberId
        self.owedAmountCents = owedAmountCents
    }
}

public struct LedgerEntry: Equatable, Sendable {
    public let id: Int64
    public let groupId: Int64
    public let paidByMemberId: Int64
    public let totalAmountCents: Int64
    public let isSettlement: Bool
    public let splits: [LedgerSplit]
    public let currency: CurrencyOption

    public init(
        id: Int64,
        groupId: Int64,
        paidByMemberId: Int64,
        totalAmountCents: Int64,
        isSettlement: Bool,
        splits: [LedgerSplit],
        currency: CurrencyOption = .eur
    ) {
        self.id = id
        self.groupId = groupId
        self.paidByMemberId = paidByMemberId
        self.totalAmountCents = totalAmountCents
        self.isSettlement = isSettlement
        self.splits = splits
        self.currency = currency
    }
}

public struct GlobalLedgerSummary: Equatable, Sendable {
    public let groupNetBalancesByMember: [Int64: [Int64: Int64]]
    public let groupSuggestedTransfers: [Int64: [SuggestedTransfer]]
    public let currentUserGroupBalances: [Int64: Int64]
    public let groupOwedToYouCents: [Int64: Int64]
    public let groupYouOweCents: [Int64: Int64]
    public let totalOwedToYouCents: Int64
    public let totalYouOweCents: Int64
    public let netBalanceCents: Int64
    public let friendBalances: [FriendBalance]
    public let groupNetBalancesByCurrency: [Int64: [CurrencyOption: [Int64: Int64]]]
    public let currentUserGroupBalancesByCurrency: [Int64: [CurrencyOption: Int64]]

    public init(
        groupNetBalancesByMember: [Int64: [Int64: Int64]],
        groupSuggestedTransfers: [Int64: [SuggestedTransfer]],
        currentUserGroupBalances: [Int64: Int64],
        groupOwedToYouCents: [Int64: Int64],
        groupYouOweCents: [Int64: Int64],
        totalOwedToYouCents: Int64,
        totalYouOweCents: Int64,
        netBalanceCents: Int64,
        friendBalances: [FriendBalance],
        groupNetBalancesByCurrency: [Int64: [CurrencyOption: [Int64: Int64]]] = [:],
        currentUserGroupBalancesByCurrency: [Int64: [CurrencyOption: Int64]] = [:]
    ) {
        self.groupNetBalancesByMember = groupNetBalancesByMember
        self.groupSuggestedTransfers = groupSuggestedTransfers
        self.currentUserGroupBalances = currentUserGroupBalances
        self.groupOwedToYouCents = groupOwedToYouCents
        self.groupYouOweCents = groupYouOweCents
        self.totalOwedToYouCents = totalOwedToYouCents
        self.totalYouOweCents = totalYouOweCents
        self.netBalanceCents = netBalanceCents
        self.friendBalances = friendBalances
        self.groupNetBalancesByCurrency = groupNetBalancesByCurrency
        self.currentUserGroupBalancesByCurrency = currentUserGroupBalancesByCurrency
    }
}

public enum BalanceCalculator {

    public static func isGroupSettled(
        expenseCount: Int,
        suggestedTransfers: [SuggestedTransfer],
        memberCount: Int = 2,
        isManuallySettled: Bool = false
    ) -> Bool {
        suggestedTransfers.isEmpty && (isManuallySettled || (memberCount >= 2 && expenseCount > 0))
    }

    public static func transactionDeltaForMember(entry: LedgerEntry, memberId: Int64) -> Int64 {
        let paid: Int64 = entry.paidByMemberId == memberId ? entry.totalAmountCents : 0
        let owed = entry.splits
            .filter { $0.memberId == memberId }
            .reduce(Int64(0)) { $0 + $1.owedAmountCents }
        return paid - owed
    }

    public static func computeGroupNetBalances(
        memberIds: [Int64],
        entries: [LedgerEntry]
    ) -> [Int64: Int64] {
        var balances: [Int64: Int64] = [:]
        for id in memberIds {
            balances[id] = 0
        }

        for entry in entries {
            balances[entry.paidByMemberId, default: 0] += entry.totalAmountCents
            for split in entry.splits {
                balances[split.memberId, default: 0] -= split.owedAmountCents
            }
        }
        return balances
    }

    public static func simplifyDebts(
        netBalances: [Int64: Int64],
        membersById: [Int64: Member],
        currentUserId: Int64,
        currency: CurrencyOption = .eur
    ) -> [SuggestedTransfer] {
        var creditors = netBalances
            .filter { $0.value > 0 }
            .sorted { lhs, rhs in
                if lhs.value != rhs.value { return lhs.value > rhs.value }
                return lhs.key < rhs.key
            }
            .map { (id: $0.key, amount: $0.value) }

        var debtors = netBalances
            .filter { $0.value < 0 }
            .sorted { lhs, rhs in
                if lhs.value != rhs.value { return lhs.value < rhs.value }
                return lhs.key < rhs.key
            }
            .map { (id: $0.key, amount: -$0.value) }

        var transfers: [SuggestedTransfer] = []
        var cIdx = 0
        var dIdx = 0

        while cIdx < creditors.count && dIdx < debtors.count {
            let creditorId = creditors[cIdx].id
            let creditRemaining = creditors[cIdx].amount
            let debtorId = debtors[dIdx].id
            let debtRemaining = debtors[dIdx].amount

            let transferAmount = min(creditRemaining, debtRemaining)
            if transferAmount > 0 {
                transfers.append(
                    SuggestedTransfer(
                        fromMemberId: debtorId,
                        fromMemberName: membersById[debtorId]?.name ?? "Member #\(debtorId)",
                        toMemberId: creditorId,
                        toMemberName: membersById[creditorId]?.name ?? "Member #\(creditorId)",
                        amountCents: transferAmount,
                        involvesCurrentUser: debtorId == currentUserId || creditorId == currentUserId,
                        currentUserIsPayer: debtorId == currentUserId,
                        currency: currency
                    )
                )
            }

            let newCredit = creditRemaining - transferAmount
            let newDebt = debtRemaining - transferAmount

            if newCredit == 0 {
                cIdx += 1
            } else {
                creditors[cIdx].amount = newCredit
            }

            if newDebt == 0 {
                dIdx += 1
            } else {
                debtors[dIdx].amount = newDebt
            }
        }

        return transfers
    }

    public static func pairwiseDebts(
        entries: [LedgerEntry],
        membersById: [Int64: Member],
        currentUserId: Int64,
        currency: CurrencyOption = .eur
    ) -> [SuggestedTransfer] {
        struct PairKey: Hashable {
            let a: Int64
            let b: Int64
        }

        var pairNet: [PairKey: Int64] = [:]
        var orderedKeys: [PairKey] = []

        for entry in entries {
            let payer = entry.paidByMemberId
            for split in entry.splits {
                let borrower = split.memberId
                if borrower == payer || split.owedAmountCents <= 0 { continue }
                if payer < borrower {
                    let key = PairKey(a: payer, b: borrower)
                    if pairNet[key] == nil { orderedKeys.append(key) }
                    pairNet[key, default: 0] += split.owedAmountCents
                } else {
                    let key = PairKey(a: borrower, b: payer)
                    if pairNet[key] == nil { orderedKeys.append(key) }
                    pairNet[key, default: 0] -= split.owedAmountCents
                }
            }
        }

        return orderedKeys.compactMap { pair -> SuggestedTransfer? in
            let net = pairNet[pair] ?? 0
            if net > 0 {
                return SuggestedTransfer(
                    fromMemberId: pair.b,
                    fromMemberName: membersById[pair.b]?.name ?? "Member #\(pair.b)",
                    toMemberId: pair.a,
                    toMemberName: membersById[pair.a]?.name ?? "Member #\(pair.a)",
                    amountCents: net,
                    involvesCurrentUser: pair.a == currentUserId || pair.b == currentUserId,
                    currentUserIsPayer: pair.b == currentUserId,
                    currency: currency
                )
            } else if net < 0 {
                return SuggestedTransfer(
                    fromMemberId: pair.a,
                    fromMemberName: membersById[pair.a]?.name ?? "Member #\(pair.a)",
                    toMemberId: pair.b,
                    toMemberName: membersById[pair.b]?.name ?? "Member #\(pair.b)",
                    amountCents: -net,
                    involvesCurrentUser: pair.a == currentUserId || pair.b == currentUserId,
                    currentUserIsPayer: pair.a == currentUserId,
                    currency: currency
                )
            } else {
                return nil
            }
        }
        .sorted { $0.amountCents > $1.amountCents }
    }

    public static func computeGlobalLedger(
        groupMembers: [Int64: [Int64]],
        entriesByGroup: [Int64: [LedgerEntry]],
        membersById: [Int64: Member],
        currentUserId: Int64,
        simplifyDebts simplifyDebtsDefault: Bool,
        identityMemberIdByGroup: [Int64: Int64] = [:],
        simplifyDebtsByGroup: [Int64: Bool] = [:]
    ) -> GlobalLedgerSummary {
        var groupNetBalances: [Int64: [Int64: Int64]] = [:]
        var groupNetBalancesByCurrency: [Int64: [CurrencyOption: [Int64: Int64]]] = [:]
        var groupTransfers: [Int64: [SuggestedTransfer]] = [:]
        var userGroupBalances: [Int64: Int64] = [:]
        var currentUserGroupBalancesByCurrency: [Int64: [CurrencyOption: Int64]] = [:]
        var groupOwedToYou: [Int64: Int64] = [:]
        var groupYouOwe: [Int64: Int64] = [:]

        for (groupId, memberIds) in groupMembers {
            let activeUserId = identityMemberIdByGroup[groupId] ?? currentUserId
            let entries = entriesByGroup[groupId] ?? []
            let shouldSimplify = simplifyDebtsByGroup[groupId] ?? simplifyDebtsDefault

            let entriesByCurrency = Dictionary(grouping: entries, by: \.currency)
            var perCurrencyNetMap: [CurrencyOption: [Int64: Int64]] = [:]
            var perCurrencyUserBalances: [CurrencyOption: Int64] = [:]
            var allTransfers: [SuggestedTransfer] = []

            for (cur, curEntries) in entriesByCurrency {
                let curNetMap = computeGroupNetBalances(memberIds: memberIds, entries: curEntries)
                perCurrencyNetMap[cur] = curNetMap
                perCurrencyUserBalances[cur] = curNetMap[activeUserId] ?? 0
                let curTransfers = shouldSimplify
                    ? simplifyDebts(netBalances: curNetMap, membersById: membersById, currentUserId: activeUserId, currency: cur)
                    : pairwiseDebts(entries: curEntries, membersById: membersById, currentUserId: activeUserId, currency: cur)
                allTransfers.append(contentsOf: curTransfers)
            }

            let combinedNetMap = computeGroupNetBalances(memberIds: memberIds, entries: entries)
            groupNetBalances[groupId] = combinedNetMap
            groupNetBalancesByCurrency[groupId] = perCurrencyNetMap
            userGroupBalances[groupId] = combinedNetMap[activeUserId] ?? 0
            currentUserGroupBalancesByCurrency[groupId] = perCurrencyUserBalances
            groupTransfers[groupId] = allTransfers
            groupOwedToYou[groupId] = allTransfers
                .filter { $0.toMemberId == activeUserId }
                .reduce(Int64(0)) { $0 + $1.amountCents }
            groupYouOwe[groupId] = allTransfers
                .filter { $0.fromMemberId == activeUserId }
                .reduce(Int64(0)) { $0 + $1.amountCents }
        }

        let totalOwedToYou = userGroupBalances.values.reduce(Int64(0)) { $0 + max($1, 0) }
        let totalYouOwe = userGroupBalances.values.reduce(Int64(0)) { $0 + max(-$1, 0) }
        let netBalance = totalOwedToYou - totalYouOwe

        var friendNetMap: [Int64: Int64] = [:]
        for (groupId, transfers) in groupTransfers {
            let activeUserId = identityMemberIdByGroup[groupId] ?? currentUserId
            for transfer in transfers {
                if transfer.toMemberId == activeUserId && transfer.fromMemberId != activeUserId {
                    friendNetMap[transfer.fromMemberId, default: 0] += transfer.amountCents
                } else if transfer.fromMemberId == activeUserId && transfer.toMemberId != activeUserId {
                    friendNetMap[transfer.toMemberId, default: 0] -= transfer.amountCents
                }
            }
        }

        var activeSelfIds = Set(identityMemberIdByGroup.values)
        activeSelfIds.insert(currentUserId)

        let friendBalances = membersById.values
            .filter { !$0.isCurrentUser && (!activeSelfIds.contains($0.id) || friendNetMap[$0.id] != nil) }
            .map { member in
                FriendBalance(
                    member: member,
                    netBalanceCents: friendNetMap[member.id] ?? 0
                )
            }
            .sorted { lhs, rhs in
                let lhsNonZero = lhs.netBalanceCents != 0
                let rhsNonZero = rhs.netBalanceCents != 0
                if lhsNonZero != rhsNonZero { return lhsNonZero }
                let lhsAbs = abs(lhs.netBalanceCents)
                let rhsAbs = abs(rhs.netBalanceCents)
                if lhsAbs != rhsAbs { return lhsAbs > rhsAbs }
                return lhs.member.name < rhs.member.name
            }

        return GlobalLedgerSummary(
            groupNetBalancesByMember: groupNetBalances,
            groupSuggestedTransfers: groupTransfers,
            currentUserGroupBalances: userGroupBalances,
            groupOwedToYouCents: groupOwedToYou,
            groupYouOweCents: groupYouOwe,
            totalOwedToYouCents: totalOwedToYou,
            totalYouOweCents: totalYouOwe,
            netBalanceCents: netBalance,
            friendBalances: friendBalances,
            groupNetBalancesByCurrency: groupNetBalancesByCurrency,
            currentUserGroupBalancesByCurrency: currentUserGroupBalancesByCurrency
        )
    }
}
