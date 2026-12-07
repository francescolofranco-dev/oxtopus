package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

class InviteLinkCodecTest {

    @Test
    fun roundTrip_preservesTripMembersExpensesAndSimplifyFlag() {
        val m1 = InviteLinkCodec.generateCompactSyncKey()
        val m2 = UUID.randomUUID().toString()
        val m3 = "custom-member-key"

        val payload = SharedTripPayload(
            shareToken = InviteLinkCodec.generateSecureShareToken(),
            groupName = "Weekend in Lisbon 🇵🇹",
            iconKey = "PLANE",
            colorKey = "MINT",
            currencyCode = "USD",
            sharedByName = "Alex Morgan",
            members = listOf(
                SharedMemberPayload(m1, "Alex Morgan", "SAND"),
                SharedMemberPayload(m2, "Sofia Silva", "MINT"),
                SharedMemberPayload(m3, "Liam Chen", "SKY")
            ),
            expenses = listOf(
                SharedExpensePayload(
                    syncKey = InviteLinkCodec.generateCompactSyncKey(),
                    description = "Pastéis de Belém & Café",
                    totalAmountCents = 1850L,
                    paidByMemberSyncKey = m1,
                    splitType = "EQUAL",
                    categoryIconKey = "COFFEE",
                    isSettlement = false,
                    createdAtEpochMs = 1_700_000_000_000L,
                    notes = "Morning snack",
                    splits = listOf(
                        SharedSplitPayload(m1, 616L),
                        SharedSplitPayload(m2, 617L),
                        SharedSplitPayload(m3, 617L)
                    )
                ),
                SharedExpensePayload(
                    syncKey = UUID.randomUUID().toString(),
                    description = "Settlement recorded",
                    totalAmountCents = 617L,
                    paidByMemberSyncKey = m2,
                    splitType = "EXACT",
                    categoryIconKey = "CHECK",
                    isSettlement = true,
                    createdAtEpochMs = 1_700_000_123_456L,
                    notes = "",
                    splits = listOf(SharedSplitPayload(m1, 617L))
                )
            ),
            simplifyDebts = false
        )

        val link = InviteLinkCodec.buildInviteUrl(payload)
        assertTrue(link.startsWith("https://lofrancolabs.dev/o?"))

        val decoded = InviteLinkCodec.decodeFromAnyText(link)
        assertTrue(decoded is InviteDecodeResult.Success)
        val restored = (decoded as InviteDecodeResult.Success).payload
        assertEquals(payload, restored)
    }

    @Test
    fun newTripInviteUrl_isCompactUnder90Characters() {
        val payload = SharedTripPayload(
            shareToken = InviteLinkCodec.generateSecureShareToken(),
            groupName = "Lisbon Trip",
            iconKey = "PLANE",
            colorKey = "MINT",
            currencyCode = "EUR",
            sharedByName = "Francesco",
            members = listOf(
                SharedMemberPayload(
                    syncKey = InviteLinkCodec.generateCompactSyncKey(),
                    name = "Francesco",
                    avatarColorKey = "SAND"
                )
            ),
            expenses = emptyList(),
            simplifyDebts = true
        )

        val url = InviteLinkCodec.buildInviteUrl(payload)
        assertTrue(url.startsWith("https://lofrancolabs.dev/o?"))
        assertTrue("Expected compact URL < 90 chars, got ${url.length}: $url", url.length < 90)

        val decoded = InviteLinkCodec.decodeFromAnyText(url)
        assertTrue(decoded is InviteDecodeResult.Success)
        assertEquals(payload, (decoded as InviteDecodeResult.Success).payload)
    }

    @Test
    fun decodeFromAnyText_supportsShortLegacyReferrerAndV2Payloads() {
        val payload = SharedTripPayload(
            shareToken = "trip-ski",
            groupName = "Alps Ski Trip",
            iconKey = "PLANE",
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
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/o?$token") is InviteDecodeResult.Success)
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/o/?$token") is InviteDecodeResult.Success)
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/oxtopus/join?d=$token") is InviteDecodeResult.Success)
        assertTrue(InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=$token") is InviteDecodeResult.Success)
        assertTrue(InviteLinkCodec.decodeFromAnyText("d=$token") is InviteDecodeResult.Success)

        val legacyV2Token = buildLegacyV2Token(payload)
        val fromLegacyV2 = InviteLinkCodec.decodeToken(legacyV2Token)
        assertTrue(fromLegacyV2 is InviteDecodeResult.Success)
        assertEquals("Alps Ski Trip", (fromLegacyV2 as InviteDecodeResult.Success).payload.groupName)
    }

    @Test
    fun generateSecureShareToken_producesUniqueCompactTokens() {
        val first = InviteLinkCodec.generateSecureShareToken()
        val second = InviteLinkCodec.generateSecureShareToken()
        assertTrue(first.length >= 14)
        assertTrue(second.length >= 14)
        assertNotEquals(first, second)
        assertTrue(first.matches(Regex("^[A-Za-z0-9_-]+$")))
    }

    @Test
    fun buildShareMessage_usesInviterNameAndTripLabel() {
        val basePayload = SharedTripPayload(
            shareToken = "trip-china",
            groupName = "China",
            iconKey = "PLANE",
            colorKey = "MINT",
            currencyCode = "EUR",
            sharedByName = "Francesco",
            members = listOf(SharedMemberPayload("m1", "Francesco", "SAND")),
            expenses = emptyList(),
            simplifyDebts = true
        )

        val withInviter = InviteLinkCodec.buildShareMessage(basePayload)
        assertTrue(withInviter.startsWith("Francesco invited you to the trip \"China\" on Oxtopus!\n"))
        assertTrue(InviteLinkCodec.decodeFromAnyText(withInviter) is InviteDecodeResult.Success)

        val withYou = InviteLinkCodec.buildShareMessage(basePayload.copy(sharedByName = "You"))
        assertTrue(withYou.startsWith("Join the trip \"China\" on Oxtopus!\n"))

        val withBlank = InviteLinkCodec.buildShareMessage(basePayload.copy(sharedByName = "   "))
        assertTrue(withBlank.startsWith("Join the trip \"China\" on Oxtopus!\n"))
    }

    @Test
    fun decodeFromAnyText_invalidInputReturnsError() {
        assertTrue(InviteLinkCodec.decodeFromAnyText("") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("https://example.com/hello") is InviteDecodeResult.Error)
        assertTrue(InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=not_valid_data_123") is InviteDecodeResult.Error)
    }

    private fun buildLegacyV2Token(payload: SharedTripPayload): String {
        val raw = ByteArrayOutputStream().use { rawOut ->
            DataOutputStream(rawOut).use { out ->
                out.writeInt(0x534D4731)
                out.writeByte(2)
                out.writeUTF(payload.shareToken)
                out.writeUTF(payload.groupName)
                out.writeUTF(payload.iconKey)
                out.writeUTF(payload.colorKey)
                out.writeUTF(payload.currencyCode)
                out.writeUTF(payload.sharedByName)
                out.writeInt(payload.members.size)
                for (m in payload.members) {
                    out.writeUTF(m.syncKey)
                    out.writeUTF(m.name)
                    out.writeUTF(m.avatarColorKey)
                }
                out.writeInt(payload.expenses.size)
                out.writeBoolean(payload.simplifyDebts)
                out.flush()
            }
            rawOut.toByteArray()
        }
        val compressed = ByteArrayOutputStream().use { compOut ->
            DeflaterOutputStream(compOut, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(raw) }
            compOut.toByteArray()
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
    }
}
