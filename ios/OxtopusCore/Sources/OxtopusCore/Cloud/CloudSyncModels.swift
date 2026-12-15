import Foundation

public struct CloudSplitDoc: Equatable, Codable, Sendable {
    public let memberSyncKey: String
    public let owedAmountCents: Int64

    public init(memberSyncKey: String, owedAmountCents: Int64) {
        self.memberSyncKey = memberSyncKey
        self.owedAmountCents = owedAmountCents
    }

    public func toDictionary() -> [String: Any] {
        [
            "memberSyncKey": memberSyncKey,
            "owedAmountCents": owedAmountCents
        ]
    }

    public static func fromDictionary(_ dict: [String: Any]) -> CloudSplitDoc? {
        let memberSyncKey = (dict["memberSyncKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !memberSyncKey.isEmpty,
              let owed = (dict["owedAmountCents"] as? NSNumber)?.int64Value else {
            return nil
        }
        return CloudSplitDoc(memberSyncKey: memberSyncKey, owedAmountCents: owed)
    }
}

public struct CloudExpenseDoc: Equatable, Codable, Sendable {
    public let syncKey: String
    public let description: String
    public let totalAmountCents: Int64
    public let paidByMemberSyncKey: String
    public let splitType: String
    public let categoryIconKey: String
    public let isSettlement: Bool
    public let createdAtEpochMs: Int64
    public let updatedAtEpochMs: Int64
    public let notes: String
    public let splits: [CloudSplitDoc]
    public let receiptPhotoStoragePath: String?
    public let deleted: Bool
    public let deletedByUid: String?
    public let deletedByName: String?
    public let actorUid: String?
    public let actorName: String?
    public let currencyCode: String?
    public let silentUpdate: Bool

    public init(
        syncKey: String,
        description: String,
        totalAmountCents: Int64,
        paidByMemberSyncKey: String,
        splitType: String,
        categoryIconKey: String,
        isSettlement: Bool,
        createdAtEpochMs: Int64,
        updatedAtEpochMs: Int64,
        notes: String = "",
        splits: [CloudSplitDoc] = [],
        receiptPhotoStoragePath: String? = nil,
        deleted: Bool = false,
        deletedByUid: String? = nil,
        deletedByName: String? = nil,
        actorUid: String? = nil,
        actorName: String? = nil,
        currencyCode: String? = nil,
        silentUpdate: Bool = false
    ) {
        self.syncKey = syncKey
        self.description = description
        self.totalAmountCents = totalAmountCents
        self.paidByMemberSyncKey = paidByMemberSyncKey
        self.splitType = splitType
        self.categoryIconKey = categoryIconKey
        self.isSettlement = isSettlement
        self.createdAtEpochMs = createdAtEpochMs
        self.updatedAtEpochMs = updatedAtEpochMs
        self.notes = notes
        self.splits = splits
        self.receiptPhotoStoragePath = receiptPhotoStoragePath
        self.deleted = deleted
        self.deletedByUid = deletedByUid
        self.deletedByName = deletedByName
        self.actorUid = actorUid
        self.actorName = actorName
        self.currencyCode = currencyCode
        self.silentUpdate = silentUpdate
    }

    public func toDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "syncKey": syncKey,
            "description": description,
            "totalAmountCents": totalAmountCents,
            "paidByMemberSyncKey": paidByMemberSyncKey,
            "splitType": splitType,
            "categoryIconKey": categoryIconKey,
            "isSettlement": isSettlement,
            "createdAtEpochMs": createdAtEpochMs,
            "updatedAtEpochMs": updatedAtEpochMs,
            "notes": notes,
            "splits": splits.map { $0.toDictionary() },
            "deleted": deleted
        ]
        dict["receiptPhotoStoragePath"] = receiptPhotoStoragePath ?? NSNull()
        dict["deletedByUid"] = deletedByUid ?? NSNull()
        dict["deletedByName"] = deletedByName ?? NSNull()
        dict["actorUid"] = actorUid ?? NSNull()
        dict["actorName"] = actorName ?? NSNull()
        if let currencyCode, !currencyCode.isEmpty {
            dict["currencyCode"] = currencyCode
        }
        if silentUpdate {
            dict["silentUpdate"] = true
        }
        return dict
    }

    public static func fromDictionary(_ dict: [String: Any], fallbackSyncKey: String = "") -> CloudExpenseDoc? {
        let rawSync = (dict["syncKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let syncKey = rawSync.isEmpty ? fallbackSyncKey : rawSync
        guard !syncKey.isEmpty else { return nil }

        let paidBy = (dict["paidByMemberSyncKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !paidBy.isEmpty else { return nil }

        let description = (dict["description"] as? String) ?? ""
        let totalAmountCents = (dict["totalAmountCents"] as? NSNumber)?.int64Value ?? 0
        let rawSplitType = (dict["splitType"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let splitType = rawSplitType.isEmpty ? "EQUAL" : rawSplitType
        let rawIcon = (dict["categoryIconKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let categoryIconKey = rawIcon.isEmpty ? "RECEIPT" : rawIcon
        let isSettlement = (dict["isSettlement"] as? Bool) ?? false
        let createdAt = (dict["createdAtEpochMs"] as? NSNumber)?.int64Value ?? 0
        let updatedAt = (dict["updatedAtEpochMs"] as? NSNumber)?.int64Value ?? createdAt
        let notes = (dict["notes"] as? String) ?? ""
        let rawSplits = (dict["splits"] as? [[String: Any]]) ?? []
        let splits = rawSplits.compactMap { CloudSplitDoc.fromDictionary($0) }

        return CloudExpenseDoc(
            syncKey: syncKey,
            description: description,
            totalAmountCents: totalAmountCents,
            paidByMemberSyncKey: paidBy,
            splitType: splitType,
            categoryIconKey: categoryIconKey,
            isSettlement: isSettlement,
            createdAtEpochMs: createdAt,
            updatedAtEpochMs: updatedAt,
            notes: notes,
            splits: splits,
            receiptPhotoStoragePath: nonBlankString(dict["receiptPhotoStoragePath"]),
            deleted: (dict["deleted"] as? Bool) ?? false,
            deletedByUid: nonBlankString(dict["deletedByUid"]),
            deletedByName: nonBlankString(dict["deletedByName"]),
            actorUid: nonBlankString(dict["actorUid"]),
            actorName: nonBlankString(dict["actorName"]),
            currencyCode: nonBlankString(dict["currencyCode"])
        )
    }
}

public struct CloudMemberDoc: Equatable, Codable, Sendable {
    public let syncKey: String
    public let name: String
    public let avatarColorKey: String
    public let avatarStoragePath: String?
    public let claimedByUid: String?
    public let leftTrip: Bool
    public let updatedAtEpochMs: Int64

    public init(
        syncKey: String,
        name: String,
        avatarColorKey: String = "SAND",
        avatarStoragePath: String? = nil,
        claimedByUid: String? = nil,
        leftTrip: Bool = false,
        updatedAtEpochMs: Int64 = 0
    ) {
        self.syncKey = syncKey
        self.name = name
        self.avatarColorKey = avatarColorKey
        self.avatarStoragePath = avatarStoragePath
        self.claimedByUid = claimedByUid
        self.leftTrip = leftTrip
        self.updatedAtEpochMs = updatedAtEpochMs
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        syncKey = try container.decode(String.self, forKey: .syncKey)
        name = try container.decode(String.self, forKey: .name)
        avatarColorKey = try container.decodeIfPresent(String.self, forKey: .avatarColorKey) ?? "SAND"
        avatarStoragePath = try container.decodeIfPresent(String.self, forKey: .avatarStoragePath)
        claimedByUid = try container.decodeIfPresent(String.self, forKey: .claimedByUid)
        leftTrip = try container.decodeIfPresent(Bool.self, forKey: .leftTrip) ?? false
        updatedAtEpochMs = try container.decodeIfPresent(Int64.self, forKey: .updatedAtEpochMs) ?? 0
    }

    public func toDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "syncKey": syncKey,
            "name": name,
            "avatarColorKey": avatarColorKey,
            "leftTrip": leftTrip,
            "updatedAtEpochMs": updatedAtEpochMs
        ]
        dict["avatarStoragePath"] = avatarStoragePath ?? NSNull()
        if let claimedByUid {
            dict["claimedByUid"] = claimedByUid
        }
        return dict
    }

    public static func fromDictionary(_ dict: [String: Any], fallbackSyncKey: String = "") -> CloudMemberDoc? {
        let rawSync = (dict["syncKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let syncKey = rawSync.isEmpty ? fallbackSyncKey : rawSync
        guard !syncKey.isEmpty else { return nil }

        let rawName = (dict["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let name = rawName.isEmpty ? "Friend" : rawName
        let rawColor = (dict["avatarColorKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let color = rawColor.isEmpty ? "SAND" : rawColor
        let updatedAt = (dict["updatedAtEpochMs"] as? NSNumber)?.int64Value ?? 0

        return CloudMemberDoc(
            syncKey: syncKey,
            name: name,
            avatarColorKey: color,
            avatarStoragePath: nonBlankString(dict["avatarStoragePath"]),
            claimedByUid: nonBlankString(dict["claimedByUid"]),
            leftTrip: (dict["leftTrip"] as? Bool) ?? false,
            updatedAtEpochMs: updatedAt
        )
    }
}

public struct CloudTripDoc: Equatable, Codable, Sendable {
    public let shareToken: String
    public let name: String
    public let iconKey: String
    public let colorKey: String
    public let currencyCode: String
    public let simplifyDebts: Bool
    public let isManuallySettled: Bool
    public let coverPhotoStoragePath: String?
    public let createdAtEpochMs: Int64
    public let updatedAtEpochMs: Int64
    public let memberUids: [String]
    public let lastActorUid: String?
    public let lastActorName: String?

    public init(
        shareToken: String,
        name: String,
        iconKey: String,
        colorKey: String,
        currencyCode: String,
        simplifyDebts: Bool,
        isManuallySettled: Bool,
        coverPhotoStoragePath: String? = nil,
        createdAtEpochMs: Int64,
        updatedAtEpochMs: Int64,
        memberUids: [String] = [],
        lastActorUid: String? = nil,
        lastActorName: String? = nil
    ) {
        self.shareToken = shareToken
        self.name = name
        self.iconKey = iconKey
        self.colorKey = colorKey
        self.currencyCode = currencyCode
        self.simplifyDebts = simplifyDebts
        self.isManuallySettled = isManuallySettled
        self.coverPhotoStoragePath = coverPhotoStoragePath
        self.createdAtEpochMs = createdAtEpochMs
        self.updatedAtEpochMs = updatedAtEpochMs
        self.memberUids = memberUids
        self.lastActorUid = lastActorUid
        self.lastActorName = lastActorName
    }

    public func toDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "shareToken": shareToken,
            "name": name,
            "iconKey": iconKey,
            "colorKey": colorKey,
            "currencyCode": currencyCode,
            "simplifyDebts": simplifyDebts,
            "isManuallySettled": isManuallySettled,
            "createdAtEpochMs": createdAtEpochMs,
            "updatedAtEpochMs": updatedAtEpochMs,
            "memberUids": memberUids
        ]
        dict["coverPhotoStoragePath"] = coverPhotoStoragePath ?? NSNull()
        dict["lastActorUid"] = lastActorUid ?? NSNull()
        dict["lastActorName"] = lastActorName ?? NSNull()
        return dict
    }

    public func toUpdateDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "shareToken": shareToken,
            "name": name,
            "iconKey": iconKey,
            "colorKey": colorKey,
            "currencyCode": currencyCode,
            "simplifyDebts": simplifyDebts,
            "isManuallySettled": isManuallySettled,
            "updatedAtEpochMs": updatedAtEpochMs
        ]
        dict["coverPhotoStoragePath"] = coverPhotoStoragePath ?? NSNull()
        dict["lastActorUid"] = lastActorUid ?? NSNull()
        dict["lastActorName"] = lastActorName ?? NSNull()
        return dict
    }

    public static func fromDictionary(_ dict: [String: Any], fallbackShareToken: String = "") -> CloudTripDoc? {
        let rawToken = (dict["shareToken"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let shareToken = rawToken.isEmpty ? fallbackShareToken : rawToken
        guard !shareToken.isEmpty else { return nil }

        let rawName = (dict["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let name = rawName.isEmpty ? "Shared trip" : rawName
        let rawIcon = (dict["iconKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let iconKey = rawIcon.isEmpty ? "PLANE" : rawIcon
        let rawColor = (dict["colorKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let colorKey = rawColor.isEmpty ? "MINT" : rawColor
        let rawCurrency = (dict["currencyCode"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let currencyCode = rawCurrency.isEmpty ? "EUR" : rawCurrency
        let simplifyDebts = (dict["simplifyDebts"] as? Bool) ?? true
        let isManuallySettled = (dict["isManuallySettled"] as? Bool) ?? false
        let createdAt = (dict["createdAtEpochMs"] as? NSNumber)?.int64Value ?? 0
        let updatedAt = (dict["updatedAtEpochMs"] as? NSNumber)?.int64Value ?? createdAt
        let rawUids = (dict["memberUids"] as? [String]) ?? []
        let memberUids = rawUids.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

        return CloudTripDoc(
            shareToken: shareToken,
            name: name,
            iconKey: iconKey,
            colorKey: colorKey,
            currencyCode: currencyCode,
            simplifyDebts: simplifyDebts,
            isManuallySettled: isManuallySettled,
            coverPhotoStoragePath: nonBlankString(dict["coverPhotoStoragePath"]),
            createdAtEpochMs: createdAt,
            updatedAtEpochMs: updatedAt,
            memberUids: memberUids,
            lastActorUid: nonBlankString(dict["lastActorUid"]),
            lastActorName: nonBlankString(dict["lastActorName"])
        )
    }
}

public struct CloudActivityLogDoc: Equatable, Codable, Sendable {
    public let syncKey: String
    public let eventType: String
    public let actorMemberSyncKey: String?
    public let actorUid: String?
    public let actorName: String
    public let title: String
    public let detail: String
    public let amountCents: Int64?
    public let currencyCode: String?
    public let relatedExpenseSyncKey: String?
    public let createdAtEpochMs: Int64

    public init(
        syncKey: String,
        eventType: String,
        actorMemberSyncKey: String? = nil,
        actorUid: String? = nil,
        actorName: String,
        title: String,
        detail: String = "",
        amountCents: Int64? = nil,
        currencyCode: String? = nil,
        relatedExpenseSyncKey: String? = nil,
        createdAtEpochMs: Int64
    ) {
        self.syncKey = syncKey
        self.eventType = eventType
        self.actorMemberSyncKey = actorMemberSyncKey
        self.actorUid = actorUid
        self.actorName = actorName
        self.title = title
        self.detail = detail
        self.amountCents = amountCents
        self.currencyCode = currencyCode
        self.relatedExpenseSyncKey = relatedExpenseSyncKey
        self.createdAtEpochMs = createdAtEpochMs
    }

    public func toDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "syncKey": syncKey,
            "eventType": eventType,
            "actorName": actorName,
            "title": title,
            "detail": detail,
            "createdAtEpochMs": createdAtEpochMs
        ]
        dict["actorMemberSyncKey"] = actorMemberSyncKey ?? NSNull()
        dict["actorUid"] = actorUid ?? NSNull()
        dict["amountCents"] = amountCents ?? NSNull()
        dict["currencyCode"] = currencyCode ?? NSNull()
        dict["relatedExpenseSyncKey"] = relatedExpenseSyncKey ?? NSNull()
        return dict
    }

    public static func fromDictionary(_ dict: [String: Any], fallbackSyncKey: String = "") -> CloudActivityLogDoc? {
        let rawSync = (dict["syncKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let syncKey = rawSync.isEmpty ? fallbackSyncKey : rawSync
        guard !syncKey.isEmpty else { return nil }

        let eventType = (dict["eventType"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !eventType.isEmpty else { return nil }

        let actorName = (dict["actorName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let title = (dict["title"] as? String) ?? ""
        let detail = (dict["detail"] as? String) ?? ""
        let amountCents = (dict["amountCents"] as? NSNumber)?.int64Value
        let createdAtEpochMs = (dict["createdAtEpochMs"] as? NSNumber)?.int64Value ?? 0

        return CloudActivityLogDoc(
            syncKey: syncKey,
            eventType: eventType,
            actorMemberSyncKey: nonBlankString(dict["actorMemberSyncKey"]),
            actorUid: nonBlankString(dict["actorUid"]),
            actorName: actorName,
            title: title,
            detail: detail,
            amountCents: amountCents,
            currencyCode: nonBlankString(dict["currencyCode"]),
            relatedExpenseSyncKey: nonBlankString(dict["relatedExpenseSyncKey"]),
            createdAtEpochMs: createdAtEpochMs
        )
    }
}

public struct CloudTripSnapshot: Equatable, Sendable {
    public let trip: CloudTripDoc
    public let members: [CloudMemberDoc]
    public let expenses: [CloudExpenseDoc]
    public let activityLogs: [CloudActivityLogDoc]

    public init(
        trip: CloudTripDoc,
        members: [CloudMemberDoc],
        expenses: [CloudExpenseDoc],
        activityLogs: [CloudActivityLogDoc] = []
    ) {
        self.trip = trip
        self.members = members
        self.expenses = expenses
        self.activityLogs = activityLogs
    }
}

public struct CloudUserProfile: Equatable, Sendable {
    public let uid: String
    public let displayName: String
    public let email: String
    public let avatarStoragePath: String?
    public let pushNotificationsEnabled: Bool
    public let emailNotificationsEnabled: Bool
    public let pushNotificationPreferences: [String: Bool]
    public let emailNotificationPreferences: [String: Bool]
    public let updatedAtEpochMs: Int64

    public init(
        uid: String,
        displayName: String,
        email: String,
        avatarStoragePath: String? = nil,
        pushNotificationsEnabled: Bool = true,
        emailNotificationsEnabled: Bool = true,
        pushNotificationPreferences: [String: Bool] = [:],
        emailNotificationPreferences: [String: Bool] = [:],
        updatedAtEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) {
        self.uid = uid
        self.displayName = displayName
        self.email = email
        self.avatarStoragePath = avatarStoragePath
        self.pushNotificationsEnabled = pushNotificationsEnabled
        self.emailNotificationsEnabled = emailNotificationsEnabled
        self.pushNotificationPreferences = pushNotificationPreferences
        self.emailNotificationPreferences = emailNotificationPreferences
        self.updatedAtEpochMs = updatedAtEpochMs
    }

    public func toDictionary() -> [String: Any] {
        var dict: [String: Any] = [
            "uid": uid,
            "displayName": String(displayName.prefix(100)),
            "email": String(email.trimmingCharacters(in: .whitespacesAndNewlines).prefix(254)),
            "pushNotificationsEnabled": pushNotificationsEnabled,
            "emailNotificationsEnabled": emailNotificationsEnabled,
            "pushNotificationPreferences": pushNotificationPreferences,
            "emailNotificationPreferences": emailNotificationPreferences,
            "updatedAtEpochMs": updatedAtEpochMs
        ]
        dict["avatarStoragePath"] = avatarStoragePath ?? NSNull()
        return dict
    }
}

public enum CloudStoragePaths {
    public static let maxAvatarBytes = 512 * 1024
    public static let maxCoverBytes = 1024 * 1024
    public static let maxReceiptBytes = 2 * 1024 * 1024

    public static func coverPath(shareToken: String, fileId: String) -> String {
        "trips/\(shareToken)/cover/\(fileId).jpg"
    }

    public static func receiptPath(shareToken: String, expenseSyncKey: String, fileId: String) -> String {
        "trips/\(shareToken)/receipts/\(expenseSyncKey)/\(fileId).jpg"
    }

    public static func avatarPath(uid: String, fileId: String) -> String {
        "users/\(uid)/avatar/\(fileId).jpg"
    }
}

private func nonBlankString(_ value: Any?) -> String? {
    guard let s = value as? String else { return nil }
    let trimmed = s.trimmingCharacters(in: .whitespacesAndNewlines)
    return trimmed.isEmpty ? nil : trimmed
}
