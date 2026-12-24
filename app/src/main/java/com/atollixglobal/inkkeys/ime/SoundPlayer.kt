package com.atollixglobal.inkkeys.ime

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.atollixglobal.inkkeys.R
import kotlin.random.Random

/**
 * Original typewriter sounds, synthesized by us (no recordings):
 * every clack is three layers — a typebar strike, a low platen body
 * thock and a mechanism tail of linkage ticks (~220 ms total) — in
 * five slightly different variants, like five typebars on one machine.
 * Space is a deep wooden thock, key release has its own soft tick,
 * and the margin bell rings at -3 dB so it never clips.
 *
 * Played through SoundPool so fast typing never lags. SoundPool
 * decodes asynchronously, so a tap that lands before its sample is
 * ready is kept pending and played the moment loading completes —
 * the first tap after the keyboard opens is never silent.
 */
class SoundPlayer(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private data class Pending(val id: Int, val volume: Float, val rate: Float)

    private val loaded = mutableSetOf<Int>()
    private val pending = ArrayDeque<Pending>()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loaded.add(sampleId)
                // Flush anything the user tapped while this sample was
                // still decoding (usually just the very first press).
                val ready = pending.filter { it.id == sampleId }
                pending.removeAll(ready)
                ready.forEach { pool.play(it.id, it.volume, it.volume, 1, 0, it.rate) }
            }
        }
    }

    private val clacks = listOf(
        pool.load(context, R.raw.clack1, 1),
        pool.load(context, R.raw.clack2, 1),
        pool.load(context, R.raw.clack3, 1),
        pool.load(context, R.raw.clack4, 1),
        pool.load(context, R.raw.clack5, 1),
    )
    private val clackBack = pool.load(context, R.raw.clack_back, 1)
    private val space = pool.load(context, R.raw.space, 1)
    private val releaseTick = pool.load(context, R.raw.release, 1)
    private val bell = pool.load(context, R.raw.bell, 1)

    private var lastClackIndex = -1

    /** Next clack variant — never the same typebar twice in a row. */
    private fun nextClack(): Int {
        var index = Random.nextInt(clacks.size)
        if (index == lastClackIndex) {
            index = (index + 1 + Random.nextInt(clacks.size - 1)) % clacks.size
        }
        lastClackIndex = index
        return clacks[index]
    }

    private fun jitter(): Float = 0.97f + Random.nextFloat() * 0.06f

    fun clack() = play(nextClack(), 0.92f, jitter())

    /**
     * Pitched clack variants per action (mockup pitch map): shift higher,
     * 123/ABC lower, popup/suggestion in between. [scale] multiplies the
     * base rate; variant rotation + small jitter stop any loop feel.
     */
    fun clack(scale: Float) = play(nextClack(), 0.92f, jitter() * scale)

    /** Softer clack for voice possessed typing (mic is listening). */
    fun clackSoft() = play(nextClack(), 0.45f, jitter())

    fun backspace() = play(clackBack, 0.9f, 0.96f + Random.nextFloat() * 0.07f)

    fun space() = play(space, 0.95f, 0.97f + Random.nextFloat() * 0.05f)

    /** The key coming back up — about a third of the press volume. */
    fun keyRelease() = play(releaseTick, 0.32f, 0.96f + Random.nextFloat() * 0.08f)

    fun bell() = play(bell, 0.9f, 1f)

    private fun play(id: Int, volume: Float, rate: Float) {
        if (id == 0) return
        if (id in loaded) {
            pool.play(id, volume, volume, 1, 0, rate)
        } else if (pending.size < 4) {
            // Sample still decoding: remember the press, play it on
            // load-complete instead of dropping it silently.
            pending.addLast(Pending(id, volume, rate))
        }
    }

    fun release() {
        pending.clear()
        pool.release()
    }
}
