package com.maxr3.taskmanager.core

import androidx.compose.runtime.Immutable
import com.maxr3.taskmanager.data.RamLimitEntity
import com.maxr3.taskmanager.policy.ProtectionEvaluation

@Immutable
data class SystemMemoryInfo(
  val totalMb: Double = 0.0,
  val usedMb: Double = 0.0,
  val availableMb: Double = 0.0,
  val cachedMb: Double = 0.0,
  val buffersMb: Double = 0.0,
  val swapTotalMb: Double = 0.0,
  val swapUsedMb: Double = 0.0,
  val usagePercent: Double = 0.0,
  val lowMemory: Boolean = false,
  val cpuPercent: Double? = null,
  val batteryPercent: Int = -1,
  val batteryTempC: Float = 0f,
  val fromShizuku: Boolean = false,
  val timestampMs: Long = System.currentTimeMillis(),
)

@Immutable
data class ProcessInfo(
  val pid: Int,
  val uid: Int,
  val processName: String,
  val packageName: String,
  val appLabel: String,
  val stateLabel: String,
  val pssMb: Double,
  val rssMb: Double,
  val privateDirtyMb: Double,
  val ramPercent: Double,
  val isRunning: Boolean,
  val hasLiveRamMetric: Boolean,
  val isUserAppGroup: Boolean,
  val protection: ProtectionEvaluation,
  val activeRule: RamLimitEntity? = null,
  val overQuotaProgress: Float = 0f,
  val graceCountdownSec: Int? = null,
) {
  val key: String
    get() = "${packageName}_${pid}_$processName"
}

@Immutable
data class TelemetrySnapshot(
  val memory: SystemMemoryInfo = SystemMemoryInfo(),
  val processes: List<ProcessInfo> = emptyList(),
  val ramHistory: List<Float> = emptyList(),
  val cpuHistory: List<Float> = emptyList(),
  val isFallbackMode: Boolean = true,
  val statusMessage: String? = null,
)

@Immutable
data class InstalledAppSummary(
  val packageName: String,
  val appLabel: String,
  val uid: Int,
  val protection: ProtectionEvaluation,
  val currentRamMb: Double? = null,
)

enum class SortColumn {
  NAME,
  STATE,
  RAM,
  PERCENT,
}

enum class MainTab {
  PROCESSES,
  PERFORMANCE,
  DETAILS,
  SETTINGS,
}
