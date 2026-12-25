package com.atollixglobal.inkkeys

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * All InkKeys state lives in one SharedPreferences file on the phone.
 * No account, no sync, no network — by design.
 */
object Prefs {
    private const val FILE = "inkkeys_prefs"

    const val KEY_THEME = "theme"
    const val KEY_SOUND = "sound"
    const val KEY_HAPTICS = "haptics" // v1 boolean, migrated to KEY_VIB_LEVEL
    const val KEY_EMOJI = "emoji" // v1 boolean, migrated to KEY_SUGGESTIONS
    const val KEY_TAPMAP = "tapmap"
    const val KEY_HEIGHT = "height_percent"
    const val KEY_VIB_LEVEL = "vib_level"
    const val KEY_SUGGESTIONS = "suggestions"
    const val KEY_AUTOCAP = "autocap"
    const val KEY_DBL_SPACE = "dbl_space"
    const val KEY_NUM_ROW = "num_row"
    const val KEY_ONE_HAND = "one_hand"
    const val KEY_ONE_HAND_SIDE = "one_hand_side"
    const val KEY_LANGUAGE = "language"
    const val KEY_AUTOCORRECT = "autocorrect"
    const val KEY_SWIPE = "swipe_typing"
    // Public so the IME's preference listener can tell its own internal
    // writes (tap map, clip history, recent emoji) apart from real
    // settings changes and skip the full reload for them.
    const val KEY_TAP_DOTS = "tap_dots"
    const val KEY_TAP_BIAS = "tap_bias"
    // One-time "Tap Map is learning" toast flag (shown after 50 taps).
    const val KEY_TAPMAP_TOAST = "tapmap_toast_shown"
    const val KEY_RECENT_EMOJI = "recent_emoji"
    const val KEY_CLIP_HISTORY = "clip_history"
    // Learned words / bigrams (personal dictionary, on-device only).
    const val KEY_USER_WORDS = "user_words"
    const val KEY_USER_BIGRAMS = "user_bigrams"

    const val LANG_EN = "en"
    const val LANG_HI = "hi"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    data class Settings(
        val themeId: String = "cream",
        val heightPercent: Int = 100,
        /** 0 Off, 1 Light, 2 Medium, 3 Strong. */
        val vibLevel: Int = 2,
        val sound: Boolean = true,
        val suggestions: Boolean = true,
        val autoCap: Boolean = true,
        val doubleSpace: Boolean = true,
        val numberRow: Boolean = false,
        val oneHand: Boolean = false,
        val oneHandSide: String = "right",
        val tapMap: Boolean = true,
        val language: String = LANG_EN,
        val autocorrect: Boolean = true,
        val swipeTyping: Boolean = true,
    )

    fun settings(context: Context): Settings {
        val p = prefs(context)
        // v1 migration: boolean haptics/emoji become the v2 settings.
        val vib = if (p.contains(KEY_VIB_LEVEL)) {
            p.getInt(KEY_VIB_LEVEL, 2)
        } else if (p.getBoolean(KEY_HAPTICS, true)) 2 else 0
        val sugg = if (p.contains(KEY_SUGGESTIONS)) {
            p.getBoolean(KEY_SUGGESTIONS, true)
        } else {
            p.getBoolean(KEY_EMOJI, true)
        }
        return Settings(
            themeId = p.getString(KEY_THEME, "cream") ?: "cream",
            heightPercent = p.getInt(KEY_HEIGHT, 100).coerceIn(85, 115),
            vibLevel = vib.coerceIn(0, 3),
            sound = p.getBoolean(KEY_SOUND, true),
            suggestions = sugg,
            autoCap = p.getBoolean(KEY_AUTOCAP, true),
            doubleSpace = p.getBoolean(KEY_DBL_SPACE, true),
            numberRow = p.getBoolean(KEY_NUM_ROW, false),
            oneHand = p.getBoolean(KEY_ONE_HAND, false),
            oneHandSide = p.getString(KEY_ONE_HAND_SIDE, "right") ?: "right",
            tapMap = p.getBoolean(KEY_TAPMAP, true),
            language = p.getString(KEY_LANGUAGE, LANG_EN) ?: LANG_EN,
            autocorrect = p.getBoolean(KEY_AUTOCORRECT, true),
            swipeTyping = p.getBoolean(KEY_SWIPE, true),
        )
    }

    /**
     * Typed putter. v1 silently dropped Int/Float values — that bug is
     * fixed here, and an unknown type now fails loudly instead of
     * pretending to save.
     */
    fun put(context: Context, key: String, value: Any) {
        val e = prefs(context).edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is String -> e.putString(key, value)
            is Int -> e.putInt(key, value)
            is Long -> e.putLong(key, value)
            is Float -> e.putFloat(key, value)
            else -> throw IllegalArgumentException("Unsupported pref type: ${value.javaClass}")
        }
        e.apply()
    }

    // ---- Recent emoji ------------------------------------------------------
    // Last picked emoji first, deduped, max 24. On-device only.

    private const val MAX_RECENT = 24

    fun recentEmoji(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_RECENT_EMOJI, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addRecentEmoji(context: Context, emoji: String): List<String> {
        val next = (listOf(emoji) + recentEmoji(context).filter { it != emoji })
            .take(MAX_RECENT)
        prefs(context).edit()
            .putString(KEY_RECENT_EMOJI, JSONArray(next).toString())
            .apply()
        return next
    }

    // ---- Clipboard history -------------------------------------------------
    // Max 12 items, newest first, deduped. Captured only while the
    // keyboard is open in a non-password field (enforced by the service);
    // sensitive clips flagged by password managers are never stored.
    // Everything stays in this app's storage on this phone.

    data class ClipItem(val text: String, val timeMs: Long, val pinned: Boolean = false)

    private const val MAX_CLIPS = 12

    /**
     * History items are capped at this length. A huge copied text (say
     * a 1 MB document) must not land in SharedPreferences JSON and get
     * re-parsed on every reload; pasting it still works from the
     * system clipboard, it just is not kept in history.
     */
    const val MAX_CLIP_CHARS = 4_000

    fun clipHistory(context: Context): List<ClipItem> {
        val raw = prefs(context).getString(KEY_CLIP_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ClipItem(o.getString("t"), o.optLong("ts", 0L), o.optBoolean("pin", false))
            }.filter { it.text.length <= MAX_CLIP_CHARS }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveClips(context: Context, items: List<ClipItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("t", it.text).put("ts", it.timeMs).put("pin", it.pinned)) }
        prefs(context).edit().putString(KEY_CLIP_HISTORY, arr.toString()).apply()
    }

    /** Returns the new history, or null if nothing changed. */
    fun addClip(context: Context, text: String): List<ClipItem>? {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > MAX_CLIP_CHARS) return null
        val current = clipHistory(context)
        if (current.firstOrNull { !it.pinned }?.text == clean) return null
        val wasPinned = current.firstOrNull { it.text == clean }?.pinned ?: false
        val merged = listOf(ClipItem(clean, System.currentTimeMillis(), wasPinned)) +
            current.filter { it.text != clean }
        // Pinned clips are never pushed out by newer copies.
        val pinned = merged.filter { it.pinned }
        val next = pinned + merged.filter { !it.pinned }.take((MAX_CLIPS - pinned.size).coerceAtLeast(0))
        saveClips(context, next)
        return next
    }

    fun deleteClip(context: Context, text: String): List<ClipItem> {
        val next = clipHistory(context).filter { it.text != text }
        saveClips(context, next)
        return next
    }

    /** Clear keeps pinned clips — that is what pinning means. */
    fun clearClips(context: Context) {
        val pinned = clipHistory(context).filter { it.pinned }
        if (pinned.isEmpty()) {
            prefs(context).edit().remove(KEY_CLIP_HISTORY).apply()
        } else {
            saveClips(context, pinned)
        }
    }

    fun togglePinClip(context: Context, text: String): List<ClipItem> {
        val next = clipHistory(context)
            .map { if (it.text == text) it.copy(pinned = !it.pinned) else it }
            .sortedByDescending { it.pinned }
        saveClips(context, next)
        return next
    }

    // ---- Tap Map -----------------------------------------------------------
    // A dot is one real tap: normalized position inside the keyboard area
    // plus the key that was chosen. Only the last MAX_DOTS are kept, and
    // only on this phone. Password fields never record taps.

    data class TapDot(val x: Float, val y: Float, val key: String)

    const val MAX_DOTS = 80

    fun tapDots(context: Context): List<TapDot> {
        val raw = prefs(context).getString(KEY_TAP_DOTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TapDot(o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getString("k"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Per-key learned bias: the average offset (in fractions of a key width)
     * between where the user taps and the key centre. Borderline taps are
     * resolved toward the key whose shifted centre is nearest; the shift
     * itself is capped at 15% of a key when applied (see KeyboardUi).
     */
    data class Bias(var dx: Float = 0f, var dy: Float = 0f, var count: Int = 0)

    fun tapBias(context: Context): MutableMap<String, Bias> {
        val raw = prefs(context).getString(KEY_TAP_BIAS, null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Bias>()
            obj.keys().forEach { k ->
                val o = obj.getJSONObject(k)
                map[k] = Bias(
                    o.getDouble("dx").toFloat(),
                    o.getDouble("dy").toFloat(),
                    o.getInt("n"),
                )
            }
            map
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    /**
     * Update [cache] in place (EMA) only — no disk write. Persisting on
     * every keypress (JSON serialize + preference-listener reloads)
     * caused typing jank; the service batches writes through
     * [saveTapMap] instead.
     */
    fun updateBias(
        cache: MutableMap<String, Bias>,
        key: String,
        dxFrac: Float,
        dyFrac: Float,
    ) {
        val b = cache.getOrPut(key) { Bias() }
        // Exponential moving average: recent taps matter more, one wild
        // tap cannot poison the map.
        val alpha = 0.12f
        b.dx += (dxFrac.coerceIn(-0.6f, 0.6f) - b.dx) * alpha
        b.dy += (dyFrac.coerceIn(-0.6f, 0.6f) - b.dy) * alpha
        b.count += 1
    }

    /** Persist bias + dots together in one editor apply. */
    fun saveTapMap(
        context: Context,
        cache: Map<String, Bias>,
        dots: List<TapDot>,
        commit: Boolean = false,
    ) {
        val obj = JSONObject()
        cache.forEach { (k, v) ->
            obj.put(k, JSONObject().put("dx", v.dx.toDouble()).put("dy", v.dy.toDouble()).put("n", v.count))
        }
        val arr = JSONArray()
        dots.takeLast(MAX_DOTS).forEach { d ->
            arr.put(JSONObject().put("x", d.x.toDouble()).put("y", d.y.toDouble()).put("k", d.key))
        }
        val editor = prefs(context).edit()
            .putString(KEY_TAP_BIAS, obj.toString())
            .putString(KEY_TAP_DOTS, arr.toString())
        // commit() when the keyboard is going away, so Settings opened
        // right after typing never reads a stale "0 taps".
        if (commit) editor.commit() else editor.apply()
    }

    fun clearTapMap(context: Context) {
        prefs(context).edit().remove(KEY_TAP_DOTS).remove(KEY_TAP_BIAS).apply()
    }

    // ---- Learned words (personal dictionary) -------------------------------
    // Words the user actually types, counted on this phone only.
    // Never learned from password/email/URL fields or incognito
    // (enforced by the service). Caps keep the JSON small: the
    // least-used entries are dropped first.

    const val MAX_USER_WORDS = 500
    const val MAX_USER_BIGRAMS = 800

    /** "en:word" / "hi:word" -> count, so one map serves both languages. */
    fun userWords(context: Context): Map<String, Int> {
        val raw = prefs(context).getString(KEY_USER_WORDS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Int>()
            obj.keys().forEach { k -> map[k] = obj.getInt(k) }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** "en:prev" -> (next -> count). */
    fun userBigrams(context: Context): Map<String, Map<String, Int>> {
        val raw = prefs(context).getString(KEY_USER_BIGRAMS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, MutableMap<String, Int>>()
            obj.keys().forEach { k ->
                val inner = obj.getJSONObject(k)
                val nexts = mutableMapOf<String, Int>()
                inner.keys().forEach { n -> nexts[n] = inner.getInt(n) }
                map[k] = nexts
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun userWordCount(context: Context): Int = userWords(context).size

    /**
     * Learn one finished word and, when known, the word before it.
     * Returns the fresh maps so the service can hand them straight
     * to Suggestions without re-reading prefs.
     */
    fun learnWord(
        context: Context,
        hindi: Boolean,
        word: String,
        prevWord: String?,
    ): Pair<Map<String, Int>, Map<String, Map<String, Int>>> {
        val lang = if (hindi) LANG_HI else LANG_EN
        val clean = word.trim()
        val words = userWords(context).toMutableMap()
        if (clean.length >= 2) {
            val key = "$lang:$clean"
            words[key] = (words[key] ?: 0) + 1
            if (words.size > MAX_USER_WORDS) {
                val keep = words.entries.sortedByDescending { it.value }
                    .take(MAX_USER_WORDS).map { it.key }.toSet()
                words.keys.retainAll(keep)
            }
        }
        val bigrams = userBigrams(context)
            .mapValues { it.value.toMutableMap() }.toMutableMap()
        val prev = prevWord?.trim().orEmpty()
        if (prev.length >= 1 && clean.length >= 2) {
            val key = "$lang:${if (hindi) prev else prev.lowercase()}"
            val nexts = bigrams.getOrPut(key) { mutableMapOf() }
            nexts[clean] = (nexts[clean] ?: 0) + 1
            val totalPairs = bigrams.values.sumOf { it.size }
            if (totalPairs > MAX_USER_BIGRAMS) {
                // Drop the least-used prev entries until under the cap.
                val sorted = bigrams.entries
                    .sortedByDescending { entry -> entry.value.values.maxOrNull() ?: 0 }
                var pairs = 0
                val keep = mutableSetOf<String>()
                for (entry in sorted) {
                    if (pairs + entry.value.size > MAX_USER_BIGRAMS) continue
                    keep += entry.key
                    pairs += entry.value.size
                }
                bigrams.keys.retainAll(keep)
            }
        }
        val wordsObj = JSONObject()
        words.forEach { (k, v) -> wordsObj.put(k, v) }
        val bigramsObj = JSONObject()
        bigrams.forEach { (k, nexts) ->
            val inner = JSONObject()
            nexts.forEach { (n, c) -> inner.put(n, c) }
            bigramsObj.put(k, inner)
        }
        prefs(context).edit()
            .putString(KEY_USER_WORDS, wordsObj.toString())
            .putString(KEY_USER_BIGRAMS, bigramsObj.toString())
            .apply()
        return words to bigrams
    }

    /** Add [extra] counts to one learned word (autocorrect undo: +2). */
    fun boostUserWord(context: Context, hindi: Boolean, word: String, extra: Int) {
        val lang = if (hindi) LANG_HI else LANG_EN
        val words = userWords(context).toMutableMap()
        val key = "$lang:${word.trim()}"
        words[key] = (words[key] ?: 0) + extra
        val obj = JSONObject()
        words.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString(KEY_USER_WORDS, obj.toString()).apply()
    }

    fun deleteUserWord(context: Context, key: String) {
        val words = userWords(context).toMutableMap()
        words.remove(key)
        val obj = JSONObject()
        words.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString(KEY_USER_WORDS, obj.toString()).apply()
    }

    fun clearUserWords(context: Context) {
        prefs(context).edit()
            .remove(KEY_USER_WORDS)
            .remove(KEY_USER_BIGRAMS)
            .apply()
    }
}
