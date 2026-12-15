package dev.lofrancolabs.oxtopus.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferencesTest {

    @Test
    fun `defaults enable all notification events`() {
        val prefs = NotificationPreferences.ALL_ENABLED
        assertEquals(NotificationEventType.entries.size, prefs.enabledCount)
        NotificationEventType.entries.forEach { event ->
            assertTrue(prefs.isEnabled(event))
        }
        assertEquals(
            mapOf(
                "expense_added" to true,
                "expense_updated" to true,
                "expense_deleted" to true,
                "settlement_recorded" to true,
                "trip_settled" to true,
                "trip_reopened" to true,
                "member_joined" to true,
                "member_left" to true
            ),
            prefs.toWireMap()
        )
    }

    @Test
    fun `withEvent updates single event and enabledCount`() {
        val updated = NotificationPreferences.ALL_ENABLED
            .withEvent(NotificationEventType.EXPENSE_UPDATED, false)
            .withEvent(NotificationEventType.MEMBER_JOINED, false)

        assertEquals(NotificationEventType.entries.size - 2, updated.enabledCount)
        assertFalse(updated.isEnabled(NotificationEventType.EXPENSE_UPDATED))
        assertFalse(updated.isEnabled(NotificationEventType.MEMBER_JOINED))
        assertTrue(updated.isEnabled(NotificationEventType.EXPENSE_ADDED))
        assertTrue(updated.isEnabled(NotificationEventType.MEMBER_LEFT))
    }

    @Test
    fun `encodeToStorageString and decodeFromStorageString round-trip and handle malformed input`() {
        val original = NotificationPreferences.ALL_ENABLED
            .withEvent(NotificationEventType.EXPENSE_DELETED, false)
            .withEvent(NotificationEventType.TRIP_REOPENED, false)

        val encoded = original.encodeToStorageString()
        val decoded = NotificationPreferences.decodeFromStorageString(encoded)
        assertEquals(original, decoded)

        assertEquals(
            NotificationPreferences.ALL_ENABLED,
            NotificationPreferences.decodeFromStorageString(null)
        )
        assertEquals(
            NotificationPreferences.ALL_ENABLED,
            NotificationPreferences.decodeFromStorageString("")
        )
        val partial = NotificationPreferences.decodeFromStorageString(
            "unknown_key=0,expense_updated=0,settlement_recorded=false,malformed"
        )
        assertFalse(partial.isEnabled(NotificationEventType.EXPENSE_UPDATED))
        assertFalse(partial.isEnabled(NotificationEventType.SETTLEMENT_RECORDED))
        assertTrue(partial.isEnabled(NotificationEventType.EXPENSE_ADDED))
    }
}
