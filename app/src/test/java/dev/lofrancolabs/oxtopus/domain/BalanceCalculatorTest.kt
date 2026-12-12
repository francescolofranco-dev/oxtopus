package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.Member
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceCalculatorTest {

    private val members = listOf(
        Member(1L, "Alex Morgan", isCurrentUser = true),
        Member(2L, "Sofia Silva", isCurrentUser = false),
        Member(3L, "Liam Chen", isCurrentUser = false),
        Member(4L, "Maya Patel", isCurrentUser = false),
        Member(5L, "Jordan Lee", isCurrentUser = false),
        Member(6L, "Sam Rivera", isCurrentUser = false)
    ).associateBy { it.id }

    @Test
    fun seedDataScenario_producesExactTemplateBalances() {
        val lisbonEntries = listOf(
            // Dinner at the beach: €48 paid by Alex, split 4 ways -> +€36
            LedgerEntry(
                id = 1L, groupId = 1L, paidByMemberId = 1L, totalAmountCents = 4800L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 1200L), LedgerSplit(2L, 1200L), LedgerSplit(3L, 1200L), LedgerSplit(4L, 1200L))
            ),
            // Coffee & pastries: €16 paid by Sofia, split 4 ways -> -€4
            LedgerEntry(
                id = 3L, groupId = 1L, paidByMemberId = 2L, totalAmountCents = 1600L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 400L), LedgerSplit(2L, 400L), LedgerSplit(3L, 400L), LedgerSplit(4L, 400L))
            ),
            // Surf lessons: €75 paid by Alex, split 3 ways (Alex, Sofia, Liam) -> +€50
            LedgerEntry(
                id = 4L, groupId = 1L, paidByMemberId = 1L, totalAmountCents = 7500L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 2500L), LedgerSplit(2L, 2500L), LedgerSplit(3L, 2500L))
            )
        )

        val roommatesEntries = listOf(
            // Groceries: €39 paid by Jordan, split 3 ways -> -€13
            LedgerEntry(
                id = 2L, groupId = 2L, paidByMemberId = 5L, totalAmountCents = 3900L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 1300L), LedgerSplit(5L, 1300L), LedgerSplit(6L, 1300L))
            ),
            // Wi-Fi & electricity: €61.50 paid by Sam, split 3 ways -> -€20.50
            LedgerEntry(
                id = 5L, groupId = 2L, paidByMemberId = 6L, totalAmountCents = 6150L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 2050L), LedgerSplit(5L, 2050L), LedgerSplit(6L, 2050L))
            )
        )

        val ledger = BalanceCalculator.computeGlobalLedger(
            groupMembers = mapOf(
                1L to listOf(1L, 2L, 3L, 4L),
                2L to listOf(1L, 5L, 6L)
            ),
            entriesByGroup = mapOf(
                1L to lisbonEntries,
                2L to roommatesEntries
            ),
            membersById = members,
            currentUserId = 1L,
            simplifyDebts = true
        )

        assertEquals(8200L, ledger.currentUserGroupBalances[1L])
        assertEquals(-3350L, ledger.currentUserGroupBalances[2L])
        assertEquals(8200L, ledger.totalOwedToYouCents)
        assertEquals(3350L, ledger.totalYouOweCents)
        assertEquals(4850L, ledger.netBalanceCents)

        assertEquals("+€48.50", CurrencyFormatter.formatSigned(ledger.netBalanceCents, CurrencyOption.EUR))
        assertEquals("€82.00", CurrencyFormatter.format(ledger.totalOwedToYouCents, CurrencyOption.EUR))
        assertEquals("€33.50", CurrencyFormatter.format(ledger.totalYouOweCents, CurrencyOption.EUR))
    }

    @Test
    fun simplifyDebts_collapsesChainDebtIntoMinimumTransfers() {
        // Alice (1) -> Bob (2) -> Charlie (3): Alice owes Bob €20, Bob owes Charlie €20
        // Net balances: Alice = -2000, Bob = 0, Charlie = +2000 => single transfer Alice -> Charlie €20
        val entries = listOf(
            LedgerEntry(1L, 1L, paidByMemberId = 2L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(1L, 2000L))),
            LedgerEntry(2L, 1L, paidByMemberId = 3L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(2L, 2000L)))
        )

        val net = BalanceCalculator.computeGroupNetBalances(listOf(1L, 2L, 3L), entries)
        val simplified = BalanceCalculator.simplifyDebts(net, members, currentUserId = 1L)
        assertEquals(1, simplified.size)
        assertEquals(1L, simplified[0].fromMemberId)
        assertEquals(3L, simplified[0].toMemberId)
        assertEquals(2000L, simplified[0].amountCents)

        val pairwise = BalanceCalculator.pairwiseDebts(entries, members, currentUserId = 1L)
        assertEquals(2, pairwise.size)
    }

    @Test
    fun partialAndFullSettlement_updatesBalancesAccurately() {
        val expense = LedgerEntry(
            id = 1L, groupId = 1L, paidByMemberId = 2L, totalAmountCents = 4000L, isSettlement = false,
            splits = listOf(LedgerSplit(1L, 2000L), LedgerSplit(2L, 2000L))
        )
        val partialSettlement = LedgerEntry(
            id = 2L, groupId = 1L, paidByMemberId = 1L, totalAmountCents = 800L, isSettlement = true,
            splits = listOf(LedgerSplit(2L, 800L))
        )
        val finalSettlement = LedgerEntry(
            id = 3L, groupId = 1L, paidByMemberId = 1L, totalAmountCents = 1200L, isSettlement = true,
            splits = listOf(LedgerSplit(2L, 1200L))
        )

        val afterPartial = BalanceCalculator.computeGroupNetBalances(listOf(1L, 2L), listOf(expense, partialSettlement))
        assertEquals(-1200L, afterPartial[1L])
        assertEquals(1200L, afterPartial[2L])

        val afterFinal = BalanceCalculator.computeGroupNetBalances(listOf(1L, 2L), listOf(expense, partialSettlement, finalSettlement))
        assertEquals(0L, afterFinal[1L])
        assertEquals(0L, afterFinal[2L])
        assertTrue(BalanceCalculator.simplifyDebts(afterFinal, members, 1L).isEmpty())
    }

    @Test
    fun perGroupIdentity_computesBalancesFromClaimedParticipantPerspective() {
        // Lisbon trip: Dinner €48 paid by Alex (1) split 4 ways (€12 each),
        // Coffee €16 paid by Sofia (2) split 4 ways (€4 each)
        // Alex net = +36 - 4 = +32.00; Sofia net = -12 + 12 = 0.00; Liam net = -12 - 4 = -16.00
        val lisbonEntries = listOf(
            LedgerEntry(
                id = 1L, groupId = 1L, paidByMemberId = 1L, totalAmountCents = 4800L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 1200L), LedgerSplit(2L, 1200L), LedgerSplit(3L, 1200L), LedgerSplit(4L, 1200L))
            ),
            LedgerEntry(
                id = 2L, groupId = 1L, paidByMemberId = 2L, totalAmountCents = 1600L, isSettlement = false,
                splits = listOf(LedgerSplit(1L, 400L), LedgerSplit(2L, 400L), LedgerSplit(3L, 400L), LedgerSplit(4L, 400L))
            )
        )

        val asLiam = BalanceCalculator.computeGlobalLedger(
            groupMembers = mapOf(1L to listOf(1L, 2L, 3L, 4L)),
            entriesByGroup = mapOf(1L to lisbonEntries),
            membersById = members,
            currentUserId = 1L,
            simplifyDebts = true,
            identityMemberIdByGroup = mapOf(1L to 3L)
        )

        assertEquals(-1600L, asLiam.currentUserGroupBalances[1L])
        assertEquals(1600L, asLiam.totalYouOweCents)
        assertEquals(0L, asLiam.totalOwedToYouCents)
        assertEquals(-1600L, asLiam.netBalanceCents)
    }

    @Test
    fun isGroupSettled_tracksActiveVsArchivedLifecycle() {
        // Brand-new trip with 0 expenses stays active
        assertFalse(BalanceCalculator.isGroupSettled(expenseCount = 0, suggestedTransfers = emptyList(), memberCount = 2))

        // Solo 1-member trip with an expense stays active until other people join
        assertFalse(BalanceCalculator.isGroupSettled(expenseCount = 1, suggestedTransfers = emptyList(), memberCount = 1))

        val initialExpense = LedgerEntry(
            id = 1L,
            groupId = 1L,
            paidByMemberId = 1L,
            totalAmountCents = 4000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(1L, 2000L), LedgerSplit(2L, 2000L))
        )
        val unsettledNet = BalanceCalculator.computeGroupNetBalances(listOf(1L, 2L), listOf(initialExpense))
        val unsettledTransfers = BalanceCalculator.simplifyDebts(unsettledNet, members, currentUserId = 1L)
        assertFalse(BalanceCalculator.isGroupSettled(expenseCount = 1, suggestedTransfers = unsettledTransfers, memberCount = 2))

        val settlement = LedgerEntry(
            id = 2L,
            groupId = 1L,
            paidByMemberId = 2L,
            totalAmountCents = 2000L,
            isSettlement = true,
            splits = listOf(LedgerSplit(1L, 2000L))
        )
        val settledNet = BalanceCalculator.computeGroupNetBalances(listOf(1L, 2L), listOf(initialExpense, settlement))
        val settledTransfers = BalanceCalculator.simplifyDebts(settledNet, members, currentUserId = 1L)
        assertTrue(BalanceCalculator.isGroupSettled(expenseCount = 2, suggestedTransfers = settledTransfers, memberCount = 2))

        // Adding a new expense after settlement makes the trip active again
        val newExpense = LedgerEntry(
            id = 3L,
            groupId = 1L,
            paidByMemberId = 2L,
            totalAmountCents = 1000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(1L, 500L), LedgerSplit(2L, 500L))
        )
        val reopenedNet = BalanceCalculator.computeGroupNetBalances(
            listOf(1L, 2L),
            listOf(initialExpense, settlement, newExpense)
        )
        val reopenedTransfers = BalanceCalculator.simplifyDebts(reopenedNet, members, currentUserId = 1L)
        assertFalse(BalanceCalculator.isGroupSettled(expenseCount = 3, suggestedTransfers = reopenedTransfers, memberCount = 2))
    }

    @Test
    fun perTripOwedAndOwe_andPerTripSimplifyOverride_computeAccurately() {
        // Trip 1 (simplified): Alice (1) -> Bob (2) -> Charlie (3) €20 => simplified to Alice -> Charlie €20
        val trip1Entries = listOf(
            LedgerEntry(1L, 1L, paidByMemberId = 2L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(1L, 2000L))),
            LedgerEntry(2L, 1L, paidByMemberId = 3L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(2L, 2000L)))
        )
        // Trip 2 (direct / not simplified): same chain, Bob (2) is owed €20 by Alice and owes €20 to Charlie
        val trip2Entries = listOf(
            LedgerEntry(3L, 2L, paidByMemberId = 2L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(1L, 2000L))),
            LedgerEntry(4L, 2L, paidByMemberId = 3L, totalAmountCents = 2000L, isSettlement = false, splits = listOf(LedgerSplit(2L, 2000L)))
        )

        val ledger = BalanceCalculator.computeGlobalLedger(
            groupMembers = mapOf(
                1L to listOf(1L, 2L, 3L),
                2L to listOf(1L, 2L, 3L)
            ),
            entriesByGroup = mapOf(
                1L to trip1Entries,
                2L to trip2Entries
            ),
            membersById = members,
            currentUserId = 2L,
            simplifyDebts = true,
            simplifyDebtsByGroup = mapOf(
                1L to true,
                2L to false
            )
        )

        assertEquals(1, ledger.groupSuggestedTransfers[1L]?.size)
        assertEquals(0L, ledger.groupOwedToYouCents[1L])
        assertEquals(0L, ledger.groupYouOweCents[1L])

        assertEquals(2, ledger.groupSuggestedTransfers[2L]?.size)
        assertEquals(2000L, ledger.groupOwedToYouCents[2L])
        assertEquals(2000L, ledger.groupYouOweCents[2L])
    }

    @Test
    fun manualTripSettlement_allowsSettlingOneMemberOrEmptyTrips_unlessTransfersRemain() {
        assertTrue(
            BalanceCalculator.isGroupSettled(
                expenseCount = 1,
                suggestedTransfers = emptyList(),
                memberCount = 1,
                isManuallySettled = true
            )
        )
        assertTrue(
            BalanceCalculator.isGroupSettled(
                expenseCount = 0,
                suggestedTransfers = emptyList(),
                memberCount = 3,
                isManuallySettled = true
            )
        )

        val remainingTransfer = listOf(
            dev.lofrancolabs.oxtopus.model.SuggestedTransfer(
                fromMemberId = 1L,
                fromMemberName = "Alex Morgan",
                toMemberId = 2L,
                toMemberName = "Sofia Silva",
                amountCents = 2000L,
                involvesCurrentUser = true,
                currentUserIsPayer = true
            )
        )
        assertFalse(
            BalanceCalculator.isGroupSettled(
                expenseCount = 1,
                suggestedTransfers = remainingTransfer,
                memberCount = 2,
                isManuallySettled = true
            )
        )
    }

    @Test
    fun settleMyPart_thenSettleRemaining_progressesFromPartialToSettledTrip() {
        // Person 1 (You) owes Person 2 £20; Person 3 owes Person 4 £30
        val expense1 = LedgerEntry(
            id = 1L,
            groupId = 1L,
            paidByMemberId = 2L,
            totalAmountCents = 4000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(1L, 2000L), LedgerSplit(2L, 2000L))
        )
        val expense2 = LedgerEntry(
            id = 2L,
            groupId = 1L,
            paidByMemberId = 4L,
            totalAmountCents = 6000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(3L, 3000L), LedgerSplit(4L, 3000L))
        )

        val mySettlement = LedgerEntry(
            id = 3L,
            groupId = 1L,
            paidByMemberId = 1L,
            totalAmountCents = 2000L,
            isSettlement = true,
            splits = listOf(LedgerSplit(2L, 2000L))
        )
        val afterMyPartNet = BalanceCalculator.computeGroupNetBalances(
            listOf(1L, 2L, 3L, 4L),
            listOf(expense1, expense2, mySettlement)
        )
        assertEquals(0L, afterMyPartNet[1L])
        assertEquals(0L, afterMyPartNet[2L])
        assertEquals(-3000L, afterMyPartNet[3L])
        assertEquals(3000L, afterMyPartNet[4L])

        val afterMyPartTransfers = BalanceCalculator.simplifyDebts(afterMyPartNet, members, currentUserId = 1L)
        assertEquals(1, afterMyPartTransfers.size)
        assertFalse(afterMyPartTransfers[0].involvesCurrentUser)
        assertEquals(3L, afterMyPartTransfers[0].fromMemberId)
        assertEquals(4L, afterMyPartTransfers[0].toMemberId)
        assertEquals(3000L, afterMyPartTransfers[0].amountCents)
        assertFalse(
            BalanceCalculator.isGroupSettled(
                expenseCount = 3,
                suggestedTransfers = afterMyPartTransfers,
                memberCount = 4
            )
        )

        val remainingSettlement = LedgerEntry(
            id = 4L,
            groupId = 1L,
            paidByMemberId = 3L,
            totalAmountCents = 3000L,
            isSettlement = true,
            splits = listOf(LedgerSplit(4L, 3000L))
        )
        val afterAllNet = BalanceCalculator.computeGroupNetBalances(
            listOf(1L, 2L, 3L, 4L),
            listOf(expense1, expense2, mySettlement, remainingSettlement)
        )
        val afterAllTransfers = BalanceCalculator.simplifyDebts(afterAllNet, members, currentUserId = 1L)
        assertTrue(afterAllTransfers.isEmpty())
        assertTrue(
            BalanceCalculator.isGroupSettled(
                expenseCount = 4,
                suggestedTransfers = afterAllTransfers,
                memberCount = 4,
                isManuallySettled = true
            )
        )
    }

    @Test
    fun computeGlobalLedger_separatesTransfersByCurrencyWithoutCrossCanceling() {
        val testMembers = mapOf(
            1L to Member(1L, "You", isCurrentUser = true),
            2L to Member(2L, "Alex", isCurrentUser = false)
        )
        // You paid €20 split equally (Alex owes you €10)
        val eurEntry = LedgerEntry(
            id = 1L,
            groupId = 1L,
            paidByMemberId = 1L,
            totalAmountCents = 2000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(1L, 1000L), LedgerSplit(2L, 1000L)),
            currency = CurrencyOption.EUR
        )
        // Alex paid ¥2,000 split equally (You owe Alex ¥1,000 -> 100_000 cents)
        val jpyEntry = LedgerEntry(
            id = 2L,
            groupId = 1L,
            paidByMemberId = 2L,
            totalAmountCents = 200_000L,
            isSettlement = false,
            splits = listOf(LedgerSplit(1L, 100_000L), LedgerSplit(2L, 100_000L)),
            currency = CurrencyOption.JPY
        )

        val summary = BalanceCalculator.computeGlobalLedger(
            groupMembers = mapOf(1L to listOf(1L, 2L)),
            entriesByGroup = mapOf(1L to listOf(eurEntry, jpyEntry)),
            membersById = testMembers,
            currentUserId = 1L,
            simplifyDebts = true
        )

        val transfers = summary.groupSuggestedTransfers[1L].orEmpty()
        assertEquals(2, transfers.size)
        val eurTransfer = transfers.first { it.currency == CurrencyOption.EUR }
        val jpyTransfer = transfers.first { it.currency == CurrencyOption.JPY }
        assertEquals(2L, eurTransfer.fromMemberId)
        assertEquals(1L, eurTransfer.toMemberId)
        assertEquals(1000L, eurTransfer.amountCents)
        assertEquals(1L, jpyTransfer.fromMemberId)
        assertEquals(2L, jpyTransfer.toMemberId)
        assertEquals(100_000L, jpyTransfer.amountCents)
        assertEquals(1000L, summary.currentUserGroupBalancesByCurrency[1L]?.get(CurrencyOption.EUR))
        assertEquals(-100_000L, summary.currentUserGroupBalancesByCurrency[1L]?.get(CurrencyOption.JPY))
    }
}
