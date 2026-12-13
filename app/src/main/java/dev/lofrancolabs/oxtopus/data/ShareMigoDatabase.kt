package dev.lofrancolabs.oxtopus.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MemberEntity::class,
        ExpenseGroupEntity::class,
        GroupMemberCrossRef::class,
        ExpenseEntity::class,
        ExpenseSplitEntity::class,
        UserPreferencesEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class ShareMigoDatabase : RoomDatabase() {
    abstract fun shareMigoDao(): ShareMigoDao

    companion object {
        @Volatile
        private var INSTANCE: ShareMigoDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'EUR'")
                db.execSQL(
                    "UPDATE expense_groups SET currencyCode = COALESCE((SELECT currencyCode FROM user_preferences WHERE id = 1), 'EUR')"
                )
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN simplifyDebts INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "UPDATE expense_groups SET simplifyDebts = COALESCE((SELECT simplifyDebts FROM user_preferences WHERE id = 1), 1)"
                )
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN customPhotoPath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN avatarPhotoPath TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN receiptPhotoPath TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN defaultSplitType TEXT NOT NULL DEFAULT 'EQUAL'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN isManuallySettled INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN userEmail TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN avatarPhotoPath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE members ADD COLUMN avatarStoragePath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN coverPhotoStoragePath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE expense_groups ADD COLUMN updatedAtEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE expense_groups SET updatedAtEpochMs = createdAtEpochMs")
                db.execSQL("ALTER TABLE expenses ADD COLUMN receiptPhotoStoragePath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE expenses ADD COLUMN updatedAtEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE expenses SET updatedAtEpochMs = createdAtEpochMs")
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN avatarStoragePath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN pushNotificationsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN emailNotificationsEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN currencyCode TEXT DEFAULT NULL")
                db.execSQL(
                    "UPDATE expenses SET currencyCode = COALESCE((SELECT currencyCode FROM expense_groups WHERE expense_groups.id = expenses.groupId), 'EUR') WHERE currencyCode IS NULL"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN pushNotificationPreferences TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_preferences ADD COLUMN emailNotificationPreferences TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): ShareMigoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShareMigoDatabase::class.java,
                    "oxtopus.db"
                )
                    .addMigrations(
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
