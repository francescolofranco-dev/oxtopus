package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileHelperTest {

    private fun trip(
        id: Long,
        currency: CurrencyOption = CurrencyOption.EUR,
        youPaidCents: Long = 0L,
        balanceCents: Long = 0L
    ): GroupSummary = GroupSummary(
        id = id,
        name = "Trip $id",
        icon = IconKey.PLANE,
        colorTheme = GroupThemeColor.MINT,
        members = emptyList(),
        currentUserBalanceCents = balanceCents,
        expenseCount = 1,
        currency = currency,
        youPaidCents = youPaidCents
    )

    @Test
    fun needsDisplayName_detectsBlankAndDefaultYou() {
        assertTrue(ProfileHelper.needsDisplayName(""))
        assertTrue(ProfileHelper.needsDisplayName("   "))
        assertTrue(ProfileHelper.needsDisplayName("You"))
        assertTrue(ProfileHelper.needsDisplayName("you"))
        assertTrue(ProfileHelper.needsDisplayName(" YOU "))
        assertFalse(ProfileHelper.needsDisplayName("Alex"))
        assertFalse(ProfileHelper.needsDisplayName("Youssef"))
    }

    @Test
    fun formatCurrentUserLabel_avoidsRepeatingYou() {
        assertEquals("You", ProfileHelper.formatCurrentUserLabel("You"))
        assertEquals("You", ProfileHelper.formatCurrentUserLabel("you"))
        assertEquals("You", ProfileHelper.formatCurrentUserLabel(""))
        assertEquals("You", ProfileHelper.formatCurrentUserLabel("   "))
        assertEquals("You (Alex)", ProfileHelper.formatCurrentUserLabel("Alex"))
        assertEquals("You (Alex)", ProfileHelper.formatCurrentUserLabel(" Alex "))
    }

    @Test
    fun validateDisplayName_rejectsBlankAndYouAndAcceptsValidNames() {
        assertEquals("Enter your name", ProfileHelper.validateDisplayName(""))
        assertEquals("Enter your name", ProfileHelper.validateDisplayName("   "))
        assertEquals("Please choose your own name instead of \"You\"", ProfileHelper.validateDisplayName("You"))
        assertEquals("Please choose your own name instead of \"You\"", ProfileHelper.validateDisplayName(" you "))
        assertNull(ProfileHelper.validateDisplayName("Alex"))
        assertNull(ProfileHelper.validateDisplayName("Youssef"))
    }

    @Test
    fun validateOptionalEmail_allowsBlankAndValidEmails() {
        assertNull(ProfileHelper.validateOptionalEmail(""))
        assertNull(ProfileHelper.validateOptionalEmail("   "))
        assertNull(ProfileHelper.validateOptionalEmail("francesco@example.com"))
        assertNull(ProfileHelper.validateOptionalEmail("  user.name+trip@domain.co.uk  "))
    }

    @Test
    fun validateOptionalEmail_rejectsMalformedEmails() {
        assertEquals("Enter a valid email address", ProfileHelper.validateOptionalEmail("francesco"))
        assertEquals("Enter a valid email address", ProfileHelper.validateOptionalEmail("user@"))
        assertEquals("Enter a valid email address", ProfileHelper.validateOptionalEmail("@domain.com"))
        assertEquals("Enter a valid email address", ProfileHelper.validateOptionalEmail("user@domain"))
        assertEquals("Enter a valid email address", ProfileHelper.validateOptionalEmail("user name@domain.com"))
    }

    @Test
    fun computeSelfStats_emptyTrips() {
        val stats = ProfileHelper.computeSelfStats(emptyList())
        assertEquals(0, stats.tripCount)
        assertEquals("€0.00", stats.paidValue)
        assertEquals("Paid", stats.paidLabel)
        assertEquals("Even", stats.netValue)
        assertEquals("Net", stats.netLabel)
        assertEquals(0, stats.netSign)
    }

    @Test
    fun computeSelfStats_singleCurrencyPositiveAndNegative() {
        val positive = ProfileHelper.computeSelfStats(
            listOf(
                trip(1L, CurrencyOption.EUR, youPaidCents = 12000L, balanceCents = 4250L),
                trip(2L, CurrencyOption.EUR, youPaidCents = 8000L, balanceCents = -1000L)
            )
        )
        assertEquals(2, positive.tripCount)
        assertEquals("€200.00", positive.paidValue)
        assertEquals("Paid", positive.paidLabel)
        assertEquals("+€32.50", positive.netValue)
        assertEquals("Net", positive.netLabel)
        assertEquals(1, positive.netSign)

        val negative = ProfileHelper.computeSelfStats(
            listOf(
                trip(1L, CurrencyOption.USD, youPaidCents = 5000L, balanceCents = -2500L)
            )
        )
        assertEquals(1, negative.tripCount)
        assertEquals("$50.00", negative.paidValue)
        assertEquals("Paid", negative.paidLabel)
        assertEquals("−$25.00", negative.netValue)
        assertEquals("Net", negative.netLabel)
        assertEquals(-1, negative.netSign)

        val even = ProfileHelper.computeSelfStats(
            listOf(
                trip(1L, CurrencyOption.EUR, youPaidCents = 5000L, balanceCents = 1500L),
                trip(2L, CurrencyOption.EUR, youPaidCents = 2500L, balanceCents = -1500L)
            )
        )
        assertEquals("€75.00", even.paidValue)
        assertEquals("Even", even.netValue)
        assertEquals(0, even.netSign)
    }

    @Test
    fun computeSelfStats_multiCurrencyPicksDominantWithoutMixingSums() {
        val stats = ProfileHelper.computeSelfStats(
            listOf(
                trip(1L, CurrencyOption.EUR, youPaidCents = 20000L, balanceCents = 3000L),
                trip(2L, CurrencyOption.USD, youPaidCents = 50000L, balanceCents = -8500L)
            )
        )
        assertEquals(2, stats.tripCount)
        assertEquals("$500.00", stats.paidValue)
        assertEquals("Paid (USD)", stats.paidLabel)
        assertEquals("−$85.00", stats.netValue)
        assertEquals("Net (USD)", stats.netLabel)
        assertEquals(-1, stats.netSign)
    }

    @Test
    fun tripsForProfile_selfIncludesJoinedTripsWithDifferentIdentityId() {
        val localSelf = Member(id = 1L, name = "Francesco", isCurrentUser = true)
        val friend = Member(id = 2L, name = "Alex", isCurrentUser = false)
        val joinedSelf = Member(id = 3L, name = "Francesco", isCurrentUser = false)

        val localTrip = trip(10L).copy(members = listOf(localSelf), identityMemberId = 1L)
        val joinedTrip = trip(20L).copy(members = listOf(friend, joinedSelf), identityMemberId = 3L)

        val result = ProfileHelper.tripsForProfile(
            allTrips = listOf(localTrip, joinedTrip),
            memberId = 1L,
            isSelf = true
        )
        assertEquals(listOf(10L, 20L), result.map { it.id })
    }

    @Test
    fun tripsForProfile_otherMemberFiltersByMemberId() {
        val localSelf = Member(id = 1L, name = "Francesco", isCurrentUser = true)
        val friend = Member(id = 2L, name = "Alex", isCurrentUser = false)
        val joinedSelf = Member(id = 3L, name = "Francesco", isCurrentUser = false)

        val localTrip = trip(10L).copy(members = listOf(localSelf), identityMemberId = 1L)
        val joinedTrip = trip(20L).copy(members = listOf(friend, joinedSelf), identityMemberId = 3L)

        val result = ProfileHelper.tripsForProfile(
            allTrips = listOf(localTrip, joinedTrip),
            memberId = 2L,
            isSelf = false
        )
        assertEquals(listOf(20L), result.map { it.id })
    }
}
