package com.atollixglobal.inkkeys.ime

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.atollixglobal.inkkeys.R
import kotlin.random.Random

/**
 * Original typewriter sounds, synthesized by us (no recordings):
 * a filtered noise strike + a falling body thock for the clack,
 * a deep wooden thock for space, struck-metal partials for the bell.
 * Played through SoundPool so fast typing never lags.
 */
class SoundPlayer(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val clack = pool.load(context, R.raw.clack, 1)
    private val clackBack = pool.load(context, R.raw.clack_back, 1)
    private val space = pool.load(context, R.raw.space, 1)
    private val bell = pool.load(context, R.raw.bell, 1)

    /** Slight rate variation so repeated letters never sound like a loop. */
    fun clack() = play(clack, 0.94f + Random.nextFloat() * 0.12f)

    /**
     * Pitched clack variants per action (mockup pitch map): shift higher,
     * 123/ABC lower, popup/suggestion in between. [scale] multiplies the
     * base rate; jitter stays so repeats never sound like a loop.
     */
    fun clack(scale: Float) = play(clack, (0.94f + Random.nextFloat() * 0.12f) * scale)
    fun backspace() = play(clackBack, 0.95f + Random.nextFloat() * 0.08f)
    fun space() = play(space, 0.97f + Random.nextFloat() * 0.06f)
    fun bell() = play(bell, 1f)

    private fun play(id: Int, rate: Float) {
        if (id != 0) pool.play(id, 0.9f, 0.9f, 1, 0, rate)
    }

    fun release() = pool.release()
}
