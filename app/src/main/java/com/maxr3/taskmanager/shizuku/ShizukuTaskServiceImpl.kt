package com.maxr3.taskmanager.shizuku

import com.maxr3.taskmanager.IShizukuTaskService
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Runs inside the privileged Shizuku UserService process (shell UID 2000 or root UID 0).
 * Uses ProcessBuilder argument arrays exclusively to avoid shell injection.
 */
class ShizukuTaskServiceImpl : IShizukuTaskService.Stub() {

  override fun destroy() {
    exitProcess(0)
  }

  override fun readProcMemInfo(): String {
    return runCatching { File("/proc/meminfo").readText() }.getOrDefault("")
  }

  override fun readProcStat(): String {
    return runCatching {
        val sb = StringBuilder()
        File("/proc/stat").bufferedReader().use { reader ->
          for (i in 0 until 12) {
            val line = reader.readLine() ?: break
            if (line.startsWith("cpu")) sb.appendLine(line)
          }
        }
        sb.toString()
      }
      .getOrDefault("")
  }

  override fun dumpProcesses(): String {
    return execCommand(arrayOf("ps", "-A", "-o", "PID,UID,RSS,STAT,NAME"))
      .ifBlank { execCommand(arrayOf("ps", "-eo", "PID,UID,RSS,STAT,NAME")) }
  }

  override fun dumpMemInfoSummary(): String {
    return execCommand(arrayOf("dumpsys", "meminfo", "--local"))
  }

  override fun dumpProcessMemInfo(packageName: String): String {
    if (!SAFE_PACKAGE_REGEX.matches(packageName)) return ""
    return execCommand(arrayOf("dumpsys", "meminfo", packageName))
  }

  override fun forceStopPackage(packageName: String): Int {
    if (!SAFE_PACKAGE_REGEX.matches(packageName)) return -1
    return try {
      val process = ProcessBuilder("am", "force-stop", packageName).redirectErrorStream(true).start()
      process.inputStream.bufferedReader().use { it.readText() }
      process.waitFor()
    } catch (_: Throwable) {
      -2
    }
  }

  override fun killPid(pid: Int): Int {
    if (pid <= 1) return -1
    return try {
      val process = ProcessBuilder("kill", "-9", pid.toString()).redirectErrorStream(true).start()
      process.inputStream.bufferedReader().use { it.readText() }
      process.waitFor()
    } catch (_: Throwable) {
      -2
    }
  }

  private fun execCommand(args: Array<String>): String {
    return try {
      val process = ProcessBuilder(*args).redirectErrorStream(true).start()
      val output = StringBuilder()
      BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
        var line: String?
        while (reader.readLine().also { line = it } != null) {
          output.appendLine(line)
        }
      }
      process.waitFor()
      output.toString()
    } catch (_: Throwable) {
      ""
    }
  }

  companion object {
    private val SAFE_PACKAGE_REGEX = Regex("^[a-zA-Z0-9._:]+$")
  }
}
