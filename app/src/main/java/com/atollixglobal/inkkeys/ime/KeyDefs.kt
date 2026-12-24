package com.atollixglobal.inkkeys.ime

enum class KeyAction {
    CHAR, SHIFT, BACKSPACE, SPACE, ENTER, MIC, EMOJI_PANEL, SYMBOLS, ALPHA, COMMA, PERIOD,
}

enum class Layout { ALPHA, SYMBOLS, EMOJI }

enum class ShiftState { OFF, ON, CAPS }

/**
 * One physical key. [weight] is its width relative to a letter key (1f),
 * so rows always fill the screen width exactly on any phone.
 */
data class KeyDef(
    val id: String,
    val label: String,
    val action: KeyAction = KeyAction.CHAR,
    val output: String = label,
    val weight: Float = 1f,
)

object KeyDefs {
    private fun chars(row: String): List<KeyDef> =
        row.map { KeyDef(id = "c_$it", label = it.toString(), output = it.toString()) }

    fun alphaRows(shift: ShiftState): List<List<KeyDef>> {
        val upper = shift != ShiftState.OFF
        fun letters(row: String) = row.map { c ->
            val s = if (upper) c.uppercaseChar().toString() else c.toString()
            KeyDef(id = "c_$c", label = s, output = s)
        }
        return listOf(
            letters("qwertyuiop"),
            letters("asdfghjkl"),
            listOf(
                KeyDef("shift", "SHIFT", KeyAction.SHIFT, weight = 1.5f),
            ) + letters("zxcvbnm") + listOf(
                KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.5f),
            ),
            bottomRow(symbolsLabel = "123"),
        )
    }

    fun symbolRows(): List<List<KeyDef>> = listOf(
        chars("1234567890"),
        chars("@#₹%&-+()/"),
        listOf(
            KeyDef("sym2", "=<>", KeyAction.CHAR, output = "=", weight = 1.5f),
        ) + chars("*\"':;!?") + listOf(
            KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.5f),
        ),
        bottomRow(symbolsLabel = "ABC", symbolsAction = KeyAction.ALPHA),
    )

    private fun bottomRow(
        symbolsLabel: String,
        symbolsAction: KeyAction = KeyAction.SYMBOLS,
    ): List<KeyDef> = listOf(
        KeyDef("layer", symbolsLabel, symbolsAction, weight = 1.4f),
        KeyDef("emoji", "EMOJI", KeyAction.EMOJI_PANEL, weight = 1.1f),
        KeyDef("comma", ",", KeyAction.COMMA, output = ",", weight = 0.9f),
        KeyDef("space", "SPACE", KeyAction.SPACE, output = " ", weight = 3.6f),
        KeyDef("period", ".", KeyAction.PERIOD, output = ".", weight = 0.9f),
        KeyDef("mic", "MIC", KeyAction.MIC, weight = 1.1f),
        KeyDef("enter", "ENTER", KeyAction.ENTER, weight = 1.4f),
    )

    val emojiPanel: List<String> = listOf(
        "😊", "😂", "❤️", "🙏", "👍", "🔥", "🎉", "😎",
        "😢", "😮", "🤔", "👋", "⭐", "🌸", "☕", "🎵",
        "🇮🇳", "🏏", "⚽", "🎮", "📚", "✍️", "🔔", "💡",
        "🌙", "☀️", "🌧️", "🐱", "🐶", "🍕", "🎂", "🏆",
        "💰", "📱", "🚗", "✈️", "🏠", "👨‍👩‍👧", "👶", "👑",
        "🕊️", "🍀", "✨", "⚡", "💭", "🌳", "💧", "✅",
    )
}
