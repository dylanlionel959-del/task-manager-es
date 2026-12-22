package com.maxr3.taskmanager.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.core.TelemetrySnapshot
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.ShizukuTaskManagerTheme
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun FloatingRamBubble(
  usagePercent: Double,
  opacity: Float,
  onTap: () -> Unit,
  onDragDelta: (dx: Float, dy: Float) -> Unit,
  onDragEnd: () -> Unit,
  darkTheme: Boolean,
) {
  ShizukuTaskManagerTheme(darkTheme = darkTheme) {
    val palette = TaskManagerTheme.palette
    val ringColor =
      when {
        usagePercent >= 85.0 -> palette.statusCritical
        usagePercent >= 70.0 -> palette.statusWarning
        else -> palette.memoryAccent
      }

    Box(
      modifier =
        Modifier.size(56.dp)
          .alpha(opacity.coerceIn(0.35f, 1.0f))
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
          .border(2.dp, ringColor, CircleShape)
          .pointerInput(Unit) {
            detectDragGestures(
              onDragEnd = { onDragEnd() },
              onDragCancel = { onDragEnd() },
            ) { change, dragAmount ->
              change.consume()
              onDragDelta(dragAmount.x, dragAmount.y)
            }
          }
          .clickable(onClick = onTap),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
          imageVector = Icons.Rounded.Memory,
          contentDescription = "Abrir ventana flotante de RAM",
          tint = ringColor,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "${usagePercent.toInt()}%",
          color = MaterialTheme.colorScheme.onSurface,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          lineHeight = 12.sp,
        )
      }
    }
  }
}

@Composable
fun FloatingMiniTaskManagerWindow(
  telemetry: TelemetrySnapshot,
  positionLocked: Boolean,
  darkTheme: Boolean,
  getIcon: (String) -> Drawable?,
  onDragDelta: (dx: Float, dy: Float) -> Unit,
  onToggleLock: () -> Unit,
  onOpenFullApp: () -> Unit,
  onMinimize: () -> Unit,
  onCloseService: () -> Unit,
  onKillProcess: (ProcessInfo) -> Unit,
) {
  ShizukuTaskManagerTheme(darkTheme = darkTheme) {
    val palette = TaskManagerTheme.palette
    val mem = telemetry.memory
    val accent =
      when {
        mem.usagePercent >= 85.0 -> palette.statusCritical
        mem.usagePercent >= 70.0 -> palette.statusWarning
        else -> palette.memoryAccent
      }

    val topProcesses =
      remember(telemetry.processes) {
        telemetry.processes
          .sortedByDescending { if (it.hasLiveRamMetric) it.pssMb else -1.0 }
          .take(40)
      }

    Surface(
      modifier =
        Modifier.fillMaxSize()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
      tonalElevation = 6.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Draggable mini title bar styled like Windows 11 Task Manager
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .pointerInput(positionLocked) {
                if (!positionLocked) {
                  detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                  }
                }
              }
              .padding(start = 10.dp, end = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Memory,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "Task Manager",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onToggleLock) {
            Icon(
              imageVector = if (positionLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
              contentDescription = if (positionLocked) "Desbloquear posición" else "Bloquear posición",
              tint = if (positionLocked) palette.statusWarning else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
          IconButton(onClick = onOpenFullApp) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = "Abrir app completa",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
          IconButton(onClick = onMinimize) {
            Icon(
              imageVector = Icons.Rounded.Minimize,
              contentDescription = "Minimizar a burbuja",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
          IconButton(onClick = onCloseService) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Cerrar ventana flotante",
              tint = palette.statusCritical,
              modifier = Modifier.size(16.dp),
            )
          }
        }

        // Global RAM readout + sparkline
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
          ) {
            Text(
              text =
                "RAM ${FormatUtils.formatRamMb(mem.usedMb)} / ${FormatUtils.formatRamMb(mem.totalMb)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              fontFamily = JetBrainsMonoFontFamily,
            )
            Text(
              text = FormatUtils.formatPercent(mem.usagePercent),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = accent,
              fontFamily = JetBrainsMonoFontFamily,
            )
          }
          Spacer(Modifier.height(4.dp))
          LinearProgressIndicator(
            progress = { (mem.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = accent,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
          )
          Spacer(Modifier.height(5.dp))
          MiniSparkline(
            points = telemetry.ramHistory,
            lineColor = accent,
            fillColor = accent.copy(alpha = 0.22f),
            gridColor = palette.gridLine,
            modifier = Modifier.fillMaxWidth().height(28.dp),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        // Column header
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
              .padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Proceso",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "RAM / Cuota",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(42.dp))
        }

        // Scrollable live per-process RAM list
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
          items(topProcesses, key = { it.key }) { proc ->
            MiniProcessRow(
              process = proc,
              icon = remember(proc.packageName) { getIcon(proc.packageName) },
              onKill = { onKillProcess(proc) },
            )
            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              thickness = 0.5.dp,
            )
          }
        }

        if (telemetry.isFallbackMode) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(palette.statusWarning.copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Text(
              text = "Modo seguro sin Shizuku: solo RAM global y propia app.",
              style = MaterialTheme.typography.labelSmall,
              color = palette.statusWarning,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MiniProcessRow(
  process: ProcessInfo,
  icon: Drawable?,
  onKill: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val rule = process.activeRule
  val quotaRatio =
    if (rule != null && rule.enabled && process.hasLiveRamMetric && rule.limitMb > 0) {
      (process.pssMb / rule.limitMb).toFloat()
    } else {
      0f
    }

  val metricColor =
    when {
      quotaRatio >= 1f -> palette.statusCritical
      quotaRatio >= 0.8f -> palette.statusWarning
      process.ramPercent >= 12.0 -> palette.statusWarning
      else -> MaterialTheme.colorScheme.onSurface
    }

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(
          when {
            quotaRatio >= 1f -> palette.heatCritical
            quotaRatio >= 0.8f -> palette.heatMed
            process.ramPercent >= 15.0 -> palette.heatHigh
            process.ramPercent >= 8.0 -> palette.heatLow
            else -> Color.Transparent
          }
        )
        .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TinyAppIcon(drawable = icon, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(6.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = process.appLabel,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (process.protection.isProtected) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = "Protegido",
            tint = palette.protectedBadgeFg,
            modifier = Modifier.size(10.dp),
          )
          Spacer(Modifier.width(3.dp))
          Text(
            text = "Protegido",
            style = MaterialTheme.typography.labelSmall,
            color = palette.protectedBadgeFg,
            fontSize = 9.sp,
          )
        } else if (process.hasLiveRamMetric) {
          Text(
            text = FormatUtils.formatPercent(process.ramPercent),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 9.sp,
          )
        } else {
          Text(
            text = "Sin Shizuku",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 9.sp,
          )
        }
      }
    }

    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 2.dp)) {
      val mainText =
        when {
          !process.hasLiveRamMetric -> "--"
          rule != null && rule.enabled -> FormatUtils.formatQuotaLabel(process.pssMb, rule.limitMb)
          else -> FormatUtils.formatRamMb(process.pssMb)
        }
      Text(
        text = mainText,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = metricColor,
        maxLines = 1,
      )
      if (process.graceCountdownSec != null) {
        Text(
          text = "Cierre en ${process.graceCountdownSec}s",
          fontSize = 9.sp,
          color = palette.statusCritical,
          fontFamily = JetBrainsMonoFontFamily,
        )
      }
    }

    IconButton(
      onClick = onKill,
      enabled = !process.protection.isProtected,
    ) {
      Icon(
        imageVector =
          if (process.protection.isProtected) Icons.Rounded.Lock else Icons.Rounded.StopCircle,
        contentDescription =
          if (process.protection.isProtected) "Proceso protegido" else "Finalizar ${process.appLabel}",
        tint =
          if (process.protection.isProtected) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
          else palette.statusCritical,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun MiniSparkline(
  points: List<Float>,
  lineColor: Color,
  fillColor: Color,
  gridColor: Color,
  modifier: Modifier = Modifier,
) {
  ComposeCanvas(
    modifier =
      modifier
        .clip(RoundedCornerShape(4.dp))
        .background(gridColor.copy(alpha = 0.22f))
        .border(0.5.dp, gridColor, RoundedCornerShape(4.dp))
  ) {
    val w = size.width
    val h = size.height
    drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 0.8f)

    if (points.size < 2) return@ComposeCanvas
    val path = Path()
    val fillPath = Path()
    val stepX = w / (points.size - 1).coerceAtLeast(1)

    points.forEachIndexed { idx, value ->
      val x = idx * stepX
      val y = h - (value.coerceIn(0f, 100f) / 100f) * h
      if (idx == 0) {
        path.moveTo(x, y)
        fillPath.moveTo(x, h)
        fillPath.lineTo(x, y)
      } else {
        path.lineTo(x, y)
        fillPath.lineTo(x, y)
      }
    }
    fillPath.lineTo(w, h)
    fillPath.close()

    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(listOf(fillColor, Color.Transparent)),
    )
    drawPath(path = path, color = lineColor, style = Stroke(width = 2f))
  }
}

@Composable
fun TinyAppIcon(drawable: Drawable?, modifier: Modifier = Modifier) {
  val bitmap =
    remember(drawable) {
      drawable?.let {
        runCatching {
            val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            it.setBounds(0, 0, canvas.width, canvas.height)
            it.draw(canvas)
            bmp.asImageBitmap()
          }
          .getOrNull()
      }
    }
  if (bitmap != null) {
    Image(
      bitmap = bitmap,
      contentDescription = null,
      modifier = modifier.clip(RoundedCornerShape(4.dp)),
    )
  } else {
    Box(
      modifier =
        modifier
          .clip(RoundedCornerShape(4.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Memory,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(12.dp),
      )
    }
  }
}
