package com.maxr3.taskmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxr3.taskmanager.shizuku.ShizukuSnapshot
import com.maxr3.taskmanager.shizuku.ShizukuStatus
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun TaskManagerTopBar(
  shizuku: ShizukuSnapshot,
  refreshIntervalMs: Int,
  paused: Boolean,
  overlayActive: Boolean,
  onTestAndStartShizuku: () -> Unit,
  onRequestShizukuPermission: () -> Unit,
  onOpenShizukuApp: () -> Unit,
  onToggleOverlay: () -> Unit,
  onTogglePause: () -> Unit,
  onSelectInterval: (Int) -> Unit,
  onRefreshNow: () -> Unit,
) {
  val palette = TaskManagerTheme.palette
  var intervalMenuOpen by remember { mutableStateOf(false) }

  val statusColor =
    when (shizuku.status) {
      ShizukuStatus.CONNECTED -> palette.statusConnected
      ShizukuStatus.NO_PERMISSION -> palette.statusWarning
      ShizukuStatus.DISCONNECTED, ShizukuStatus.NOT_INSTALLED -> palette.statusCritical
    }
  val statusLabel =
    when (shizuku.status) {
      ShizukuStatus.CONNECTED ->
        if (shizuku.serviceBound) "Shizuku Conectado" else "Shizuku Vinculando"
      ShizukuStatus.NO_PERMISSION -> "Sin permiso"
      ShizukuStatus.NOT_INSTALLED -> "No instalado"
      ShizukuStatus.DISCONNECTED -> "Desconectado"
    }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(30.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Shizuku Task Manager",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.labelSmall,
              color = statusColor,
              maxLines = 1,
            )
            if (shizuku.status == ShizukuStatus.CONNECTED && shizuku.privilegedUid != null) {
              Spacer(Modifier.width(6.dp))
              Text(
                text = "UID ${shizuku.privilegedUid}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Refresh interval chip
        Box {
          Surface(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .clickable { intervalMenuOpen = true }
                .testTag("refresh_interval_button"),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = if (paused) "Pausa" else formatInterval(refreshIntervalMs),
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }
          DropdownMenu(
            expanded = intervalMenuOpen,
            onDismissRequest = { intervalMenuOpen = false },
          ) {
            listOf(500 to "500 ms", 1000 to "1 s", 2000 to "2 s", 5000 to "5 s").forEach { (ms, label) ->
              DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                  intervalMenuOpen = false
                  onSelectInterval(ms)
                },
              )
            }
            DropdownMenuItem(
              text = { Text(if (paused) "Reanudar" else "Pausar") },
              leadingIcon = {
                Icon(
                  imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                  contentDescription = null,
                )
              },
              onClick = {
                intervalMenuOpen = false
                onTogglePause()
              },
            )
          }
        }

        IconButton(
          onClick = onToggleOverlay,
          modifier = Modifier.testTag("overlay_toggle_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PictureInPictureAlt,
            contentDescription = if (overlayActive) "Ocultar ventana flotante" else "Abrir ventana flotante",
            tint =
              if (overlayActive) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onRefreshNow,
          modifier = Modifier.testTag("refresh_now_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Actualizar ahora",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (shizuku.status != ShizukuStatus.CONNECTED || !shizuku.serviceBound) {
        Spacer(Modifier.size(6.dp))
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(statusColor.copy(alpha = 0.12f))
              .border(0.8.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = statusColor,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text =
                shizuku.lastDiagnostic
                  ?: when (shizuku.status) {
                    ShizukuStatus.CONNECTED -> "Permiso concedido. Vinculando servicio Shizuku…"
                    ShizukuStatus.NO_PERMISSION -> "Concede permiso a Shizuku para leer RAM por proceso."
                    ShizukuStatus.NOT_INSTALLED -> "Modo seguro: instala Shizuku para monitoreo completo."
                    else -> "Modo seguro: inicia Shizuku para métricas PSS y auto-cierre."
                  },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = onTestAndStartShizuku,
              enabled = !shizuku.isTesting,
              modifier = Modifier.testTag("test_start_shizuku_button"),
            ) {
              if (shizuku.isTesting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = statusColor,
                )
                Spacer(Modifier.width(6.dp))
                Text("Probando…", color = statusColor, fontWeight = FontWeight.SemiBold)
              } else {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = statusColor,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Probar y empezar", color = statusColor, fontWeight = FontWeight.SemiBold)
              }
            }
            if (shizuku.status == ShizukuStatus.NO_PERMISSION) {
              TextButton(
                onClick = onRequestShizukuPermission,
                modifier = Modifier.testTag("grant_shizuku_button"),
              ) {
                Text("Permitir", color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            } else {
              TextButton(
                onClick = onOpenShizukuApp,
                modifier = Modifier.testTag("open_shizuku_button"),
              ) {
                Text("Abrir Shizuku", color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }
}

private fun formatInterval(ms: Int): String = if (ms < 1000) "${ms}ms" else "${ms / 1000}s"
