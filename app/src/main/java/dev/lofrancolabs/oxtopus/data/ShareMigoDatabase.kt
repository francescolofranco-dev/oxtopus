package dev.lofrancolabs.oxtopus.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemberEntity::class,
        ExpenseGroupEntity::class,
        GroupMemberCrossRef::class,
        ExpenseEntity::class,
        ExpenseSplitEntity::class,
        UserPreferencesEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ShareMigoDatabase : RoomDatabase() {
    abstract fun shareMigoDao(): ShareMigoDao

    companion object {
        @Volatile
        private var INSTANCE: ShareMigoDatabase? = null

        fun getInstance(context: Context): ShareMigoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShareMigoDatabase::class.java,
                    "oxtopus.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
