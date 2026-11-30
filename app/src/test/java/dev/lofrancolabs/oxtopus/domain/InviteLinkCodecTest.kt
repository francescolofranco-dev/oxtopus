package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteLinkCodecTest {

    @Test
    fun roundTrip_preservesTripMembersExpensesAndSimplifyFlag() {
        val payload = SharedTripPayload(
            shareToken = "trip-lisbon-2026",
            groupName = "Weekend in Lisbon 🇵🇹",
            iconKey = "PLANE",
            colorKey = "MINT",
            currencyCode = "USD",
            sharedByName = "Alex Morgan",
            members = listOf(
                SharedMemberPayload("member-alex", "Alex Morgan", "SAND"),
                SharedMemberPayload("member-sofia", "Sofia Silva", "MINT"),
                SharedMemberPayload("member-liam", "Liam Chen", "SKY")
            ),
            expenses = listOf(
                SharedExpensePayload(
                    syncKey = "exp-1",
                    description = "Pastéis de Belém & Café",
                    totalAmountCents = 1850L,
                    paidByMemberSyncKey = "member-alex",
                    splitType = "EQUAL",
                    categoryIconKey = "COFFEE",
                    isSettlement = false,
                    createdAtEpochMs = 1_700_000_000_000L,
                    notes = "Morning snack",
                    splits = listOf(
                        SharedSplitPayload("member-alex", 616L),
                        SharedSplitPayload("member-sofia", 617L),
                        SharedSplitPayload("member-liam", 617L)
                    )
                )
            ),
            simplifyDebts = false
        )

        val link = InviteLinkCodec.buildDeepLink(payload)
        assertTrue(link.startsWith("https://lofrancolabs.dev/oxtopus/join?d="))

        val decoded = InviteLinkCodec.decodeFromAnyText(link)
        assertTrue(decoded is InviteDecodeResult.Success)
        val restored = (decoded as InviteDecodeResult.Success).payload
        assertEquals(payload, restored)
    }

    @Test
    fun decodeFromAnyText_extractsLinkFromMultilineShareMessageAndLegacyScheme() {
        val payload = SharedTripPayload(
            shareToken = "trip-ski",
            groupName = "Alps Ski Trip",
            iconKey = "MOUNTAIN",
            colorKey = "MINT",
            currencyCode = "EUR",
            sharedByName = "Sofia",
            members = listOf(SharedMemberPayload("m1", "Sofia", "MINT")),
            expenses = emptyList(),
            simplifyDebts = true
        )

        val shareMessage = InviteLinkCodec.buildShareMessage(payload)
        val fromShareMessage = InviteLinkCodec.decodeFromAnyText(shareMessage)
        assertTrue(fromShareMessage is InviteDecodeResult.Success)
        assertEquals("Alps Ski Trip", (fromShareMessage as InviteDecodeResult.Success).payload.groupName)

        val token = InviteLinkCodec.encodeToToken(payload)
        val legacyLink = "Join here: oxtopus://join?d=$token"
        val fromLegacy = InviteLinkCodec.decodeFromAnyText(legacyLink)
        assertTrue(fromLegacy is InviteDecodeResult.Success)
        assertEquals("trip-ski", (fromLegacy as InviteDecodeResult.Success).payload.shareToken)
    }

    @Test
    fun generateSecureShareToken_producesUniqueHighEntropyTokens() {
        val first = InviteLinkCodec.generateSecureShareToken()
        val second = InviteLinkCodec.generateSecureShareToken()
        assertTrue(first.length >= 32)
        assertTrue(second.length >= 32)
        assertNotEquals(first, second)
        assertTrue(first.matches(Regex("^[A-Za-z0-9_-]+$")))
    }

    @Test
    fun decodeFromAnyText_invalidInputReturnsError() {
        assertTrue(InviteLinkCodec.decodeFromAnyText("") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://example.com/hello") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=not_valid_data_123") is InviteDecodeResult.Error)
    }
}
