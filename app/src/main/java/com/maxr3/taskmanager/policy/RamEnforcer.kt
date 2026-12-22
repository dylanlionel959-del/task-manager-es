package com.maxr3.taskmanager.policy

import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.data.LimitAction
import com.maxr3.taskmanager.data.RamLimitEntity
import com.maxr3.taskmanager.data.RamLimitRepository
import com.maxr3.taskmanager.shizuku.ShizukuManager
import java.util.concurrent.ConcurrentHashMap

data class EnforcementOutcome(
  val packageName: String,
  val appLabel: String,
  val reachedRamMb: Int,
  val limitMb: Int,
  val killed: Boolean,
  val message: String,
)

/**
 * Evaluates live per-package RAM against configured quotas with hysteresis/grace window
 * (minimum 2 consecutive ticks and configurable grace seconds) before stopping a third-party app.
 */
class RamEnforcer(
  private val shizukuManager: ShizukuManager,
  private val limitRepository: RamLimitRepository,
  private val protectionPolicy: SystemProtectionPolicy,
) {
  private data class BreachTracker(
    var firstBreachAtMs: Long,
    var consecutiveTicks: Int,
    var lastActionAtMs: Long = 0L,
  )

  private val trackers = ConcurrentHashMap<String, BreachTracker>()

  fun getProgressAndCountdown(packageName: String, rule: RamLimitEntity?): Pair<Float, Int?> {
    if (rule == null || !rule.enabled) return 0f to null
    val tracker = trackers[packageName] ?: return 0f to null
    val elapsedMs = (System.currentTimeMillis() - tracker.firstBreachAtMs).coerceAtLeast(0L)
    val graceMs = rule.graceSeconds.coerceAtLeast(2) * 1000L
    val progress = (elapsedMs.toFloat() / graceMs.toFloat()).coerceIn(0f, 1f)
    val remainingSec = (((graceMs - elapsedMs) + 999L) / 1000L).toInt().coerceAtLeast(0)
    return progress to remainingSec
  }

  suspend fun evaluateAndEnforce(
    processes: List<ProcessInfo>,
    rules: Map<String, RamLimitEntity>,
    whitelist: Set<String>,
  ): List<EnforcementOutcome> {
    if (rules.isEmpty()) {
      trackers.clear()
      return emptyList()
    }

    val outcomes = mutableListOf<EnforcementOutcome>()
    val now = System.currentTimeMillis()
    val aggregatedByPkg =
      processes
        .filter { it.hasLiveRamMetric }
        .groupBy { it.packageName }

    // Clear stale trackers for apps no longer running or disabled
    trackers.keys.removeAll { pkg ->
      val rule = rules[pkg]
      rule == null || !rule.enabled || pkg !in aggregatedByPkg
    }

    for ((pkg, pkgProcesses) in aggregatedByPkg) {
      val rule = rules[pkg] ?: continue
      if (!rule.enabled) continue

      val sampleUid = pkgProcesses.first().uid
      val protection = protectionPolicy.evaluate(pkg, sampleUid, whitelist)
      if (protection.isProtected) {
        trackers.remove(pkg)
        continue
      }

      val totalPssMb = pkgProcesses.sumOf { it.pssMb }
      if (totalPssMb <= rule.limitMb) {
        trackers.remove(pkg)
        continue
      }

      val tracker = trackers.getOrPut(pkg) { BreachTracker(firstBreachAtMs = now, consecutiveTicks = 0) }
      tracker.consecutiveTicks += 1

      val elapsedMs = now - tracker.firstBreachAtMs
      val requiredGraceMs = rule.graceSeconds.coerceAtLeast(2) * 1000L
      val cooldownElapsed = now - tracker.lastActionAtMs >= COOLDOWN_MS

      if (tracker.consecutiveTicks >= MIN_CONSECUTIVE_TICKS && elapsedMs >= requiredGraceMs && cooldownElapsed) {
        tracker.lastActionAtMs = now
        val reachedMb = totalPssMb.toInt()
        val action = runCatching { LimitAction.valueOf(rule.action) }.getOrDefault(LimitAction.AUTO_FORCE_STOP)

        if (action == LimitAction.NOTIFY_ONLY) {
          limitRepository.logEvent(
            packageName = pkg,
            appLabel = rule.appLabel,
            reachedRamMb = reachedMb,
            limitMb = rule.limitMb,
            actionTaken = "Alerta de límite",
            succeeded = true,
            detail = "Superó cuota durante ${rule.graceSeconds}s",
          )
          outcomes.add(
            EnforcementOutcome(
              packageName = pkg,
              appLabel = rule.appLabel,
              reachedRamMb = reachedMb,
              limitMb = rule.limitMb,
              killed = false,
              message = "${rule.appLabel} superó ${rule.limitMb} MB (${reachedMb} MB).",
            )
          )
        } else {
          val stopResult = shizukuManager.forceStopPackage(pkg)
          val ok = stopResult.isSuccess
          val detail =
            stopResult.exceptionOrNull()?.localizedMessage ?: "Cerrada tras ${tracker.consecutiveTicks} lecturas sobre cuota"
          limitRepository.logEvent(
            packageName = pkg,
            appLabel = rule.appLabel,
            reachedRamMb = reachedMb,
            limitMb = rule.limitMb,
            actionTaken = "Auto-cierre Shizuku",
            succeeded = ok,
            detail = detail,
          )
          outcomes.add(
            EnforcementOutcome(
              packageName = pkg,
              appLabel = rule.appLabel,
              reachedRamMb = reachedMb,
              limitMb = rule.limitMb,
              killed = ok,
              message =
                if (ok) "${rule.appLabel} cerrada (${reachedMb} MB / ${rule.limitMb} MB)."
                else "Error cerrando ${rule.appLabel}: $detail",
            )
          )
        }
        trackers.remove(pkg)
      }
    }

    return outcomes
  }

  companion object {
    private const val MIN_CONSECUTIVE_TICKS = 2
    private const val COOLDOWN_MS = 12_000L
  }
}
