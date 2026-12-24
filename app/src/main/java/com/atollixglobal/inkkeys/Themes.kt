package com.atollixglobal.inkkeys

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * One typewriter machine, v4 lever design: a plain plate, small round
 * keys standing on thin metal lever rods, one red key. Theme ids are
 * unchanged from v3 so saved preferences keep working.
 */
data class KbTheme(
    val id: String,
    val name: String,
    val tagline: String,
    val plateTop: Color,
    val plateBottom: Color,
    val keyFaceTop: Color,
    val keyFaceBottom: Color,
    val keyText: Color,
    val topBorder: Color,
    val toolbarIcon: Color,
    val suggText: Color,
    val hintText: Color,
    val isDark: Boolean,
    val rod: Color,
    val rodHighlight: Color,
    val rail: Color,
    val accent: Color,
    val accentDeep: Color,
    val panelBg: Color,
    val divider: Color,
    val activeBg: Color,
    val ringStops: List<Color>,
)

private val lightRingStops = listOf(
    Color(0xFF9AA0A6), Color(0xFFE8EAEC), Color(0xFFB4B9BF),
    Color(0xFFF4F5F6), Color(0xFF8F959C), Color(0xFFDDE0E3),
    Color(0xFF9AA0A6),
)

/**
 * Settings-app tokens. Neutral by default; [applyTheme] re-points them
 * at the selected keyboard theme so the app follows the machine —
 * Midnight Black makes the whole settings app black. Values are
 * Compose state, so every reader recomposes when the theme changes.
 */
object Ink {
    var Bg by mutableStateOf(Color(0xFFF7F8F9))
    var Surface by mutableStateOf(Color(0xFFFFFFFF))
    var Text by mutableStateOf(Color(0xFF26282B))
    var InkSoft by mutableStateOf(Color(0xFF4A4E54))
    var Muted by mutableStateOf(Color(0xFF6E747C))
    var Muted2 by mutableStateOf(Color(0xFF828892))
    var Faint by mutableStateOf(Color(0xFF9AA0A8))
    var Faint2 by mutableStateOf(Color(0xFFAEB4BC))
    var Accent by mutableStateOf(Color(0xFFD93A32))
    var AccentSoft by mutableStateOf(Color(0xFFF6D9D7))
    var Border by mutableStateOf(Color(0xFFE1E4E8))
    var BorderStrong by mutableStateOf(Color(0xFFCDD2D8))
    var BorderSoft by mutableStateOf(Color(0xFFE8EAED))
    var SegTrack by mutableStateOf(Color(0xFFECEEF0))
    var SwitchOff by mutableStateOf(Color(0xFFD5D9DE))
    var ChipDelBg by mutableStateOf(Color(0xFFF3E3E1))
    var CheckRing by mutableStateOf(Color(0xFFCDD2D8))
    var BrandGrey by mutableStateOf(Color(0xFF9AA0A8))
    var TapDot by mutableStateOf(Color(0xFFD93A32).copy(alpha = 0.75f))
    val Green = Color(0xFF4E7A3A)

    fun applyTheme(theme: KbTheme) {
        Bg = theme.plateBottom
        Surface = theme.panelBg
        Text = theme.keyText
        InkSoft = theme.toolbarIcon
        Muted = theme.hintText
        Muted2 = theme.hintText
        Faint = theme.hintText
        Faint2 = theme.hintText
        Accent = theme.accent
        AccentSoft = theme.activeBg
        Border = theme.divider
        BorderStrong = theme.topBorder
        BorderSoft = theme.divider
        SegTrack = theme.activeBg
        SwitchOff = theme.divider
        ChipDelBg = theme.activeBg
        CheckRing = theme.topBorder
        BrandGrey = theme.hintText
        TapDot = theme.accent.copy(alpha = 0.75f)
    }
}

object Themes {
    val Porcelain = KbTheme(
        id = "cream",
        name = "Porcelain",
        tagline = "White plate, lever keys, one red key",
        plateTop = Color(0xFFFBFCFD),
        plateBottom = Color(0xFFEEF0F2),
        keyFaceTop = Color(0xFFFFFFFF),
        keyFaceBottom = Color(0xFFEFF1F3),
        keyText = Color(0xFF26282B),
        topBorder = Color(0xFFDDE1E6),
        toolbarIcon = Color(0xFF3A3D42),
        suggText = Color(0xFF26282B),
        hintText = Color(0xFF8A9099),
        isDark = false,
        rod = Color(0xFF767C84),
        rodHighlight = Color.White.copy(alpha = 0.55f),
        rail = Color(0xFFC4C9CF),
        accent = Color(0xFFD93A32),
        accentDeep = Color(0xFFB92A23),
        panelBg = Color(0xFFFFFFFF),
        divider = Color(0xFFE3E6EA),
        activeBg = Color(0xFFE8EAED),
        ringStops = lightRingStops,
    )
    val MidnightBlack = KbTheme(
        id = "midnight",
        name = "Midnight Black",
        tagline = "Black plate, same lever keys",
        plateTop = Color(0xFF141416),
        plateBottom = Color(0xFF080809),
        keyFaceTop = Color(0xFF1D1D20),
        keyFaceBottom = Color(0xFF111113),
        keyText = Color(0xFFF2F2F3),
        topBorder = Color(0xFF2C2C30),
        toolbarIcon = Color(0xFFD8D8DB),
        suggText = Color(0xFFF2F2F3),
        hintText = Color(0xFF8E8E93),
        isDark = true,
        rod = Color(0xFF8B9096).copy(alpha = 0.65f),
        rodHighlight = Color.White.copy(alpha = 0.18f),
        rail = Color(0xFF3A3A3E),
        accent = Color(0xFFE5483F),
        accentDeep = Color(0xFFC2322A),
        panelBg = Color(0xFF141416),
        divider = Color(0xFF2A2A2E),
        activeBg = Color(0xFF26262A),
        ringStops = listOf(
            Color(0xFF3F4247), Color(0xFF6E7278), Color(0xFF4A4D52),
            Color(0xFF83888F), Color(0xFF383B40), Color(0xFF5C6066),
            Color(0xFF3F4247),
        ),
    )
    val Sage = KbTheme(
        id = "sage",
        name = "Sage",
        tagline = "Pale green plate, white lever keys",
        plateTop = Color(0xFFEEF3E8),
        plateBottom = Color(0xFFE0EAD3),
        keyFaceTop = Color(0xFFFFFFFF),
        keyFaceBottom = Color(0xFFF0F5E9),
        keyText = Color(0xFF26301F),
        topBorder = Color(0xFFCBD8BA),
        toolbarIcon = Color(0xFF44513A),
        suggText = Color(0xFF26301F),
        hintText = Color(0xFF8B9780),
        isDark = false,
        rod = Color(0xFF7C8A72),
        rodHighlight = Color.White.copy(alpha = 0.55f),
        rail = Color(0xFFBFCBAE),
        accent = Color(0xFFD93A32),
        accentDeep = Color(0xFFB92A23),
        panelBg = Color(0xFFF7FAF2),
        divider = Color(0xFFDCE5CF),
        activeBg = Color(0xFFE2EBD6),
        ringStops = lightRingStops,
    )
    val Rosewood = KbTheme(
        id = "rosewood",
        name = "Rosewood",
        tagline = "Pale rose plate, white lever keys",
        plateTop = Color(0xFFFBF0EA),
        plateBottom = Color(0xFFF4E0D4),
        keyFaceTop = Color(0xFFFFFDFB),
        keyFaceBottom = Color(0xFFFAECE4),
        keyText = Color(0xFF3D2721),
        topBorder = Color(0xFFE6CBBD),
        toolbarIcon = Color(0xFF5C4038),
        suggText = Color(0xFF3D2721),
        hintText = Color(0xFFA68A7E),
        isDark = false,
        rod = Color(0xFF9A7B6E),
        rodHighlight = Color.White.copy(alpha = 0.55f),
        rail = Color(0xFFDCC0B2),
        accent = Color(0xFFD93A32),
        accentDeep = Color(0xFFB92A23),
        panelBg = Color(0xFFFFF8F4),
        divider = Color(0xFFEFDCD2),
        activeBg = Color(0xFFF5E2D8),
        ringStops = lightRingStops,
    )

    val all = listOf(Porcelain, MidnightBlack, Sage, Rosewood)

    fun byId(id: String): KbTheme = all.firstOrNull { it.id == id } ?: Porcelain
}
