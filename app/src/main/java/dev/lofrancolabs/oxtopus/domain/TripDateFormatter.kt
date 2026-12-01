package dev.lofrancolabs.oxtopus.domain

import java.time.Instant
import java.time.Year
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

object TripDateFormatter {

    fun formatTripDateRange(
        createdAtEpochMs: Long,
        activityEpochs: List<Long>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        referenceYear: Int = Year.now(zoneId).value
    ): String {
        val epochs = activityEpochs.ifEmpty { listOf(createdAtEpochMs) }
        val minEpoch = epochs.minOrNull() ?: createdAtEpochMs
        val maxEpoch = epochs.maxOrNull() ?: createdAtEpochMs

        val start = Instant.ofEpochMilli(minEpoch).atZone(zoneId).toLocalDate()
        val end = Instant.ofEpochMilli(maxEpoch).atZone(zoneId).toLocalDate()

        val startMonth = start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        val endMonth = end.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

        return when {
            start == end -> {
                if (start.year == referenceYear) {
                    "$startMonth ${start.dayOfMonth}"
                } else {
                    "$startMonth ${start.dayOfMonth}, ${start.year}"
                }
            }
            start.year == end.year && start.month == end.month -> {
                if (start.year == referenceYear) {
                    "$startMonth ${start.dayOfMonth} - ${end.dayOfMonth}"
                } else {
                    "$startMonth ${start.dayOfMonth} - ${end.dayOfMonth}, ${start.year}"
                }
            }
            start.year == end.year -> {
                if (start.year == referenceYear) {
                    "$startMonth ${start.dayOfMonth} - $endMonth ${end.dayOfMonth}"
                } else {
                    "$startMonth ${start.dayOfMonth} - $endMonth ${end.dayOfMonth}, ${start.year}"
                }
            }
            else -> {
                "$startMonth ${start.dayOfMonth}, ${start.year} - $endMonth ${end.dayOfMonth}, ${end.year}"
            }
        }
    }

    fun formatMonthAndDay(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<String, String> {
        val date = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        val month = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        return month to date.dayOfMonth.toString()
    }

    fun shortMemberName(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> fullName.trim()
            parts.size == 1 -> parts[0]
            else -> "${parts.first()} ${parts.last().first()}."
        }
    }
}
