package com.maxr3.taskmanager.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maxr3.taskmanager.TaskManagerApp
import com.maxr3.taskmanager.core.InstalledAppSummary
import com.maxr3.taskmanager.core.MainTab
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.core.SortColumn
import com.maxr3.taskmanager.core.TelemetrySnapshot
import com.maxr3.taskmanager.data.LimitAction
import com.maxr3.taskmanager.data.LimitEventEntity
import com.maxr3.taskmanager.data.RamLimitEntity
import com.maxr3.taskmanager.data.ThemeMode
import com.maxr3.taskmanager.data.UserPreferences
import com.maxr3.taskmanager.data.WhitelistEntity
import com.maxr3.taskmanager.shizuku.ShizukuSnapshot
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskUiState(
  val selectedTab: MainTab = MainTab.PROCESSES,
  val searchQuery: String = "",
  val sortColumn: SortColumn = SortColumn.RAM,
  val sortAscending: Boolean = false,
  val shizuku: ShizukuSnapshot = ShizukuSnapshot(),
  val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
  val prefs: UserPreferences = UserPreferences(),
  val rules: List<RamLimitEntity> = emptyList(),
  val events: List<LimitEventEntity> = emptyList(),
  val whitelist: List<WhitelistEntity> = emptyList(),
  val overlayActive: Boolean = false,
  val installedThirdPartyApps: List<InstalledAppSummary> = emptyList(),
  val selectedProcess: ProcessInfo? = null,
  val pendingEndTask: ProcessInfo? = null,
  val limitEditorTarget: InstalledAppSummary? = null,
  val showLimitsSheet: Boolean = false,
  val showHistorySheet: Boolean = false,
  val showWhitelistSheet: Boolean = false,
) {
  val filteredProcesses: List<ProcessInfo>
    get() {
      val q = searchQuery.trim().lowercase(Locale.getDefault())
      val base =
        telemetry.processes.filter { proc ->
          (prefs.showSystemProcesses || proc.isUserAppGroup || !proc.protection.isProtected) &&
            (q.isEmpty() ||
              proc.appLabel.lowercase(Locale.getDefault()).contains(q) ||
              proc.packageName.lowercase(Locale.getDefault()).contains(q) ||
              proc.pid.toString().contains(q))
        }
      val comparator: Comparator<ProcessInfo> =
        when (sortColumn) {
          SortColumn.NAME -> compareBy { it.appLabel.lowercase(Locale.getDefault()) }
          SortColumn.STATE -> compareBy { it.stateLabel }
          SortColumn.RAM -> compareBy { if (it.hasLiveRamMetric) it.pssMb else -1.0 }
          SortColumn.PERCENT -> compareBy { if (it.hasLiveRamMetric) it.ramPercent else -1.0 }
        }
      return if (sortAscending) base.sortedWith(comparator) else base.sortedWith(comparator.reversed())
    }
}

class TaskViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as TaskManagerApp

  private val _selectedTab = MutableStateFlow(MainTab.PROCESSES)
  private val _searchQuery = MutableStateFlow("")
  private val _sortColumn = MutableStateFlow(SortColumn.RAM)
  private val _sortAscending = MutableStateFlow(false)
  private val _installedApps = MutableStateFlow<List<InstalledAppSummary>>(emptyList())
  private val _selectedProcess = MutableStateFlow<ProcessInfo?>(null)
  private val _pendingEndTask = MutableStateFlow<ProcessInfo?>(null)
  private val _limitEditorTarget = MutableStateFlow<InstalledAppSummary?>(null)
  private val _showLimitsSheet = MutableStateFlow(false)
  private val _showHistorySheet = MutableStateFlow(false)
  private val _showWhitelistSheet = MutableStateFlow(false)

  val toastMessages = app.toastMessages

  private val coreFlow =
    combine(
      app.shizukuManager.snapshot,
      app.telemetry,
      app.preferencesRepository.preferences,
      app.ramLimitRepository.rules,
      app.ramLimitRepository.events,
    ) { shizuku, telemetry, prefs, rules, events ->
      CoreBundle(shizuku, telemetry, prefs, rules, events)
    }

  private val uiControlFlow =
    combine(
      _selectedTab,
      _searchQuery,
      _sortColumn,
      _sortAscending,
      app.overlayActive,
    ) { tab, query, sortCol, sortAsc, overlay ->
      UiControlBundle(tab, query, sortCol, sortAsc, overlay)
    }

  private val modalFlow =
    combine(
      _selectedProcess,
      _pendingEndTask,
      _limitEditorTarget,
      _showLimitsSheet,
      _showHistorySheet,
    ) { selected, pendingKill, editor, showLimits, showHistory ->
      ModalBundle(selected, pendingKill, editor, showLimits, showHistory)
    }

  val uiState: StateFlow<TaskUiState> =
    combine(
        coreFlow,
        uiControlFlow,
        modalFlow,
        app.ramLimitRepository.whitelist,
        _showWhitelistSheet,
        _installedApps,
      ) { values ->
        val core = values[0] as CoreBundle
        val ui = values[1] as UiControlBundle
        val modals = values[2] as ModalBundle
        @Suppress("UNCHECKED_CAST")
        val whitelist = values[3] as List<WhitelistEntity>
        val showWhitelist = values[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val installed = values[5] as List<InstalledAppSummary>

        TaskUiState(
          selectedTab = ui.tab,
          searchQuery = ui.query,
          sortColumn = ui.sortCol,
          sortAscending = ui.sortAsc,
          shizuku = core.shizuku,
          telemetry = core.telemetry,
          prefs = core.prefs,
          rules = core.rules,
          events = core.events,
          whitelist = whitelist,
          overlayActive = ui.overlayActive,
          installedThirdPartyApps = installed,
          selectedProcess = modals.selectedProcess,
          pendingEndTask = modals.pendingEndTask,
          limitEditorTarget = modals.limitEditorTarget,
          showLimitsSheet = modals.showLimitsSheet,
          showHistorySheet = modals.showHistorySheet,
          showWhitelistSheet = showWhitelist,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskUiState(),
      )

  init {
    refreshInstalledApps()
    viewModelScope.launch { app.sampleOnce() }
  }

  fun onScreenVisible(visible: Boolean) {
    if (visible) {
      app.registerUiActive()
      app.shizukuManager.refreshStatus()
      viewModelScope.launch { app.sampleOnce() }
    } else {
      app.unregisterUiActive()
    }
  }

  fun selectTab(tab: MainTab) {
    _selectedTab.value = tab
    if (tab == MainTab.SETTINGS) refreshInstalledApps()
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun toggleSort(column: SortColumn) {
    if (_sortColumn.value == column) {
      _sortAscending.value = !_sortAscending.value
    } else {
      _sortColumn.value = column
      _sortAscending.value = column == SortColumn.NAME
    }
  }

  fun setRefreshInterval(intervalMs: Int) {
    viewModelScope.launch {
      app.preferencesRepository.setPaused(false)
      app.preferencesRepository.setRefreshInterval(intervalMs)
    }
  }

  fun togglePause() {
    val current = uiState.value.prefs.paused
    viewModelScope.launch { app.preferencesRepository.setPaused(!current) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { app.preferencesRepository.setThemeMode(mode) }
  }

  fun setOverlayOpacity(opacity: Float) {
    viewModelScope.launch { app.preferencesRepository.setOverlayOpacity(opacity) }
  }

  fun setOverlayLocked(locked: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setOverlayLocked(locked) }
  }

  fun setShowSystemProcesses(show: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setShowSystemProcesses(show) }
  }

  fun requestShizukuPermission() {
    app.shizukuManager.requestPermission()
  }

  fun testAndStartShizuku() {
    viewModelScope.launch {
      val resultMsg = app.shizukuManager.testAndStart()
      app.emitMessage(resultMsg)
      app.sampleOnce()
    }
  }

  fun openShizukuApp() {
    if (!app.shizukuManager.openShizukuApp()) {
      app.emitMessage("Shizuku no está instalado en este dispositivo.")
    }
  }

  fun refreshNow() {
    app.shizukuManager.refreshStatus()
    viewModelScope.launch { app.sampleOnce() }
  }

  fun selectProcess(process: ProcessInfo?) {
    _selectedProcess.value = process
  }

  fun promptEndTask(process: ProcessInfo) {
    if (process.protection.isProtected) {
      app.emitMessage("Proceso protegido: ${process.protection.reason}")
      return
    }
    _pendingEndTask.value = process
  }

  fun dismissEndTask() {
    _pendingEndTask.value = null
  }

  fun confirmEndTask() {
    val target = _pendingEndTask.value ?: return
    _pendingEndTask.value = null
    if (target.protection.isProtected) {
      app.emitMessage("Bloqueado: no se puede finalizar un proceso protegido.")
      return
    }
    viewModelScope.launch {
      val result = app.shizukuManager.forceStopPackage(target.packageName)
      if (result.isSuccess) {
        app.ramLimitRepository.logEvent(
          packageName = target.packageName,
          appLabel = target.appLabel,
          reachedRamMb = target.pssMb.coerceAtLeast(0.0).toInt(),
          limitMb = target.activeRule?.limitMb ?: 0,
          actionTaken = "Finalizada manualmente",
          succeeded = true,
        )
        app.emitMessage("Tarea finalizada: ${target.appLabel}")
        app.sampleOnce()
      } else {
        val reason = result.exceptionOrNull()?.localizedMessage ?: "Restricción del sistema/OEM"
        app.ramLimitRepository.logEvent(
          packageName = target.packageName,
          appLabel = target.appLabel,
          reachedRamMb = target.pssMb.coerceAtLeast(0.0).toInt(),
          limitMb = target.activeRule?.limitMb ?: 0,
          actionTaken = "Intento fallido",
          succeeded = false,
          detail = reason,
        )
        app.emitMessage(reason)
      }
    }
  }

  fun openLimitsManager() {
    refreshInstalledApps()
    _showLimitsSheet.value = true
  }

  fun closeLimitsManager() {
    _showLimitsSheet.value = false
  }

  fun openHistorySheet() {
    _showHistorySheet.value = true
  }

  fun closeHistorySheet() {
    _showHistorySheet.value = false
  }

  fun openWhitelistSheet() {
    refreshInstalledApps()
    _showWhitelistSheet.value = true
  }

  fun closeWhitelistSheet() {
    _showWhitelistSheet.value = false
  }

  fun openLimitEditorForProcess(process: ProcessInfo) {
    if (process.protection.isProtected) {
      app.emitMessage("No se puede asignar cuota: ${process.protection.reason}")
      return
    }
    _limitEditorTarget.value =
      InstalledAppSummary(
        packageName = process.packageName,
        appLabel = process.appLabel,
        uid = process.uid,
        protection = process.protection,
        currentRamMb = process.pssMb.takeIf { process.hasLiveRamMetric },
      )
  }

  fun openLimitEditorForApp(summary: InstalledAppSummary) {
    if (summary.protection.isProtected) {
      app.emitMessage("No se puede asignar cuota: ${summary.protection.reason}")
      return
    }
    _limitEditorTarget.value = summary
  }

  fun closeLimitEditor() {
    _limitEditorTarget.value = null
  }

  fun saveLimitRule(
    packageName: String,
    appLabel: String,
    uid: Int,
    limitMb: Int,
    enabled: Boolean,
    graceSeconds: Int,
    action: LimitAction,
  ) {
    val protection = app.protectionPolicy.evaluate(packageName, uid)
    if (protection.isProtected) {
      app.emitMessage("Bloqueado: ${protection.reason}")
      return
    }
    viewModelScope.launch {
      app.ramLimitRepository.saveRule(
        packageName = packageName,
        appLabel = appLabel,
        limitMb = limitMb,
        enabled = enabled,
        graceSeconds = graceSeconds,
        action = action,
      )
      _limitEditorTarget.value = null
      app.emitMessage("Límite guardado para $appLabel: $limitMb MB")
      app.sampleOnce()
    }
  }

  fun toggleRuleEnabled(packageName: String, enabled: Boolean) {
    viewModelScope.launch { app.ramLimitRepository.setRuleEnabled(packageName, enabled) }
  }

  fun deleteRule(packageName: String) {
    viewModelScope.launch {
      app.ramLimitRepository.deleteRule(packageName)
      _limitEditorTarget.value = null
      app.sampleOnce()
    }
  }

  fun clearHistory() {
    viewModelScope.launch { app.ramLimitRepository.clearEvents() }
  }

  fun addToWhitelist(packageName: String, appLabel: String) {
    viewModelScope.launch {
      app.ramLimitRepository.addToWhitelist(packageName, appLabel)
      app.ramLimitRepository.deleteRule(packageName)
      app.emitMessage("$appLabel añadida a la lista blanca")
      refreshInstalledApps()
      app.sampleOnce()
    }
  }

  fun removeFromWhitelist(packageName: String) {
    viewModelScope.launch {
      app.ramLimitRepository.removeFromWhitelist(packageName)
      refreshInstalledApps()
      app.sampleOnce()
    }
  }

  fun refreshInstalledApps() {
    viewModelScope.launch {
      val wl = uiState.value.whitelist.mapTo(mutableSetOf()) { it.packageName }
      val procs = uiState.value.telemetry.processes
      _installedApps.value = app.memoryRepository.listThirdPartyInstalledApps(wl, procs)
    }
  }

  fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

  fun requestOverlayPermissionIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    )
  }

  fun getAppIcon(packageName: String) = app.memoryRepository.getAppIcon(packageName)

  private data class CoreBundle(
    val shizuku: ShizukuSnapshot,
    val telemetry: TelemetrySnapshot,
    val prefs: UserPreferences,
    val rules: List<RamLimitEntity>,
    val events: List<LimitEventEntity>,
  )

  private data class UiControlBundle(
    val tab: MainTab,
    val query: String,
    val sortCol: SortColumn,
    val sortAsc: Boolean,
    val overlayActive: Boolean,
  )

  private data class ModalBundle(
    val selectedProcess: ProcessInfo?,
    val pendingEndTask: ProcessInfo?,
    val limitEditorTarget: InstalledAppSummary?,
    val showLimitsSheet: Boolean,
    val showHistorySheet: Boolean,
  )
}
