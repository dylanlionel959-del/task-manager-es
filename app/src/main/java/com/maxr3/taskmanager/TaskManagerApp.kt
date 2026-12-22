package com.maxr3.taskmanager

import android.app.Application
import com.maxr3.taskmanager.core.TelemetrySnapshot
import com.maxr3.taskmanager.data.MemoryRepository
import com.maxr3.taskmanager.data.PreferencesRepository
import com.maxr3.taskmanager.data.RamLimitRepository
import com.maxr3.taskmanager.data.TaskDatabase
import com.maxr3.taskmanager.policy.RamEnforcer
import com.maxr3.taskmanager.policy.SystemProtectionPolicy
import com.maxr3.taskmanager.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TaskManagerApp : Application() {

  val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  lateinit var shizukuManager: ShizukuManager
    private set
  lateinit var protectionPolicy: SystemProtectionPolicy
    private set
  lateinit var database: TaskDatabase
    private set
  lateinit var ramLimitRepository: RamLimitRepository
    private set
  lateinit var preferencesRepository: PreferencesRepository
    private set
  lateinit var memoryRepository: MemoryRepository
    private set
  lateinit var ramEnforcer: RamEnforcer
    private set

  private val _telemetry = MutableStateFlow(TelemetrySnapshot())
  val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

  private val _overlayActive = MutableStateFlow(false)
  val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  @Volatile private var uiSubscribers = 0
  @Volatile private var monitoringStarted = false

  override fun onCreate() {
    super.onCreate()
    shizukuManager = ShizukuManager(this)
    protectionPolicy = SystemProtectionPolicy(this)
    database = TaskDatabase.getInstance(this)
    ramLimitRepository = RamLimitRepository(database)
    preferencesRepository = PreferencesRepository(this)
    memoryRepository = MemoryRepository(this, shizukuManager, protectionPolicy)
    ramEnforcer = RamEnforcer(shizukuManager, ramLimitRepository, protectionPolicy)

    shizukuManager.start()
    startMonitoringLoop()
  }

  fun setOverlayActive(active: Boolean) {
    _overlayActive.value = active
  }

  fun registerUiActive() {
    uiSubscribers++
  }

  fun unregisterUiActive() {
    uiSubscribers = (uiSubscribers - 1).coerceAtLeast(0)
  }

  fun emitMessage(message: String) {
    _toastMessages.tryEmit(message)
  }

  suspend fun sampleOnce() {
    val rules = ramLimitRepository.rulesByPackage.first()
    val whitelist = ramLimitRepository.whitelistPackages.first()
    val snapshot =
      memoryRepository.sample(rules, whitelist) { pkg ->
        ramEnforcer.getProgressAndCountdown(pkg, rules[pkg])
      }
    _telemetry.value = snapshot

    if (!snapshot.isFallbackMode) {
      val outcomes = ramEnforcer.evaluateAndEnforce(snapshot.processes, rules, whitelist)
      outcomes.forEach { _toastMessages.tryEmit(it.message) }
    }
  }

  private fun startMonitoringLoop() {
    if (monitoringStarted) return
    monitoringStarted = true
    appScope.launch {
      while (true) {
        val prefs = preferencesRepository.preferences.first()
        val someoneListening = uiSubscribers > 0 || _overlayActive.value
        if (someoneListening && !prefs.paused) {
          runCatching { sampleOnce() }
          delay(prefs.refreshIntervalMs.coerceIn(500, 10_000).toLong())
        } else {
          delay(700L)
        }
      }
    }
  }
}
