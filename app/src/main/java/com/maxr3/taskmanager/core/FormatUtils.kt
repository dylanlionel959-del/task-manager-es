package com.maxr3.taskmanager.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
  fun formatRamMb(mb: Double): String {
    if (mb < 0.0) return "--"
    return if (mb >= 1024.0) {
      String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else if (mb >= 100.0) {
      String.format(Locale.US, "%.0f MB", mb)
    } else {
      String.format(Locale.US, "%.1f MB", mb)
    }
  }

  fun formatRamCompact(mb: Int): String {
    return if (mb >= 1024) {
      val gb = mb / 1024.0
      if (gb % 1.0 == 0.0) {
        "${gb.toInt()} GB"
      } else {
        String.format(Locale.US, "%.1f GB", gb)
      }
    } else {
      "$mb MB"
    }
  }

  fun formatQuotaLabel(usedMb: Double, limitMb: Int): String {
    return "${formatRamCompact(usedMb.toInt())} / ${formatRamCompact(limitMb)}"
  }

  fun formatPercent(pct: Double): String {
    return String.format(Locale.US, "%.1f%%", pct.coerceIn(0.0, 100.0))
  }

  fun formatTimestamp(ms: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(ms))
  }

  fun formatDateTime(ms: Long): String {
    val sdf = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(ms))
  }
}
