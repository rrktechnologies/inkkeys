package com.atollixglobal.inkkeys.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atollixglobal.inkkeys.KbTheme
import com.atollixglobal.inkkeys.Prefs
import com.atollixglobal.inkkeys.ui.BackspaceIcon
import com.atollixglobal.inkkeys.ui.ClipboardIcon
import com.atollixglobal.inkkeys.ui.CursorLeftIcon
import com.atollixglobal.inkkeys.ui.CursorRightIcon
import com.atollixglobal.inkkeys.ui.EnterIcon
import com.atollixglobal.inkkeys.ui.GhostIcon
import com.atollixglobal.inkkeys.ui.MicIcon
import com.atollixglobal.inkkeys.ui.ShiftIcon
import com.atollixglobal.inkkeys.ui.SmileIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ToolbarAction {
    CLIPBOARD, EMOJI, VOICE, LANG, CURSOR_LEFT, CURSOR_RIGHT, RESIZE, SETTINGS,
    GHOST, INCOGNITO, NUMBER_ROW, THEME_CYCLE,
}

enum class VoiceState { IDLE, CONNECTING, LISTENING, PROCESSING }

data class KbCallbacks(
    val onKey: (KeyDef, Float, Float, Float, Float) -> Unit,
    /** Finger lifted off a key — the release tick lives here. */
    val onKeyRelease: (KeyDef) -> Unit,
    val onKeyRepeat: (KeyDef) -> Unit,
    val onAltPick: (String, KeyDef) -> Unit,
    val onPopupOpen: () -> Unit,
    val onSuggestion: (Suggestions.Item) -> Unit,
    val onEmojiPick: (String) -> Unit,
    val onToolbar: (ToolbarAction) -> Unit,
    val onResize: (Int) -> Unit,
    val onCursorStep: (Int) -> Unit,
    val onClipPaste: (Prefs.ClipItem) -> Unit,
    val onClipDelete: (Prefs.ClipItem) -> Unit,
    val onClipPasteLatest: () -> Unit,
    val onClipCopySelection: () -> Unit,
    val onClipClear: () -> Unit,
)

private data class PopupState(
    val key: KeyDef,
    val anchor: Rect,
    val selected: Int,
    val cancelled: Boolean,
)

/**
 * The typewriter itself, v4 lever design: plain plate, small round
 * keys on thin metal lever rods gathering into a basket comb, one
 * red backspace, a plain suggestion strip with mic/clipboard/ghost.
 * Touches are handled at keyboard level — multi-touch, nearest-key
 * resolution with Tap Map bias, long-press slide-select popup and
 * space-swipe cursor control.
 */
@Composable
fun KeyboardUi(
    theme: KbTheme,
    settings: Prefs.Settings,
    layout: Layout,
    panel: Panel,
    shift: ShiftState,
    emailField: Boolean,
    secureField: Boolean,
    suggestions: List<Suggestions.Item>,
    stripMessage: String?,
    toast: String?,
    voiceState: VoiceState,
    rmsLevel: Float,
    partialText: String,
    waveChar: Char?,
    waveTick: Int,
    bias: Map<String, Prefs.Bias>,
    /** Likely next letters → invisible hitbox boost (0..0.16). */
    nextBoost: Map<Char, Float>,
    clipHistory: List<Prefs.ClipItem>,
    recentEmoji: List<String>,
    incognito: Boolean,
    windowShown: Boolean,
    callbacks: KbCallbacks,
) {
    // v4 lever geometry: cell pitch stays (touch accuracy and the
    // Tap Map keep working), the visible face shrinks to 29dp and
    // the air between keys is where the lever rods show. On a
    // 390dp phone: pitch 35.6dp, face 29dp, visual gap ~6.6dp,
    // row cell 42dp tall so rods show between rows too.
    val scale = settings.heightPercent / 100f // 0.80..1.18
    val keyH = 42f * scale
    val basketDp = 20f * scale
    val gapDp = 2f
    val sidePadDp = 8f

    val fullRows = remember(layout, shift, settings.numberRow, emailField, settings.language) {
        when (layout) {
            Layout.ALPHA -> KeyDefs.alphaRows(shift, settings.numberRow, emailField)
            Layout.HINDI -> KeyDefs.hindiRows(settings.numberRow)
            Layout.HINDI_SHIFT -> KeyDefs.hindiShiftRows(settings.numberRow)
            Layout.SYMBOLS -> KeyDefs.symbolRows(
                spaceHindi = settings.language == Prefs.LANG_HI,
            )
        }
    }
    val rows = if (panel == Panel.NONE) fullRows else listOf(fullRows.last())
    // Panel takes the basket + upper rows' place; the bottom row
    // never moves, so the keyboard height never jumps.
    val panelHeight = (basketDp + fullRows.dropLast(1).sumOf { row ->
        if (row.firstOrNull()?.id?.startsWith("n_") == true) {
            (36f * scale).toDouble()
        } else {
            keyH.toDouble()
        }
    }.toFloat()).dp
    // Press/wave fractions per key, read by LeverLayer in its draw
    // phase so rods bend with their keys without recomposing.
    val pressFractions = remember { mutableStateMapOf<String, Float>() }
    val waveFractions = remember { mutableStateMapOf<String, Float>() }

    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var containerPos by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var pressedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var holdingId by remember { mutableStateOf<String?>(null) }
    var popup by remember { mutableStateOf<PopupState?>(null) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Backspace-repeat and long-press popup timers live in the
    // composition scope, NOT inside pointerInput — so when the layout
    // or panel changes mid-touch (pointerInput restarts, the finger-up
    // is never seen) or the keyboard window hides, those jobs would
    // otherwise keep running: backspace deleting in the background,
    // a stuck popup, a key left looking pressed. Every timer job is
    // registered here so it can be cancelled on any of those events.
    val trackJobs = remember { mutableListOf<Job>() }

    fun registerTrackJob(job: Job) {
        trackJobs.removeAll { it.isCompleted }
        trackJobs.add(job)
    }

    fun cancelTracks() {
        trackJobs.forEach { it.cancel() }
        trackJobs.clear()
        pressedIds = emptySet()
        holdingId = null
        popup = null
    }

    // Layout/panel change restarts pointerInput and orphans its tracks.
    DisposableEffect(layout, panel) {
        onDispose { cancelTracks() }
    }
    // Composition teardown (keyboard view destroyed).
    DisposableEffect(Unit) {
        onDispose { cancelTracks() }
    }
    // Window hidden while a key is held (e.g. backspace + back gesture):
    // stop repeats even though the composition itself stays alive.
    LaunchedEffect(windowShown) {
        if (!windowShown) cancelTracks()
    }

    val rowsState by rememberUpdatedState(rows)
    val biasState by rememberUpdatedState(bias)
    val boostState by rememberUpdatedState(nextBoost)
    val callbacksState by rememberUpdatedState(callbacks)

    fun findKey(pos: Offset): KeyDef? {
        var best: KeyDef? = null
        var bestDist = Float.MAX_VALUE
        for (row in rowsState) for (key in row) {
            val rect = bounds[key.id] ?: continue
            var centre = rect.center
            val b = biasState[key.id]
            if (b != null && b.count >= 3) {
                // Learned bias, capped at 15% of a key so a wrong
                // correction can never break typing.
                centre += Offset(
                    (b.dx * 0.6f).coerceIn(-0.15f, 0.15f) * rect.width,
                    (b.dy * 0.6f).coerceIn(-0.15f, 0.15f) * rect.height,
                )
            }
            val dx = pos.x - centre.x
            // Vertical distance counts a little more: rows are the
            // classic borderline mistake, columns less so.
            val dy = (pos.y - centre.y) * 1.15f
            var dist = dx * dx + dy * dy
            // Next-letter hitbox boost: a letter the dictionary expects
            // next gets up to +16% invisible target. The visual circle
            // stays honest; the touch area gets smarter.
            if (key.action == KeyAction.CHAR && key.label.length == 1) {
                val boost = boostState[key.label[0].lowercaseChar()] ?: 0f
                if (boost > 0f) dist /= (1f + boost) * (1f + boost)
            }
            if (dist < bestDist) {
                bestDist = dist
                best = key
            }
        }
        return best
    }

    val plateTop by animateColorAsState(theme.plateTop, tween(300), label = "plateTop")
    val plateBottom by animateColorAsState(theme.plateBottom, tween(300), label = "plateBottom")
    val widthFraction by animateFloatAsState(
        targetValue = if (settings.oneHand) 0.84f else 1f,
        animationSpec = tween(250),
        label = "oneHand",
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        PlateBackground(
            plateTop = plateTop,
            plateBottom = plateBottom,
            modifier = Modifier.matchParentSize(),
        )
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(theme.topBorder))
            if (voiceState != VoiceState.IDLE) {
                // Voice takes the exact space of the strip (46dp),
                // so the keyboard never jumps taller.
                VoiceWaveBar(theme, voiceState, rmsLevel, partialText) {
                    callbacks.onToolbar(ToolbarAction.VOICE)
                }
            } else {
                TopStrip(
                    theme = theme,
                    hindiLang = settings.language == Prefs.LANG_HI,
                    panel = panel,
                    secureField = secureField,
                    incognito = incognito,
                    suggestions = suggestions,
                    stripMessage = stripMessage,
                    onSuggestion = callbacks.onSuggestion,
                    onToolbar = callbacks.onToolbar,
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (settings.oneHand && settings.oneHandSide == "left") {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(widthFraction)
                        .padding(start = sidePadDp.dp, end = sidePadDp.dp),
                ) {
                    when (panel) {
                        Panel.EMOJI -> EmojiPanel(
                            theme = theme,
                            height = panelHeight,
                            recentEmoji = recentEmoji,
                            onEmojiPick = callbacks.onEmojiPick,
                        )
                        Panel.CLIPBOARD -> ClipboardPanel(
                            theme = theme,
                            height = panelHeight,
                            items = clipHistory,
                            secureField = secureField,
                            incognito = incognito,
                            callbacks = callbacks,
                        )
                        Panel.MENU -> MenuPanel(
                            theme = theme,
                            height = panelHeight,
                            settings = settings,
                            incognito = incognito,
                            secureField = secureField,
                            callbacks = callbacks,
                        )
                        Panel.NONE -> Unit
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { containerPos = it.positionInRoot() }
                            .onSizeChanged { containerSize = it }
                            .pointerInput(layout, panel) {
                                val swipeStepPx = with(density) { 14.dp.toPx() }
                                val popupBtnPx = with(density) { 43.dp.toPx() }

                                class Track(
                                    var key: KeyDef,
                                    var kind: Int,
                                    val downTime: Long,
                                    val downPos: Offset,
                                    var anchorX: Float,
                                    var swiped: Boolean = false,
                                    var job: Job? = null,
                                    val dxFrac: Float,
                                    val dyFrac: Float,
                                    val normX: Float,
                                    val normY: Float,
                                )

                                // kind: 0 committed, 1 pending-alt, 2 popup,
                                //       3 space-pending, 4 backspace
                                val tracks = mutableMapOf<PointerId, Track>()

                                fun commitTrack(t: Track) {
                                    callbacksState.onKey(t.key, t.dxFrac, t.dyFrac, t.normX, t.normY)
                                }

                                fun refreshPressed() {
                                    pressedIds = tracks.values.map { it.key.id }.toSet()
                                }

                                fun startTrack(id: PointerId, key: KeyDef, pos: Offset) {
                                    val rect = bounds[key.id]
                                    val t = Track(
                                        key = key,
                                        kind = 0,
                                        downTime = System.currentTimeMillis(),
                                        downPos = pos,
                                        anchorX = pos.x,
                                        dxFrac = if (rect != null && rect.width > 0) {
                                            (pos.x - rect.center.x) / rect.width
                                        } else 0f,
                                        dyFrac = if (rect != null && rect.height > 0) {
                                            (pos.y - rect.center.y) / rect.height
                                        } else 0f,
                                        normX = if (containerSize.width > 0) {
                                            pos.x / containerSize.width
                                        } else 0f,
                                        normY = if (containerSize.height > 0) {
                                            pos.y / containerSize.height
                                        } else 0f,
                                    )
                                    tracks[id] = t
                                    when {
                                        key.action == KeyAction.BACKSPACE -> {
                                            t.kind = 4
                                            commitTrack(t)
                                            t.job = scope.launch {
                                                delay(350)
                                                val started = System.currentTimeMillis()
                                                while (isActive) {
                                                    callbacksState.onKeyRepeat(key)
                                                    val elapsed = System.currentTimeMillis() - started
                                                    delay(if (elapsed > 1150) 35 else 55)
                                                }
                                            }.also { registerTrackJob(it) }
                                        }
                                        key.action == KeyAction.SPACE -> t.kind = 3
                                        key.alts.isNotEmpty() && (key.action == KeyAction.CHAR ||
                                            key.action == KeyAction.PERIOD ||
                                            key.action == KeyAction.COMMA) -> {
                                            t.kind = 1
                                            holdingId = key.id
                                            t.job = scope.launch {
                                                delay(280)
                                                if (tracks[id] === t && t.kind == 1) {
                                                    t.kind = 2
                                                    holdingId = null
                                                    val anchor = bounds[key.id]
                                                    if (anchor != null) {
                                                        popup = PopupState(key, anchor, -1, false)
                                                        callbacksState.onPopupOpen()
                                                    }
                                                }
                                            }.also { registerTrackJob(it) }
                                        }
                                        else -> commitTrack(t)
                                    }
                                    refreshPressed()
                                }

                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        for (change in event.changes) {
                                            val id = change.id
                                            when {
                                                change.changedToDown() && !change.isConsumed -> {
                                                    // Rollover: flush any pending
                                                    // alt/space key first so
                                                    // letter order is preserved.
                                                    for (other in tracks.values) {
                                                        if (other.kind == 1 || other.kind == 3) {
                                                            other.job?.cancel()
                                                            if (other.kind == 1 || !other.swiped) {
                                                                commitTrack(other)
                                                            }
                                                            other.kind = 0
                                                            if (holdingId == other.key.id) holdingId = null
                                                        }
                                                    }
                                                    val key = findKey(change.position)
                                                    if (key != null) {
                                                        startTrack(id, key, change.position)
                                                        change.consume()
                                                    }
                                                }
                                                change.pressed && tracks.containsKey(id) -> {
                                                    val t = tracks.getValue(id)
                                                    val pos = change.position
                                                    when (t.kind) {
                                                        3 -> {
                                                            val steps = ((pos.x - t.anchorX) / swipeStepPx).toInt()
                                                            if (steps != 0) {
                                                                repeat(abs(steps)) {
                                                                    callbacksState.onCursorStep(if (steps > 0) 1 else -1)
                                                                }
                                                                t.anchorX += steps * swipeStepPx
                                                                t.swiped = true
                                                            }
                                                        }
                                                        1 -> {
                                                            // Slide-over before the
                                                            // popup opens: commit
                                                            // this key, start the
                                                            // next one.
                                                            val rect = bounds[t.key.id]
                                                            val moved = rect != null &&
                                                                abs(pos.x - t.downPos.x) > rect.width * 0.85f
                                                            if (moved) {
                                                                val next = findKey(pos)
                                                                if (next != null && next.id != t.key.id) {
                                                                    t.job?.cancel()
                                                                    if (holdingId == t.key.id) holdingId = null
                                                                    commitTrack(t)
                                                                    tracks.remove(id)
                                                                    startTrack(id, next, pos)
                                                                }
                                                            }
                                                        }
                                                        2 -> {
                                                            val p = popup
                                                            if (p != null && p.key.id == t.key.id) {
                                                                val movedFar =
                                                                    (pos - t.downPos).getDistance() >
                                                                        with(density) { 6.dp.toPx() }
                                                                val outY = pos.y < p.anchor.top - with(density) { 96.dp.toPx() } ||
                                                                    pos.y > p.anchor.bottom + with(density) { 36.dp.toPx() }
                                                                if (movedFar) {
                                                                    val popupWidth = popupBtnPx * p.key.alts.size +
                                                                        with(density) { 9.dp.toPx() }
                                                                    val left = (p.anchor.center.x - popupWidth / 2)
                                                                        .coerceIn(
                                                                            with(density) { 6.dp.toPx() },
                                                                            (containerSize.width - popupWidth -
                                                                                with(density) { 6.dp.toPx() })
                                                                                .coerceAtLeast(with(density) { 6.dp.toPx() }),
                                                                        )
                                                                    val idx = ((pos.x - left) / popupBtnPx).toInt()
                                                                        .coerceIn(0, p.key.alts.lastIndex)
                                                                    popup = p.copy(
                                                                        selected = if (outY) -1 else idx,
                                                                        cancelled = outY,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    change.consume()
                                                }
                                                !change.pressed && change.previousPressed -> {
                                                    val t = tracks.remove(id)
                                                    if (t != null) {
                                                        t.job?.cancel()
                                                        if (holdingId == t.key.id) holdingId = null
                                                        when (t.kind) {
                                                            1 -> commitTrack(t)
                                                            2 -> {
                                                                val p = popup
                                                                popup = null
                                                                when {
                                                                    p == null || p.cancelled -> Unit
                                                                    p.selected >= 0 ->
                                                                        callbacksState.onAltPick(
                                                                            p.key.alts[p.selected], p.key,
                                                                        )
                                                                    else -> commitTrack(t)
                                                                }
                                                            }
                                                            3 -> {
                                                                val held = System.currentTimeMillis() - t.downTime
                                                                if (!t.swiped && held < 600) commitTrack(t)
                                                            }
                                                        }
                                                        // The key springs back up:
                                                        // release tick (not after
                                                        // a cursor swipe).
                                                        if (t.kind != 3 || !t.swiped) {
                                                            callbacksState.onKeyRelease(t.key)
                                                        }
                                                        refreshPressed()
                                                        change.consume()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        // Lever rods behind every key, basket loops
                        // in the spacer zone above the top row.
                        LeverLayer(
                            theme = theme,
                            rows = rows,
                            bounds = bounds,
                            pressFractions = pressFractions,
                            waveFractions = waveFractions,
                            pressedIds = pressedIds,
                            scale = scale,
                            showBasket = panel == Panel.NONE,
                            modifier = Modifier.matchParentSize(),
                        )
                        Column {
                            if (panel == Panel.NONE) {
                                Spacer(Modifier.height(basketDp.dp))
                            }
                            rows.forEach { row ->
                                KeyRow(
                                    theme = theme,
                                    row = row,
                                    scale = scale,
                                    rowHeightDp = if (row.firstOrNull()?.id
                                            ?.startsWith("n_") == true
                                    ) {
                                        36f * scale
                                    } else {
                                        keyH
                                    },
                                    gapDp = gapDp,
                                    shift = shift,
                                    pressedIds = pressedIds,
                                    holdingId = holdingId,
                                    waveChar = waveChar,
                                    waveTick = waveTick,
                                    emojiActive = panel == Panel.EMOJI,
                                    onBounds = { id, rect -> bounds[id] = rect },
                                    containerPos = { containerPos },
                                    onPressFraction = { id, value ->
                                        pressFractions[id] = value
                                    },
                                    onWaveFraction = { id, value ->
                                        waveFractions[id] = value
                                    },
                                )
                            }
                            // Bottom padding inside the lever canvas
                            // so space springs have room to show.
                            Spacer(Modifier.height(10.dp))
                        }
                        // Long-press popup, anchored above its key.
                        popup?.let { p ->
                            AltPopup(
                                theme = theme,
                                popup = p,
                                containerWidthPx = containerSize.width,
                            )
                        }
                        // Press preview bubble (never in password fields).
                        if (!secureField && popup == null) {
                            for (row in rows) for (key in row) {
                                if (key.id in pressedIds && key.action == KeyAction.CHAR) {
                                    bounds[key.id]?.let { rect ->
                                        PreviewBubble(
                                            theme,
                                            if (key.hindi) key.label else key.output,
                                            rect,
                                            containerSize.width,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Toast pill (mode changes only — caps, language, theme).
        toast?.let { message ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(theme.keyText)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    message,
                    color = theme.plateBottom,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ---- top strip / ghost menu / voice -----------------------------------------

@Composable
private fun TopStrip(
    theme: KbTheme,
    hindiLang: Boolean,
    panel: Panel,
    secureField: Boolean,
    incognito: Boolean,
    suggestions: List<Suggestions.Item>,
    stripMessage: String?,
    onSuggestion: (Suggestions.Item) -> Unit,
    onToolbar: (ToolbarAction) -> Unit,
) {
    // One plain strip, 46dp: language, three plain suggestion slots,
    // mic / clipboard / ghost. No wells, no pills — straight on the plate.
    Row(
        modifier = Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(46.dp)
                .clickable { onToolbar(ToolbarAction.LANG) }
                .semantics { contentDescription = "Switch language" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (hindiLang) "हिं ⇄ EN" else "EN ⇄ हिं",
                color = theme.toolbarIcon,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            when {
                stripMessage != null -> Text(
                    text = stripMessage,
                    color = theme.suggText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                suggestions.isNotEmpty() -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    suggestions.forEachIndexed { index, item ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(theme.divider.copy(alpha = 0.7f)),
                            )
                        }
                        SuggestionSlot(
                            theme = theme,
                            item = item,
                            emphasised = index == 1,
                            modifier = Modifier.weight(1f),
                            onSuggestion = onSuggestion,
                        )
                    }
                    repeat((3 - suggestions.size).coerceAtLeast(0)) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(theme.divider.copy(alpha = 0.7f)),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                incognito || secureField -> Text(
                    text = "Incognito",
                    color = theme.hintText,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
                else -> Spacer(modifier = Modifier.height(1.dp))
            }
        }
        StripIconButton(
            label = "Voice typing",
            active = false,
            dimmed = secureField,
            theme = theme,
            onClick = { onToolbar(ToolbarAction.VOICE) },
        ) { color -> MicIcon(color, Modifier.size(20.dp)) }
        StripIconButton(
            label = "Clipboard",
            active = panel == Panel.CLIPBOARD,
            dimmed = secureField || incognito,
            theme = theme,
            onClick = { onToolbar(ToolbarAction.CLIPBOARD) },
        ) { color -> ClipboardIcon(color, Modifier.size(20.dp)) }
        StripIconButton(
            label = "Privacy menu",
            active = incognito || panel == Panel.MENU,
            dimmed = false,
            theme = theme,
            onClick = { onToolbar(ToolbarAction.GHOST) },
        ) { color ->
            GhostIcon(
                color = color,
                filled = incognito || secureField,
                eyeColor = theme.plateBottom,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SuggestionSlot(
    theme: KbTheme,
    item: Suggestions.Item,
    emphasised: Boolean,
    modifier: Modifier = Modifier,
    onSuggestion: (Suggestions.Item) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) theme.activeBg else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = item.text.isNotEmpty(),
            ) {
                onSuggestion(item)
            }
            .semantics { contentDescription = item.text },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = item.text,
            color = theme.suggText,
            fontSize = if (item.isEmoji) 17.sp else 15.sp,
            fontWeight = if (emphasised) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun StripIconButton(
    label: String,
    active: Boolean,
    dimmed: Boolean,
    theme: KbTheme,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    Box(
        modifier = Modifier
            .width(38.dp)
            .height(46.dp)
            .clickable { onClick() }
            .semantics { contentDescription = label }
            .alpha(if (dimmed) 0.35f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon(if (active) theme.accent else theme.toolbarIcon)
            Spacer(modifier = Modifier.height(2.dp))
            if (active) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(theme.accent),
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun ResizeBar(theme: KbTheme, percent: Int, onResize: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Small", color = theme.hintText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Slider(
            value = percent.toFloat(),
            onValueChange = { onResize(it.roundToInt().coerceIn(80, 118)) },
            valueRange = 80f..118f,
            steps = 37,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = theme.accent,
                activeTrackColor = theme.accent,
                inactiveTrackColor = theme.divider,
            ),
        )
        Text("Big", color = theme.hintText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(
            "$percent%",
            color = theme.suggText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(42.dp),
            textAlign = TextAlign.End,
        )
    }
}

/** Ghost menu: incognito, size, cursor, number row, theme, settings. */
@Composable
private fun MenuPanel(
    theme: KbTheme,
    height: androidx.compose.ui.unit.Dp,
    settings: Prefs.Settings,
    incognito: Boolean,
    secureField: Boolean,
    callbacks: KbCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(theme.panelBg),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            MenuRow(
                theme = theme,
                title = "Incognito",
                detail = if (secureField) {
                    "Password field me hamesha on"
                } else {
                    "Suggestions, clipboard aur seekhna band"
                },
            ) {
                Switch(
                    checked = incognito || secureField,
                    onCheckedChange = { callbacks.onToolbar(ToolbarAction.INCOGNITO) },
                    enabled = !secureField,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = theme.accent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = theme.divider,
                        uncheckedBorderColor = Color.Transparent,
                        checkedBorderColor = Color.Transparent,
                    ),
                )
            }
            MenuDivider(theme)
            Text(
                "Keyboard size",
                color = theme.suggText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
            ResizeBar(theme, settings.heightPercent, callbacks.onResize)
            MenuDivider(theme)
            MenuRow(theme = theme, title = "Cursor", detail = "Or swipe on the space key") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuSmallButton(
                        theme, "Cursor left",
                        onClick = { callbacks.onToolbar(ToolbarAction.CURSOR_LEFT) },
                    ) { CursorLeftIcon(theme.toolbarIcon, Modifier.size(18.dp)) }
                    MenuSmallButton(
                        theme, "Cursor right",
                        onClick = { callbacks.onToolbar(ToolbarAction.CURSOR_RIGHT) },
                    ) { CursorRightIcon(theme.toolbarIcon, Modifier.size(18.dp)) }
                }
            }
            MenuDivider(theme)
            MenuRow(theme = theme, title = "Number row", detail = "A 1-0 row always on top") {
                Switch(
                    checked = settings.numberRow,
                    onCheckedChange = { callbacks.onToolbar(ToolbarAction.NUMBER_ROW) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = theme.accent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = theme.divider,
                        uncheckedBorderColor = Color.Transparent,
                        checkedBorderColor = Color.Transparent,
                    ),
                )
            }
            MenuDivider(theme)
            MenuRow(
                theme = theme,
                title = "Theme",
                detail = theme.name,
                onClick = { callbacks.onToolbar(ToolbarAction.THEME_CYCLE) },
            ) {
                Text("›", color = theme.hintText, fontSize = 20.sp)
            }
            MenuDivider(theme)
            MenuRow(
                theme = theme,
                title = "Settings",
                detail = "Sound, vibration, language and more",
                onClick = { callbacks.onToolbar(ToolbarAction.SETTINGS) },
            ) {
                Text("›", color = theme.hintText, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun MenuDivider(theme: KbTheme) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
}

@Composable
private fun MenuRow(
    theme: KbTheme,
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = theme.suggText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = theme.hintText, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun MenuSmallButton(
    theme: KbTheme,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(theme.activeBg)
            .clickable { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun VoiceWaveBar(
    theme: KbTheme,
    state: VoiceState,
    rmsLevel: Float,
    partialText: String,
    onStop: () -> Unit,
) {
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        while (state != VoiceState.IDLE) {
            delay(90)
            phase++
        }
    }
    val level by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(90),
        label = "rms",
    )
    // Fixed 46dp — exactly the top strip it replaces, so the
    // keyboard height never jumps when voice starts or ends.
    Column(
        modifier = Modifier.fillMaxWidth().height(46.dp)
            .padding(horizontal = 14.dp, vertical = 1.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(28.dp),
        ) {
            Text(
                text = when (state) {
                    VoiceState.CONNECTING -> "CONNECTING"
                    VoiceState.PROCESSING -> "PROCESSING"
                    else -> "LISTENING"
                },
                color = theme.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            Row(
                modifier = Modifier.weight(1f).height(28.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Breathing floor: even in silence the wave stays alive
                // (slow sine), and real voice rises above it.
                val breathing = 0.16f + 0.07f * sin(phase * 0.32).toFloat()
                val shown = maxOf(level, breathing)
                val bars = 24
                for (i in 0 until bars) {
                    // Bell weight: centre bars rise higher.
                    val bell = 0.35f + 0.65f * sin(Math.PI * (i + 0.5) / bars).toFloat()
                    val wobble = 0.55f + 0.45f * abs(sin(phase * 0.9 + i * 0.55)).toFloat()
                    val h = (3f + shown * 23f * bell * wobble).coerceAtMost(26f)
                    val centreBar = i in (bars / 2 - 3) until (bars / 2 + 3)
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (centreBar) {
                                    Brush.verticalGradient(
                                        listOf(theme.accent, theme.accentDeep),
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(theme.toolbarIcon, theme.toolbarIcon),
                                    )
                                },
                            ),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(theme.activeBg)
                    .clickable { onStop() }
                    .semantics { contentDescription = "Stop voice typing" },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = theme.toolbarIcon, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        // Live partial words, one line, inside the reserved height.
        Text(
            text = partialText.ifBlank { "Speak — the machine types by itself" },
            color = if (partialText.isBlank()) theme.hintText else theme.suggText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().height(16.dp),
        )
    }
}

// ---- panels ------------------------------------------------------------------

@Composable
private fun EmojiPanel(
    theme: KbTheme,
    height: androidx.compose.ui.unit.Dp,
    recentEmoji: List<String>,
    onEmojiPick: (String) -> Unit,
) {
    // 0 = Recent, 1..7 = categories. Default Smileys.
    var selected by remember { mutableIntStateOf(1) }
    val labels = listOf("Recent") + KeyDefs.emojiCategories.map { it.first }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(theme.panelBg),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            labels.forEachIndexed { index, label ->
                val isSelected = index == selected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { selected = index },
                ) {
                    Text(
                        label,
                        color = if (isSelected) theme.suggText else theme.hintText,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .background(if (isSelected) theme.accent else Color.Transparent),
                    )
                }
            }
        }
        val emojis = if (selected == 0) {
            recentEmoji
        } else {
            KeyDefs.emojiCategories[selected - 1].second
        }
        if (emojis.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No recent emoji yet — pick one and it will wait here.",
                    color = theme.hintText,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            ) {
                items(emojis) { emoji ->
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable { onEmojiPick(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 26.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardPanel(
    theme: KbTheme,
    height: androidx.compose.ui.unit.Dp,
    items: List<Prefs.ClipItem>,
    secureField: Boolean,
    incognito: Boolean,
    callbacks: KbCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(theme.panelBg),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
        if (secureField || incognito) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (secureField) {
                        "Clipboard is off in password fields."
                    } else {
                        "Clipboard is off in incognito."
                    },
                    color = theme.hintText,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Paste latest",
                color = if (items.isEmpty()) theme.hintText else theme.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = items.isNotEmpty()) {
                    callbacks.onClipPasteLatest()
                },
            )
            Text(
                "Copy selection",
                color = theme.suggText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { callbacks.onClipCopySelection() },
            )
            if (items.isNotEmpty()) {
                Text(
                    "Clear",
                    color = theme.hintText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { callbacks.onClipClear() },
                )
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Clipboard history is empty.\nCopy something and it will appear here — on this phone only.",
                    color = theme.hintText,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.text }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.text,
                                color = theme.suggText,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(clipTimeLabel(item.timeMs), color = theme.hintText, fontSize = 11.sp)
                        }
                        Text(
                            "Paste",
                            color = theme.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { callbacks.onClipPaste(item) },
                        )
                        Text(
                            "✕",
                            color = theme.hintText,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable { callbacks.onClipDelete(item) }
                                .semantics { contentDescription = "Delete clip" },
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(theme.divider),
                    )
                }
            }
        }
    }
}

private fun clipTimeLabel(timeMs: Long): String {
    if (timeMs <= 0) return "Copied earlier"
    val age = System.currentTimeMillis() - timeMs
    return when {
        age < 60_000 -> "Just copied"
        age < 24 * 60 * 60_000 ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timeMs))
        else -> SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(timeMs))
    }
}

// ---- keys --------------------------------------------------------------------

/**
 * Thin metal ring: theme sweep stops, rotated so the gradient
 * starts at 215 degrees — the bright facet sits top-left, like
 * light on a real metal ring. Compose sweep gradients always
 * start at 3 o'clock, so the stops themselves are rotated
 * (215deg from top = 125deg from 3 o'clock = 0.347 of a turn)
 * with wrap-around interpolation.
 */
private fun ringBrush(theme: KbTheme): Brush {
    val stops = theme.ringStops.mapIndexed { index, color ->
        (index.toFloat() / (theme.ringStops.size - 1)) to color
    }
    val shift = 125f / 360f
    fun colorAt(pos: Float): Color {
        val p = ((pos % 1f) + 1f) % 1f
        for (i in 0 until stops.size - 1) {
            val (p0, c0) = stops[i]
            val (p1, c1) = stops[i + 1]
            if (p in p0..p1) {
                val t = if (p1 > p0) (p - p0) / (p1 - p0) else 0f
                return Color(
                    red = c0.red + (c1.red - c0.red) * t,
                    green = c0.green + (c1.green - c0.green) * t,
                    blue = c0.blue + (c1.blue - c0.blue) * t,
                    alpha = 1f,
                )
            }
        }
        return stops.last().second
    }
    val rotated = sortedSetOf(0f, 1f)
    stops.forEach { (pos, _) -> rotated.add((pos + shift) % 1f) }
    return Brush.sweepGradient(
        *rotated.map { pos -> pos to colorAt(pos - shift) }.toTypedArray(),
    )
}

/**
 * The plain plate: vertical gradient and a hairline shadow under
 * the basket rail. No grain, no bevel, no screws — the lever rods
 * are the decoration now.
 */
@Composable
private fun PlateBackground(
    plateTop: Color,
    plateBottom: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(listOf(plateTop, plateBottom)),
            size = size,
        )
    }
}

/** Visible face size (dp) for a key in a cell of [cellWidthDp]. */
private fun faceSizeDp(key: KeyDef, cellWidthDp: Float, scale: Float): Pair<Float, Float> {
    val wide = key.weight > 1.05f
    val cap = when (key.action) {
        KeyAction.SHIFT -> 38f
        KeyAction.BACKSPACE -> 44f
        KeyAction.ENTER -> 50f
        KeyAction.SYMBOLS, KeyAction.ALPHA -> 44f
        else -> null
    }
    val faceWidth = when {
        key.action == KeyAction.SPACE -> cellWidthDp - 4f
        cap != null -> minOf(cellWidthDp - 6f, cap * scale)
        key.faceCapDp != null -> minOf(key.faceCapDp * scale, cellWidthDp - 5f)
        key.id.startsWith("n_") -> minOf(26f * scale, cellWidthDp - 5f)
        wide -> minOf(cellWidthDp - 6f, 44f * scale)
        else -> minOf(29f * scale, cellWidthDp - 5f)
    }.coerceAtLeast(20f)
    val faceHeight = if (wide || key.action == KeyAction.SPACE) {
        minOf(29f * scale, 42f * scale - 8f)
    } else {
        faceWidth
    }
    return faceWidth to faceHeight
}

/**
 * The lever layer: one Canvas behind all the keys. Every key
 * stands on a thin metal rod that runs from its centre up to the
 * basket comb at the top, ending in a small U-loop and type slug.
 * Rods pass behind the faces, so a lower row's rod shows only in
 * the air between keys — exactly like a real typewriter bank.
 * Space (and 123/enter) sit on little spring coils instead.
 *
 * Press/wave fractions are read inside the draw lambda, so only
 * this Canvas redraws while a key strokes — the keyboard itself
 * does not recompose.
 */
@Composable
private fun LeverLayer(
    theme: KbTheme,
    rows: List<List<KeyDef>>,
    bounds: Map<String, Rect>,
    pressFractions: Map<String, Float>,
    waveFractions: Map<String, Float>,
    pressedIds: Set<String>,
    scale: Float,
    showBasket: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val dp = 1.dp.toPx()
        val centreX = size.width / 2f
        val basketY = 5f * scale * dp
        val railY = 16f * scale * dp

        // Basket rail: one line through all the loops, one faint below.
        if (showBasket) {
            val rodXs = rows.flatten()
                .filter { it.action != KeyAction.SPACE }
                .mapNotNull { bounds[it.id]?.center?.x }
            if (rodXs.isNotEmpty()) {
                drawLine(
                    color = theme.rail,
                    start = Offset(rodXs.min(), railY),
                    end = Offset(rodXs.max(), railY),
                    strokeWidth = 1f * dp,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = theme.rail.copy(alpha = 0.5f),
                    start = Offset(rodXs.min(), railY + 3f * dp),
                    end = Offset(rodXs.max(), railY + 3f * dp),
                    strokeWidth = 1f * dp,
                    cap = StrokeCap.Round,
                )
                // Hairline shadow under the rail for a little depth.
                drawLine(
                    color = Color.Black.copy(alpha = 0.05f),
                    start = Offset(0f, railY + 5f * dp),
                    end = Offset(size.width, railY + 5f * dp),
                    strokeWidth = 1f * dp,
                )
            }
        }

        rows.forEachIndexed { rowIndex, row ->
            val isBottomRow = rowIndex == rows.lastIndex
            row.forEachIndexed { index, key ->
                val rect = bounds[key.id] ?: return@forEachIndexed
                val press = pressFractions[key.id] ?: 0f
                val wave = waveFractions[key.id] ?: 0f
                val cellWidthDp = rect.width / dp
                val (_, faceH) = faceSizeDp(key, cellWidthDp, scale)
                val cx = rect.center.x
                val cy = rect.center.y
                val faceBottomY = cy + faceH * dp / 2f

                // Spring coils under space / 123 / enter.
                if (key.action == KeyAction.SPACE ||
                    key.action == KeyAction.SYMBOLS ||
                    key.action == KeyAction.ALPHA ||
                    key.action == KeyAction.ENTER
                ) {
                    val coilXs = if (key.action == KeyAction.SPACE) {
                        listOf(0.25f, 0.5f, 0.75f).map { rect.left + rect.width * it }
                    } else {
                        listOf(cx)
                    }
                    val drop = (if (key.action == KeyAction.SPACE) 3.5f else 3f) * press * dp
                    val coilTop = faceBottomY + drop - 10f * wave * dp + 1f * dp
                    val coilH = 7f * dp * (1f - 0.35f * press)
                    coilXs.forEach { coilX ->
                        val coil = Path().apply {
                            val halfW = 2.5f * dp
                            moveTo(coilX, coilTop)
                            // 3 zigzag turns.
                            for (turn in 1..6) {
                                val x = coilX + if (turn % 2 == 1) halfW else -halfW
                                lineTo(x, coilTop + coilH * turn / 7f)
                            }
                            lineTo(coilX, coilTop + coilH)
                        }
                        drawPath(
                            coil,
                            theme.rod,
                            style = Stroke(width = 1.3f * dp, cap = StrokeCap.Round),
                        )
                    }
                    if (key.action == KeyAction.SPACE) return@forEachIndexed
                }

                if (!showBasket) return@forEachIndexed

                // Neighbour tremor: the rod shivers with its key.
                var tremorX = 0f
                val neighbours = listOfNotNull(
                    row.getOrNull(index - 1),
                    row.getOrNull(index + 1),
                )
                for (neighbour in neighbours) {
                    if (neighbour.id in pressedIds) {
                        val nRect = bounds[neighbour.id]
                        val nPress = pressFractions[neighbour.id] ?: 0f
                        if (nRect != null) {
                            val dir = if (cx >= nRect.center.x) 1f else -1f
                            tremorX += dir * 0.5f * dp * nPress
                        }
                    }
                }

                val sideSign = if (cx >= centreX) 1f else -1f
                val stub = if (isBottomRow) 10f else 8f
                val topAnchor = Offset(
                    cx - sideSign * 1.5f * dp * press,
                    basketY - 2f * dp * press - 2f * dp * wave,
                )
                val bottomAnchor = Offset(
                    cx + tremorX,
                    cy + faceH * dp / 2f + stub * dp +
                        3f * dp * press - 10f * dp * wave,
                )
                val control = Offset(
                    cx + sideSign * 2.5f * dp * press +
                        sideSign * 1.5f * dp * wave,
                    (topAnchor.y + bottomAnchor.y) / 2f,
                )
                fun rodPath(dx: Float): Path = Path().apply {
                    moveTo(topAnchor.x + dx, topAnchor.y)
                    quadraticBezierTo(
                        control.x + dx, control.y,
                        bottomAnchor.x + dx, bottomAnchor.y,
                    )
                }
                val rodAlpha = (theme.rod.alpha + 0.15f * press).coerceAtMost(1f)
                // Shadow line, highlight line, then the rod itself.
                drawPath(
                    rodPath(1.2f * dp),
                    Color.Black.copy(alpha = if (theme.isDark) 0.35f else 0.10f),
                    style = Stroke(width = 1.6f * dp, cap = StrokeCap.Round),
                )
                drawPath(
                    rodPath(-0.8f * dp),
                    theme.rodHighlight,
                    style = Stroke(width = 0.7f * dp, cap = StrokeCap.Round),
                )
                drawPath(
                    rodPath(0f),
                    theme.rod.copy(alpha = rodAlpha),
                    style = Stroke(
                        width = (1.6f + 0.4f * press) * dp,
                        cap = StrokeCap.Round,
                    ),
                )
                // U-loop at the top, comb-tooth style.
                val loopR = 2.6f * dp
                drawArc(
                    color = theme.rod.copy(alpha = rodAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(topAnchor.x - loopR, topAnchor.y - loopR),
                    size = Size(loopR * 2f, loopR * 2f),
                    style = Stroke(width = 1.6f * dp, cap = StrokeCap.Round),
                )
                // Type slug just under the loop; tilts as the key strokes.
                val slugCentre = Offset(topAnchor.x, topAnchor.y + 4.5f * dp)
                withTransform({
                    rotate(
                        degrees = sideSign * 18f * press,
                        pivot = slugCentre,
                    )
                }) {
                    drawRoundRect(
                        color = theme.rod.copy(alpha = 0.85f * rodAlpha),
                        topLeft = Offset(
                            slugCentre.x - 2.25f * dp,
                            slugCentre.y - 1.25f * dp,
                        ),
                        size = Size(4.5f * dp, 2.5f * dp),
                        cornerRadius = CornerRadius(1f * dp, 1f * dp),
                    )
                }
            }
        }
    }
}


@Composable
private fun KeyRow(
    theme: KbTheme,
    row: List<KeyDef>,
    scale: Float,
    rowHeightDp: Float,
    gapDp: Float,
    shift: ShiftState,
    pressedIds: Set<String>,
    holdingId: String?,
    waveChar: Char?,
    waveTick: Int,
    emojiActive: Boolean,
    onBounds: (String, Rect) -> Unit,
    containerPos: () -> Offset,
    onPressFraction: (String, Float) -> Unit,
    onWaveFraction: (String, Float) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
        // The 9-letter home row sits indented half a pitch, like a
        // real typewriter bank. Pitch comes from the top row's
        // 10 cells, so one-hand mode indents correctly too.
        val isHomeRow = row.size == 9 && row.first().id == "c_a"
        val pitch = (maxWidth.value - 9f * gapDp) / 10f
        val sidePad = if (isHomeRow) (pitch / 2f).dp else 0.dp
        val innerWidth = maxWidth - sidePad * 2
        val available = innerWidth.value - gapDp * (row.size - 1)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = sidePad),
            horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
        ) {
            row.forEachIndexed { index, key ->
                val cellWidth = available * (key.weight / totalWeight)
                // Sympathetic tremor: a pressed neighbour makes this
                // key shiver a little, like linkage on a real machine.
                val neighbourPressed =
                    (index > 0 && row[index - 1].id in pressedIds) ||
                        (index < row.lastIndex && row[index + 1].id in pressedIds)
                val description = when (key.action) {
                    KeyAction.SPACE -> "Space"
                    KeyAction.SHIFT -> "Shift"
                    KeyAction.BACKSPACE -> "Backspace"
                    KeyAction.ENTER -> "Enter"
                    KeyAction.EMOJI -> "Emoji"
                    else -> key.label
                }
                Box(
                    modifier = Modifier
                        .weight(key.weight)
                        .height(rowHeightDp.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - containerPos()
                            onBounds(
                                key.id,
                                Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat())),
                            )
                        }
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    KeyFace(
                        theme = theme,
                        key = key,
                        cellWidthDp = cellWidth,
                        scale = scale,
                        pressed = key.id in pressedIds,
                        neighbourPressed = neighbourPressed,
                        holding = key.id == holdingId,
                        shift = shift,
                        waveChar = waveChar,
                        waveTick = waveTick,
                        emojiActive = emojiActive && key.action == KeyAction.EMOJI,
                        onPressFraction = onPressFraction,
                        onWaveFraction = onWaveFraction,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyFace(
    theme: KbTheme,
    key: KeyDef,
    cellWidthDp: Float,
    scale: Float,
    pressed: Boolean,
    neighbourPressed: Boolean,
    holding: Boolean,
    shift: ShiftState,
    waveChar: Char?,
    waveTick: Int,
    emojiActive: Boolean,
    onPressFraction: (String, Float) -> Unit,
    onWaveFraction: (String, Float) -> Unit,
) {
    val density = LocalDensity.current
    val ring = remember(theme.ringStops) { ringBrush(theme) }
    val heavy = key.action == KeyAction.SPACE || key.action == KeyAction.SHIFT ||
        key.action == KeyAction.BACKSPACE || key.action == KeyAction.ENTER

    // Committed stroke: every press is a full typewriter stroke —
    // plunge (~44 ms), dwell at the bottom (~46 ms), spring return —
    // even if the finger lifts early. Heavy keys stroke slower.
    val press = remember { Animatable(0f) }
    var downAtMs by remember { mutableStateOf(0L) }
    LaunchedEffect(pressed) {
        val plungeMs = if (heavy) 56 else 44
        val dwellMs = if (heavy) 54L else 46L
        if (pressed) {
            downAtMs = System.currentTimeMillis()
            press.animateTo(
                1f,
                tween(plungeMs, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
            )
        } else if (press.value > 0f || downAtMs > 0L) {
            if (press.value < 1f) {
                press.animateTo(1f, tween(30, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
            }
            val elapsed = System.currentTimeMillis() - downAtMs
            val dwellLeft = plungeMs + dwellMs - elapsed
            if (dwellLeft > 0) delay(dwellLeft)
            press.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 900f))
            downAtMs = 0L
        }
    }
    val pressFraction = press.value
    // Feed the lever rod: it bends and its slug jumps with the key.
    LaunchedEffect(key.id) {
        snapshotFlow { press.value }.collect { onPressFraction(key.id, it) }
    }

    // Possessed-mode wave: this key leaps up and grows on its turn.
    val wave = remember { Animatable(0f) }
    val isWaveTarget = waveChar != null && when {
        key.action == KeyAction.SPACE -> waveChar == ' '
        key.action == KeyAction.ENTER -> waveChar == '\n'
        key.label.length == 1 ->
            key.label[0].lowercaseChar() == waveChar ||
                key.output.length == 1 && key.output[0] == waveChar
        else -> key.output.length == 1 && key.output[0] == waveChar
    }
    LaunchedEffect(waveTick) {
        if (isWaveTarget && waveTick > 0) {
            wave.animateTo(1f, tween(durationMillis = 150))
            wave.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 700f))
        }
    }
    LaunchedEffect(key.id) {
        snapshotFlow { wave.value }.collect { onWaveFraction(key.id, it) }
    }

    // Neighbour tremor: small shiver while an adjacent key is down.
    val tremor = remember { Animatable(0f) }
    LaunchedEffect(neighbourPressed) {
        if (neighbourPressed && !pressed) {
            tremor.snapTo(0f)
            tremor.animateTo(1f, tween(durationMillis = 55))
            tremor.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 1400f))
        }
    }

    // Long-press holding ring progress (280ms to popup).
    val holdProgress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            holdProgress.snapTo(0f)
            holdProgress.animateTo(1f, tween(durationMillis = 280, easing = LinearEasing))
        } else {
            holdProgress.snapTo(0f)
        }
    }

    val wide = key.weight > 1.05f
    val (faceWidth, faceHeight) = faceSizeDp(key, cellWidthDp, scale)
    val shape = if (wide || key.action == KeyAction.SPACE) {
        RoundedCornerShape((faceHeight / 2f).dp)
    } else {
        CircleShape
    }
    val innerShape = if (wide || key.action == KeyAction.SPACE) {
        RoundedCornerShape(((faceHeight / 2f) - 1.8f).coerceAtLeast(4f).dp)
    } else {
        CircleShape
    }
    val shiftActive = key.action == KeyAction.SHIFT && shift != ShiftState.OFF
    val darkFill = shiftActive || emojiActive
    val isBackspace = key.action == KeyAction.BACKSPACE
    val faceTop = when {
        isBackspace -> theme.accent
        darkFill -> if (theme.isDark) Color(0xFFF2F2F3) else Color(0xFF26282B)
        else -> theme.keyFaceTop
    }
    val faceBottom = when {
        isBackspace -> theme.accentDeep
        darkFill -> if (theme.isDark) Color(0xFFD8D8DB) else Color(0xFF3A3D42)
        else -> theme.keyFaceBottom
    }
    val inkColor = when {
        isBackspace -> Color.White
        darkFill -> if (theme.isDark) Color(0xFF26282B) else Color.White
        else -> theme.keyText
    }
    val isSpace = key.action == KeyAction.SPACE
    // Press: drop 3dp (space 3.5), scale 0.94 (space 0.97).
    val pressScale = 1f - pressFraction * if (isSpace) 0.03f else 0.06f
    val waveScale = 1f + wave.value * 0.12f
    val pressDropPx = with(density) {
        ((if (isSpace) 3.5f else 3f) * pressFraction).dp.toPx()
    }
    val wavePx = with(density) { (-10f * wave.value).dp.toPx() }
    val tremorPx = with(density) { (0.7f * tremor.value).dp.toPx() }

    Box(contentAlignment = Alignment.Center) {
        // Soft shadow pool under the key; tightens as the key sinks.
        val shadowAlpha = (if (theme.isDark) 0.45f else 0.16f) *
            (1f - pressFraction * 0.7f)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        0,
                        ((2f - 1.5f * pressFraction) * with(density) { 1.dp.toPx() } +
                            wavePx + tremorPx).roundToInt(),
                    )
                }
                .size((faceWidth + 5f).dp, (faceHeight + 5f).dp)
                .clip(shape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = shadowAlpha),
                            Color.Black.copy(alpha = shadowAlpha * 0.45f),
                            Color.Transparent,
                        ),
                        radius = with(density) {
                            (maxOf(faceWidth, faceHeight) * 0.62f).dp.toPx()
                        },
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(0, (pressDropPx + wavePx + tremorPx).roundToInt()) }
                .scale(pressScale * waveScale)
                .size(faceWidth.dp, faceHeight.dp)
                .clip(shape)
                .background(ring),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Thin 1.8dp metal ring; the air around the key
                    // is where the lever rods show.
                    .padding(1.8.dp)
                    .clip(innerShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(faceTop, faceBottom),
                            center = Offset(
                                with(density) { (faceWidth * 0.38f).dp.toPx() },
                                with(density) { (faceHeight * 0.30f).dp.toPx() },
                            ),
                            radius = with(density) { (maxOf(faceWidth, faceHeight) * 0.85f).dp.toPx() },
                        ),
                    )
                    .border(0.75.dp, theme.divider, innerShape),
                contentAlignment = Alignment.Center,
            ) {
                // Domed face: top highlight + bottom shade.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = if (theme.isDark) 0.10f else 0.35f),
                                0.40f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to Color.Black.copy(
                                    alpha = if (theme.isDark) 0.25f else 0.06f,
                                ),
                            ),
                        ),
                )
                when (key.action) {
                    KeyAction.SHIFT -> Box(contentAlignment = Alignment.Center) {
                        ShiftIcon(inkColor, Modifier.size(15.dp))
                        if (shift == ShiftState.CAPS) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 4.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(theme.accent),
                            )
                        }
                    }
                    KeyAction.BACKSPACE -> BackspaceIcon(inkColor, Modifier.size(16.dp))
                    KeyAction.ENTER -> EnterIcon(inkColor, Modifier.size(15.dp))
                    KeyAction.EMOJI -> SmileIcon(inkColor, Modifier.size(17.dp))
                    KeyAction.SPACE -> Unit // long plain pill, no text
                    else -> {
                        // Letters follow the shift state: lowercase
                        // when shift is off, uppercase when armed.
                        val label = if (!key.hindi && key.label.length == 1 &&
                            key.label[0].isLetter() && key.action == KeyAction.CHAR
                        ) {
                            if (shift == ShiftState.OFF) {
                                key.label.lowercase()
                            } else {
                                key.label.uppercase()
                            }
                        } else {
                            key.label
                        }
                        Text(
                            text = label,
                            color = inkColor,
                            fontSize = when {
                                key.small -> 12.5.sp
                                key.action == KeyAction.PERIOD ||
                                    key.action == KeyAction.COMMA -> 16.sp
                                key.hindi && key.label.length > 2 -> (13f * scale).sp
                                key.hindi -> (15f * scale).sp
                                key.label.length == 1 && !key.label[0].isLetter() ->
                                    (14f * scale).sp
                                else -> (14.5f * scale).coerceIn(12f, 17f).sp
                            },
                            fontWeight = if (key.small) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            fontFamily = FontFamily.SansSerif,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (holding && holdProgress.value > 0f) {
            Canvas(modifier = Modifier.size((faceWidth + 7f).dp, (faceHeight + 7f).dp)) {
                drawArc(
                    color = theme.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * holdProgress.value,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}


@Composable
private fun AltPopup(theme: KbTheme, popup: PopupState, containerWidthPx: Int) {
    val density = LocalDensity.current
    val btnDp = 38f
    val gapDp = 5f
    val padDp = 7f
    val popupWidthDp = popup.key.alts.size * btnDp +
        (popup.key.alts.size - 1) * gapDp + padDp * 2
    val popupWidthPx = with(density) { popupWidthDp.dp.toPx() }
    val leftPx = (popup.anchor.center.x - popupWidthPx / 2).coerceIn(
        with(density) { 6.dp.toPx() },
        (containerWidthPx - popupWidthPx - with(density) { 6.dp.toPx() })
            .coerceAtLeast(with(density) { 6.dp.toPx() }),
    )
    val topPx = popup.anchor.top - with(density) { 58.dp.toPx() }
    Row(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .clip(RoundedCornerShape(14.dp))
            .background(theme.panelBg)
            .border(1.dp, theme.divider, RoundedCornerShape(14.dp))
            .padding(padDp.dp),
        horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
    ) {
        popup.key.alts.forEachIndexed { index, alt ->
            val selected = index == popup.selected
            Box(
                modifier = Modifier
                    .size(btnDp.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            Brush.radialGradient(listOf(theme.accent, theme.accentDeep))
                        } else {
                            Brush.radialGradient(
                                listOf(theme.keyFaceTop, theme.keyFaceBottom),
                            )
                        },
                    )
                    .border(
                        1.8.dp,
                        if (theme.isDark) Color(0xFF4A4D52) else Color(0xFFB4B9BF),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    alt,
                    color = if (selected) Color.White else theme.keyText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PreviewBubble(
    theme: KbTheme,
    label: String,
    anchor: Rect,
    containerWidthPx: Int,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { 44.dp.toPx() }
    val leftPx = (anchor.center.x - sizePx / 2).coerceIn(
        0f,
        (containerWidthPx - sizePx).coerceAtLeast(0f),
    )
    val topPx = anchor.top - with(density) { 52.dp.toPx() }
    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(44.dp)
            .clip(CircleShape)
            .background(theme.panelBg)
            .border(1.5.dp, theme.divider, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = theme.keyText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.SansSerif,
            maxLines = 1,
        )
    }
}
