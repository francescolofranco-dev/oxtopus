package dev.lofrancolabs.oxtopus.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShareMigoDao {

    @Query("SELECT * FROM members ORDER BY isCurrentUser DESC, id ASC")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Transaction
    @Query("SELECT * FROM expense_groups ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeGroupsWithMembers(): Flow<List<GroupWithMembersRelation>>

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeExpensesWithSplits(): Flow<List<ExpenseWithSplitsRelation>>

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observePreferences(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM trip_activity_logs ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeActivityLogs(): Flow<List<TripActivityLogEntity>>

    @Query("SELECT * FROM trip_activity_logs WHERE groupId = :groupId ORDER BY createdAtEpochMs DESC, id DESC")
    suspend fun getActivityLogsForGroup(groupId: Long): List<TripActivityLogEntity>

    @Query("SELECT * FROM trip_activity_logs WHERE groupId = :groupId ORDER BY createdAtEpochMs DESC, id DESC LIMIT :limit")
    suspend fun getRecentActivityLogsForGroup(groupId: Long, limit: Int): List<TripActivityLogEntity>

    @Query("SELECT * FROM trip_activity_logs WHERE groupId = :groupId AND syncKey = :syncKey LIMIT 1")
    suspend fun getActivityLogByGroupAndSyncKey(groupId: Long, syncKey: String): TripActivityLogEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivityLog(log: TripActivityLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivityLogs(logs: List<TripActivityLogEntity>)

    @Query("DELETE FROM trip_activity_logs")
    suspend fun deleteAllActivityLogs()

    @Query("SELECT COUNT(*) FROM members")
    suspend fun memberCount(): Int

    @Query("SELECT COUNT(*) FROM expense_groups")
    suspend fun groupCount(): Int

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun expenseCount(): Int

    @Query("SELECT * FROM user_preferences WHERE id = 1 LIMIT 1")
    suspend fun getPreferences(): UserPreferencesEntity?

    @Query("SELECT * FROM members WHERE isCurrentUser = 1 LIMIT 1")
    suspend fun getCurrentUser(): MemberEntity?

    @Query("SELECT * FROM members WHERE syncKey = :syncKey LIMIT 1")
    suspend fun getMemberBySyncKey(syncKey: String): MemberEntity?

    @Query("SELECT * FROM members WHERE id = :memberId LIMIT 1")
    suspend fun getMemberById(memberId: Long): MemberEntity?

    @Transaction
    @Query("SELECT * FROM expense_groups ORDER BY createdAtEpochMs DESC, id DESC")
    suspend fun getAllGroupsWithMembers(): List<GroupWithMembersRelation>

    @Transaction
    @Query("SELECT * FROM expenses WHERE groupId = :groupId ORDER BY createdAtEpochMs DESC, id DESC")
    suspend fun getExpensesWithSplitsForGroup(groupId: Long): List<ExpenseWithSplitsRelation>

    @Query("UPDATE members SET avatarPhotoPath = :localPath, avatarStoragePath = :storagePath WHERE id = :memberId")
    suspend fun updateMemberAvatarPaths(memberId: Long, localPath: String?, storagePath: String?)

    @Query("UPDATE expense_groups SET customPhotoPath = :localPath, coverPhotoStoragePath = :storagePath WHERE id = :groupId")
    suspend fun updateGroupCoverPaths(groupId: Long, localPath: String?, storagePath: String?)

    @Query("UPDATE expenses SET receiptPhotoPath = :localPath, receiptPhotoStoragePath = :storagePath WHERE id = :expenseId")
    suspend fun updateExpenseReceiptPaths(expenseId: Long, localPath: String?, storagePath: String?)

    @Query("UPDATE user_preferences SET avatarStoragePath = :storagePath WHERE id = 1")
    suspend fun updateUserAvatarStoragePath(storagePath: String?)

    @Query("SELECT * FROM expense_groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: Long): ExpenseGroupEntity?

    @Query("SELECT * FROM expense_groups WHERE shareToken = :shareToken LIMIT 1")
    suspend fun getGroupByShareToken(shareToken: String): ExpenseGroupEntity?

    @Query("UPDATE expense_groups SET identityMemberId = :memberId WHERE id = :groupId")
    suspend fun updateGroupIdentity(groupId: Long, memberId: Long)

    @Query("UPDATE expense_groups SET simplifyDebts = :simplifyDebts WHERE id = :groupId")
    suspend fun updateGroupSimplifyDebts(groupId: Long, simplifyDebts: Boolean)

    @Query("UPDATE expense_groups SET isManuallySettled = :settled WHERE id = :groupId")
    suspend fun updateGroupManuallySettled(groupId: Long, settled: Boolean)

    @Query("SELECT memberId FROM group_members WHERE groupId = :groupId")
    suspend fun getMemberIdsForGroup(groupId: Long): List<Long>

    @Query("SELECT receiptPhotoPath FROM expenses WHERE groupId = :groupId AND receiptPhotoPath IS NOT NULL")
    suspend fun getReceiptPathsForGroup(groupId: Long): List<String>

    @Query("SELECT * FROM expenses WHERE id = :expenseId LIMIT 1")
    suspend fun getExpenseById(expenseId: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE groupId = :groupId AND syncKey = :syncKey LIMIT 1")
    suspend fun getExpenseByGroupAndSyncKey(groupId: Long, syncKey: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: ExpenseGroupEntity): Long

    @Update
    suspend fun updateGroup(group: ExpenseGroupEntity)

    @Query("DELETE FROM expense_groups WHERE id = :groupId")
    suspend fun deleteGroupById(groupId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupMemberCrossRef(crossRef: GroupMemberCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupMemberCrossRefs(crossRefs: List<GroupMemberCrossRef>)

    @Query("DELETE FROM group_members WHERE groupId = :groupId")
    suspend fun clearMembersForGroup(groupId: Long)

    @Query("DELETE FROM group_members WHERE groupId = :groupId AND memberId = :memberId")
    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenseSplits(splits: List<ExpenseSplitEntity>)

    @Query("DELETE FROM expense_splits WHERE expenseId = :expenseId")
    suspend fun deleteSplitsForExpense(expenseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(preferences: UserPreferencesEntity)

    @Query("DELETE FROM expense_splits")
    suspend fun deleteAllSplits()

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    @Query("DELETE FROM group_members")
    suspend fun deleteAllGroupMembers()

    @Query("DELETE FROM expense_groups")
    suspend fun deleteAllGroups()

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()

    @Transaction
    suspend fun saveExpenseWithSplits(
        expense: ExpenseEntity,
        splitsByMember: Map<Long, Long>
    ): Long {
        val expenseId = if (expense.id == 0L) {
            insertExpense(expense)
        } else {
            updateExpense(expense)
            deleteSplitsForExpense(expense.id)
            expense.id
        }
        val splitEntities = splitsByMember.map { (memberId, owedCents) ->
            ExpenseSplitEntity(
                expenseId = expenseId,
                memberId = memberId,
                owedAmountCents = owedCents
            )
        }
        insertExpenseSplits(splitEntities)
        return expenseId
    }

    @Transaction
    suspend fun saveGroupWithMembers(
        group: ExpenseGroupEntity,
        memberIds: List<Long>
    ): Long {
        val groupId = if (group.id == 0L) {
            insertGroup(group)
        } else {
            updateGroup(group)
            clearMembersForGroup(group.id)
            group.id
        }
        val crossRefs = memberIds.distinct().map { memberId ->
            GroupMemberCrossRef(groupId = groupId, memberId = memberId)
        }
        insertGroupMemberCrossRefs(crossRefs)
        return groupId
    }

    @Transaction
    suspend fun resetAndSeed(
        members: List<MemberEntity>,
        groups: List<ExpenseGroupEntity>,
        crossRefs: List<GroupMemberCrossRef>,
        expenses: List<ExpenseEntity>,
        splits: List<ExpenseSplitEntity>,
        preferences: UserPreferencesEntity
    ) {
        deleteAllActivityLogs()
        deleteAllSplits()
        deleteAllExpenses()
        deleteAllGroupMembers()
        deleteAllGroups()
        deleteAllMembers()
        insertMembers(members)
        groups.forEach { insertGroup(it) }
        insertGroupMemberCrossRefs(crossRefs)
        expenses.forEach { insertExpense(it) }
        insertExpenseSplits(splits)
        upsertPreferences(preferences)
    }
}
