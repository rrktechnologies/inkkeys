package com.atollixglobal.inkkeys.ime

import android.content.Context

/**
 * Offline word + emoji suggestions, v4.
 *
 * Dictionary lives in assets (words_en.txt / words_hi.txt, one word
 * per line in frequency order, plus bigram tables for next-word
 * prediction). Everything is read from the phone's own storage —
 * no network, no learning from password fields, nothing leaves
 * the device. A small embedded fallback keeps the strip alive if
 * the assets ever fail to load.
 *
 * Ranking (3 plain slots): exact word first (length >= 2, or a
 * single capital like "I"/"N"), then prefix completions in
 * frequency order, then edit-distance-1 typo fixes if slots are
 * still empty. An emoji for the exact word typed takes the third
 * slot — words first, emoji last. Learned words (on-device only)
 * get a strong boost and can appear even if the dictionary does
 * not know them.
 */
object Suggestions {

    /**
     * One strip slot. [isRaw] = the word exactly as typed (left slot
     * while a correction is offered); [isCorrection] = space will
     * apply this word (centre slot, underlined in the UI).
     */
    data class Item(
        val text: String,
        val isEmoji: Boolean = false,
        val isRaw: Boolean = false,
        val isCorrection: Boolean = false,
    )

    val startersEn = listOf("I'm", "I", "The")
    val startersHi = listOf("मैं", "आप", "यह")

    // ---- loaded dictionary state -------------------------------------------

    private class Dict(
        val words: List<String>,
        val byFirst: Map<String, List<String>>,
        val byTwo: Map<String, List<String>>,
        val exact: Map<String, String>,
        val alias: Map<String, String>,
        val bigrams: Map<String, List<String>>,
        val rank: Map<String, Int>,
        val byLength: Map<Int, List<String>>,
    )

    private var en: Dict = fallbackDict(
        listOf(
            "the", "to", "that", "this", "I", "in", "is", "it", "I'm",
            "you", "and", "a", "hello", "help", "thank", "thanks",
            "good", "morning", "night", "love", "lovely", "loving",
            "not", "number", "now", "N", "don't", "can't", "friend",
            "receive", "address", "india", "bhai", "dost",
        ),
        mapOf(
            "i" to listOf("am", "will", "have"),
            "thank" to listOf("you", "God"),
            "good" to listOf("morning", "night", "luck"),
            "how" to listOf("are", "is", "do"),
        ),
    )
    private var hi: Dict = fallbackDict(
        listOf(
            "मैं", "आप", "यह", "है", "हैं", "हूँ", "नमस्ते", "नमस्कार",
            "धन्यवाद", "कैसे", "कैसा", "कैसी", "घर", "दोस्त", "भाई",
            "आज", "कल", "अच्छा", "भारत", "परिवार", "शुक्रिया",
        ),
        mapOf(
            "मैं" to listOf("हूँ", "आपको", "भी"),
            "आप" to listOf("कैसे", "हैं", "का"),
        ),
    )

    @Volatile
    private var loaded = false

    /** Load assets once. Synchronous: ~17k short lines parse in ms. */
    fun init(context: Context) {
        if (loaded) return
        try {
            val assets = context.assets
            fun lines(name: String): List<String> =
                assets.open(name).bufferedReader(Charsets.UTF_8).use { reader ->
                    reader.readLines().map { it.trim() }.filter { it.isNotEmpty() }
                }
            fun bigrams(name: String): Map<String, List<String>> =
                lines(name).mapNotNull { line ->
                    val parts = line.split("\t", limit = 2)
                    if (parts.size == 2) {
                        parts[0].trim() to parts[1].split(",").map { it.trim() }
                            .filter { it.isNotEmpty() }
                    } else {
                        null
                    }
                }.toMap()
            val enWords = lines("words_en.txt")
            val hiWords = lines("words_hi.txt")
            if (enWords.size > 1000) en = buildDict(enWords, bigrams("bigrams_en.txt"))
            if (hiWords.size > 500) hi = buildDict(hiWords, bigrams("bigrams_hi.txt"))
        } catch (_: Exception) {
            // Fallback dictionaries stay in place; typing never breaks.
        }
        loaded = true
    }

    private fun fallbackDict(
        words: List<String>,
        bigrams: Map<String, List<String>>,
    ): Dict = buildDict(words, bigrams)

    private fun buildDict(
        words: List<String>,
        bigrams: Map<String, List<String>>,
    ): Dict {
        val byFirst = HashMap<String, MutableList<String>>()
        val byTwo = HashMap<String, MutableList<String>>()
        val exact = HashMap<String, String>()
        val alias = HashMap<String, String>()
        val rank = HashMap<String, Int>()
        val byLength = HashMap<Int, MutableList<String>>()
        for ((index, word) in words.withIndex()) {
            rank.putIfAbsent(word.lowercase(), index)
            byLength.getOrPut(word.length) { mutableListOf() }.add(word)
            val lower = word.lowercase()
            byFirst.getOrPut(lower.take(1)) { mutableListOf() }.add(word)
            if (lower.length >= 2) {
                byTwo.getOrPut(lower.take(2)) { mutableListOf() }.add(word)
            }
            exact.putIfAbsent(lower, word)
            // Contraction alias: im -> I'm, dont -> don't, thats -> that's.
            if (lower.contains('\'')) {
                alias.putIfAbsent(lower.replace("'", ""), word)
            }
        }
        return Dict(words, byFirst, byTwo, exact, alias, bigrams, rank, byLength)
    }

    // ---- learned words (on-device personal dictionary) ----------------------

    private var userWordsEn: Map<String, Int> = emptyMap()
    private var userWordsHi: Map<String, Int> = emptyMap()
    private var userBigramsEn: Map<String, Map<String, Int>> = emptyMap()
    private var userBigramsHi: Map<String, Map<String, Int>> = emptyMap()

    fun setUserData(
        wordsEn: Map<String, Int>,
        wordsHi: Map<String, Int>,
        bigramsEn: Map<String, Map<String, Int>>,
        bigramsHi: Map<String, Map<String, Int>>,
    ) {
        userWordsEn = wordsEn
        userWordsHi = wordsHi
        userBigramsEn = bigramsEn
        userBigramsHi = bigramsHi
    }

    /** English dictionary in frequency order (glide decoder input). */
    fun englishWords(): List<String> = en.words

    fun learnedEnglish(): Map<String, Int> = userWordsEn

    fun userWordCount(word: String, hindi: Boolean): Int {
        val map = if (hindi) userWordsHi else userWordsEn
        return map.entries.firstOrNull { it.key.equals(word, ignoreCase = !hindi) }?.value ?: 0
    }

    fun isKnownWord(word: String, hindi: Boolean): Boolean {
        val dict = if (hindi) hi else en
        val needle = if (hindi) word else word.lowercase()
        return dict.exact.containsKey(needle) || userWordCount(word, hindi) >= 1
    }

    // ---- emoji words ---------------------------------------------------------

    /** Word -> emoji. Exact typed word only, third slot. */
    private val emojiWords: Map<String, String> = linkedMapOf(
        "love" to "❤️", "heart" to "❤️", "happy" to "😊", "smile" to "😊",
        "laugh" to "😂", "funny" to "😂", "sad" to "😢", "cry" to "😢",
        "angry" to "😠", "wow" to "😮", "cool" to "😎", "sleep" to "😴",
        "think" to "🤔", "fire" to "🔥", "star" to "⭐", "moon" to "🌙",
        "sun" to "☀️", "rain" to "🌧️", "flower" to "🌸", "rose" to "🌹",
        "cat" to "🐱", "dog" to "🐶", "bird" to "🐦", "fish" to "🐟",
        "india" to "🇮🇳", "music" to "🎵", "song" to "🎵", "book" to "📚",
        "coffee" to "☕", "tea" to "🍵", "food" to "🍲", "pizza" to "🍕",
        "cake" to "🎂", "birthday" to "🎂", "party" to "🎉", "gift" to "🎁",
        "thanks" to "🙏", "thank" to "🙏", "please" to "🙏", "ok" to "👍",
        "yes" to "👍", "no" to "👎", "good" to "👍", "great" to "🎉",
        "hello" to "👋", "hi" to "👋", "bye" to "👋", "morning" to "🌅",
        "night" to "🌙", "home" to "🏠", "work" to "💼", "money" to "💰",
        "phone" to "📱", "car" to "🚗", "train" to "🚆", "plane" to "✈️",
        "school" to "🏫", "study" to "📖", "write" to "✍️", "letter" to "✉️",
        "time" to "⏰", "clock" to "🕐", "bell" to "🔔", "key" to "🔑",
        "idea" to "💡", "light" to "💡", "water" to "💧", "tree" to "🌳",
        "cricket" to "🏏", "football" to "⚽", "game" to "🎮", "movie" to "🎬",
        "photo" to "📷", "camera" to "📷", "friend" to "🤝", "family" to "👨‍👩‍👧",
        "baby" to "👶", "king" to "👑", "queen" to "👑", "god" to "🙏",
        "temple" to "🛕", "pray" to "🙏", "peace" to "🕊️", "luck" to "🍀",
        "win" to "🏆", "winner" to "🏆", "best" to "🏆", "new" to "✨",
        "magic" to "✨", "dream" to "💭", "fly" to "🕊️", "fast" to "⚡",
        "congratulations" to "🎉", "welcome" to "🙏", "sorry" to "😔",
        "excited" to "🤩", "tired" to "🥱", "hungry" to "🍽️", "hot" to "🥵",
        "cold" to "🥶", "sick" to "🤒", "strong" to "💪", "beautiful" to "🌸",
        "amazing" to "🤩", "awesome" to "🔥", "perfect" to "👌",
        "brilliant" to "💡", "super" to "⭐", "dance" to "💃", "sing" to "🎤",
        "travel" to "✈️", "beach" to "🏖️", "mountain" to "⛰️", "river" to "🏞️",
        "garden" to "🌻", "butterfly" to "🦋", "elephant" to "🐘",
        "tiger" to "🐯", "lion" to "🦁", "monkey" to "🐵", "horse" to "🐴",
        "cow" to "🐮", "apple" to "🍎", "banana" to "🍌", "mango" to "🥭",
        "orange" to "🍊", "grapes" to "🍇", "strawberry" to "🍓",
        "chocolate" to "🍫", "burger" to "🍔",
        "bus" to "🚌", "bike" to "🏍️", "bicycle" to "🚲", "boat" to "⛵",
        "rocket" to "🚀", "earth" to "🌍", "rainbow" to "🌈", "snow" to "❄️",
        "thunder" to "⛈️", "wave" to "👋", "clap" to "👏", "prayers" to "🙏",
        "blessings" to "🙏", "shukriya" to "🙏", "bhai" to "🤝",
        "dost" to "🤝", "namaste" to "🙏", "diwali" to "🪔", "holi" to "🎨",
        "eid" to "🌙", "christmas" to "🎄", "wedding" to "💍", "shaadi" to "💍",
        "mother" to "❤️", "father" to "❤️", "sister" to "❤️",
        "brother" to "🤝", "kiss" to "😘", "hug" to "🤗", "wink" to "😉",
        "surprise" to "😲", "shocked" to "😱", "bored" to "🥱",
        "busy" to "⏰", "free" to "🆓", "rich" to "💰",
        "exam" to "📝", "result" to "🏆", "job" to "💼", "office" to "🏢",
        "village" to "🏡", "city" to "🌆", "market" to "🛒", "shop" to "🏪",
    )

    private val emojiWordsHi: Map<String, String> = linkedMapOf(
        "प्यार" to "❤️", "खुशी" to "😊", "धन्यवाद" to "🙏", "शुक्रिया" to "🙏",
        "भाई" to "🤝", "दोस्त" to "🤝", "घर" to "🏠", "भारत" to "🇮🇳",
        "चाय" to "🍵", "खाना" to "🍲", "गाना" to "🎵", "फूल" to "🌸",
        "बारिश" to "🌧️", "सूरज" to "☀️", "चाँद" to "🌙", "आग" to "🔥",
        "पैसा" to "💰", "फोन" to "📱", "किताब" to "📚", "क्रिकेट" to "🏏",
        "जन्मदिन" to "🎂", "बधाई" to "🎉", "नमस्ते" to "🙏", "माँ" to "❤️",
        "पिता" to "❤️", "बहन" to "❤️", "परिवार" to "👨‍👩‍👧", "शादी" to "💍",
        "दीवाली" to "🪔", "होली" to "🎨", "त्योहार" to "🎉", "मिठाई" to "🍬",
        "गाड़ी" to "🚗", "रेल" to "🚆", "स्कूल" to "🏫", "काम" to "💼",
        "समय" to "⏰", "रात" to "🌙", "सुबह" to "🌅", "शाम" to "🌇",
        "दिल" to "❤️", "हंसी" to "😂", "आंसू" to "😢", "गुस्सा" to "😠",
    )

    // ---- case handling -------------------------------------------------------

    /**
     * Match the typed case: hel->hello, Hel->Hello, HEL->HELLO.
     * Stored-cased words (I'm, India, Delhi) keep their own case
     * unless the query is ALL CAPS. Hindi has no case.
     */
    private fun applyCase(stored: String, query: String, hindi: Boolean): String {
        if (hindi) return stored
        val letters = query.filter { it.isLetter() }
        if (letters.length >= 2 && letters.all { it.isUpperCase() }) {
            return stored.uppercase()
        }
        val storedCased = stored.any { it.isUpperCase() }
        if (storedCased) return stored
        return if (query.firstOrNull()?.isUpperCase() == true) {
            stored.replaceFirstChar { it.uppercaseChar() }
        } else {
            stored
        }
    }

    // ---- suggestions ---------------------------------------------------------

    /**
     * Up to 3 plain slots for the word being typed. Empty word is
     * handled by [nextWord]; this is for a word in progress.
     */
    fun suggest(word: String, hindi: Boolean): List<Item> {
        if (word.isEmpty()) return nextWord(null, hindi, sentenceStart = true)
        val dict = if (hindi) hi else en
        val userWords = if (hindi) userWordsHi else userWordsEn
        val needle = if (hindi) word else word.lowercase()
        val out = mutableListOf<Item>()
        val seen = HashSet<String>()

        fun add(stored: String) {
            val text = applyCase(stored, word, hindi)
            if (seen.add(text.lowercase())) out += Item(text)
        }

        // 1) Exact word (or contraction alias) first.
        val exactWord = dict.exact[needle] ?: dict.alias[needle]
        val singleCapital = word.length == 1 && word[0].isUpperCase()
        if (exactWord != null && (needle.length >= 2 || singleCapital)) {
            add(exactWord)
        }

        // 2) Learned words with this prefix, most used first — the
        //    user's own names and Hinglish beat the dictionary.
        if (userWords.isNotEmpty()) {
            userWords.entries
                .filter { it.key.lowercase().startsWith(needle) }
                .sortedByDescending { it.value }
                .forEach { if (out.size < 3) add(it.key) }
        }

        // 3) Prefix completions in frequency order (bucket scan).
        val bucket = if (needle.length >= 2) {
            dict.byTwo[needle.take(2)].orEmpty()
        } else {
            dict.byFirst[needle.take(1)].orEmpty()
        }
        for (candidate in bucket) {
            if (out.size >= 3) break
            val lower = candidate.lowercase()
            if (lower == needle) continue
            if (lower.startsWith(needle)) add(candidate)
        }

        // 4) Typo fixes (edit distance 1) only if slots are empty.
        if (!hindi && out.size < 3 && needle.length >= 3) {
            for (candidate in fuzzyMatches(needle, dict)) {
                if (out.size >= 3) break
                add(candidate)
            }
        }

        // 5) Emoji for the exact word typed — third slot, words first.
        val emoji = (if (hindi) emojiWordsHi else emojiWords)[needle]
        if (emoji != null) {
            val emojiItem = Item(emoji, isEmoji = true)
            when {
                out.size >= 3 -> out[2] = emojiItem
                out.size == 2 -> out += emojiItem
                out.size == 1 -> {
                    // Keep the emoji in the third slot even when
                    // there is only the exact word before it.
                    out += Item("")
                    out += emojiItem
                }
                else -> out += emojiItem
            }
        }
        return out.take(3)
    }

    // ---- autocorrect (v5) ----------------------------------------------------
    // Gate (pattern studied in Runeboard/Habib, MIT — our own code):
    // few corrections, but trustworthy ones. A correction must be a
    // contraction alias (dont -> don't, im -> I'm) or one edit away
    // (insert / delete / transpose / neighbouring-key substitution)
    // from a reasonably common word (rank <= 6000). Substitution by
    // a far-away key never autocorrects, so a name like "gonda"
    // (d is not next to n) is left alone.

    private val qwertyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

    private fun keysAdjacent(a: Char, b: Char): Boolean {
        if (a == b) return true
        fun pos(c: Char): Pair<Int, Int>? {
            qwertyRows.forEachIndexed { row, letters ->
                val col = letters.indexOf(c)
                if (col >= 0) return row to col
            }
            return null
        }
        val pa = pos(a) ?: return false
        val pb = pos(b) ?: return false
        return kotlin.math.abs(pa.first - pb.first) <= 1 &&
            kotlin.math.abs(pa.second - pb.second) <= 1
    }

    /** One-edit test where a substitution must hit a neighbouring key. */
    private fun isAutocorrectEdit(typed: String, candidate: String): Boolean {
        if (typed == candidate) return false
        val la = typed.length
        val lb = candidate.length
        if (kotlin.math.abs(la - lb) > 1) return false
        if (la == lb) {
            val diffs = (0 until la).filter { typed[it] != candidate[it] }
            return when (diffs.size) {
                1 -> keysAdjacent(typed[diffs[0]], candidate[diffs[0]])
                2 -> {
                    val i = diffs[0]
                    val j = diffs[1]
                    j == i + 1 && typed[i] == candidate[j] && typed[j] == candidate[i]
                }
                else -> false
            }
        }
        if (lb < la) {
            // Candidate shorter = a typed letter would be deleted.
            // Only allow deleting a doubled letter (helllo -> hello):
            // deleting a first/last letter is how names get eaten
            // (sonam -> sona, adress -> dress, swin -> win).
            var i = 0
            while (i < lb && typed[i] == candidate[i]) i++
            val deleted = typed[i]
            val doubled = (i > 0 && typed[i - 1] == deleted) ||
                (i + 1 < la && typed[i + 1] == deleted)
            return doubled && editDistanceAtMostOne(typed, candidate)
        }
        return editDistanceAtMostOne(typed, candidate)
    }

    /**
     * The word space would turn [word] into, or null. Caller (the
     * service) applies the context gates: no Hindi, no secure/email
     * field, no incognito, no ALL-CAPS, no mid-sentence capital, no
     * apostrophe, learned words (count >= 2) never corrected.
     */
    fun correctionFor(word: String): String? {
        val needle = word.lowercase()
        if (needle.contains('\'')) return null
        if (en.exact.containsKey(needle)) return null
        // Contraction alias first: dont -> don't, im -> I'm.
        en.alias[needle]?.let { return applyCase(it, word, hindi = false) }
        if (needle.length < 3) return null
        var best: String? = null
        var bestScore = Int.MAX_VALUE
        for (len in needle.length - 1..needle.length + 1) {
            for (candidate in en.byLength[len].orEmpty()) {
                val lower = candidate.lowercase()
                if (lower == needle) continue
                val rank = en.rank[lower] ?: Int.MAX_VALUE
                if (rank > 6000) continue
                // A shorter candidate means deleting a typed letter.
                // Penalise it 4x: plain rank turned adress into
                // "dress" (not address), swin into "win" (not swim)
                // and the name sonam into "sona".
                val score = if (lower.length < needle.length) rank * 4 else rank
                if (score >= bestScore) continue
                if (isAutocorrectEdit(needle, lower)) {
                    best = candidate
                    bestScore = score
                }
            }
        }
        return best?.let { applyCase(it, word, hindi = false) }
    }

    /**
     * Strip slots while typing (v5): [typed] [best] [second].
     * When autocorrect will fire on space, the centre slot is the
     * correction (underlined) and the left slot is the raw typed
     * word — tapping it keeps the word exactly as typed.
     */
    fun strip(word: String, hindi: Boolean, autocorrect: Boolean): List<Item> {
        if (word.isEmpty()) return nextWord(null, hindi, sentenceStart = true)
        val correction = if (autocorrect && !hindi) correctionFor(word) else null
        val base = suggest(word, hindi)
        if (correction != null) {
            val others = base.filter {
                !it.text.equals(correction, ignoreCase = true) &&
                    !it.text.equals(word, ignoreCase = true) &&
                    it.text.isNotEmpty()
            }
            val out = mutableListOf(
                Item(word, isRaw = true),
                Item(correction, isCorrection = true),
            )
            others.firstOrNull()?.let { out += it }
            return out.take(3)
        }
        val exact = isKnownWord(word, hindi)
        if (!exact && base.isNotEmpty()) {
            // Not a known word yet: raw typed word on the left,
            // completions after it. Emoji keeps the third slot.
            val words = base.filter { !it.isEmoji && it.text.isNotEmpty() }
            val emoji = base.firstOrNull { it.isEmoji }
            val out = mutableListOf(Item(word, isRaw = true))
            words.take(2).forEach { out += it }
            if (emoji != null && out.size < 3) out += emoji
            else if (emoji != null && out.size == 3 && words.size <= 1) out[2] = emoji
            return out.take(3)
        }
        return base
    }

    /**
     * Next-word prediction for an empty current word (after a space
     * or at field start). [prevWord] is the word before the cursor,
     * or null at a sentence/field start -> plain starters.
     */
    fun nextWord(prevWord: String?, hindi: Boolean, sentenceStart: Boolean): List<Item> {
        val starters = if (hindi) startersHi else startersEn
        if (prevWord.isNullOrBlank() || sentenceStart) {
            return starters.map { Item(it) }
        }
        val dict = if (hindi) hi else en
        val userBigrams = if (hindi) userBigramsHi else userBigramsEn
        val key = if (hindi) prevWord else prevWord.lowercase()
        val out = mutableListOf<Item>()
        val seen = HashSet<String>()
        // The user's own bigrams outrank the built-in table.
        userBigrams[key]?.entries
            ?.sortedByDescending { it.value }
            ?.forEach { (next, _) ->
                if (out.size < 3 && seen.add(next.lowercase())) out += Item(next)
            }
        dict.bigrams[key]?.forEach { next ->
            if (out.size < 3 && seen.add(next.lowercase())) {
                out += Item(next) // next word keeps its stored case (am, not Am)
            }
        }
        if (out.isEmpty()) return starters.map { Item(it) }
        // Fill any empty slot with starters so the strip stays full.
        for (starter in starters) {
            if (out.size >= 3) break
            if (seen.add(starter.lowercase())) out += Item(starter)
        }
        return out.take(3)
    }

    // ---- fuzzy (edit distance 1) --------------------------------------------

    private var fuzzyCacheQuery: String = ""
    private var fuzzyCacheResult: List<String> = emptyList()

    private fun fuzzyMatches(needle: String, dict: Dict): List<String> {
        if (needle == fuzzyCacheQuery) return fuzzyCacheResult
        val bucket = dict.byFirst[needle.take(1)].orEmpty()
        val matches = bucket.filter { candidate ->
            val lower = candidate.lowercase()
            lower != needle && editDistanceAtMostOne(needle, lower)
        }
        fuzzyCacheQuery = needle
        fuzzyCacheResult = matches
        return matches
    }

    /** Bounded Levenshtein: true iff distance <= 1 (incl. transpose). */
    private fun editDistanceAtMostOne(a: String, b: String): Boolean {
        if (a == b) return true
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1) return false
        if (la == lb) {
            var firstDiff = -1
            var diffs = 0
            for (i in 0 until la) {
                if (a[i] != b[i]) {
                    diffs++
                    if (diffs == 1) {
                        firstDiff = i
                    } else if (diffs == 2) {
                        // Transpose of neighbours still counts as one edit.
                        val transposed = i == firstDiff + 1 &&
                            a[firstDiff] == b[i] && a[i] == b[firstDiff]
                        if (!transposed) return false
                    } else {
                        return false
                    }
                }
            }
            return diffs <= 2
        }
        // One insertion/deletion: walk both, skip one char in longer.
        val short = if (la < lb) a else b
        val long = if (la < lb) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < short.length && j < long.length) {
            if (short[i] == long[j]) {
                i++; j++
            } else {
                if (skipped) return false
                skipped = true
                j++
            }
        }
        return true
    }

    // ---- next-letter hitbox boost -------------------------------------------

    /**
     * Next-letter probabilities for the word being typed, from the
     * same offline dictionary bucket: for every dictionary word
     * that starts with [word], count the letter that comes next.
     * The keyboard gives likely next letters a slightly bigger
     * invisible hitbox (up to +16%). Returns lowercase letter ->
     * boost in 0..0.16.
     */
    fun nextLetterBoost(word: String, hindi: Boolean): Map<Char, Float> {
        if (word.isEmpty()) return emptyMap()
        val dict = if (hindi) hi else en
        val needle = if (hindi) word else word.lowercase()
        val bucket = if (needle.length >= 2) {
            dict.byTwo[needle.take(2)].orEmpty()
        } else {
            dict.byFirst[needle.take(1)].orEmpty()
        }
        val counts = mutableMapOf<Char, Int>()
        var total = 0
        for (candidate in bucket) {
            val lower = candidate.lowercase()
            if (lower.length > needle.length && lower.startsWith(needle)) {
                val next = lower[needle.length]
                counts[next] = (counts[next] ?: 0) + 1
                total++
            }
        }
        if (total == 0) return emptyMap()
        return counts.mapValues { (_, count) -> 0.16f * count / total }
    }
}
