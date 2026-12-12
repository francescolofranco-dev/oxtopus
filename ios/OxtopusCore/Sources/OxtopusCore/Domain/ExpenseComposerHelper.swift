import Foundation

public struct QuickExpenseSuggestion: Identifiable, Equatable, Sendable {
    public var id: String { label }
    public let label: String
    public let icon: IconKey

    public init(label: String, icon: IconKey) {
        self.label = label
        self.icon = icon
    }
}

public struct ExpenseCategoryOption: Identifiable, Equatable, Sendable {
    public var id: String { label }
    public let icon: IconKey
    public let label: String

    public init(icon: IconKey, label: String) {
        self.icon = icon
        self.label = label
    }
}

public enum ExpenseBalanceImpact: Equatable, Sendable {
    case lend(Int64)
    case owe(Int64)
    case allYours
    case notInvolved
}

public struct ExpenseSavedFeedback: Equatable, Sendable {
    public let title: String
    public let subtitle: String

    public init(title: String, subtitle: String) {
        self.title = title
        self.subtitle = subtitle
    }
}

public enum ExpenseComposerHelper {

    public static let quickExpenseSuggestions: [QuickExpenseSuggestion] = [
        QuickExpenseSuggestion(label: "Dinner", icon: .utensils),
        QuickExpenseSuggestion(label: "Drinks", icon: .coffee),
        QuickExpenseSuggestion(label: "Taxi", icon: .car),
        QuickExpenseSuggestion(label: "Groceries", icon: .receipt),
        QuickExpenseSuggestion(label: "Tickets", icon: .plane)
    ]

    public static let expenseCategoryOptions: [ExpenseCategoryOption] = [
        ExpenseCategoryOption(icon: .receipt, label: "General"),
        ExpenseCategoryOption(icon: .utensils, label: "Food"),
        ExpenseCategoryOption(icon: .coffee, label: "Drinks"),
        ExpenseCategoryOption(icon: .car, label: "Transport"),
        ExpenseCategoryOption(icon: .plane, label: "Travel"),
        ExpenseCategoryOption(icon: .sun, label: "Activity")
    ]

    private static let foodKeywords = [
        "tapas", "dinner", "lunch", "breakfast", "pizza", "paella", "food",
        "eat", "burger", "sushi", "restaurant", "grocer", "supermarket", "market"
    ]
    private static let drinkKeywords = [
        "coffee", "cafe", "café", "drink", "bar", "beer", "wine", "sangria", "cocktail", "pub"
    ]
    private static let transportKeywords = [
        "taxi", "uber", "cab", "bus", "train", "metro", "car", "fuel", "gas", "parking", "toll", "rental"
    ]
    private static let travelKeywords = [
        "flight", "hotel", "airbnb", "hostel", "ferry", "ticket", "museum", "plane"
    ]

    public static func inferCategoryIcon(description: String) -> IconKey {
        let lower = description.lowercased()
        if foodKeywords.contains(where: { lower.contains($0) }) { return .utensils }
        if drinkKeywords.contains(where: { lower.contains($0) }) { return .coffee }
        if transportKeywords.contains(where: { lower.contains($0) }) { return .car }
        if travelKeywords.contains(where: { lower.contains($0) }) { return .plane }
        return .receipt
    }

    public static func calculateBalanceImpact(
        totalCents: Int64,
        paidByMemberId: Int64,
        currentUserMemberId: Int64,
        splits: [Int64: Int64]
    ) -> ExpenseBalanceImpact {
        if paidByMemberId == currentUserMemberId {
            let lent = max(0, totalCents - (splits[currentUserMemberId] ?? 0))
            return lent > 0 ? .lend(lent) : .allYours
        }
        let owed = splits[currentUserMemberId] ?? 0
        return owed > 0 ? .owe(owed) : .notInvolved
    }

    public static func formatExpenseDateChip(
        epochMs: Int64,
        calendar: Calendar = .current,
        today: Date = Date()
    ) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(epochMs) / 1000.0)
        if calendar.isDate(date, inSameDayAs: today) {
            return "Today"
        }
        if let yesterday = calendar.date(byAdding: .day, value: -1, to: today),
           calendar.isDate(date, inSameDayAs: yesterday) {
            return "Yesterday"
        }
        let monthFormatter = DateFormatter()
        monthFormatter.locale = Locale(identifier: "en_US_POSIX")
        monthFormatter.calendar = calendar
        monthFormatter.dateFormat = "MMM"
        let month = monthFormatter.string(from: date)
        let day = calendar.component(.day, from: date)
        let year = calendar.component(.year, from: date)
        let todayYear = calendar.component(.year, from: today)
        if year == todayYear {
            return "\(month) \(day)"
        } else {
            return "\(month) \(day), \(year)"
        }
    }

    public static func formatSplitTileTitle(splitType: SplitType, includedCount: Int) -> String {
        switch splitType {
        case .equal:
            return includedCount > 0 ? "Equally · \(includedCount)" : "Equally"
        case .exact:
            return "Exact"
        case .percent:
            return "By %"
        case .shares:
            return "By shares"
        }
    }

    public static func formatSplitTileSubtitle(
        splitType: SplitType,
        totalCents: Int64?,
        includedCount: Int,
        totalMembers: Int,
        currency: CurrencyOption
    ) -> String {
        switch splitType {
        case .equal:
            if let totalCents, totalCents > 0, includedCount > 0 {
                return "\(CurrencyFormatter.format(totalCents / Int64(includedCount), currency: currency)) / person"
            } else {
                return "\(totalMembers) \(totalMembers == 1 ? "member" : "members")"
            }
        case .exact:
            return "Custom amounts"
        case .percent:
            return "Custom %"
        case .shares:
            return "Weighted shares"
        }
    }

    public static func formatExpenseSavedFeedback(
        isEditing: Bool,
        description: String,
        amountCents: Int64,
        currency: CurrencyOption
    ) -> ExpenseSavedFeedback {
        let title = isEditing ? "Expense updated" : "Expense added"
        let formattedAmount = CurrencyFormatter.format(amountCents, currency: currency)
        let trimmedDescription = description.trimmingCharacters(in: .whitespacesAndNewlines)
        let subtitle = trimmedDescription.isEmpty
            ? formattedAmount
            : "\(trimmedDescription) · \(formattedAmount)"
        return ExpenseSavedFeedback(title: title, subtitle: subtitle)
    }
}
