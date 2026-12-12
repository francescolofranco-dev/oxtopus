package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

data class QuickExpenseSuggestion(
    val label: String,
    val icon: IconKey
)

data class ExpenseCategoryOption(
    val icon: IconKey,
    val label: String
)

sealed class ExpenseBalanceImpact {
    data class Lend(val amountCents: Long) : ExpenseBalanceImpact()
    data class Owe(val amountCents: Long) : ExpenseBalanceImpact()
    data object AllYours : ExpenseBalanceImpact()
    data object NotInvolved : ExpenseBalanceImpact()
}

data class ExpenseSavedFeedback(
    val title: String,
    val subtitle: String
)

object ExpenseComposerHelper {

    val QUICK_EXPENSE_SUGGESTIONS = listOf(
        QuickExpenseSuggestion("Dinner", IconKey.UTENSILS),
        QuickExpenseSuggestion("Drinks", IconKey.COFFEE),
        QuickExpenseSuggestion("Taxi", IconKey.CAR),
        QuickExpenseSuggestion("Groceries", IconKey.RECEIPT),
        QuickExpenseSuggestion("Tickets", IconKey.PLANE)
    )

    val EXPENSE_CATEGORY_OPTIONS = listOf(
        ExpenseCategoryOption(IconKey.RECEIPT, "General"),
        ExpenseCategoryOption(IconKey.UTENSILS, "Food"),
        ExpenseCategoryOption(IconKey.COFFEE, "Drinks"),
        ExpenseCategoryOption(IconKey.CAR, "Transport"),
        ExpenseCategoryOption(IconKey.PLANE, "Travel"),
        ExpenseCategoryOption(IconKey.SUN, "Activity")
    )

    private val FOOD_KEYWORDS = listOf(
        "tapas", "dinner", "lunch", "breakfast", "pizza", "paella", "food",
        "eat", "burger", "sushi", "restaurant", "grocer", "supermarket", "market"
    )
    private val DRINK_KEYWORDS = listOf(
        "coffee", "cafe", "café", "drink", "bar", "beer", "wine", "sangria", "cocktail", "pub"
    )
    private val TRANSPORT_KEYWORDS = listOf(
        "taxi", "uber", "cab", "bus", "train", "metro", "car", "fuel", "gas", "parking", "toll", "rental"
    )
    private val TRAVEL_KEYWORDS = listOf(
        "flight", "hotel", "airbnb", "hostel", "ferry", "ticket", "museum", "plane"
    )

    fun inferCategoryIcon(description: String): IconKey {
        val lower = description.lowercase(Locale.ROOT)
        return when {
            FOOD_KEYWORDS.any { it in lower } -> IconKey.UTENSILS
            DRINK_KEYWORDS.any { it in lower } -> IconKey.COFFEE
            TRANSPORT_KEYWORDS.any { it in lower } -> IconKey.CAR
            TRAVEL_KEYWORDS.any { it in lower } -> IconKey.PLANE
            else -> IconKey.RECEIPT
        }
    }

    fun calculateBalanceImpact(
        totalCents: Long,
        paidByMemberId: Long,
        currentUserMemberId: Long,
        splits: Map<Long, Long>
    ): ExpenseBalanceImpact {
        if (paidByMemberId == currentUserMemberId) {
            val lent = (totalCents - (splits[currentUserMemberId] ?: 0L)).coerceAtLeast(0L)
            return if (lent > 0L) ExpenseBalanceImpact.Lend(lent) else ExpenseBalanceImpact.AllYours
        }
        val owed = splits[currentUserMemberId] ?: 0L
        return if (owed > 0L) ExpenseBalanceImpact.Owe(owed) else ExpenseBalanceImpact.NotInvolved
    }

    fun formatExpenseDateChip(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId)
    ): String {
        val date = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        return when {
            date == today -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            else -> {
                val month = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                if (date.year == today.year) {
                    "$month ${date.dayOfMonth}"
                } else {
                    "$month ${date.dayOfMonth}, ${date.year}"
                }
            }
        }
    }

    fun localDateToUtcMidnightMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun utcMidnightMillisToLocalEpochMs(
        utcMidnightMs: Long,
        existingTimeEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val pickedDate = Instant.ofEpochMilli(utcMidnightMs).atZone(ZoneOffset.UTC).toLocalDate()
        val existingTime = Instant.ofEpochMilli(existingTimeEpochMs).atZone(zoneId).toLocalTime()
        return pickedDate.atTime(existingTime).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun formatSplitTileTitle(splitType: SplitType, includedCount: Int): String = when (splitType) {
        SplitType.EQUAL -> if (includedCount > 0) "Equally · $includedCount" else "Equally"
        SplitType.EXACT -> "Exact"
        SplitType.PERCENT -> "By %"
        SplitType.SHARES -> "By shares"
    }

    fun formatSplitTileSubtitle(
        splitType: SplitType,
        totalCents: Long?,
        includedCount: Int,
        totalMembers: Int,
        currency: CurrencyOption
    ): String = when (splitType) {
        SplitType.EQUAL -> {
            if (totalCents != null && totalCents > 0L && includedCount > 0) {
                "${CurrencyFormatter.format(totalCents / includedCount, currency)} / person"
            } else {
                "$totalMembers ${if (totalMembers == 1) "member" else "members"}"
            }
        }
        SplitType.EXACT -> "Custom amounts"
        SplitType.PERCENT -> "Custom %"
        SplitType.SHARES -> "Weighted shares"
    }

    fun formatExpenseSavedFeedback(
        isEditing: Boolean,
        description: String,
        amountCents: Long,
        currency: CurrencyOption
    ): ExpenseSavedFeedback {
        val title = if (isEditing) "Expense updated" else "Expense added"
        val formattedAmount = CurrencyFormatter.format(amountCents, currency)
        val trimmedDescription = description.trim()
        val subtitle = if (trimmedDescription.isNotEmpty()) {
            "$trimmedDescription · $formattedAmount"
        } else {
            formattedAmount
        }
        return ExpenseSavedFeedback(title = title, subtitle = subtitle)
    }
}
