package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.FriendBalance
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import kotlin.math.max
import kotlin.math.min

data class LedgerSplit(
    val memberId: Long,
    val owedAmountCents: Long
)

data class LedgerEntry(
    val id: Long,
    val groupId: Long,
    val paidByMemberId: Long,
    val totalAmountCents: Long,
    val isSettlement: Boolean,
    val splits: List<LedgerSplit>,
    val currency: CurrencyOption = CurrencyOption.EUR
)

data class GlobalLedgerSummary(
    val groupNetBalancesByMember: Map<Long, Map<Long, Long>>,
    val groupSuggestedTransfers: Map<Long, List<SuggestedTransfer>>,
    val currentUserGroupBalances: Map<Long, Long>,
    val groupOwedToYouCents: Map<Long, Long>,
    val groupYouOweCents: Map<Long, Long>,
    val totalOwedToYouCents: Long,
    val totalYouOweCents: Long,
    val netBalanceCents: Long,
    val friendBalances: List<FriendBalance>,
    val groupNetBalancesByCurrency: Map<Long, Map<CurrencyOption, Map<Long, Long>>> = emptyMap(),
    val currentUserGroupBalancesByCurrency: Map<Long, Map<CurrencyOption, Long>> = emptyMap()
)

object BalanceCalculator {

    fun isGroupSettled(
        expenseCount: Int,
        suggestedTransfers: List<SuggestedTransfer>,
        memberCount: Int = 2,
        isManuallySettled: Boolean = false
    ): Boolean = suggestedTransfers.isEmpty() && (isManuallySettled || (memberCount >= 2 && expenseCount > 0))

    /**
     * Computes the signed impact of a single [entry] on [memberId].
     * Positive = member paid more than their owed share (owed money).
     * Negative = member owes money.
     *
     * Note: Settlements use the exact same double-entry invariant:
     * payer pays `amountCents`, receiver owes `amountCents`.
     */
    fun transactionDeltaForMember(entry: LedgerEntry, memberId: Long): Long {
        val paid = if (entry.paidByMemberId == memberId) entry.totalAmountCents else 0L
        val owed = entry.splits.filter { it.memberId == memberId }.sumOf { it.owedAmountCents }
        return paid - owed
    }

    /**
     * Computes each member's net balance within a single group (`paid - owed`).
     * The sum of all balances in a valid double-entry group equals 0.
     */
    fun computeGroupNetBalances(
        memberIds: List<Long>,
        entries: List<LedgerEntry>
    ): Map<Long, Long> {
        val balances = linkedMapOf<Long, Long>()
        memberIds.forEach { balances[it] = 0L }

        for (entry in entries) {
            balances[entry.paidByMemberId] =
                (balances[entry.paidByMemberId] ?: 0L) + entry.totalAmountCents
            for (split in entry.splits) {
                balances[split.memberId] =
                    (balances[split.memberId] ?: 0L) - split.owedAmountCents
            }
        }
        return balances
    }

    /**
     * Splitwise-style greedy minimum-cash-flow debt simplification.
     * Matches the largest debtor with the largest creditor until all balances settle to zero.
     */
    fun simplifyDebts(
        netBalances: Map<Long, Long>,
        membersById: Map<Long, Member>,
        currentUserId: Long,
        currency: CurrencyOption = CurrencyOption.EUR
    ): List<SuggestedTransfer> {
        val creditors = netBalances
            .filter { it.value > 0L }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Long, Long>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
            .toMutableList()

        val debtors = netBalances
            .filter { it.value < 0L }
            .entries
            .sortedWith(compareBy<Map.Entry<Long, Long>> { it.value }.thenBy { it.key })
            .map { it.key to -it.value }
            .toMutableList()

        val transfers = mutableListOf<SuggestedTransfer>()
        var cIdx = 0
        var dIdx = 0

        while (cIdx < creditors.size && dIdx < debtors.size) {
            val (creditorId, creditRemaining) = creditors[cIdx]
            val (debtorId, debtRemaining) = debtors[dIdx]

            val transferAmount = min(creditRemaining, debtRemaining)
            if (transferAmount > 0L) {
                transfers += SuggestedTransfer(
                    fromMemberId = debtorId,
                    fromMemberName = membersById[debtorId]?.name ?: "Member #$debtorId",
                    toMemberId = creditorId,
                    toMemberName = membersById[creditorId]?.name ?: "Member #$creditorId",
                    amountCents = transferAmount,
                    involvesCurrentUser = debtorId == currentUserId || creditorId == currentUserId,
                    currentUserIsPayer = debtorId == currentUserId,
                    currency = currency
                )
            }

            val newCredit = creditRemaining - transferAmount
            val newDebt = debtRemaining - transferAmount

            if (newCredit == 0L) cIdx++ else creditors[cIdx] = creditorId to newCredit
            if (newDebt == 0L) dIdx++ else debtors[dIdx] = debtorId to newDebt
        }

        return transfers
    }

    /**
     * Computes direct unsimplified pairwise netted transfers from individual expenses.
     * Used when the user disables "Simplify group debts" in Profile preferences.
     */
    fun pairwiseDebts(
        entries: List<LedgerEntry>,
        membersById: Map<Long, Member>,
        currentUserId: Long,
        currency: CurrencyOption = CurrencyOption.EUR
    ): List<SuggestedTransfer> {
        // pairNet[(a, b)] with a < b: positive means b owes a; negative means a owes b
        val pairNet = linkedMapOf<Pair<Long, Long>, Long>()

        for (entry in entries) {
            val payer = entry.paidByMemberId
            for (split in entry.splits) {
                val borrower = split.memberId
                if (borrower == payer || split.owedAmountCents <= 0L) continue
                if (payer < borrower) {
                    val key = payer to borrower
                    pairNet[key] = (pairNet[key] ?: 0L) + split.owedAmountCents
                } else {
                    val key = borrower to payer
                    pairNet[key] = (pairNet[key] ?: 0L) - split.owedAmountCents
                }
            }
        }

        return pairNet.entries.mapNotNull { (pair, net) ->
            val (a, b) = pair
            when {
                net > 0L -> SuggestedTransfer(
                    fromMemberId = b,
                    fromMemberName = membersById[b]?.name ?: "Member #$b",
                    toMemberId = a,
                    toMemberName = membersById[a]?.name ?: "Member #$a",
                    amountCents = net,
                    involvesCurrentUser = a == currentUserId || b == currentUserId,
                    currentUserIsPayer = b == currentUserId,
                    currency = currency
                )
                net < 0L -> SuggestedTransfer(
                    fromMemberId = a,
                    fromMemberName = membersById[a]?.name ?: "Member #$a",
                    toMemberId = b,
                    toMemberName = membersById[b]?.name ?: "Member #$b",
                    amountCents = -net,
                    involvesCurrentUser = a == currentUserId || b == currentUserId,
                    currentUserIsPayer = a == currentUserId,
                    currency = currency
                )
                else -> null
            }
        }.sortedByDescending { it.amountCents }
    }

    /**
     * Computes per-group balances, suggested transfers, overall owed/owe totals,
     * and person-by-person friend balances across all groups.
     *
     * Supports per-group identity via [identityMemberIdByGroup] so joining a shared trip
     * lets the user view balances from whichever participant they claimed in that trip.
     */
    fun computeGlobalLedger(
        groupMembers: Map<Long, List<Long>>,
        entriesByGroup: Map<Long, List<LedgerEntry>>,
        membersById: Map<Long, Member>,
        currentUserId: Long,
        simplifyDebts: Boolean,
        identityMemberIdByGroup: Map<Long, Long> = emptyMap(),
        simplifyDebtsByGroup: Map<Long, Boolean> = emptyMap()
    ): GlobalLedgerSummary {
        val groupNetBalances = linkedMapOf<Long, Map<Long, Long>>()
        val groupNetBalancesByCurrency = linkedMapOf<Long, Map<CurrencyOption, Map<Long, Long>>>()
        val groupTransfers = linkedMapOf<Long, List<SuggestedTransfer>>()
        val userGroupBalances = linkedMapOf<Long, Long>()
        val currentUserGroupBalancesByCurrency = linkedMapOf<Long, Map<CurrencyOption, Long>>()
        val groupOwedToYou = linkedMapOf<Long, Long>()
        val groupYouOwe = linkedMapOf<Long, Long>()

        for ((groupId, memberIds) in groupMembers) {
            val activeUserId = identityMemberIdByGroup[groupId] ?: currentUserId
            val entries = entriesByGroup[groupId].orEmpty()
            val shouldSimplify = simplifyDebtsByGroup[groupId] ?: simplifyDebts

            val entriesByCurrency = entries.groupBy { it.currency }
            val perCurrencyNetMap = linkedMapOf<CurrencyOption, Map<Long, Long>>()
            val perCurrencyUserBalances = linkedMapOf<CurrencyOption, Long>()
            val allTransfers = mutableListOf<SuggestedTransfer>()

            for ((cur, curEntries) in entriesByCurrency) {
                val curNetMap = computeGroupNetBalances(memberIds, curEntries)
                perCurrencyNetMap[cur] = curNetMap
                perCurrencyUserBalances[cur] = curNetMap[activeUserId] ?: 0L
                val curTransfers = if (shouldSimplify) {
                    simplifyDebts(curNetMap, membersById, activeUserId, cur)
                } else {
                    pairwiseDebts(curEntries, membersById, activeUserId, cur)
                }
                allTransfers += curTransfers
            }

            val combinedNetMap = computeGroupNetBalances(memberIds, entries)
            groupNetBalances[groupId] = combinedNetMap
            groupNetBalancesByCurrency[groupId] = perCurrencyNetMap
            userGroupBalances[groupId] = combinedNetMap[activeUserId] ?: 0L
            currentUserGroupBalancesByCurrency[groupId] = perCurrencyUserBalances
            groupTransfers[groupId] = allTransfers
            groupOwedToYou[groupId] = allTransfers
                .filter { it.toMemberId == activeUserId }
                .sumOf { it.amountCents }
            groupYouOwe[groupId] = allTransfers
                .filter { it.fromMemberId == activeUserId }
                .sumOf { it.amountCents }
        }

        val totalOwedToYou = userGroupBalances.values.sumOf { max(it, 0L) }
        val totalYouOwe = userGroupBalances.values.sumOf { max(-it, 0L) }
        val netBalance = totalOwedToYou - totalYouOwe

        // Aggregate friend balances from the suggested transfers involving the group's active user
        val friendNetMap = linkedMapOf<Long, Long>()
        for ((groupId, transfers) in groupTransfers) {
            val activeUserId = identityMemberIdByGroup[groupId] ?: currentUserId
            for (transfer in transfers) {
                if (transfer.toMemberId == activeUserId && transfer.fromMemberId != activeUserId) {
                    friendNetMap[transfer.fromMemberId] =
                        (friendNetMap[transfer.fromMemberId] ?: 0L) + transfer.amountCents
                } else if (transfer.fromMemberId == activeUserId && transfer.toMemberId != activeUserId) {
                    friendNetMap[transfer.toMemberId] =
                        (friendNetMap[transfer.toMemberId] ?: 0L) - transfer.amountCents
                }
            }
        }

        val activeSelfIds = identityMemberIdByGroup.values.toSet() + currentUserId
        val friendBalances = membersById.values
            .filter { !it.isCurrentUser && (it.id !in activeSelfIds || friendNetMap.containsKey(it.id)) }
            .map { member ->
                FriendBalance(
                    member = member,
                    netBalanceCents = friendNetMap[member.id] ?: 0L
                )
            }
            .sortedWith(
                compareByDescending<FriendBalance> { it.netBalanceCents != 0L }
                    .thenByDescending { kotlin.math.abs(it.netBalanceCents) }
                    .thenBy { it.member.name }
            )

        return GlobalLedgerSummary(
            groupNetBalancesByMember = groupNetBalances,
            groupSuggestedTransfers = groupTransfers,
            currentUserGroupBalances = userGroupBalances,
            groupOwedToYouCents = groupOwedToYou,
            groupYouOweCents = groupYouOwe,
            totalOwedToYouCents = totalOwedToYou,
            totalYouOweCents = totalYouOwe,
            netBalanceCents = netBalance,
            friendBalances = friendBalances,
            groupNetBalancesByCurrency = groupNetBalancesByCurrency,
            currentUserGroupBalancesByCurrency = currentUserGroupBalancesByCurrency
        )
    }
}
