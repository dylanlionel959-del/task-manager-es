package com.maxr3.taskmanager.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.maxr3.taskmanager.MainActivity
import com.maxr3.taskmanager.R
import com.maxr3.taskmanager.TaskManagerApp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.data.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

  private val lifecycleRegistry = LifecycleRegistry(this)
  private val store = ViewModelStore()
  private val savedStateRegistryController = SavedStateRegistryController.create(this)

  override val lifecycle: Lifecycle
    get() = lifecycleRegistry

  override val viewModelStore: ViewModelStore
    get() = store

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateRegistryController.savedStateRegistry

  private lateinit var app: TaskManagerApp
  private lateinit var windowManager: WindowManager
  private lateinit var notificationManager: NotificationManager

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var notificationJob: Job? = null

  private var bubbleView: ComposeView? = null
  private var bubbleParams: WindowManager.LayoutParams? = null

  private var windowView: ComposeView? = null
  private var windowParams: WindowManager.LayoutParams? = null

  private var isExpanded = false
  private var positionLocked = false

  override fun onCreate() {
    super.onCreate()
    savedStateRegistryController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

    app = application as TaskManagerApp
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    createNotificationChannel()
    startForegroundCompat(buildNotification("Monitoreando RAM…"))

    if (!Settings.canDrawOverlays(this)) {
      app.emitMessage("Activa el permiso 'Mostrar sobre otras apps' para usar la ventana flotante.")
      stopSelf()
      return
    }

    app.setOverlayActive(true)
    serviceScope.launch { app.sampleOnce() }

    showBubble()
    observePreferencesAndNotification()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_TOGGLE_EXPAND -> {
        if (isExpanded) collapseToBubble() else expandWindow()
      }
    }
    return START_STICKY
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    updateBoundsForOrientation()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    notificationJob?.cancel()
    removeWindowView()
    removeBubbleView()
    if (::app.isInitialized) {
      app.setOverlayActive(false)
    }
    serviceScope.cancel()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    store.clear()
    super.onDestroy()
  }

  private fun observePreferencesAndNotification() {
    serviceScope.launch {
      app.preferencesRepository.preferences.collectLatest { prefs ->
        positionLocked = prefs.overlayPositionLocked
      }
    }

    notificationJob =
      serviceScope.launch {
        app.telemetry.collectLatest { snapshot ->
          val mem = snapshot.memory
          if (mem.totalMb > 0) {
            val text =
              "RAM ${FormatUtils.formatRamMb(mem.usedMb)} / ${FormatUtils.formatRamMb(mem.totalMb)} (${FormatUtils.formatPercent(mem.usagePercent)})"
            notificationManager.notify(NOTIFICATION_ID, buildNotification(text))
          }
        }
      }
  }

  private fun overlayWindowType(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
      @Suppress("DEPRECATION")
      WindowManager.LayoutParams.TYPE_PHONE
    }
  }

  private fun attachTreeOwners(view: ComposeView) {
    view.setViewTreeLifecycleOwner(this)
    view.setViewTreeViewModelStoreOwner(this)
    view.setViewTreeSavedStateRegistryOwner(this)
  }

  private fun showBubble() {
    if (bubbleView != null) return
    val metrics = resources.displayMetrics
    val sizePx = (56 * metrics.density).toInt()
    val params =
      WindowManager.LayoutParams(
          sizePx,
          sizePx,
          overlayWindowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = (metrics.widthPixels - sizePx - (8 * metrics.density).toInt()).coerceAtLeast(0)
          y = (metrics.heightPixels * 0.28f).toInt()
        }

    val view =
      ComposeView(this).apply {
        attachTreeOwners(this)
        setContent {
          val telemetry by app.telemetry.collectAsState()
          val prefs by app.preferencesRepository.preferences.collectAsState(initial = com.maxr3.taskmanager.data.UserPreferences())
          val darkTheme = prefs.themeMode != ThemeMode.LIGHT

          FloatingRamBubble(
            usagePercent = telemetry.memory.usagePercent,
            opacity = prefs.overlayBubbleOpacity,
            darkTheme = darkTheme,
            onTap = { expandWindow() },
            onDragDelta = { dx, dy ->
              val p = bubbleParams ?: return@FloatingRamBubble
              p.x = (p.x + dx.toInt()).coerceIn(0, (metrics.widthPixels - p.width).coerceAtLeast(0))
              p.y = (p.y + dy.toInt()).coerceIn(0, (metrics.heightPixels - p.height).coerceAtLeast(0))
              runCatching { windowManager.updateViewLayout(this, p) }
            },
            onDragEnd = {
              val p = bubbleParams ?: return@FloatingRamBubble
              val margin = (6 * metrics.density).toInt()
              val midX = resources.displayMetrics.widthPixels / 2
              p.x =
                if (p.x + p.width / 2 < midX) margin
                else (resources.displayMetrics.widthPixels - p.width - margin).coerceAtLeast(0)
              runCatching { windowManager.updateViewLayout(this, p) }
            },
          )
        }
      }

    bubbleView = view
    bubbleParams = params
    runCatching { windowManager.addView(view, params) }
  }

  private fun removeBubbleView() {
    bubbleView?.let { runCatching { windowManager.removeView(it) } }
    bubbleView = null
    bubbleParams = null
  }

  private fun expandWindow() {
    if (isExpanded) return
    isExpanded = true
    removeBubbleView()

    val (targetW, targetH) = computeExpandedSize()
    val metrics = resources.displayMetrics

    val params =
      WindowManager.LayoutParams(
          targetW,
          targetH,
          overlayWindowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = ((metrics.widthPixels - targetW) / 2).coerceAtLeast(0)
          y = ((metrics.heightPixels - targetH) / 5).coerceAtLeast(24)
        }

    val view =
      ComposeView(this).apply {
        attachTreeOwners(this)
        setContent {
          val telemetry by app.telemetry.collectAsState()
          val prefs by app.preferencesRepository.preferences.collectAsState(initial = com.maxr3.taskmanager.data.UserPreferences())
          val darkTheme = prefs.themeMode != ThemeMode.LIGHT

          FloatingMiniTaskManagerWindow(
            telemetry = telemetry,
            positionLocked = prefs.overlayPositionLocked,
            darkTheme = darkTheme,
            getIcon = { pkg -> app.memoryRepository.getAppIcon(pkg) },
            onDragDelta = { dx, dy ->
              val p = windowParams ?: return@FloatingMiniTaskManagerWindow
              val dm = resources.displayMetrics
              p.x = (p.x + dx.toInt()).coerceIn(0, (dm.widthPixels - p.width).coerceAtLeast(0))
              p.y = (p.y + dy.toInt()).coerceIn(0, (dm.heightPixels - p.height).coerceAtLeast(0))
              runCatching { windowManager.updateViewLayout(this, p) }
            },
            onToggleLock = {
              serviceScope.launch {
                app.preferencesRepository.setOverlayLocked(!prefs.overlayPositionLocked)
              }
            },
            onOpenFullApp = {
              val launch =
                Intent(this@OverlayService, MainActivity::class.java).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
              startActivity(launch)
              collapseToBubble()
            },
            onMinimize = { collapseToBubble() },
            onCloseService = { stopSelf() },
            onKillProcess = { proc -> killFromOverlay(proc) },
          )
        }
      }

    windowView = view
    windowParams = params
    runCatching { windowManager.addView(view, params) }
  }

  private fun removeWindowView() {
    windowView?.let { runCatching { windowManager.removeView(it) } }
    windowView = null
    windowParams = null
  }

  private fun collapseToBubble() {
    if (!isExpanded) return
    isExpanded = false
    removeWindowView()
    showBubble()
  }

  private fun computeExpandedSize(): Pair<Int, Int> {
    val dm = resources.displayMetrics
    val isLandscape = dm.widthPixels > dm.heightPixels
    val density = dm.density
    val width =
      if (isLandscape) {
        (dm.widthPixels * 0.44f).toInt().coerceIn((280 * density).toInt(), (420 * density).toInt())
      } else {
        (dm.widthPixels * 0.88f).toInt().coerceIn((270 * density).toInt(), (380 * density).toInt())
      }
    val height =
      if (isLandscape) {
        (dm.heightPixels * 0.78f).toInt().coerceIn((220 * density).toInt(), (360 * density).toInt())
      } else {
        (dm.heightPixels * 0.48f).toInt().coerceIn((280 * density).toInt(), (460 * density).toInt())
      }
    return width to height
  }

  private fun updateBoundsForOrientation() {
    val dm = resources.displayMetrics
    bubbleView?.let { v ->
      val p = bubbleParams ?: return@let
      p.x = p.x.coerceIn(0, (dm.widthPixels - p.width).coerceAtLeast(0))
      p.y = p.y.coerceIn(0, (dm.heightPixels - p.height).coerceAtLeast(0))
      runCatching { windowManager.updateViewLayout(v, p) }
    }
    windowView?.let { v ->
      val p = windowParams ?: return@let
      val (newW, newH) = computeExpandedSize()
      p.width = newW
      p.height = newH
      p.x = p.x.coerceIn(0, (dm.widthPixels - newW).coerceAtLeast(0))
      p.y = p.y.coerceIn(0, (dm.heightPixels - newH).coerceAtLeast(0))
      runCatching { windowManager.updateViewLayout(v, p) }
    }
  }

  private fun killFromOverlay(process: ProcessInfo) {
    if (process.protection.isProtected) {
      app.emitMessage("Protegido: ${process.protection.reason}")
      return
    }
    serviceScope.launch {
      val result = app.shizukuManager.forceStopPackage(process.packageName)
      if (result.isSuccess) {
        app.ramLimitRepository.logEvent(
          packageName = process.packageName,
          appLabel = process.appLabel,
          reachedRamMb = process.pssMb.coerceAtLeast(0.0).toInt(),
          limitMb = process.activeRule?.limitMb ?: 0,
          actionTaken = "Cerrada desde Overlay",
          succeeded = true,
        )
        app.sampleOnce()
      } else {
        app.emitMessage(result.exceptionOrNull()?.localizedMessage ?: "No se pudo cerrar")
      }
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = getString(R.string.overlay_channel_desc) }
      notificationManager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(contentText: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val toggleIntent =
      PendingIntent.getService(
        this,
        2,
        Intent(this, OverlayService::class.java).apply { action = ACTION_TOGGLE_EXPAND },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.overlay_notification_title))
      .setContentText(contentText)
      .setContentIntent(openIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .addAction(0, "Mostrar/Ocultar", toggleIntent)
      .addAction(0, "Detener", stopIntent)
      .build()
  }

  private fun startForegroundCompat(notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  companion object {
    const val CHANNEL_ID = "overlay_ram_monitor"
    const val NOTIFICATION_ID = 1091
    const val ACTION_STOP = "com.maxr3.taskmanager.overlay.ACTION_STOP"
    const val ACTION_TOGGLE_EXPAND = "com.maxr3.taskmanager.overlay.ACTION_TOGGLE_EXPAND"

    fun start(context: Context) {
      val intent = Intent(context, OverlayService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, OverlayService::class.java))
    }
  }
}
