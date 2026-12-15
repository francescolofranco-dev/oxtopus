package dev.lofrancolabs.oxtopus.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncModelsTest {

    @Test
    fun `CloudTripDoc round-trips toMap and fromMap`() {
        val original = CloudTripDoc(
            shareToken = "tripShareTok123",
            name = "Lisbon 2026",
            iconKey = "PLANE",
            colorKey = "MINT",
            currencyCode = "EUR",
            simplifyDebts = true,
            isManuallySettled = false,
            coverPhotoStoragePath = "trips/tripShareTok123/cover/c1.jpg",
            createdAtEpochMs = 1_700_000_000_000L,
            updatedAtEpochMs = 1_700_000_005_000L,
            memberUids = listOf("uid-1", "uid-2"),
            lastActorUid = "uid-1",
            lastActorName = "Francesco"
        )

        val map = original.toMap()
        val parsed = CloudTripDoc.fromMap(map)

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun `CloudMemberDoc round-trips and handles malformed maps safely`() {
        val member = CloudMemberDoc(
            syncKey = "memSyncKey1",
            name = "Elena",
            avatarColorKey = "LILAC",
            avatarStoragePath = "users/uid-2/avatar/a1.jpg",
            claimedByUid = "uid-2",
            leftTrip = true,
            updatedAtEpochMs = 12345L
        )
        val parsed = CloudMemberDoc.fromMap(member.toMap())
        assertEquals(member, parsed)

        assertNull(CloudMemberDoc.fromMap(mapOf("name" to "NoSyncKey")))
    }

    @Test
    fun `CloudMemberDoc toMap omits claimedByUid when null and includes it when set`() {
        val unclaimed = CloudMemberDoc(
            syncKey = "memUnclaimed",
            name = "Alex",
            claimedByUid = null
        )
        assertFalse(unclaimed.toMap().containsKey("claimedByUid"))

        val claimed = CloudMemberDoc(
            syncKey = "memClaimed",
            name = "Elena",
            claimedByUid = "uid-2"
        )
        assertTrue(claimed.toMap().containsKey("claimedByUid"))
        assertEquals("uid-2", claimed.toMap()["claimedByUid"])
    }

    @Test
    fun `CloudExpenseDoc round-trips splits and soft delete metadata`() {
        val expense = CloudExpenseDoc(
            syncKey = "expSync1",
            description = "Ferry tickets",
            totalAmountCents = 4200L,
            paidByMemberSyncKey = "mem1",
            splitType = "EQUAL",
            categoryIconKey = "RECEIPT",
            isSettlement = false,
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 2000L,
            notes = "Round trip",
            splits = listOf(
                CloudSplitDoc("mem1", 2100L),
                CloudSplitDoc("mem2", 2100L)
            ),
            receiptPhotoStoragePath = "trips/tok/receipts/expSync1/r1.jpg",
            deleted = false,
            actorUid = "uid-1",
            actorName = "Francesco"
        )

        val parsed = CloudExpenseDoc.fromMap(expense.toMap())
        assertEquals(expense, parsed)

        assertNull(CloudExpenseDoc.fromMap(mapOf("description" to "Missing payer"), fallbackSyncKey = "e1"))
    }

    @Test
    fun `CloudUserProfile and CloudStoragePaths produce expected keys and paths`() {
        val profileMap = CloudUserProfile(
            uid = "uid-1",
            displayName = "Francesco",
            email = "fra@example.com",
            avatarStoragePath = "users/uid-1/avatar/pic.jpg",
            pushNotificationsEnabled = true,
            emailNotificationsEnabled = false,
            pushNotificationPreferences = mapOf("expense_added" to true, "expense_updated" to false),
            emailNotificationPreferences = mapOf("expense_added" to false),
            updatedAtEpochMs = 999L
        ).toMap()

        assertEquals("uid-1", profileMap["uid"])
        assertEquals("fra@example.com", profileMap["email"])
        assertEquals(true, profileMap["pushNotificationsEnabled"])
        assertEquals(false, profileMap["emailNotificationsEnabled"])
        assertEquals(
            mapOf("expense_added" to true, "expense_updated" to false),
            profileMap["pushNotificationPreferences"]
        )
        assertEquals(
            mapOf("expense_added" to false),
            profileMap["emailNotificationPreferences"]
        )

        assertEquals("trips/tok1/cover/f1.jpg", CloudStoragePaths.coverPath("tok1", "f1"))
        assertEquals("trips/tok1/receipts/exp1/r1.jpg", CloudStoragePaths.receiptPath("tok1", "exp1", "r1"))
        assertEquals("users/uid1/avatar/a1.jpg", CloudStoragePaths.avatarPath("uid1", "a1"))
    }

    @Test
    fun `CloudActivityLogDoc round-trips and ignores malformed maps`() {
        val log = CloudActivityLogDoc(
            syncKey = "act-1",
            eventType = "expense_updated",
            actorMemberSyncKey = "mem1",
            actorUid = "uid-1",
            actorName = "Francesco",
            title = "Dinner",
            detail = "€40.00 → €45.00",
            amountCents = 4500L,
            currencyCode = "EUR",
            relatedExpenseSyncKey = "exp1",
            createdAtEpochMs = 1_700_000_050_000L
        )

        val parsed = CloudActivityLogDoc.fromMap(log.toMap())
        assertEquals(log, parsed)

        assertNull(CloudActivityLogDoc.fromMap(mapOf("title" to "Missing eventType"), fallbackSyncKey = "act-2"))
        assertNull(CloudActivityLogDoc.fromMap(mapOf("eventType" to "trip_created")))
    }
}
