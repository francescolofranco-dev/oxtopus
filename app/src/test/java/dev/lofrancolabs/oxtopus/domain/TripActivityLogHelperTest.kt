package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.MemberShareDetail
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.TripActivityEventType
import dev.lofrancolabs.oxtopus.model.TripActivityFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TripActivityLogHelperTest {

    private val francesco = Member(1L, "Francesco Lo Franco", isCurrentUser = true, GroupThemeColor.SAND, syncKey = "m1")
    private val elena = Member(2L, "Elena Rossi", isCurrentUser = false, GroupThemeColor.MINT, syncKey = "m2")

    @Test
    fun `buildExpenseUpdatedDetail describes changed fields accurately`() {
        val detail = TripActivityLogHelper.buildExpenseUpdatedDetail(
            beforeDescription = "Pasta",
            afterDescription = "Cliffside Dinner",
            beforeAmountCents = 12000L,
            afterAmountCents = 16800L,
            beforeCurrency = CurrencyOption.EUR,
            afterCurrency = CurrencyOption.EUR,
            beforePayerMemberId = 1L,
            afterPayerMemberId = 2L,
            beforePayerName = francesco.name,
            afterPayerName = elena.name,
            beforeSplitType = SplitType.EQUAL,
            afterSplitType = SplitType.EXACT,
            beforeSplits = mapOf(1L to 6000L, 2L to 6000L),
            afterSplits = mapOf(1L to 8000L, 2L to 8800L),
            beforeNotes = "",
            afterNotes = "Includes wine",
            beforeReceiptPath = null,
            afterReceiptPath = "/files/r1.jpg",
            beforeCreatedAtEpochMs = 1_700_000_000_000L,
            afterCreatedAtEpochMs = 1_700_000_000_000L
        )

        assertTrue(detail.contains("Renamed from \"Pasta\""))
        assertTrue(detail.contains("€120.00 → €168.00"))
        assertTrue(detail.contains("Payer: Francesco F. → Elena R."))
        assertTrue(detail.contains("Split: Equally → Exact"))
        assertTrue(detail.contains("Updated notes"))
        assertTrue(detail.contains("Added receipt"))
    }

    @Test
    fun `buildExpenseUpdatedDetail returns empty when nothing changed`() {
        val detail = TripActivityLogHelper.buildExpenseUpdatedDetail(
            beforeDescription = "Coffee",
            afterDescription = "Coffee",
            beforeAmountCents = 600L,
            afterAmountCents = 600L,
            beforeCurrency = CurrencyOption.EUR,
            afterCurrency = CurrencyOption.EUR,
            beforePayerMemberId = 1L,
            afterPayerMemberId = 1L,
            beforePayerName = "Francesco",
            afterPayerName = "Francesco",
            beforeSplitType = SplitType.EQUAL,
            afterSplitType = SplitType.EQUAL,
            beforeSplits = mapOf(1L to 300L, 2L to 300L),
            afterSplits = mapOf(1L to 300L, 2L to 300L),
            beforeNotes = "Morning",
            afterNotes = "Morning",
            beforeReceiptPath = null,
            afterReceiptPath = null,
            beforeCreatedAtEpochMs = 1_700_000_000_000L,
            afterCreatedAtEpochMs = 1_700_000_000_000L
        )

        assertEquals("", detail)
    }

    @Test
    fun `buildTripUpdatedDetail captures rename currency simplify debts and cover photo`() {
        val detail = TripActivityLogHelper.buildTripUpdatedDetail(
            beforeName = "Rome",
            afterName = "Rome Weekend",
            beforeCurrency = CurrencyOption.EUR,
            afterCurrency = CurrencyOption.USD,
            beforeSimplifyDebts = true,
            afterSimplifyDebts = false,
            beforeCoverPhotoPath = "/old.jpg",
            afterCoverPhotoPath = null
        )

        assertEquals(
            "Renamed from \"Rome\" to \"Rome Weekend\" · Currency EUR → USD · Simplify debts turned off · Removed cover photo",
            detail
        )
    }

    @Test
    fun `buildDisplayLogs merges recorded events without duplicating legacy expenses and resolves You`() {
        val recordedExpense = ActivityItemUiModel(
            id = 10L,
            groupId = 1L,
            groupName = "Amalfi",
            description = "Dinner",
            totalAmountCents = 5000L,
            currentUserDeltaCents = 2500L,
            paidByMemberId = 1L,
            paidByName = francesco.name,
            paidByLabel = "You paid",
            splitType = SplitType.EQUAL,
            categoryIcon = IconKey.UTENSILS,
            isSettlement = false,
            createdAtEpochMs = 2_000L,
            notes = "",
            shares = listOf(MemberShareDetail(francesco, 2500L), MemberShareDetail(elena, 2500L)),
            syncKey = "exp-recorded",
            currency = CurrencyOption.EUR
        )
        val legacyExpense = ActivityItemUiModel(
            id = 11L,
            groupId = 1L,
            groupName = "Amalfi",
            description = "Ferry",
            totalAmountCents = 3000L,
            currentUserDeltaCents = -1500L,
            paidByMemberId = 2L,
            paidByName = elena.name,
            paidByLabel = "Elena paid",
            splitType = SplitType.EQUAL,
            categoryIcon = IconKey.PLANE,
            isSettlement = false,
            createdAtEpochMs = 1_500L,
            notes = "",
            shares = listOf(MemberShareDetail(francesco, 1500L), MemberShareDetail(elena, 1500L)),
            syncKey = "exp-legacy",
            currency = CurrencyOption.EUR
        )
        val recordedLogs = listOf(
            RecordedTripActivityLog(
                syncKey = "log-1",
                groupId = 1L,
                eventType = TripActivityEventType.EXPENSE_ADDED,
                actorMemberSyncKey = "m1",
                actorName = francesco.name,
                title = "Dinner",
                detail = "Split equally",
                amountCents = 5000L,
                currencyCode = "EUR",
                relatedExpenseSyncKey = "exp-recorded",
                createdAtEpochMs = 2_000L
            ),
            RecordedTripActivityLog(
                syncKey = "log-2",
                groupId = 1L,
                eventType = TripActivityEventType.EXPENSE_DELETED,
                actorMemberSyncKey = "m2",
                actorName = elena.name,
                title = "Old Taxi",
                detail = "Was paid by Elena R.",
                amountCents = 1800L,
                currencyCode = "EUR",
                relatedExpenseSyncKey = "exp-deleted",
                createdAtEpochMs = 3_000L
            )
        )

        val logs = TripActivityLogHelper.buildDisplayLogs(
            groupId = 1L,
            tripName = "Amalfi",
            tripCreatedAtEpochMs = 1_000L,
            tripCurrency = CurrencyOption.EUR,
            members = listOf(francesco, elena),
            identityMemberId = 1L,
            activities = listOf(recordedExpense, legacyExpense),
            recordedLogs = recordedLogs
        )

        // Expected newest first: deleted(3000), recorded Dinner(2000), legacy Ferry(1500), legacy Trip Created(1000)
        assertEquals(4, logs.size)

        assertEquals(TripActivityEventType.EXPENSE_DELETED, logs[0].eventType)
        assertEquals("Elena R. deleted \"Old Taxi\"", logs[0].headline)
        assertFalse(logs[0].isCurrentUserActor)
        assertNull(logs[0].relatedExpenseId)

        assertEquals(TripActivityEventType.EXPENSE_ADDED, logs[1].eventType)
        assertEquals("You added \"Dinner\"", logs[1].headline)
        assertTrue(logs[1].isCurrentUserActor)
        assertEquals(10L, logs[1].relatedExpenseId)

        assertEquals(TripActivityEventType.EXPENSE_ADDED, logs[2].eventType)
        assertEquals("Elena R. added \"Ferry\"", logs[2].headline)
        assertEquals(11L, logs[2].relatedExpenseId)

        assertEquals(TripActivityEventType.TRIP_CREATED, logs[3].eventType)
        assertEquals("Trip created", logs[3].headline)
    }

    @Test
    fun `filterLogs partitions events into expected categories`() {
        val sampleLogs = TripActivityEventType.entries.mapIndexed { idx, type ->
            RecordedTripActivityLog(
                syncKey = "k$idx",
                groupId = 1L,
                eventType = type,
                actorMemberSyncKey = "m1",
                actorName = "Francesco",
                title = "Sample",
                detail = "",
                createdAtEpochMs = 10_000L + idx
            )
        }
        val uiLogs = TripActivityLogHelper.buildDisplayLogs(
            groupId = 1L,
            tripName = "Test",
            tripCreatedAtEpochMs = 0L,
            tripCurrency = CurrencyOption.EUR,
            members = listOf(francesco),
            identityMemberId = 1L,
            activities = emptyList(),
            recordedLogs = sampleLogs
        )

        assertEquals(TripActivityEventType.entries.size, TripActivityLogHelper.filterLogs(uiLogs, TripActivityFilter.ALL).size)
        assertEquals(3, TripActivityLogHelper.filterLogs(uiLogs, TripActivityFilter.EXPENSES).size)
        assertEquals(3, TripActivityLogHelper.filterLogs(uiLogs, TripActivityFilter.SETTLEMENTS).size)
        assertEquals(3, TripActivityLogHelper.filterLogs(uiLogs, TripActivityFilter.PEOPLE).size)
        assertEquals(3, TripActivityLogHelper.filterLogs(uiLogs, TripActivityFilter.TRIP).size)
    }

    @Test
    fun `groupByDay formats Today Yesterday and older dates`() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 12, 13)
        assertEquals("Today", TripActivityLogHelper.formatDayLabel(today, today))
        assertEquals("Yesterday", TripActivityLogHelper.formatDayLabel(today.minusDays(1), today))
        assertEquals("Dec 10", TripActivityLogHelper.formatDayLabel(LocalDate.of(2026, 12, 10), today))
        assertEquals("Nov 5, 2025", TripActivityLogHelper.formatDayLabel(LocalDate.of(2025, 11, 5), today))

        val nowMs = today.atTime(15, 0).toInstant(zone).toEpochMilli()
        val yesterdayMs = today.minusDays(1).atTime(10, 30).toInstant(zone).toEpochMilli()
        val uiLogs = TripActivityLogHelper.buildDisplayLogs(
            groupId = 1L,
            tripName = "Test",
            tripCreatedAtEpochMs = 0L,
            tripCurrency = CurrencyOption.EUR,
            members = listOf(francesco),
            identityMemberId = 1L,
            activities = emptyList(),
            recordedLogs = listOf(
                RecordedTripActivityLog("a", 1L, TripActivityEventType.TRIP_SETTLED, "m1", "Francesco", "Test", "", createdAtEpochMs = nowMs),
                RecordedTripActivityLog("b", 1L, TripActivityEventType.TRIP_CREATED, "m1", "Francesco", "Test", "", createdAtEpochMs = yesterdayMs)
            )
        )
        val sections = TripActivityLogHelper.groupByDay(uiLogs, nowEpochMs = nowMs, zoneId = zone)
        assertEquals(2, sections.size)
        assertEquals("Today", sections[0].label)
        assertEquals("Yesterday", sections[1].label)
    }
}
