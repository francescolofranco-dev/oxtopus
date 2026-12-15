import Foundation

public enum SplitType: String, CaseIterable, Codable, Sendable, Hashable {
    case equal = "EQUAL"
    case exact = "EXACT"
    case percent = "PERCENT"
    case shares = "SHARES"

    public var label: String {
        switch self {
        case .equal: return "Equally"
        case .exact: return "Exact"
        case .percent: return "%"
        case .shares: return "Shares"
        }
    }

    public var defaultSummary: String {
        switch self {
        case .equal: return "Paid by you and split equally"
        case .exact: return "Paid by you and split by exact amounts"
        case .percent: return "Paid by you and split by percentage"
        case .shares: return "Paid by you and split by shares"
        }
    }

    public var defaultDescription: String {
        switch self {
        case .equal: return "Split evenly among all trip members"
        case .exact: return "Enter an exact amount for each person"
        case .percent: return "Split by percentage share for each person"
        case .shares: return "Split using relative share weights"
        }
    }

    public static func fromName(_ name: String) -> SplitType {
        allCases.first { $0.rawValue.caseInsensitiveCompare(name) == .orderedSame } ?? .equal
    }
}

public enum GroupThemeColor: String, CaseIterable, Codable, Sendable, Hashable {
    case mint = "MINT"
    case sand = "SAND"
    case lilac = "LILAC"
    case sky = "SKY"
    case coral = "CORAL"

    public var label: String {
        switch self {
        case .mint: return "Mint"
        case .sand: return "Sand"
        case .lilac: return "Lilac"
        case .sky: return "Sky"
        case .coral: return "Coral"
        }
    }

    public static func fromName(_ name: String, default fallback: GroupThemeColor = .sand) -> GroupThemeColor {
        allCases.first { $0.rawValue.caseInsensitiveCompare(name) == .orderedSame } ?? fallback
    }
}

/// IMPORTANT: Case order MUST match Android's `IconKey` enum ordinal order (`0..16`)
/// because InviteLinkCodec V3 encodes `categoryIconKey` by ordinal index.
public enum IconKey: String, CaseIterable, Codable, Sendable, Hashable {
    case handshake = "HANDSHAKE"
    case home = "HOME"
    case users = "USERS"
    case activity = "ACTIVITY"
    case person = "PERSON"
    case plus = "PLUS"
    case transfer = "TRANSFER"
    case plane = "PLANE"
    case coffee = "COFFEE"
    case receipt = "RECEIPT"
    case check = "CHECK"
    case sun = "SUN"
    case mountain = "MOUNTAIN"
    case car = "CAR"
    case utensils = "UTENSILS"
    case settings = "SETTINGS"
    case camera = "CAMERA"

    public static func fromName(_ name: String, default fallback: IconKey = .receipt) -> IconKey {
        allCases.first { $0.rawValue.caseInsensitiveCompare(name) == .orderedSame } ?? fallback
    }

    public static func fromOrdinal(_ index: Int) -> IconKey? {
        guard index >= 0 && index < allCases.count else { return nil }
        return allCases[index]
    }

    public var ordinalIndex: Int {
        Self.allCases.firstIndex(of: self) ?? 0
    }
}

public enum CurrencyOption: String, CaseIterable, Codable, Sendable, Hashable {
    case eur = "EUR"
    case usd = "USD"
    case gbp = "GBP"
    case chf = "CHF"
    case jpy = "JPY"

    public var code: String { rawValue }

    public var displayName: String {
        switch self {
        case .eur: return "Euro (EUR)"
        case .usd: return "US Dollar (USD)"
        case .gbp: return "British Pound (GBP)"
        case .chf: return "Swiss Franc (CHF)"
        case .jpy: return "Japanese Yen (JPY)"
        }
    }

    public var symbol: String {
        switch self {
        case .eur: return "€"
        case .usd: return "$"
        case .gbp: return "£"
        case .chf: return "CHF "
        case .jpy: return "¥"
        }
    }

    public var decimalDigits: Int {
        switch self {
        case .jpy: return 0
        default: return 2
        }
    }

    public static func fromCode(_ code: String) -> CurrencyOption {
        allCases.first { $0.code.caseInsensitiveCompare(code) == .orderedSame } ?? .eur
    }
}

public enum ThemeMode: String, CaseIterable, Codable, Sendable, Hashable {
    case light = "LIGHT"
    case dark = "DARK"
    case system = "SYSTEM"

    public var label: String {
        switch self {
        case .light: return "Light · Mint green"
        case .dark: return "Dark · Forest mint"
        case .system: return "System default"
        }
    }

    public static func fromName(_ name: String) -> ThemeMode {
        allCases.first { $0.rawValue.caseInsensitiveCompare(name) == .orderedSame } ?? .system
    }
}

public enum MainTab: Hashable, Sendable {
    case home
    case settings
}

public struct Member: Identifiable, Equatable, Hashable, Codable, Sendable {
    public let id: Int64
    public let name: String
    public let isCurrentUser: Bool
    public let avatarColorKey: GroupThemeColor
    public let syncKey: String
    public let avatarPhotoPath: String?

    public init(
        id: Int64,
        name: String,
        isCurrentUser: Bool,
        avatarColorKey: GroupThemeColor = .sand,
        syncKey: String = "",
        avatarPhotoPath: String? = nil
    ) {
        self.id = id
        self.name = name
        self.isCurrentUser = isCurrentUser
        self.avatarColorKey = avatarColorKey
        self.syncKey = syncKey
        self.avatarPhotoPath = avatarPhotoPath
    }

    public var initials: String {
        let parts = name
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .split(whereSeparator: { $0.isWhitespace })
            .map(String.init)
        if parts.isEmpty { return "?" }
        if parts.count == 1 {
            return String(parts[0].prefix(2)).uppercased()
        }
        let firstChar = parts.first?.first.map(String.init) ?? ""
        let lastChar = parts.last?.first.map(String.init) ?? ""
        return (firstChar + lastChar).uppercased()
    }

    public var firstName: String {
        let first = name
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .split(whereSeparator: { $0.isWhitespace })
            .first
            .map(String.init) ?? ""
        return first.isEmpty ? name : first
    }
}

public enum NotificationEventType: String, CaseIterable, Codable, Sendable, Hashable, Identifiable {
    case expenseAdded = "expense_added"
    case expenseUpdated = "expense_updated"
    case expenseDeleted = "expense_deleted"
    case settlementRecorded = "settlement_recorded"
    case tripSettled = "trip_settled"
    case tripReopened = "trip_reopened"
    case memberJoined = "member_joined"
    case memberLeft = "member_left"

    public var id: String { rawValue }
    public var key: String { rawValue }

    public var label: String {
        switch self {
        case .expenseAdded: return "New expense"
        case .expenseUpdated: return "Expense updated"
        case .expenseDeleted: return "Expense removed"
        case .settlementRecorded: return "Settlement recorded"
        case .tripSettled: return "Trip settled"
        case .tripReopened: return "Trip reopened"
        case .memberJoined: return "Member joined"
        case .memberLeft: return "Member left"
        }
    }

    public var description: String {
        switch self {
        case .expenseAdded: return "When someone adds an expense"
        case .expenseUpdated: return "When an expense is edited"
        case .expenseDeleted: return "When an expense is deleted"
        case .settlementRecorded: return "When a payment is recorded"
        case .tripSettled: return "When a trip is marked settled"
        case .tripReopened: return "When a settled trip is reopened"
        case .memberJoined: return "When someone joins a trip"
        case .memberLeft: return "When someone leaves a trip"
        }
    }
}

public struct NotificationPreferences: Equatable, Codable, Sendable {
    public static let allEnabled = NotificationPreferences()

    public var expenseAdded: Bool
    public var expenseUpdated: Bool
    public var expenseDeleted: Bool
    public var settlementRecorded: Bool
    public var tripSettled: Bool
    public var tripReopened: Bool
    public var memberJoined: Bool
    public var memberLeft: Bool

    public init(
        expenseAdded: Bool = true,
        expenseUpdated: Bool = true,
        expenseDeleted: Bool = true,
        settlementRecorded: Bool = true,
        tripSettled: Bool = true,
        tripReopened: Bool = true,
        memberJoined: Bool = true,
        memberLeft: Bool = true
    ) {
        self.expenseAdded = expenseAdded
        self.expenseUpdated = expenseUpdated
        self.expenseDeleted = expenseDeleted
        self.settlementRecorded = settlementRecorded
        self.tripSettled = tripSettled
        self.tripReopened = tripReopened
        self.memberJoined = memberJoined
        self.memberLeft = memberLeft
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        expenseAdded = try container.decodeIfPresent(Bool.self, forKey: .expenseAdded) ?? true
        expenseUpdated = try container.decodeIfPresent(Bool.self, forKey: .expenseUpdated) ?? true
        expenseDeleted = try container.decodeIfPresent(Bool.self, forKey: .expenseDeleted) ?? true
        settlementRecorded = try container.decodeIfPresent(Bool.self, forKey: .settlementRecorded) ?? true
        tripSettled = try container.decodeIfPresent(Bool.self, forKey: .tripSettled) ?? true
        tripReopened = try container.decodeIfPresent(Bool.self, forKey: .tripReopened) ?? true
        memberJoined = try container.decodeIfPresent(Bool.self, forKey: .memberJoined) ?? true
        memberLeft = try container.decodeIfPresent(Bool.self, forKey: .memberLeft) ?? true
    }

    public func isEnabled(_ event: NotificationEventType) -> Bool {
        switch event {
        case .expenseAdded: return expenseAdded
        case .expenseUpdated: return expenseUpdated
        case .expenseDeleted: return expenseDeleted
        case .settlementRecorded: return settlementRecorded
        case .tripSettled: return tripSettled
        case .tripReopened: return tripReopened
        case .memberJoined: return memberJoined
        case .memberLeft: return memberLeft
        }
    }

    public func withEvent(_ event: NotificationEventType, enabled: Bool) -> NotificationPreferences {
        var copy = self
        switch event {
        case .expenseAdded: copy.expenseAdded = enabled
        case .expenseUpdated: copy.expenseUpdated = enabled
        case .expenseDeleted: copy.expenseDeleted = enabled
        case .settlementRecorded: copy.settlementRecorded = enabled
        case .tripSettled: copy.tripSettled = enabled
        case .tripReopened: copy.tripReopened = enabled
        case .memberJoined: copy.memberJoined = enabled
        case .memberLeft: copy.memberLeft = enabled
        }
        return copy
    }

    public var enabledCount: Int {
        NotificationEventType.allCases.filter { isEnabled($0) }.count
    }

    public func toWireDictionary() -> [String: Bool] {
        var dict: [String: Bool] = [:]
        for event in NotificationEventType.allCases {
            dict[event.key] = isEnabled(event)
        }
        return dict
    }
}

public struct UserPreferences: Equatable, Codable, Sendable {
    public var userName: String
    public var userEmail: String
    public var avatarPhotoPath: String?
    public var themeMode: ThemeMode
    public var simplifyDebts: Bool
    public var defaultSplitType: SplitType
    public var pushNotificationsEnabled: Bool
    public var emailNotificationsEnabled: Bool
    public var pushNotificationPreferences: NotificationPreferences
    public var emailNotificationPreferences: NotificationPreferences

    public init(
        userName: String = "You",
        userEmail: String = "",
        avatarPhotoPath: String? = nil,
        themeMode: ThemeMode = .system,
        simplifyDebts: Bool = true,
        defaultSplitType: SplitType = .equal,
        pushNotificationsEnabled: Bool = true,
        emailNotificationsEnabled: Bool = true,
        pushNotificationPreferences: NotificationPreferences = .allEnabled,
        emailNotificationPreferences: NotificationPreferences = .allEnabled
    ) {
        self.userName = userName
        self.userEmail = userEmail
        self.avatarPhotoPath = avatarPhotoPath
        self.themeMode = themeMode
        self.simplifyDebts = simplifyDebts
        self.defaultSplitType = defaultSplitType
        self.pushNotificationsEnabled = pushNotificationsEnabled
        self.emailNotificationsEnabled = emailNotificationsEnabled
        self.pushNotificationPreferences = pushNotificationPreferences
        self.emailNotificationPreferences = emailNotificationPreferences
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        userName = try container.decodeIfPresent(String.self, forKey: .userName) ?? "You"
        userEmail = try container.decodeIfPresent(String.self, forKey: .userEmail) ?? ""
        avatarPhotoPath = try container.decodeIfPresent(String.self, forKey: .avatarPhotoPath)
        themeMode = try container.decodeIfPresent(ThemeMode.self, forKey: .themeMode) ?? .system
        simplifyDebts = try container.decodeIfPresent(Bool.self, forKey: .simplifyDebts) ?? true
        defaultSplitType = try container.decodeIfPresent(SplitType.self, forKey: .defaultSplitType) ?? .equal
        pushNotificationsEnabled = try container.decodeIfPresent(Bool.self, forKey: .pushNotificationsEnabled) ?? true
        emailNotificationsEnabled = try container.decodeIfPresent(Bool.self, forKey: .emailNotificationsEnabled) ?? true
        pushNotificationPreferences = try container.decodeIfPresent(NotificationPreferences.self, forKey: .pushNotificationPreferences) ?? .allEnabled
        emailNotificationPreferences = try container.decodeIfPresent(NotificationPreferences.self, forKey: .emailNotificationPreferences) ?? .allEnabled
    }
}

public struct SuggestedTransfer: Identifiable, Equatable, Hashable, Sendable {
    public var id: String { "\(fromMemberId)->\(toMemberId):\(amountCents):\(currency.code)" }
    public let fromMemberId: Int64
    public let fromMemberName: String
    public let toMemberId: Int64
    public let toMemberName: String
    public let amountCents: Int64
    public let involvesCurrentUser: Bool
    public let currentUserIsPayer: Bool
    public let currency: CurrencyOption

    public init(
        fromMemberId: Int64,
        fromMemberName: String,
        toMemberId: Int64,
        toMemberName: String,
        amountCents: Int64,
        involvesCurrentUser: Bool,
        currentUserIsPayer: Bool,
        currency: CurrencyOption = .eur
    ) {
        self.fromMemberId = fromMemberId
        self.fromMemberName = fromMemberName
        self.toMemberId = toMemberId
        self.toMemberName = toMemberName
        self.amountCents = amountCents
        self.involvesCurrentUser = involvesCurrentUser
        self.currentUserIsPayer = currentUserIsPayer
        self.currency = currency
    }
}

public struct FriendBalance: Identifiable, Equatable, Sendable {
    public var id: Int64 { member.id }
    public let member: Member
    public let netBalanceCents: Int64

    public init(member: Member, netBalanceCents: Int64) {
        self.member = member
        self.netBalanceCents = netBalanceCents
    }
}

public struct MemberShareDetail: Identifiable, Equatable, Hashable, Sendable {
    public var id: Int64 { member.id }
    public let member: Member
    public let owedAmountCents: Int64

    public init(member: Member, owedAmountCents: Int64) {
        self.member = member
        self.owedAmountCents = owedAmountCents
    }
}

public enum TripActivityEventType: String, CaseIterable, Codable, Sendable, Hashable {
    case tripCreated = "trip_created"
    case tripUpdated = "trip_updated"
    case currencyConverted = "currency_converted"
    case memberJoined = "member_joined"
    case memberRemoved = "member_removed"
    case memberLeft = "member_left"
    case expenseAdded = "expense_added"
    case expenseUpdated = "expense_updated"
    case expenseDeleted = "expense_deleted"
    case settlementRecorded = "settlement_recorded"
    case tripSettled = "trip_settled"
    case tripReopened = "trip_reopened"

    public var wireKey: String { rawValue }

    public static func fromWireKey(_ key: String?) -> TripActivityEventType {
        guard let trimmed = key?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else {
            return .tripUpdated
        }
        return allCases.first { $0.rawValue.caseInsensitiveCompare(trimmed) == .orderedSame } ?? .tripUpdated
    }
}

public enum TripActivityFilter: String, CaseIterable, Identifiable, Sendable, Hashable {
    case all = "All"
    case expenses = "Expenses"
    case settlements = "Settlements"
    case people = "People"
    case trip = "Trip"

    public var id: String { rawValue }
    public var label: String { rawValue }
}

public struct TripActivityLogUiModel: Identifiable, Equatable, Hashable, Sendable {
    public var id: String { syncKey }
    public let syncKey: String
    public let groupId: Int64
    public let eventType: TripActivityEventType
    public let actorName: String
    public let isCurrentUserActor: Bool
    public let headline: String
    public let detail: String
    public let amountCents: Int64?
    public let currency: CurrencyOption?
    public let relatedExpenseSyncKey: String?
    public let relatedExpenseId: Int64?
    public let createdAtEpochMs: Int64

    public init(
        syncKey: String,
        groupId: Int64,
        eventType: TripActivityEventType,
        actorName: String,
        isCurrentUserActor: Bool,
        headline: String,
        detail: String,
        amountCents: Int64? = nil,
        currency: CurrencyOption? = nil,
        relatedExpenseSyncKey: String? = nil,
        relatedExpenseId: Int64? = nil,
        createdAtEpochMs: Int64
    ) {
        self.syncKey = syncKey
        self.groupId = groupId
        self.eventType = eventType
        self.actorName = actorName
        self.isCurrentUserActor = isCurrentUserActor
        self.headline = headline
        self.detail = detail
        self.amountCents = amountCents
        self.currency = currency
        self.relatedExpenseSyncKey = relatedExpenseSyncKey
        self.relatedExpenseId = relatedExpenseId
        self.createdAtEpochMs = createdAtEpochMs
    }
}

public struct ActivityItemUiModel: Identifiable, Equatable, Hashable, Sendable {
    public let id: Int64
    public let groupId: Int64
    public let groupName: String
    public let description: String
    public let totalAmountCents: Int64
    public let currentUserDeltaCents: Int64
    public let paidByMemberId: Int64
    public let paidByName: String
    public let paidByLabel: String
    public let splitType: SplitType
    public let categoryIcon: IconKey
    public let isSettlement: Bool
    public let createdAtEpochMs: Int64
    public let notes: String
    public let shares: [MemberShareDetail]
    public let syncKey: String
    public let currency: CurrencyOption
    public let receiptPhotoPath: String?

    public init(
        id: Int64,
        groupId: Int64,
        groupName: String,
        description: String,
        totalAmountCents: Int64,
        currentUserDeltaCents: Int64,
        paidByMemberId: Int64,
        paidByName: String,
        paidByLabel: String,
        splitType: SplitType,
        categoryIcon: IconKey,
        isSettlement: Bool,
        createdAtEpochMs: Int64,
        notes: String,
        shares: [MemberShareDetail],
        syncKey: String = "",
        currency: CurrencyOption = .eur,
        receiptPhotoPath: String? = nil
    ) {
        self.id = id
        self.groupId = groupId
        self.groupName = groupName
        self.description = description
        self.totalAmountCents = totalAmountCents
        self.currentUserDeltaCents = currentUserDeltaCents
        self.paidByMemberId = paidByMemberId
        self.paidByName = paidByName
        self.paidByLabel = paidByLabel
        self.splitType = splitType
        self.categoryIcon = categoryIcon
        self.isSettlement = isSettlement
        self.createdAtEpochMs = createdAtEpochMs
        self.notes = notes
        self.shares = shares
        self.syncKey = syncKey
        self.currency = currency
        self.receiptPhotoPath = receiptPhotoPath
    }
}

public struct GroupSummary: Identifiable, Equatable, Hashable, Sendable {
    public let id: Int64
    public let name: String
    public let icon: IconKey
    public let colorTheme: GroupThemeColor
    public let members: [Member]
    public let currentUserBalanceCents: Int64
    public let expenseCount: Int
    public let shareToken: String
    public let identityMemberId: Int64
    public let identityMemberName: String
    public let isSettled: Bool
    public let latestActivityEpochMs: Int64
    public let currency: CurrencyOption
    public let simplifyDebts: Bool
    public let customPhotoPath: String?
    public let owedToYouCents: Int64
    public let youOweCents: Int64
    public let totalSpentCents: Int64
    public let youPaidCents: Int64
    public let dateRangeLabel: String
    public let isManuallySettled: Bool
    public let totalSpentByCurrency: [CurrencyOption: Int64]
    public let youPaidByCurrency: [CurrencyOption: Int64]
    public let currentUserBalancesByCurrency: [CurrencyOption: Int64]
    public let currenciesUsed: [CurrencyOption]

    public var isMultiCurrency: Bool {
        currenciesUsed.count > 1 || currenciesUsed.contains { $0 != currency }
    }

    public init(
        id: Int64,
        name: String,
        icon: IconKey,
        colorTheme: GroupThemeColor,
        members: [Member],
        currentUserBalanceCents: Int64,
        expenseCount: Int,
        shareToken: String = "",
        identityMemberId: Int64 = 1,
        identityMemberName: String = "You",
        isSettled: Bool = false,
        latestActivityEpochMs: Int64 = 0,
        currency: CurrencyOption = .eur,
        simplifyDebts: Bool = true,
        customPhotoPath: String? = nil,
        owedToYouCents: Int64 = 0,
        youOweCents: Int64 = 0,
        totalSpentCents: Int64 = 0,
        youPaidCents: Int64 = 0,
        dateRangeLabel: String = "",
        isManuallySettled: Bool = false,
        totalSpentByCurrency: [CurrencyOption: Int64] = [:],
        youPaidByCurrency: [CurrencyOption: Int64] = [:],
        currentUserBalancesByCurrency: [CurrencyOption: Int64] = [:],
        currenciesUsed: [CurrencyOption]? = nil
    ) {
        self.id = id
        self.name = name
        self.icon = icon
        self.colorTheme = colorTheme
        self.members = members
        self.currentUserBalanceCents = currentUserBalanceCents
        self.expenseCount = expenseCount
        self.shareToken = shareToken
        self.identityMemberId = identityMemberId
        self.identityMemberName = identityMemberName
        self.isSettled = isSettled
        self.latestActivityEpochMs = latestActivityEpochMs
        self.currency = currency
        self.simplifyDebts = simplifyDebts
        self.customPhotoPath = customPhotoPath
        self.owedToYouCents = owedToYouCents
        self.youOweCents = youOweCents
        self.totalSpentCents = totalSpentCents
        self.youPaidCents = youPaidCents
        self.dateRangeLabel = dateRangeLabel
        self.isManuallySettled = isManuallySettled
        self.totalSpentByCurrency = totalSpentByCurrency
        self.youPaidByCurrency = youPaidByCurrency
        self.currentUserBalancesByCurrency = currentUserBalancesByCurrency
        self.currenciesUsed = currenciesUsed ?? [currency]
    }
}

public struct GroupDetailUiModel: Identifiable, Equatable, Sendable {
    public var id: Int64 { summary.id }
    public let summary: GroupSummary
    public let memberBalances: [Int64: Int64]
    public let suggestedTransfers: [SuggestedTransfer]
    public let activities: [ActivityItemUiModel]
    public let memberBalancesByCurrency: [CurrencyOption: [Int64: Int64]]
    public let activityLogs: [TripActivityLogUiModel]

    public init(
        summary: GroupSummary,
        memberBalances: [Int64: Int64],
        suggestedTransfers: [SuggestedTransfer],
        activities: [ActivityItemUiModel],
        memberBalancesByCurrency: [CurrencyOption: [Int64: Int64]] = [:],
        activityLogs: [TripActivityLogUiModel] = []
    ) {
        self.summary = summary
        self.memberBalances = memberBalances
        self.suggestedTransfers = suggestedTransfers
        self.activities = activities
        self.memberBalancesByCurrency = memberBalancesByCurrency
        self.activityLogs = activityLogs
    }
}

public struct OxtopusUiState: Equatable, Sendable {
    public let isLoaded: Bool
    public let isCloudSyncConnected: Bool
    public let preferences: UserPreferences
    public let currentUser: Member?
    public let allMembers: [Member]
    public let groups: [GroupSummary]
    public let groupDetails: [Int64: GroupDetailUiModel]

    public init(
        isLoaded: Bool = false,
        isCloudSyncConnected: Bool = false,
        preferences: UserPreferences = UserPreferences(),
        currentUser: Member? = nil,
        allMembers: [Member] = [],
        groups: [GroupSummary] = [],
        groupDetails: [Int64: GroupDetailUiModel] = [:]
    ) {
        self.isLoaded = isLoaded
        self.isCloudSyncConnected = isCloudSyncConnected
        self.preferences = preferences
        self.currentUser = currentUser
        self.allMembers = allMembers
        self.groups = groups
        self.groupDetails = groupDetails
    }

    public var activeGroups: [GroupSummary] {
        groups.filter { !$0.isSettled }
    }

    public var settledGroups: [GroupSummary] {
        groups.filter { $0.isSettled }
    }

    public var hasUnsettledTransfers: Bool {
        groupDetails.values.contains { !$0.suggestedTransfers.isEmpty }
    }
}
