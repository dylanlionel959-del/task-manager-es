package com.maxr3.taskmanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.ui.TaskUiState
import com.maxr3.taskmanager.ui.components.ProcessDetailDialog
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun DetailsScreen(
  uiState: TaskUiState,
  onEndTask: (ProcessInfo) -> Unit,
  onConfigureLimit: (ProcessInfo) -> Unit,
  onAddToWhitelist: (String, String) -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val hScroll = rememberScrollState()
  val processes =
    remember(uiState.telemetry.processes) {
      uiState.telemetry.processes.sortedByDescending { if (it.hasLiveRamMetric) it.pssMb else -1.0 }
    }
  var inspected by remember { mutableStateOf<ProcessInfo?>(null) }

  Column(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      Text(
        text = "Detalles técnicos · Toca una fila para inspeccionar (${processes.size} procesos)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Box(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
      Column(modifier = Modifier.width(680.dp)) {
        // Technical table header
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 10.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DetailHeaderCell("Proceso", Modifier.width(200.dp), TextAlign.Start)
          DetailHeaderCell("PID", Modifier.width(64.dp), TextAlign.End)
          DetailHeaderCell("UID", Modifier.width(64.dp), TextAlign.End)
          DetailHeaderCell("Origen", Modifier.width(96.dp), TextAlign.Center)
          DetailHeaderCell("PSS", Modifier.width(82.dp), TextAlign.End)
          DetailHeaderCell("RSS", Modifier.width(82.dp), TextAlign.End)
          DetailHeaderCell("Privada", Modifier.width(82.dp), TextAlign.End)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
          items(processes, key = { it.key }) { proc ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { inspected = proc }
                  .padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.width(200.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (proc.protection.isProtected) {
                  Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Protegido",
                    tint = palette.protectedBadgeFg,
                    modifier = Modifier.size(13.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                }
                Text(
                  text = proc.processName,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = if (proc.pid > 0) proc.pid.toString() else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(64.dp),
              )
              Text(
                text = proc.uid.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(64.dp),
              )
              Text(
                text = if (proc.protection.isSystemApp || proc.protection.isCriticalPackage) "Sistema" else "Terceros",
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                color =
                  if (proc.protection.isProtected) palette.protectedBadgeFg
                  else palette.statusConnected,
                modifier = Modifier.width(96.dp),
              )
              Text(
                text = if (proc.hasLiveRamMetric) FormatUtils.formatRamMb(proc.pssMb) else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(82.dp),
              )
              Text(
                text = if (proc.hasLiveRamMetric) FormatUtils.formatRamMb(proc.rssMb) else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(82.dp),
              )
              Text(
                text = if (proc.hasLiveRamMetric) FormatUtils.formatRamMb(proc.privateDirtyMb) else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(82.dp),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
          }
        }
      }
    }
  }

  inspected?.let { proc ->
    ProcessDetailDialog(
      process = proc,
      onDismiss = { inspected = null },
      onEndTask = {
        inspected = null
        onEndTask(proc)
      },
      onConfigureLimit = {
        inspected = null
        onConfigureLimit(proc)
      },
      onProtectApp = {
        inspected = null
        onAddToWhitelist(proc.packageName, proc.appLabel)
      },
    )
  }
}

@Composable
private fun DetailHeaderCell(text: String, modifier: Modifier, align: TextAlign) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = align,
    modifier = modifier,
  )
}
