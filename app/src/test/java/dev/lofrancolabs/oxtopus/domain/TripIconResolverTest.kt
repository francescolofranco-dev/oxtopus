package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.IconKey
import org.junit.Assert.assertEquals
import org.junit.Test

class TripIconResolverTest {

    @Test
    fun resolveFromName_usesPlaneForAllTrips() {
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Weekend in Lisbon"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Alps Ski 2026"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Ibiza Beach"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Road trip California"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Sushi dinner"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Lake Villa"))
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName(""))
    }
}
