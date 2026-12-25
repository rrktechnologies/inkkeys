package com.atollixglobal.inkkeys.ime

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Glide (swipe) typing decoder, written for InkKeys.
 *
 * The design follows the pattern studied in Runeboard (MIT
 * License) — see README attribution — but every line here is our
 * own implementation for our dictionary and layout:
 *
 *  1. The finger trail is resampled to a fixed 64 points by arc
 *     length, so a slow drag and a fast flick have the same shape.
 *  2. Points are paired into 32 steps. At each step every letter
 *     key earns a Gaussian emission score from its distance to the
 *     trail point (no softmax — that would let short words win).
 *  3. A beam search (width 64) walks the dictionary trie: at each
 *     step a state may "stay" (this part of the trail is not a new
 *     letter, small penalty) or "advance" along a trie edge to the
 *     next letter. A word must cover the whole trail, so half a
 *     word cannot win. Frequency and learned-word bonuses break
 *     ties at the end.
 *  4. If the beam finds nothing, a letter-crossing fallback matches
 *     the crossed-letter sequence as a subsequence (first and last
 *     letters anchored), so a swipe is never empty.
 *
 * Coordinates are in key-grid units (x in letter pitches, y in row
 * heights) supplied by the UI, so the decoder knows nothing about
 * pixels or screen size.
 */
object Glide {

    data class Pt(val x: Float, val y: Float)

    private class Node {
        val children = HashMap<Char, Node>()
        var word: String? = null
        var rank: Int = Int.MAX_VALUE
        var learned: Boolean = false
    }

    private var trieRoot: Node? = null
    private var trieKey: Int = 0

    private fun trie(words: List<String>, learned: Map<String, Int>): Node {
        val key = words.size * 31 + learned.size * 7 +
            (words.firstOrNull()?.hashCode() ?: 0) +
            learned.keys.sumOf { it.hashCode() }
        trieRoot?.let { if (key == trieKey) return it }
        val root = Node()
        words.forEachIndexed { index, stored ->
            val w = stored.lowercase().replace("'", "")
            if (w.length < 2 || !w.all { it in 'a'..'z' }) return@forEachIndexed
            var node = root
            for (c in w) node = node.children.getOrPut(c) { Node() }
            if (node.word == null || index < node.rank) {
                node.word = stored
                node.rank = index
            }
        }
        for ((stored, count) in learned) {
            if (count < 1) continue
            val w = stored.lowercase().replace("'", "")
            if (w.length < 2 || !w.all { it in 'a'..'z' }) continue
            var node = root
            for (c in w) node = node.children.getOrPut(c) { Node() }
            if (node.word == null) {
                node.word = stored
                node.rank = words.size
            }
            node.learned = true
        }
        trieRoot = root
        trieKey = key
        return root
    }

    /** Resample a raw trail to [count] points spaced by arc length. */
    fun resample(points: List<Pt>, count: Int = 64): List<Pt> {
        if (points.size < 2) return points
        val lengths = FloatArray(points.size)
        var total = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            total += sqrt(dx * dx + dy * dy)
            lengths[i] = total
        }
        if (total <= 0f) return List(count) { points.first() }
        val out = ArrayList<Pt>(count)
        var seg = 1
        for (i in 0 until count) {
            val target = total * i / (count - 1)
            while (seg < points.size - 1 && lengths[seg] < target) seg++
            val segLen = lengths[seg] - lengths[seg - 1]
            val t = if (segLen > 0f) (target - lengths[seg - 1]) / segLen else 0f
            out += Pt(
                points[seg - 1].x + (points[seg].x - points[seg - 1].x) * t,
                points[seg - 1].y + (points[seg].y - points[seg - 1].y) * t,
            )
        }
        return out
    }

    private class Beam(val node: Node, val score: Double, val letters: Int)

    /**
     * Decode a trail. [centers] maps each letter to its key centre
     * in grid units; [crossed] is the sequence of letters whose key
     * centres the finger passed near (fallback + anchor check).
     * Returns up to 5 candidate words, best first.
     */
    fun decode(
        trail: List<Pt>,
        centers: Map<Char, Pt>,
        crossed: String,
        words: List<String>,
        learned: Map<String, Int>,
    ): List<String> {
        if (trail.size < 2 || centers.isEmpty()) return emptyList()
        val root = trie(words, learned)
        val sampled = resample(trail, 64)
        // 32 steps: every second resampled point.
        val steps = (0 until 32).map { sampled[it * 2] }

        val sigma = 0.30
        fun emission(letter: Char, p: Pt): Double {
            val c = centers[letter] ?: return -6.0
            val dx = (p.x - c.x).toDouble()
            val dy = (p.y - c.y).toDouble()
            val d2 = dx * dx + dy * dy
            return -minOf(d2 / (2 * sigma * sigma), 6.0)
        }

        // 0.40, not 0.28: at 0.28 short words win too often
        // (welcome -> "we", birthday -> "busy" on synthetic trails).
        val stayPenalty = 0.40
        val beamWidth = 64
        // Step 0: the first letter must be taken (anchor at start).
        var beam: List<Beam> = root.children.map { (letter, node) ->
            Beam(node, emission(letter, steps[0]), 1)
        }.sortedByDescending { it.score }.take(beamWidth)

        for (step in 1 until steps.size) {
            val p = steps[step]
            val next = HashMap<Node, Beam>()
            fun offer(candidate: Beam) {
                val old = next[candidate.node]
                if (old == null || candidate.score > old.score) {
                    next[candidate.node] = candidate
                }
            }
            for (state in beam) {
                // Stay: this trail segment is not a new letter.
                offer(Beam(state.node, state.score - stayPenalty, state.letters))
                // Advance along every trie edge.
                for ((letter, child) in state.node.children) {
                    offer(
                        Beam(
                            child,
                            state.score + emission(letter, p),
                            state.letters + 1,
                        ),
                    )
                }
            }
            beam = next.values.sortedByDescending { it.score }.take(beamWidth)
            if (beam.isEmpty()) break
        }

        val total = words.size.coerceAtLeast(1)
        val results = beam.mapNotNull { state ->
            val word = state.node.word ?: return@mapNotNull null
            if (state.letters < 2) return@mapNotNull null
            // Frequency bonus: common words win close calls.
            val freq = (total - state.node.rank).coerceAtLeast(1)
            var score = state.score + 0.12 * ln(freq.toDouble() + 1.0)
            if (state.node.learned) score += 1.2
            // Last-letter anchor: the trail should end near the
            // word's last letter.
            val last = word.lowercase().replace("'", "").lastOrNull()
            if (last != null && crossed.isNotEmpty() && last == crossed.last()) {
                score += 0.6
            }
            word to score
        }.sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.lowercase() }
            .take(5)

        if (results.isNotEmpty()) return results
        return crossingFallback(crossed, words, learned)
    }

    /**
     * Letter-crossing fallback: a word matches when its letters are
     * a subsequence of the crossed sequence, first and last letters
     * anchored exactly. Doubled letters need only one crossing
     * ("helo" can still mean "hello").
     */
    fun crossingFallback(
        crossed: String,
        words: List<String>,
        learned: Map<String, Int>,
    ): List<String> {
        val path = crossed.lowercase()
        if (path.length < 2) return emptyList()
        val scored = mutableListOf<Pair<String, Double>>()
        words.forEachIndexed { index, stored ->
            val w = stored.lowercase().replace("'", "")
            if (w.length < 2 || w.first() != path.first() || w.last() != path.last()) {
                return@forEachIndexed
            }
            // Collapse doubled letters for the subsequence test.
            val collapsed = buildString {
                for (c in w) if (isEmpty() || last() != c) append(c)
            }
            var i = 0
            for (c in path) {
                if (i < collapsed.length && collapsed[i] == c) i++
            }
            if (i == collapsed.length) {
                var score = -(path.length - collapsed.length).toDouble()
                score += 0.12 * ln((words.size - index).coerceAtLeast(1).toDouble())
                if ((learned[stored] ?: 0) >= 1) score += 1.2
                scored += stored to score
            }
        }
        return scored.sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.lowercase() }
            .take(5)
    }

    /** Gaussian helper kept for tuning/tests. */
    internal fun gaussian(distance: Double, sigma: Double): Double =
        exp(-distance * distance / (2 * sigma * sigma))
}
