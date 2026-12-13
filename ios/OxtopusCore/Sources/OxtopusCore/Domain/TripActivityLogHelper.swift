import Foundation

public struct RecordedTripActivityLog: Equatable, Sendable {
    public let syncKey: String
    public let groupId: Int64
    public let eventType: TripActivityEventType
    public let actorMemberSyncKey: String?
    public let actorName: String
    public let title: String
    public let detail: String
    public let amountCents: Int64?
    public let currencyCode: String?
    public let relatedExpenseSyncKey: String?
    public let createdAtEpochMs: Int64

    public init(
        syncKey: String,
        groupId: Int64,
        eventType: TripActivityEventType,
        actorMemberSyncKey: String? = nil,
        actorName: String,
        title: String,
        detail: String,
        amountCents: Int64? = nil,
        currencyCode: String? = nil,
        relatedExpenseSyncKey: String? = nil,
        createdAtEpochMs: Int64
    ) {
        self.syncKey = syncKey
        self.groupId = groupId
        self.eventType = eventType
        self.actorMemberSyncKey = actorMemberSyncKey
        self.actorName = actorName
        self.title = title
        self.detail = detail
        self.amountCents = amountCents
        self.currencyCode = currencyCode
        self.relatedExpenseSyncKey = relatedExpenseSyncKey
        self.createdAtEpochMs = createdAtEpochMs
    }
}

public struct TripActivityDaySection: Identifiable, Equatable, Sendable {
    public var id: String { dayKey }
    public let dayKey: String
    public let label: String
    public let items: [TripActivityLogUiModel]

    public init(dayKey: String, label: String, items: [TripActivityLogUiModel]) {
        self.dayKey = dayKey
        self.label = label
        self.items = items
    }
}

public enum TripActivityLogHelper {

    public static func buildExpenseAddedDetail(
        payerName: String,
        payerIsActor: Bool,
        splitType: SplitType,
        hasReceipt: Bool
    ) -> String {
        var parts: [String] = []
        let cleanPayer = payerName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !payerIsActor && !cleanPayer.isEmpty {
            parts.append("Paid by \(TripDateFormatter.shortMemberName(cleanPayer))")
        }
        switch splitType {
        case .equal: parts.append("Split equally")
        case .exact: parts.append("Split by exact amounts")
        case .percent: parts.append("Split by %")
        case .shares: parts.append("Split by shares")
        }
        if hasReceipt {
            parts.append("Receipt attached")
        }
        return parts.joined(separator: " · ")
    }

    public static func buildExpenseUpdatedDetail(
        beforeDescription: String,
        afterDescription: String,
        beforeAmountCents: Int64,
        afterAmountCents: Int64,
        beforeCurrency: CurrencyOption,
        afterCurrency: CurrencyOption,
        beforePayerMemberId: Int64,
        afterPayerMemberId: Int64,
        beforePayerName: String,
        afterPayerName: String,
        beforeSplitType: SplitType,
        afterSplitType: SplitType,
        beforeSplits: [Int64: Int64],
        afterSplits: [Int64: Int64],
        beforeNotes: String,
        afterNotes: String,
        beforeReceiptPath: String?,
        afterReceiptPath: String?,
        beforeCreatedAtEpochMs: Int64,
        afterCreatedAtEpochMs: Int64
    ) -> String {
        var changes: [String] = []
        let trimBeforeDesc = beforeDescription.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimAfterDesc = afterDescription.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimBeforeDesc != trimAfterDesc {
            changes.append("Renamed from \"\(trimBeforeDesc)\"")
        }
        if beforeAmountCents != afterAmountCents || beforeCurrency != afterCurrency {
            let fromStr = CurrencyFormatter.format(beforeAmountCents, currency: beforeCurrency)
            let toStr = CurrencyFormatter.format(afterAmountCents, currency: afterCurrency)
            changes.append("\(fromStr) → \(toStr)")
        }
        if beforePayerMemberId != afterPayerMemberId {
            changes.append("Payer: \(TripDateFormatter.shortMemberName(beforePayerName)) → \(TripDateFormatter.shortMemberName(afterPayerName))")
        }
        if beforeSplitType != afterSplitType {
            changes.append("Split: \(beforeSplitType.label) → \(afterSplitType.label)")
        } else if beforeSplits != afterSplits {
            changes.append("Updated shares")
        }
        let trimBeforeNotes = beforeNotes.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimAfterNotes = afterNotes.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimBeforeNotes != trimAfterNotes {
            changes.append(trimAfterNotes.isEmpty ? "Removed notes" : "Updated notes")
        }
        let beforeHasReceipt = !(beforeReceiptPath ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let afterHasReceipt = !(afterReceiptPath ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        if !beforeHasReceipt && afterHasReceipt {
            changes.append("Added receipt")
        } else if beforeHasReceipt && !afterHasReceipt {
            changes.append("Removed receipt")
        } else if beforeHasReceipt && afterHasReceipt && beforeReceiptPath != afterReceiptPath {
            changes.append("Updated receipt")
        }
        if beforeCreatedAtEpochMs != afterCreatedAtEpochMs {
            let beforeMD = TripDateFormatter.formatMonthAndDay(epochMs: beforeCreatedAtEpochMs)
            let afterMD = TripDateFormatter.formatMonthAndDay(epochMs: afterCreatedAtEpochMs)
            if beforeMD.month != afterMD.month || beforeMD.day != afterMD.day {
                changes.append("Date: \(beforeMD.month) \(beforeMD.day) → \(afterMD.month) \(afterMD.day)")
            }
        }
        return changes.joined(separator: " · ")
    }

    public static func buildTripUpdatedDetail(
        beforeName: String,
        afterName: String,
        beforeCurrency: CurrencyOption,
        afterCurrency: CurrencyOption,
        beforeSimplifyDebts: Bool,
        afterSimplifyDebts: Bool,
        beforeCoverPhotoPath: String?,
        afterCoverPhotoPath: String?
    ) -> String {
        var changes: [String] = []
        let trimBefore = beforeName.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimAfter = afterName.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimBefore != trimAfter {
            changes.append("Renamed from \"\(trimBefore)\" to \"\(trimAfter)\"")
        }
        if beforeCurrency != afterCurrency {
            changes.append("Currency \(beforeCurrency.code) → \(afterCurrency.code)")
        }
        if beforeSimplifyDebts != afterSimplifyDebts {
            changes.append(afterSimplifyDebts ? "Simplify debts turned on" : "Simplify debts turned off")
        }
        let hadCover = !(beforeCoverPhotoPath ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let hasCover = !(afterCoverPhotoPath ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        if !hadCover && hasCover {
            changes.append("Added cover photo")
        } else if hadCover && !hasCover {
            changes.append("Removed cover photo")
        } else if hadCover && hasCover && beforeCoverPhotoPath != afterCoverPhotoPath {
            changes.append("Updated cover photo")
        }
        return changes.joined(separator: " · ")
    }

    public static func buildDisplayLogs(
        groupId: Int64,
        tripName: String,
        tripCreatedAtEpochMs: Int64,
        tripCurrency: CurrencyOption,
        members: [Member],
        identityMemberId: Int64,
        activities: [ActivityItemUiModel],
        recordedLogs: [RecordedTripActivityLog]
    ) -> [TripActivityLogUiModel] {
        var membersBySyncKey: [String: Member] = [:]
        var membersById: [Int64: Member] = [:]
        for member in members {
            membersById[member.id] = member
            if !member.syncKey.isEmpty {
                membersBySyncKey[member.syncKey] = member
            }
        }
        let identitySyncKey = membersById[identityMemberId]?.syncKey.isEmpty == false
            ? membersById[identityMemberId]?.syncKey
            : nil

        var expenseIdBySyncKey: [String: Int64] = [:]
        for activity in activities where !activity.syncKey.isEmpty {
            expenseIdBySyncKey[activity.syncKey] = activity.id
        }

        var combined = recordedLogs
        let recordedExpenseCreationKeys: Set<String> = Set(
            recordedLogs
                .filter { $0.eventType == .expenseAdded || $0.eventType == .settlementRecorded }
                .compactMap { log in
                    guard let key = log.relatedExpenseSyncKey, !key.isEmpty else { return nil }
                    return key
                }
        )

        for activity in activities {
            let syncKey = activity.syncKey
            if !syncKey.isEmpty && recordedExpenseCreationKeys.contains(syncKey) {
                continue
            }
            let payer = membersById[activity.paidByMemberId]
            let payerSyncKey = (payer?.syncKey.isEmpty == false) ? payer?.syncKey : nil
            if activity.isSettlement {
                let receiverName = activity.shares.first?.member.name ?? "member"
                combined.append(
                    RecordedTripActivityLog(
                        syncKey: "legacy_settle_\(syncKey.isEmpty ? "\(activity.id)" : syncKey)",
                        groupId: groupId,
                        eventType: .settlementRecorded,
                        actorMemberSyncKey: payerSyncKey,
                        actorName: activity.paidByName,
                        title: activity.description,
                        detail: "\(TripDateFormatter.shortMemberName(activity.paidByName)) → \(TripDateFormatter.shortMemberName(receiverName))",
                        amountCents: activity.totalAmountCents,
                        currencyCode: activity.currency.code,
                        relatedExpenseSyncKey: syncKey.isEmpty ? nil : syncKey,
                        createdAtEpochMs: activity.createdAtEpochMs
                    )
                )
            } else {
                combined.append(
                    RecordedTripActivityLog(
                        syncKey: "legacy_exp_\(syncKey.isEmpty ? "\(activity.id)" : syncKey)",
                        groupId: groupId,
                        eventType: .expenseAdded,
                        actorMemberSyncKey: payerSyncKey,
                        actorName: activity.paidByName,
                        title: activity.description,
                        detail: buildExpenseAddedDetail(
                            payerName: activity.paidByName,
                            payerIsActor: true,
                            splitType: activity.splitType,
                            hasReceipt: !(activity.receiptPhotoPath ?? "").isEmpty
                        ),
                        amountCents: activity.totalAmountCents,
                        currencyCode: activity.currency.code,
                        relatedExpenseSyncKey: syncKey.isEmpty ? nil : syncKey,
                        createdAtEpochMs: activity.createdAtEpochMs
                    )
                )
            }
        }

        let hasTripCreated = recordedLogs.contains { $0.eventType == .tripCreated }
        if !hasTripCreated && tripCreatedAtEpochMs > 0 {
            combined.append(
                RecordedTripActivityLog(
                    syncKey: "legacy_trip_created_\(groupId)",
                    groupId: groupId,
                    eventType: .tripCreated,
                    actorMemberSyncKey: nil,
                    actorName: "",
                    title: tripName,
                    detail: "Default currency \(tripCurrency.code)",
                    amountCents: nil,
                    currencyCode: nil,
                    relatedExpenseSyncKey: nil,
                    createdAtEpochMs: tripCreatedAtEpochMs
                )
            )
        }

        let sorted = combined.sorted { lhs, rhs in
            if lhs.createdAtEpochMs != rhs.createdAtEpochMs {
                return lhs.createdAtEpochMs > rhs.createdAtEpochMs
            }
            return lhs.syncKey > rhs.syncKey
        }

        return sorted.map { log in
            let resolvedMember = log.actorMemberSyncKey.flatMap { membersBySyncKey[$0] }
            let isCurrentUserActor: Bool = {
                if let idKey = identitySyncKey, log.actorMemberSyncKey == idKey { return true }
                if let member = resolvedMember, member.id == identityMemberId { return true }
                return false
            }()
            let liveActorName: String = {
                if let name = resolvedMember?.name.trimmingCharacters(in: .whitespacesAndNewlines), !name.isEmpty {
                    return name
                }
                return log.actorName
            }()
            let displayActor: String = {
                if isCurrentUserActor { return "You" }
                let trimmed = liveActorName.trimmingCharacters(in: .whitespacesAndNewlines)
                if trimmed.isEmpty { return "" }
                return TripDateFormatter.shortMemberName(trimmed)
            }()
            let headline = formatHeadline(
                eventType: log.eventType,
                actorLabel: displayActor,
                title: log.title
            )
            let relatedExpenseId: Int64? = log.eventType == .expenseDeleted
                ? nil
                : log.relatedExpenseSyncKey.flatMap { expenseIdBySyncKey[$0] }

            return TripActivityLogUiModel(
                syncKey: log.syncKey,
                groupId: log.groupId,
                eventType: log.eventType,
                actorName: displayActor.isEmpty ? "Trip" : displayActor,
                isCurrentUserActor: isCurrentUserActor,
                headline: headline,
                detail: log.detail,
                amountCents: log.amountCents,
                currency: log.currencyCode.map { CurrencyOption.fromCode($0) },
                relatedExpenseSyncKey: log.relatedExpenseSyncKey,
                relatedExpenseId: relatedExpenseId,
                createdAtEpochMs: log.createdAtEpochMs
            )
        }
    }

    public static func formatHeadline(
        eventType: TripActivityEventType,
        actorLabel: String,
        title: String
    ) -> String {
        let actor = actorLabel.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        switch eventType {
        case .tripCreated:
            return actor.isEmpty ? "Trip created" : "\(actor) created the trip"
        case .tripUpdated:
            return actor.isEmpty ? "Trip settings updated" : "\(actor) updated trip settings"
        case .currencyConverted:
            return actor.isEmpty ? "Trip currency converted" : "\(actor) converted trip currency"
        case .memberJoined:
            let joined = !actor.isEmpty ? actor : (!cleanTitle.isEmpty ? cleanTitle : "Someone")
            return "\(joined) joined the trip"
        case .memberRemoved:
            let target = cleanTitle.isEmpty ? "a member" : cleanTitle
            return actor.isEmpty ? "\(target) was removed" : "\(actor) removed \(target)"
        case .memberLeft:
            let left = !actor.isEmpty ? actor : (!cleanTitle.isEmpty ? cleanTitle : "Someone")
            return "\(left) left the trip"
        case .expenseAdded:
            let subject = cleanTitle.isEmpty ? "an expense" : "\"\(cleanTitle)\""
            return actor.isEmpty ? "Added \(subject)" : "\(actor) added \(subject)"
        case .expenseUpdated:
            let subject = cleanTitle.isEmpty ? "an expense" : "\"\(cleanTitle)\""
            return actor.isEmpty ? "Updated \(subject)" : "\(actor) updated \(subject)"
        case .expenseDeleted:
            let subject = cleanTitle.isEmpty ? "an expense" : "\"\(cleanTitle)\""
            return actor.isEmpty ? "Deleted \(subject)" : "\(actor) deleted \(subject)"
        case .settlementRecorded:
            return actor.isEmpty ? "Settlement recorded" : "\(actor) recorded a settlement"
        case .tripSettled:
            return actor.isEmpty ? "Trip marked settled" : "\(actor) marked the trip settled"
        case .tripReopened:
            return actor.isEmpty ? "Trip reopened" : "\(actor) reopened the trip"
        }
    }

    public static func matchesFilter(_ eventType: TripActivityEventType, filter: TripActivityFilter) -> Bool {
        switch filter {
        case .all:
            return true
        case .expenses:
            return eventType == .expenseAdded || eventType == .expenseUpdated || eventType == .expenseDeleted
        case .settlements:
            return eventType == .settlementRecorded || eventType == .tripSettled || eventType == .tripReopened
        case .people:
            return eventType == .memberJoined || eventType == .memberRemoved || eventType == .memberLeft
        case .trip:
            return eventType == .tripCreated || eventType == .tripUpdated || eventType == .currencyConverted
        }
    }

    public static func filterLogs(
        _ logs: [TripActivityLogUiModel],
        filter: TripActivityFilter
    ) -> [TripActivityLogUiModel] {
        logs.filter { matchesFilter($0.eventType, filter: filter) }
    }

    public static func groupByDay(
        _ logs: [TripActivityLogUiModel],
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000.0),
        calendar: Calendar = .current
    ) -> [TripActivityDaySection] {
        let nowDate = Date(timeIntervalSince1970: TimeInterval(nowEpochMs) / 1000.0)
        let todayComps = calendar.dateComponents([.year, .month, .day], from: nowDate)

        var order: [String] = []
        var itemsByKey: [String: [TripActivityLogUiModel]] = [:]
        var labelByKey: [String: String] = [:]

        for item in logs {
            let date = Date(timeIntervalSince1970: TimeInterval(item.createdAtEpochMs) / 1000.0)
            let comps = calendar.dateComponents([.year, .month, .day], from: date)
            let y = comps.year ?? 0
            let m = comps.month ?? 0
            let d = comps.day ?? 0
            let key = String(format: "%04d-%02d-%02d", y, m, d)
            if itemsByKey[key] == nil {
                order.append(key)
                labelByKey[key] = formatDayLabel(date: date, todayDate: nowDate, todayComps: todayComps, calendar: calendar)
            }
            itemsByKey[key, default: []].append(item)
        }

        return order.map { key in
            TripActivityDaySection(
                dayKey: key,
                label: labelByKey[key] ?? key,
                items: itemsByKey[key] ?? []
            )
        }
    }

    public static func formatDayLabel(
        date: Date,
        todayDate: Date,
        todayComps: DateComponents? = nil,
        calendar: Calendar = .current
    ) -> String {
        let tComps = todayComps ?? calendar.dateComponents([.year, .month, .day], from: todayDate)
        let dComps = calendar.dateComponents([.year, .month, .day], from: date)
        if dComps.year == tComps.year && dComps.month == tComps.month && dComps.day == tComps.day {
            return "Today"
        }
        if let yesterday = calendar.date(byAdding: .day, value: -1, to: todayDate) {
            let yComps = calendar.dateComponents([.year, .month, .day], from: yesterday)
            if dComps.year == yComps.year && dComps.month == yComps.month && dComps.day == yComps.day {
                return "Yesterday"
            }
        }
        let mf = DateFormatter()
        mf.locale = Locale(identifier: "en_US_POSIX")
        mf.calendar = calendar
        mf.dateFormat = "MMM"
        let month = mf.string(from: date)
        let day = dComps.day ?? 1
        if dComps.year == tComps.year {
            return "\(month) \(day)"
        }
        return "\(month) \(day), \(dComps.year ?? 0)"
    }

    public static func formatTime(
        epochMs: Int64,
        calendar: Calendar = .current
    ) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(epochMs) / 1000.0)
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.calendar = calendar
        df.timeZone = calendar.timeZone
        df.dateFormat = "HH:mm"
        return df.string(from: date)
    }
}
