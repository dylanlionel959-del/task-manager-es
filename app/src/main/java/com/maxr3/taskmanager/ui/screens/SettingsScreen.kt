package com.maxr3.taskmanager.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maxr3.taskmanager.data.ThemeMode
import com.maxr3.taskmanager.shizuku.ShizukuStatus
import com.maxr3.taskmanager.ui.TaskUiState
import com.maxr3.taskmanager.ui.theme.JetBrainsMonoFontFamily
import com.maxr3.taskmanager.ui.theme.TaskManagerTheme

@Composable
fun SettingsScreen(
  uiState: TaskUiState,
  onTestAndStartShizuku: () -> Unit,
  onOpenShizukuApp: () -> Unit,
  onOpenLimitsManager: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenWhitelist: () -> Unit,
  onToggleOverlay: () -> Unit,
  onOpacityChange: (Float) -> Unit,
  onToggleOverlayLock: (Boolean) -> Unit,
  onToggleShowSystem: (Boolean) -> Unit,
  onSelectInterval: (Int) -> Unit,
  onSelectTheme: (ThemeMode) -> Unit,
) {
  val palette = TaskManagerTheme.palette
  val scrollState = rememberScrollState()
  val activeRulesCount = uiState.rules.count { it.enabled }
  val shizuku = uiState.shizuku

  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(scrollState)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Shizuku diagnostic & start card
    SettingsCard(
      icon = Icons.Rounded.PlayArrow,
      title = "Servicio Shizuku",
      subtitle =
        shizuku.lastDiagnostic
          ?: when {
            shizuku.status == ShizukuStatus.CONNECTED && shizuku.serviceBound ->
              "Conectado y funcionando (UID ${shizuku.privilegedUid ?: "?"} · v${shizuku.version ?: "?"})."
            shizuku.status == ShizukuStatus.CONNECTED ->
              "Permiso concedido. Pulsa 'Probar y empezar' para vincular el servicio."
            shizuku.status == ShizukuStatus.NO_PERMISSION ->
              "Shizuku está activo, falta conceder el permiso."
            shizuku.status == ShizukuStatus.NOT_INSTALLED ->
              "Shizuku no está instalado en este dispositivo."
            else -> "Shizuku no está iniciado todavía."
          },
    ) {
      Button(
        onClick = onTestAndStartShizuku,
        enabled = !shizuku.isTesting,
        modifier = Modifier.fillMaxWidth().testTag("settings_test_start_shizuku_button"),
      ) {
        if (shizuku.isTesting) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(8.dp))
          Text("Probando conexión…")
        } else {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Probar y empezar")
        }
      }
      Spacer(Modifier.height(8.dp))
      OutlinedButton(
        onClick = onOpenShizukuApp,
        modifier = Modifier.fillMaxWidth().testTag("settings_open_shizuku_button"),
      ) {
        Text("Abrir app Shizuku")
      }
    }

    // Prominent section: Límites de RAM por app/juego
    SettingsCard(
      icon = Icons.Rounded.Speed,
      title = "Límites de RAM por app/juego",
      subtitle = "Asigna cuotas individuales (300 MB, 512 MB, 1 GB, 2 GB, 4 GB o personalizada) solo para apps de terceros.",
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "$activeRulesCount reglas activas · ${uiState.rules.size} configuradas",
          style = MaterialTheme.typography.labelMedium,
          color = palette.memoryAccent,
          fontFamily = JetBrainsMonoFontFamily,
        )
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onOpenLimitsManager,
        modifier = Modifier.fillMaxWidth().testTag("open_ram_limits_button"),
      ) {
        Icon(imageVector = Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Límites de RAM por app/juego")
      }
      Spacer(Modifier.height(8.dp))
      OutlinedButton(
        onClick = onOpenHistory,
        modifier = Modifier.fillMaxWidth().testTag("open_history_button"),
      ) {
        Icon(imageVector = Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Historial de cierres y alertas (${uiState.events.size})")
      }
    }

    // Floating Overlay Controls
    SettingsCard(
      icon = Icons.Rounded.PictureInPictureAlt,
      title = "Botón y ventana flotante (Overlay)",
      subtitle = "Superpone la burbuja de RAM y el mini Task Manager sobre juegos o aplicaciones.",
    ) {
      Button(
        onClick = onToggleOverlay,
        modifier = Modifier.fillMaxWidth().testTag("settings_overlay_button"),
      ) {
        Text(if (uiState.overlayActive) "Detener ventana flotante" else "Activar ventana flotante")
      }
      Spacer(Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Opacidad de burbuja", style = MaterialTheme.typography.bodyMedium)
        Text(
          "${(uiState.prefs.overlayBubbleOpacity * 100).toInt()}%",
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Slider(
        value = uiState.prefs.overlayBubbleOpacity,
        onValueChange = onOpacityChange,
        valueRange = 0.35f..1.0f,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Bloquear posición de la ventana", style = MaterialTheme.typography.bodyMedium)
        Switch(
          checked = uiState.prefs.overlayPositionLocked,
          onCheckedChange = onToggleOverlayLock,
        )
      }
    }

    // System Protection & Whitelist
    SettingsCard(
      icon = Icons.Rounded.Shield,
      title = "Protección de procesos del sistema",
      subtitle = "Protección obligatoria activa para UID < 10000, apps de sistema, launcher, telefonía, Shizuku y esta app.",
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Mostrar procesos del sistema", style = MaterialTheme.typography.bodyMedium)
        Switch(
          checked = uiState.prefs.showSystemProcesses,
          onCheckedChange = onToggleShowSystem,
        )
      }
      Spacer(Modifier.height(8.dp))
      OutlinedButton(
        onClick = onOpenWhitelist,
        modifier = Modifier.fillMaxWidth().testTag("open_whitelist_button"),
      ) {
        Icon(imageVector = Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Lista blanca personal (${uiState.whitelist.size})")
        Spacer(Modifier.weight(1f))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
          contentDescription = null,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    // Refresh Interval & Theme
    SettingsCard(
      icon = Icons.Rounded.Timer,
      title = "Intervalo de muestreo",
      subtitle = "Ajusta la frecuencia de actualización para equilibrar precisión y consumo.",
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(500 to "500 ms", 1000 to "1 s", 2000 to "2 s", 5000 to "5 s").forEach { (ms, label) ->
          FilterChip(
            selected = uiState.prefs.refreshIntervalMs == ms && !uiState.prefs.paused,
            onClick = { onSelectInterval(ms) },
            label = { Text(label, fontFamily = JetBrainsMonoFontFamily) },
          )
        }
      }
    }

    SettingsCard(
      icon = Icons.Rounded.Palette,
      title = "Apariencia Windows 11",
      subtitle = "Alterna entre modo oscuro, claro o el tema del sistema.",
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
            ThemeMode.DARK to "Oscuro",
            ThemeMode.LIGHT to "Claro",
            ThemeMode.SYSTEM to "Sistema",
          )
          .forEach { (mode, label) ->
            FilterChip(
              selected = uiState.prefs.themeMode == mode,
              onClick = { onSelectTheme(mode) },
              label = { Text(label) },
            )
          }
      }
    }
  }
}

@Composable
private fun SettingsCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Spacer(Modifier.height(4.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      content()
    }
  }
}
