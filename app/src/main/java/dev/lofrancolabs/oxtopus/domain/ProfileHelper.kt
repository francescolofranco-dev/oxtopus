package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import kotlin.math.abs

data class SelfProfileStats(
    val tripCount: Int,
    val paidValue: String,
    val paidLabel: String,
    val netValue: String,
    val netLabel: String,
    val netSign: Int
)

object ProfileHelper {

    private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")

    fun needsDisplayName(userName: String): Boolean {
        val trimmed = userName.trim()
        return trimmed.isEmpty() || trimmed.equals("You", ignoreCase = true)
    }

    fun formatCurrentUserLabel(name: String): String {
        val trimmed = name.trim()
        return if (trimmed.isEmpty() || trimmed.equals("You", ignoreCase = true)) {
            "You"
        } else {
            "You ($trimmed)"
        }
    }

    fun validateDisplayName(input: String): String? {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> "Enter your name"
            trimmed.equals("You", ignoreCase = true) -> "Please choose your own name instead of \"You\""
            else -> null
        }
    }

    fun validateOptionalEmail(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return if (EMAIL_REGEX.matches(trimmed)) null else "Enter a valid email address"
    }

    fun tripsForProfile(
        allTrips: List<GroupSummary>,
        memberId: Long,
        isSelf: Boolean
    ): List<GroupSummary> {
        if (isSelf) return allTrips
        return allTrips.filter { trip -> trip.members.any { it.id == memberId } }
    }

    fun computeSelfStats(trips: List<GroupSummary>): SelfProfileStats {
        val paidByCurrency = trips
            .groupBy { it.currency }
            .mapValues { (_, list) -> list.sumOf { it.youPaidCents } }
            .filterValues { it > 0L }

        val (paidValue, paidLabel) = when {
            paidByCurrency.isEmpty() -> {
                val fallbackCurrency = trips.firstOrNull()?.currency ?: CurrencyOption.EUR
                CurrencyFormatter.format(0L, fallbackCurrency) to "Paid"
            }
            paidByCurrency.size == 1 -> {
                val (cur, sum) = paidByCurrency.entries.first()
                CurrencyFormatter.format(sum, cur) to "Paid"
            }
            else -> {
                val dominant = paidByCurrency.maxBy { it.value }
                CurrencyFormatter.format(dominant.value, dominant.key) to "Paid (${dominant.key.code})"
            }
        }

        val netByCurrency = trips
            .groupBy { it.currency }
            .mapValues { (_, list) -> list.sumOf { it.currentUserBalanceCents } }
            .filterValues { it != 0L }

        val (netValue, netLabel, netSign) = when {
            netByCurrency.isEmpty() -> Triple("Even", "Net", 0)
            netByCurrency.size == 1 -> {
                val (cur, net) = netByCurrency.entries.first()
                Triple(
                    CurrencyFormatter.formatSigned(net, cur),
                    "Net",
                    if (net > 0L) 1 else -1
                )
            }
            else -> {
                val dominant = netByCurrency.maxBy { abs(it.value) }
                Triple(
                    CurrencyFormatter.formatSigned(dominant.value, dominant.key),
                    "Net (${dominant.key.code})",
                    if (dominant.value > 0L) 1 else -1
                )
            }
        }

        return SelfProfileStats(
            tripCount = trips.size,
            paidValue = paidValue,
            paidLabel = paidLabel,
            netValue = netValue,
            netLabel = netLabel,
            netSign = netSign
        )
    }
}
