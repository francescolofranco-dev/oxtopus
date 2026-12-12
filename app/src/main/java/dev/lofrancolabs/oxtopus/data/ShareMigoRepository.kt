package dev.lofrancolabs.oxtopus.data

import androidx.room.withTransaction
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.ExchangeRateTable
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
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
        val coverPhotoChanged = existing?.customPhotoPath != customPhotoPath
        val now = System.currentTimeMillis()
        val entity = ExpenseGroupEntity(
            id = groupId ?: 0L,
            name = trimmedName,
            iconKey = resolvedIcon.name,
            colorKey = GroupThemeColor.MINT.name,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            shareToken = existing?.shareToken ?: InviteLinkCodec.generateSecureShareToken(),
            identityMemberId = existing?.identityMemberId ?: currentUser?.id,
            currencyCode = currency.code,
            simplifyDebts = simplifyDebts,
            customPhotoPath = customPhotoPath,
            coverPhotoStoragePath = if (coverPhotoChanged) null else existing?.coverPhotoStoragePath,
            isManuallySettled = existing?.isManuallySettled ?: false,
            updatedAtEpochMs = now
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
        val existingGroup = dao.getGroupByShareToken(payload.shareToken)
        if (existingGroup != null) {
            return@withTransaction existingGroup.id
        }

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

        val groupIdentityId = chosenIdentityId ?: currentUser?.id
        val resolvedTripName = payload.groupName.trim().ifEmpty { "Shared trip" }
        val resolvedCurrency = CurrencyOption.fromCode(payload.currencyCode).code

        val groupEntity = ExpenseGroupEntity(
            id = 0L,
            name = resolvedTripName,
            iconKey = TripIconResolver.resolveFromName(resolvedTripName).name,
            colorKey = GroupThemeColor.MINT.name,
            createdAtEpochMs = System.currentTimeMillis(),
            shareToken = payload.shareToken,
            identityMemberId = groupIdentityId,
            currencyCode = resolvedCurrency,
            simplifyDebts = payload.simplifyDebts,
            customPhotoPath = null,
            isManuallySettled = false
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
                receiptPhotoPath = existingExpense?.receiptPhotoPath,
                currencyCode = resolvedCurrency
            )
            dao.saveExpenseWithSplits(expenseEntity, splitsMap)
        }

        localGroupId
    }

    suspend fun getExpenseReceiptPath(expenseId: Long): String? =
        dao.getExpenseById(expenseId)?.receiptPhotoPath

    suspend fun getGroupById(groupId: Long): ExpenseGroupEntity? =
        dao.getGroupById(groupId)

    suspend fun getGroupByShareToken(shareToken: String): ExpenseGroupEntity? =
        dao.getGroupByShareToken(shareToken)

    suspend fun getMemberById(memberId: Long): MemberEntity? =
        dao.getMemberById(memberId)

    suspend fun getExpenseById(expenseId: Long): ExpenseEntity? =
        dao.getExpenseById(expenseId)

    suspend fun getGroupCleanupPhotoPaths(groupId: Long): List<String> =
        listOfNotNull(dao.getGroupById(groupId)?.customPhotoPath) + dao.getReceiptPathsForGroup(groupId)

    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long) {
        dao.removeMemberFromGroup(groupId, memberId)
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
        createdAtEpochMs: Long? = null,
        currency: CurrencyOption? = null
    ): Long = database.withTransaction {
        val existing = expenseId?.let { dao.getExpenseById(it) }
        val groupCurrency = dao.getGroupById(groupId)?.currencyCode ?: CurrencyOption.EUR.code
        val resolvedCurrencyCode = currency?.code ?: existing?.currencyCode ?: groupCurrency
        val receiptChanged = existing?.receiptPhotoPath != receiptPhotoPath
        val now = System.currentTimeMillis()
        val entity = ExpenseEntity(
            id = expenseId ?: 0L,
            groupId = groupId,
            description = description.trim(),
            totalAmountCents = totalAmountCents,
            paidByMemberId = paidByMemberId,
            splitType = splitType.name,
            categoryIconKey = categoryIconKey.name,
            isSettlement = false,
            createdAtEpochMs = createdAtEpochMs ?: existing?.createdAtEpochMs ?: now,
            notes = notes.trim(),
            syncKey = existing?.syncKey ?: InviteLinkCodec.generateCompactSyncKey(),
            receiptPhotoPath = receiptPhotoPath,
            receiptPhotoStoragePath = if (receiptChanged) null else existing?.receiptPhotoStoragePath,
            updatedAtEpochMs = now,
            currencyCode = resolvedCurrencyCode
        )
        val savedId = dao.saveExpenseWithSplits(entity, splitsByMember)
        if (expenseId == null) {
            dao.updateGroupManuallySettled(groupId, false)
        }
        savedId
    }

    suspend fun recordSettlement(
        groupId: Long,
        payerMemberId: Long,
        receiverMemberId: Long,
        amountCents: Long,
        notes: String = "",
        currency: CurrencyOption? = null
    ): Long {
        val groupCurrency = dao.getGroupById(groupId)?.currencyCode ?: CurrencyOption.EUR.code
        val entity = ExpenseEntity(
            groupId = groupId,
            description = "Settlement recorded",
            totalAmountCents = amountCents,
            paidByMemberId = payerMemberId,
            splitType = SplitType.EXACT.name,
            categoryIconKey = IconKey.CHECK.name,
            isSettlement = true,
            createdAtEpochMs = System.currentTimeMillis(),
            notes = notes.trim(),
            currencyCode = currency?.code ?: groupCurrency
        )
        return dao.saveExpenseWithSplits(entity, mapOf(receiverMemberId to amountCents))
    }

    suspend fun recordSettlements(
        groupId: Long,
        transfers: List<SuggestedTransfer>,
        description: String = "Settled up",
        notes: String = "Settled outside Oxtopus",
        markTripSettled: Boolean = false
    ): List<Long> = database.withTransaction {
        val baseTime = System.currentTimeMillis()
        val insertedIds = mutableListOf<Long>()
        transfers.forEachIndexed { index, transfer ->
            if (transfer.amountCents > 0L && transfer.fromMemberId != transfer.toMemberId) {
                val entity = ExpenseEntity(
                    groupId = groupId,
                    description = description,
                    totalAmountCents = transfer.amountCents,
                    paidByMemberId = transfer.fromMemberId,
                    splitType = SplitType.EXACT.name,
                    categoryIconKey = IconKey.CHECK.name,
                    isSettlement = true,
                    createdAtEpochMs = baseTime + index,
                    notes = notes.trim(),
                    currencyCode = transfer.currency.code
                )
                insertedIds += dao.saveExpenseWithSplits(entity, mapOf(transfer.toMemberId to transfer.amountCents))
            }
        }
        if (markTripSettled) {
            dao.updateGroupManuallySettled(groupId, true)
        }
        insertedIds
    }

    suspend fun convertTripExpensesToCurrency(
        groupId: Long,
        targetCurrency: CurrencyOption,
        rates: ExchangeRateTable
    ): List<Long> = database.withTransaction {
        val group = dao.getGroupById(groupId) ?: return@withTransaction emptyList()
        val groupFallbackCurrency = CurrencyOption.fromCode(group.currencyCode)
        val now = System.currentTimeMillis()
        if (group.currencyCode != targetCurrency.code) {
            dao.updateGroup(
                group.copy(
                    currencyCode = targetCurrency.code,
                    updatedAtEpochMs = now
                )
            )
        }
        val updatedIds = mutableListOf<Long>()
        val expenses = dao.getExpensesWithSplitsForGroup(groupId)
        for (rel in expenses) {
            val exp = rel.expense
            val sourceCurrency = exp.currencyCode?.let { CurrencyOption.fromCode(it) } ?: groupFallbackCurrency
            if (sourceCurrency == targetCurrency && exp.currencyCode == targetCurrency.code) continue

            val splitMap = rel.splits.associate { it.memberId to it.owedAmountCents }
            val (convertedTotal, convertedSplits) = CurrencyConverter.convertExpenseSplits(
                totalAmountCents = exp.totalAmountCents,
                splits = splitMap,
                from = sourceCurrency,
                to = targetCurrency,
                table = rates
            )
            val updatedEntity = exp.copy(
                totalAmountCents = convertedTotal,
                currencyCode = targetCurrency.code,
                updatedAtEpochMs = now
            )
            dao.saveExpenseWithSplits(updatedEntity, convertedSplits)
            updatedIds += exp.id
        }
        updatedIds
    }

    suspend fun setTripManuallySettled(groupId: Long, settled: Boolean) {
        dao.updateGroupManuallySettled(groupId, settled)
    }

    suspend fun deleteExpense(expenseId: Long) = database.withTransaction {
        val existing = dao.getExpenseById(expenseId)
        dao.deleteExpenseById(expenseId)
        if (existing?.isSettlement == true) {
            dao.updateGroupManuallySettled(existing.groupId, false)
        }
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
                userEmail = preferences.userEmail.trim(),
                currencyCode = existingPrefs?.currencyCode ?: "EUR",
                themeMode = preferences.themeMode.name,
                simplifyDebts = preferences.simplifyDebts,
                avatarPhotoPath = preferences.avatarPhotoPath,
                avatarStoragePath = if (existingPrefs?.avatarPhotoPath != preferences.avatarPhotoPath) null else existingPrefs?.avatarStoragePath,
                defaultSplitType = preferences.defaultSplitType.name,
                pushNotificationsEnabled = preferences.pushNotificationsEnabled,
                emailNotificationsEnabled = preferences.emailNotificationsEnabled
            )
        )
    }

    companion object {
        fun mapPreferences(entity: UserPreferencesEntity?): UserPreferences {
            if (entity == null) return UserPreferences()
            return UserPreferences(
                userName = entity.userName,
                userEmail = entity.userEmail,
                avatarPhotoPath = entity.avatarPhotoPath,
                themeMode = ThemeMode.fromName(entity.themeMode),
                simplifyDebts = entity.simplifyDebts,
                defaultSplitType = SplitType.fromName(entity.defaultSplitType),
                pushNotificationsEnabled = entity.pushNotificationsEnabled,
                emailNotificationsEnabled = entity.emailNotificationsEnabled
            )
        }
    }
}
