package com.maxr3.taskmanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LimitAction {
  AUTO_FORCE_STOP,
  NOTIFY_ONLY,
}

@Entity(tableName = "ram_limits")
data class RamLimitEntity(
  @PrimaryKey val packageName: String,
  val appLabel: String,
  val limitMb: Int,
  val enabled: Boolean = true,
  val graceSeconds: Int = 5,
  val action: String = LimitAction.AUTO_FORCE_STOP.name,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "limit_events")
data class LimitEventEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val timestampMs: Long = System.currentTimeMillis(),
  val packageName: String,
  val appLabel: String,
  val reachedRamMb: Int,
  val limitMb: Int,
  val actionTaken: String,
  val succeeded: Boolean,
  val detail: String = "",
)

@Entity(tableName = "whitelist_packages")
data class WhitelistEntity(
  @PrimaryKey val packageName: String,
  val appLabel: String,
  val addedAtMs: Long = System.currentTimeMillis(),
)
