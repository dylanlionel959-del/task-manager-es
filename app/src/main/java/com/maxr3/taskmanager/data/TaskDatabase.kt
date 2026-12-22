package com.maxr3.taskmanager.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface RamLimitDao {
  @Query("SELECT * FROM ram_limits ORDER BY appLabel ASC")
  fun observeAll(): Flow<List<RamLimitEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(rule: RamLimitEntity)

  @Query("DELETE FROM ram_limits WHERE packageName = :packageName")
  suspend fun delete(packageName: String)

  @Query("UPDATE ram_limits SET enabled = :enabled, updatedAtMs = :updatedAt WHERE packageName = :packageName")
  suspend fun setEnabled(packageName: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface LimitEventDao {
  @Query("SELECT * FROM limit_events ORDER BY timestampMs DESC LIMIT 200")
  fun observeRecent(): Flow<List<LimitEventEntity>>

  @Insert
  suspend fun insert(event: LimitEventEntity)

  @Query("DELETE FROM limit_events")
  suspend fun clearAll()
}

@Dao
interface WhitelistDao {
  @Query("SELECT * FROM whitelist_packages ORDER BY appLabel ASC")
  fun observeAll(): Flow<List<WhitelistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: WhitelistEntity)

  @Query("DELETE FROM whitelist_packages WHERE packageName = :packageName")
  suspend fun delete(packageName: String)
}

@Database(
  entities = [RamLimitEntity::class, LimitEventEntity::class, WhitelistEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class TaskDatabase : RoomDatabase() {
  abstract fun ramLimitDao(): RamLimitDao
  abstract fun limitEventDao(): LimitEventDao
  abstract fun whitelistDao(): WhitelistDao

  companion object {
    @Volatile private var instance: TaskDatabase? = null

    fun getInstance(context: Context): TaskDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                TaskDatabase::class.java,
                "shizuku_task_manager.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
