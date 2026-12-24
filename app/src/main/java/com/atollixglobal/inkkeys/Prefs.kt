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
    const val KEY_HAPTICS = "haptics"
    const val KEY_EMOJI = "emoji"
    const val KEY_TAPMAP = "tapmap"
    private const val KEY_TAP_DOTS = "tap_dots"
    private const val KEY_TAP_BIAS = "tap_bias"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    data class Settings(
        val themeId: String = "cream",
        val sound: Boolean = true,
        val haptics: Boolean = true,
        val emoji: Boolean = true,
        val tapMap: Boolean = true,
    )

    fun settings(context: Context): Settings {
        val p = prefs(context)
        return Settings(
            themeId = p.getString(KEY_THEME, "cream") ?: "cream",
            sound = p.getBoolean(KEY_SOUND, true),
            haptics = p.getBoolean(KEY_HAPTICS, true),
            emoji = p.getBoolean(KEY_EMOJI, true),
            tapMap = p.getBoolean(KEY_TAPMAP, true),
        )
    }

    fun put(context: Context, key: String, value: Any) {
        val e = prefs(context).edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is String -> e.putString(key, value)
        }
        e.apply()
    }

    // ---- Tap Map -----------------------------------------------------------
    // A dot is one real tap: normalized position inside the keyboard area
    // plus the key that was chosen. Only the last MAX_DOTS are kept, and
    // only on this phone. Password fields never record taps.

    data class TapDot(val x: Float, val y: Float, val key: String)

    private const val MAX_DOTS = 240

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

    fun addTapDot(context: Context, dot: TapDot) {
        val dots = (tapDots(context) + dot).takeLast(MAX_DOTS)
        val arr = JSONArray()
        dots.forEach { d ->
            arr.put(JSONObject().put("x", d.x.toDouble()).put("y", d.y.toDouble()).put("k", d.key))
        }
        prefs(context).edit().putString(KEY_TAP_DOTS, arr.toString()).apply()
    }

    /**
     * Per-key learned bias: the average offset (in fractions of a key width)
     * between where the user taps and the key centre. Borderline taps are
     * resolved toward the key whose shifted centre is nearest.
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

    fun recordBias(context: Context, key: String, dxFrac: Float, dyFrac: Float) {
        val map = tapBias(context)
        val b = map.getOrPut(key) { Bias() }
        // Exponential moving average: recent taps matter more, one wild
        // tap cannot poison the map.
        val alpha = 0.12f
        b.dx += (dxFrac.coerceIn(-0.6f, 0.6f) - b.dx) * alpha
        b.dy += (dyFrac.coerceIn(-0.6f, 0.6f) - b.dy) * alpha
        b.count += 1
        val obj = JSONObject()
        map.forEach { (k, v) ->
            obj.put(k, JSONObject().put("dx", v.dx.toDouble()).put("dy", v.dy.toDouble()).put("n", v.count))
        }
        prefs(context).edit().putString(KEY_TAP_BIAS, obj.toString()).apply()
    }

    fun clearTapMap(context: Context) {
        prefs(context).edit().remove(KEY_TAP_DOTS).remove(KEY_TAP_BIAS).apply()
    }
}
