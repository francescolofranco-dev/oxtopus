package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun parseInputToCents_acceptsValidZeroOneAndTwoDecimals() {
        assertEquals(4500L, CurrencyFormatter.parseInputToCents("45", CurrencyOption.USD))
        assertEquals(4550L, CurrencyFormatter.parseInputToCents("45.5", CurrencyOption.USD))
        assertEquals(4550L, CurrencyFormatter.parseInputToCents("45.50", CurrencyOption.USD))
        assertEquals(1250L, CurrencyFormatter.parseInputToCents("12,50", CurrencyOption.EUR))
        assertEquals(99_999_999_999L, CurrencyFormatter.parseInputToCents("999999999.99", CurrencyOption.USD))
    }

    @Test
    fun validateAndParseInput_rejectsThreeOrMoreDecimals() {
        val overThree = CurrencyFormatter.validateAndParseInput("12.345", CurrencyOption.USD)
        assertEquals(AmountInputResult.Invalid("Use at most 2 decimal places."), overThree)
        assertNull(CurrencyFormatter.parseInputToCents("12.345", CurrencyOption.USD))

        val trailingZeroThree = CurrencyFormatter.validateAndParseInput("1.000", CurrencyOption.EUR)
        assertEquals(AmountInputResult.Invalid("Use at most 2 decimal places."), trailingZeroThree)
        assertNull(CurrencyFormatter.parseInputToCents("1.000", CurrencyOption.EUR))

        val hugeThreeDecimals = CurrencyFormatter.validateAndParseInput("999999999999.999", CurrencyOption.USD)
        assertEquals(AmountInputResult.Invalid("Use at most 2 decimal places."), hugeThreeDecimals)
        assertNull(CurrencyFormatter.parseInputToCents("999999999999.999", CurrencyOption.USD))
    }

    @Test
    fun validateAndParseInput_enforcesWholeNumbersForJpy() {
        assertEquals(100_000L, CurrencyFormatter.parseInputToCents("1000", CurrencyOption.JPY))
        val decimalJpy = CurrencyFormatter.validateAndParseInput("100.5", CurrencyOption.JPY)
        assertEquals(AmountInputResult.Invalid("JPY amounts must be whole numbers."), decimalJpy)
        assertNull(CurrencyFormatter.parseInputToCents("100.5", CurrencyOption.JPY))
    }

    @Test
    fun validateAndParseInput_rejectsAmountsAboveMaxWithoutOverflow() {
        val aboveMax = CurrencyFormatter.validateAndParseInput("1000000000", CurrencyOption.USD)
        assertTrue(aboveMax is AmountInputResult.Invalid)
        assertNull(CurrencyFormatter.parseInputToCents("1000000000", CurrencyOption.USD))

        val huge = CurrencyFormatter.validateAndParseInput("99999999999999999999999999", CurrencyOption.USD)
        assertTrue(huge is AmountInputResult.Invalid)
        assertNull(CurrencyFormatter.parseInputToCents("99999999999999999999999999", CurrencyOption.USD))
    }

    @Test
    fun validateAndParseInput_rejectsEmptyZeroNegativeAndNonNumeric() {
        assertNull(CurrencyFormatter.parseInputToCents("", CurrencyOption.USD))
        assertNull(CurrencyFormatter.parseInputToCents("   ", CurrencyOption.USD))
        assertNull(CurrencyFormatter.parseInputToCents("0", CurrencyOption.USD))
        assertNull(CurrencyFormatter.parseInputToCents("-10.00", CurrencyOption.USD))
        assertNull(CurrencyFormatter.parseInputToCents("abc", CurrencyOption.USD))
    }
}
