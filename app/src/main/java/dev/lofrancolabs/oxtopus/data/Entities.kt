package dev.lofrancolabs.oxtopus.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isCurrentUser: Boolean = false,
    val avatarColorKey: String = "SAND",
    val syncKey: String = InviteLinkCodec.generateCompactSyncKey(),
    val avatarPhotoPath: String? = null,
    val avatarStoragePath: String? = null
)

@Entity(tableName = "expense_groups")
data class ExpenseGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String = "PLANE",
    val colorKey: String = "MINT",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val shareToken: String = InviteLinkCodec.generateSecureShareToken(),
    val identityMemberId: Long? = null,
    val currencyCode: String = "EUR",
    val simplifyDebts: Boolean = true,
    val customPhotoPath: String? = null,
    val coverPhotoStoragePath: String? = null,
    val isManuallySettled: Boolean = false,
    val updatedAtEpochMs: Long = createdAtEpochMs
)

@Entity(
    tableName = "group_members",
    primaryKeys = ["groupId", "memberId"],
    indices = [Index("memberId")],
    foreignKeys = [
        ForeignKey(
            entity = ExpenseGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GroupMemberCrossRef(
    val groupId: Long,
    val memberId: Long
)

@Entity(
    tableName = "expenses",
    indices = [Index("groupId"), Index("paidByMemberId")],
    foreignKeys = [
        ForeignKey(
            entity = ExpenseGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["paidByMemberId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val description: String,
    val totalAmountCents: Long,
    val paidByMemberId: Long,
    val splitType: String,
    val categoryIconKey: String = "RECEIPT",
    val isSettlement: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val notes: String = "",
    val syncKey: String = InviteLinkCodec.generateCompactSyncKey(),
    val receiptPhotoPath: String? = null,
    val receiptPhotoStoragePath: String? = null,
    val updatedAtEpochMs: Long = createdAtEpochMs,
    val currencyCode: String? = null
)

@Entity(
    tableName = "expense_splits",
    primaryKeys = ["expenseId", "memberId"],
    indices = [Index("memberId")],
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ExpenseSplitEntity(
    val expenseId: Long,
    val memberId: Long,
    val owedAmountCents: Long
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val userName: String = "You",
    val userEmail: String = "",
    val currencyCode: String = "EUR",
    val themeMode: String = "SYSTEM",
    val simplifyDebts: Boolean = true,
    val avatarPhotoPath: String? = null,
    val avatarStoragePath: String? = null,
    val defaultSplitType: String = "EQUAL",
    val pushNotificationsEnabled: Boolean = true,
    val emailNotificationsEnabled: Boolean = true,
    val pushNotificationPreferences: String = "",
    val emailNotificationPreferences: String = ""
)

@Entity(
    tableName = "trip_activity_logs",
    indices = [
        Index("groupId"),
        Index(value = ["groupId", "syncKey"], unique = true)
    ],
    foreignKeys = [
        ForeignKey(
            entity = ExpenseGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TripActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val syncKey: String = InviteLinkCodec.generateCompactSyncKey(),
    val eventType: String,
    val actorMemberSyncKey: String? = null,
    val actorName: String,
    val title: String,
    val detail: String = "",
    val amountCents: Long? = null,
    val currencyCode: String? = null,
    val relatedExpenseSyncKey: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class GroupWithMembersRelation(
    @Embedded val group: ExpenseGroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = GroupMemberCrossRef::class,
            parentColumn = "groupId",
            entityColumn = "memberId"
        )
    )
    val members: List<MemberEntity>
)

data class ExpenseWithSplitsRelation(
    @Embedded val expense: ExpenseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "expenseId"
    )
    val splits: List<ExpenseSplitEntity>
)
