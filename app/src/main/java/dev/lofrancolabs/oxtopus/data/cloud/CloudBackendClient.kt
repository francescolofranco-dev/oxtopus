package dev.lofrancolabs.oxtopus.data.cloud

import kotlinx.coroutines.flow.Flow
import java.io.File

sealed class JoinTripResult {
    data class Success(val snapshot: CloudTripSnapshot) : JoinTripResult()
    data object NotFound : JoinTripResult()
    data class Error(val message: String?) : JoinTripResult()
}

interface CloudBackendClient {
    val isAvailable: Boolean

    suspend fun ensureSignedIn(): String?
    suspend fun getCurrentFcmToken(): String?
    suspend fun syncUserProfile(profile: CloudUserProfile)
    suspend fun registerFcmToken(uid: String, token: String)

    suspend fun tripExists(shareToken: String): Boolean?
    suspend fun pushTripSnapshot(snapshot: CloudTripSnapshot, actorUid: String)
    suspend fun pushTripMetadata(trip: CloudTripDoc, actorUid: String)
    suspend fun upsertMember(shareToken: String, member: CloudMemberDoc)
    suspend fun clearMemberClaim(shareToken: String, memberSyncKey: String)
    suspend fun removeMember(shareToken: String, memberSyncKey: String)
    suspend fun pushExpense(shareToken: String, expense: CloudExpenseDoc)
    suspend fun pushActivityLog(shareToken: String, log: CloudActivityLogDoc)
    suspend fun softDeleteExpense(
        shareToken: String,
        expense: CloudExpenseDoc,
        actorUid: String,
        actorName: String
    )

    suspend fun joinTrip(
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: String,
        newMemberSyncKey: String?
    ): JoinTripResult

    suspend fun leaveTrip(shareToken: String)
    suspend fun deleteTrip(shareToken: String)

    suspend fun uploadCompressedPhoto(storagePath: String, jpegBytes: ByteArray): Boolean
    suspend fun downloadPhotoToFile(storagePath: String, targetFile: File): Boolean

    fun observeTrip(shareToken: String): Flow<CloudTripSnapshot>
}
