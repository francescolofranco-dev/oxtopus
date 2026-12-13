package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.MemberShareDetail
import dev.lofrancolabs.oxtopus.model.SplitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripAdminRulesTest {

    private val self = Member(1L, "Francesco", isCurrentUser = true)
    private val sofia = Member(2L, "Sofia Silva", isCurrentUser = false)
    private val liam = Member(3L, "Liam Chen", isCurrentUser = false)

    private fun buildDetail(
        members: List<Member> = listOf(self, sofia, liam),
        balances: Map<Long, Long> = emptyMap(),
        activities: List<ActivityItemUiModel> = emptyList()
    ): GroupDetailUiModel {
        val summary = GroupSummary(
            id = 10L,
            name = "Lisbon Trip",
            icon = IconKey.PLANE,
            colorTheme = GroupThemeColor.MINT,
            members = members,
            currentUserBalanceCents = balances[self.id] ?: 0L,
            expenseCount = activities.size,
            identityMemberId = self.id,
            identityMemberName = self.name,
            currency = CurrencyOption.EUR
        )
        return GroupDetailUiModel(
            summary = summary,
            memberBalances = balances,
            suggestedTransfers = emptyList(),
            activities = activities
        )
    }

    @Test
    fun canDeleteTrip_onlyAllowsEmptyOrSoloTrips() {
        assertTrue(TripAdminRules.canDeleteTrip(0))
        assertTrue(TripAdminRules.canDeleteTrip(1))
        assertFalse(TripAdminRules.canDeleteTrip(2))
        assertFalse(TripAdminRules.canDeleteTrip(5))
    }

    @Test
    fun checkCanRemoveMember_allowsMemberWithZeroBalanceAndNoExpenses() {
        val detail = buildDetail(balances = mapOf(1L to 0L, 2L to 0L, 3L to 0L))
        assertEquals(MemberRemovalCheck.Allowed, TripAdminRules.checkCanRemoveMember(liam, detail))
    }

    @Test
    fun checkCanRemoveMember_blocksSelf() {
        val detail = buildDetail()
        val result = TripAdminRules.checkCanRemoveMember(self, detail)
        assertTrue(result is MemberRemovalCheck.Blocked)
    }

    @Test
    fun checkCanRemoveMember_blocksMemberWithNonZeroBalance() {
        val detail = buildDetail(balances = mapOf(1L to 1200L, 2L to -1200L))
        val result = TripAdminRules.checkCanRemoveMember(sofia, detail)
        assertTrue(result is MemberRemovalCheck.Blocked)
    }

    @Test
    fun checkCanRemoveMember_blocksMemberReferencedInExpenses() {
        val expense = ActivityItemUiModel(
            id = 1L,
            groupId = 10L,
            groupName = "Lisbon Trip",
            description = "Dinner",
            totalAmountCents = 2000L,
            currentUserDeltaCents = 1000L,
            paidByMemberId = self.id,
            paidByName = self.name,
            paidByLabel = "You paid",
            splitType = SplitType.EQUAL,
            categoryIcon = IconKey.RECEIPT,
            isSettlement = false,
            createdAtEpochMs = 1_000L,
            notes = "",
            shares = listOf(
                MemberShareDetail(self, 1000L),
                MemberShareDetail(sofia, 1000L)
            )
        )
        val detail = buildDetail(
            balances = mapOf(1L to 0L, 2L to 0L),
            activities = listOf(expense)
        )
        val result = TripAdminRules.checkCanRemoveMember(sofia, detail)
        assertTrue(result is MemberRemovalCheck.Blocked)
    }

    @Test
    fun checkCanLeaveTrip_blocksSoloTrip() {
        val detail = buildDetail(members = listOf(self), balances = mapOf(self.id to 0L))
        assertTrue(TripAdminRules.checkCanLeaveTrip(detail) is TripActionCheck.Blocked)
    }

    @Test
    fun checkCanLeaveTrip_blocksPositiveAndNegativeUnsettledBalances() {
        val positiveDetail = buildDetail(balances = mapOf(self.id to 1500L, sofia.id to -1500L))
        assertTrue(TripAdminRules.checkCanLeaveTrip(positiveDetail) is TripActionCheck.Blocked)

        val negativeDetail = buildDetail(balances = mapOf(self.id to -1500L, sofia.id to 1500L))
        assertTrue(TripAdminRules.checkCanLeaveTrip(negativeDetail) is TripActionCheck.Blocked)
    }

    @Test
    fun checkCanLeaveTrip_allowsSettledMultiMemberTrip() {
        val detail = buildDetail(balances = mapOf(self.id to 0L, sofia.id to -500L, liam.id to 500L))
        assertEquals(TripActionCheck.Allowed, TripAdminRules.checkCanLeaveTrip(detail))
    }

    @Test
    fun checkCanDeleteTrip_allowsSoloAndBlocksMultiMember() {
        val soloDetail = buildDetail(members = listOf(self))
        assertEquals(TripActionCheck.Allowed, TripAdminRules.checkCanDeleteTrip(soloDetail))

        val multiDetail = buildDetail(members = listOf(self, sofia))
        assertTrue(TripAdminRules.checkCanDeleteTrip(multiDetail) is TripActionCheck.Blocked)
    }

    @Test
    fun splitType_fromNameParsesCaseInsensitivelyWithEqualFallback() {
        assertEquals(SplitType.EQUAL, SplitType.fromName("equal"))
        assertEquals(SplitType.EXACT, SplitType.fromName("EXACT"))
        assertEquals(SplitType.PERCENT, SplitType.fromName("Percent"))
        assertEquals(SplitType.SHARES, SplitType.fromName("shares"))
        assertEquals(SplitType.EQUAL, SplitType.fromName("unknown"))
    }

    @Test
    fun checkCanLeaveAndRemove_blocksWhenMultiCurrencyBalancesCancelOut() {
        val summary = GroupSummary(
            id = 10L,
            name = "Multi Currency Trip",
            icon = IconKey.PLANE,
            colorTheme = GroupThemeColor.MINT,
            members = listOf(self, sofia),
            currentUserBalanceCents = 0L,
            expenseCount = 2,
            identityMemberId = self.id,
            identityMemberName = self.name,
            currency = CurrencyOption.EUR
        )
        val detail = GroupDetailUiModel(
            summary = summary,
            memberBalances = mapOf(self.id to 0L, sofia.id to 0L),
            suggestedTransfers = emptyList(),
            activities = emptyList(),
            memberBalancesByCurrency = mapOf(
                CurrencyOption.EUR to mapOf(self.id to 5000L, sofia.id to -5000L),
                CurrencyOption.USD to mapOf(self.id to -5000L, sofia.id to 5000L)
            )
        )

        assertTrue(TripAdminRules.checkCanLeaveTrip(detail) is TripActionCheck.Blocked)
        assertTrue(TripAdminRules.checkCanRemoveMember(sofia, detail) is MemberRemovalCheck.Blocked)
    }
}
