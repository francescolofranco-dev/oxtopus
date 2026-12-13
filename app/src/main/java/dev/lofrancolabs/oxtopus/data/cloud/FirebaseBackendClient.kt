package dev.lofrancolabs.oxtopus.data.cloud

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await
import java.io.File

class FirebaseBackendClient(context: Context) : CloudBackendClient {

    private val appContext = context.applicationContext

    override val isAvailable: Boolean by lazy {
        try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                true
            } else {
                val options = FirebaseOptions.fromResource(appContext)
                if (options != null) {
                    FirebaseApp.initializeApp(appContext, options)
                    true
                } else {
                    false
                }
            }
        } catch (_: Throwable) {
            false
        }
    }

    private val auth: FirebaseAuth?
        get() = if (isAvailable) FirebaseAuth.getInstance() else null

    private val firestore: FirebaseFirestore?
        get() = if (isAvailable) FirebaseFirestore.getInstance() else null

    private val functions: FirebaseFunctions?
        get() = if (isAvailable) FirebaseFunctions.getInstance(FUNCTIONS_REGION) else null

    private val storage: FirebaseStorage?
        get() = if (isAvailable) FirebaseStorage.getInstance() else null

    private val messaging: FirebaseMessaging?
        get() = if (isAvailable) FirebaseMessaging.getInstance() else null

    override suspend fun ensureSignedIn(): String? {
        val firebaseAuth = auth ?: return null
        firebaseAuth.currentUser?.uid?.let { return it }
        return try {
            firebaseAuth.signInAnonymously().await().user?.uid
        } catch (e: Exception) {
            Log.w(TAG, "ensureSignedIn failed", e)
            null
        }
    }

    override suspend fun getCurrentFcmToken(): String? {
        val fcm = messaging ?: return null
        return try {
            fcm.token.await()?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "getCurrentFcmToken failed", e)
            null
        }
    }

    override suspend fun syncUserProfile(profile: CloudUserProfile) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_USERS)
                .document(profile.uid)
                .set(profile.toMap(), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "syncUserProfile failed for uid=${profile.uid}", e)
        }
    }

    override suspend fun registerFcmToken(uid: String, token: String) {
        val db = firestore ?: return
        if (token.isBlank()) return
        try {
            db.collection(COLLECTION_USERS)
                .document(uid)
                .set(
                    mapOf(
                        "uid" to uid,
                        "fcmTokens" to FieldValue.arrayUnion(token),
                        "updatedAtEpochMs" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "registerFcmToken failed for uid=$uid", e)
        }
    }

    override suspend fun pushTripSnapshot(snapshot: CloudTripSnapshot, actorUid: String) {
        val db = firestore ?: return
        val tripRef = db.collection(COLLECTION_TRIPS).document(snapshot.trip.shareToken)
        try {
            val tripMap = snapshot.trip.toMap().toMutableMap().apply {
                put("memberUids", FieldValue.arrayUnion(actorUid))
            }
            tripRef.set(tripMap, SetOptions.merge()).await()

            val memberOps = snapshot.members.map { member ->
                tripRef.collection(SUBCOLLECTION_MEMBERS).document(member.syncKey) to member.toMap()
            }
            commitBatchedWrites(db, memberOps)

            val expenseOps = snapshot.expenses.map { expense ->
                tripRef.collection(SUBCOLLECTION_EXPENSES).document(expense.syncKey) to expense.toMap()
            }
            commitBatchedWrites(db, expenseOps)

            if (snapshot.activityLogs.isNotEmpty()) {
                try {
                    val activityOps = snapshot.activityLogs.map { log ->
                        tripRef.collection(SUBCOLLECTION_ACTIVITY).document(log.syncKey) to log.toMap()
                    }
                    commitBatchedWrites(db, activityOps)
                } catch (e: Exception) {
                    Log.w(TAG, "pushTripSnapshot activityLogs failed for ${snapshot.trip.shareToken}", e)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "pushTripSnapshot failed for ${snapshot.trip.shareToken}", e)
        }
    }

    private suspend fun commitBatchedWrites(
        db: FirebaseFirestore,
        ops: List<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any?>>>
    ) {
        for (chunk in ops.chunked(400)) {
            val batch = db.batch()
            for ((docRef, dataMap) in chunk) {
                batch.set(docRef, dataMap, SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    override suspend fun pushTripMetadata(trip: CloudTripDoc, actorUid: String) {
        val db = firestore ?: return
        val tripRef = db.collection(COLLECTION_TRIPS).document(trip.shareToken)
        try {
            val tripMap = trip.toMap().toMutableMap().apply {
                put("memberUids", FieldValue.arrayUnion(actorUid))
            }
            tripRef.set(tripMap, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.w(TAG, "pushTripMetadata failed for ${trip.shareToken}", e)
        }
    }

    override suspend fun upsertMember(shareToken: String, member: CloudMemberDoc) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_TRIPS)
                .document(shareToken)
                .collection(SUBCOLLECTION_MEMBERS)
                .document(member.syncKey)
                .set(member.toMap(), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "upsertMember failed for $shareToken/${member.syncKey}", e)
        }
    }

    override suspend fun removeMember(shareToken: String, memberSyncKey: String) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_TRIPS)
                .document(shareToken)
                .collection(SUBCOLLECTION_MEMBERS)
                .document(memberSyncKey)
                .delete()
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "removeMember failed for $shareToken/$memberSyncKey", e)
        }
    }

    override suspend fun pushExpense(shareToken: String, expense: CloudExpenseDoc) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_TRIPS)
                .document(shareToken)
                .collection(SUBCOLLECTION_EXPENSES)
                .document(expense.syncKey)
                .set(expense.toMap(), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "pushExpense failed for $shareToken/${expense.syncKey}", e)
        }
    }

    override suspend fun pushActivityLog(shareToken: String, log: CloudActivityLogDoc) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_TRIPS)
                .document(shareToken)
                .collection(SUBCOLLECTION_ACTIVITY)
                .document(log.syncKey)
                .set(log.toMap(), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "pushActivityLog failed for $shareToken/${log.syncKey}", e)
        }
    }

    override suspend fun softDeleteExpense(
        shareToken: String,
        expense: CloudExpenseDoc,
        actorUid: String,
        actorName: String
    ) {
        val db = firestore ?: return
        try {
            val tombstone = expense.copy(
                deleted = true,
                deletedByUid = actorUid,
                deletedByName = actorName,
                actorUid = actorUid,
                actorName = actorName,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            db.collection(COLLECTION_TRIPS)
                .document(shareToken)
                .collection(SUBCOLLECTION_EXPENSES)
                .document(expense.syncKey)
                .set(tombstone.toMap(), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "softDeleteExpense failed for $shareToken/${expense.syncKey}", e)
        }
    }

    override suspend fun joinTrip(
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: String,
        newMemberSyncKey: String?
    ): CloudTripSnapshot? {
        val fn = functions ?: return null
        return try {
            val payload = hashMapOf<String, Any?>(
                "shareToken" to shareToken,
                "claimedMemberSyncKey" to claimedMemberSyncKey,
                "newMemberName" to newMemberName,
                "newMemberColor" to newMemberColor,
                "newMemberSyncKey" to newMemberSyncKey
            )
            val result = fn.getHttpsCallable("joinTrip").call(payload).await()
            val root = result.getData() as? Map<*, *> ?: return null
            val tripMap = root["trip"] as? Map<*, *> ?: return null
            val tripDoc = CloudTripDoc.fromMap(tripMap, shareToken) ?: return null
            val membersList = (root["members"] as? List<*>)
                ?.mapNotNull { (it as? Map<*, *>)?.let { m -> CloudMemberDoc.fromMap(m) } }
                .orEmpty()
            val expensesList = (root["expenses"] as? List<*>)
                ?.mapNotNull { (it as? Map<*, *>)?.let { e -> CloudExpenseDoc.fromMap(e) } }
                .orEmpty()
            val activityLogsList = (root["activityLogs"] as? List<*>)
                ?.mapNotNull { (it as? Map<*, *>)?.let { a -> CloudActivityLogDoc.fromMap(a) } }
                .orEmpty()
            CloudTripSnapshot(
                trip = tripDoc,
                members = membersList,
                expenses = expensesList,
                activityLogs = activityLogsList
            )
        } catch (e: Exception) {
            Log.w(TAG, "joinTrip failed for $shareToken", e)
            null
        }
    }

    override suspend fun leaveTrip(shareToken: String) {
        val fn = functions ?: return
        try {
            fn.getHttpsCallable("leaveTrip").call(mapOf("shareToken" to shareToken)).await()
        } catch (e: Exception) {
            Log.w(TAG, "leaveTrip failed for $shareToken", e)
        }
    }

    override suspend fun deleteTrip(shareToken: String) {
        val db = firestore ?: return
        try {
            db.collection(COLLECTION_TRIPS).document(shareToken).delete().await()
        } catch (e: Exception) {
            Log.w(TAG, "deleteTrip failed for $shareToken", e)
        }
    }

    override suspend fun uploadCompressedPhoto(storagePath: String, jpegBytes: ByteArray): Boolean {
        val firebaseStorage = storage ?: return false
        return try {
            val metadata = StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .build()
            firebaseStorage.reference.child(storagePath).putBytes(jpegBytes, metadata).await()
            true
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun downloadPhotoToFile(storagePath: String, targetFile: File): Boolean {
        val firebaseStorage = storage ?: return false
        if (targetFile.exists() && targetFile.length() > 0L) return true
        return try {
            targetFile.parentFile?.mkdirs()
            firebaseStorage.reference.child(storagePath).getFile(targetFile).await()
            targetFile.exists() && targetFile.length() > 0L
        } catch (_: Exception) {
            targetFile.delete()
            false
        }
    }

    override fun observeTrip(shareToken: String): Flow<CloudTripSnapshot> {
        val db = firestore ?: return emptyFlow()
        return callbackFlow {
            val tripRef = db.collection(COLLECTION_TRIPS).document(shareToken)
            var latestTrip: CloudTripDoc? = null
            var latestMembers: List<CloudMemberDoc>? = null
            var latestExpenses: List<CloudExpenseDoc>? = null
            var latestActivityLogs: List<CloudActivityLogDoc> = emptyList()

            fun tryEmit() {
                val trip = latestTrip ?: return
                val members = latestMembers ?: return
                val expenses = latestExpenses ?: return
                trySend(
                    CloudTripSnapshot(
                        trip = trip,
                        members = members,
                        expenses = expenses,
                        activityLogs = latestActivityLogs
                    )
                )
            }

            val tripReg = tripRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeTrip(trip) failed for $shareToken", error)
                    close()
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    latestTrip = snap.toCloudTripDoc(shareToken)
                    tryEmit()
                }
            }

            val membersReg = tripRef.collection(SUBCOLLECTION_MEMBERS).addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeTrip(members) failed for $shareToken", error)
                    close()
                    return@addSnapshotListener
                }
                if (snap != null) {
                    latestMembers = snap.documents.mapNotNull { doc ->
                        doc.data?.let { CloudMemberDoc.fromMap(it, doc.id) }
                    }
                    tryEmit()
                }
            }

            val expensesReg = tripRef.collection(SUBCOLLECTION_EXPENSES).addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeTrip(expenses) failed for $shareToken", error)
                    close()
                    return@addSnapshotListener
                }
                if (snap != null) {
                    latestExpenses = snap.documents.mapNotNull { doc ->
                        doc.data?.let { CloudExpenseDoc.fromMap(it, doc.id) }
                    }
                    tryEmit()
                }
            }

            val activityReg = tripRef.collection(SUBCOLLECTION_ACTIVITY).addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeTrip(activity) failed for $shareToken", error)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    latestActivityLogs = snap.documents.mapNotNull { doc ->
                        doc.data?.let { CloudActivityLogDoc.fromMap(it, doc.id) }
                    }
                    tryEmit()
                }
            }

            awaitClose {
                tripReg.remove()
                membersReg.remove()
                expensesReg.remove()
                activityReg.remove()
            }
        }
    }

    private fun DocumentSnapshot.toCloudTripDoc(shareToken: String): CloudTripDoc? {
        val dataMap = data ?: return null
        return CloudTripDoc.fromMap(dataMap, shareToken)
    }

    companion object {
        private const val TAG = "OxtopusSync"
        private const val FUNCTIONS_REGION = "us-central1"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_TRIPS = "trips"
        private const val SUBCOLLECTION_MEMBERS = "members"
        private const val SUBCOLLECTION_EXPENSES = "expenses"
        private const val SUBCOLLECTION_ACTIVITY = "activity"
    }
}
