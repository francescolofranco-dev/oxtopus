import Foundation
import os
import OxtopusCore

#if canImport(FirebaseCore)
import FirebaseCore
#endif
#if canImport(FirebaseAuth)
import FirebaseAuth
#endif
#if canImport(FirebaseFirestore)
import FirebaseFirestore
#endif
#if canImport(FirebaseFunctions)
import FirebaseFunctions
#endif
#if canImport(FirebaseMessaging)
import FirebaseMessaging
#endif
#if canImport(FirebaseStorage)
import FirebaseStorage
#endif

final class FirebaseCloudBackendClient: CloudBackendClient, @unchecked Sendable {

    private static let logger = Logger(subsystem: "dev.lofrancolabs.oxtopus", category: "OxtopusSync")
    private static let functionsRegion = "us-central1"
    private static let collectionUsers = "users"
    private static let collectionTrips = "trips"
    private static let subcollectionMembers = "members"
    private static let subcollectionExpenses = "expenses"
    private static let subcollectionActivity = "activity"

    var isAvailable: Bool {
        #if canImport(FirebaseCore)
        return FirebaseApp.app() != nil
        #else
        return false
        #endif
    }

    func ensureSignedIn() async -> String? {
        #if canImport(FirebaseAuth)
        guard isAvailable else { return nil }
        let auth = Auth.auth()
        if let uid = auth.currentUser?.uid {
            return uid
        }
        do {
            let result = try await auth.signInAnonymously()
            return result.user.uid
        } catch {
            Self.logger.warning("ensureSignedIn failed: \(error.localizedDescription, privacy: .public)")
            return nil
        }
        #else
        return nil
        #endif
    }

    func getCurrentFcmToken() async -> String? {
        #if canImport(FirebaseMessaging)
        guard isAvailable else { return nil }
        do {
            let token = try await Messaging.messaging().token()
            return token.isEmpty ? nil : token
        } catch {
            Self.logger.warning("getCurrentFcmToken failed: \(error.localizedDescription, privacy: .public)")
            return nil
        }
        #else
        return nil
        #endif
    }

    func syncUserProfile(_ profile: CloudUserProfile) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionUsers)
                .document(profile.uid)
                .setData(profile.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("syncUserProfile failed for uid=\(profile.uid, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func registerFcmToken(uid: String, token: String) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable, !token.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
        do {
            let now = Int64(Date().timeIntervalSince1970 * 1000.0)
            try await Firestore.firestore()
                .collection(Self.collectionUsers)
                .document(uid)
                .setData([
                    "uid": uid,
                    "fcmTokens": FieldValue.arrayUnion([token]),
                    "updatedAtEpochMs": now
                ], merge: true)
        } catch {
            Self.logger.warning("registerFcmToken failed for uid=\(uid, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func pushTripSnapshot(_ snapshot: CloudTripSnapshot, actorUid: String) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        let db = Firestore.firestore()
        let tripRef = db.collection(Self.collectionTrips).document(snapshot.trip.shareToken)
        do {
            let existingSnap: DocumentSnapshot?
            do {
                existingSnap = try await tripRef.getDocument()
            } catch {
                Self.logger.warning("pushTripSnapshot getDocument failed for \(snapshot.trip.shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
                existingSnap = nil
            }
            var mergedUids: [String]
            if let existingSnap, existingSnap.exists, let existing = existingSnap.data()?["memberUids"] as? [String] {
                mergedUids = existing
                if !mergedUids.contains(actorUid) {
                    mergedUids.append(actorUid)
                }
            } else {
                mergedUids = [actorUid]
            }

            let updatedTrip = CloudTripDoc(
                shareToken: snapshot.trip.shareToken,
                name: snapshot.trip.name,
                iconKey: snapshot.trip.iconKey,
                colorKey: snapshot.trip.colorKey,
                currencyCode: snapshot.trip.currencyCode,
                simplifyDebts: snapshot.trip.simplifyDebts,
                isManuallySettled: snapshot.trip.isManuallySettled,
                coverPhotoStoragePath: snapshot.trip.coverPhotoStoragePath,
                createdAtEpochMs: snapshot.trip.createdAtEpochMs,
                updatedAtEpochMs: snapshot.trip.updatedAtEpochMs,
                memberUids: mergedUids,
                lastActorUid: snapshot.trip.lastActorUid,
                lastActorName: snapshot.trip.lastActorName
            )

            try await tripRef.setData(updatedTrip.toDictionary(), merge: true)

            var writeOps: [(DocumentReference, [String: Any])] = []
            for member in snapshot.members {
                writeOps.append((tripRef.collection(Self.subcollectionMembers).document(member.syncKey), member.toDictionary()))
            }
            for expense in snapshot.expenses {
                writeOps.append((tripRef.collection(Self.subcollectionExpenses).document(expense.syncKey), expense.toDictionary()))
            }
            for log in snapshot.activityLogs {
                writeOps.append((tripRef.collection(Self.subcollectionActivity).document(log.syncKey), log.toDictionary()))
            }
            var offset = 0
            while offset < writeOps.count {
                let end = min(offset + 400, writeOps.count)
                let batch = db.batch()
                for i in offset..<end {
                    let (ref, data) = writeOps[i]
                    batch.setData(data, forDocument: ref, merge: true)
                }
                try await batch.commit()
                offset = end
            }
        } catch {
            Self.logger.warning("pushTripSnapshot failed for \(snapshot.trip.shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func pushTripMetadata(_ trip: CloudTripDoc, actorUid: String) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        let tripRef = Firestore.firestore().collection(Self.collectionTrips).document(trip.shareToken)
        do {
            let existingSnap: DocumentSnapshot?
            do {
                existingSnap = try await tripRef.getDocument()
            } catch {
                Self.logger.warning("pushTripMetadata getDocument failed for \(trip.shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
                existingSnap = nil
            }
            var mergedUids: [String]
            if let existingSnap, existingSnap.exists, let existing = existingSnap.data()?["memberUids"] as? [String] {
                mergedUids = existing
                if !mergedUids.contains(actorUid) {
                    mergedUids.append(actorUid)
                }
            } else {
                mergedUids = [actorUid]
            }
            let updatedTrip = CloudTripDoc(
                shareToken: trip.shareToken,
                name: trip.name,
                iconKey: trip.iconKey,
                colorKey: trip.colorKey,
                currencyCode: trip.currencyCode,
                simplifyDebts: trip.simplifyDebts,
                isManuallySettled: trip.isManuallySettled,
                coverPhotoStoragePath: trip.coverPhotoStoragePath,
                createdAtEpochMs: trip.createdAtEpochMs,
                updatedAtEpochMs: trip.updatedAtEpochMs,
                memberUids: mergedUids,
                lastActorUid: trip.lastActorUid,
                lastActorName: trip.lastActorName
            )
            try await tripRef.setData(updatedTrip.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("pushTripMetadata failed for \(trip.shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func upsertMember(shareToken: String, member: CloudMemberDoc) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .collection(Self.subcollectionMembers)
                .document(member.syncKey)
                .setData(member.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("upsertMember failed for \(shareToken, privacy: .public)/\(member.syncKey, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func removeMember(shareToken: String, memberSyncKey: String) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .collection(Self.subcollectionMembers)
                .document(memberSyncKey)
                .delete()
        } catch {
            Self.logger.warning("removeMember failed for \(shareToken, privacy: .public)/\(memberSyncKey, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func pushExpense(shareToken: String, expense: CloudExpenseDoc) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .collection(Self.subcollectionExpenses)
                .document(expense.syncKey)
                .setData(expense.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("pushExpense failed for \(shareToken, privacy: .public)/\(expense.syncKey, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func pushActivityLog(shareToken: String, log: CloudActivityLogDoc) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .collection(Self.subcollectionActivity)
                .document(log.syncKey)
                .setData(log.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("pushActivityLog failed for \(shareToken, privacy: .public)/\(log.syncKey, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func softDeleteExpense(
        shareToken: String,
        expense: CloudExpenseDoc,
        actorUid: String,
        actorName: String
    ) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000.0)
        let tombstone = CloudExpenseDoc(
            syncKey: expense.syncKey,
            description: expense.description,
            totalAmountCents: expense.totalAmountCents,
            paidByMemberSyncKey: expense.paidByMemberSyncKey,
            splitType: expense.splitType,
            categoryIconKey: expense.categoryIconKey,
            isSettlement: expense.isSettlement,
            createdAtEpochMs: expense.createdAtEpochMs,
            updatedAtEpochMs: now,
            notes: expense.notes,
            splits: expense.splits,
            receiptPhotoStoragePath: expense.receiptPhotoStoragePath,
            deleted: true,
            deletedByUid: actorUid,
            deletedByName: actorName,
            actorUid: actorUid,
            actorName: actorName
        )
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .collection(Self.subcollectionExpenses)
                .document(expense.syncKey)
                .setData(tombstone.toDictionary(), merge: true)
        } catch {
            Self.logger.warning("softDeleteExpense failed for \(shareToken, privacy: .public)/\(expense.syncKey, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func joinTrip(
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: String,
        newMemberSyncKey: String?
    ) async -> CloudTripSnapshot? {
        #if canImport(FirebaseFunctions)
        guard isAvailable else { return nil }
        do {
            let payload: [String: Any] = [
                "shareToken": shareToken,
                "claimedMemberSyncKey": claimedMemberSyncKey ?? NSNull(),
                "newMemberName": newMemberName ?? NSNull(),
                "newMemberColor": newMemberColor,
                "newMemberSyncKey": newMemberSyncKey ?? NSNull()
            ]
            let result = try await Functions.functions(region: Self.functionsRegion)
                .httpsCallable("joinTrip")
                .call(payload)
            guard let root = result.data as? [String: Any],
                  let tripMap = root["trip"] as? [String: Any],
                  let tripDoc = CloudTripDoc.fromDictionary(tripMap, fallbackShareToken: shareToken) else {
                return nil
            }
            let members = (root["members"] as? [[String: Any]])?
                .compactMap { CloudMemberDoc.fromDictionary($0) } ?? []
            let expenses = (root["expenses"] as? [[String: Any]])?
                .compactMap { CloudExpenseDoc.fromDictionary($0) } ?? []
            let activityLogs = (root["activityLogs"] as? [[String: Any]])?
                .compactMap { CloudActivityLogDoc.fromDictionary($0) } ?? []
            return CloudTripSnapshot(
                trip: tripDoc,
                members: members,
                expenses: expenses,
                activityLogs: activityLogs
            )
        } catch {
            Self.logger.warning("joinTrip failed for \(shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
            return nil
        }
        #else
        return nil
        #endif
    }

    func leaveTrip(shareToken: String) async {
        #if canImport(FirebaseFunctions)
        guard isAvailable else { return }
        do {
            _ = try await Functions.functions(region: Self.functionsRegion)
                .httpsCallable("leaveTrip")
                .call(["shareToken": shareToken])
        } catch {
            Self.logger.warning("leaveTrip failed for \(shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func deleteTrip(shareToken: String) async {
        #if canImport(FirebaseFirestore)
        guard isAvailable else { return }
        do {
            try await Firestore.firestore()
                .collection(Self.collectionTrips)
                .document(shareToken)
                .delete()
        } catch {
            Self.logger.warning("deleteTrip failed for \(shareToken, privacy: .public): \(error.localizedDescription, privacy: .public)")
        }
        #endif
    }

    func uploadCompressedPhoto(storagePath: String, jpegBytes: Data) async -> Bool {
        #if canImport(FirebaseStorage)
        guard isAvailable else { return false }
        do {
            let metadata = StorageMetadata()
            metadata.contentType = "image/jpeg"
            _ = try await Storage.storage().reference(withPath: storagePath).putDataAsync(jpegBytes, metadata: metadata)
            return true
        } catch {
            return false
        }
        #else
        return false
        #endif
    }

    func downloadPhotoToFile(storagePath: String, targetURL: URL) async -> Bool {
        #if canImport(FirebaseStorage)
        guard isAvailable else { return false }
        if FileManager.default.fileExists(atPath: targetURL.path) {
            return true
        }
        do {
            try FileManager.default.createDirectory(
                at: targetURL.deletingLastPathComponent(),
                withIntermediateDirectories: true
            )
            _ = try await Storage.storage().reference(withPath: storagePath).writeAsync(toFile: targetURL)
            return FileManager.default.fileExists(atPath: targetURL.path)
        } catch {
            try? FileManager.default.removeItem(at: targetURL)
            return false
        }
        #else
        return false
        #endif
    }

    func observeTrip(shareToken: String) -> AsyncStream<CloudTripSnapshot> {
        #if canImport(FirebaseFirestore)
        guard isAvailable else {
            return AsyncStream { $0.finish() }
        }
        return AsyncStream { continuation in
            let db = Firestore.firestore()
            let tripRef = db.collection(Self.collectionTrips).document(shareToken)
            let lock = NSLock()
            var latestTrip: CloudTripDoc?
            var latestMembers: [CloudMemberDoc]?
            var latestExpenses: [CloudExpenseDoc]?
            var latestActivityLogs: [CloudActivityLogDoc]?

            func tryYield() {
                lock.lock()
                defer { lock.unlock() }
                guard let trip = latestTrip,
                      let members = latestMembers,
                      let expenses = latestExpenses,
                      let activityLogs = latestActivityLogs else {
                    return
                }
                continuation.yield(
                    CloudTripSnapshot(
                        trip: trip,
                        members: members,
                        expenses: expenses,
                        activityLogs: activityLogs
                    )
                )
            }

            let tripReg = tripRef.addSnapshotListener { snap, _ in
                if let snap, snap.exists, let data = snap.data(),
                   let doc = CloudTripDoc.fromDictionary(data, fallbackShareToken: shareToken) {
                    lock.lock()
                    latestTrip = doc
                    lock.unlock()
                    tryYield()
                }
            }

            let membersReg = tripRef.collection(Self.subcollectionMembers).addSnapshotListener { snap, _ in
                if let snap {
                    let list = snap.documents.compactMap { doc in
                        CloudMemberDoc.fromDictionary(doc.data(), fallbackSyncKey: doc.documentID)
                    }
                    lock.lock()
                    latestMembers = list
                    lock.unlock()
                    tryYield()
                }
            }

            let expensesReg = tripRef.collection(Self.subcollectionExpenses).addSnapshotListener { snap, _ in
                if let snap {
                    let list = snap.documents.compactMap { doc in
                        CloudExpenseDoc.fromDictionary(doc.data(), fallbackSyncKey: doc.documentID)
                    }
                    lock.lock()
                    latestExpenses = list
                    lock.unlock()
                    tryYield()
                }
            }

            let activityReg = tripRef.collection(Self.subcollectionActivity).addSnapshotListener { snap, _ in
                if let snap {
                    let list = snap.documents.compactMap { doc in
                        CloudActivityLogDoc.fromDictionary(doc.data(), fallbackSyncKey: doc.documentID)
                    }
                    lock.lock()
                    latestActivityLogs = list
                    lock.unlock()
                    tryYield()
                }
            }

            continuation.onTermination = { _ in
                tripReg.remove()
                membersReg.remove()
                expensesReg.remove()
                activityReg.remove()
            }
        }
        #else
        return AsyncStream { $0.finish() }
        #endif
    }
}
