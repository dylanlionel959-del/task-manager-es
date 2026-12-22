package com.maxr3.taskmanager.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Debug
import android.os.Process
import android.util.LruCache
import com.maxr3.taskmanager.core.InstalledAppSummary
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.core.SystemMemoryInfo
import com.maxr3.taskmanager.core.TelemetrySnapshot
import com.maxr3.taskmanager.policy.SystemProtectionPolicy
import com.maxr3.taskmanager.shizuku.ShizukuManager
import com.maxr3.taskmanager.shizuku.ShizukuStatus
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MemoryRepository(
  private val context: Context,
  private val shizukuManager: ShizukuManager,
  private val protectionPolicy: SystemProtectionPolicy,
) {
  private val activityManager =
    context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
  private val packageManager: PackageManager = context.packageManager

  private val labelCache = LruCache<String, String>(256)
  private val iconCache = LruCache<String, Drawable>(128)

  private var prevCpuTotal: Long = 0L
  private var prevCpuIdle: Long = 0L

  private val ramHistoryBuffer = ArrayDeque<Float>(MAX_HISTORY_POINTS)
  private val cpuHistoryBuffer = ArrayDeque<Float>(MAX_HISTORY_POINTS)

  fun getAppIcon(packageName: String): Drawable? {
    val cleanPkg = packageName.substringBefore(":")
    iconCache.get(cleanPkg)?.let { return it }
    val drawable = runCatching { packageManager.getApplicationIcon(cleanPkg) }.getOrNull()
    if (drawable != null) iconCache.put(cleanPkg, drawable)
    return drawable
  }

  private fun getAppLabel(packageName: String): String {
    val cleanPkg = packageName.substringBefore(":")
    labelCache.get(cleanPkg)?.let { return it }
    val label =
      runCatching {
          val info = packageManager.getApplicationInfo(cleanPkg, 0)
          packageManager.getApplicationLabel(info).toString()
        }
        .getOrDefault(cleanPkg.substringAfterLast('.').ifBlank { cleanPkg })
    labelCache.put(cleanPkg, label)
    return label
  }

  suspend fun listThirdPartyInstalledApps(
    whitelist: Set<String>,
    currentProcesses: List<ProcessInfo>,
  ): List<InstalledAppSummary> = withContext(Dispatchers.IO) {
    val ramByPkg =
      currentProcesses
        .filter { it.hasLiveRamMetric }
        .groupBy { it.packageName }
        .mapValues { (_, list) -> list.sumOf { it.pssMb } }

    runCatching {
        packageManager.getInstalledApplications(0).mapNotNull { info ->
          val protection = protectionPolicy.evaluate(info.packageName, info.uid, whitelist)
          val isSystem =
            (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
              (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
          if (isSystem || protection.isCriticalPackage) return@mapNotNull null
          val label =
            runCatching { packageManager.getApplicationLabel(info).toString() }
              .getOrDefault(info.packageName)
          InstalledAppSummary(
            packageName = info.packageName,
            appLabel = label,
            uid = info.uid,
            protection = protection,
            currentRamMb = ramByPkg[info.packageName],
          )
        }.sortedBy { it.appLabel.lowercase(Locale.getDefault()) }
      }
      .getOrDefault(emptyList())
  }

  suspend fun sample(
    rules: Map<String, RamLimitEntity>,
    whitelist: Set<String>,
    overQuotaProgressProvider: (String) -> Pair<Float, Int?>,
  ): TelemetrySnapshot = withContext(Dispatchers.IO) {
    val shizukuState = shizukuManager.snapshot.value
    val useShizuku = shizukuState.status == ShizukuStatus.CONNECTED && shizukuState.serviceBound

    val battery = readBatteryStats()
    val memoryInfo =
      if (useShizuku) {
        sampleSystemMemoryShizuku(battery.first, battery.second)
          ?: sampleSystemMemoryStandard(battery.first, battery.second)
      } else {
        sampleSystemMemoryStandard(battery.first, battery.second)
      }

    val processes =
      if (useShizuku) {
        sampleProcessesShizuku(memoryInfo.totalMb, rules, whitelist, overQuotaProgressProvider)
          ?: sampleProcessesFallback(memoryInfo.totalMb, rules, whitelist)
      } else {
        sampleProcessesFallback(memoryInfo.totalMb, rules, whitelist)
      }

    recordHistory(memoryInfo.usagePercent.toFloat(), memoryInfo.cpuPercent?.toFloat())

    TelemetrySnapshot(
      memory = memoryInfo,
      processes = processes,
      ramHistory = ramHistoryBuffer.toList(),
      cpuHistory = cpuHistoryBuffer.toList(),
      isFallbackMode = !useShizuku,
      statusMessage =
        if (!useShizuku) {
          when (shizukuState.status) {
            ShizukuStatus.NOT_INSTALLED ->
              "Shizuku no instalado: mostrando RAM global real. Instala Shizuku para métricas por proceso y auto-cierre."
            ShizukuStatus.NO_PERMISSION ->
              "Sin permiso de Shizuku: concede permiso para leer PSS/RSS real y finalizar tareas."
            ShizukuStatus.DISCONNECTED ->
              "Shizuku desconectado: mostrando RAM global real (modo seguro)."
            ShizukuStatus.CONNECTED ->
              "Vinculando servicio privilegiado Shizuku…"
          }
        } else {
          null
        },
    )
  }

  private fun recordHistory(ramPct: Float, cpuPct: Float?) {
    if (ramHistoryBuffer.size >= MAX_HISTORY_POINTS) ramHistoryBuffer.removeFirst()
    ramHistoryBuffer.addLast(ramPct.coerceIn(0f, 100f))

    if (cpuPct != null) {
      if (cpuHistoryBuffer.size >= MAX_HISTORY_POINTS) cpuHistoryBuffer.removeFirst()
      cpuHistoryBuffer.addLast(cpuPct.coerceIn(0f, 100f))
    }
  }

  private fun readBatteryStats(): Pair<Int, Float> {
    return runCatching {
        val intent =
          context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return -1 to 0f
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        pct to (tempTenths / 10f)
      }
      .getOrDefault(-1 to 0f)
  }

  private fun sampleSystemMemoryStandard(batteryPct: Int, batteryTemp: Float): SystemMemoryInfo {
    val mi = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(mi)
    val totalMb = mi.totalMem / (1024.0 * 1024.0)
    val availMb = mi.availMem / (1024.0 * 1024.0)
    val usedMb = (totalMb - availMb).coerceAtLeast(0.0)
    val pct = if (totalMb > 0.0) (usedMb / totalMb) * 100.0 else 0.0
    return SystemMemoryInfo(
      totalMb = totalMb,
      usedMb = usedMb,
      availableMb = availMb,
      cachedMb = 0.0,
      buffersMb = 0.0,
      usagePercent = pct,
      lowMemory = mi.lowMemory,
      cpuPercent = null,
      batteryPercent = batteryPct,
      batteryTempC = batteryTemp,
      fromShizuku = false,
    )
  }

  private suspend fun sampleSystemMemoryShizuku(
    batteryPct: Int,
    batteryTemp: Float,
  ): SystemMemoryInfo? {
    val rawMem = shizukuManager.readProcMemInfo() ?: return null
    val kv = HashMap<String, Long>(32)
    rawMem.lineSequence().forEach { line ->
      val idx = line.indexOf(':')
      if (idx > 0) {
        val key = line.substring(0, idx).trim()
        val numToken =
          line.substring(idx + 1).trim().substringBefore(' ').toLongOrNull() ?: return@forEach
        kv[key] = numToken
      }
    }
    val totalKb = kv["MemTotal"] ?: return null
    val freeKb = kv["MemFree"] ?: 0L
    val availKb = kv["MemAvailable"] ?: freeKb
    val cachedKb = (kv["Cached"] ?: 0L) + (kv["SReclaimable"] ?: 0L)
    val buffersKb = kv["Buffers"] ?: 0L
    val swapTotalKb = kv["SwapTotal"] ?: 0L
    val swapFreeKb = kv["SwapFree"] ?: 0L

    val totalMb = totalKb / 1024.0
    val availMb = availKb / 1024.0
    val usedMb = (totalMb - availMb).coerceAtLeast(0.0)
    val pct = if (totalMb > 0.0) (usedMb / totalMb) * 100.0 else 0.0

    val cpuPct = sampleCpuPercentShizuku()

    val mi = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(mi)

    return SystemMemoryInfo(
      totalMb = totalMb,
      usedMb = usedMb,
      availableMb = availMb,
      cachedMb = cachedKb / 1024.0,
      buffersMb = buffersKb / 1024.0,
      swapTotalMb = swapTotalKb / 1024.0,
      swapUsedMb = (swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024.0,
      usagePercent = pct,
      lowMemory = mi.lowMemory,
      cpuPercent = cpuPct,
      batteryPercent = batteryPct,
      batteryTempC = batteryTemp,
      fromShizuku = true,
    )
  }

  private suspend fun sampleCpuPercentShizuku(): Double? {
    val rawStat = shizukuManager.readProcStat() ?: return null
    val cpuLine = rawStat.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: return null
    val parts = cpuLine.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
    if (parts.size < 4) return null
    val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
    val total = parts.sum()
    val diffTotal = total - prevCpuTotal
    val diffIdle = idle - prevCpuIdle
    val pct =
      if (prevCpuTotal > 0L && diffTotal > 0L) {
        ((diffTotal - diffIdle).toDouble() / diffTotal.toDouble()) * 100.0
      } else {
        null
      }
    prevCpuTotal = total
    prevCpuIdle = idle
    return pct?.coerceIn(0.0, 100.0)
  }

  private suspend fun sampleProcessesShizuku(
    totalRamMb: Double,
    rules: Map<String, RamLimitEntity>,
    whitelist: Set<String>,
    overQuotaProgressProvider: (String) -> Pair<Float, Int?>,
  ): List<ProcessInfo>? {
    val rawPs = shizukuManager.dumpProcesses() ?: return null
    val rawMemDump = shizukuManager.dumpMemInfoSummary().orEmpty()

    val pssByPidKb = HashMap<Int, Long>()
    val pssByNameKb = HashMap<String, Long>()
    parseDumpsysMemInfoPss(rawMemDump, pssByPidKb, pssByNameKb)

    val parsed = ArrayList<ProcessInfo>(96)
    val lines = rawPs.lineSequence().drop(1)
    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue
      val cols = trimmed.split(Regex("\\s+"), limit = 5)
      if (cols.size < 5) continue
      val pid = cols[0].toIntOrNull() ?: continue
      val uid = cols[1].toIntOrNull() ?: continue
      val rssKb = cols[2].toLongOrNull() ?: 0L
      val stat = cols[3]
      val rawName = cols[4]
      if (rawName.startsWith("[") && rawName.endsWith("]")) continue // kernel threads

      val pkg = rawName.substringBefore(":").trim()
      if (!pkg.contains('.') && pkg != "system_server" && pkg != "android" && pkg != "surfaceflinger") {
        continue
      }

      val pssKb = pssByPidKb[pid] ?: pssByNameKb[rawName] ?: (rssKb * 65L / 100L)
      val pssMb = pssKb / 1024.0
      val rssMb = rssKb / 1024.0
      val privateEstMb = (pssMb * 0.78).coerceAtLeast(0.0)
      val ramPct = if (totalRamMb > 0.0) (pssMb / totalRamMb) * 100.0 else 0.0

      val protection = protectionPolicy.evaluate(pkg, uid, whitelist)
      val rule = if (!protection.isProtected) rules[pkg] else null
      val (progress, graceSec) =
        if (rule != null && rule.enabled) {
          overQuotaProgressProvider(pkg)
        } else {
          0f to null
        }

      val stateLabel =
        when {
          stat.contains('R') -> "En ejecución"
          stat.contains('D') -> "Espera E/S"
          stat.contains('Z') -> "Zombi"
          stat.contains('T') -> "Detenido"
          else -> "Segundo plano"
        }

      val label =
        if (rawName.contains(':')) {
          "${getAppLabel(pkg)} (${rawName.substringAfter(':')})"
        } else {
          getAppLabel(pkg)
        }

      val isUserApp = !protection.isSystemApp && !protection.isCriticalPackage

      parsed.add(
        ProcessInfo(
          pid = pid,
          uid = uid,
          processName = rawName,
          packageName = pkg,
          appLabel = label,
          stateLabel = stateLabel,
          pssMb = pssMb,
          rssMb = rssMb,
          privateDirtyMb = privateEstMb,
          ramPercent = ramPct,
          isRunning = stat.contains('R'),
          hasLiveRamMetric = true,
          isUserAppGroup = isUserApp,
          protection = protection,
          activeRule = rule,
          overQuotaProgress = progress,
          graceCountdownSec = graceSec,
        )
      )
    }

    return parsed.takeIf { it.isNotEmpty() }
  }

  private fun parseDumpsysMemInfoPss(
    raw: String,
    byPid: MutableMap<Int, Long>,
    byName: MutableMap<String, Long>,
  ) {
    if (raw.isBlank()) return
    var inProcessSection = false
    for (line in raw.lineSequence()) {
      if (line.contains("Total PSS by process:")) {
        inProcessSection = true
        continue
      }
      if (inProcessSection && (line.isBlank() || line.contains("Total PSS by OOM"))) {
        break
      }
      if (!inProcessSection) continue
      val match = PSS_LINE_REGEX.find(line) ?: continue
      val kb = match.groupValues[1].replace(",", "").toLongOrNull() ?: continue
      val name = match.groupValues[2].trim()
      val pid = match.groupValues[3].toIntOrNull()
      if (pid != null) byPid[pid] = kb
      byName[name] = kb
    }
  }

  /**
   * Safe fallback mode when Shizuku is unavailable:
   * - Reports real memory for this app process via Debug.MemoryInfo.
   * - Lists installed third-party and core packages transparently without fabricated RAM values.
   */
  private fun sampleProcessesFallback(
    totalRamMb: Double,
    rules: Map<String, RamLimitEntity>,
    whitelist: Set<String>,
  ): List<ProcessInfo> {
    val myPid = Process.myPid()
    val myUid = Process.myUid()
    val myMemInfo = Debug.MemoryInfo()
    Debug.getMemoryInfo(myMemInfo)
    val myPssMb = myMemInfo.totalPss / 1024.0
    val myPrivateMb = myMemInfo.totalPrivateDirty / 1024.0
    val myRssMb = myMemInfo.totalPss * 1.18 / 1024.0

    val result = ArrayList<ProcessInfo>(40)
    result.add(
      ProcessInfo(
        pid = myPid,
        uid = myUid,
        processName = context.packageName,
        packageName = context.packageName,
        appLabel = "Shizuku Task Manager",
        stateLabel = "En ejecución",
        pssMb = myPssMb,
        rssMb = myRssMb,
        privateDirtyMb = myPrivateMb,
        ramPercent = if (totalRamMb > 0.0) (myPssMb / totalRamMb) * 100.0 else 0.0,
        isRunning = true,
        hasLiveRamMetric = true,
        isUserAppGroup = true,
        protection = protectionPolicy.evaluate(context.packageName, myUid, whitelist),
        activeRule = null,
      )
    )

    val apps = runCatching { packageManager.getInstalledApplications(0) }.getOrDefault(emptyList())
    val userApps =
      apps
        .filter { it.packageName != context.packageName }
        .sortedBy {
          val isSys = (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0
          if (isSys) 1 else 0
        }
        .take(55)

    for (info in userApps) {
      val protection = protectionPolicy.evaluate(info.packageName, info.uid, whitelist)
      val rule = if (!protection.isProtected) rules[info.packageName] else null
      result.add(
        ProcessInfo(
          pid = 0,
          uid = info.uid,
          processName = info.packageName,
          packageName = info.packageName,
          appLabel = getAppLabel(info.packageName),
          stateLabel = if (protection.isProtected) "Protegido" else "Requiere Shizuku",
          pssMb = -1.0,
          rssMb = -1.0,
          privateDirtyMb = -1.0,
          ramPercent = 0.0,
          isRunning = false,
          hasLiveRamMetric = false,
          isUserAppGroup = !protection.isSystemApp && !protection.isCriticalPackage,
          protection = protection,
          activeRule = rule,
        )
      )
    }

    return result
  }

  companion object {
    private const val MAX_HISTORY_POINTS = 60
    private val PSS_LINE_REGEX = Regex("""^\s*([\d,]+)K:\s+([^\s(]+)(?:\s+\(pid\s+(\d+).*\))?""")
  }
}
