package com.maxr3.taskmanager.ui.theme

import androidx.compose.ui.graphics.Color

// Windows 11 Fluent Dark palette
val WinDarkBg = Color(0xFF181A1F)
val WinDarkSurface = Color(0xFF20232A)
val WinDarkSurfaceElevated = Color(0xFF272B33)
val WinDarkSurfaceHigh = Color(0xFF2F343E)
val WinDarkOutline = Color(0xFF3A404D)
val WinDarkTextPrimary = Color(0xFFF1F5F9)
val WinDarkTextSecondary = Color(0xFF94A3B8)

val WinDarkPrimary = Color(0xFF4CC2FF)
val WinDarkOnPrimary = Color(0xFF00263A)
val WinDarkPrimaryContainer = Color(0xFF0E3A54)
val WinDarkOnPrimaryContainer = Color(0xFFCCEFFF)

// Windows 11 Fluent Light palette
val WinLightBg = Color(0xFFF3F5F8)
val WinLightSurface = Color(0xFFFFFFFF)
val WinLightSurfaceElevated = Color(0xFFEEF2F6)
val WinLightSurfaceHigh = Color(0xFFE3E8EF)
val WinLightOutline = Color(0xFFCFD8E3)
val WinLightTextPrimary = Color(0xFF0F172A)
val WinLightTextSecondary = Color(0xFF475569)

val WinLightPrimary = Color(0xFF0067C0)
val WinLightOnPrimary = Color(0xFFFFFFFF)
val WinLightPrimaryContainer = Color(0xFFDCEBFF)
val WinLightOnPrimaryContainer = Color(0xFF002B55)

// Semantic Task Manager metric tokens
data class TaskManagerPalette(
  val memoryAccent: Color,
  val memoryFill: Color,
  val cpuAccent: Color,
  val cpuFill: Color,
  val statusConnected: Color,
  val statusWarning: Color,
  val statusCritical: Color,
  val protectedBadgeBg: Color,
  val protectedBadgeFg: Color,
  val heatLow: Color,
  val heatMed: Color,
  val heatHigh: Color,
  val heatCritical: Color,
  val gridLine: Color,
  val rowAlt: Color,
)

val DarkTaskManagerPalette =
  TaskManagerPalette(
    memoryAccent = Color(0xFFA78BFA),
    memoryFill = Color(0x338B5CF6),
    cpuAccent = Color(0xFF4CC2FF),
    cpuFill = Color(0x2E38BDF8),
    statusConnected = Color(0xFF4ADE80),
    statusWarning = Color(0xFFFBBF24),
    statusCritical = Color(0xFFF87171),
    protectedBadgeBg = Color(0xFF1E3A5F),
    protectedBadgeFg = Color(0xFF93C5FD),
    heatLow = Color(0x24FACC15),
    heatMed = Color(0x38F59E0B),
    heatHigh = Color(0x52EA580C),
    heatCritical = Color(0x66EF4444),
    gridLine = Color(0xFF2D333F),
    rowAlt = Color(0xFF1D2026),
  )

val LightTaskManagerPalette =
  TaskManagerPalette(
    memoryAccent = Color(0xFF7C3AED),
    memoryFill = Color(0x247C3AED),
    cpuAccent = Color(0xFF0067C0),
    cpuFill = Color(0x200067C0),
    statusConnected = Color(0xFF16A34A),
    statusWarning = Color(0xFFD97706),
    statusCritical = Color(0xFFDC2626),
    protectedBadgeBg = Color(0xFFDBEAFE),
    protectedBadgeFg = Color(0xFF1D4ED8),
    heatLow = Color(0x28FDE047),
    heatMed = Color(0x3DFBBF24),
    heatHigh = Color(0x4DF97316),
    heatCritical = Color(0x52EF4444),
    gridLine = Color(0xFFE2E8F0),
    rowAlt = Color(0xFFF8FAFC),
  )
