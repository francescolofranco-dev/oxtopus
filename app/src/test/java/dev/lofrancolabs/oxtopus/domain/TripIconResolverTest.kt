package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.IconKey
import org.junit.Assert.assertEquals
import org.junit.Test

class TripIconResolverTest {

    @Test
    fun resolveFromName_mapsTripKeywordsToExpectedIcons() {
        assertEquals(IconKey.PLANE, TripIconResolver.resolveFromName("Weekend in Lisbon"))
        assertEquals(IconKey.MOUNTAIN, TripIconResolver.resolveFromName("Alps Ski 2026"))
        assertEquals(IconKey.SUN, TripIconResolver.resolveFromName("Ibiza Beach"))
        assertEquals(IconKey.CAR, TripIconResolver.resolveFromName("Road trip California"))
        assertEquals(IconKey.UTENSILS, TripIconResolver.resolveFromName("Sushi dinner"))
        assertEquals(IconKey.HOME, TripIconResolver.resolveFromName("Lake Villa"))
    }
}
