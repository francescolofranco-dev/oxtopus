package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TripDateFormatterTest {

    private fun epochFor(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun formatTripDateRange_handlesSameDaySameMonthAndCrossMonth() {
        val nov27 = epochFor(2026, 11, 27)
        val nov29 = epochFor(2026, 11, 29)
        val dec2 = epochFor(2026, 12, 2)

        assertEquals(
            "Nov 29",
            TripDateFormatter.formatTripDateRange(nov29, emptyList(), ZoneOffset.UTC, referenceYear = 2026)
        )
        assertEquals(
            "Nov 27 - 29",
            TripDateFormatter.formatTripDateRange(nov29, listOf(nov27, nov29), ZoneOffset.UTC, referenceYear = 2026)
        )
        assertEquals(
            "Nov 27 - Dec 2",
            TripDateFormatter.formatTripDateRange(nov27, listOf(nov27, dec2), ZoneOffset.UTC, referenceYear = 2026)
        )
        assertEquals(
            "Nov 27 - 29, 2026",
            TripDateFormatter.formatTripDateRange(nov27, listOf(nov27, nov29), ZoneOffset.UTC, referenceYear = 2025)
        )
    }

    @Test
    fun formatMonthAndDay_andShortMemberName_formatCleanly() {
        val nov29 = epochFor(2026, 11, 29)
        assertEquals("Nov" to "29", TripDateFormatter.formatMonthAndDay(nov29, ZoneOffset.UTC))

        assertEquals("Karina P.", TripDateFormatter.shortMemberName("Karina Pavlova"))
        assertEquals("Dina N.", TripDateFormatter.shortMemberName("Dina Novak"))
        assertEquals("Alex", TripDateFormatter.shortMemberName("Alex"))
    }
}
