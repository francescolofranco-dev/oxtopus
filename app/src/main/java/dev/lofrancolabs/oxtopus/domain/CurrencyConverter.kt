package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

data class ExchangeRateTable(
    val base: CurrencyOption = CurrencyOption.EUR,
    val rates: Map<CurrencyOption, Double>,
    val date: String,
    val isFallback: Boolean = false
) {
    fun rate(from: CurrencyOption, to: CurrencyOption): Double {
        if (from == to) return 1.0
        val fromRate = rates[from] ?: 1.0
        val toRate = rates[to] ?: 1.0
        if (fromRate <= 0.0 || toRate <= 0.0) return 1.0
        return toRate / fromRate
    }
}

object CurrencyConverter {

    val FALLBACK_RATES = ExchangeRateTable(
        base = CurrencyOption.EUR,
        rates = mapOf(
            CurrencyOption.EUR to 1.0,
            CurrencyOption.USD to 1.08,
            CurrencyOption.GBP to 0.84,
            CurrencyOption.CHF to 0.94,
            CurrencyOption.JPY to 163.0
        ),
        date = "Offline estimate",
        isFallback = true
    )

    fun convertAmountCents(
        amountCents: Long,
        from: CurrencyOption,
        to: CurrencyOption,
        table: ExchangeRateTable
    ): Long {
        if (from == to || amountCents == 0L) return amountCents
        val rate = BigDecimal.valueOf(table.rate(from, to))
        return if (to.decimalDigits == 0) {
            val whole = BigDecimal(amountCents)
                .multiply(rate)
                .divide(BigDecimal(100), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal(100))
                .toLong()
            if (amountCents > 0L) whole.coerceAtLeast(100L) else whole
        } else {
            val cents = BigDecimal(amountCents)
                .multiply(rate)
                .setScale(0, RoundingMode.HALF_UP)
                .toLong()
            if (amountCents > 0L) cents.coerceAtLeast(1L) else cents
        }
    }

    fun convertExpenseSplits(
        totalAmountCents: Long,
        splits: Map<Long, Long>,
        from: CurrencyOption,
        to: CurrencyOption,
        table: ExchangeRateTable
    ): Pair<Long, Map<Long, Long>> {
        if (from == to) return totalAmountCents to splits
        val convertedTotal = convertAmountCents(totalAmountCents, from, to, table)
        val positiveEntries = splits.filterValues { it > 0L }
        if (positiveEntries.isEmpty()) {
            return convertedTotal to emptyMap()
        }

        val unitStep = if (to.decimalDigits == 0) 100L else 1L
        val result = linkedMapOf<Long, Long>()
        for ((memberId, owed) in positiveEntries) {
            result[memberId] = convertAmountCents(owed, from, to, table)
        }

        var remainder = convertedTotal - result.values.sum()
        if (remainder != 0L) {
            val orderedIds = result.entries
                .sortedWith(compareByDescending<Map.Entry<Long, Long>> { it.value }.thenBy { it.key })
                .map { it.key }
            if (remainder > 0L) {
                val primaryId = orderedIds.first()
                result[primaryId] = (result[primaryId] ?: 0L) + remainder
            } else {
                var toSubtract = -remainder
                for (memberId in orderedIds) {
                    if (toSubtract <= 0L) break
                    val current = result[memberId] ?: 0L
                    val maxDeductible = ((current - unitStep).coerceAtLeast(0L) / unitStep) * unitStep
                    val deduct = minOf(toSubtract, maxDeductible)
                    if (deduct > 0L) {
                        result[memberId] = current - deduct
                        toSubtract -= deduct
                    }
                }
                if (toSubtract > 0L) {
                    for (memberId in orderedIds) {
                        if (toSubtract <= 0L) break
                        val current = result[memberId] ?: 0L
                        val deduct = minOf(toSubtract, current)
                        if (deduct > 0L) {
                            result[memberId] = current - deduct
                            toSubtract -= deduct
                        }
                    }
                }
            }
        }
        return convertedTotal to result
    }

    fun formatRate(from: CurrencyOption, to: CurrencyOption, table: ExchangeRateTable): String {
        val rate = table.rate(from, to)
        val formatted = if (rate >= 10.0) {
            String.format(Locale.US, "%.2f", rate)
        } else {
            String.format(Locale.US, "%.4f", rate)
        }
        return "1 ${from.code} = $formatted ${to.code}"
    }

    fun formatMultiCurrencyAmounts(
        amountsByCurrency: Map<CurrencyOption, Long>,
        primaryCurrency: CurrencyOption
    ): String {
        val nonZero = amountsByCurrency.filterValues { it != 0L }
        if (nonZero.isEmpty()) {
            return CurrencyFormatter.format(0L, primaryCurrency)
        }
        val ordered = nonZero.entries.sortedWith(
            compareByDescending<Map.Entry<CurrencyOption, Long>> { it.key == primaryCurrency }
                .thenBy { it.key.ordinal }
        )
        return ordered.joinToString(" · ") { (cur, cents) ->
            CurrencyFormatter.format(cents, cur)
        }
    }
}
