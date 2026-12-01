package dev.lofrancolabs.oxtopus.data

import androidx.room.withTransaction
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.model.UserPreferences
import kotlinx.coroutines.flow.Flow

class ShareMigoRepository(
    private val database: ShareMigoDatabase,
    private val dao: ShareMigoDao
) {

    val membersFlow: Flow<List<MemberEntity>> = dao.observeMembers()
    val groupsWithMembersFlow: Flow<List<GroupWithMembersRelation>> = dao.observeGroupsWithMembers()
    val expensesWithSplitsFlow: Flow<List<ExpenseWithSplitsRelation>> = dao.observeExpensesWithSplits()
    val preferencesFlow: Flow<UserPreferencesEntity?> = dao.observePreferences()

    suspend fun ensureSeeded() {
        SeedData.populateIfEmpty(dao)
    }

    suspend fun saveGroup(
        groupId: Long?,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Boolean,
        customPhotoPath: String?
    ): Long {
        val currentUser = dao.getCurrentUser()
        val existing = groupId?.let { dao.getGroupById(it) }
        val finalMembers = if (existing != null) {
            dao.getMemberIdsForGroup(existing.id).ifEmpty { listOfNotNull(currentUser?.id) }
        } else {
            listOfNotNull(currentUser?.id)
        }

        val trimmedName = name.trim()
        val resolvedIcon = TripIconResolver.resolveFromName(trimmedName)
        val entity = ExpenseGroupEntity(
            id = groupId ?: 0L,
            name = trimmedName,
            iconKey = resolvedIcon.name,
            colorKey = GroupThemeColor.MINT.name,
            createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis(),
            shareToken = existing?.shareToken ?: InviteLinkCodec.generateSecureShareToken(),
            identityMemberId = existing?.identityMemberId ?: currentUser?.id,
            currencyCode = currency.code,
            simplifyDebts = simplifyDebts,
            customPhotoPath = customPhotoPath
        )
        return dao.saveGroupWithMembers(entity, finalMembers)
    }

    suspend fun toggleTripSimplifyDebts(groupId: Long, enabled: Boolean) {
        dao.updateGroupSimplifyDebts(groupId, enabled)
    }

    suspend fun switchGroupIdentity(groupId: Long, memberId: Long) {
        dao.updateGroupIdentity(groupId, memberId)
    }

    suspend fun importOrMergeSharedTrip(
        payload: SharedTripPayload,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor
    ): Long = database.withTransaction {
        val memberIdsBySyncKey = linkedMapOf<String, Long>()
        for (sharedMember in payload.members) {
            val existingMember = dao.getMemberBySyncKey(sharedMember.syncKey)
            val memberId = if (existingMember != null) {
                if (existingMember.name != sharedMember.name) {
                    dao.updateMember(existingMember.copy(name = sharedMember.name))
                }
                existingMember.id
            } else {
                dao.insertMember(
                    MemberEntity(
                        name = sharedMember.name.trim().ifEmpty { "Friend" },
                        isCurrentUser = false,
                        avatarColorKey = sharedMember.avatarColorKey,
                        syncKey = sharedMember.syncKey
                    )
                )
            }
            memberIdsBySyncKey[sharedMember.syncKey] = memberId
        }

        val currentUser = dao.getCurrentUser()
        var chosenIdentityId: Long? = claimedMemberSyncKey?.let { memberIdsBySyncKey[it] }

        val trimmedNewName = newMemberName?.trim().orEmpty()
        if (chosenIdentityId == null && trimmedNewName.isNotEmpty()) {
            val createdId = dao.insertMember(
                MemberEntity(
                    name = trimmedNewName,
                    isCurrentUser = false,
                    avatarColorKey = newMemberColor.name,
                    syncKey = InviteLinkCodec.generateCompactSyncKey()
                )
            )
            chosenIdentityId = createdId

            val existingPrefs = dao.getPreferences()
            if (existingPrefs == null || existingPrefs.userName == SeedData.DEFAULT_USER_NAME) {
                if (currentUser != null) {
                    dao.updateMember(currentUser.copy(name = trimmedNewName))
                }
                dao.upsertPreferences(
                    (existingPrefs ?: UserPreferencesEntity()).copy(userName = trimmedNewName)
                )
            }
        }

        val existingGroup = dao.getGroupByShareToken(payload.shareToken)
        val groupIdentityId = chosenIdentityId ?: existingGroup?.identityMemberId ?: currentUser?.id
        val resolvedTripName = payload.groupName.trim().ifEmpty { "Shared trip" }
        val resolvedCurrency = CurrencyOption.fromCode(payload.currencyCode).code

        val groupEntity = ExpenseGroupEntity(
            id = existingGroup?.id ?: 0L,
            name = resolvedTripName,
            iconKey = TripIconResolver.resolveFromName(resolvedTripName).name,
            colorKey = GroupThemeColor.MINT.name,
            createdAtEpochMs = existingGroup?.createdAtEpochMs ?: System.currentTimeMillis(),
            shareToken = payload.shareToken,
            identityMemberId = groupIdentityId,
            currencyCode = resolvedCurrency,
            simplifyDebts = payload.simplifyDebts,
            customPhotoPath = existingGroup?.customPhotoPath
        )

        val allGroupMemberIds = buildList {
            addAll(memberIdsBySyncKey.values)
            if (groupIdentityId != null) add(groupIdentityId)
        }.distinct()

        val localGroupId = dao.saveGroupWithMembers(groupEntity, allGroupMemberIds)

        for (sharedExpense in payload.expenses) {
            val payerId = memberIdsBySyncKey[sharedExpense.paidByMemberSyncKey] ?: continue
            val splitsMap = linkedMapOf<Long, Long>()
            for (split in sharedExpense.splits) {
                val memberId = memberIdsBySyncKey[split.memberSyncKey] ?: continue
                if (split.owedAmountCents > 0L) {
                    splitsMap[memberId] = split.owedAmountCents
                }
            }
            if (splitsMap.isEmpty()) continue

            val existingExpense = dao.getExpenseByGroupAndSyncKey(localGroupId, sharedExpense.syncKey)
            val expenseEntity = ExpenseEntity(
                id = existingExpense?.id ?: 0L,
                groupId = localGroupId,
                description = sharedExpense.description,
                totalAmountCents = sharedExpense.totalAmountCents,
                paidByMemberId = payerId,
                splitType = sharedExpense.splitType,
                categoryIconKey = sharedExpense.categoryIconKey,
                isSettlement = sharedExpense.isSettlement,
                createdAtEpochMs = sharedExpense.createdAtEpochMs,
                notes = sharedExpense.notes,
                syncKey = sharedExpense.syncKey,
                receiptPhotoPath = existingExpense?.receiptPhotoPath
            )
            dao.saveExpenseWithSplits(expenseEntity, splitsMap)
        }

        localGroupId
    }

    suspend fun getExpenseReceiptPath(expenseId: Long): String? =
        dao.getExpenseById(expenseId)?.receiptPhotoPath

    suspend fun getGroupCleanupPhotoPaths(groupId: Long): List<String> =
        listOfNotNull(dao.getGroupById(groupId)?.customPhotoPath) + dao.getReceiptPathsForGroup(groupId)

    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long) {
        dao.removeMemberFromGroup(groupId, memberId)
    }

    suspend fun addNewMemberToGroup(
        groupId: Long,
        name: String,
        avatarColor: GroupThemeColor
    ) = database.withTransaction {
        val memberId = dao.insertMember(
            MemberEntity(
                name = name.trim(),
                isCurrentUser = false,
                avatarColorKey = avatarColor.name
            )
        )
        dao.insertGroupMemberCrossRef(
            GroupMemberCrossRef(groupId = groupId, memberId = memberId)
        )
    }

    suspend fun addExistingMemberToGroup(groupId: Long, memberId: Long) {
        dao.insertGroupMemberCrossRef(
            GroupMemberCrossRef(groupId = groupId, memberId = memberId)
        )
    }

    suspend fun leaveGroup(groupId: Long) {
        dao.deleteGroupById(groupId)
    }

    suspend fun deleteGroup(groupId: Long) {
        if (dao.getMemberIdsForGroup(groupId).size <= 1) {
            dao.deleteGroupById(groupId)
        }
    }

    suspend fun saveExpense(
        expenseId: Long?,
        groupId: Long,
        description: String,
        totalAmountCents: Long,
        paidByMemberId: Long,
        splitType: SplitType,
        categoryIconKey: IconKey = IconKey.RECEIPT,
        splitsByMember: Map<Long, Long>,
        notes: String = "",
        receiptPhotoPath: String? = null,
        createdAtEpochMs: Long? = null
    ): Long {
        val existing = expenseId?.let { dao.getExpenseById(it) }
        val entity = ExpenseEntity(
            id = expenseId ?: 0L,
            groupId = groupId,
            description = description.trim(),
            totalAmountCents = totalAmountCents,
            paidByMemberId = paidByMemberId,
            splitType = splitType.name,
            categoryIconKey = categoryIconKey.name,
            isSettlement = false,
            createdAtEpochMs = createdAtEpochMs ?: existing?.createdAtEpochMs ?: System.currentTimeMillis(),
            notes = notes.trim(),
            syncKey = existing?.syncKey ?: InviteLinkCodec.generateCompactSyncKey(),
            receiptPhotoPath = receiptPhotoPath
        )
        return dao.saveExpenseWithSplits(entity, splitsByMember)
    }

    suspend fun recordSettlement(
        groupId: Long,
        payerMemberId: Long,
        receiverMemberId: Long,
        amountCents: Long,
        notes: String = ""
    ): Long {
        val entity = ExpenseEntity(
            groupId = groupId,
            description = "Settlement recorded",
            totalAmountCents = amountCents,
            paidByMemberId = payerMemberId,
            splitType = SplitType.EXACT.name,
            categoryIconKey = IconKey.CHECK.name,
            isSettlement = true,
            createdAtEpochMs = System.currentTimeMillis(),
            notes = notes.trim()
        )
        return dao.saveExpenseWithSplits(entity, mapOf(receiverMemberId to amountCents))
    }

    suspend fun deleteExpense(expenseId: Long) {
        dao.deleteExpenseById(expenseId)
    }

    suspend fun updatePreferences(preferences: UserPreferences) {
        val existingPrefs = dao.getPreferences()
        val currentUser = dao.getCurrentUser()
        val trimmedName = preferences.userName.trim().ifEmpty { SeedData.DEFAULT_USER_NAME }
        if (currentUser != null && currentUser.name != trimmedName) {
            dao.updateMember(currentUser.copy(name = trimmedName))
        }
        dao.upsertPreferences(
            UserPreferencesEntity(
                id = 1,
                userName = trimmedName,
                currencyCode = existingPrefs?.currencyCode ?: "EUR",
                themeMode = preferences.themeMode.name,
                simplifyDebts = preferences.simplifyDebts,
                avatarPhotoPath = preferences.avatarPhotoPath,
                defaultSplitType = preferences.defaultSplitType.name
            )
        )
    }

    companion object {
        fun mapPreferences(entity: UserPreferencesEntity?): UserPreferences {
            if (entity == null) return UserPreferences()
            return UserPreferences(
                userName = entity.userName,
                avatarPhotoPath = entity.avatarPhotoPath,
                themeMode = ThemeMode.fromName(entity.themeMode),
                simplifyDebts = entity.simplifyDebts,
                defaultSplitType = SplitType.fromName(entity.defaultSplitType)
            )
        }
    }
}
