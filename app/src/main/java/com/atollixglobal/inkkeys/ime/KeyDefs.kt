package com.atollixglobal.inkkeys.ime

enum class KeyAction {
    CHAR, SHIFT, BACKSPACE, SPACE, ENTER, SYMBOLS, ALPHA, COMMA, PERIOD,
}

/** Which letter/symbol layer the rows show. Panels sit on top of this. */
enum class Layout { ALPHA, HINDI, HINDI_SHIFT, SYMBOLS }

enum class Panel { NONE, EMOJI, CLIPBOARD }

enum class ShiftState { OFF, ON, CAPS }

/**
 * One physical key. [weight] is its width relative to a letter key (1f),
 * so rows always fill the screen width exactly on any phone.
 * [alts] are long-press alternates, each a full grapheme string
 * (e.g. "क्ष" is one button, never split into codepoints).
 * [small] = fixed 11sp label (123/ABC/number row); [hindi] = Devanagari
 * label sizing. Wide keys (weight > 1.05) render as pills, the rest as
 * round typewriter keys.
 */
data class KeyDef(
    val id: String,
    val label: String,
    val action: KeyAction = KeyAction.CHAR,
    val output: String = label,
    val weight: Float = 1f,
    val alts: List<String> = emptyList(),
    val small: Boolean = false,
    val hindi: Boolean = false,
)

object KeyDefs {

    // ---- English -----------------------------------------------------------

    private val enAlts: Map<Char, List<String>> = mapOf(
        'a' to listOf("à", "á", "â", "ä", "æ"),
        'e' to listOf("è", "é", "ê", "ë"),
        'i' to listOf("ì", "í", "î", "ï"),
        'o' to listOf("ò", "ó", "ô", "ö"),
        'u' to listOf("ù", "ú", "û", "ü"),
        'n' to listOf("ñ"),
        'c' to listOf("ç"),
        's' to listOf("ß"),
        'y' to listOf("ÿ"),
    )

    /** Top-row long-press digits: q→1 … p→0. */
    private val topDigits: Map<Char, String> =
        "qwertyuiop".toList().zip("1234567890".map { it.toString() }).toMap()

    fun alphaRows(shift: ShiftState, numberRow: Boolean, email: Boolean): List<List<KeyDef>> {
        val upper = shift != ShiftState.OFF
        fun letters(row: String) = row.map { c ->
            val out = if (upper) c.uppercaseChar().toString() else c.toString()
            val alts = buildList {
                topDigits[c]?.let { add(it) }
                enAlts[c]?.forEach { add(if (upper) it.uppercase() else it) }
            }
            KeyDef(id = "c_$c", label = c.uppercaseChar().toString(), output = out, alts = alts)
        }
        val rows = mutableListOf<List<KeyDef>>()
        if (numberRow) rows += numberRowKeys()
        rows += letters("qwertyuiop")
        rows += letters("asdfghjkl")
        rows += listOf(KeyDef("shift", "SHIFT", KeyAction.SHIFT, weight = 1.34f)) +
            letters("zxcvbnm") +
            listOf(KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.34f))
        rows += bottomRow(
            layerLabel = "123",
            layerAction = KeyAction.SYMBOLS,
            spaceLabel = "SPACE",
            email = email,
        )
        return rows
    }

    fun numberRowKeys(): List<KeyDef> =
        "1234567890".map { KeyDef(id = "n_$it", label = it.toString(), output = it.toString(), small = true) }

    // ---- Hindi (Devanagari) ------------------------------------------------
    // Base layer is the mockup rows. The shift layer carries everything
    // the mockup was missing — श ष स ह, क्ष त्र ज्ञ, independent vowels
    // and the matras ु ू ृ े ै ो ौ ं ः ँ ् ़ — so Hindi typing is complete.
    // Matra keys show a क carrier in the label but commit only the sign.

    private val hindiAlts: Map<String, List<String>> = mapOf(
        "क" to listOf("क़", "क्ष", "ज्ञ"),
        "ग" to listOf("ग़"),
        "ज" to listOf("ज़"),
        "फ" to listOf("फ़"),
        "ड" to listOf("ड़"),
        "ढ" to listOf("ढ़"),
        "र" to listOf("ड़"),
        "कं" to listOf("ँ"),
        "ओ" to listOf("ॐ"),
    )

    private fun hindiKey(label: String, output: String = label): KeyDef = KeyDef(
        id = "h_$label",
        label = label,
        output = output,
        alts = hindiAlts[label].orEmpty(),
        hindi = true,
    )

    private fun hindiRow(labels: List<String>): List<KeyDef> = labels.map { hindiKey(it) }

    fun hindiRows(numberRow: Boolean): List<List<KeyDef>> {
        val rows = mutableListOf<List<KeyDef>>()
        if (numberRow) rows += numberRowKeys()
        rows += hindiRow(listOf("क", "ख", "ग", "घ", "ङ", "च", "छ", "ज", "झ", "ञ"))
        rows += hindiRow(listOf("ट", "ठ", "ड", "ढ", "ण", "त", "थ", "द", "ध", "न"))
        rows += listOf(KeyDef("shift", "SHIFT", KeyAction.SHIFT, weight = 1.34f)) +
            hindiRow(listOf("प", "फ", "ब", "भ", "म", "य", "र", "ल", "व")) +
            listOf(KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.34f))
        rows += hindiBottomRow()
        return rows
    }

    fun hindiShiftRows(numberRow: Boolean): List<List<KeyDef>> {
        val rows = mutableListOf<List<KeyDef>>()
        if (numberRow) rows += numberRowKeys()
        // Independent vowels.
        rows += hindiRow(listOf("अ", "आ", "इ", "ई", "उ", "ऊ", "ऋ", "ए", "ऐ", "ओ"))
        // औ + the consonants missing from the base layer + ं ः.
        rows += hindiRow(listOf("औ", "श", "ष", "स", "ह", "क्ष", "त्र", "ज्ञ")) +
            listOf(
                hindiKey("कं", "ं"),
                hindiKey("कः", "ः"),
            )
        // Matras, halant, nukta (label carries क, output is the sign).
        rows += listOf(KeyDef("shift", "SHIFT", KeyAction.SHIFT, weight = 1.34f)) +
            listOf(
                hindiKey("कु", "ु"),
                hindiKey("कू", "ू"),
                hindiKey("कृ", "ृ"),
                hindiKey("के", "े"),
                hindiKey("कै", "ै"),
                hindiKey("को", "ो"),
                hindiKey("कौ", "ौ"),
                hindiKey("क्", "्"),
                hindiKey("क़", "़"),
            ) +
            listOf(KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.34f))
        rows += hindiBottomRow()
        return rows
    }

    private fun hindiBottomRow(): List<KeyDef> = listOf(
        KeyDef("layer", "123", KeyAction.SYMBOLS, weight = 1.34f, small = true),
        hindiKey("का", "ा"),
        hindiKey("कि", "ि"),
        KeyDef("space", "स्पेस", KeyAction.SPACE, output = " ", weight = 3.1f, hindi = true),
        hindiKey("की", "ी"),
        KeyDef("enter", "ENTER", KeyAction.ENTER, weight = 1.34f),
    )

    // ---- Numbers / symbols -------------------------------------------------

    fun symbolRows(spaceLabel: String, spaceHindi: Boolean): List<List<KeyDef>> {
        fun chars(row: String, alts: Map<Char, List<String>> = emptyMap()) = row.map { c ->
            KeyDef(
                id = "s_$c",
                label = c.toString(),
                output = c.toString(),
                alts = alts[c].orEmpty(),
                small = c.isDigit(),
            )
        }
        return listOf(
            chars("1234567890"),
            chars(
                "@#₹%&-+()",
                mapOf(
                    '₹' to listOf("$", "€", "£"),
                    '-' to listOf("_", "—"),
                    '+' to listOf("="),
                    '(' to listOf("[", "{", "<"),
                    ')' to listOf("]", "}", ">"),
                ),
            ),
            listOf(KeyDef("layer2", "ABC", KeyAction.ALPHA, weight = 1.34f, small = true)) +
                chars(
                    "*/\"':;!?",
                    mapOf(
                        '/' to listOf("\\", "|"),
                        '"' to listOf("`", "~", "^"),
                    ),
                ) +
                listOf(KeyDef("back", "BACK", KeyAction.BACKSPACE, weight = 1.34f)),
            bottomRow(
                layerLabel = "ABC",
                layerAction = KeyAction.ALPHA,
                spaceLabel = spaceLabel,
                spaceHindi = spaceHindi,
                email = false,
            ),
        )
    }

    /**
     * Bottom row. Emoji and mic live on the toolbar in v2, so they are
     * not duplicated here — the space key gets the room instead.
     */
    private fun bottomRow(
        layerLabel: String,
        layerAction: KeyAction,
        spaceLabel: String,
        spaceHindi: Boolean = false,
        email: Boolean,
    ): List<KeyDef> = listOf(
        KeyDef("layer", layerLabel, layerAction, weight = 1.34f, small = true),
        if (email) {
            KeyDef("comma", "@", KeyAction.COMMA, output = "@")
        } else {
            KeyDef("comma", ",", KeyAction.COMMA, output = ",")
        },
        KeyDef("space", spaceLabel, KeyAction.SPACE, output = " ", weight = 3.1f, hindi = spaceHindi),
        KeyDef("period", ".", KeyAction.PERIOD, output = "."),
        KeyDef("enter", "ENTER", KeyAction.ENTER, weight = 1.34f),
    )

    // ---- Emoji categories (exact mockup lists, 20 each) --------------------

    val emojiCategories: List<Pair<String, List<String>>> = listOf(
        "Smileys" to listOf(
            "😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎", "🤩", "🥳",
            "😴", "🤔", "😅", "😭", "😡", "🥺", "🙏", "👍", "👏", "🔥",
        ),
        "People" to listOf(
            "👋", "🤝", "💪", "🙌", "👀", "🧠", "👶", "👧", "👦", "👩",
            "👨", "👵", "👴", "👮", "👷", "🕵️", "💃", "🕺", "🏃", "🧘",
        ),
        "Animals" to listOf(
            "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯",
            "🦁", "🐮", "🐷", "🐸", "🐵", "🐔", "🐧", "🦉", "🐺", "🐴",
        ),
        "Food" to listOf(
            "🍎", "🍌", "🍇", "🍓", "🍊", "🍋", "🍉", "🥭", "🍍", "🥥",
            "🍅", "🥕", "🌽", "🍞", "🧀", "🍕", "🍔", "🍟", "☕", "🍵",
        ),
        "Travel" to listOf(
            "🚗", "🚕", "🚌", "🚂", "✈️", "🚀", "🛵", "🚲", "⛵", "🏠",
            "🏢", "🏥", "🏫", "🌍", "🗺️", "🧭", "🏖️", "⛰️", "🌆", "🌉",
        ),
        "Objects" to listOf(
            "📱", "💻", "⌚", "📷", "🎧", "🎤", "🎸", "🎹", "📚", "✏️",
            "🔑", "💡", "🔋", "📦", "✂️", "📌", "📎", "🔒", "💰", "🎁",
        ),
        "Symbols" to listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "⭐", "🌙",
            "☀️", "⚡", "🔥", "💧", "🌸", "🌿", "🍀", "🎵", "✔️", "❌",
        ),
    )
}
