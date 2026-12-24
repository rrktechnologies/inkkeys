package com.atollixglobal.inkkeys

import androidx.compose.ui.graphics.Color

/** One typewriter machine: body, key face, ring and accent colours. */
data class KbTheme(
    val id: String,
    val name: String,
    val tagline: String,
    val bodyTop: Color,
    val bodyBottom: Color,
    val keyFace: Color,
    val keyText: Color,
    val ring: Color,
    val accent: Color,
    val stripText: Color,
)

object Themes {
    val CreamClassic = KbTheme(
        id = "cream",
        name = "Cream Classic",
        tagline = "Warm wood, ivory keys",
        bodyTop = Color(0xFF3A2C1E),
        bodyBottom = Color(0xFF21180F),
        keyFace = Color(0xFFF7EFDD),
        keyText = Color(0xFF2B2118),
        ring = Color(0xFF9A7B4F),
        accent = Color(0xFFE8B34B),
        stripText = Color(0xFFF5EFE6),
    )
    val Midnight = KbTheme(
        id = "midnight",
        name = "Midnight",
        tagline = "Dark desk, late writing",
        bodyTop = Color(0xFF232733),
        bodyBottom = Color(0xFF14161E),
        keyFace = Color(0xFF394052),
        keyText = Color(0xFFEEF1FF),
        ring = Color(0xFF7D8BB3),
        accent = Color(0xFF9FB2E8),
        stripText = Color(0xFFEEF1FF),
    )
    val Sage = KbTheme(
        id = "sage",
        name = "Sage",
        tagline = "Soft green portable",
        bodyTop = Color(0xFF43513F),
        bodyBottom = Color(0xFF293325),
        keyFace = Color(0xFFEEF3DF),
        keyText = Color(0xFF26301F),
        ring = Color(0xFF8BA37C),
        accent = Color(0xFFB7D69A),
        stripText = Color(0xFFF2F6E9),
    )
    val Rosewood = KbTheme(
        id = "rosewood",
        name = "Rosewood",
        tagline = "Deep red, cream keys",
        bodyTop = Color(0xFF5A3436),
        bodyBottom = Color(0xFF382022),
        keyFace = Color(0xFFFBE9E4),
        keyText = Color(0xFF402426),
        ring = Color(0xFFC08A8D),
        accent = Color(0xFFF0B8B2),
        stripText = Color(0xFFFFF1EC),
    )

    val all = listOf(CreamClassic, Midnight, Sage, Rosewood)

    fun byId(id: String): KbTheme = all.firstOrNull { it.id == id } ?: CreamClassic
}
