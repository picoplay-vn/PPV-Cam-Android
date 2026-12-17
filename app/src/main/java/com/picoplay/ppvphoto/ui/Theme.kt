package com.picoplay.ppvphoto.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.picoplay.ppvphoto.model.AppThemeMode
import com.picoplay.ppvphoto.model.FieldKey

/**
 * Bảng màu Dark & Light đồng bộ 100% với CSS variables của bản web (Apple / iOS Liquid Glass).
 */
data class AppPalette(
    val isDark: Boolean,
    val bg1: Color,
    val bgGradA: Color,
    val bgGradB: Color,
    val text: Color,
    val muted: Color,
    val panelBg: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val btnBg: Color,
    val btnBorder: Color,
    val btnIcon: Color,
    val topBtnBg: Color,
    val toastBg: Color,
    val toastBorder: Color,
    val toastText: Color,
    val fieldText: Color,
    val fieldPlaceholder: Color,
    val modalBg: Color,
    val modalOverlay: Color,
    val sliderTrack: Color,
    val sliderFill: Color,
    val captureRing: Color,
    val captureTrack: Color,
    val captureFill: Color,
    val blinkColor: Color
)

val DarkPalette = AppPalette(
    isDark = true,
    bg1 = Color(0xFF0A0A0C),
    bgGradA = Color(0xFF1C1C22),
    bgGradB = Color(0xFF14141A),
    text = Color(0xFFF2F2F4),
    muted = Color(0xFF9A9AA2),
    panelBg = Color(0xEC18181C),
    glassBorder = Color(0x29FFFFFF),
    glassHighlight = Color(0x38FFFFFF),
    btnBg = Color(0x381C1C1E),
    btnBorder = Color(0x2EFFFFFF),
    btnIcon = Color(0xFFFFFFFF),
    topBtnBg = Color(0x9E141418),
    toastBg = Color(0xC818181B),
    toastBorder = Color(0x29FFFFFF),
    toastText = Color(0xFFFFFFFF),
    fieldText = Color(0xFFFFFFFF),
    fieldPlaceholder = Color(0xD9FFFFFF),
    modalBg = Color(0xF518181B),
    modalOverlay = Color(0x8C000000),
    sliderTrack = Color(0x40FFFFFF),
    sliderFill = Color(0xFF21C2C8),
    captureRing = Color(0xD9FFFFFF),
    captureTrack = Color(0x1FFFFFFF),
    captureFill = Color(0xFFFFFFFF),
    blinkColor = Color(0xFFFFFFFF)
)

val LightPalette = AppPalette(
    isDark = false,
    bg1 = Color(0xFFEEF1EE),
    bgGradA = Color(0xFFFFFFFF),
    bgGradB = Color(0xFFE3ECE2),
    text = Color(0xFF15201A),
    muted = Color(0xFF5D6B62),
    panelBg = Color(0xF5F4F7F4),
    glassBorder = Color(0x1A142819),
    glassHighlight = Color(0xBFFFFFFF),
    btnBg = Color(0x47FFFFFF),
    btnBorder = Color(0x1F142819),
    btnIcon = Color(0xFF15201A),
    topBtnBg = Color(0xD6FFFFFF),
    toastBg = Color(0xD9FFFFFF),
    toastBorder = Color(0x1F142819),
    toastText = Color(0xFF15201A),
    fieldText = Color(0xFF000000),
    fieldPlaceholder = Color(0xBF000000),
    modalBg = Color(0xF7FFFFFF),
    modalOverlay = Color(0x73141E18),
    sliderTrack = Color(0x2E142819),
    sliderFill = Color(0xFF0F8C91),
    captureRing = Color(0xC7141419),
    captureTrack = Color(0x14141419),
    captureFill = Color(0xFFFFFFFF),
    blinkColor = Color(0xFF000000)
)

object FieldColors {
    val itemBrush = Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFB4282D)))
    val projectBrush = Brush.linearGradient(listOf(Color(0xFFFF9D3C), Color(0xFFD26E19)))
    val teamBrush = Brush.linearGradient(listOf(Color(0xFF277BE8), Color(0xFF1E60B5)))
    val stageBrush = Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF14A06E)))
    val progressBrush = Brush.linearGradient(listOf(Color(0xFF21C2C8), Color(0xFF0F8C96)))

    val okBtnBrush = Brush.linearGradient(listOf(Color(0xFF6FCE6A), Color(0xFF3FAE55)))
    val shareBtnBrush = Brush.linearGradient(listOf(Color(0xFF4AA3FF), Color(0xFF2F6FE0)))
    val orangeChipBrush = Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF7A18)))

    val badgeRed = Color(0xFFE5484D)
    val selectedBlue = Color(0xFF2F8FE0)
    val dangerBg = Color(0x38C62828)
    val dangerBorder = Color(0x66C62828)
    val dangerText = Color(0xFFFF8A80)
    val dangerTextLight = Color(0xFFC62828)

    fun brushFor(field: FieldKey): Brush = when (field) {
        FieldKey.ITEM -> itemBrush
        FieldKey.PROJECT -> projectBrush
        FieldKey.TEAM -> teamBrush
        FieldKey.STAGE -> stageBrush
    }
}

fun paletteFor(mode: AppThemeMode): AppPalette =
    if (mode == AppThemeMode.DARK) DarkPalette else LightPalette
