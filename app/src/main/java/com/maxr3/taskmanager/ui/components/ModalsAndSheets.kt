package com.maxr3.taskmanager.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxr3.taskmanager.core.FormatUtils
import com.maxr3.taskmanager.core.InstalledAppSummary
import com.maxr3.taskmanager.core.ProcessInfo
import com.maxr3.taskmanager.data.LimitAction
import com.maxr3.taskmanager.data.LimitEventEntity
import com.maxr3.taskmanager.data.RamLimitEntity
import com.maxr3.taskmanager.data.WhitelistEntity
import com.maxr3.taskmanager.overlay.TinyAppIcon
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun EndTaskConfirmationDialog(
  process: ProcessInfo,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("¿Finalizar tarea?") },
    text = {
      Column {
        Text(
          text = "Se detendrá por completo ${process.appLabel} (${process.packageName}) mediante Shizuku.",
          style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = "Cualquier progreso no guardado podría perderse.",
          style = MaterialTheme.typography.bodySmall,
          color = palette.statusWarning,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = palette.statusCritical,
            contentColor = Color.White,
          ),
      ) {
        Text("Finalizar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RamLimitEditorDialog(
  target: InstalledAppSummary,
  existingRule: RamLimitEntity?,
  onSave: (limitMb: Int, enabled: Boolean, graceSeconds: Int, action: LimitAction) -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  val presets = listOf(300, 512, 1024, 2048, 4096)
  var customMbText by remember(existingRule) {
    mutableStateOf((existingRule?.limitMb ?: 1024).toString())
  }
  var enabled by remember(existingRule) { mutableStateOf(existingRule?.enabled ?: true) }
  var graceSeconds by remember(existingRule) {
    mutableFloatStateOf((existingRule?.graceSeconds ?: 5).toFloat())
  }
  var autoKill by remember(existingRule) {
    mutableStateOf(
      existingRule?.action != LimitAction.NOTIFY_ONLY.name
    )
  }

  val parsedMb = customMbText.toIntOrNull()?.coerceIn(64, 32768)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text("Cuota de RAM", style = MaterialTheme.typography.titleLarge)
        Text(
          text = "${target.appLabel} · ${target.packageName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (target.currentRamMb != null) {
          Text(
            text = "Uso actual: ${FormatUtils.formatRamMb(target.currentRamMb)}",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            color = TaskManagerTheme.palette.memoryAccent,
          )
        }

        Text("Presets rápidos", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          presets.forEach { mb ->
            FilterChip(
              selected = parsedMb == mb,
              onClick = { customMbText = mb.toString() },
              label = { Text(FormatUtils.formatRamCompact(mb), fontFamily = JetBrainsMonoFontFamily) },
            )
          }
        }

        OutlinedTextField(
          value = customMbText,
          onValueChange = { input ->
            customMbText = input.filter { it.isDigit() }.take(5)
          },
          label = { Text("Límite personalizado (MB)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Regla activa", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Auto-cerrar vía Shizuku", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = if (autoKill) "Ejecuta force-stop al exceder" else "Solo registrar alerta",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = autoKill, onCheckedChange = { autoKill = it })
        }

        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Ventana de gracia", style = MaterialTheme.typography.bodyMedium)
            Text(
              "${graceSeconds.toInt()} s",
              fontFamily = JetBrainsMonoFontFamily,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = graceSeconds,
            onValueChange = { graceSeconds = it },
            valueRange = 2f..30f,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val mb = parsedMb ?: 1024
          onSave(
            mb,
            enabled,
            graceSeconds.toInt(),
            if (autoKill) LimitAction.AUTO_FORCE_STOP else LimitAction.NOTIFY_ONLY,
          )
        },
        enabled = parsedMb != null,
      ) {
        Text("Guardar")
      }
    },
    dismissButton = {
      Row {
        if (existingRule != null) {
          TextButton(onClick = onDelete) {
            Text("Eliminar", color = TaskManagerTheme.palette.statusCritical)
          }
        }
        TextButton(onClick = onDismiss) { Text("Cancelar") }
      }
    },
  )
}

@Composable
fun RamLimitsManagerDialog(
  apps: List<InstalledAppSummary>,
  rules: List<RamLimitEntity>,
  getIcon: (String) -> Drawable?,
  onEditApp: (InstalledAppSummary) -> Unit,
  onToggleRule: (String, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val ruleByPkg = remember(rules) { rules.associateBy { it.packageName } }
  val palette = TaskManagerTheme.palette

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text("Límites de RAM por app/juego")
        Text(
          text = "Solo apps de terceros. Los procesos del sistema están protegidos.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
        if (apps.isEmpty()) {
          item {
            Text(
              text = "No se detectaron aplicaciones de terceros disponibles.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(apps, key = { it.packageName }) { app ->
            val rule = ruleByPkg[app.packageName]
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable(enabled = !app.protection.isProtected) { onEditApp(app) }
                  .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TinyAppIcon(drawable = remember(app.packageName) { getIcon(app.packageName) }, modifier = Modifier.size(28.dp))
              Spacer(Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = app.appLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    when {
                      app.protection.isProtected -> "Protegida (${app.protection.reason})"
                      rule != null ->
                        "Límite: ${FormatUtils.formatRamCompact(rule.limitMb)} · Gracia ${rule.graceSeconds}s"
                      app.currentRamMb != null ->
                        "Actual: ${FormatUtils.formatRamMb(app.currentRamMb)}"
                      else -> "Sin cuota asignada"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    when {
                      app.protection.isProtected -> palette.protectedBadgeFg
                      rule != null && rule.enabled -> palette.memoryAccent
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (app.protection.isProtected) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = "Protegido",
                  tint = palette.protectedBadgeFg,
                  modifier = Modifier.size(18.dp),
                )
              } else if (rule != null) {
                Switch(
                  checked = rule.enabled,
                  onCheckedChange = { onToggleRule(app.packageName, it) },
                )
              } else {
                TextButton(onClick = { onEditApp(app) }) { Text("Asignar") }
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Listo") }
    },
  )
}

@Composable
fun EventHistoryDialog(
  events: List<LimitEventEntity>,
  onClear: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Historial de eventos") },
    text = {
      LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
        if (events.isEmpty()) {
          item {
            Text(
              text = "Aún no hay eventos de cierre o alertas registrados.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(events, key = { it.id }) { ev ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = ev.appLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = FormatUtils.formatDateTime(ev.timestampMs),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text =
                  if (ev.limitMb > 0)
                    "${ev.actionTaken} · ${ev.reachedRamMb} MB / ${ev.limitMb} MB"
                  else "${ev.actionTaken} · ${ev.reachedRamMb} MB",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (ev.succeeded) palette.statusConnected else palette.statusCritical,
              )
              if (ev.detail.isNotBlank()) {
                Text(
                  text = ev.detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    },
    dismissButton = {
      if (events.isNotEmpty()) {
        TextButton(onClick = onClear) {
          Text("Limpiar", color = palette.statusCritical)
        }
      }
    },
  )
}

@Composable
fun WhitelistManagerDialog(
  whitelist: List<WhitelistEntity>,
  thirdPartyApps: List<InstalledAppSummary>,
  onAdd: (String, String) -> Unit,
  onRemove: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val wlSet = remember(whitelist) { whitelist.mapTo(mutableSetOf()) { it.packageName } }
  val candidates = remember(thirdPartyApps, wlSet) { thirdPartyApps.filter { it.packageName !in wlSet } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Lista blanca de protección") },
    text = {
      LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
        item {
          Text(
            text = "Apps protegidas por ti (${whitelist.size})",
            style = MaterialTheme.typography.labelMedium,
            color = palette.protectedBadgeFg,
          )
          Spacer(Modifier.height(4.dp))
        }
        if (whitelist.isEmpty()) {
          item {
            Text(
              text = "Ninguna app añadida manualmente.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(whitelist, key = { it.packageName }) { entry ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = palette.protectedBadgeFg,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = entry.appLabel,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { onRemove(entry.packageName) }) {
                Icon(
                  imageVector = Icons.Rounded.Delete,
                  contentDescription = "Quitar de lista blanca",
                  tint = palette.statusCritical,
                )
              }
            }
          }
        }

        item {
          Spacer(Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Añadir app de terceros",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        items(candidates, key = { it.packageName }) { app ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = app.appLabel,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = { onAdd(app.packageName, app.appLabel) }) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Proteger ${app.appLabel}",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Listo") }
    },
  )
}

@Composable
fun ProcessDetailDialog(
  process: ProcessInfo,
  onDismiss: () -> Unit,
  onEndTask: () -> Unit,
  onConfigureLimit: () -> Unit,
  onProtectApp: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text(process.appLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          text = process.packageName,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DetailKvRow("PID / UID", "${if (process.pid > 0) process.pid else "—"} / ${process.uid}")
        DetailKvRow("Estado", process.stateLabel)
        DetailKvRow(
          "Origen",
          if (process.protection.isSystemApp || process.protection.isCriticalPackage) "Sistema" else "Terceros",
        )
        DetailKvRow(
          "Memoria PSS",
          if (process.hasLiveRamMetric) FormatUtils.formatRamMb(process.pssMb) else "Requiere Shizuku",
        )
        DetailKvRow(
          "Memoria RSS",
          if (process.hasLiveRamMetric) FormatUtils.formatRamMb(process.rssMb) else "—",
        )
        DetailKvRow(
          "Privada (est.)",
          if (process.hasLiveRamMetric) FormatUtils.formatRamMb(process.privateDirtyMb) else "—",
        )
        DetailKvRow("Protección", process.protection.reason)

        if (!process.protection.isProtected) {
          Spacer(Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onConfigureLimit, modifier = Modifier.weight(1f)) {
              Text("Límite RAM", maxLines = 1)
            }
            OutlinedButton(onClick = onProtectApp, modifier = Modifier.weight(1f)) {
              Text("Proteger", maxLines = 1)
            }
          }
        } else {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.protectedBadgeBg)
                .border(0.8.dp, palette.protectedBadgeFg.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = palette.protectedBadgeFg,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Bloqueado para evitar inestabilidad del sistema.",
              style = MaterialTheme.typography.bodySmall,
              color = palette.protectedBadgeFg,
            )
          }
        }
      }
    },
    confirmButton = {
      if (!process.protection.isProtected) {
        Button(
          onClick = onEndTask,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = palette.statusCritical,
              contentColor = Color.White,
            ),
        ) {
          Text("Finalizar")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    },
  )
}

@Composable
private fun DetailKvRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      fontFamily = JetBrainsMonoFontFamily,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
