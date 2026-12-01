package dev.lofrancolabs.oxtopus.ui.screens

import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import org.junit.Assert.assertEquals
import org.junit.Test

class TripDetailSettlementStateTest {

    @Test
    fun resolveTripSettlementState_coversAllTripStates() {
        assertEquals(
            TripSettlementState.SOLO_TRIP,
            resolveTripSettlementState(memberCount = 1, expenseCount = 0, transferCount = 0)
        )
        assertEquals(
            TripSettlementState.SOLO_TRIP,
            resolveTripSettlementState(memberCount = 1, expenseCount = 3, transferCount = 0)
        )
        assertEquals(
            TripSettlementState.NO_EXPENSES,
            resolveTripSettlementState(memberCount = 3, expenseCount = 0, transferCount = 0)
        )
        assertEquals(
            TripSettlementState.HAS_TRANSFERS,
            resolveTripSettlementState(memberCount = 3, expenseCount = 2, transferCount = 1)
        )
        assertEquals(
            TripSettlementState.ALL_SETTLED,
            resolveTripSettlementState(memberCount = 3, expenseCount = 2, transferCount = 0)
        )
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
