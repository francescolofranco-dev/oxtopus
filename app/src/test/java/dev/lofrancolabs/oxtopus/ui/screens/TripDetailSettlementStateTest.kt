package dev.lofrancolabs.oxtopus.ui.screens

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripDetailSettlementStateTest {

    private fun buildMembers(count: Int): List<Member> = (1..count).map { idx ->
        Member(
            id = idx.toLong(),
            name = "Member $idx",
            isCurrentUser = idx == 1
        )
    }

    private fun buildDetail(
        memberCount: Int,
        expenseCount: Int,
        transfers: List<SuggestedTransfer>,
        isSettled: Boolean,
        isManuallySettled: Boolean = false
    ): GroupDetailUiModel {
        val summary = GroupSummary(
            id = 1L,
            name = "London Trip",
            icon = IconKey.PLANE,
            colorTheme = GroupThemeColor.MINT,
            members = buildMembers(memberCount),
            currentUserBalanceCents = 0L,
            expenseCount = expenseCount,
            identityMemberId = 1L,
            identityMemberName = "Member 1",
            isSettled = isSettled,
            currency = CurrencyOption.GBP,
            isManuallySettled = isManuallySettled
        )
        return GroupDetailUiModel(
            summary = summary,
            memberBalances = emptyMap(),
            suggestedTransfers = transfers,
            activities = emptyList()
        )
    }

    @Test
    fun computeTripSettlementOptions_singleMemberTripCanAlwaysSettleAndReopen() {
        val unsettledSolo = buildDetail(
            memberCount = 1,
            expenseCount = 2,
            transfers = emptyList(),
            isSettled = false,
            isManuallySettled = false
        )
        val unsettledOptions = computeTripSettlementOptions(unsettledSolo)
        assertFalse(unsettledOptions.isTripSettled)
        assertFalse(unsettledOptions.canSettleMyPart)
        assertTrue(unsettledOptions.canSettleWholeTrip)
        assertFalse(unsettledOptions.canReopenTrip)

        val settledSolo = buildDetail(
            memberCount = 1,
            expenseCount = 2,
            transfers = emptyList(),
            isSettled = true,
            isManuallySettled = true
        )
        val settledOptions = computeTripSettlementOptions(settledSolo)
        assertTrue(settledOptions.isTripSettled)
        assertFalse(settledOptions.canSettleMyPart)
        assertFalse(settledOptions.canSettleWholeTrip)
        assertTrue(settledOptions.canReopenTrip)
    }

    @Test
    fun computeTripSettlementOptions_supportsSettleMyPartAndWholeTripInPartialGroup() {
        val myTransfer = SuggestedTransfer(
            fromMemberId = 1L,
            fromMemberName = "Member 1",
            toMemberId = 2L,
            toMemberName = "Member 2",
            amountCents = 2000L,
            involvesCurrentUser = true,
            currentUserIsPayer = true
        )
        val otherTransfer = SuggestedTransfer(
            fromMemberId = 3L,
            fromMemberName = "Member 3",
            toMemberId = 4L,
            toMemberName = "Member 4",
            amountCents = 3000L,
            involvesCurrentUser = false,
            currentUserIsPayer = false
        )

        val beforeMyPart = computeTripSettlementOptions(
            buildDetail(
                memberCount = 4,
                expenseCount = 2,
                transfers = listOf(myTransfer, otherTransfer),
                isSettled = false
            )
        )
        assertEquals(1, beforeMyPart.myTransfers.size)
        assertEquals(1, beforeMyPart.otherTransfers.size)
        assertTrue(beforeMyPart.canSettleMyPart)
        assertTrue(beforeMyPart.canSettleWholeTrip)

        val afterMyPart = computeTripSettlementOptions(
            buildDetail(
                memberCount = 4,
                expenseCount = 3,
                transfers = listOf(otherTransfer),
                isSettled = false
            )
        )
        assertTrue(afterMyPart.myTransfers.isEmpty())
        assertEquals(1, afterMyPart.otherTransfers.size)
        assertFalse(afterMyPart.canSettleMyPart)
        assertTrue(afterMyPart.canSettleWholeTrip)
    }

    @Test
    fun formatTransferHeadline_formatsCurrentUserAndOtherMemberDirections() {
        val currentUserPays = SuggestedTransfer(
            fromMemberId = 1L,
            fromMemberName = "Alex Morgan",
            toMemberId = 2L,
            toMemberName = "Sofia Silva",
            amountCents = 1200L,
            involvesCurrentUser = true,
            currentUserIsPayer = true
        )
        assertEquals("You owe Sofia S.", formatTransferHeadline(currentUserPays, identityMemberId = 1L))

        val currentUserReceives = SuggestedTransfer(
            fromMemberId = 2L,
            fromMemberName = "Sofia Silva",
            toMemberId = 1L,
            toMemberName = "Alex Morgan",
            amountCents = 1200L,
            involvesCurrentUser = true,
            currentUserIsPayer = false
        )
        assertEquals("Sofia S. owes you", formatTransferHeadline(currentUserReceives, identityMemberId = 1L))

        val thirdPartyTransfer = SuggestedTransfer(
            fromMemberId = 2L,
            fromMemberName = "Sofia Silva",
            toMemberId = 3L,
            toMemberName = "Liam Chen",
            amountCents = 800L,
            involvesCurrentUser = false,
            currentUserIsPayer = false
        )
        assertEquals("Sofia S. owes Liam C.", formatTransferHeadline(thirdPartyTransfer, identityMemberId = 1L))
    }
}
