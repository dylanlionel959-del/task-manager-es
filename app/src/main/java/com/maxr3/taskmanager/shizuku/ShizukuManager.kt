package com.maxr3.taskmanager.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.maxr3.taskmanager.BuildConfig
import com.maxr3.taskmanager.IShizukuTaskService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
  val isTesting: Boolean = false,
  val lastError: String? = null,
  val lastDiagnostic: String? = null,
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
          bindingRequested = true
          _snapshot.value =
            _snapshot.value.copy(
              status = ShizukuStatus.CONNECTED,
              serviceBound = true,
              lastError = null,
              lastDiagnostic = "Servicio privilegiado vinculado correctamente.",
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
          lastDiagnostic = "La conexión con Shizuku se detuvo. Pulsa 'Probar y empezar'.",
        )
    }

  private val permissionResultListener =
    Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
      if (requestCode == REQUEST_CODE_SHIZUKU) {
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
          refreshStatus()
          bindServiceIfReady(forceRebind = true)
        } else {
          _snapshot.value =
            _snapshot.value.copy(
              status = ShizukuStatus.NO_PERMISSION,
              lastError = "Permiso de Shizuku denegado.",
              lastDiagnostic = "Permiso denegado. Vuelve a pulsar 'Probar y empezar' o autoriza en Shizuku.",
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
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.NOT_INSTALLED,
          serviceBound = false,
          isTesting = false,
        )
      return
    }
    val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    if (!binderAlive) {
      userService = null
      bindingRequested = false
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.DISCONNECTED,
          serviceBound = false,
        )
      return
    }

    val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
    if (preV11) {
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.DISCONNECTED,
          serviceBound = false,
          lastError = "Se requiere Shizuku v11 o superior.",
        )
      return
    }

    val permission =
      runCatching { Shizuku.checkSelfPermission() }.getOrDefault(PackageManager.PERMISSION_DENIED)
    val version = runCatching { Shizuku.getVersion() }.getOrNull()
    val uid = runCatching { Shizuku.getUid() }.getOrNull()

    if (permission == PackageManager.PERMISSION_GRANTED) {
      val boundNow = userService?.asBinder()?.pingBinder() == true
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.CONNECTED,
          serviceBound = boundNow,
          privilegedUid = uid,
          version = version,
          lastError = null,
        )
      if (!boundNow) {
        userService = null
        bindingRequested = false
        bindServiceIfReady(forceRebind = false)
      }
    } else {
      userService = null
      bindingRequested = false
      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.NO_PERMISSION,
          serviceBound = false,
          privilegedUid = uid,
          version = version,
        )
    }
  }

  /**
   * Real diagnostic & start sequence:
   * 1. Ensures listeners are active.
   * 2. Checks Shizuku installation and pings binder (with short retries).
   * 3. Checks permission and requests it if missing.
   * 4. Rebinds UserService and verifies a live /proc/meminfo read.
   */
  suspend fun testAndStart(): String = withContext(Dispatchers.IO) {
    _snapshot.value = _snapshot.value.copy(isTesting = true, lastError = null, lastDiagnostic = "Comprobando Shizuku…")
    try {
      start()
      if (!isShizukuInstalled()) {
        val msg = "Shizuku no está instalado. Instálalo primero (moe.shizuku.privileged.api)."
        _snapshot.value =
          _snapshot.value.copy(
            status = ShizukuStatus.NOT_INSTALLED,
            serviceBound = false,
            isTesting = false,
            lastError = msg,
            lastDiagnostic = msg,
          )
        return@withContext msg
      }

      var binderAlive = false
      for (attempt in 0 until 4) {
        binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (binderAlive) break
        delay(350L)
      }

      if (!binderAlive) {
        val msg = "Shizuku está instalado pero su servicio no está iniciado. Abre Shizuku, pulsa Iniciar (ADB/Depuración inalámbrica) y vuelve a probar."
        _snapshot.value =
          _snapshot.value.copy(
            status = ShizukuStatus.DISCONNECTED,
            serviceBound = false,
            isTesting = false,
            lastError = msg,
            lastDiagnostic = msg,
          )
        return@withContext msg
      }

      val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
      if (preV11) {
        val msg = "Se requiere Shizuku v11 o superior."
        _snapshot.value =
          _snapshot.value.copy(
            status = ShizukuStatus.DISCONNECTED,
            isTesting = false,
            lastError = msg,
            lastDiagnostic = msg,
          )
        return@withContext msg
      }

      val version = runCatching { Shizuku.getVersion() }.getOrNull()
      val uid = runCatching { Shizuku.getUid() }.getOrNull()
      val permission =
        runCatching { Shizuku.checkSelfPermission() }.getOrDefault(PackageManager.PERMISSION_DENIED)

      if (permission != PackageManager.PERMISSION_GRANTED) {
        withContext(Dispatchers.Main) {
          runCatching { Shizuku.requestPermission(REQUEST_CODE_SHIZUKU) }
        }
        val msg = "Shizuku sí está activo (v${version ?: "?"}). Acepta el permiso solicitado y pulsa de nuevo 'Probar y empezar'."
        _snapshot.value =
          _snapshot.value.copy(
            status = ShizukuStatus.NO_PERMISSION,
            serviceBound = false,
            privilegedUid = uid,
            version = version,
            isTesting = false,
            lastDiagnostic = msg,
          )
        return@withContext msg
      }

      // Permission is granted: force a clean bind of UserService
      withContext(Dispatchers.Main) { bindServiceIfReady(forceRebind = true) }

      var connected = false
      for (i in 0 until 12) {
        if (userService?.asBinder()?.pingBinder() == true) {
          connected = true
          break
        }
        delay(250L)
      }

      if (!connected) {
        val msg = "Permiso concedido, pero UserService tardó en responder. Intenta pulsar 'Probar y empezar' otra vez."
        _snapshot.value =
          _snapshot.value.copy(
            status = ShizukuStatus.CONNECTED,
            serviceBound = false,
            privilegedUid = uid,
            version = version,
            isTesting = false,
            lastError = msg,
            lastDiagnostic = msg,
          )
        return@withContext msg
      }

      val testMem = runCatching { userService?.readProcMemInfo() }.getOrNull()
      val ok = !testMem.isNullOrBlank()
      val msg =
        if (ok) {
          "Conectado y funcionando (UID ${uid ?: "?"} · Shizuku v${version ?: "?"}). Monitoreo iniciado."
        } else {
          "Vinculado, pero la lectura de /proc/meminfo devolvió vacío. Verifica los permisos de Shizuku."
        }

      _snapshot.value =
        _snapshot.value.copy(
          status = ShizukuStatus.CONNECTED,
          serviceBound = ok,
          privilegedUid = uid,
          version = version,
          isTesting = false,
          lastError = if (ok) null else msg,
          lastDiagnostic = msg,
        )
      return@withContext msg
    } catch (e: Throwable) {
      val msg = "Error al probar Shizuku: ${e.localizedMessage ?: e.javaClass.simpleName}"
      _snapshot.value =
        _snapshot.value.copy(
          isTesting = false,
          lastError = msg,
          lastDiagnostic = msg,
        )
      return@withContext msg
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
        bindServiceIfReady(forceRebind = true)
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

  private fun bindServiceIfReady(forceRebind: Boolean) {
    if (!forceRebind && userService?.asBinder()?.pingBinder() == true) return
    if (forceRebind) {
      runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
      userService = null
      bindingRequested = false
    }
    if (bindingRequested) return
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
