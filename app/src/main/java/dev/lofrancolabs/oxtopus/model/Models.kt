package dev.lofrancolabs.oxtopus.model

enum class SplitType(
    val label: String,
    val defaultSummary: String,
    val defaultDescription: String
) {
    EQUAL(
        label = "Equally",
        defaultSummary = "Paid by you and split equally",
        defaultDescription = "Split evenly among all trip members"
    ),
    EXACT(
        label = "Exact",
        defaultSummary = "Paid by you and split by exact amounts",
        defaultDescription = "Enter an exact amount for each person"
    ),
    PERCENT(
        label = "%",
        defaultSummary = "Paid by you and split by percentage",
        defaultDescription = "Split by percentage share for each person"
    ),
    SHARES(
        label = "Shares",
        defaultSummary = "Paid by you and split by shares",
        defaultDescription = "Split using relative share weights"
    );

    companion object {
        fun fromName(name: String): SplitType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: EQUAL
    }
}

enum class GroupThemeColor(val label: String) {
    MINT("Mint"),
    SAND("Sand"),
    LILAC("Lilac"),
    SKY("Sky"),
    CORAL("Coral")
}

enum class IconKey {
    HANDSHAKE,
    HOME,
    USERS,
    ACTIVITY,
    PERSON,
    PLUS,
    TRANSFER,
    PLANE,
    COFFEE,
    RECEIPT,
    CHECK,
    SUN,
    MOUNTAIN,
    CAR,
    UTENSILS,
    SETTINGS,
    CAMERA;

    companion object {
        fun fromName(name: String, default: IconKey = RECEIPT): IconKey =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: default
    }
}

enum class CurrencyOption(
    val code: String,
    val displayName: String,
    val symbol: String,
    val decimalDigits: Int = 2
) {
    EUR("EUR", "Euro (EUR)", "€", 2),
    USD("USD", "US Dollar (USD)", "$", 2),
    GBP("GBP", "British Pound (GBP)", "£", 2),
    CHF("CHF", "Swiss Franc (CHF)", "CHF ", 2),
    JPY("JPY", "Japanese Yen (JPY)", "¥", 0);

    companion object {
        fun fromCode(code: String): CurrencyOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EUR
    }
}

enum class ThemeMode(val label: String) {
    LIGHT("Light · Mint green"),
    DARK("Dark · Forest mint"),
    SYSTEM("System default");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

enum class MainTab {
    HOME,
    SETTINGS
}

data class Member(
    val id: Long,
    val name: String,
    val isCurrentUser: Boolean,
    val avatarColorKey: GroupThemeColor = GroupThemeColor.SAND,
    val syncKey: String = "",
    val avatarPhotoPath: String? = null
) {
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                parts.isEmpty() -> "?"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first()}${parts.last().first()}".uppercase()
            }
        }

    val firstName: String
        get() = name.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifEmpty { name }
}

enum class NotificationEventType(
    val key: String,
    val label: String,
    val description: String
) {
    EXPENSE_ADDED(
        key = "expense_added",
        label = "New expense",
        description = "When someone adds an expense"
    ),
    EXPENSE_UPDATED(
        key = "expense_updated",
        label = "Expense updated",
        description = "When an expense is edited"
    ),
    EXPENSE_DELETED(
        key = "expense_deleted",
        label = "Expense removed",
        description = "When an expense is deleted"
    ),
    SETTLEMENT_RECORDED(
        key = "settlement_recorded",
        label = "Settlement recorded",
        description = "When a payment is recorded"
    ),
    TRIP_SETTLED(
        key = "trip_settled",
        label = "Trip settled",
        description = "When a trip is marked settled"
    ),
    TRIP_REOPENED(
        key = "trip_reopened",
        label = "Trip reopened",
        description = "When a settled trip is reopened"
    ),
    MEMBER_JOINED(
        key = "member_joined",
        label = "Member joined",
        description = "When someone joins a trip"
    ),
    MEMBER_LEFT(
        key = "member_left",
        label = "Member left",
        description = "When someone leaves a trip"
    );

    companion object {
        fun fromKey(key: String): NotificationEventType? =
            entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
    }
}

data class NotificationPreferences(
    val expenseAdded: Boolean = true,
    val expenseUpdated: Boolean = true,
    val expenseDeleted: Boolean = true,
    val settlementRecorded: Boolean = true,
    val tripSettled: Boolean = true,
    val tripReopened: Boolean = true,
    val memberJoined: Boolean = true,
    val memberLeft: Boolean = true
) {
    fun isEnabled(event: NotificationEventType): Boolean = when (event) {
        NotificationEventType.EXPENSE_ADDED -> expenseAdded
        NotificationEventType.EXPENSE_UPDATED -> expenseUpdated
        NotificationEventType.EXPENSE_DELETED -> expenseDeleted
        NotificationEventType.SETTLEMENT_RECORDED -> settlementRecorded
        NotificationEventType.TRIP_SETTLED -> tripSettled
        NotificationEventType.TRIP_REOPENED -> tripReopened
        NotificationEventType.MEMBER_JOINED -> memberJoined
        NotificationEventType.MEMBER_LEFT -> memberLeft
    }

    fun withEvent(event: NotificationEventType, enabled: Boolean): NotificationPreferences = when (event) {
        NotificationEventType.EXPENSE_ADDED -> copy(expenseAdded = enabled)
        NotificationEventType.EXPENSE_UPDATED -> copy(expenseUpdated = enabled)
        NotificationEventType.EXPENSE_DELETED -> copy(expenseDeleted = enabled)
        NotificationEventType.SETTLEMENT_RECORDED -> copy(settlementRecorded = enabled)
        NotificationEventType.TRIP_SETTLED -> copy(tripSettled = enabled)
        NotificationEventType.TRIP_REOPENED -> copy(tripReopened = enabled)
        NotificationEventType.MEMBER_JOINED -> copy(memberJoined = enabled)
        NotificationEventType.MEMBER_LEFT -> copy(memberLeft = enabled)
    }

    val enabledCount: Int
        get() = NotificationEventType.entries.count { isEnabled(it) }

    fun toWireMap(): Map<String, Boolean> =
        NotificationEventType.entries.associate { it.key to isEnabled(it) }

    fun encodeToStorageString(): String =
        NotificationEventType.entries.joinToString(",") { event ->
            "${event.key}=${if (isEnabled(event)) 1 else 0}"
        }

    companion object {
        val ALL_ENABLED = NotificationPreferences()

        fun decodeFromStorageString(raw: String?): NotificationPreferences {
            if (raw.isNullOrBlank()) return ALL_ENABLED
            var prefs = ALL_ENABLED
            raw.split(",").forEach { token ->
                val parts = token.split("=", limit = 2)
                if (parts.size == 2) {
                    val event = NotificationEventType.fromKey(parts[0])
                    if (event != null) {
                        val enabled = parts[1].trim() != "0" &&
                            !parts[1].trim().equals("false", ignoreCase = true)
                        prefs = prefs.withEvent(event, enabled)
                    }
                }
            }
            return prefs
        }
    }
}

data class UserPreferences(
    val userName: String = "You",
    val userEmail: String = "",
    val avatarPhotoPath: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val simplifyDebts: Boolean = true,
    val defaultSplitType: SplitType = SplitType.EQUAL,
    val pushNotificationsEnabled: Boolean = true,
    val emailNotificationsEnabled: Boolean = true,
    val pushNotificationPreferences: NotificationPreferences = NotificationPreferences.ALL_ENABLED,
    val emailNotificationPreferences: NotificationPreferences = NotificationPreferences.ALL_ENABLED
)

data class SuggestedTransfer(
    val fromMemberId: Long,
    val fromMemberName: String,
    val toMemberId: Long,
    val toMemberName: String,
    val amountCents: Long,
    val involvesCurrentUser: Boolean,
    val currentUserIsPayer: Boolean,
    val currency: CurrencyOption = CurrencyOption.EUR
)

data class FriendBalance(
    val member: Member,
    val netBalanceCents: Long // > 0 means friend owes current user; < 0 means current user owes friend
)

data class MemberShareDetail(
    val member: Member,
    val owedAmountCents: Long
)

enum class TripActivityEventType(val wireKey: String) {
    TRIP_CREATED("trip_created"),
    TRIP_UPDATED("trip_updated"),
    CURRENCY_CONVERTED("currency_converted"),
    MEMBER_JOINED("member_joined"),
    MEMBER_REMOVED("member_removed"),
    MEMBER_LEFT("member_left"),
    EXPENSE_ADDED("expense_added"),
    EXPENSE_UPDATED("expense_updated"),
    EXPENSE_DELETED("expense_deleted"),
    SETTLEMENT_RECORDED("settlement_recorded"),
    TRIP_SETTLED("trip_settled"),
    TRIP_REOPENED("trip_reopened");

    companion object {
        fun fromWireKey(key: String?): TripActivityEventType =
            entries.firstOrNull { it.wireKey.equals(key?.trim(), ignoreCase = true) }
                ?: TRIP_UPDATED
    }
}

enum class TripActivityFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    SETTLEMENTS("Settlements"),
    PEOPLE("People"),
    TRIP("Trip")
}

data class TripActivityLogUiModel(
    val syncKey: String,
    val groupId: Long,
    val eventType: TripActivityEventType,
    val actorName: String,
    val isCurrentUserActor: Boolean,
    val headline: String,
    val detail: String,
    val amountCents: Long? = null,
    val currency: CurrencyOption? = null,
    val relatedExpenseSyncKey: String? = null,
    val relatedExpenseId: Long? = null,
    val createdAtEpochMs: Long
)

data class ActivityItemUiModel(
    val id: Long,
    val groupId: Long,
    val groupName: String,
    val description: String,
    val totalAmountCents: Long,
    val currentUserDeltaCents: Long,
    val paidByMemberId: Long,
    val paidByName: String,
    val paidByLabel: String,
    val splitType: SplitType,
    val categoryIcon: IconKey,
    val isSettlement: Boolean,
    val createdAtEpochMs: Long,
    val notes: String,
    val shares: List<MemberShareDetail>,
    val syncKey: String = "",
    val currency: CurrencyOption = CurrencyOption.EUR,
    val receiptPhotoPath: String? = null
)

data class GroupSummary(
    val id: Long,
    val name: String,
    val icon: IconKey,
    val colorTheme: GroupThemeColor,
    val members: List<Member>,
    val currentUserBalanceCents: Long,
    val expenseCount: Int,
    val shareToken: String = "",
    val identityMemberId: Long = 1L,
    val identityMemberName: String = "You",
    val isSettled: Boolean = false,
    val latestActivityEpochMs: Long = 0L,
    val currency: CurrencyOption = CurrencyOption.EUR,
    val simplifyDebts: Boolean = true,
    val customPhotoPath: String? = null,
    val owedToYouCents: Long = 0L,
    val youOweCents: Long = 0L,
    val totalSpentCents: Long = 0L,
    val youPaidCents: Long = 0L,
    val dateRangeLabel: String = "",
    val isManuallySettled: Boolean = false,
    val totalSpentByCurrency: Map<CurrencyOption, Long> = emptyMap(),
    val youPaidByCurrency: Map<CurrencyOption, Long> = emptyMap(),
    val currentUserBalancesByCurrency: Map<CurrencyOption, Long> = emptyMap(),
    val currenciesUsed: List<CurrencyOption> = listOf(currency)
) {
    val isMultiCurrency: Boolean
        get() = currenciesUsed.size > 1 || currenciesUsed.any { it != currency }
}

data class GroupDetailUiModel(
    val summary: GroupSummary,
    val memberBalances: Map<Long, Long>,
    val suggestedTransfers: List<SuggestedTransfer>,
    val activities: List<ActivityItemUiModel>,
    val memberBalancesByCurrency: Map<CurrencyOption, Map<Long, Long>> = emptyMap(),
    val activityLogs: List<TripActivityLogUiModel> = emptyList()
)

data class ShareMigoUiState(
    val isLoaded: Boolean = false,
    val isCloudSyncConnected: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val currentUser: Member? = null,
    val allMembers: List<Member> = emptyList(),
    val groups: List<GroupSummary> = emptyList(),
    val groupDetails: Map<Long, GroupDetailUiModel> = emptyMap()
) {
    val activeGroups: List<GroupSummary>
        get() = groups.filterNot { it.isSettled }

    val settledGroups: List<GroupSummary>
        get() = groups.filter { it.isSettled }

    val hasUnsettledTransfers: Boolean
        get() = groupDetails.values.any { it.suggestedTransfers.isNotEmpty() }
}
