package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ExpenseComposerHelperTest {

    @Test
    fun inferCategoryIcon_matchesKeywordsCaseInsensitively() {
        assertEquals(IconKey.UTENSILS, ExpenseComposerHelper.inferCategoryIcon("Tapas at El Carmen"))
        assertEquals(IconKey.UTENSILS, ExpenseComposerHelper.inferCategoryIcon("DINNER WITH FRIENDS"))
        assertEquals(IconKey.COFFEE, ExpenseComposerHelper.inferCategoryIcon("Morning café & pastry"))
        assertEquals(IconKey.COFFEE, ExpenseComposerHelper.inferCategoryIcon("Sangria pitcher"))
        assertEquals(IconKey.CAR, ExpenseComposerHelper.inferCategoryIcon("Taxi from airport"))
        assertEquals(IconKey.CAR, ExpenseComposerHelper.inferCategoryIcon("Metro 10-trip card"))
        assertEquals(IconKey.PLANE, ExpenseComposerHelper.inferCategoryIcon("Ryanair Flight tickets"))
        assertEquals(IconKey.PLANE, ExpenseComposerHelper.inferCategoryIcon("Hotel check-in"))
        assertEquals(IconKey.RECEIPT, ExpenseComposerHelper.inferCategoryIcon("Sunscreen & pharmacy"))
    }

    @Test
    fun calculateBalanceImpact_returnsExpectedStates() {
        val splits = mapOf(1L to 2113L, 2L to 2113L, 3L to 2112L, 4L to 2112L)

        // You paid €84.50 and owe €21.13 -> you lend €63.37
        assertEquals(
            ExpenseBalanceImpact.Lend(6337L),
            ExpenseComposerHelper.calculateBalanceImpact(8450L, paidByMemberId = 1L, currentUserMemberId = 1L, splits = splits)
        )

        // Someone else paid -> you owe €21.13
        assertEquals(
            ExpenseBalanceImpact.Owe(2113L),
            ExpenseComposerHelper.calculateBalanceImpact(8450L, paidByMemberId = 2L, currentUserMemberId = 1L, splits = splits)
        )

        // You paid and only you are in the split -> All yours
        assertEquals(
            ExpenseBalanceImpact.AllYours,
            ExpenseComposerHelper.calculateBalanceImpact(1500L, paidByMemberId = 1L, currentUserMemberId = 1L, splits = mapOf(1L to 1500L))
        )

        // Someone else paid and you are not in the split -> Not involved
        assertEquals(
            ExpenseBalanceImpact.NotInvolved,
            ExpenseComposerHelper.calculateBalanceImpact(2000L, paidByMemberId = 2L, currentUserMemberId = 1L, splits = mapOf(2L to 1000L, 3L to 1000L))
        )
    }

    @Test
    fun formatExpenseDateChip_handlesTodayYesterdayAndDates() {
        val zone = ZoneId.of("Europe/Madrid")
        val today = LocalDate.of(2026, 12, 1)

        val todayEpoch = today.atTime(15, 30).atZone(zone).toInstant().toEpochMilli()
        val yesterdayEpoch = today.minusDays(1).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val sameYearEpoch = LocalDate.of(2026, 11, 28).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val prevYearEpoch = LocalDate.of(2025, 8, 14).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

        assertEquals("Today", ExpenseComposerHelper.formatExpenseDateChip(todayEpoch, zone, today))
        assertEquals("Yesterday", ExpenseComposerHelper.formatExpenseDateChip(yesterdayEpoch, zone, today))
        assertEquals("Nov 28", ExpenseComposerHelper.formatExpenseDateChip(sameYearEpoch, zone, today))
        assertEquals("Aug 14, 2025", ExpenseComposerHelper.formatExpenseDateChip(prevYearEpoch, zone, today))
    }

    @Test
    fun utcDatePickerRoundTrip_preservesPickedDateAndExistingTime() {
        val zone = ZoneId.of("Europe/Madrid")
        val existingEpoch = LocalDate.of(2026, 12, 1).atTime(17, 45).atZone(zone).toInstant().toEpochMilli()
        val pickedDate = LocalDate.of(2026, 11, 25)
        val utcMidnight = ExpenseComposerHelper.localDateToUtcMidnightMillis(pickedDate)
        val resultEpoch = ExpenseComposerHelper.utcMidnightMillisToLocalEpochMs(utcMidnight, existingEpoch, zone)

        val resultZoned = java.time.Instant.ofEpochMilli(resultEpoch).atZone(zone)
        assertEquals(pickedDate, resultZoned.toLocalDate())
        assertEquals(17, resultZoned.hour)
        assertEquals(45, resultZoned.minute)
    }

    @Test
    fun formatSplitTileTitleAndSubtitle_coverAllSplitTypes() {
        assertEquals("Equally · 4", ExpenseComposerHelper.formatSplitTileTitle(SplitType.EQUAL, 4))
        assertEquals("Equally", ExpenseComposerHelper.formatSplitTileTitle(SplitType.EQUAL, 0))
        assertEquals("Exact", ExpenseComposerHelper.formatSplitTileTitle(SplitType.EXACT, 4))
        assertEquals("By %", ExpenseComposerHelper.formatSplitTileTitle(SplitType.PERCENT, 4))
        assertEquals("By shares", ExpenseComposerHelper.formatSplitTileTitle(SplitType.SHARES, 4))

        assertEquals(
            "€21.12 / person",
            ExpenseComposerHelper.formatSplitTileSubtitle(SplitType.EQUAL, 8450L, 4, 4, CurrencyOption.EUR)
        )
        assertEquals(
            "4 members",
            ExpenseComposerHelper.formatSplitTileSubtitle(SplitType.EQUAL, null, 4, 4, CurrencyOption.EUR)
        )
        assertEquals(
            "Custom amounts",
            ExpenseComposerHelper.formatSplitTileSubtitle(SplitType.EXACT, 8450L, 4, 4, CurrencyOption.EUR)
        )
        assertEquals(
            "Custom %",
            ExpenseComposerHelper.formatSplitTileSubtitle(SplitType.PERCENT, 8450L, 4, 4, CurrencyOption.EUR)
        )
        assertEquals(
            "Weighted shares",
            ExpenseComposerHelper.formatSplitTileSubtitle(SplitType.SHARES, 8450L, 4, 4, CurrencyOption.EUR)
        )
    }

    @Test
    fun formatExpenseSavedFeedback_formatsAddEditAndCurrencies() {
        assertEquals(
            ExpenseSavedFeedback(title = "Expense added", subtitle = "Tapas dinner · €42.50"),
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing = false,
                description = "  Tapas dinner  ",
                amountCents = 4250L,
                currency = CurrencyOption.EUR
            )
        )
        assertEquals(
            ExpenseSavedFeedback(title = "Expense updated", subtitle = "Shinkansen · ¥14,000"),
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing = true,
                description = "Shinkansen",
                amountCents = 1_400_000L,
                currency = CurrencyOption.JPY
            )
        )
        assertEquals(
            ExpenseSavedFeedback(title = "Expense added", subtitle = "$18.00"),
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing = false,
                description = "   ",
                amountCents = 1800L,
                currency = CurrencyOption.USD
            )
        )
    }
}
