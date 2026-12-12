package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

sealed class AmountInputResult {
    data class Valid(val cents: Long) : AmountInputResult()
    data class Invalid(val message: String) : AmountInputResult()
}

object CurrencyFormatter {

    const val MAX_AMOUNT_CENTS: Long = 99_999_999_999L
    private val MAX_AMOUNT_CENTS_BD = BigDecimal(MAX_AMOUNT_CENTS)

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

    fun validateAndParseInput(raw: String, currency: CurrencyOption): AmountInputResult {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) {
            return AmountInputResult.Invalid("Enter an amount greater than zero.")
        }
        val parsed = normalized.toBigDecimalOrNull()
            ?: return AmountInputResult.Invalid("Enter a valid amount greater than zero.")
        if (parsed <= BigDecimal.ZERO) {
            return AmountInputResult.Invalid("Enter a valid amount greater than zero.")
        }

        val dotIndex = normalized.indexOf('.')
        val fractional = if (dotIndex >= 0) normalized.substring(dotIndex + 1) else ""
        if (currency.decimalDigits == 0) {
            if (fractional.isNotEmpty() || parsed.scale() > 0) {
                return AmountInputResult.Invalid("${currency.code} amounts must be whole numbers.")
            }
        } else if (fractional.length > currency.decimalDigits || parsed.scale() > currency.decimalDigits) {
            return AmountInputResult.Invalid("Use at most ${currency.decimalDigits} decimal places.")
        }

        val scaled = parsed.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP)
        if (scaled > MAX_AMOUNT_CENTS_BD) {
            return AmountInputResult.Invalid("Amount must be ${format(MAX_AMOUNT_CENTS, currency)} or less.")
        }
        return AmountInputResult.Valid(scaled.toLong())
    }

    fun validateAmountInput(raw: String, currency: CurrencyOption): String? =
        (validateAndParseInput(raw, currency) as? AmountInputResult.Invalid)?.message

    fun parseInputToCents(raw: String, currency: CurrencyOption): Long? =
        (validateAndParseInput(raw, currency) as? AmountInputResult.Valid)?.cents
}
