package com.atollixglobal.inkkeys

import androidx.compose.ui.graphics.Color

/**
 * One typewriter machine. Colours are the exact mockup v2 tokens:
 * a light cream plate, ivory key faces and a silver metal ring that
 * stays the same on every theme (see KeyboardUi ring brush).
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
    val suggBg: Color,
    val suggBorder: Color,
    val suggText: Color,
    val hintText: Color,
    val isDark: Boolean,
)

/** Shared cream-app tokens (settings app + panels always stay cream). */
object Ink {
    val Bg = Color(0xFFFBF6EA)
    val Surface = Color(0xFFFFFDF6)
    val Text = Color(0xFF2C2519)
    val InkSoft = Color(0xFF5A4C32)
    val Muted = Color(0xFF7A6C52)
    val Muted2 = Color(0xFF8A7A5C)
    val Faint = Color(0xFF9A8A68)
    val Faint2 = Color(0xFFA4936F)
    val Gold = Color(0xFF8A6420)
    val GoldLight = Color(0xFFC99B4A)
    val Border = Color(0xFFE7DBC0)
    val BorderStrong = Color(0xFFD9CAA6)
    val BorderSoft = Color(0xFFEADFC4)
    val SegTrack = Color(0xFFF1E6CD)
    val SwitchOff = Color(0xFFDDD0AE)
    val ChipDelBg = Color(0xFFF3E8CF)
    val CheckRing = Color(0xFFD8C9A4)
    val BrandTan = Color(0xFFB3A17C)
    val TapDot = Color(0xFFB93C32).copy(alpha = 0.75f)
    val Green = Color(0xFF4E7A3A)
}

object Themes {
    val CreamClassic = KbTheme(
        id = "cream",
        name = "Cream Classic",
        tagline = "Cream paper, ivory keys, silver rings",
        plateTop = Color(0xFFF6EEDA),
        plateBottom = Color(0xFFEADFC6),
        keyFaceTop = Color(0xFFFFFDF6),
        keyFaceBottom = Color(0xFFF1E6CD),
        keyText = Color(0xFF2C2519),
        topBorder = Color(0xFFDDD0AE),
        toolbarIcon = Color(0xFF6B5F4A),
        suggBg = Color.White.copy(alpha = 0.7f),
        suggBorder = Color(0xFFD9CAA6),
        suggText = Color(0xFF4A3F2A),
        hintText = Color(0xFFA4936F),
        isDark = false,
    )
    val MidnightInk = KbTheme(
        id = "midnight",
        name = "Midnight Ink",
        tagline = "Dark plate for late writing",
        plateTop = Color(0xFF2B2F3A),
        plateBottom = Color(0xFF1D2029),
        keyFaceTop = Color(0xFF454C5E),
        keyFaceBottom = Color(0xFF333947),
        keyText = Color(0xFFEEF1FF),
        topBorder = Color(0xFF14161D),
        toolbarIcon = Color(0xFFC6CFE8),
        suggBg = Color.White.copy(alpha = 0.1f),
        suggBorder = Color(0xFF454C5E),
        suggText = Color(0xFFEEF1FF),
        hintText = Color(0xFF8E99B8),
        isDark = true,
    )
    val Sage = KbTheme(
        id = "sage",
        name = "Sage",
        tagline = "Soft green portable machine",
        plateTop = Color(0xFFE6ECD8),
        plateBottom = Color(0xFFD3DEC0),
        keyFaceTop = Color(0xFFFDFEF6),
        keyFaceBottom = Color(0xFFE9F0D8),
        keyText = Color(0xFF2C3620),
        topBorder = Color(0xFFBCCAA2),
        toolbarIcon = Color(0xFF6B5F4A),
        suggBg = Color.White.copy(alpha = 0.7f),
        suggBorder = Color(0xFFD9CAA6),
        suggText = Color(0xFF4A3F2A),
        hintText = Color(0xFFA4936F),
        isDark = false,
    )
    val Rosewood = KbTheme(
        id = "rosewood",
        name = "Rosewood",
        tagline = "Warm rose plate, cream keys",
        plateTop = Color(0xFFF6E3DA),
        plateBottom = Color(0xFFECD2C6),
        keyFaceTop = Color(0xFFFFFAF6),
        keyFaceBottom = Color(0xFFF7E2D6),
        keyText = Color(0xFF452A26),
        topBorder = Color(0xFFDEC0B2),
        toolbarIcon = Color(0xFF6B5F4A),
        suggBg = Color.White.copy(alpha = 0.7f),
        suggBorder = Color(0xFFD9CAA6),
        suggText = Color(0xFF4A3F2A),
        hintText = Color(0xFFA4936F),
        isDark = false,
    )

    val all = listOf(CreamClassic, MidnightInk, Sage, Rosewood)

    fun byId(id: String): KbTheme = all.firstOrNull { it.id == id } ?: CreamClassic
}
