package dev.lofrancolabs.oxtopus.data.cloud

data class CloudSplitDoc(
    val memberSyncKey: String,
    val owedAmountCents: Long
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "memberSyncKey" to memberSyncKey,
        "owedAmountCents" to owedAmountCents
    )

    companion object {
        fun fromMap(map: Map<*, *>): CloudSplitDoc? {
            val memberSyncKey = (map["memberSyncKey"] as? String)?.trim().orEmpty()
            val owedAmountCents = (map["owedAmountCents"] as? Number)?.toLong() ?: return null
            if (memberSyncKey.isEmpty()) return null
            return CloudSplitDoc(memberSyncKey = memberSyncKey, owedAmountCents = owedAmountCents)
        }
    }
}

data class CloudExpenseDoc(
    val syncKey: String,
    val description: String,
    val totalAmountCents: Long,
    val paidByMemberSyncKey: String,
    val splitType: String,
    val categoryIconKey: String,
    val isSettlement: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val notes: String = "",
    val splits: List<CloudSplitDoc> = emptyList(),
    val receiptPhotoStoragePath: String? = null,
    val deleted: Boolean = false,
    val deletedByUid: String? = null,
    val deletedByName: String? = null,
    val actorUid: String? = null,
    val actorName: String? = null,
    val currencyCode: String? = null,
    val silentUpdate: Boolean = false
) {
    fun toMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "syncKey" to syncKey,
        "description" to description,
        "totalAmountCents" to totalAmountCents,
        "paidByMemberSyncKey" to paidByMemberSyncKey,
        "splitType" to splitType,
        "categoryIconKey" to categoryIconKey,
        "isSettlement" to isSettlement,
        "createdAtEpochMs" to createdAtEpochMs,
        "updatedAtEpochMs" to updatedAtEpochMs,
        "notes" to notes,
        "splits" to splits.map { it.toMap() },
        "receiptPhotoStoragePath" to receiptPhotoStoragePath,
        "deleted" to deleted,
        "deletedByUid" to deletedByUid,
        "deletedByName" to deletedByName,
        "actorUid" to actorUid,
        "actorName" to actorName
    ).apply {
        if (!currencyCode.isNullOrBlank()) {
            put("currencyCode", currencyCode)
        }
        if (silentUpdate) {
            put("silentUpdate", true)
        }
    }

    companion object {
        fun fromMap(map: Map<*, *>, fallbackSyncKey: String = ""): CloudExpenseDoc? {
            val syncKey = (map["syncKey"] as? String)?.trim()?.ifEmpty { fallbackSyncKey } ?: fallbackSyncKey
            if (syncKey.isEmpty()) return null
            val description = (map["description"] as? String).orEmpty()
            val totalAmountCents = (map["totalAmountCents"] as? Number)?.toLong() ?: 0L
            val paidBy = (map["paidByMemberSyncKey"] as? String)?.trim().orEmpty()
            if (paidBy.isEmpty()) return null
            val splitType = (map["splitType"] as? String)?.ifBlank { "EQUAL" } ?: "EQUAL"
            val categoryIconKey = (map["categoryIconKey"] as? String)?.ifBlank { "RECEIPT" } ?: "RECEIPT"
            val isSettlement = map["isSettlement"] as? Boolean ?: false
            val createdAt = (map["createdAtEpochMs"] as? Number)?.toLong() ?: 0L
            val updatedAt = (map["updatedAtEpochMs"] as? Number)?.toLong() ?: createdAt
            val notes = (map["notes"] as? String).orEmpty()
            val rawSplits = (map["splits"] as? List<*>) ?: emptyList<Any?>()
            val splits = rawSplits.mapNotNull { entry ->
                (entry as? Map<*, *>)?.let { CloudSplitDoc.fromMap(it) }
            }
            return CloudExpenseDoc(
                syncKey = syncKey,
                description = description,
                totalAmountCents = totalAmountCents,
                paidByMemberSyncKey = paidBy,
                splitType = splitType,
                categoryIconKey = categoryIconKey,
                isSettlement = isSettlement,
                createdAtEpochMs = createdAt,
                updatedAtEpochMs = updatedAt,
                notes = notes,
                splits = splits,
                receiptPhotoStoragePath = (map["receiptPhotoStoragePath"] as? String)?.takeIf { it.isNotBlank() },
                deleted = map["deleted"] as? Boolean ?: false,
                deletedByUid = (map["deletedByUid"] as? String)?.takeIf { it.isNotBlank() },
                deletedByName = (map["deletedByName"] as? String)?.takeIf { it.isNotBlank() },
                actorUid = (map["actorUid"] as? String)?.takeIf { it.isNotBlank() },
                actorName = (map["actorName"] as? String)?.takeIf { it.isNotBlank() },
                currencyCode = (map["currencyCode"] as? String)?.takeIf { it.isNotBlank() }
            )
        }
    }
}

data class CloudMemberDoc(
    val syncKey: String,
    val name: String,
    val avatarColorKey: String = "SAND",
    val avatarStoragePath: String? = null,
    val claimedByUid: String? = null,
    val leftTrip: Boolean = false,
    val updatedAtEpochMs: Long = 0L
) {
    fun toMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "syncKey" to syncKey,
        "name" to name,
        "avatarColorKey" to avatarColorKey,
        "avatarStoragePath" to avatarStoragePath,
        "leftTrip" to leftTrip,
        "updatedAtEpochMs" to updatedAtEpochMs
    ).apply {
        if (claimedByUid != null) {
            put("claimedByUid", claimedByUid)
        }
    }

    companion object {
        fun fromMap(map: Map<*, *>, fallbackSyncKey: String = ""): CloudMemberDoc? {
            val syncKey = (map["syncKey"] as? String)?.trim()?.ifEmpty { fallbackSyncKey } ?: fallbackSyncKey
            if (syncKey.isEmpty()) return null
            val name = (map["name"] as? String)?.trim()?.ifEmpty { "Friend" } ?: "Friend"
            val color = (map["avatarColorKey"] as? String)?.ifBlank { "SAND" } ?: "SAND"
            val updatedAt = (map["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
            return CloudMemberDoc(
                syncKey = syncKey,
                name = name,
                avatarColorKey = color,
                avatarStoragePath = (map["avatarStoragePath"] as? String)?.takeIf { it.isNotBlank() },
                claimedByUid = (map["claimedByUid"] as? String)?.takeIf { it.isNotBlank() },
                leftTrip = (map["leftTrip"] as? Boolean) ?: false,
                updatedAtEpochMs = updatedAt
            )
        }
    }
}

data class CloudTripDoc(
    val shareToken: String,
    val name: String,
    val iconKey: String,
    val colorKey: String,
    val currencyCode: String,
    val simplifyDebts: Boolean,
    val isManuallySettled: Boolean,
    val coverPhotoStoragePath: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val memberUids: List<String> = emptyList(),
    val lastActorUid: String? = null,
    val lastActorName: String? = null
) {
    fun toMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "shareToken" to shareToken,
        "name" to name,
        "iconKey" to iconKey,
        "colorKey" to colorKey,
        "currencyCode" to currencyCode,
        "simplifyDebts" to simplifyDebts,
        "isManuallySettled" to isManuallySettled,
        "coverPhotoStoragePath" to coverPhotoStoragePath,
        "createdAtEpochMs" to createdAtEpochMs,
        "updatedAtEpochMs" to updatedAtEpochMs,
        "memberUids" to memberUids,
        "lastActorUid" to lastActorUid,
        "lastActorName" to lastActorName
    )

    fun toUpdateMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "shareToken" to shareToken,
        "name" to name,
        "iconKey" to iconKey,
        "colorKey" to colorKey,
        "currencyCode" to currencyCode,
        "simplifyDebts" to simplifyDebts,
        "isManuallySettled" to isManuallySettled,
        "coverPhotoStoragePath" to coverPhotoStoragePath,
        "updatedAtEpochMs" to updatedAtEpochMs,
        "lastActorUid" to lastActorUid,
        "lastActorName" to lastActorName
    )

    companion object {
        fun fromMap(map: Map<*, *>, fallbackShareToken: String = ""): CloudTripDoc? {
            val shareToken = (map["shareToken"] as? String)?.trim()?.ifEmpty { fallbackShareToken } ?: fallbackShareToken
            if (shareToken.isEmpty()) return null
            val name = (map["name"] as? String)?.trim()?.ifEmpty { "Shared trip" } ?: "Shared trip"
            val iconKey = (map["iconKey"] as? String)?.ifBlank { "PLANE" } ?: "PLANE"
            val colorKey = (map["colorKey"] as? String)?.ifBlank { "MINT" } ?: "MINT"
            val currencyCode = (map["currencyCode"] as? String)?.ifBlank { "EUR" } ?: "EUR"
            val simplifyDebts = map["simplifyDebts"] as? Boolean ?: true
            val isManuallySettled = map["isManuallySettled"] as? Boolean ?: false
            val createdAt = (map["createdAtEpochMs"] as? Number)?.toLong() ?: 0L
            val updatedAt = (map["updatedAtEpochMs"] as? Number)?.toLong() ?: createdAt
            val rawUids = (map["memberUids"] as? List<*>) ?: emptyList<Any?>()
            val memberUids = rawUids.mapNotNull { (it as? String)?.takeIf { u -> u.isNotBlank() } }
            return CloudTripDoc(
                shareToken = shareToken,
                name = name,
                iconKey = iconKey,
                colorKey = colorKey,
                currencyCode = currencyCode,
                simplifyDebts = simplifyDebts,
                isManuallySettled = isManuallySettled,
                coverPhotoStoragePath = (map["coverPhotoStoragePath"] as? String)?.takeIf { it.isNotBlank() },
                createdAtEpochMs = createdAt,
                updatedAtEpochMs = updatedAt,
                memberUids = memberUids,
                lastActorUid = (map["lastActorUid"] as? String)?.takeIf { it.isNotBlank() },
                lastActorName = (map["lastActorName"] as? String)?.takeIf { it.isNotBlank() }
            )
        }
    }
}

data class CloudActivityLogDoc(
    val syncKey: String,
    val eventType: String,
    val actorMemberSyncKey: String? = null,
    val actorUid: String? = null,
    val actorName: String,
    val title: String,
    val detail: String = "",
    val amountCents: Long? = null,
    val currencyCode: String? = null,
    val relatedExpenseSyncKey: String? = null,
    val createdAtEpochMs: Long
) {
    fun toMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "syncKey" to syncKey,
        "eventType" to eventType,
        "actorMemberSyncKey" to actorMemberSyncKey,
        "actorUid" to actorUid,
        "actorName" to actorName,
        "title" to title,
        "detail" to detail,
        "amountCents" to amountCents,
        "currencyCode" to currencyCode,
        "relatedExpenseSyncKey" to relatedExpenseSyncKey,
        "createdAtEpochMs" to createdAtEpochMs
    )

    companion object {
        fun fromMap(map: Map<*, *>, fallbackSyncKey: String = ""): CloudActivityLogDoc? {
            val syncKey = (map["syncKey"] as? String)?.trim()?.ifEmpty { fallbackSyncKey } ?: fallbackSyncKey
            if (syncKey.isEmpty()) return null
            val eventType = (map["eventType"] as? String)?.trim().orEmpty()
            if (eventType.isEmpty()) return null
            val actorName = (map["actorName"] as? String)?.trim().orEmpty()
            val title = (map["title"] as? String).orEmpty()
            val detail = (map["detail"] as? String).orEmpty()
            val amountCents = (map["amountCents"] as? Number)?.toLong()
            val currencyCode = (map["currencyCode"] as? String)?.takeIf { it.isNotBlank() }
            val createdAtEpochMs = (map["createdAtEpochMs"] as? Number)?.toLong() ?: 0L
            return CloudActivityLogDoc(
                syncKey = syncKey,
                eventType = eventType,
                actorMemberSyncKey = (map["actorMemberSyncKey"] as? String)?.takeIf { it.isNotBlank() },
                actorUid = (map["actorUid"] as? String)?.takeIf { it.isNotBlank() },
                actorName = actorName,
                title = title,
                detail = detail,
                amountCents = amountCents,
                currencyCode = currencyCode,
                relatedExpenseSyncKey = (map["relatedExpenseSyncKey"] as? String)?.takeIf { it.isNotBlank() },
                createdAtEpochMs = createdAtEpochMs
            )
        }
    }
}

data class CloudTripSnapshot(
    val trip: CloudTripDoc,
    val members: List<CloudMemberDoc>,
    val expenses: List<CloudExpenseDoc>,
    val activityLogs: List<CloudActivityLogDoc> = emptyList()
)

data class CloudUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val avatarStoragePath: String? = null,
    val pushNotificationsEnabled: Boolean = true,
    val emailNotificationsEnabled: Boolean = true,
    val pushNotificationPreferences: Map<String, Boolean> = emptyMap(),
    val emailNotificationPreferences: Map<String, Boolean> = emptyMap(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any?> = hashMapOf<String, Any?>(
        "uid" to uid,
        "displayName" to displayName.take(100),
        "email" to email.trim().take(254),
        "avatarStoragePath" to avatarStoragePath,
        "pushNotificationsEnabled" to pushNotificationsEnabled,
        "emailNotificationsEnabled" to emailNotificationsEnabled,
        "pushNotificationPreferences" to pushNotificationPreferences,
        "emailNotificationPreferences" to emailNotificationPreferences,
        "updatedAtEpochMs" to updatedAtEpochMs
    )
}

object CloudStoragePaths {
    const val MAX_AVATAR_BYTES = 512 * 1024
    const val MAX_COVER_BYTES = 1024 * 1024
    const val MAX_RECEIPT_BYTES = 2 * 1024 * 1024

    fun coverPath(shareToken: String, fileId: String): String =
        "trips/$shareToken/cover/$fileId.jpg"

    fun receiptPath(shareToken: String, expenseSyncKey: String, fileId: String): String =
        "trips/$shareToken/receipts/$expenseSyncKey/$fileId.jpg"

    fun avatarPath(uid: String, fileId: String): String =
        "users/$uid/avatar/$fileId.jpg"
}
