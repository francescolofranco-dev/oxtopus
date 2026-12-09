package dev.lofrancolabs.oxtopus.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class OxtopusNotificationConfigTest {

    @Test
    fun `notification channel id matches backend pushService constant`() {
        assertEquals("oxtopus_trip_activity", OxtopusNotificationHelper.CHANNEL_ID_TRIP_ACTIVITY)
    }

    @Test
    fun `notification intent extra key is stable`() {
        assertEquals("extra_trip_share_token", OxtopusNotificationHelper.EXTRA_TRIP_SHARE_TOKEN)
    }
}
