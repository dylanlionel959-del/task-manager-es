package com.maxr3.taskmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxr3.taskmanager.core.MainTab
import com.maxr3.taskmanager.data.ThemeMode
import com.maxr3.taskmanager.overlay.OverlayService
import com.maxr3.taskmanager.ui.components.EndTaskConfirmationDialog
import com.maxr3.taskmanager.ui.components.EventHistoryDialog
import com.maxr3.taskmanager.ui.components.RamLimitEditorDialog
import com.maxr3.taskmanager.ui.components.RamLimitsManagerDialog
import com.maxr3.taskmanager.ui.components.TaskManagerTopBar
import com.maxr3.taskmanager.ui.components.WhitelistManagerDialog
import com.maxr3.taskmanager.ui.screens.DetailsScreen
import com.maxr3.taskmanager.ui.screens.PerformanceScreen
import com.maxr3.taskmanager.ui.screens.ProcessesScreen
import com.maxr3.taskmanager.ui.screens.SettingsScreen
import com.maxr3.taskmanager.ui.theme.ShizukuTaskManagerTheme

private data class NavDestination(
  val tab: MainTab,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
)

private val NAV_ITEMS =
  listOf(
    NavDestination(
      MainTab.PROCESSES,
      "Procesos",
      Icons.Rounded.TableRows,
      Icons.Outlined.TableRows,
      "nav_processes",
    ),
    NavDestination(
      MainTab.PERFORMANCE,
      "Rendimiento",
      Icons.AutoMirrored.Rounded.ShowChart,
      Icons.AutoMirrored.Outlined.ShowChart,
      "nav_performance",
    ),
    NavDestination(
      MainTab.DETAILS,
      "Detalles",
      Icons.AutoMirrored.Rounded.ListAlt,
      Icons.AutoMirrored.Outlined.ListAlt,
      "nav_details",
    ),
    NavDestination(
      MainTab.SETTINGS,
      "Config.",
      Icons.Rounded.Settings,
      Icons.Outlined.Settings,
      "nav_settings",
    ),
  )

@Composable
fun TaskManagerRoot(viewModel: TaskViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val darkTheme =
    when (uiState.prefs.themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  val notificationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      if (viewModel.hasOverlayPermission(context)) {
        OverlayService.start(context)
      }
    }

  val overlaySettingsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      if (viewModel.hasOverlayPermission(context)) {
        OverlayService.start(context)
      }
    }

  fun toggleOverlay() {
    if (uiState.overlayActive) {
      OverlayService.stop(context)
      return
    }
    if (!viewModel.hasOverlayPermission(context)) {
      overlaySettingsLauncher.launch(viewModel.requestOverlayPermissionIntent(context))
      return
    }
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      return
    }
    OverlayService.start(context)
  }

  DisposableEffect(Unit) {
    viewModel.onScreenVisible(true)
    onDispose { viewModel.onScreenVisible(false) }
  }

  LaunchedEffect(Unit) {
    viewModel.toastMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  ShizukuTaskManagerTheme(darkTheme = darkTheme) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useSideRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
          if (!useSideRail) {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
              NAV_ITEMS.forEach { item ->
                val selected = uiState.selectedTab == item.tab
                NavigationBarItem(
                  selected = selected,
                  onClick = { viewModel.selectTab(item.tab) },
                  icon = {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                    )
                  },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.tag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useSideRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxHeight(),
            ) {
              NAV_ITEMS.forEach { item ->
                val selected = uiState.selectedTab == item.tab
                NavigationRailItem(
                  selected = selected,
                  onClick = { viewModel.selectTab(item.tab) },
                  icon = {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                    )
                  },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.tag),
                )
              }
            }
          }

          Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            TaskManagerTopBar(
              shizuku = uiState.shizuku,
              refreshIntervalMs = uiState.prefs.refreshIntervalMs,
              paused = uiState.prefs.paused,
              overlayActive = uiState.overlayActive,
              onTestAndStartShizuku = viewModel::testAndStartShizuku,
              onRequestShizukuPermission = viewModel::requestShizukuPermission,
              onOpenShizukuApp = viewModel::openShizukuApp,
              onToggleOverlay = ::toggleOverlay,
              onTogglePause = viewModel::togglePause,
              onSelectInterval = viewModel::setRefreshInterval,
              onRefreshNow = viewModel::refreshNow,
            )

            Box(modifier = Modifier.weight(1f)) {
              when (uiState.selectedTab) {
                MainTab.PROCESSES ->
                  ProcessesScreen(
                    uiState = uiState,
                    getIcon = viewModel::getAppIcon,
                    onSearchChange = viewModel::updateSearchQuery,
                    onSortClick = viewModel::toggleSort,
                    onSelectProcess = viewModel::selectProcess,
                    onEndTask = viewModel::promptEndTask,
                    onConfigureLimit = viewModel::openLimitEditorForProcess,
                  )
                MainTab.PERFORMANCE -> PerformanceScreen(uiState = uiState)
                MainTab.DETAILS ->
                  DetailsScreen(
                    uiState = uiState,
                    onEndTask = viewModel::promptEndTask,
                    onConfigureLimit = viewModel::openLimitEditorForProcess,
                    onAddToWhitelist = viewModel::addToWhitelist,
                  )
                MainTab.SETTINGS ->
                  SettingsScreen(
                    uiState = uiState,
                    onTestAndStartShizuku = viewModel::testAndStartShizuku,
                    onOpenShizukuApp = viewModel::openShizukuApp,
                    onOpenLimitsManager = viewModel::openLimitsManager,
                    onOpenHistory = viewModel::openHistorySheet,
                    onOpenWhitelist = viewModel::openWhitelistSheet,
                    onToggleOverlay = ::toggleOverlay,
                    onOpacityChange = viewModel::setOverlayOpacity,
                    onToggleOverlayLock = viewModel::setOverlayLocked,
                    onToggleShowSystem = viewModel::setShowSystemProcesses,
                    onSelectInterval = viewModel::setRefreshInterval,
                    onSelectTheme = viewModel::setThemeMode,
                  )
              }
            }
          }
        }
      }
    }

    // Dialogs & modals
    uiState.pendingEndTask?.let { proc ->
      EndTaskConfirmationDialog(
        process = proc,
        onConfirm = viewModel::confirmEndTask,
        onDismiss = viewModel::dismissEndTask,
      )
    }

    if (uiState.showLimitsSheet) {
      RamLimitsManagerDialog(
        apps = uiState.installedThirdPartyApps,
        rules = uiState.rules,
        getIcon = viewModel::getAppIcon,
        onEditApp = viewModel::openLimitEditorForApp,
        onToggleRule = viewModel::toggleRuleEnabled,
        onDismiss = viewModel::closeLimitsManager,
      )
    }

    uiState.limitEditorTarget?.let { target ->
      val existing = uiState.rules.firstOrNull { it.packageName == target.packageName }
      RamLimitEditorDialog(
        target = target,
        existingRule = existing,
        onSave = { mb, enabled, grace, action ->
          viewModel.saveLimitRule(
            packageName = target.packageName,
            appLabel = target.appLabel,
            uid = target.uid,
            limitMb = mb,
            enabled = enabled,
            graceSeconds = grace,
            action = action,
          )
        },
        onDelete = { viewModel.deleteRule(target.packageName) },
        onDismiss = viewModel::closeLimitEditor,
      )
    }

    if (uiState.showHistorySheet) {
      EventHistoryDialog(
        events = uiState.events,
        onClear = viewModel::clearHistory,
        onDismiss = viewModel::closeHistorySheet,
      )
    }

    if (uiState.showWhitelistSheet) {
      WhitelistManagerDialog(
        whitelist = uiState.whitelist,
        thirdPartyApps = uiState.installedThirdPartyApps,
        onAdd = viewModel::addToWhitelist,
        onRemove = viewModel::removeFromWhitelist,
        onDismiss = viewModel::closeWhitelistSheet,
      )
    }
  }
}
