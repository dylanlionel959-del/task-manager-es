package com.maxr3.taskmanager.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.ui.TaskUiState
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun PerformanceScreen(uiState: TaskUiState) {
  val palette = TaskManagerTheme.palette
  val mem = uiState.telemetry.memory
  val scrollState = rememberScrollState()

  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(scrollState)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Primary Windows 11 Memory graph card
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Memory,
              contentDescription = null,
              tint = palette.memoryAccent,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Memoria RAM",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text = "${FormatUtils.formatRamMb(mem.totalMb)} total",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Text(
            text = FormatUtils.formatPercent(mem.usagePercent),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = palette.memoryAccent,
          )
          Text(
            text = if (mem.fromShizuku) "Fuente: Shizuku /proc/meminfo" else "Fuente: ActivityManager",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(Modifier.height(10.dp))
        LiveAreaChart(
          points = uiState.telemetry.ramHistory,
          lineColor = palette.memoryAccent,
          fillColor = palette.memoryFill,
          gridColor = palette.gridLine,
          modifier = Modifier.fillMaxWidth().height(150.dp),
        )

        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricKpiBox(
            label = "En uso",
            value = FormatUtils.formatRamMb(mem.usedMb),
            accent = palette.memoryAccent,
            modifier = Modifier.weight(1f),
          )
          MetricKpiBox(
            label = "Disponible",
            value = FormatUtils.formatRamMb(mem.availableMb),
            accent = palette.statusConnected,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricKpiBox(
            label = "En caché",
            value = if (mem.fromShizuku) FormatUtils.formatRamMb(mem.cachedMb) else "Req. Shizuku",
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          MetricKpiBox(
            label = "Swap / ZRAM",
            value =
              if (mem.fromShizuku && mem.swapTotalMb > 0)
                "${FormatUtils.formatRamMb(mem.swapUsedMb)} / ${FormatUtils.formatRamMb(mem.swapTotalMb)}"
              else if (mem.fromShizuku) "Sin swap"
              else "Req. Shizuku",
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // CPU & Battery secondary row
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.DeveloperBoard,
              contentDescription = null,
              tint = palette.cpuAccent,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "CPU",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text =
              if (mem.cpuPercent != null) FormatUtils.formatPercent(mem.cpuPercent)
              else "Requiere Shizuku",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleSmall,
            color = if (mem.cpuPercent != null) palette.cpuAccent else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(8.dp))
        LiveAreaChart(
          points = uiState.telemetry.cpuHistory,
          lineColor = palette.cpuAccent,
          fillColor = palette.cpuFill,
          gridColor = palette.gridLine,
          modifier = Modifier.fillMaxWidth().height(92.dp),
          emptyHint = if (uiState.telemetry.isFallbackMode) "Conecta Shizuku para leer /proc/stat" else "Calculando…",
        )
      }
    }

    // Battery & device status card
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.BatteryChargingFull,
            contentDescription = null,
            tint = palette.statusConnected,
            modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.width(8.dp))
          Column {
            Text(
              text = "Batería y Térmica",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = if (mem.lowMemory) "Alerta: presión alta de memoria" else "Estado normal del sistema",
              style = MaterialTheme.typography.bodySmall,
              color = if (mem.lowMemory) palette.statusCritical else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = if (mem.batteryPercent >= 0) "${mem.batteryPercent}%" else "—",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            color = palette.statusConnected,
          )
          Text(
            text = if (mem.batteryTempC > 0f) "${mem.batteryTempC}°C" else "—",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            color =
              if (mem.batteryTempC >= 42f) palette.statusWarning
              else MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
private fun MetricKpiBox(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(2.dp))
    Text(
      text = value,
      fontFamily = JetBrainsMonoFontFamily,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
      color = accent,
    )
  }
}

@Composable
fun LiveAreaChart(
  points: List<Float>,
  lineColor: Color,
  fillColor: Color,
  gridColor: Color,
  modifier: Modifier = Modifier,
  emptyHint: String = "Recopilando muestras…",
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(6.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .border(1.dp, lineColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Classic Windows Task Manager 10x4 grid
      for (i in 1..3) {
        val y = h * (i / 4f)
        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
      }
      for (i in 1..9) {
        val x = w * (i / 10f)
        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
      }

      if (points.size < 2) return@Canvas
      val linePath = Path()
      val areaPath = Path()
      val stepX = w / (points.size - 1).coerceAtLeast(1)

      points.forEachIndexed { idx, v ->
        val x = idx * stepX
        val y = h - (v.coerceIn(0f, 100f) / 100f) * h
        if (idx == 0) {
          linePath.moveTo(x, y)
          areaPath.moveTo(x, h)
          areaPath.lineTo(x, y)
        } else {
          linePath.lineTo(x, y)
          areaPath.lineTo(x, y)
        }
      }
      areaPath.lineTo(w, h)
      areaPath.close()

      drawPath(
        path = areaPath,
        brush = Brush.verticalGradient(listOf(fillColor, fillColor.copy(alpha = 0.05f))),
      )
      drawPath(path = linePath, color = lineColor, style = Stroke(width = 2.6f))
    }

    if (points.size < 2) {
      Text(
        text = emptyHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
