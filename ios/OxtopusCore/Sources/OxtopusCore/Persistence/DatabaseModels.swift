import Foundation

public struct MemberRecord: Codable, Equatable, Sendable {
    public var id: Int64
    public var name: String
    public var isCurrentUser: Bool
    public var avatarColorKey: String
    public var syncKey: String
    public var avatarPhotoPath: String?
    public var avatarStoragePath: String?

    public init(
        id: Int64,
        name: String,
        isCurrentUser: Bool,
        avatarColorKey: String = "SAND",
        syncKey: String = "",
        avatarPhotoPath: String? = nil,
        avatarStoragePath: String? = nil
    ) {
        self.id = id
        self.name = name
        self.isCurrentUser = isCurrentUser
        self.avatarColorKey = avatarColorKey
        self.syncKey = syncKey
        self.avatarPhotoPath = avatarPhotoPath
        self.avatarStoragePath = avatarStoragePath
    }
}

public struct ExpenseGroupRecord: Codable, Equatable, Sendable {
    public var id: Int64
    public var name: String
    public var iconKey: String
    public var colorKey: String
    public var createdAtEpochMs: Int64
    public var shareToken: String
    public var identityMemberId: Int64?
    public var currencyCode: String
    public var simplifyDebts: Bool
    public var customPhotoPath: String?
    public var coverPhotoStoragePath: String?
    public var isManuallySettled: Bool
    public var updatedAtEpochMs: Int64
    public var memberIds: [Int64]

    public init(
        id: Int64,
        name: String,
        iconKey: String,
        colorKey: String,
        createdAtEpochMs: Int64,
        shareToken: String,
        identityMemberId: Int64?,
        currencyCode: String,
        simplifyDebts: Bool,
        customPhotoPath: String? = nil,
        coverPhotoStoragePath: String? = nil,
        isManuallySettled: Bool = false,
        updatedAtEpochMs: Int64,
        memberIds: [Int64]
    ) {
        self.id = id
        self.name = name
        self.iconKey = iconKey
        self.colorKey = colorKey
        self.createdAtEpochMs = createdAtEpochMs
        self.shareToken = shareToken
        self.identityMemberId = identityMemberId
        self.currencyCode = currencyCode
        self.simplifyDebts = simplifyDebts
        self.customPhotoPath = customPhotoPath
        self.coverPhotoStoragePath = coverPhotoStoragePath
        self.isManuallySettled = isManuallySettled
        self.updatedAtEpochMs = updatedAtEpochMs
        self.memberIds = memberIds
    }
}

public struct ExpenseSplitRecord: Codable, Equatable, Sendable {
    public var memberId: Int64
    public var owedAmountCents: Int64

    public init(memberId: Int64, owedAmountCents: Int64) {
        self.memberId = memberId
        self.owedAmountCents = owedAmountCents
    }
}

public struct ExpenseRecord: Codable, Equatable, Sendable {
    public var id: Int64
    public var groupId: Int64
    public var description: String
    public var totalAmountCents: Int64
    public var paidByMemberId: Int64
    public var splitType: String
    public var categoryIconKey: String
    public var isSettlement: Bool
    public var createdAtEpochMs: Int64
    public var notes: String
    public var syncKey: String
    public var receiptPhotoPath: String?
    public var receiptPhotoStoragePath: String?
    public var updatedAtEpochMs: Int64
    public var currencyCode: String?
    public var splits: [ExpenseSplitRecord]

    public init(
        id: Int64,
        groupId: Int64,
        description: String,
        totalAmountCents: Int64,
        paidByMemberId: Int64,
        splitType: String,
        categoryIconKey: String,
        isSettlement: Bool,
        createdAtEpochMs: Int64,
        notes: String = "",
        syncKey: String,
        receiptPhotoPath: String? = nil,
        receiptPhotoStoragePath: String? = nil,
        updatedAtEpochMs: Int64,
        currencyCode: String? = nil,
        splits: [ExpenseSplitRecord]
    ) {
        self.id = id
        self.groupId = groupId
        self.description = description
        self.totalAmountCents = totalAmountCents
        self.paidByMemberId = paidByMemberId
        self.splitType = splitType
        self.categoryIconKey = categoryIconKey
        self.isSettlement = isSettlement
        self.createdAtEpochMs = createdAtEpochMs
        self.notes = notes
        self.syncKey = syncKey
        self.receiptPhotoPath = receiptPhotoPath
        self.receiptPhotoStoragePath = receiptPhotoStoragePath
        self.updatedAtEpochMs = updatedAtEpochMs
        self.currencyCode = currencyCode
        self.splits = splits
    }
}

public struct UserPreferencesRecord: Codable, Equatable, Sendable {
    public var userName: String
    public var userEmail: String
    public var currencyCode: String
    public var themeMode: String
    public var simplifyDebts: Bool
    public var avatarPhotoPath: String?
    public var avatarStoragePath: String?
    public var defaultSplitType: String
    public var pushNotificationsEnabled: Bool
    public var emailNotificationsEnabled: Bool
    public var pushNotificationPreferences: NotificationPreferences
    public var emailNotificationPreferences: NotificationPreferences

    public init(
        userName: String = "You",
        userEmail: String = "",
        currencyCode: String = "EUR",
        themeMode: String = "SYSTEM",
        simplifyDebts: Bool = true,
        avatarPhotoPath: String? = nil,
        avatarStoragePath: String? = nil,
        defaultSplitType: String = "EQUAL",
        pushNotificationsEnabled: Bool = true,
        emailNotificationsEnabled: Bool = true,
        pushNotificationPreferences: NotificationPreferences = .allEnabled,
        emailNotificationPreferences: NotificationPreferences = .allEnabled
    ) {
        self.userName = userName
        self.userEmail = userEmail
        self.currencyCode = currencyCode
        self.themeMode = themeMode
        self.simplifyDebts = simplifyDebts
        self.avatarPhotoPath = avatarPhotoPath
        self.avatarStoragePath = avatarStoragePath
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
        currencyCode = try container.decodeIfPresent(String.self, forKey: .currencyCode) ?? "EUR"
        themeMode = try container.decodeIfPresent(String.self, forKey: .themeMode) ?? "SYSTEM"
        simplifyDebts = try container.decodeIfPresent(Bool.self, forKey: .simplifyDebts) ?? true
        avatarPhotoPath = try container.decodeIfPresent(String.self, forKey: .avatarPhotoPath)
        avatarStoragePath = try container.decodeIfPresent(String.self, forKey: .avatarStoragePath)
        defaultSplitType = try container.decodeIfPresent(String.self, forKey: .defaultSplitType) ?? "EQUAL"
        pushNotificationsEnabled = try container.decodeIfPresent(Bool.self, forKey: .pushNotificationsEnabled) ?? true
        emailNotificationsEnabled = try container.decodeIfPresent(Bool.self, forKey: .emailNotificationsEnabled) ?? true
        pushNotificationPreferences = try container.decodeIfPresent(NotificationPreferences.self, forKey: .pushNotificationPreferences) ?? .allEnabled
        emailNotificationPreferences = try container.decodeIfPresent(NotificationPreferences.self, forKey: .emailNotificationPreferences) ?? .allEnabled
    }
}

public struct TripActivityLogRecord: Codable, Equatable, Sendable {
    public var id: Int64
    public var groupId: Int64
    public var syncKey: String
    public var eventType: String
    public var actorMemberSyncKey: String?
    public var actorName: String
    public var title: String
    public var detail: String
    public var amountCents: Int64?
    public var currencyCode: String?
    public var relatedExpenseSyncKey: String?
    public var createdAtEpochMs: Int64

    public init(
        id: Int64,
        groupId: Int64,
        syncKey: String,
        eventType: String,
        actorMemberSyncKey: String? = nil,
        actorName: String,
        title: String,
        detail: String = "",
        amountCents: Int64? = nil,
        currencyCode: String? = nil,
        relatedExpenseSyncKey: String? = nil,
        createdAtEpochMs: Int64
    ) {
        self.id = id
        self.groupId = groupId
        self.syncKey = syncKey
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

public struct OxtopusDatabaseSnapshot: Codable, Equatable, Sendable {
    public var nextMemberId: Int64
    public var nextGroupId: Int64
    public var nextExpenseId: Int64
    public var nextActivityLogId: Int64
    public var members: [MemberRecord]
    public var groups: [ExpenseGroupRecord]
    public var expenses: [ExpenseRecord]
    public var activityLogs: [TripActivityLogRecord]
    public var preferences: UserPreferencesRecord

    public init(
        nextMemberId: Int64 = 1,
        nextGroupId: Int64 = 1,
        nextExpenseId: Int64 = 1,
        nextActivityLogId: Int64 = 1,
        members: [MemberRecord] = [],
        groups: [ExpenseGroupRecord] = [],
        expenses: [ExpenseRecord] = [],
        activityLogs: [TripActivityLogRecord] = [],
        preferences: UserPreferencesRecord = UserPreferencesRecord()
    ) {
        self.nextMemberId = nextMemberId
        self.nextGroupId = nextGroupId
        self.nextExpenseId = nextExpenseId
        self.nextActivityLogId = nextActivityLogId
        self.members = members
        self.groups = groups
        self.expenses = expenses
        self.activityLogs = activityLogs
        self.preferences = preferences
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        nextMemberId = try container.decodeIfPresent(Int64.self, forKey: .nextMemberId) ?? 1
        nextGroupId = try container.decodeIfPresent(Int64.self, forKey: .nextGroupId) ?? 1
        nextExpenseId = try container.decodeIfPresent(Int64.self, forKey: .nextExpenseId) ?? 1
        nextActivityLogId = try container.decodeIfPresent(Int64.self, forKey: .nextActivityLogId) ?? 1
        members = try container.decodeIfPresent([MemberRecord].self, forKey: .members) ?? []
        groups = try container.decodeIfPresent([ExpenseGroupRecord].self, forKey: .groups) ?? []
        expenses = try container.decodeIfPresent([ExpenseRecord].self, forKey: .expenses) ?? []
        activityLogs = try container.decodeIfPresent([TripActivityLogRecord].self, forKey: .activityLogs) ?? []
        preferences = try container.decodeIfPresent(UserPreferencesRecord.self, forKey: .preferences) ?? UserPreferencesRecord()
    }
}
