package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyConverterTest {

    private val table = ExchangeRateTable(
        base = CurrencyOption.EUR,
        rates = mapOf(
            CurrencyOption.EUR to 1.0,
            CurrencyOption.USD to 1.10,
            CurrencyOption.GBP to 0.85,
            CurrencyOption.CHF to 0.95,
            CurrencyOption.JPY to 160.0
        ),
        date = "2026-12-10",
        isFallback = false
    )

    @Test
    fun convertAmountCents_sameCurrencyIsNoOp() {
        assertEquals(4550L, CurrencyConverter.convertAmountCents(4550L, CurrencyOption.USD, CurrencyOption.USD, table))
        assertEquals(0L, CurrencyConverter.convertAmountCents(0L, CurrencyOption.USD, CurrencyOption.EUR, table))
    }

    @Test
    fun convertAmountCents_convertsAcrossDecimalAndZeroDecimalCurrencies() {
        // $11.00 USD -> €10.00 EUR (rate 1/1.10)
        assertEquals(1000L, CurrencyConverter.convertAmountCents(1100L, CurrencyOption.USD, CurrencyOption.EUR, table))
        // €10.00 EUR -> ¥1,600 JPY (stored as 160_000)
        assertEquals(160_000L, CurrencyConverter.convertAmountCents(1000L, CurrencyOption.EUR, CurrencyOption.JPY, table))
        // ¥1,600 JPY -> €10.00 EUR
        assertEquals(1000L, CurrencyConverter.convertAmountCents(160_000L, CurrencyOption.JPY, CurrencyOption.EUR, table))
    }

    @Test
    fun convertExpenseSplits_preservesExactSumInvariant() {
        // 3-way uneven split in USD converted to EUR and JPY
        val splits = mapOf(1L to 3334L, 2L to 3333L, 3L to 3333L)
        val (eurTotal, eurSplits) = CurrencyConverter.convertExpenseSplits(
            totalAmountCents = 10_000L,
            splits = splits,
            from = CurrencyOption.USD,
            to = CurrencyOption.EUR,
            table = table
        )
        assertEquals(eurTotal, eurSplits.values.sum())

        val (jpyTotal, jpySplits) = CurrencyConverter.convertExpenseSplits(
            totalAmountCents = 10_000L,
            splits = splits,
            from = CurrencyOption.EUR,
            to = CurrencyOption.JPY,
            table = table
        )
        assertEquals(jpyTotal, jpySplits.values.sum())
        assertEquals(0L, jpyTotal % 100L)
        jpySplits.values.forEach { assertEquals(0L, it % 100L) }
    }

    @Test
    fun formatRate_and_formatMultiCurrencyAmounts_formatCleanly() {
        assertEquals("1 EUR = 160.00 JPY", CurrencyConverter.formatRate(CurrencyOption.EUR, CurrencyOption.JPY, table))
        assertEquals("1 USD = 0.9091 EUR", CurrencyConverter.formatRate(CurrencyOption.USD, CurrencyOption.EUR, table))

        val formatted = CurrencyConverter.formatMultiCurrencyAmounts(
            amountsByCurrency = mapOf(CurrencyOption.JPY to 500_000L, CurrencyOption.EUR to 4550L),
            primaryCurrency = CurrencyOption.EUR
        )
        assertEquals("€45.50 · ¥5,000", formatted)
    }
}
