package com.maxr3.taskmanager.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RamLimitRepository(private val database: TaskDatabase) {
  private val limitDao = database.ramLimitDao()
  private val eventDao = database.limitEventDao()
  private val whitelistDao = database.whitelistDao()

  val rules: Flow<List<RamLimitEntity>> = limitDao.observeAll()
  val rulesByPackage: Flow<Map<String, RamLimitEntity>> =
    rules.map { list -> list.associateBy { it.packageName } }

  val events: Flow<List<LimitEventEntity>> = eventDao.observeRecent()

  val whitelist: Flow<List<WhitelistEntity>> = whitelistDao.observeAll()
  val whitelistPackages: Flow<Set<String>> =
    whitelist.map { list -> list.mapTo(mutableSetOf()) { it.packageName } }

  suspend fun saveRule(
    packageName: String,
    appLabel: String,
    limitMb: Int,
    enabled: Boolean = true,
    graceSeconds: Int = 5,
    action: LimitAction = LimitAction.AUTO_FORCE_STOP,
  ) {
    limitDao.upsert(
      RamLimitEntity(
        packageName = packageName,
        appLabel = appLabel,
        limitMb = limitMb.coerceIn(64, 32768),
        enabled = enabled,
        graceSeconds = graceSeconds.coerceIn(2, 60),
        action = action.name,
      )
    )
  }

  suspend fun setRuleEnabled(packageName: String, enabled: Boolean) {
    limitDao.setEnabled(packageName, enabled)
  }

  suspend fun deleteRule(packageName: String) {
    limitDao.delete(packageName)
  }

  suspend fun logEvent(
    packageName: String,
    appLabel: String,
    reachedRamMb: Int,
    limitMb: Int,
    actionTaken: String,
    succeeded: Boolean,
    detail: String = "",
  ) {
    eventDao.insert(
      LimitEventEntity(
        packageName = packageName,
        appLabel = appLabel,
        reachedRamMb = reachedRamMb,
        limitMb = limitMb,
        actionTaken = actionTaken,
        succeeded = succeeded,
        detail = detail,
      )
    )
  }

  suspend fun clearEvents() {
    eventDao.clearAll()
  }

  suspend fun addToWhitelist(packageName: String, appLabel: String) {
    whitelistDao.upsert(WhitelistEntity(packageName = packageName, appLabel = appLabel))
  }

  suspend fun removeFromWhitelist(packageName: String) {
    whitelistDao.delete(packageName)
  }
}
