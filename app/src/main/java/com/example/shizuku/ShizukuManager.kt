package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.BuildConfig
import com.example.IShizukuTaskService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
  NOT_INSTALLED,
  DISCONNECTED,
  NO_PERMISSION,
  CONNECTED,
}

data class ShizukuSnapshot(
  val status: ShizukuStatus = ShizukuStatus.DISCONNECTED,
  val serviceBound: Boolean = false,
  val privilegedUid: Int? = null,
  val version: Int? = null,
  val lastError: String? = null,
)

class ShizukuManager(private val context: Context) {

  private val _snapshot = MutableStateFlow(ShizukuSnapshot())
  val snapshot: StateFlow<ShizukuSnapshot> = _snapshot.asStateFlow()

  @Volatile private var userService: IShizukuTaskService? = null
  @Volatile private var listenersRegistered = false
  @Volatile private var bindingRequested = false

  private val userServiceArgs by lazy {
    Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShizukuTaskServiceImpl::class.java.name)
      )
      .daemon(false)
      .processNameSuffix("shizuku_task_svc")
      .debuggable(BuildConfig.DEBUG)
      .version(BuildConfig.VERSION_CODE)
  }

  private val serviceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        if (service != null && service.pingBinder()) {
          userService = IShizukuTaskService.Stub.asInterface(service)
          _snapshot.value =
            _snapshot.value.copy(
              status = ShizukuStatus.CONNECTED,
              serviceBound = true,
              lastError = null,
            )
        }
      }

      override fun onServiceDisconnected(name: ComponentName?) {
        userService = null
        bindingRequested = false
        _snapshot.value = _snapshot.value.copy(serviceBound = false)
        refreshStatus()
      }
    }

  private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshStatus() }

  private val binderDeadListener =
    Shizuku.OnBinderDeadListener {
      userService = null
      bindingRequested = false
      _snapshot.value =
        ShizukuSnapshot(
          status = if (isShizukuInstalled()) ShizukuStatus.DISCONNECTED else ShizukuStatus.NOT_INSTALLED,
          serviceBound = false,
        )
    }

  private val permissionResultListener =
    Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
      if (requestCode == REQUEST_CODE_SHIZUKU) {
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
          refreshStatus()
          bindServiceIfReady()
        } else {
          _snapshot.value =
            _snapshot.value.copy(
              status = ShizukuStatus.NO_PERMISSION,
              lastError = "Permiso de Shizuku denegado.",
            )
        }
      }
    }

  fun start() {
    if (!listenersRegistered) {
      listenersRegistered = true
      try {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
      } catch (_: Throwable) {
        // Fallback mode when Shizuku binder cannot initialize
      }
    }
    refreshStatus()
  }

  fun stop() {
    if (listenersRegistered) {
      listenersRegistered = false
      runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
      runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
      runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
    }
    unbindService()
  }

  fun isShizukuInstalled(): Boolean {
    return try {
      context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
      true
    } catch (_: PackageManager.NameNotFoundException) {
      false
    } catch (_: Throwable) {
      false
    }
  }

  fun refreshStatus() {
    if (!isShizukuInstalled()) {
      _snapshot.value = ShizukuSnapshot(status = ShizukuStatus.NOT_INSTALLED)
      return
    }
    val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    if (!binderAlive) {
      _snapshot.value = ShizukuSnapshot(status = ShizukuStatus.DISCONNECTED)
      return
    }

    val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
    if (preV11) {
      _snapshot.value =
        ShizukuSnapshot(
          status = ShizukuStatus.DISCONNECTED,
          lastError = "Se requiere Shizuku v11 o superior.",
        )
      return
    }

    val permission =
      runCatching { Shizuku.checkSelfPermission() }.getOrDefault(PackageManager.PERMISSION_DENIED)
    val version = runCatching { Shizuku.getVersion() }.getOrNull()
    val uid = runCatching { Shizuku.getUid() }.getOrNull()

    if (permission == PackageManager.PERMISSION_GRANTED) {
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.CONNECTED,
          privilegedUid = uid,
          version = version,
          lastError = null,
        )
      bindServiceIfReady()
    } else {
      _snapshot.value =
        ShizukuSnapshot(
          status = ShizukuStatus.NO_PERMISSION,
          privilegedUid = uid,
          version = version,
        )
    }
  }

  fun requestPermission() {
    try {
      if (!Shizuku.pingBinder()) {
        refreshStatus()
        return
      }
      if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
        refreshStatus()
        return
      }
      if (Shizuku.shouldShowRequestPermissionRationale()) {
        _snapshot.value =
          _snapshot.value.copy(
            lastError = "Autoriza a Shizuku Task Manager dentro de la app Shizuku."
          )
      }
      Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
    } catch (e: Throwable) {
      _snapshot.value = _snapshot.value.copy(lastError = e.localizedMessage)
    }
  }

  fun openShizukuApp(): Boolean {
    return try {
      val launchIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
      if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        true
      } else {
        false
      }
    } catch (_: Throwable) {
      false
    }
  }

  private fun bindServiceIfReady() {
    if (userService != null || bindingRequested) return
    try {
      if (
        Shizuku.pingBinder() &&
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
      ) {
        bindingRequested = true
        Shizuku.bindUserService(userServiceArgs, serviceConnection)
      }
    } catch (e: Throwable) {
      bindingRequested = false
      _snapshot.value = _snapshot.value.copy(lastError = e.localizedMessage)
    }
  }

  private fun unbindService() {
    if (!bindingRequested && userService == null) return
    runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
    userService = null
    bindingRequested = false
  }

  suspend fun readProcMemInfo(): String? = withContext(Dispatchers.IO) {
    val svc = userService ?: return@withContext null
    runCatching { svc.readProcMemInfo().takeIf { it.isNotBlank() } }.getOrNull()
  }

  suspend fun readProcStat(): String? = withContext(Dispatchers.IO) {
    val svc = userService ?: return@withContext null
    runCatching { svc.readProcStat().takeIf { it.isNotBlank() } }.getOrNull()
  }

  suspend fun dumpProcesses(): String? = withContext(Dispatchers.IO) {
    val svc = userService ?: return@withContext null
    runCatching { svc.dumpProcesses().takeIf { it.isNotBlank() } }.getOrNull()
  }

  suspend fun dumpMemInfoSummary(): String? = withContext(Dispatchers.IO) {
    val svc = userService ?: return@withContext null
    runCatching { svc.dumpMemInfoSummary().takeIf { it.isNotBlank() } }.getOrNull()
  }

  suspend fun dumpProcessMemInfo(packageName: String): String? = withContext(Dispatchers.IO) {
    val svc = userService ?: return@withContext null
    runCatching { svc.dumpProcessMemInfo(packageName).takeIf { it.isNotBlank() } }.getOrNull()
  }

  suspend fun forceStopPackage(packageName: String): Result<Unit> = withContext(Dispatchers.IO) {
    val svc = userService
      ?: return@withContext Result.failure(
        IllegalStateException("Shizuku no está conectado. Activa Shizuku para cerrar tareas.")
      )
    try {
      val code = svc.forceStopPackage(packageName)
      if (code == 0) {
        Result.success(Unit)
      } else {
        Result.failure(
          RuntimeException("No se pudo detener $packageName (código $code / restricción del OEM).")
        )
      }
    } catch (e: SecurityException) {
      Result.failure(SecurityException("Permiso denegado por el sistema: ${e.message}"))
    } catch (e: Throwable) {
      Result.failure(e)
    }
  }

  companion object {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_SHIZUKU = 4102
  }
}
