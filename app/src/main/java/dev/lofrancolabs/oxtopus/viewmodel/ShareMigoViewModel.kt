package dev.lofrancolabs.oxtopus.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.data.ShareMigoDatabase
import dev.lofrancolabs.oxtopus.data.ShareMigoRepository
import dev.lofrancolabs.oxtopus.domain.BalanceCalculator
import dev.lofrancolabs.oxtopus.domain.LedgerEntry
import dev.lofrancolabs.oxtopus.domain.LedgerSplit
import dev.lofrancolabs.oxtopus.domain.SharedExpensePayload
import dev.lofrancolabs.oxtopus.domain.SharedMemberPayload
import dev.lofrancolabs.oxtopus.domain.SharedSplitPayload
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.domain.TripActionCheck
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.domain.TripDateFormatter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.MemberShareDetail
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.model.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShareMigoViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ShareMigoRepository

    init {
        val db = ShareMigoDatabase.getInstance(application)
        val dao = db.shareMigoDao()
        repository = ShareMigoRepository(db, dao)
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    val uiState: StateFlow<ShareMigoUiState> = combine(
        repository.membersFlow,
        repository.groupsWithMembersFlow,
        repository.expensesWithSplitsFlow,
        repository.preferencesFlow
    ) { memberEntities, groupRelations, expenseRelations, prefEntity ->
        if (memberEntities.isEmpty()) {
            return@combine ShareMigoUiState(isLoaded = false)
        }

        val preferences = ShareMigoRepository.mapPreferences(prefEntity)
        val defaultCurrentUserId = memberEntities.firstOrNull { it.isCurrentUser }?.id
            ?: memberEntities.first().id

        val groupsById = groupRelations.associateBy { it.group.id }
        val groupMemberIds = groupRelations.associate { relation ->
            relation.group.id to relation.members.map { it.id }
        }
        val identityMemberIdByGroup = groupRelations.associate { relation ->
            val candidateId = relation.group.identityMemberId
            val validId = if (candidateId != null && relation.members.any { it.id == candidateId }) {
                candidateId
            } else {
                defaultCurrentUserId
            }
            relation.group.id to validId
        }
        val claimedSelfIds = identityMemberIdByGroup.values.toSet()

        val members = memberEntities.map { entity ->
            val isClaimedSelf = entity.id in claimedSelfIds &&
                entity.name.equals(preferences.userName, ignoreCase = true)
            Member(
                id = entity.id,
                name = entity.name,
                isCurrentUser = entity.isCurrentUser,
                avatarColorKey = GroupThemeColor.entries.firstOrNull {
                    it.name.equals(entity.avatarColorKey, ignoreCase = true)
                } ?: GroupThemeColor.SAND,
                syncKey = entity.syncKey,
                avatarPhotoPath = if (entity.isCurrentUser || isClaimedSelf) preferences.avatarPhotoPath else null
            )
        }
        val membersById = members.associateBy { it.id }
        val currentUser = members.firstOrNull { it.isCurrentUser } ?: members.first()
        val simplifyDebtsByGroup = groupRelations.associate { relation ->
            relation.group.id to relation.group.simplifyDebts
        }

        val entriesByGroup = expenseRelations
            .groupBy { it.expense.groupId }
            .mapValues { (_, list) ->
                list.map { rel ->
                    LedgerEntry(
                        id = rel.expense.id,
                        groupId = rel.expense.groupId,
                        paidByMemberId = rel.expense.paidByMemberId,
                        totalAmountCents = rel.expense.totalAmountCents,
                        isSettlement = rel.expense.isSettlement,
                        splits = rel.splits.map {
                            LedgerSplit(
                                memberId = it.memberId,
                                owedAmountCents = it.owedAmountCents
                            )
                        }
                    )
                }
            }

        val ledger = BalanceCalculator.computeGlobalLedger(
            groupMembers = groupMemberIds,
            entriesByGroup = entriesByGroup,
            membersById = membersById,
            currentUserId = currentUser.id,
            simplifyDebts = preferences.simplifyDebts,
            identityMemberIdByGroup = identityMemberIdByGroup,
            simplifyDebtsByGroup = simplifyDebtsByGroup
        )

        val allActivities = expenseRelations.map { rel ->
            val expense = rel.expense
            val group = groupsById[expense.groupId]?.group
            val groupName = group?.name ?: "Trip"
            val tripCurrency = CurrencyOption.fromCode(group?.currencyCode ?: "EUR")
            val groupIdentityId = identityMemberIdByGroup[expense.groupId] ?: currentUser.id
            val payer = membersById[expense.paidByMemberId]
            val payerName = payer?.name ?: "Another member"

            val ledgerEntry = LedgerEntry(
                id = expense.id,
                groupId = expense.groupId,
                paidByMemberId = expense.paidByMemberId,
                totalAmountCents = expense.totalAmountCents,
                isSettlement = expense.isSettlement,
                splits = rel.splits.map { LedgerSplit(it.memberId, it.owedAmountCents) }
            )
            val deltaCents = BalanceCalculator.transactionDeltaForMember(ledgerEntry, groupIdentityId)

            val paidByLabel = if (expense.isSettlement) {
                val receiverId = rel.splits.firstOrNull()?.memberId
                val receiverName = membersById[receiverId]?.firstName ?: "member"
                when {
                    expense.paidByMemberId == groupIdentityId -> "You paid $receiverName"
                    receiverId == groupIdentityId -> "${payer?.firstName ?: payerName} paid you"
                    else -> "${payer?.firstName ?: payerName} paid $receiverName"
                }
            } else {
                if (expense.paidByMemberId == groupIdentityId) "You paid" else "$payerName paid"
            }

            val shares = rel.splits.mapNotNull { split ->
                membersById[split.memberId]?.let { member ->
                    MemberShareDetail(member = member, owedAmountCents = split.owedAmountCents)
                }
            }

            ActivityItemUiModel(
                id = expense.id,
                groupId = expense.groupId,
                groupName = groupName,
                description = expense.description,
                totalAmountCents = expense.totalAmountCents,
                currentUserDeltaCents = deltaCents,
                paidByMemberId = expense.paidByMemberId,
                paidByName = payerName,
                paidByLabel = paidByLabel,
                splitType = SplitType.entries.firstOrNull {
                    it.name.equals(expense.splitType, ignoreCase = true)
                } ?: SplitType.EQUAL,
                categoryIcon = if (expense.isSettlement) IconKey.CHECK else IconKey.fromName(expense.categoryIconKey, IconKey.RECEIPT),
                isSettlement = expense.isSettlement,
                createdAtEpochMs = expense.createdAtEpochMs,
                notes = expense.notes,
                shares = shares,
                syncKey = expense.syncKey,
                currency = tripCurrency,
                receiptPhotoPath = expense.receiptPhotoPath
            )
        }

        val activitiesByGroup = allActivities.groupBy { it.groupId }

        val groupSummaries = groupRelations.map { relation ->
            val g = relation.group
            val gMembers = relation.members.mapNotNull { membersById[it.id] }
            val identityId = identityMemberIdByGroup[g.id] ?: currentUser.id
            val identityName = membersById[identityId]?.name ?: currentUser.name
            val groupActivities = activitiesByGroup[g.id].orEmpty()
            val nonSettlementActivities = groupActivities.filterNot { it.isSettlement }
            val totalSpentCents = nonSettlementActivities.sumOf { it.totalAmountCents }
            val youPaidCents = nonSettlementActivities
                .filter { it.paidByMemberId == identityId }
                .sumOf { it.totalAmountCents }
            val expenseCount = groupActivities.size
            val groupTransfers = ledger.groupSuggestedTransfers[g.id].orEmpty()
            val latestActivityEpochMs = maxOf(
                g.createdAtEpochMs,
                groupActivities.maxOfOrNull { it.createdAtEpochMs } ?: 0L
            )
            val dateRangeLabel = TripDateFormatter.formatTripDateRange(
                createdAtEpochMs = g.createdAtEpochMs,
                activityEpochs = groupActivities.map { it.createdAtEpochMs }
            )
            val isSettled = BalanceCalculator.isGroupSettled(
                expenseCount = expenseCount,
                suggestedTransfers = groupTransfers,
                memberCount = gMembers.size,
                isManuallySettled = g.isManuallySettled
            )
            GroupSummary(
                id = g.id,
                name = g.name,
                icon = IconKey.PLANE,
                colorTheme = GroupThemeColor.entries.firstOrNull {
                    it.name.equals(g.colorKey, ignoreCase = true)
                } ?: GroupThemeColor.MINT,
                members = gMembers,
                currentUserBalanceCents = ledger.currentUserGroupBalances[g.id] ?: 0L,
                expenseCount = expenseCount,
                shareToken = g.shareToken,
                identityMemberId = identityId,
                identityMemberName = identityName,
                isSettled = isSettled,
                latestActivityEpochMs = latestActivityEpochMs,
                currency = CurrencyOption.fromCode(g.currencyCode),
                simplifyDebts = g.simplifyDebts,
                customPhotoPath = g.customPhotoPath,
                owedToYouCents = ledger.groupOwedToYouCents[g.id] ?: 0L,
                youOweCents = ledger.groupYouOweCents[g.id] ?: 0L,
                totalSpentCents = totalSpentCents,
                youPaidCents = youPaidCents,
                dateRangeLabel = dateRangeLabel,
                isManuallySettled = g.isManuallySettled
            )
        }.sortedWith(
            compareByDescending<GroupSummary> { it.latestActivityEpochMs }
                .thenByDescending { it.id }
        )

        val groupDetails = groupSummaries.associate { summary ->
            summary.id to GroupDetailUiModel(
                summary = summary,
                memberBalances = ledger.groupNetBalancesByMember[summary.id].orEmpty(),
                suggestedTransfers = ledger.groupSuggestedTransfers[summary.id].orEmpty(),
                activities = activitiesByGroup[summary.id].orEmpty()
            )
        }

        ShareMigoUiState(
            isLoaded = true,
            preferences = preferences,
            currentUser = currentUser,
            allMembers = members,
            groups = groupSummaries,
            groupDetails = groupDetails
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ShareMigoUiState(isLoaded = false)
    )

    fun saveExpense(
        expenseId: Long? = null,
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
    ) {
        viewModelScope.launch {
            repository.saveExpense(
                expenseId = expenseId,
                groupId = groupId,
                description = description,
                totalAmountCents = totalAmountCents,
                paidByMemberId = paidByMemberId,
                splitType = splitType,
                categoryIconKey = categoryIconKey,
                splitsByMember = splitsByMember,
                notes = notes,
                receiptPhotoPath = receiptPhotoPath,
                createdAtEpochMs = createdAtEpochMs
            )
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            val receiptPath = repository.getExpenseReceiptPath(expenseId)
            repository.deleteExpense(expenseId)
            PhotoStorageHelper.deletePhotoIfInternal(getApplication(), receiptPath)
        }
    }

    fun saveGroup(
        groupId: Long? = null,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Boolean,
        customPhotoPath: String?,
        onSaved: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val savedId = repository.saveGroup(
                groupId = groupId,
                name = name,
                currency = currency,
                simplifyDebts = simplifyDebts,
                customPhotoPath = customPhotoPath
            )
            onSaved?.invoke(savedId)
        }
    }

    fun deleteGroup(groupId: Long) {
        viewModelScope.launch {
            val memberCount = uiState.value.groupDetails[groupId]?.summary?.members?.size ?: 0
            if (memberCount <= 1) {
                val paths = repository.getGroupCleanupPhotoPaths(groupId)
                repository.deleteGroup(groupId)
                paths.forEach { PhotoStorageHelper.deletePhotoIfInternal(getApplication(), it) }
            }
        }
    }

    fun removeMemberFromTrip(groupId: Long, memberId: Long) {
        viewModelScope.launch {
            repository.removeMemberFromGroup(groupId, memberId)
        }
    }

    fun leaveGroup(groupId: Long) {
        viewModelScope.launch {
            val detail = uiState.value.groupDetails[groupId] ?: return@launch
            if (TripAdminRules.checkCanLeaveTrip(detail) is TripActionCheck.Allowed) {
                val paths = repository.getGroupCleanupPhotoPaths(groupId)
                repository.leaveGroup(groupId)
                paths.forEach { PhotoStorageHelper.deletePhotoIfInternal(getApplication(), it) }
            }
        }
    }

    fun toggleTripSimplifyDebts(groupId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleTripSimplifyDebts(groupId, enabled)
        }
    }

    fun recordSettlement(
        groupId: Long,
        payerMemberId: Long,
        receiverMemberId: Long,
        amountCents: Long,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.recordSettlement(
                groupId = groupId,
                payerMemberId = payerMemberId,
                receiverMemberId = receiverMemberId,
                amountCents = amountCents,
                notes = notes
            )
        }
    }

    fun settleMyPart(groupId: Long) {
        val detail = uiState.value.groupDetails[groupId] ?: return
        val myTransfers = detail.suggestedTransfers.filter { it.involvesCurrentUser }
        if (myTransfers.isEmpty()) return
        viewModelScope.launch {
            repository.recordSettlements(
                groupId = groupId,
                transfers = myTransfers,
                description = "Settled up",
                notes = "Settled outside Oxtopus",
                markTripSettled = false
            )
        }
    }

    fun settleWholeTrip(groupId: Long) {
        val detail = uiState.value.groupDetails[groupId] ?: return
        viewModelScope.launch {
            repository.recordSettlements(
                groupId = groupId,
                transfers = detail.suggestedTransfers,
                description = "Trip settlement",
                notes = "All remaining payments sorted out outside Oxtopus",
                markTripSettled = true
            )
        }
    }

    fun reopenTrip(groupId: Long) {
        viewModelScope.launch {
            repository.setTripManuallySettled(groupId, false)
        }
    }

    fun updateUserName(name: String) {
        updatePreferences(uiState.value.preferences.copy(userName = name))
    }

    fun updateAvatarPhoto(photoPath: String?) {
        updatePreferences(uiState.value.preferences.copy(avatarPhotoPath = photoPath))
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        updatePreferences(uiState.value.preferences.copy(themeMode = themeMode))
    }

    fun updateSimplifyDebts(enabled: Boolean) {
        updatePreferences(uiState.value.preferences.copy(simplifyDebts = enabled))
    }

    fun updateDefaultSplitType(splitType: SplitType) {
        updatePreferences(uiState.value.preferences.copy(defaultSplitType = splitType))
    }

    private fun updatePreferences(preferences: UserPreferences) {
        viewModelScope.launch {
            repository.updatePreferences(preferences)
        }
    }

    fun switchGroupIdentity(groupId: Long, memberId: Long) {
        viewModelScope.launch {
            repository.switchGroupIdentity(groupId, memberId)
        }
    }

    fun generateSharePayload(groupId: Long): SharedTripPayload? {
        val state = uiState.value
        val detail = state.groupDetails[groupId] ?: return null
        val group = detail.summary
        val membersById = group.members.associateBy { it.id }

        val sharedMembers = group.members.map { member ->
            SharedMemberPayload(
                syncKey = member.syncKey.ifEmpty { "member-${member.id}" },
                name = member.name,
                avatarColorKey = member.avatarColorKey.name
            )
        }

        val sharedExpenses = detail.activities.mapNotNull { activity ->
            val payerSyncKey = membersById[activity.paidByMemberId]?.syncKey ?: return@mapNotNull null
            SharedExpensePayload(
                syncKey = activity.syncKey.ifEmpty { "exp-${activity.id}" },
                description = activity.description,
                totalAmountCents = activity.totalAmountCents,
                paidByMemberSyncKey = payerSyncKey,
                splitType = activity.splitType.name,
                categoryIconKey = activity.categoryIcon.name,
                isSettlement = activity.isSettlement,
                createdAtEpochMs = activity.createdAtEpochMs,
                notes = activity.notes,
                splits = activity.shares.map { share ->
                    SharedSplitPayload(
                        memberSyncKey = share.member.syncKey.ifEmpty { "member-${share.member.id}" },
                        owedAmountCents = share.owedAmountCents
                    )
                }
            )
        }

        return SharedTripPayload(
            shareToken = group.shareToken.ifEmpty { "trip-${group.id}" },
            groupName = group.name,
            iconKey = group.icon.name,
            colorKey = group.colorTheme.name,
            currencyCode = group.currency.code,
            sharedByName = group.identityMemberName,
            members = sharedMembers,
            expenses = sharedExpenses,
            simplifyDebts = group.simplifyDebts
        )
    }

    fun joinSharedTrip(
        payload: SharedTripPayload,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor,
        onJoined: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val groupId = repository.importOrMergeSharedTrip(
                payload = payload,
                claimedMemberSyncKey = claimedMemberSyncKey,
                newMemberName = newMemberName,
                newMemberColor = newMemberColor
            )
            onJoined(groupId)
        }
    }
}
