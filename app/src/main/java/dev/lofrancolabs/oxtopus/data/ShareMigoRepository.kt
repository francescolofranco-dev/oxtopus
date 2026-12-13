package dev.lofrancolabs.oxtopus.data

import androidx.room.withTransaction
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.ExchangeRateTable
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.domain.TripActivityLogHelper
import dev.lofrancolabs.oxtopus.domain.TripDateFormatter
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.model.TripActivityEventType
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
    val activityLogsFlow: Flow<List<TripActivityLogEntity>> = dao.observeActivityLogs()

    private suspend fun resolveActorForGroup(group: ExpenseGroupEntity?): Pair<String?, String> {
        val identityMember = group?.identityMemberId?.let { dao.getMemberById(it) } ?: dao.getCurrentUser()
        val prefsName = dao.getPreferences()?.userName?.trim()
        val actorName = prefsName?.takeIf { it.isNotEmpty() && !it.equals("You", ignoreCase = true) }
            ?: identityMember?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Someone"
        return identityMember?.syncKey?.takeIf { it.isNotBlank() } to actorName
    }

    private suspend fun recordActivityLog(
        groupId: Long,
        eventType: TripActivityEventType,
        title: String,
        detail: String = "",
        amountCents: Long? = null,
        currencyCode: String? = null,
        relatedExpenseSyncKey: String? = null,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        actorMemberSyncKeyOverride: String? = null,
        actorNameOverride: String? = null
    ) {
        val group = dao.getGroupById(groupId)
        val (resolvedSyncKey, resolvedName) = resolveActorForGroup(group)
        dao.insertActivityLog(
            TripActivityLogEntity(
                groupId = groupId,
                syncKey = InviteLinkCodec.generateCompactSyncKey(),
                eventType = eventType.wireKey,
                actorMemberSyncKey = actorMemberSyncKeyOverride ?: resolvedSyncKey,
                actorName = actorNameOverride ?: resolvedName,
                title = title,
                detail = detail,
                amountCents = amountCents,
                currencyCode = currencyCode,
                relatedExpenseSyncKey = relatedExpenseSyncKey,
                createdAtEpochMs = createdAtEpochMs
            )
        )
    }

    suspend fun ensureSeeded() {
        SeedData.populateIfEmpty(dao)
    }

    suspend fun saveGroup(
        groupId: Long?,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Boolean,
        customPhotoPath: String?
    ): Long = database.withTransaction {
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
        val savedId = dao.saveGroupWithMembers(entity, finalMembers)
        if (existing == null) {
            recordActivityLog(
                groupId = savedId,
                eventType = TripActivityEventType.TRIP_CREATED,
                title = trimmedName,
                detail = "Default currency ${currency.code}",
                createdAtEpochMs = now
            )
        } else {
            val detail = TripActivityLogHelper.buildTripUpdatedDetail(
                beforeName = existing.name,
                afterName = trimmedName,
                beforeCurrency = CurrencyOption.fromCode(existing.currencyCode),
                afterCurrency = currency,
                beforeSimplifyDebts = existing.simplifyDebts,
                afterSimplifyDebts = simplifyDebts,
                beforeCoverPhotoPath = existing.customPhotoPath,
                afterCoverPhotoPath = customPhotoPath
            )
            if (detail.isNotEmpty()) {
                recordActivityLog(
                    groupId = savedId,
                    eventType = TripActivityEventType.TRIP_UPDATED,
                    title = trimmedName,
                    detail = detail,
                    createdAtEpochMs = now
                )
            }
        }
        savedId
    }

    suspend fun toggleTripSimplifyDebts(groupId: Long, enabled: Boolean) = database.withTransaction {
        val existing = dao.getGroupById(groupId) ?: return@withTransaction
        if (existing.simplifyDebts == enabled) return@withTransaction
        dao.updateGroupSimplifyDebts(groupId, enabled)
        recordActivityLog(
            groupId = groupId,
            eventType = TripActivityEventType.TRIP_UPDATED,
            title = existing.name,
            detail = if (enabled) "Simplify debts turned on" else "Simplify debts turned off"
        )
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

    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long) = database.withTransaction {
        val member = dao.getMemberById(memberId)
        dao.removeMemberFromGroup(groupId, memberId)
        if (member != null) {
            recordActivityLog(
                groupId = groupId,
                eventType = TripActivityEventType.MEMBER_REMOVED,
                title = member.name,
                detail = "Removed from trip"
            )
        }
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
        val group = dao.getGroupById(groupId)
        val existingRel = expenseId?.let { id ->
            dao.getExpensesWithSplitsForGroup(groupId).firstOrNull { it.expense.id == id }
        }
        val existing = existingRel?.expense ?: expenseId?.let { dao.getExpenseById(it) }
        val groupCurrency = group?.currencyCode ?: CurrencyOption.EUR.code
        val resolvedCurrencyCode = currency?.code ?: existing?.currencyCode ?: groupCurrency
        val receiptChanged = existing?.receiptPhotoPath != receiptPhotoPath
        val now = System.currentTimeMillis()
        val resolvedCreatedAt = createdAtEpochMs ?: existing?.createdAtEpochMs ?: now
        val syncKey = existing?.syncKey ?: InviteLinkCodec.generateCompactSyncKey()
        val trimmedDescription = description.trim()
        val trimmedNotes = notes.trim()
        val entity = ExpenseEntity(
            id = expenseId ?: 0L,
            groupId = groupId,
            description = trimmedDescription,
            totalAmountCents = totalAmountCents,
            paidByMemberId = paidByMemberId,
            splitType = splitType.name,
            categoryIconKey = categoryIconKey.name,
            isSettlement = false,
            createdAtEpochMs = resolvedCreatedAt,
            notes = trimmedNotes,
            syncKey = syncKey,
            receiptPhotoPath = receiptPhotoPath,
            receiptPhotoStoragePath = if (receiptChanged) null else existing?.receiptPhotoStoragePath,
            updatedAtEpochMs = now,
            currencyCode = resolvedCurrencyCode
        )
        val savedId = dao.saveExpenseWithSplits(entity, splitsByMember)

        val payer = dao.getMemberById(paidByMemberId)
        val (actorSyncKey, _) = resolveActorForGroup(group)
        if (existing == null) {
            val detail = TripActivityLogHelper.buildExpenseAddedDetail(
                payerName = payer?.name.orEmpty(),
                payerIsActor = payer?.syncKey != null && payer.syncKey == actorSyncKey,
                splitType = splitType,
                hasReceipt = !receiptPhotoPath.isNullOrBlank()
            )
            recordActivityLog(
                groupId = groupId,
                eventType = TripActivityEventType.EXPENSE_ADDED,
                title = trimmedDescription,
                detail = detail,
                amountCents = totalAmountCents,
                currencyCode = resolvedCurrencyCode,
                relatedExpenseSyncKey = syncKey,
                createdAtEpochMs = now
            )
            if (group?.isManuallySettled == true) {
                dao.updateGroupManuallySettled(groupId, false)
                recordActivityLog(
                    groupId = groupId,
                    eventType = TripActivityEventType.TRIP_REOPENED,
                    title = group.name,
                    detail = "Reopened after adding an expense",
                    createdAtEpochMs = now + 1L
                )
            } else {
                dao.updateGroupManuallySettled(groupId, false)
            }
        } else {
            val beforePayer = dao.getMemberById(existing.paidByMemberId)
            val beforeSplits = existingRel?.splits?.associate { it.memberId to it.owedAmountCents }.orEmpty()
            val detail = TripActivityLogHelper.buildExpenseUpdatedDetail(
                beforeDescription = existing.description,
                afterDescription = trimmedDescription,
                beforeAmountCents = existing.totalAmountCents,
                afterAmountCents = totalAmountCents,
                beforeCurrency = CurrencyOption.fromCode(existing.currencyCode ?: groupCurrency),
                afterCurrency = CurrencyOption.fromCode(resolvedCurrencyCode),
                beforePayerMemberId = existing.paidByMemberId,
                afterPayerMemberId = paidByMemberId,
                beforePayerName = beforePayer?.name ?: "Member",
                afterPayerName = payer?.name ?: "Member",
                beforeSplitType = SplitType.fromName(existing.splitType),
                afterSplitType = splitType,
                beforeSplits = beforeSplits,
                afterSplits = splitsByMember,
                beforeNotes = existing.notes,
                afterNotes = trimmedNotes,
                beforeReceiptPath = existing.receiptPhotoPath,
                afterReceiptPath = receiptPhotoPath,
                beforeCreatedAtEpochMs = existing.createdAtEpochMs,
                afterCreatedAtEpochMs = resolvedCreatedAt
            )
            if (detail.isNotEmpty()) {
                recordActivityLog(
                    groupId = groupId,
                    eventType = TripActivityEventType.EXPENSE_UPDATED,
                    title = trimmedDescription,
                    detail = detail,
                    amountCents = totalAmountCents,
                    currencyCode = resolvedCurrencyCode,
                    relatedExpenseSyncKey = syncKey,
                    createdAtEpochMs = now
                )
            }
        }
        savedId
    }

    suspend fun recordSettlements(
        groupId: Long,
        transfers: List<SuggestedTransfer>,
        description: String = "Settled up",
        notes: String = "Settled outside Oxtopus",
        markTripSettled: Boolean = false
    ): List<Long> = database.withTransaction {
        val group = dao.getGroupById(groupId)
        val baseTime = System.currentTimeMillis()
        val insertedIds = mutableListOf<Long>()
        transfers.forEachIndexed { index, transfer ->
            if (transfer.amountCents > 0L && transfer.fromMemberId != transfer.toMemberId) {
                val syncKey = InviteLinkCodec.generateCompactSyncKey()
                val ts = baseTime + index
                val entity = ExpenseEntity(
                    groupId = groupId,
                    description = description,
                    totalAmountCents = transfer.amountCents,
                    paidByMemberId = transfer.fromMemberId,
                    splitType = SplitType.EXACT.name,
                    categoryIconKey = IconKey.CHECK.name,
                    isSettlement = true,
                    createdAtEpochMs = ts,
                    notes = notes.trim(),
                    syncKey = syncKey,
                    currencyCode = transfer.currency.code
                )
                insertedIds += dao.saveExpenseWithSplits(entity, mapOf(transfer.toMemberId to transfer.amountCents))
                recordActivityLog(
                    groupId = groupId,
                    eventType = TripActivityEventType.SETTLEMENT_RECORDED,
                    title = description,
                    detail = "${TripDateFormatter.shortMemberName(transfer.fromMemberName)} → ${TripDateFormatter.shortMemberName(transfer.toMemberName)}",
                    amountCents = transfer.amountCents,
                    currencyCode = transfer.currency.code,
                    relatedExpenseSyncKey = syncKey,
                    createdAtEpochMs = ts
                )
            }
        }
        if (markTripSettled) {
            val wasManuallySettled = group?.isManuallySettled == true
            dao.updateGroupManuallySettled(groupId, true)
            if (!wasManuallySettled) {
                recordActivityLog(
                    groupId = groupId,
                    eventType = TripActivityEventType.TRIP_SETTLED,
                    title = group?.name.orEmpty(),
                    detail = "All balances marked settled",
                    createdAtEpochMs = baseTime + transfers.size + 1L
                )
            }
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
        if (updatedIds.isNotEmpty() || group.currencyCode != targetCurrency.code) {
            val entryWord = if (updatedIds.size == 1) "entry" else "entries"
            val detail = if (updatedIds.isNotEmpty()) {
                "${updatedIds.size} $entryWord converted to ${targetCurrency.code}"
            } else {
                "Currency ${group.currencyCode} → ${targetCurrency.code}"
            }
            recordActivityLog(
                groupId = groupId,
                eventType = TripActivityEventType.CURRENCY_CONVERTED,
                title = group.name,
                detail = detail,
                currencyCode = targetCurrency.code,
                createdAtEpochMs = now
            )
        }
        updatedIds
    }

    suspend fun setTripManuallySettled(groupId: Long, settled: Boolean) = database.withTransaction {
        val group = dao.getGroupById(groupId) ?: return@withTransaction
        if (group.isManuallySettled == settled) return@withTransaction
        dao.updateGroupManuallySettled(groupId, settled)
        recordActivityLog(
            groupId = groupId,
            eventType = if (settled) TripActivityEventType.TRIP_SETTLED else TripActivityEventType.TRIP_REOPENED,
            title = group.name,
            detail = if (settled) "All balances marked settled" else "Trip moved back to open"
        )
    }

    suspend fun deleteExpense(expenseId: Long) = database.withTransaction {
        val existing = dao.getExpenseById(expenseId) ?: return@withTransaction
        val group = dao.getGroupById(existing.groupId)
        val payer = dao.getMemberById(existing.paidByMemberId)
        val resolvedCurrencyCode = existing.currencyCode ?: group?.currencyCode ?: CurrencyOption.EUR.code
        val now = System.currentTimeMillis()
        dao.deleteExpenseById(expenseId)
        recordActivityLog(
            groupId = existing.groupId,
            eventType = TripActivityEventType.EXPENSE_DELETED,
            title = existing.description,
            detail = if (existing.isSettlement) {
                "Settlement removed"
            } else {
                payer?.name?.let { "Was paid by ${TripDateFormatter.shortMemberName(it)}" }.orEmpty()
            },
            amountCents = existing.totalAmountCents,
            currencyCode = resolvedCurrencyCode,
            relatedExpenseSyncKey = existing.syncKey,
            createdAtEpochMs = now
        )
        if (existing.isSettlement && group?.isManuallySettled == true) {
            dao.updateGroupManuallySettled(existing.groupId, false)
            recordActivityLog(
                groupId = existing.groupId,
                eventType = TripActivityEventType.TRIP_REOPENED,
                title = group.name,
                detail = "Reopened after removing a settlement",
                createdAtEpochMs = now + 1L
            )
        } else if (existing.isSettlement) {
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
                emailNotificationsEnabled = preferences.emailNotificationsEnabled,
                pushNotificationPreferences = preferences.pushNotificationPreferences.encodeToStorageString(),
                emailNotificationPreferences = preferences.emailNotificationPreferences.encodeToStorageString()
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
                emailNotificationsEnabled = entity.emailNotificationsEnabled,
                pushNotificationPreferences = dev.lofrancolabs.oxtopus.model.NotificationPreferences.decodeFromStorageString(
                    entity.pushNotificationPreferences
                ),
                emailNotificationPreferences = dev.lofrancolabs.oxtopus.model.NotificationPreferences.decodeFromStorageString(
                    entity.emailNotificationPreferences
                )
            )
        }
    }
}
