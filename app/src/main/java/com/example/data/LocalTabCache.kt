package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_tabs")
data class SavedTabEntity(
    @PrimaryKey val tabId: String,
    val label: String,
    val url: String,
    val deviceProfileId: String,
    val viewportMode: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface SavedTabDao {
    @Query("SELECT * FROM saved_tabs ORDER BY updatedAtMs ASC")
    fun observeTabs(): Flow<List<SavedTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: SavedTabEntity)

    @Query("DELETE FROM saved_tabs WHERE tabId = :tabId")
    suspend fun deleteTab(tabId: String)

    @Query("DELETE FROM saved_tabs")
    suspend fun clearAll()
}

@Database(entities = [SavedTabEntity::class], version = 1, exportSchema = false)
abstract class SmartLinkDatabase : RoomDatabase() {
    abstract fun savedTabDao(): SavedTabDao

    companion object {
        const val DB_NAME = "smartlink_pro_cache.db"

        @Volatile
        private var INSTANCE: SmartLinkDatabase? = null

        fun getInstance(context: Context): SmartLinkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartLinkDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
