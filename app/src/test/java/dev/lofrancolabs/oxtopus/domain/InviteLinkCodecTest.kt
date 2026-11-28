package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteLinkCodecTest {

    @Test
    fun roundTrip_preservesTripMembersExpensesAndUtf8() {
        val payload = SharedTripPayload(
            shareToken = "trip-lisbon-2026",
            groupName = "Weekend in Lisbon 🇵🇹",
            iconKey = "PLANE",
            colorKey = "SAND",
            currencyCode = "EUR",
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
            )
        )

        val link = InviteLinkCodec.buildDeepLink(payload)
        assertTrue(link.startsWith("oxtopus://join?d="))

        val decoded = InviteLinkCodec.decodeFromAnyText(link)
        assertTrue(decoded is InviteDecodeResult.Success)
        val restored = (decoded as InviteDecodeResult.Success).payload
        assertEquals(payload, restored)
    }

    @Test
    fun decodeFromAnyText_extractsLinkFromMultilineShareMessageAndHttpsUrl() {
        val payload = SharedTripPayload(
            shareToken = "trip-ski",
            groupName = "Alps Ski Trip",
            iconKey = "PLANE",
            colorKey = "SKY",
            currencyCode = "EUR",
            sharedByName = "Sofia",
            members = listOf(SharedMemberPayload("m1", "Sofia", "MINT")),
            expenses = emptyList()
        )

        val shareMessage = InviteLinkCodec.buildShareMessage(payload)
        val fromShareMessage = InviteLinkCodec.decodeFromAnyText(shareMessage)
        assertTrue(fromShareMessage is InviteDecodeResult.Success)
        assertEquals("Alps Ski Trip", (fromShareMessage as InviteDecodeResult.Success).payload.groupName)

        val token = InviteLinkCodec.encodeToToken(payload)
        val httpsLink = "Check this out: https://lofrancolabs.dev/oxtopus/join?d=$token"
        val fromHttps = InviteLinkCodec.decodeFromAnyText(httpsLink)
        assertTrue(fromHttps is InviteDecodeResult.Success)
        assertEquals("trip-ski", (fromHttps as InviteDecodeResult.Success).payload.shareToken)
    }

    @Test
    fun decodeFromAnyText_invalidInputReturnsError() {
        assertTrue(InviteLinkCodec.decodeFromAnyText("") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://example.com/hello") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=not_valid_data_123") is InviteDecodeResult.Error)
    }
}
