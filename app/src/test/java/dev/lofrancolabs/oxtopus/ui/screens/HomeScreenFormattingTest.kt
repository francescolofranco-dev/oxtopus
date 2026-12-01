package dev.lofrancolabs.oxtopus.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenFormattingTest {

    @Test
    fun formatTripEntryLabel_handlesZeroSingularAndPlural() {
        assertEquals("Open", formatTripEntryLabel(0))
        assertEquals("1 entry", formatTripEntryLabel(1))
        assertEquals("2 entries", formatTripEntryLabel(2))
        assertEquals("8 entries", formatTripEntryLabel(8))
    }
}
