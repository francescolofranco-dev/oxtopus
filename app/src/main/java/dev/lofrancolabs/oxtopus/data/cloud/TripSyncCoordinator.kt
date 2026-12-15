package dev.lofrancolabs.oxtopus.data.cloud

import android.content.Context
import androidx.room.withTransaction
import dev.lofrancolabs.oxtopus.data.ExpenseEntity
import dev.lofrancolabs.oxtopus.data.ExpenseGroupEntity
import dev.lofrancolabs.oxtopus.data.MemberEntity
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.data.ShareMigoDao
import dev.lofrancolabs.oxtopus.data.ShareMigoDatabase
import dev.lofrancolabs.oxtopus.data.ShareMigoRepository
import dev.lofrancolabs.oxtopus.data.TripActivityLogEntity
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.TripActivityEventType
import dev.lofrancolabs.oxtopus.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class TripSyncCoordinator(
    private val context: Context,
    private val database: ShareMigoDatabase,
    private val dao: ShareMigoDao,
    private val backend: CloudBackendClient,
    private val scope: CoroutineScope
) {

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val listenerJobs = mutableMapOf<String, Job>()
    private val listenerMutex = Mutex()
    private val authMutex = Mutex()
    private var cachedUid: String? = null
    private var lastSyncedDisplayName: String? = null
    private var lastSyncedAvatarStoragePath: String? = null

    fun start() {
        if (!backend.isAvailable) return
        scope.launch {
            startInternal()
        }
    }

    private suspend fun startInternal() {
        val uid = ensureSignedInInternal() ?: return
        _isConnected.value = true

        val prefsEntity = dao.getPreferences()
        val prefs = ShareMigoRepository.mapPreferences(prefsEntity)
        if (prefs.pushNotificationsEnabled) {
            val fcmToken = backend.getCurrentFcmToken()
            if (!fcmToken.isNullOrBlank()) {
                backend.registerFcmToken(uid, fcmToken)
            }
        }

        syncUserProfileInternal(uid, prefs, prefsEntity?.avatarStoragePath)
        lastSyncedDisplayName = prefs.userName.trim().ifEmpty { "Friend" }
        lastSyncedAvatarStoragePath = prefsEntity?.avatarStoragePath

        val groups = dao.getAllGroupsWithMembers()
        for (relation in groups) {
            val shareToken = relation.group.shareToken
            if (shareToken.length >= 10) {
                ensureObservingTrip(shareToken)
                if (backend.tripExists(shareToken) == false) {
                    pushFullGroupInternal(uid, relation.group.id)
                }
            }
        }
    }

    fun onAppForegrounded(pushNotificationsEnabled: Boolean) {
        if (!backend.isAvailable) return
        scope.launch {
            if (!_isConnected.value) {
                startInternal()
                return@launch
            }
            val uid = ensureSignedInInternal() ?: return@launch
            if (pushNotificationsEnabled) {
                val fcmToken = backend.getCurrentFcmToken()
                if (!fcmToken.isNullOrBlank()) {
                    backend.registerFcmToken(uid, fcmToken)
                }
            }
            val groups = dao.getAllGroupsWithMembers()
            for (relation in groups) {
                if (relation.group.shareToken.length >= 10) {
                    ensureObservingTrip(relation.group.shareToken)
                }
            }
        }
    }

    fun onGroupSaved(groupId: Long, isNewTrip: Boolean = false) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            var group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch

            if (group.customPhotoPath.isNullOrBlank() && !group.coverPhotoStoragePath.isNullOrBlank()) {
                dao.updateGroupCoverPaths(groupId, null, null)
                group = dao.getGroupById(groupId) ?: return@launch
            }

            // Ensure trip document exists remotely before uploading cover photo (Storage rules check memberUids)
            if (isNewTrip || backend.tripExists(group.shareToken) == false) {
                pushFullGroupInternal(uid, groupId)
            } else {
                pushTripMetadataInternal(uid, group)
                pushRecentActivityLogsInternal(uid, group.shareToken, groupId, limit = 3)
            }

            if (!group.customPhotoPath.isNullOrBlank() && group.coverPhotoStoragePath.isNullOrBlank()) {
                val compressed = PhotoStorageHelper.compressFileToMaxBytes(
                    sourcePath = group.customPhotoPath!!,
                    maxBytes = CloudStoragePaths.MAX_COVER_BYTES
                )
                if (compressed != null) {
                    val storagePath = CloudStoragePaths.coverPath(group.shareToken, UUID.randomUUID().toString())
                    if (backend.uploadCompressedPhoto(storagePath, compressed)) {
                        dao.updateGroupCoverPaths(groupId, group.customPhotoPath, storagePath)
                        dao.getGroupById(groupId)?.let { updatedGroup ->
                            pushTripMetadataInternal(uid, updatedGroup)
                        }
                    }
                }
            }

            ensureObservingTrip(group.shareToken)
        }
    }

    fun onExpenseSaved(groupId: Long, expenseId: Long, silentUpdate: Boolean = false) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch

            // Ensure trip & member docs exist remotely before uploading receipt or pushing expense
            if (backend.tripExists(group.shareToken) == false) {
                pushFullGroupInternal(uid, groupId)
            } else {
                pushTripMetadataInternal(uid, group)
            }
            pushExpenseInternal(uid, groupId, expenseId, silentUpdate = silentUpdate)
            pushRecentActivityLogsInternal(uid, group.shareToken, groupId, limit = 5)
            ensureObservingTrip(group.shareToken)
        }
    }

    private suspend fun pushExpenseInternal(
        uid: String,
        groupId: Long,
        expenseId: Long,
        silentUpdate: Boolean = false
    ) {
        val group = dao.getGroupById(groupId) ?: return
        if (group.shareToken.length < 10) return

        val expense = dao.getExpenseById(expenseId) ?: return
        if (!expense.receiptPhotoPath.isNullOrBlank() && expense.receiptPhotoStoragePath.isNullOrBlank()) {
            val compressed = PhotoStorageHelper.compressFileToMaxBytes(
                sourcePath = expense.receiptPhotoPath,
                maxBytes = CloudStoragePaths.MAX_RECEIPT_BYTES
            )
            if (compressed != null) {
                val storagePath = CloudStoragePaths.receiptPath(
                    shareToken = group.shareToken,
                    expenseSyncKey = expense.syncKey,
                    fileId = UUID.randomUUID().toString()
                )
                if (backend.uploadCompressedPhoto(storagePath, compressed)) {
                    dao.updateExpenseReceiptPaths(expenseId, expense.receiptPhotoPath, storagePath)
                }
            }
        } else if (expense.receiptPhotoPath.isNullOrBlank() && !expense.receiptPhotoStoragePath.isNullOrBlank()) {
            dao.updateExpenseReceiptPaths(expenseId, null, null)
        }

        val relations = dao.getExpensesWithSplitsForGroup(groupId)
        val targetRel = relations.firstOrNull { it.expense.id == expenseId } ?: return
        val groupMembers = dao.getAllGroupsWithMembers()
            .firstOrNull { it.group.id == groupId }
            ?.members
            .orEmpty()
        val memberSyncById = groupMembers.associate { it.id to it.syncKey }
        val payerSyncKey = memberSyncById[targetRel.expense.paidByMemberId]
            ?: dao.getMemberById(targetRel.expense.paidByMemberId)?.syncKey
            ?: return

        val actorName = resolveActorName(group.identityMemberId)
        val cloudExpense = CloudExpenseDoc(
            syncKey = targetRel.expense.syncKey,
            description = targetRel.expense.description,
            totalAmountCents = targetRel.expense.totalAmountCents,
            paidByMemberSyncKey = payerSyncKey,
            splitType = targetRel.expense.splitType,
            categoryIconKey = targetRel.expense.categoryIconKey,
            isSettlement = targetRel.expense.isSettlement,
            createdAtEpochMs = targetRel.expense.createdAtEpochMs,
            updatedAtEpochMs = targetRel.expense.updatedAtEpochMs,
            notes = targetRel.expense.notes,
            splits = targetRel.splits.mapNotNull { split ->
                val sync = memberSyncById[split.memberId] ?: return@mapNotNull null
                CloudSplitDoc(memberSyncKey = sync, owedAmountCents = split.owedAmountCents)
            }.sortedBy { it.memberSyncKey },
            receiptPhotoStoragePath = targetRel.expense.receiptPhotoStoragePath,
            deleted = false,
            actorUid = uid,
            actorName = actorName,
            currencyCode = targetRel.expense.currencyCode,
            silentUpdate = silentUpdate
        )

        backend.pushExpense(group.shareToken, cloudExpense)
    }

    fun onExpenseDeleted(
        shareToken: String,
        deletedExpense: ExpenseEntity,
        paidByMemberSyncKey: String,
        actorName: String
    ) {
        if (!backend.isAvailable || shareToken.length < 10) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val cloudExpense = CloudExpenseDoc(
                syncKey = deletedExpense.syncKey,
                description = deletedExpense.description,
                totalAmountCents = deletedExpense.totalAmountCents,
                paidByMemberSyncKey = paidByMemberSyncKey,
                splitType = deletedExpense.splitType,
                categoryIconKey = deletedExpense.categoryIconKey,
                isSettlement = deletedExpense.isSettlement,
                createdAtEpochMs = deletedExpense.createdAtEpochMs,
                updatedAtEpochMs = System.currentTimeMillis(),
                notes = deletedExpense.notes,
                splits = emptyList(),
                receiptPhotoStoragePath = deletedExpense.receiptPhotoStoragePath,
                deleted = true,
                deletedByUid = uid,
                deletedByName = actorName,
                actorUid = uid,
                actorName = actorName,
                currencyCode = deletedExpense.currencyCode
            )
            backend.softDeleteExpense(shareToken, cloudExpense, uid, actorName)
            if (deletedExpense.isSettlement) {
                dao.getGroupById(deletedExpense.groupId)?.let { group ->
                    pushTripMetadataInternal(uid, group)
                }
            }
            pushRecentActivityLogsInternal(uid, shareToken, deletedExpense.groupId, limit = 5)
        }
    }

    fun onTripSettlementChanged(groupId: Long) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch
            pushTripMetadataInternal(uid, group)
            pushRecentActivityLogsInternal(uid, group.shareToken, groupId, limit = 5)
        }
    }

    fun onTripSettled(groupId: Long, settlementExpenseIds: List<Long>) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch
            if (backend.tripExists(group.shareToken) == false) {
                pushFullGroupInternal(uid, groupId)
                ensureObservingTrip(group.shareToken)
                return@launch
            }
            for (expenseId in settlementExpenseIds) {
                pushExpenseInternal(uid, groupId, expenseId, silentUpdate = false)
            }
            pushTripMetadataInternal(uid, group)
            pushRecentActivityLogsInternal(uid, group.shareToken, groupId, limit = 5)
            ensureObservingTrip(group.shareToken)
        }
    }

    fun onCurrencyConverted(groupId: Long, updatedExpenseIds: List<Long>) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch
            if (backend.tripExists(group.shareToken) == false) {
                pushFullGroupInternal(uid, groupId)
                ensureObservingTrip(group.shareToken)
                return@launch
            }
            pushTripMetadataInternal(uid, group)
            for (expenseId in updatedExpenseIds) {
                pushExpenseInternal(uid, groupId, expenseId, silentUpdate = true)
            }
            pushRecentActivityLogsInternal(uid, group.shareToken, groupId, limit = 5)
            ensureObservingTrip(group.shareToken)
        }
    }

    fun onMemberRemoved(groupId: Long, shareToken: String, memberSyncKey: String) {
        if (!backend.isAvailable || shareToken.length < 10 || memberSyncKey.isBlank()) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            backend.removeMember(shareToken, memberSyncKey)
            pushRecentActivityLogsInternal(uid, shareToken, groupId, limit = 3)
        }
    }

    fun onGroupLeft(shareToken: String) {
        if (!backend.isAvailable || shareToken.length < 10) return
        scope.launch {
            stopObservingTrip(shareToken)
            ensureSignedInInternal() ?: return@launch
            backend.leaveTrip(shareToken)
        }
    }

    fun onGroupDeleted(shareToken: String) {
        if (!backend.isAvailable || shareToken.length < 10) return
        scope.launch {
            stopObservingTrip(shareToken)
            ensureSignedInInternal() ?: return@launch
            backend.deleteTrip(shareToken)
        }
    }

    fun onUserProfileUpdated(preferences: UserPreferences) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            var avatarStoragePath = dao.getPreferences()?.avatarStoragePath

            if (!preferences.avatarPhotoPath.isNullOrBlank() && avatarStoragePath.isNullOrBlank()) {
                val compressed = PhotoStorageHelper.compressFileToMaxBytes(
                    sourcePath = preferences.avatarPhotoPath,
                    maxBytes = CloudStoragePaths.MAX_AVATAR_BYTES
                )
                if (compressed != null) {
                    val candidatePath = CloudStoragePaths.avatarPath(uid, UUID.randomUUID().toString())
                    if (backend.uploadCompressedPhoto(candidatePath, compressed)) {
                        avatarStoragePath = candidatePath
                        dao.updateUserAvatarStoragePath(candidatePath)
                        dao.getCurrentUser()?.let { me ->
                            dao.updateMemberAvatarPaths(me.id, preferences.avatarPhotoPath, candidatePath)
                        }
                    }
                }
            } else if (preferences.avatarPhotoPath.isNullOrBlank() && avatarStoragePath != null) {
                avatarStoragePath = null
                dao.updateUserAvatarStoragePath(null)
                dao.getCurrentUser()?.let { me ->
                    dao.updateMemberAvatarPaths(me.id, null, null)
                }
            }

            syncUserProfileInternal(uid, preferences, avatarStoragePath)
            if (preferences.pushNotificationsEnabled) {
                val fcmToken = backend.getCurrentFcmToken()
                if (!fcmToken.isNullOrBlank()) {
                    backend.registerFcmToken(uid, fcmToken)
                }
            }

            val resolvedName = preferences.userName.trim().ifEmpty { "Friend" }
            val memberFieldsChanged =
                lastSyncedDisplayName != resolvedName || lastSyncedAvatarStoragePath != avatarStoragePath
            lastSyncedDisplayName = resolvedName
            lastSyncedAvatarStoragePath = avatarStoragePath

            if (!memberFieldsChanged) return@launch

            // Propagate display name & avatar storage path to member docs in all joined trips
            val currentUser = dao.getCurrentUser()
            val groups = dao.getAllGroupsWithMembers()
            for (relation in groups) {
                if (relation.group.shareToken.length < 10) continue
                val identityId = relation.group.identityMemberId ?: currentUser?.id
                val identityMember = relation.members.firstOrNull { it.id == identityId } ?: continue
                backend.upsertMember(
                    relation.group.shareToken,
                    CloudMemberDoc(
                        syncKey = identityMember.syncKey,
                        name = preferences.userName.trim().ifEmpty { identityMember.name },
                        avatarColorKey = identityMember.avatarColorKey,
                        avatarStoragePath = avatarStoragePath,
                        claimedByUid = uid,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun onIdentitySwitched(
        groupId: Long,
        previousMemberSyncKey: String?,
        newMemberSyncKey: String
    ) {
        if (!backend.isAvailable) return
        scope.launch {
            val uid = ensureSignedInInternal() ?: return@launch
            val group = dao.getGroupById(groupId) ?: return@launch
            if (group.shareToken.length < 10) return@launch

            if (!previousMemberSyncKey.isNullOrBlank() && previousMemberSyncKey != newMemberSyncKey) {
                backend.clearMemberClaim(group.shareToken, previousMemberSyncKey)
            }
            val newMember = dao.getMemberBySyncKey(newMemberSyncKey) ?: return@launch
            backend.upsertMember(
                group.shareToken,
                CloudMemberDoc(
                    syncKey = newMember.syncKey,
                    name = newMember.name,
                    avatarColorKey = newMember.avatarColorKey,
                    avatarStoragePath = newMember.avatarStoragePath,
                    claimedByUid = uid,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun onJoinedViaLink(
        groupId: Long,
        shareToken: String,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor
    ) {
        scope.launch {
            if (!backend.isAvailable || shareToken.length < 10) {
                recordLocalMemberJoined(groupId, claimedMemberSyncKey, newMemberName)
                return@launch
            }
            val uid = ensureSignedInInternal()
            if (uid == null) {
                recordLocalMemberJoined(groupId, claimedMemberSyncKey, newMemberName)
                return@launch
            }
            val group = dao.getGroupById(groupId)
            val newMemberSyncKey = if (claimedMemberSyncKey == null && !newMemberName.isNullOrBlank()) {
                val identityId = group?.identityMemberId
                identityId?.let { dao.getMemberById(it)?.syncKey }
            } else {
                null
            }

            when (
                val joinResult = backend.joinTrip(
                    shareToken = shareToken,
                    claimedMemberSyncKey = claimedMemberSyncKey,
                    newMemberName = newMemberName,
                    newMemberColor = newMemberColor.name,
                    newMemberSyncKey = newMemberSyncKey
                )
            ) {
                is JoinTripResult.Success -> {
                    applyRemoteSnapshot(joinResult.snapshot)
                }
                is JoinTripResult.NotFound -> {
                    // Trip didn't exist in Firestore yet (e.g. creator was offline); record local join and upload
                    recordLocalMemberJoined(groupId, claimedMemberSyncKey, newMemberName)
                    pushFullGroupInternal(uid, groupId)
                }
                is JoinTripResult.Error -> {
                    // Transient or permission error: keep local join without overwriting remote trip
                    recordLocalMemberJoined(groupId, claimedMemberSyncKey, newMemberName)
                }
            }
            ensureObservingTrip(shareToken)
        }
    }

    private suspend fun recordLocalMemberJoined(
        groupId: Long,
        claimedMemberSyncKey: String?,
        newMemberName: String?
    ) {
        val group = dao.getGroupById(groupId) ?: return
        val identityMember = group.identityMemberId?.let { dao.getMemberById(it) }
        val memberSyncKey = claimedMemberSyncKey ?: identityMember?.syncKey
        val memberName = newMemberName?.trim()?.takeIf { it.isNotEmpty() }
            ?: identityMember?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolveActorName(group.identityMemberId)
        dao.insertActivityLog(
            TripActivityLogEntity(
                groupId = groupId,
                syncKey = InviteLinkCodec.generateCompactSyncKey(),
                eventType = TripActivityEventType.MEMBER_JOINED.wireKey,
                actorMemberSyncKey = memberSyncKey,
                actorName = memberName,
                title = memberName,
                detail = "Joined via invite link",
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun pushRecentActivityLogsInternal(
        uid: String,
        shareToken: String,
        groupId: Long,
        limit: Int
    ) {
        val recentLogs = dao.getRecentActivityLogsForGroup(groupId, limit)
        for (log in recentLogs) {
            backend.pushActivityLog(shareToken, log.toCloudDoc(uid))
        }
    }

    private fun TripActivityLogEntity.toCloudDoc(uid: String?): CloudActivityLogDoc = CloudActivityLogDoc(
        syncKey = syncKey,
        eventType = eventType,
        actorMemberSyncKey = actorMemberSyncKey,
        actorUid = uid,
        actorName = actorName,
        title = title,
        detail = detail,
        amountCents = amountCents,
        currencyCode = currencyCode,
        relatedExpenseSyncKey = relatedExpenseSyncKey,
        createdAtEpochMs = createdAtEpochMs
    )

    private suspend fun ensureSignedInInternal(): String? = authMutex.withLock {
        cachedUid?.let { return it }
        val uid = backend.ensureSignedIn()
        if (uid != null) {
            cachedUid = uid
            _isConnected.value = true
        }
        uid
    }

    private suspend fun syncUserProfileInternal(
        uid: String,
        preferences: UserPreferences,
        avatarStoragePath: String?
    ) {
        backend.syncUserProfile(
            CloudUserProfile(
                uid = uid,
                displayName = preferences.userName.trim().ifEmpty { "Friend" },
                email = preferences.userEmail.trim(),
                avatarStoragePath = avatarStoragePath,
                pushNotificationsEnabled = preferences.pushNotificationsEnabled,
                emailNotificationsEnabled = preferences.emailNotificationsEnabled,
                pushNotificationPreferences = preferences.pushNotificationPreferences.toWireMap(),
                emailNotificationPreferences = preferences.emailNotificationPreferences.toWireMap(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun resolveActorName(identityMemberId: Long?): String {
        val prefsName = dao.getPreferences()?.userName?.trim()
        val identityName = identityMemberId?.let { dao.getMemberById(it)?.name?.trim() }
        return prefsName?.takeIf { it.isNotEmpty() && !it.equals("You", ignoreCase = true) }
            ?: identityName?.takeIf { it.isNotEmpty() }
            ?: "Someone"
    }

    private suspend fun pushTripMetadataInternal(uid: String, group: ExpenseGroupEntity) {
        val actorName = resolveActorName(group.identityMemberId)
        backend.pushTripMetadata(
            CloudTripDoc(
                shareToken = group.shareToken,
                name = group.name,
                iconKey = group.iconKey,
                colorKey = group.colorKey,
                currencyCode = group.currencyCode,
                simplifyDebts = group.simplifyDebts,
                isManuallySettled = group.isManuallySettled,
                coverPhotoStoragePath = group.coverPhotoStoragePath,
                createdAtEpochMs = group.createdAtEpochMs,
                updatedAtEpochMs = System.currentTimeMillis(),
                memberUids = listOf(uid),
                lastActorUid = uid,
                lastActorName = actorName
            ),
            actorUid = uid
        )
    }

    private suspend fun pushFullGroupInternal(uid: String, groupId: Long) {
        val groupRelation = dao.getAllGroupsWithMembers().firstOrNull { it.group.id == groupId } ?: return
        val group = groupRelation.group
        if (group.shareToken.length < 10) return

        val prefsAvatarStoragePath = dao.getPreferences()?.avatarStoragePath
        val identityId = group.identityMemberId ?: dao.getCurrentUser()?.id
        val actorName = resolveActorName(identityId)

        val membersById = groupRelation.members.associateBy { it.id }
        val cloudMembers = groupRelation.members.map { m ->
            val isSelfInTrip = m.id == identityId || m.isCurrentUser
            CloudMemberDoc(
                syncKey = m.syncKey,
                name = m.name,
                avatarColorKey = m.avatarColorKey,
                avatarStoragePath = if (isSelfInTrip) prefsAvatarStoragePath ?: m.avatarStoragePath else m.avatarStoragePath,
                claimedByUid = if (isSelfInTrip) uid else null,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }

        val expenseRelations = dao.getExpensesWithSplitsForGroup(groupId)
        val cloudExpenses = expenseRelations.mapNotNull { rel ->
            val exp = rel.expense
            val payerSyncKey = membersById[exp.paidByMemberId]?.syncKey ?: return@mapNotNull null
            CloudExpenseDoc(
                syncKey = exp.syncKey,
                description = exp.description,
                totalAmountCents = exp.totalAmountCents,
                paidByMemberSyncKey = payerSyncKey,
                splitType = exp.splitType,
                categoryIconKey = exp.categoryIconKey,
                isSettlement = exp.isSettlement,
                createdAtEpochMs = exp.createdAtEpochMs,
                updatedAtEpochMs = exp.updatedAtEpochMs,
                notes = exp.notes,
                splits = rel.splits.mapNotNull { split ->
                    val sync = membersById[split.memberId]?.syncKey ?: return@mapNotNull null
                    CloudSplitDoc(memberSyncKey = sync, owedAmountCents = split.owedAmountCents)
                }.sortedBy { it.memberSyncKey },
                receiptPhotoStoragePath = exp.receiptPhotoStoragePath,
                deleted = false,
                actorUid = uid,
                actorName = actorName,
                currencyCode = exp.currencyCode
            )
        }

        val cloudTrip = CloudTripDoc(
            shareToken = group.shareToken,
            name = group.name,
            iconKey = group.iconKey,
            colorKey = group.colorKey,
            currencyCode = group.currencyCode,
            simplifyDebts = group.simplifyDebts,
            isManuallySettled = group.isManuallySettled,
            coverPhotoStoragePath = group.coverPhotoStoragePath,
            createdAtEpochMs = group.createdAtEpochMs,
            updatedAtEpochMs = System.currentTimeMillis(),
            memberUids = listOf(uid),
            lastActorUid = uid,
            lastActorName = actorName
        )

        val cloudActivityLogs = dao.getActivityLogsForGroup(groupId).map { it.toCloudDoc(uid) }

        backend.pushTripSnapshot(
            snapshot = CloudTripSnapshot(
                trip = cloudTrip,
                members = cloudMembers,
                expenses = cloudExpenses,
                activityLogs = cloudActivityLogs
            ),
            actorUid = uid
        )
    }

    private suspend fun ensureObservingTrip(shareToken: String) = listenerMutex.withLock {
        if (listenerJobs.containsKey(shareToken)) return@withLock
        var selfJob: Job? = null
        val job = scope.launch {
            try {
                val backoffMs = listOf(2_000L, 5_000L, 10_000L)
                var failedAttempts = 0
                while (backend.isAvailable && dao.getGroupByShareToken(shareToken) != null) {
                    try {
                        backend.observeTrip(shareToken).collect { snapshot ->
                            failedAttempts = 0
                            applyRemoteSnapshot(snapshot)
                        }
                    } catch (_: Exception) {
                        // Stream closed with error; retry with backoff
                    }
                    if (failedAttempts >= backoffMs.size) break
                    delay(backoffMs[failedAttempts])
                    failedAttempts++
                }
            } finally {
                withContext(NonCancellable) {
                    listenerMutex.withLock {
                        if (listenerJobs[shareToken] === selfJob) {
                            listenerJobs.remove(shareToken)
                        }
                    }
                }
            }
        }
        selfJob = job
        listenerJobs[shareToken] = job
    }

    private suspend fun stopObservingTrip(shareToken: String) = listenerMutex.withLock {
        listenerJobs.remove(shareToken)?.cancel()
    }

    private suspend fun applyRemoteSnapshot(snapshot: CloudTripSnapshot) {
        val currentUid = cachedUid
        val pendingPhotoDownloads = mutableListOf<suspend () -> Unit>()

        database.withTransaction {
            val existingGroup = dao.getGroupByShareToken(snapshot.trip.shareToken)
            val currentUser = dao.getCurrentUser()

            val memberIdsBySyncKey = linkedMapOf<String, Long>()
            for (remoteMember in snapshot.members) {
                val existingMember = dao.getMemberBySyncKey(remoteMember.syncKey)
                val memberId = if (existingMember != null) {
                    val needsUpdate = existingMember.name != remoteMember.name ||
                        existingMember.avatarColorKey != remoteMember.avatarColorKey ||
                        existingMember.avatarStoragePath != remoteMember.avatarStoragePath
                    if (needsUpdate) {
                        dao.updateMember(
                            existingMember.copy(
                                name = remoteMember.name,
                                avatarColorKey = remoteMember.avatarColorKey,
                                avatarStoragePath = remoteMember.avatarStoragePath
                            )
                        )
                    }
                    existingMember.id
                } else {
                    dao.insertMember(
                        MemberEntity(
                            name = remoteMember.name,
                            isCurrentUser = false,
                            avatarColorKey = remoteMember.avatarColorKey,
                            syncKey = remoteMember.syncKey,
                            avatarStoragePath = remoteMember.avatarStoragePath
                        )
                    )
                }
                memberIdsBySyncKey[remoteMember.syncKey] = memberId

                val storagePath = remoteMember.avatarStoragePath
                if (!storagePath.isNullOrBlank()) {
                    val cacheFile = PhotoStorageHelper.cachedCloudPhotoFile(context, storagePath)
                    if (cacheFile.exists() && existingMember?.avatarPhotoPath != cacheFile.absolutePath) {
                        dao.updateMemberAvatarPaths(memberId, cacheFile.absolutePath, storagePath)
                    } else if (!cacheFile.exists()) {
                        pendingPhotoDownloads += {
                            if (backend.downloadPhotoToFile(storagePath, cacheFile)) {
                                dao.updateMemberAvatarPaths(memberId, cacheFile.absolutePath, storagePath)
                            }
                        }
                    }
                } else if (existingMember?.avatarStoragePath != null && storagePath == null) {
                    dao.updateMemberAvatarPaths(memberId, null, null)
                }
            }

            val claimedMemberId = currentUid?.let { uid ->
                snapshot.members
                    .firstOrNull { !it.leftTrip && it.claimedByUid == uid }
                    ?.syncKey
                    ?.let { memberIdsBySyncKey[it] }
            }
            val resolvedIdentityId = claimedMemberId
                ?: existingGroup?.identityMemberId
                ?: currentUser?.id

            val activeMemberIds = snapshot.members
                .filter { !it.leftTrip }
                .mapNotNull { memberIdsBySyncKey[it.syncKey] }
            val existingGroupMemberIds = if (activeMemberIds.isEmpty() && existingGroup != null) {
                dao.getMemberIdsForGroup(existingGroup.id)
            } else {
                emptyList()
            }
            val allMemberIds = buildList {
                addAll(existingGroupMemberIds)
                addAll(activeMemberIds)
                if (resolvedIdentityId != null) add(resolvedIdentityId)
            }.distinct()

            val resolvedName = snapshot.trip.name.trim().ifEmpty { "Shared trip" }
            val resolvedIcon = TripIconResolver.resolveFromName(resolvedName).name
            val resolvedCurrency = CurrencyOption.fromCode(snapshot.trip.currencyCode).code

            val groupEntity = ExpenseGroupEntity(
                id = existingGroup?.id ?: 0L,
                name = resolvedName,
                iconKey = resolvedIcon,
                colorKey = snapshot.trip.colorKey,
                createdAtEpochMs = existingGroup?.createdAtEpochMs ?: snapshot.trip.createdAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                shareToken = snapshot.trip.shareToken,
                identityMemberId = resolvedIdentityId,
                currencyCode = resolvedCurrency,
                simplifyDebts = snapshot.trip.simplifyDebts,
                customPhotoPath = existingGroup?.customPhotoPath,
                coverPhotoStoragePath = snapshot.trip.coverPhotoStoragePath,
                isManuallySettled = snapshot.trip.isManuallySettled,
                updatedAtEpochMs = snapshot.trip.updatedAtEpochMs
            )

            val localGroupId = dao.saveGroupWithMembers(groupEntity, allMemberIds)

            val coverStoragePath = snapshot.trip.coverPhotoStoragePath
            if (!coverStoragePath.isNullOrBlank()) {
                val cacheFile = PhotoStorageHelper.cachedCloudPhotoFile(context, coverStoragePath)
                if (cacheFile.exists() && existingGroup?.customPhotoPath != cacheFile.absolutePath) {
                    dao.updateGroupCoverPaths(localGroupId, cacheFile.absolutePath, coverStoragePath)
                } else if (!cacheFile.exists()) {
                    pendingPhotoDownloads += {
                        if (backend.downloadPhotoToFile(coverStoragePath, cacheFile)) {
                            dao.updateGroupCoverPaths(localGroupId, cacheFile.absolutePath, coverStoragePath)
                        }
                    }
                }
            } else if (existingGroup?.coverPhotoStoragePath != null && coverStoragePath == null) {
                dao.updateGroupCoverPaths(localGroupId, null, null)
            }

            for (remoteExpense in snapshot.expenses) {
                val existingExpense = dao.getExpenseByGroupAndSyncKey(localGroupId, remoteExpense.syncKey)
                if (remoteExpense.deleted) {
                    if (existingExpense != null) {
                        dao.deleteExpenseById(existingExpense.id)
                    }
                    continue
                }

                if (existingExpense != null && existingExpense.updatedAtEpochMs > remoteExpense.updatedAtEpochMs) {
                    continue
                }

                val payerId = memberIdsBySyncKey[remoteExpense.paidByMemberSyncKey] ?: continue
                val splitsMap = linkedMapOf<Long, Long>()
                for (split in remoteExpense.splits) {
                    val memberId = memberIdsBySyncKey[split.memberSyncKey] ?: continue
                    if (split.owedAmountCents > 0L) {
                        splitsMap[memberId] = split.owedAmountCents
                    }
                }
                if (splitsMap.isEmpty()) continue

                val savedExpenseId = dao.saveExpenseWithSplits(
                    ExpenseEntity(
                        id = existingExpense?.id ?: 0L,
                        groupId = localGroupId,
                        description = remoteExpense.description,
                        totalAmountCents = remoteExpense.totalAmountCents,
                        paidByMemberId = payerId,
                        splitType = remoteExpense.splitType,
                        categoryIconKey = remoteExpense.categoryIconKey,
                        isSettlement = remoteExpense.isSettlement,
                        createdAtEpochMs = remoteExpense.createdAtEpochMs,
                        notes = remoteExpense.notes,
                        syncKey = remoteExpense.syncKey,
                        receiptPhotoPath = existingExpense?.receiptPhotoPath,
                        receiptPhotoStoragePath = remoteExpense.receiptPhotoStoragePath,
                        updatedAtEpochMs = remoteExpense.updatedAtEpochMs,
                        currencyCode = remoteExpense.currencyCode ?: existingExpense?.currencyCode
                    ),
                    splitsMap
                )

                val receiptStoragePath = remoteExpense.receiptPhotoStoragePath
                if (!receiptStoragePath.isNullOrBlank()) {
                    val cacheFile = PhotoStorageHelper.cachedCloudPhotoFile(context, receiptStoragePath)
                    if (cacheFile.exists() && existingExpense?.receiptPhotoPath != cacheFile.absolutePath) {
                        dao.updateExpenseReceiptPaths(savedExpenseId, cacheFile.absolutePath, receiptStoragePath)
                    } else if (!cacheFile.exists()) {
                        pendingPhotoDownloads += {
                            if (backend.downloadPhotoToFile(receiptStoragePath, cacheFile)) {
                                dao.updateExpenseReceiptPaths(savedExpenseId, cacheFile.absolutePath, receiptStoragePath)
                            }
                        }
                    }
                } else if (existingExpense?.receiptPhotoStoragePath != null && receiptStoragePath == null) {
                    dao.updateExpenseReceiptPaths(savedExpenseId, null, null)
                }
            }

            if (snapshot.activityLogs.isNotEmpty()) {
                val logEntities = snapshot.activityLogs.map { remoteLog ->
                    TripActivityLogEntity(
                        groupId = localGroupId,
                        syncKey = remoteLog.syncKey,
                        eventType = remoteLog.eventType,
                        actorMemberSyncKey = remoteLog.actorMemberSyncKey,
                        actorName = remoteLog.actorName,
                        title = remoteLog.title,
                        detail = remoteLog.detail,
                        amountCents = remoteLog.amountCents,
                        currencyCode = remoteLog.currencyCode,
                        relatedExpenseSyncKey = remoteLog.relatedExpenseSyncKey,
                        createdAtEpochMs = remoteLog.createdAtEpochMs
                    )
                }
                dao.insertActivityLogs(logEntities)
            }
        }

        for (downloadOp in pendingPhotoDownloads) {
            scope.launch { downloadOp() }
        }
    }
}
