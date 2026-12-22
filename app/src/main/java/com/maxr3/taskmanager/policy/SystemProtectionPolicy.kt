package com.maxr3.taskmanager.policy

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.maxr3.taskmanager.shizuku.ShizukuManager

data class ProtectionEvaluation(
  val isProtected: Boolean,
  val isSystemApp: Boolean,
  val isCriticalPackage: Boolean,
  val isWhitelistedByUser: Boolean,
  val reason: String,
)

/**
 * Mandatory protection policy that blocks killing or auto-limiting system processes,
 * core telephony/network packages, active launcher, Shizuku itself, and this Task Manager.
 */
class SystemProtectionPolicy(private val context: Context) {

  private val packageManager: PackageManager = context.packageManager

  @Volatile private var cachedLauncherPackages: Set<String> = emptySet()
  @Volatile private var lastLauncherRefreshMs: Long = 0L

  fun evaluate(
    packageName: String,
    uid: Int,
    userWhitelist: Set<String> = emptySet(),
  ): ProtectionEvaluation {
    val cleanPkg = packageName.substringBefore(":").trim()
    val isSelf = cleanPkg == context.packageName
    val isShizuku = cleanPkg == ShizukuManager.SHIZUKU_PACKAGE
    val isLauncher = cleanPkg in getLauncherPackages()
    val isCritical =
      cleanPkg in CRITICAL_PACKAGES ||
        CRITICAL_PREFIXES.any { cleanPkg.startsWith(it) } ||
        isSelf ||
        isShizuku ||
        isLauncher

    val isLowUid = uid in 0 until FIRST_APP_UID
    val appInfo =
      runCatching { packageManager.getApplicationInfo(cleanPkg, 0) }.getOrNull()
    val isSystemFlag =
      appInfo != null &&
        ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
          (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
    val isWhitelisted = cleanPkg in userWhitelist

    val reason =
      when {
        isSelf -> "Este administrador de tareas está protegido"
        isShizuku -> "Servicio Shizuku esencial para monitoreo"
        isLauncher -> "Launcher del sistema activo"
        isLowUid -> "UID de sistema ($uid < 10000)"
        isCritical -> "Proceso crítico del sistema Android"
        isSystemFlag -> "Aplicación preinstalada del sistema"
        isWhitelisted -> "Protegida en tu lista blanca"
        else -> "Aplicación de terceros"
      }

    val isProtected = isLowUid || isCritical || isSystemFlag || isWhitelisted

    return ProtectionEvaluation(
      isProtected = isProtected,
      isSystemApp = isLowUid || isSystemFlag || (isCritical && !isSelf && !isShizuku),
      isCriticalPackage = isCritical,
      isWhitelistedByUser = isWhitelisted,
      reason = reason,
    )
  }

  fun isThirdPartyModifiable(packageName: String, uid: Int): Boolean {
    return !evaluate(packageName, uid).isProtected
  }

  private fun getLauncherPackages(): Set<String> {
    val now = System.currentTimeMillis()
    if (cachedLauncherPackages.isNotEmpty() && now - lastLauncherRefreshMs < 60_000L) {
      return cachedLauncherPackages
    }
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved =
      runCatching {
          packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
        }
        .getOrDefault(emptySet())
    cachedLauncherPackages = resolved
    lastLauncherRefreshMs = now
    return resolved
  }

  companion object {
    const val FIRST_APP_UID = 10000

    private val CRITICAL_PACKAGES =
      setOf(
        "android",
        "system_server",
        "com.android.systemui",
        "com.android.phone",
        "com.android.settings",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.android.networkstack",
        "com.android.networkstack.tethering",
        "com.android.se",
        "com.android.shell",
        "com.android.permissioncontroller",
        "com.android.keychain",
        "com.android.inputmethod.latin",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.inputmethod.latin",
        "com.miui.securitycenter",
        "com.miui.home",
        "com.samsung.android.incallui",
      )

    private val CRITICAL_PREFIXES =
      listOf(
        "com.android.providers.",
        "com.android.server.",
        "com.android.telecom",
        "com.android.telephony",
        "com.qualcomm.",
        "com.mediatek.",
      )
  }
}
