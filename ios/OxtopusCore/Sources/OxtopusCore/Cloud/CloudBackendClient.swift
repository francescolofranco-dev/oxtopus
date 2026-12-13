import Foundation

public enum JoinTripResult: Equatable, Sendable {
    case success(CloudTripSnapshot)
    case notFound
    case error(String?)
}

public protocol CloudBackendClient: Sendable {
    var isAvailable: Bool { get }
    func ensureSignedIn() async -> String?
    func getCurrentFcmToken() async -> String?
    func syncUserProfile(_ profile: CloudUserProfile) async
    func registerFcmToken(uid: String, token: String) async
    func tripExists(shareToken: String) async -> Bool?
    func pushTripSnapshot(_ snapshot: CloudTripSnapshot, actorUid: String) async
    func pushTripMetadata(_ trip: CloudTripDoc, actorUid: String) async
    func upsertMember(shareToken: String, member: CloudMemberDoc) async
    func clearMemberClaim(shareToken: String, memberSyncKey: String) async
    func removeMember(shareToken: String, memberSyncKey: String) async
    func pushExpense(shareToken: String, expense: CloudExpenseDoc) async
    func pushActivityLog(shareToken: String, log: CloudActivityLogDoc) async
    func softDeleteExpense(
        shareToken: String,
        expense: CloudExpenseDoc,
        actorUid: String,
        actorName: String
    ) async
    func joinTrip(
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: String,
        newMemberSyncKey: String?
    ) async -> JoinTripResult
    func leaveTrip(shareToken: String) async
    func deleteTrip(shareToken: String) async
    func uploadCompressedPhoto(storagePath: String, jpegBytes: Data) async -> Bool
    func downloadPhotoToFile(storagePath: String, targetURL: URL) async -> Bool
    func observeTrip(shareToken: String) -> AsyncStream<CloudTripSnapshot>
}

public final class NoopCloudBackendClient: CloudBackendClient, @unchecked Sendable {
    public init() {}
    public var isAvailable: Bool { false }
    public func ensureSignedIn() async -> String? { nil }
    public func getCurrentFcmToken() async -> String? { nil }
    public func syncUserProfile(_ profile: CloudUserProfile) async {}
    public func registerFcmToken(uid: String, token: String) async {}
    public func tripExists(shareToken: String) async -> Bool? { nil }
    public func pushTripSnapshot(_ snapshot: CloudTripSnapshot, actorUid: String) async {}
    public func pushTripMetadata(_ trip: CloudTripDoc, actorUid: String) async {}
    public func upsertMember(shareToken: String, member: CloudMemberDoc) async {}
    public func clearMemberClaim(shareToken: String, memberSyncKey: String) async {}
    public func removeMember(shareToken: String, memberSyncKey: String) async {}
    public func pushExpense(shareToken: String, expense: CloudExpenseDoc) async {}
    public func pushActivityLog(shareToken: String, log: CloudActivityLogDoc) async {}
    public func softDeleteExpense(shareToken: String, expense: CloudExpenseDoc, actorUid: String, actorName: String) async {}
    public func joinTrip(shareToken: String, claimedMemberSyncKey: String?, newMemberName: String?, newMemberColor: String, newMemberSyncKey: String?) async -> JoinTripResult { .error(nil) }
    public func leaveTrip(shareToken: String) async {}
    public func deleteTrip(shareToken: String) async {}
    public func uploadCompressedPhoto(storagePath: String, jpegBytes: Data) async -> Bool { false }
    public func downloadPhotoToFile(storagePath: String, targetURL: URL) async -> Bool { false }
    public func observeTrip(shareToken: String) -> AsyncStream<CloudTripSnapshot> {
        AsyncStream { continuation in continuation.finish() }
    }
}
