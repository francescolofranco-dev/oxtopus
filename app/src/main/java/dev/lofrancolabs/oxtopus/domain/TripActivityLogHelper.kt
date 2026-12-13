package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.TripActivityEventType
import dev.lofrancolabs.oxtopus.model.TripActivityFilter
import dev.lofrancolabs.oxtopus.model.TripActivityLogUiModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class RecordedTripActivityLog(
    val syncKey: String,
    val groupId: Long,
    val eventType: TripActivityEventType,
    val actorMemberSyncKey: String? = null,
    val actorName: String,
    val title: String,
    val detail: String,
    val amountCents: Long? = null,
    val currencyCode: String? = null,
    val relatedExpenseSyncKey: String? = null,
    val createdAtEpochMs: Long
)

data class TripActivityDaySection(
    val dayKey: String,
    val label: String,
    val items: List<TripActivityLogUiModel>
)

object TripActivityLogHelper {

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun buildExpenseAddedDetail(
        payerName: String,
        payerIsActor: Boolean,
        splitType: SplitType,
        hasReceipt: Boolean
    ): String {
        val parts = mutableListOf<String>()
        if (!payerIsActor && payerName.isNotBlank()) {
            parts += "Paid by ${TripDateFormatter.shortMemberName(payerName)}"
        }
        parts += when (splitType) {
            SplitType.EQUAL -> "Split equally"
            SplitType.EXACT -> "Split by exact amounts"
            SplitType.PERCENT -> "Split by %"
            SplitType.SHARES -> "Split by shares"
        }
        if (hasReceipt) {
            parts += "Receipt attached"
        }
        return parts.joinToString(" · ")
    }

    fun buildExpenseUpdatedDetail(
        beforeDescription: String,
        afterDescription: String,
        beforeAmountCents: Long,
        afterAmountCents: Long,
        beforeCurrency: CurrencyOption,
        afterCurrency: CurrencyOption,
        beforePayerMemberId: Long,
        afterPayerMemberId: Long,
        beforePayerName: String,
        afterPayerName: String,
        beforeSplitType: SplitType,
        afterSplitType: SplitType,
        beforeSplits: Map<Long, Long>,
        afterSplits: Map<Long, Long>,
        beforeNotes: String,
        afterNotes: String,
        beforeReceiptPath: String?,
        afterReceiptPath: String?,
        beforeCreatedAtEpochMs: Long,
        afterCreatedAtEpochMs: Long
    ): String {
        val changes = mutableListOf<String>()
        if (beforeDescription.trim() != afterDescription.trim()) {
            changes += "Renamed from \"${beforeDescription.trim()}\""
        }
        if (beforeAmountCents != afterAmountCents || beforeCurrency != afterCurrency) {
            val fromStr = CurrencyFormatter.format(beforeAmountCents, beforeCurrency)
            val toStr = CurrencyFormatter.format(afterAmountCents, afterCurrency)
            changes += "$fromStr → $toStr"
        }
        if (beforePayerMemberId != afterPayerMemberId) {
            changes += "Payer: ${TripDateFormatter.shortMemberName(beforePayerName)} → ${TripDateFormatter.shortMemberName(afterPayerName)}"
        }
        if (beforeSplitType != afterSplitType) {
            changes += "Split: ${beforeSplitType.label} → ${afterSplitType.label}"
        } else if (beforeSplits != afterSplits) {
            changes += "Updated shares"
        }
        if (beforeNotes.trim() != afterNotes.trim()) {
            changes += if (afterNotes.trim().isEmpty()) "Removed notes" else "Updated notes"
        }
        val beforeHasReceipt = !beforeReceiptPath.isNullOrBlank()
        val afterHasReceipt = !afterReceiptPath.isNullOrBlank()
        when {
            !beforeHasReceipt && afterHasReceipt -> changes += "Added receipt"
            beforeHasReceipt && !afterHasReceipt -> changes += "Removed receipt"
            beforeHasReceipt && afterHasReceipt && beforeReceiptPath != afterReceiptPath -> changes += "Updated receipt"
        }
        if (beforeCreatedAtEpochMs != afterCreatedAtEpochMs) {
            val (beforeM, beforeD) = TripDateFormatter.formatMonthAndDay(beforeCreatedAtEpochMs)
            val (afterM, afterD) = TripDateFormatter.formatMonthAndDay(afterCreatedAtEpochMs)
            if (beforeM != afterM || beforeD != afterD) {
                changes += "Date: $beforeM $beforeD → $afterM $afterD"
            }
        }
        return changes.joinToString(" · ")
    }

    fun buildTripUpdatedDetail(
        beforeName: String,
        afterName: String,
        beforeCurrency: CurrencyOption,
        afterCurrency: CurrencyOption,
        beforeSimplifyDebts: Boolean,
        afterSimplifyDebts: Boolean,
        beforeCoverPhotoPath: String?,
        afterCoverPhotoPath: String?
    ): String {
        val changes = mutableListOf<String>()
        if (beforeName.trim() != afterName.trim()) {
            changes += "Renamed from \"${beforeName.trim()}\" to \"${afterName.trim()}\""
        }
        if (beforeCurrency != afterCurrency) {
            changes += "Currency ${beforeCurrency.code} → ${afterCurrency.code}"
        }
        if (beforeSimplifyDebts != afterSimplifyDebts) {
            changes += if (afterSimplifyDebts) "Simplify debts turned on" else "Simplify debts turned off"
        }
        val hadCover = !beforeCoverPhotoPath.isNullOrBlank()
        val hasCover = !afterCoverPhotoPath.isNullOrBlank()
        when {
            !hadCover && hasCover -> changes += "Added cover photo"
            hadCover && !hasCover -> changes += "Removed cover photo"
            hadCover && hasCover && beforeCoverPhotoPath != afterCoverPhotoPath -> changes += "Updated cover photo"
        }
        return changes.joinToString(" · ")
    }

    fun buildDisplayLogs(
        groupId: Long,
        tripName: String,
        tripCreatedAtEpochMs: Long,
        tripCurrency: CurrencyOption,
        members: List<Member>,
        identityMemberId: Long,
        activities: List<ActivityItemUiModel>,
        recordedLogs: List<RecordedTripActivityLog>
    ): List<TripActivityLogUiModel> {
        val membersBySyncKey = members.filter { it.syncKey.isNotBlank() }.associateBy { it.syncKey }
        val membersById = members.associateBy { it.id }
        val identityMember = membersById[identityMemberId]
        val identitySyncKey = identityMember?.syncKey?.takeIf { it.isNotBlank() }
        val expenseIdBySyncKey = activities.filter { it.syncKey.isNotBlank() }.associate { it.syncKey to it.id }

        val combined = mutableListOf<RecordedTripActivityLog>()
        combined.addAll(recordedLogs)

        val recordedExpenseCreationKeys = recordedLogs
            .filter {
                it.eventType == TripActivityEventType.EXPENSE_ADDED ||
                    it.eventType == TripActivityEventType.SETTLEMENT_RECORDED
            }
            .mapNotNull { it.relatedExpenseSyncKey?.takeIf { key -> key.isNotBlank() } }
            .toSet()

        // Synthesize baseline entries for legacy expenses created before activity logging existed
        for (activity in activities) {
            val syncKey = activity.syncKey
            if (syncKey.isNotBlank() && syncKey in recordedExpenseCreationKeys) continue
            val payer = membersById[activity.paidByMemberId]
            val payerSyncKey = payer?.syncKey?.takeIf { it.isNotBlank() }
            if (activity.isSettlement) {
                val receiverName = activity.shares.firstOrNull()?.member?.name ?: "member"
                combined += RecordedTripActivityLog(
                    syncKey = "legacy_settle_${syncKey.ifBlank { activity.id.toString() }}",
                    groupId = groupId,
                    eventType = TripActivityEventType.SETTLEMENT_RECORDED,
                    actorMemberSyncKey = payerSyncKey,
                    actorName = activity.paidByName,
                    title = activity.description,
                    detail = "${TripDateFormatter.shortMemberName(activity.paidByName)} → ${TripDateFormatter.shortMemberName(receiverName)}",
                    amountCents = activity.totalAmountCents,
                    currencyCode = activity.currency.code,
                    relatedExpenseSyncKey = syncKey.takeIf { it.isNotBlank() },
                    createdAtEpochMs = activity.createdAtEpochMs
                )
            } else {
                combined += RecordedTripActivityLog(
                    syncKey = "legacy_exp_${syncKey.ifBlank { activity.id.toString() }}",
                    groupId = groupId,
                    eventType = TripActivityEventType.EXPENSE_ADDED,
                    actorMemberSyncKey = payerSyncKey,
                    actorName = activity.paidByName,
                    title = activity.description,
                    detail = buildExpenseAddedDetail(
                        payerName = activity.paidByName,
                        payerIsActor = true,
                        splitType = activity.splitType,
                        hasReceipt = !activity.receiptPhotoPath.isNullOrBlank()
                    ),
                    amountCents = activity.totalAmountCents,
                    currencyCode = activity.currency.code,
                    relatedExpenseSyncKey = syncKey.takeIf { it.isNotBlank() },
                    createdAtEpochMs = activity.createdAtEpochMs
                )
            }
        }

        val hasTripCreated = recordedLogs.any { it.eventType == TripActivityEventType.TRIP_CREATED }
        if (!hasTripCreated && tripCreatedAtEpochMs > 0L) {
            combined += RecordedTripActivityLog(
                syncKey = "legacy_trip_created_$groupId",
                groupId = groupId,
                eventType = TripActivityEventType.TRIP_CREATED,
                actorMemberSyncKey = null,
                actorName = "",
                title = tripName,
                detail = "Default currency ${tripCurrency.code}",
                amountCents = null,
                currencyCode = null,
                relatedExpenseSyncKey = null,
                createdAtEpochMs = tripCreatedAtEpochMs
            )
        }

        return combined
            .sortedWith(
                compareByDescending<RecordedTripActivityLog> { it.createdAtEpochMs }
                    .thenByDescending { it.syncKey }
            )
            .map { log ->
                val resolvedMember = log.actorMemberSyncKey?.let { membersBySyncKey[it] }
                val isCurrentUserActor = when {
                    identitySyncKey != null && log.actorMemberSyncKey == identitySyncKey -> true
                    resolvedMember != null && resolvedMember.id == identityMemberId -> true
                    else -> false
                }
                val liveActorName = resolvedMember?.name?.takeIf { it.isNotBlank() } ?: log.actorName
                val displayActor = when {
                    isCurrentUserActor -> "You"
                    liveActorName.isBlank() -> ""
                    else -> TripDateFormatter.shortMemberName(liveActorName)
                }
                val headline = formatHeadline(
                    eventType = log.eventType,
                    actorLabel = displayActor,
                    title = log.title
                )
                val relatedExpenseId = if (log.eventType == TripActivityEventType.EXPENSE_DELETED) {
                    null
                } else {
                    log.relatedExpenseSyncKey?.let { expenseIdBySyncKey[it] }
                }
                TripActivityLogUiModel(
                    syncKey = log.syncKey,
                    groupId = log.groupId,
                    eventType = log.eventType,
                    actorName = displayActor.ifBlank { "Trip" },
                    isCurrentUserActor = isCurrentUserActor,
                    headline = headline,
                    detail = log.detail,
                    amountCents = log.amountCents,
                    currency = log.currencyCode?.let { CurrencyOption.fromCode(it) },
                    relatedExpenseSyncKey = log.relatedExpenseSyncKey,
                    relatedExpenseId = relatedExpenseId,
                    createdAtEpochMs = log.createdAtEpochMs
                )
            }
    }

    fun formatHeadline(
        eventType: TripActivityEventType,
        actorLabel: String,
        title: String
    ): String {
        val actor = actorLabel.trim()
        val cleanTitle = title.trim()
        return when (eventType) {
            TripActivityEventType.TRIP_CREATED ->
                if (actor.isEmpty()) "Trip created" else "$actor created the trip"
            TripActivityEventType.TRIP_UPDATED ->
                if (actor.isEmpty()) "Trip settings updated" else "$actor updated trip settings"
            TripActivityEventType.CURRENCY_CONVERTED ->
                if (actor.isEmpty()) "Trip currency converted" else "$actor converted trip currency"
            TripActivityEventType.MEMBER_JOINED -> {
                val joined = actor.ifEmpty { cleanTitle.ifEmpty { "Someone" } }
                "$joined joined the trip"
            }
            TripActivityEventType.MEMBER_REMOVED -> {
                val target = cleanTitle.ifEmpty { "a member" }
                if (actor.isEmpty()) "$target was removed" else "$actor removed $target"
            }
            TripActivityEventType.MEMBER_LEFT -> {
                val left = actor.ifEmpty { cleanTitle.ifEmpty { "Someone" } }
                "$left left the trip"
            }
            TripActivityEventType.EXPENSE_ADDED -> {
                val subject = if (cleanTitle.isEmpty()) "an expense" else "\"$cleanTitle\""
                if (actor.isEmpty()) "Added $subject" else "$actor added $subject"
            }
            TripActivityEventType.EXPENSE_UPDATED -> {
                val subject = if (cleanTitle.isEmpty()) "an expense" else "\"$cleanTitle\""
                if (actor.isEmpty()) "Updated $subject" else "$actor updated $subject"
            }
            TripActivityEventType.EXPENSE_DELETED -> {
                val subject = if (cleanTitle.isEmpty()) "an expense" else "\"$cleanTitle\""
                if (actor.isEmpty()) "Deleted $subject" else "$actor deleted $subject"
            }
            TripActivityEventType.SETTLEMENT_RECORDED ->
                if (actor.isEmpty()) "Settlement recorded" else "$actor recorded a settlement"
            TripActivityEventType.TRIP_SETTLED ->
                if (actor.isEmpty()) "Trip marked settled" else "$actor marked the trip settled"
            TripActivityEventType.TRIP_REOPENED ->
                if (actor.isEmpty()) "Trip reopened" else "$actor reopened the trip"
        }
    }

    fun matchesFilter(eventType: TripActivityEventType, filter: TripActivityFilter): Boolean = when (filter) {
        TripActivityFilter.ALL -> true
        TripActivityFilter.EXPENSES -> eventType in setOf(
            TripActivityEventType.EXPENSE_ADDED,
            TripActivityEventType.EXPENSE_UPDATED,
            TripActivityEventType.EXPENSE_DELETED
        )
        TripActivityFilter.SETTLEMENTS -> eventType in setOf(
            TripActivityEventType.SETTLEMENT_RECORDED,
            TripActivityEventType.TRIP_SETTLED,
            TripActivityEventType.TRIP_REOPENED
        )
        TripActivityFilter.PEOPLE -> eventType in setOf(
            TripActivityEventType.MEMBER_JOINED,
            TripActivityEventType.MEMBER_REMOVED,
            TripActivityEventType.MEMBER_LEFT
        )
        TripActivityFilter.TRIP -> eventType in setOf(
            TripActivityEventType.TRIP_CREATED,
            TripActivityEventType.TRIP_UPDATED,
            TripActivityEventType.CURRENCY_CONVERTED
        )
    }

    fun filterLogs(
        logs: List<TripActivityLogUiModel>,
        filter: TripActivityFilter
    ): List<TripActivityLogUiModel> = logs.filter { matchesFilter(it.eventType, filter) }

    fun groupByDay(
        logs: List<TripActivityLogUiModel>,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TripActivityDaySection> {
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val grouped = linkedMapOf<LocalDate, MutableList<TripActivityLogUiModel>>()
        for (item in logs) {
            val date = Instant.ofEpochMilli(item.createdAtEpochMs).atZone(zoneId).toLocalDate()
            grouped.getOrPut(date) { mutableListOf() }.add(item)
        }
        return grouped.entries.map { (date, items) ->
            TripActivityDaySection(
                dayKey = date.toString(),
                label = formatDayLabel(date, today),
                items = items
            )
        }
    }

    fun formatDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> {
            val month = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            if (date.year == today.year) {
                "$month ${date.dayOfMonth}"
            } else {
                "$month ${date.dayOfMonth}, ${date.year}"
            }
        }
    }

    fun formatTime(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = Instant.ofEpochMilli(epochMs).atZone(zoneId).format(timeFormatter)
}
