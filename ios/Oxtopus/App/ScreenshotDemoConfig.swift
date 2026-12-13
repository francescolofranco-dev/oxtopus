#if DEBUG
import Foundation
import OxtopusCore

enum ScreenshotScreen: String {
    case home
    case tripDetail = "trip_detail"
    case activityLog = "activity_log"
    case activityLogDark = "activity_log_dark"
    case addExpense = "add_expense"
    case settleUp = "settle_up"
    case shareLink = "share_link"
    case tripDetailDark = "trip_detail_dark"
    case walkthrough
}

struct ScreenshotDemoConfig {
    let screen: ScreenshotScreen

    static func fromProcessArguments() -> ScreenshotDemoConfig? {
        let args = ProcessInfo.processInfo.arguments
        guard args.contains("-screenshot-demo") else { return nil }
        var screen: ScreenshotScreen = .home
        if let idx = args.firstIndex(of: "-screenshot-screen"), idx + 1 < args.count {
            screen = ScreenshotScreen(rawValue: args[idx + 1]) ?? .home
        }
        return ScreenshotDemoConfig(screen: screen)
    }

    func makeSnapshot() -> OxtopusDatabaseSnapshot {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let dayMs: Int64 = 86_400_000
        let hourMs: Int64 = 3_600_000

        let members: [MemberRecord] = [
            MemberRecord(id: 1, name: "Francesco", isCurrentUser: true, avatarColorKey: "SAND", syncKey: "m_francesco"),
            MemberRecord(id: 2, name: "Elena", isCurrentUser: false, avatarColorKey: "MINT", syncKey: "m_elena"),
            MemberRecord(id: 3, name: "Marco", isCurrentUser: false, avatarColorKey: "SKY", syncKey: "m_marco"),
            MemberRecord(id: 4, name: "Sofia", isCurrentUser: false, avatarColorKey: "CORAL", syncKey: "m_sofia"),
            MemberRecord(id: 5, name: "Liam", isCurrentUser: false, avatarColorKey: "LILAC", syncKey: "m_liam")
        ]

        let groups: [ExpenseGroupRecord] = [
            ExpenseGroupRecord(
                id: 1,
                name: "Amalfi Coast 2026",
                iconKey: "SUN",
                colorKey: "MINT",
                createdAtEpochMs: nowMs - 5 * dayMs,
                shareToken: "AMALFI26",
                identityMemberId: 1,
                currencyCode: "EUR",
                simplifyDebts: true,
                isManuallySettled: false,
                updatedAtEpochMs: nowMs - 2 * hourMs,
                memberIds: [1, 2, 3, 4]
            ),
            ExpenseGroupRecord(
                id: 2,
                name: "London Weekend",
                iconKey: "PLANE",
                colorKey: "SKY",
                createdAtEpochMs: nowMs - 4 * dayMs,
                shareToken: "LONDON26",
                identityMemberId: 1,
                currencyCode: "GBP",
                simplifyDebts: true,
                isManuallySettled: false,
                updatedAtEpochMs: nowMs - 6 * hourMs,
                memberIds: [1, 2, 5]
            ),
            ExpenseGroupRecord(
                id: 3,
                name: "Dolomites Ski Trip",
                iconKey: "MOUNTAIN",
                colorKey: "SAND",
                createdAtEpochMs: nowMs - 14 * dayMs,
                shareToken: "DOLOM26",
                identityMemberId: 1,
                currencyCode: "EUR",
                simplifyDebts: true,
                isManuallySettled: true,
                updatedAtEpochMs: nowMs - 6 * dayMs,
                memberIds: [1, 2, 3, 4]
            )
        ]

        func equalSplits(_ ids: [Int64], amount: Int64) -> [ExpenseSplitRecord] {
            ids.map { ExpenseSplitRecord(memberId: $0, owedAmountCents: amount) }
        }

        let expenses: [ExpenseRecord] = [
            // Group 1: Amalfi Coast 2026 (EUR)
            ExpenseRecord(
                id: 1,
                groupId: 1,
                description: "Cliffside Dinner in Positano",
                totalAmountCents: 16800,
                paidByMemberId: 1,
                splitType: "EQUAL",
                categoryIconKey: "UTENSILS",
                isSettlement: false,
                createdAtEpochMs: nowMs - 2 * hourMs,
                notes: "Seafood pasta, wine & tiramisu",
                syncKey: "exp_1",
                updatedAtEpochMs: nowMs - 2 * hourMs,
                splits: equalSplits([1, 2, 3, 4], amount: 4200)
            ),
            ExpenseRecord(
                id: 2,
                groupId: 1,
                description: "Villa Terrace Stay (3 nights)",
                totalAmountCents: 64000,
                paidByMemberId: 1,
                splitType: "EQUAL",
                categoryIconKey: "HOME",
                isSettlement: false,
                createdAtEpochMs: nowMs - 1 * dayMs,
                notes: "",
                syncKey: "exp_2",
                updatedAtEpochMs: nowMs - 1 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 16000)
            ),
            ExpenseRecord(
                id: 3,
                groupId: 1,
                description: "Capri Ferry Tickets",
                totalAmountCents: 9200,
                paidByMemberId: 2,
                splitType: "EQUAL",
                categoryIconKey: "PLANE",
                isSettlement: false,
                createdAtEpochMs: nowMs - 2 * dayMs,
                notes: "",
                syncKey: "exp_3",
                updatedAtEpochMs: nowMs - 2 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 2300)
            ),
            ExpenseRecord(
                id: 4,
                groupId: 1,
                description: "Coastal Scooter Rental",
                totalAmountCents: 11000,
                paidByMemberId: 3,
                splitType: "EQUAL",
                categoryIconKey: "CAR",
                isSettlement: false,
                createdAtEpochMs: nowMs - 3 * dayMs,
                notes: "",
                syncKey: "exp_4",
                updatedAtEpochMs: nowMs - 3 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 2750)
            ),
            ExpenseRecord(
                id: 5,
                groupId: 1,
                description: "Morning Espresso & Pastries",
                totalAmountCents: 2800,
                paidByMemberId: 4,
                splitType: "EQUAL",
                categoryIconKey: "COFFEE",
                isSettlement: false,
                createdAtEpochMs: nowMs - 4 * dayMs,
                notes: "",
                syncKey: "exp_5",
                updatedAtEpochMs: nowMs - 4 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 700)
            ),
            ExpenseRecord(
                id: 6,
                groupId: 1,
                description: "Beach Club Umbrellas",
                totalAmountCents: 8000,
                paidByMemberId: 2,
                splitType: "EQUAL",
                categoryIconKey: "SUN",
                isSettlement: false,
                createdAtEpochMs: nowMs - 5 * dayMs,
                notes: "",
                syncKey: "exp_6",
                updatedAtEpochMs: nowMs - 5 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 2000)
            ),

            // Group 2: London Weekend (GBP)
            ExpenseRecord(
                id: 7,
                groupId: 2,
                description: "West End Theatre Tickets",
                totalAmountCents: 18600,
                paidByMemberId: 5,
                splitType: "EQUAL",
                categoryIconKey: "RECEIPT",
                isSettlement: false,
                createdAtEpochMs: nowMs - 1 * dayMs,
                notes: "",
                syncKey: "exp_7",
                updatedAtEpochMs: nowMs - 1 * dayMs,
                splits: equalSplits([1, 2, 5], amount: 6200)
            ),
            ExpenseRecord(
                id: 8,
                groupId: 2,
                description: "Borough Market Lunch",
                totalAmountCents: 5400,
                paidByMemberId: 1,
                splitType: "EQUAL",
                categoryIconKey: "UTENSILS",
                isSettlement: false,
                createdAtEpochMs: nowMs - 2 * dayMs,
                notes: "",
                syncKey: "exp_8",
                updatedAtEpochMs: nowMs - 2 * dayMs,
                splits: equalSplits([1, 2, 5], amount: 1800)
            ),
            ExpenseRecord(
                id: 9,
                groupId: 2,
                description: "Heathrow Express",
                totalAmountCents: 7500,
                paidByMemberId: 2,
                splitType: "EQUAL",
                categoryIconKey: "CAR",
                isSettlement: false,
                createdAtEpochMs: nowMs - 3 * dayMs,
                notes: "",
                syncKey: "exp_9",
                updatedAtEpochMs: nowMs - 3 * dayMs,
                splits: equalSplits([1, 2, 5], amount: 2500)
            ),

            // Group 3: Dolomites Ski Trip (EUR, settled)
            ExpenseRecord(
                id: 10,
                groupId: 3,
                description: "Mountain Chalet & Skipass",
                totalAmountCents: 48000,
                paidByMemberId: 1,
                splitType: "EQUAL",
                categoryIconKey: "MOUNTAIN",
                isSettlement: false,
                createdAtEpochMs: nowMs - 10 * dayMs,
                notes: "",
                syncKey: "exp_10",
                updatedAtEpochMs: nowMs - 10 * dayMs,
                splits: equalSplits([1, 2, 3, 4], amount: 12000)
            )
        ]

        let activityLogs: [TripActivityLogRecord] = [
            TripActivityLogRecord(
                id: 1,
                groupId: 1,
                syncKey: "act_1",
                eventType: TripActivityEventType.expenseUpdated.wireKey,
                actorMemberSyncKey: "m_francesco",
                actorName: "Francesco",
                title: "Cliffside Dinner in Positano",
                detail: "€152.00 → €168.00 · Updated notes",
                amountCents: 16800,
                currencyCode: "EUR",
                relatedExpenseSyncKey: "exp_1",
                createdAtEpochMs: nowMs - 1 * hourMs
            ),
            TripActivityLogRecord(
                id: 2,
                groupId: 1,
                syncKey: "act_2",
                eventType: TripActivityEventType.expenseAdded.wireKey,
                actorMemberSyncKey: "m_francesco",
                actorName: "Francesco",
                title: "Cliffside Dinner in Positano",
                detail: "Split equally",
                amountCents: 15200,
                currencyCode: "EUR",
                relatedExpenseSyncKey: "exp_1",
                createdAtEpochMs: nowMs - 2 * hourMs
            ),
            TripActivityLogRecord(
                id: 3,
                groupId: 1,
                syncKey: "act_3",
                eventType: TripActivityEventType.expenseDeleted.wireKey,
                actorMemberSyncKey: "m_elena",
                actorName: "Elena",
                title: "Duplicate Ferry Ticket",
                detail: "Was paid by Elena",
                amountCents: 2300,
                currencyCode: "EUR",
                relatedExpenseSyncKey: "exp_deleted_1",
                createdAtEpochMs: nowMs - 4 * hourMs
            ),
            TripActivityLogRecord(
                id: 4,
                groupId: 1,
                syncKey: "act_4",
                eventType: TripActivityEventType.expenseAdded.wireKey,
                actorMemberSyncKey: "m_francesco",
                actorName: "Francesco",
                title: "Villa Terrace Stay (3 nights)",
                detail: "Split equally",
                amountCents: 64000,
                currencyCode: "EUR",
                relatedExpenseSyncKey: "exp_2",
                createdAtEpochMs: nowMs - 1 * dayMs
            ),
            TripActivityLogRecord(
                id: 5,
                groupId: 1,
                syncKey: "act_5",
                eventType: TripActivityEventType.settlementRecorded.wireKey,
                actorMemberSyncKey: "m_marco",
                actorName: "Marco",
                title: "Settled up",
                detail: "Marco → Francesco",
                amountCents: 4500,
                currencyCode: "EUR",
                relatedExpenseSyncKey: nil,
                createdAtEpochMs: nowMs - 1 * dayMs - 3 * hourMs
            ),
            TripActivityLogRecord(
                id: 6,
                groupId: 1,
                syncKey: "act_6",
                eventType: TripActivityEventType.memberJoined.wireKey,
                actorMemberSyncKey: "m_sofia",
                actorName: "Sofia",
                title: "Sofia",
                detail: "Joined via invite link",
                createdAtEpochMs: nowMs - 4 * dayMs - 2 * hourMs
            ),
            TripActivityLogRecord(
                id: 7,
                groupId: 1,
                syncKey: "act_7",
                eventType: TripActivityEventType.tripUpdated.wireKey,
                actorMemberSyncKey: "m_francesco",
                actorName: "Francesco",
                title: "Amalfi Coast 2026",
                detail: "Renamed from \"Amalfi\" to \"Amalfi Coast 2026\"",
                createdAtEpochMs: nowMs - 5 * dayMs + hourMs
            ),
            TripActivityLogRecord(
                id: 8,
                groupId: 1,
                syncKey: "act_8",
                eventType: TripActivityEventType.tripCreated.wireKey,
                actorMemberSyncKey: "m_francesco",
                actorName: "Francesco",
                title: "Amalfi Coast 2026",
                detail: "Default currency EUR",
                createdAtEpochMs: nowMs - 5 * dayMs
            )
        ]

        let prefs = UserPreferencesRecord(
            userName: "Francesco",
            userEmail: "francesco@lofrancolabs.dev",
            currencyCode: "EUR",
            themeMode: (screen == .tripDetailDark || screen == .activityLogDark) ? "DARK" : "LIGHT",
            simplifyDebts: true,
            defaultSplitType: "EQUAL"
        )

        return OxtopusDatabaseSnapshot(
            nextMemberId: 6,
            nextGroupId: 4,
            nextExpenseId: 11,
            nextActivityLogId: 9,
            members: members,
            groups: groups,
            expenses: expenses,
            activityLogs: activityLogs,
            preferences: prefs
        )
    }
}
#endif
