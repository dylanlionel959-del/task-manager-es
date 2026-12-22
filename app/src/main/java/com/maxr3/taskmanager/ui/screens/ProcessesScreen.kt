package com.maxr3.taskmanager.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.core.SortColumn
import com.maxr3.taskmanager.overlay.TinyAppIcon
import com.maxr3.taskmanager.ui.TaskUiState
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun ProcessesScreen(
  uiState: TaskUiState,
  getIcon: (String) -> Drawable?,
  onSearchChange: (String) -> Unit,
  onSortClick: (SortColumn) -> Unit,
  onSelectProcess: (ProcessInfo?) -> Unit,
  onEndTask: (ProcessInfo) -> Unit,
  onConfigureLimit: (ProcessInfo) -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val mem = uiState.telemetry.memory
  val filtered = remember(uiState.filteredProcesses) { uiState.filteredProcesses }
  val appsGroup = remember(filtered) { filtered.filter { it.isUserAppGroup } }
  val systemGroup = remember(filtered) { filtered.filter { !it.isUserAppGroup } }
  val selected = uiState.selectedProcess

  Column(modifier = Modifier.fillMaxSize()) {
    // Search & summary strip
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchChange,
        placeholder = {
          Text("Buscar app, paquete o PID…", style = MaterialTheme.typography.bodySmall)
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
        trailingIcon = {
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Limpiar búsqueda",
                modifier = Modifier.size(16.dp),
              )
            }
          }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = RoundedCornerShape(8.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
          ),
        modifier = Modifier.weight(1f).testTag("process_search_input"),
      )

      // Global RAM compact KPI pill
      Column(
        horizontalAlignment = Alignment.End,
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(palette.memoryFill)
            .border(1.dp, palette.memoryAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Text(
          text = FormatUtils.formatPercent(mem.usagePercent),
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 14.sp,
          color = palette.memoryAccent,
        )
        Text(
          text = "${FormatUtils.formatRamMb(mem.usedMb)} / ${FormatUtils.formatRamMb(mem.totalMb)}",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 9.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Windows 11 sortable table header
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SortableHeader(
        title = "Nombre",
        column = SortColumn.NAME,
        activeColumn = uiState.sortColumn,
        ascending = uiState.sortAscending,
        onClick = onSortClick,
        modifier = Modifier.weight(1.9f),
        alignment = Alignment.CenterStart,
      )
      SortableHeader(
        title = "Estado",
        column = SortColumn.STATE,
        activeColumn = uiState.sortColumn,
        ascending = uiState.sortAscending,
        onClick = onSortClick,
        modifier = Modifier.weight(1.0f),
        alignment = Alignment.Center,
      )
      SortableHeader(
        title = "Memoria",
        column = SortColumn.RAM,
        activeColumn = uiState.sortColumn,
        ascending = uiState.sortAscending,
        onClick = onSortClick,
        modifier = Modifier.weight(1.25f),
        alignment = Alignment.CenterEnd,
      )
      SortableHeader(
        title = "%",
        column = SortColumn.PERCENT,
        activeColumn = uiState.sortColumn,
        ascending = uiState.sortAscending,
        onClick = onSortClick,
        modifier = Modifier.weight(0.65f),
        alignment = Alignment.CenterEnd,
      )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

    // Process list grouped into Aplicaciones and Segundo plano / Sistema
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(bottom = 12.dp),
    ) {
      item(key = "header_apps") {
        GroupSectionHeader(
          title = "Aplicaciones (${appsGroup.size})",
          subtitle = "Apps y juegos de terceros",
        )
      }
      if (appsGroup.isEmpty()) {
        item(key = "empty_apps") {
          Text(
            text = "No se encontraron aplicaciones que coincidan con el filtro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        items(appsGroup, key = { it.key }) { proc ->
          ProcessTableRow(
            process = proc,
            icon = remember(proc.packageName) { getIcon(proc.packageName) },
            isSelected = selected?.key == proc.key,
            onClick = { onSelectProcess(if (selected?.key == proc.key) null else proc) },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
        }
      }

      if (systemGroup.isNotEmpty()) {
        item(key = "header_sys") {
          GroupSectionHeader(
            title = "Procesos en segundo plano / Sistema (${systemGroup.size})",
            subtitle = "Protegidos por política del sistema",
          )
        }
        items(systemGroup, key = { it.key }) { proc ->
          ProcessTableRow(
            process = proc,
            icon = remember(proc.packageName) { getIcon(proc.packageName) },
            isSelected = selected?.key == proc.key,
            onClick = { onSelectProcess(if (selected?.key == proc.key) null else proc) },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
        }
      }
    }

    // Contextual Windows 11 command bar when a process is selected
    AnimatedVisibility(visible = selected != null) {
      selected?.let { proc ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          tonalElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = proc.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (proc.protection.isProtected) {
                    Spacer(Modifier.width(6.dp))
                    ProtectedPill()
                  }
                }
                Text(
                  text =
                    if (proc.protection.isProtected) proc.protection.reason
                    else "${proc.packageName} · PID ${if (proc.pid > 0) proc.pid else "—"}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              OutlinedButton(
                onClick = { onConfigureLimit(proc) },
                enabled = !proc.protection.isProtected,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.testTag("set_limit_action_button"),
              ) {
                Icon(
                  imageVector =
                    if (proc.protection.isProtected) Icons.Rounded.Lock else Icons.Rounded.Speed,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Límite", maxLines = 1)
              }

              Button(
                onClick = { onEndTask(proc) },
                enabled = !proc.protection.isProtected,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = palette.statusCritical,
                    contentColor = Color.White,
                  ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("end_task_button"),
              ) {
                Icon(
                  imageVector =
                    if (proc.protection.isProtected) Icons.Rounded.Lock else Icons.Rounded.StopCircle,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Finalizar tarea", maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GroupSectionHeader(title: String, subtitle: String) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun SortableHeader(
  title: String,
  column: SortColumn,
  activeColumn: SortColumn,
  ascending: Boolean,
  onClick: (SortColumn) -> Unit,
  modifier: Modifier = Modifier,
  alignment: Alignment = Alignment.CenterStart,
) {
  val isActive = column == activeColumn
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clickable { onClick(column) }
        .padding(horizontal = 4.dp, vertical = 10.dp),
    contentAlignment = alignment,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        color =
          if (isActive) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      if (isActive) {
        Spacer(Modifier.width(2.dp))
        Icon(
          imageVector =
            if (ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(12.dp),
        )
      }
    }
  }
}

@Composable
private fun ProcessTableRow(
  process: ProcessInfo,
  icon: Drawable?,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val rule = process.activeRule
  val quotaRatio =
    if (rule != null && rule.enabled && process.hasLiveRamMetric && rule.limitMb > 0) {
      (process.pssMb / rule.limitMb).toFloat()
    } else {
      0f
    }

  val heatBg =
    when {
      quotaRatio >= 1f -> palette.heatCritical
      quotaRatio >= 0.8f -> palette.heatMed
      process.ramPercent >= 15.0 -> palette.heatCritical
      process.ramPercent >= 9.0 -> palette.heatHigh
      process.ramPercent >= 5.0 -> palette.heatMed
      process.ramPercent >= 2.0 -> palette.heatLow
      else -> Color.Transparent
    }

  val rowBg =
    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    else MaterialTheme.colorScheme.background

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(rowBg)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Name / Package cell
    Row(
      modifier = Modifier.weight(1.9f).padding(vertical = 8.dp, horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TinyAppIcon(drawable = icon, modifier = Modifier.size(24.dp))
      Spacer(Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = process.appLabel,
          style = MaterialTheme.typography.bodyMedium,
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
              modifier = Modifier.size(11.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(
              text = "Protegido",
              style = MaterialTheme.typography.labelSmall,
              color = palette.protectedBadgeFg,
              fontSize = 9.sp,
            )
          } else {
            Text(
              text = process.packageName,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 9.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // State cell
    Box(
      modifier = Modifier.weight(1.0f).padding(horizontal = 2.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = process.stateLabel,
        style = MaterialTheme.typography.labelSmall,
        color =
          if (process.isRunning) palette.statusConnected
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Memory heatmap cell with quota badge
    Column(
      modifier =
        Modifier.weight(1.25f)
          .clip(RoundedCornerShape(4.dp))
          .background(heatBg)
          .padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.End,
    ) {
      val ramDisplay =
        when {
          !process.hasLiveRamMetric -> "—"
          rule != null && rule.enabled -> FormatUtils.formatQuotaLabel(process.pssMb, rule.limitMb)
          else -> FormatUtils.formatRamMb(process.pssMb)
        }
      Text(
        text = ramDisplay,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color =
          when {
            quotaRatio >= 1f -> palette.statusCritical
            quotaRatio >= 0.8f -> palette.statusWarning
            else -> MaterialTheme.colorScheme.onSurface
          },
        maxLines = 1,
      )
      if (rule != null && rule.enabled) {
        Spacer(Modifier.height(2.dp))
        LinearProgressIndicator(
          progress = { quotaRatio.coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
          color =
            when {
              quotaRatio >= 1f -> palette.statusCritical
              quotaRatio >= 0.8f -> palette.statusWarning
              else -> palette.memoryAccent
            },
          trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
        if (process.graceCountdownSec != null) {
          Text(
            text = "Cierre ${process.graceCountdownSec}s",
            fontSize = 9.sp,
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.statusCritical,
          )
        }
      }
    }

    // % RAM cell
    Box(
      modifier = Modifier.weight(0.65f).padding(end = 4.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text =
          if (process.hasLiveRamMetric) FormatUtils.formatPercent(process.ramPercent) else "—",
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ProtectedPill() {
  val palette = TaskManagerTheme.palette
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(4.dp))
        .background(palette.protectedBadgeBg)
        .padding(horizontal = 5.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Lock,
      contentDescription = null,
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
  }
}
