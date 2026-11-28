package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    fun format(amountCents: Long, currency: CurrencyOption): String {
        val absCents = abs(amountCents)
        return if (currency.decimalDigits == 0) {
            val whole = (absCents + 50L) / 100L
            val formatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
            "${currency.symbol}${formatter.format(whole)}"
        } else {
            val value = absCents / 100.0
            val formatter = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
            "${currency.symbol}${formatter.format(value)}"
        }
    }

    /**
     * Uses true minus sign U+2212 (`−`) when negative and `+` when positive,
     * matching the ShareMigo HTML template's signed() formatting.
     */
    fun formatSigned(amountCents: Long, currency: CurrencyOption): String {
        val prefix = when {
            amountCents < 0L -> "−"
            amountCents > 0L -> "+"
            else -> ""
        }
        return "$prefix${format(amountCents, currency)}"
    }

    fun centsToInputString(amountCents: Long, currency: CurrencyOption): String {
        if (amountCents <= 0L) return ""
        return if (currency.decimalDigits == 0) {
            ((amountCents + 50L) / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", amountCents / 100.0)
        }
    }

    fun parseInputToCents(raw: String, currency: CurrencyOption): Long? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toBigDecimalOrNull() ?: return null
        if (parsed <= java.math.BigDecimal.ZERO) return null
        return if (currency.decimalDigits == 0) {
            parsed.multiply(java.math.BigDecimal(100))
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .toLong()
        } else {
            parsed.multiply(java.math.BigDecimal(100))
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .toLong()
        }
    }
}
