package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TripNameFormatterTest {

    @Test
    fun capitalizeWords_formatsTypingAndFullTripNames() {
        assertEquals("", TripNameFormatter.capitalizeWords(""))
        assertEquals("L", TripNameFormatter.capitalizeWords("l"))
        assertEquals("Li", TripNameFormatter.capitalizeWords("li"))
        assertEquals("Lisbon", TripNameFormatter.capitalizeWords("lisbon"))
        assertEquals("Lisbon ", TripNameFormatter.capitalizeWords("lisbon "))
        assertEquals("Lisbon T", TripNameFormatter.capitalizeWords("lisbon t"))
        assertEquals("Lisbon Trip", TripNameFormatter.capitalizeWords("lisbon trip"))
        assertEquals("Weekend  In  Rome", TripNameFormatter.capitalizeWords("weekend  in  rome"))
        assertEquals("Zurich & Genève", TripNameFormatter.capitalizeWords("zurich & genève"))
    }
}
