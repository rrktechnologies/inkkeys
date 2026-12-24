package com.atollixglobal.inkkeys.ime

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.atollixglobal.inkkeys.Ink
import com.atollixglobal.inkkeys.KbTheme
import com.atollixglobal.inkkeys.Prefs
import com.atollixglobal.inkkeys.ui.BackspaceIcon
import com.atollixglobal.inkkeys.ui.ClipboardIcon
import com.atollixglobal.inkkeys.ui.CursorLeftIcon
import com.atollixglobal.inkkeys.ui.CursorRightIcon
import com.atollixglobal.inkkeys.ui.EnterIcon
import com.atollixglobal.inkkeys.ui.MicIcon
import com.atollixglobal.inkkeys.ui.ResizeIcon
import com.atollixglobal.inkkeys.ui.SettingsIcon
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
import kotlin.random.Random

enum class ToolbarAction { CLIPBOARD, EMOJI, VOICE, LANG, CURSOR_LEFT, CURSOR_RIGHT, RESIZE, SETTINGS }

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
 * The typewriter itself: cream plate, round metal-ring keys, toolbar,
 * suggestions, emoji/clipboard panels and the voice wave bar.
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
    resizeOpen: Boolean,
    windowShown: Boolean,
    callbacks: KbCallbacks,
) {
    val hindi = layout == Layout.HINDI || layout == Layout.HINDI_SHIFT ||
        (layout == Layout.SYMBOLS && settings.language == Prefs.LANG_HI)
    // v3 reel-match geometry: the key IS the hero. Base unit 37dp
    // (v2: 34.5, and a hidden second shrink made the real face ~31dp).
    // With 4dp side padding and 2dp gaps the face lands at ~36.4dp on
    // a 390dp phone — a big round key with a 4.5dp metal ring.
    val ks = 37f * settings.heightPercent / 100f
    val kfac = if (layout == Layout.HINDI || layout == Layout.HINDI_SHIFT) 0.96f else 1f
    val keyH = ks * kfac
    // Above 100% resize the gaps and side padding give up their space
    // so the circle itself grows (never an ellipse: face height always
    // follows face width for round keys, see KeyFace).
    val over = (settings.heightPercent - 100).coerceAtLeast(0)
    val gapDp = (2f - over * 0.05f).coerceAtLeast(0.9f)
    val sidePadDp = if (over > 0) 2f else 4f

    val fullRows = remember(layout, shift, settings.numberRow, emailField, settings.language) {
        when (layout) {
            Layout.ALPHA -> KeyDefs.alphaRows(shift, settings.numberRow, emailField)
            Layout.HINDI -> KeyDefs.hindiRows(settings.numberRow)
            Layout.HINDI_SHIFT -> KeyDefs.hindiShiftRows(settings.numberRow)
            Layout.SYMBOLS -> KeyDefs.symbolRows(
                spaceLabel = if (settings.language == Prefs.LANG_HI) "स्पेस" else "SPACE",
                spaceHindi = settings.language == Prefs.LANG_HI,
            )
        }
    }
    val rows = if (panel == Panel.NONE) fullRows else listOf(fullRows.last())
    val panelHeight = ((fullRows.size - 1) * keyH + (fullRows.size - 2).coerceAtLeast(0) * 5f).dp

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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(plateTop, plateBottom))),
    ) {
        // Machine plate: paper grain, bevelled edge, corner screws.
        // The plate is a material, not a flat cream card.
        PlateTexture(theme = theme, modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(theme.topBorder))
            if (voiceState != VoiceState.IDLE) {
                // Voice takes the exact space of toolbar + suggestions
                // (52dp), so the keyboard never jumps taller and the
                // app content above never bounces.
                VoiceWaveBar(voiceState, rmsLevel, partialText) {
                    callbacks.onToolbar(ToolbarAction.VOICE)
                }
            } else {
                Toolbar(
                    theme = theme,
                    hindi = settings.language == Prefs.LANG_HI,
                    panel = panel,
                    voiceActive = false,
                    secureField = secureField,
                    resizeOpen = resizeOpen,
                    onToolbar = callbacks.onToolbar,
                )
                SuggestionStrip(
                    theme = theme,
                    suggestions = suggestions,
                    suggestionsOn = settings.suggestions,
                    stripMessage = stripMessage,
                    hindi = hindi,
                    onSuggestion = callbacks.onSuggestion,
                )
            }
            if (resizeOpen && voiceState == VoiceState.IDLE) {
                ResizeBar(settings.heightPercent, callbacks.onResize)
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
                        .padding(
                            start = sidePadDp.dp, end = sidePadDp.dp,
                            top = 2.dp, bottom = 11.dp,
                        ),
                ) {
                    when (panel) {
                        Panel.EMOJI -> EmojiPanel(
                            height = panelHeight,
                            recentEmoji = recentEmoji,
                            onEmojiPick = callbacks.onEmojiPick,
                        )
                        Panel.CLIPBOARD -> ClipboardPanel(
                            height = panelHeight,
                            items = clipHistory,
                            secureField = secureField,
                            callbacks = callbacks,
                        )
                        Panel.NONE -> Unit
                    }
                    if (panel != Panel.NONE) Spacer(Modifier.height(5.dp))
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
                                        key.alts.isNotEmpty() && key.action == KeyAction.CHAR -> {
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
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            rows.forEach { row ->
                                KeyRow(
                                    theme = theme,
                                    row = row,
                                    ks = ks,
                                    kfac = kfac,
                                    keyH = keyH,
                                    gapDp = gapDp,
                                    shift = shift,
                                    pressedIds = pressedIds,
                                    holdingId = holdingId,
                                    waveChar = waveChar,
                                    waveTick = waveTick,
                                    onBounds = { id, rect -> bounds[id] = rect },
                                    containerPos = { containerPos },
                                )
                            }
                        }
                        // Long-press popup, anchored above its key.
                        popup?.let { p ->
                            AltPopup(popup = p, containerWidthPx = containerSize.width)
                        }
                        // Press preview bubble (never in password fields).
                        if (!secureField && popup == null) {
                            for (row in rows) for (key in row) {
                                if (key.id in pressedIds && key.action == KeyAction.CHAR) {
                                    bounds[key.id]?.let { rect ->
                                        PreviewBubble(key.label, rect, containerSize.width)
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
                    .background(Ink.Text)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(message, color = Ink.Bg, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ---- toolbar / resize / suggestions / voice --------------------------------

@Composable
private fun Toolbar(
    theme: KbTheme,
    hindi: Boolean,
    panel: Panel,
    voiceActive: Boolean,
    secureField: Boolean,
    resizeOpen: Boolean,
    onToolbar: (ToolbarAction) -> Unit,
) {
    val activeBg = Color(0xFFB98A35).copy(alpha = 0.22f)
    // Slim toolbar (26dp): the keys are the hero, not the strip above
    // them. Icons sit in shallow inset wells pressed into the plate.
    val insetBg = if (theme.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0xFF372A12).copy(alpha = 0.05f)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val iconColor = theme.toolbarIcon
        ToolButton(ToolbarAction.CLIPBOARD, "Clipboard", activeBg, insetBg, onToolbar, active = panel == Panel.CLIPBOARD) {
            ClipboardIcon(iconColor, Modifier.size(17.dp))
        }
        ToolButton(ToolbarAction.EMOJI, "Emoji", activeBg, insetBg, onToolbar, active = panel == Panel.EMOJI) {
            SmileIcon(iconColor, Modifier.size(17.dp))
        }
        ToolButton(
            ToolbarAction.VOICE, "Voice typing", activeBg, insetBg, onToolbar,
            active = voiceActive, dimmed = secureField,
        ) {
            MicIcon(if (voiceActive) Ink.Gold else iconColor, Modifier.size(17.dp))
        }
        ToolButton(ToolbarAction.LANG, "Switch language", activeBg, insetBg, onToolbar, weight = 1.5f) {
            Text(
                text = if (hindi) "हिं ⇄ EN" else "EN ⇄ हिं",
                color = iconColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        ToolButton(ToolbarAction.CURSOR_LEFT, "Cursor left", activeBg, insetBg, onToolbar) {
            CursorLeftIcon(iconColor, Modifier.size(17.dp))
        }
        ToolButton(ToolbarAction.CURSOR_RIGHT, "Cursor right", activeBg, insetBg, onToolbar) {
            CursorRightIcon(iconColor, Modifier.size(17.dp))
        }
        ToolButton(ToolbarAction.RESIZE, "Keyboard size", activeBg, insetBg, onToolbar, active = resizeOpen) {
            ResizeIcon(iconColor, Modifier.size(17.dp))
        }
        ToolButton(ToolbarAction.SETTINGS, "Settings", activeBg, insetBg, onToolbar) {
            SettingsIcon(iconColor, Modifier.size(17.dp))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolButton(
    action: ToolbarAction,
    label: String,
    activeBg: Color,
    insetBg: Color,
    onToolbar: (ToolbarAction) -> Unit,
    active: Boolean = false,
    dimmed: Boolean = false,
    weight: Float = 1f,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .height(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeBg else insetBg)
            .clickable { onToolbar(action) }
            .semantics { contentDescription = label }
            .alpha(if (dimmed) 0.35f else 1f),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ResizeBar(percent: Int, onResize: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Small", color = Ink.Muted, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        Slider(
            value = percent.toFloat(),
            onValueChange = { onResize(it.roundToInt().coerceIn(80, 118)) },
            valueRange = 80f..118f,
            steps = 37,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Ink.Gold,
                activeTrackColor = Ink.Gold,
                inactiveTrackColor = Ink.SwitchOff,
            ),
        )
        Text("Big", color = Ink.Muted, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "$percent%",
            color = Ink.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(42.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun SuggestionStrip(
    theme: KbTheme,
    suggestions: List<Suggestions.Item>,
    suggestionsOn: Boolean,
    stripMessage: String?,
    hindi: Boolean,
    onSuggestion: (Suggestions.Item) -> Unit,
) {
    // Slim strip (26dp): toolbar 28 + strip 26 = ~54dp above the keys,
    // down from v2's 72dp flat patti. Reel feel: keys first.
    Box(
        modifier = Modifier.fillMaxWidth().height(26.dp).padding(bottom = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            stripMessage != null -> Text(
                text = stripMessage,
                color = theme.suggText,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            !suggestionsOn -> Text(
                text = "Suggestions off — turn on in Settings",
                color = theme.hintText,
                fontSize = 11.5.sp,
            )
            suggestions.isNotEmpty() -> Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                suggestions.forEach { item ->
                    Box(
                        modifier = Modifier
                            .widthIn(max = 124.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(theme.suggBg)
                            .border(1.dp, theme.suggBorder, RoundedCornerShape(99.dp))
                            .clickable { onSuggestion(item) }
                            .padding(horizontal = 14.dp, vertical = 2.5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.text,
                            color = theme.suggText,
                            fontSize = if (item.isEmoji) 15.sp else 13.5.sp,
                            fontFamily = if (item.isEmoji) FontFamily.Default else FontFamily.Serif,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            else -> Text(
                text = if (hindi) {
                    "Hindi layout — the shift key holds the rest of the akshar"
                } else {
                    "Round keys, real clack — long-press a key for symbols"
                },
                color = theme.hintText,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun VoiceWaveBar(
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
    // Fixed 54dp — exactly the toolbar + suggestion strip it replaces,
    // so the keyboard height never jumps when voice starts or ends.
    Column(
        modifier = Modifier.fillMaxWidth().height(54.dp)
            .padding(horizontal = 14.dp, vertical = 3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(30.dp),
        ) {
            Text(
                text = when (state) {
                    VoiceState.CONNECTING -> "CONNECTING"
                    VoiceState.PROCESSING -> "PROCESSING"
                    else -> "LISTENING"
                },
                color = Ink.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            Row(
                modifier = Modifier.weight(1f).height(30.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Breathing floor: even in silence the wave stays alive
                // (slow sine), and real voice rises above it.
                val breathing = 0.16f + 0.07f * sin(phase * 0.32).toFloat()
                val shown = maxOf(level, breathing)
                val bars = 28
                for (i in 0 until bars) {
                    // Bell weight: centre bars rise higher, like the mockup.
                    val bell = 0.35f + 0.65f * sin(Math.PI * (i + 0.5) / bars).toFloat()
                    val wobble = 0.55f + 0.45f * abs(sin(phase * 0.9 + i * 0.55)).toFloat()
                    val h = 4f + (shown * 22f * bell * wobble)
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.verticalGradient(listOf(Ink.GoldLight, Ink.Gold)),
                            ),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFB98A35).copy(alpha = 0.22f))
                    .clickable { onStop() }
                    .semantics { contentDescription = "Stop voice typing" },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = Ink.Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        // Live partial words, one line, inside the reserved height.
        Text(
            text = partialText.ifBlank { "Speak — the machine types by itself" },
            color = if (partialText.isBlank()) Ink.Faint2 else Ink.Gold,
            fontSize = 12.5.sp,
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
    height: androidx.compose.ui.unit.Dp,
    recentEmoji: List<String>,
    onEmojiPick: (String) -> Unit,
) {
    // 0 = Recent, 1..7 = categories. Default Smileys, like the mockup.
    var selected by remember { mutableIntStateOf(1) }
    val chipLabels = listOf("Recent") + KeyDefs.emojiCategories.map { it.first }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.Bg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            chipLabels.forEachIndexed { index, label ->
                val isSelected = index == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (isSelected) Ink.Gold else Ink.Surface)
                        .border(
                            1.5.dp,
                            if (isSelected) Ink.Gold else Ink.BorderStrong,
                            RoundedCornerShape(99.dp),
                        )
                        .clickable { selected = index }
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                ) {
                    Text(
                        label,
                        color = if (isSelected) Color.White else Ink.InkSoft,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val emojis = if (selected == 0) {
            recentEmoji
        } else {
            KeyDefs.emojiCategories[selected - 1].second
        }
        if (emojis.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No recent emoji yet — pick one and it will wait here.",
                    color = Ink.Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(emojis) { emoji ->
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Ink.Surface)
                            .border(1.dp, Ink.BorderSoft, RoundedCornerShape(12.dp))
                            .clickable { onEmojiPick(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 24.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardPanel(
    height: androidx.compose.ui.unit.Dp,
    items: List<Prefs.ClipItem>,
    secureField: Boolean,
    callbacks: KbCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.Bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (secureField) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Clipboard is off in password fields.",
                    color = Ink.Muted,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (items.isEmpty()) Ink.SwitchOff else Ink.Gold)
                    .clickable(enabled = items.isNotEmpty()) { callbacks.onClipPasteLatest() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Paste latest", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ink.Surface)
                    .border(1.5.dp, Ink.BorderStrong, RoundedCornerShape(12.dp))
                    .clickable { callbacks.onClipCopySelection() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Copy selection", color = Ink.InkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.ChipDelBg)
                        .clickable { callbacks.onClipClear() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Clear", color = Ink.Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Clipboard history is empty.\nCopy something and it will appear here — on this phone only.",
                    color = Ink.Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.text }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.Surface)
                            .border(1.5.dp, Ink.Border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.text,
                                color = Ink.Text,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(clipTimeLabel(item.timeMs), color = Ink.Faint, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Ink.Gold)
                                .clickable { callbacks.onClipPaste(item) }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                        ) {
                            Text("Paste", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Ink.ChipDelBg)
                                .clickable { callbacks.onClipDelete(item) }
                                .semantics { contentDescription = "Delete clip" }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text("✕", color = Ink.Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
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
 * Silver metal ring: conic stops from the mockup, rotated so the
 * gradient starts at 215 degrees (mockup `conic-gradient(from 215deg)`)
 * — the bright facet sits top-left, like light on a real metal ring.
 * Compose sweep gradients always start at 3 o'clock, so the stops
 * themselves are rotated (CSS 215deg from top = 125deg from 3 o'clock
 * = 0.347 of a turn) with wrap-around interpolation.
 */
private fun ringBrush(): Brush {
    val stops = listOf(
        0.00f to Color(0xFF7E7E7E),
        0.18f to Color(0xFFE9E9E9),
        0.38f to Color(0xFF8A8A8A),
        0.55f to Color(0xFFF2F2F2),
        0.75f to Color(0xFF757575),
        0.90f to Color(0xFFDCDCDC),
        1.00f to Color(0xFF7E7E7E),
    )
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
 * The machine plate's material: fine paper grain (a pre-rendered
 * noise tile, ~5% alpha), a bevelled top edge (highlight line above,
 * shade below) and two screw heads in the bottom corners. Flat cream
 * was v2's "settings card" problem; this is the typewriter body.
 */
@Composable
private fun PlateTexture(theme: KbTheme, modifier: Modifier = Modifier) {
    val grain = remember {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rng = Random(20261224)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val v = rng.nextInt(256)
            // Sparse speckle: most pixels near-invisible, a few darker.
            val a = if (rng.nextFloat() < 0.12f) rng.nextInt(40, 110) else rng.nextInt(0, 26)
            pixels[i] = (a shl 24) or (v shl 16) or (v shl 8) or v
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        bitmap.asImageBitmap()
    }
    val dark = theme.isDark
    Canvas(modifier = modifier) {
        // Grain tile across the whole plate.
        val tile = grain.width.toFloat()
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                drawImage(
                    image = grain,
                    dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                    alpha = if (dark) 0.35f else 0.5f,
                )
                x += tile
            }
            y += tile
        }
        // Bevel: light catches the top edge, shade under it.
        drawLine(
            color = Color.White.copy(alpha = if (dark) 0.10f else 0.55f),
            start = Offset(0f, 1.5f),
            end = Offset(size.width, 1.5f),
            strokeWidth = 1.5f,
        )
        drawLine(
            color = Color(0xFF372A12).copy(alpha = if (dark) 0.35f else 0.14f),
            start = Offset(0f, 4f),
            end = Offset(size.width, 4f),
            strokeWidth = 2f,
        )
        // Bottom shade so the plate has a lower edge too.
        drawLine(
            color = Color(0xFF372A12).copy(alpha = if (dark) 0.45f else 0.18f),
            start = Offset(0f, size.height - 1.5f),
            end = Offset(size.width, size.height - 1.5f),
            strokeWidth = 2f,
        )
        // Screw heads, bottom corners.
        val screwR = 4.2.dp.toPx()
        // In the bottom padding strip, clear of the bottom-row keys.
        val screwCentres = listOf(
            Offset(9.dp.toPx(), size.height - 6.5.dp.toPx()),
            Offset(size.width - 9.dp.toPx(), size.height - 6.5.dp.toPx()),
        )
        screwCentres.forEachIndexed { index, centre ->
            drawCircle(
                color = if (dark) Color(0xFF454C5E) else Color(0xFFC9BFA6),
                radius = screwR,
                center = centre,
            )
            drawCircle(
                color = Color(0xFF372A12).copy(alpha = 0.35f),
                radius = screwR,
                center = centre,
                style = Stroke(width = 1f),
            )
            // Slot, each screw turned a little differently.
            val angle = if (index == 0) 0.6f else -0.9f
            val dx = kotlin.math.cos(angle) * screwR * 0.72f
            val dy = kotlin.math.sin(angle) * screwR * 0.72f
            drawLine(
                color = Color(0xFF372A12).copy(alpha = 0.55f),
                start = Offset(centre.x - dx, centre.y - dy),
                end = Offset(centre.x + dx, centre.y + dy),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun KeyRow(
    theme: KbTheme,
    row: List<KeyDef>,
    ks: Float,
    kfac: Float,
    keyH: Float,
    gapDp: Float,
    shift: ShiftState,
    pressedIds: Set<String>,
    holdingId: String?,
    waveChar: Char?,
    waveTick: Int,
    onBounds: (String, Rect) -> Unit,
    containerPos: () -> Offset,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
        // The 9-letter home row sits indented, like a real typewriter bank.
        val isHomeRow = row.size == 9 && row.first().id == "c_a"
        val sidePad = if (isHomeRow) (ks * 0.55f).dp else 0.dp
        val innerWidth = maxWidth - sidePad * 2
        // True cell width: gaps come out first, then weights share the
        // rest. (v2 ignored the gaps here and then shrank the face a
        // second time — the hidden shrink that made keys look small.)
        val available = innerWidth.value - gapDp * (row.size - 1)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = sidePad),
            horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
        ) {
            row.forEachIndexed { index, key ->
                val cellWidth = available * (key.weight / totalWeight)
                // Sympathetic tremor: a pressed neighbour makes this key
                // shiver a little, like linkage bars on a real machine.
                val neighbourPressed =
                    (index > 0 && row[index - 1].id in pressedIds) ||
                        (index < row.lastIndex && row[index + 1].id in pressedIds)
                Box(
                    modifier = Modifier
                        .weight(key.weight)
                        .height(keyH.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - containerPos()
                            onBounds(
                                key.id,
                                Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat())),
                            )
                        }
                        .semantics { contentDescription = key.label },
                    contentAlignment = Alignment.Center,
                ) {
                    KeyFace(
                        theme = theme,
                        key = key,
                        cellWidthDp = cellWidth,
                        gapDp = gapDp,
                        ks = ks,
                        kfac = kfac,
                        keyH = keyH,
                        pressed = key.id in pressedIds,
                        neighbourPressed = neighbourPressed,
                        holding = key.id == holdingId,
                        shift = shift,
                        waveChar = waveChar,
                        waveTick = waveTick,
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
    gapDp: Float,
    ks: Float,
    kfac: Float,
    keyH: Float,
    pressed: Boolean,
    neighbourPressed: Boolean,
    holding: Boolean,
    shift: ShiftState,
    waveChar: Char?,
    waveTick: Int,
) {
    val density = LocalDensity.current
    val ring = remember { ringBrush() }
    val heavy = key.action == KeyAction.SPACE || key.action == KeyAction.SHIFT ||
        key.action == KeyAction.BACKSPACE || key.action == KeyAction.ENTER

    // Committed stroke: every press is a full typewriter stroke —
    // plunge (~44 ms), dwell at the bottom (~46 ms), spring return —
    // even if the finger lifts early. A half-pressed key never shows.
    // Heavy keys (space/shift/back/enter) stroke a little slower.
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
            // Finish the plunge if the finger beat it, hold the dwell,
            // then spring back with a visible overshoot.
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

    // Possessed-mode wave: this key leaps up and grows on its turn.
    // Matches letters, digits, punctuation, space and Hindi keys
    // (by label or by matra output), so Hindi/digit voice waves too.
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
    // Face = the whole cell (no second shrink). At big resize the face
    // may lean into the gap a little so the circle truly grows.
    val maxFaceW = if (wide) {
        minOf(cellWidthDp, ks * kfac * key.weight * 1.35f)
    } else {
        ks * kfac * key.weight
    }
    val faceWidth = minOf(cellWidthDp + gapDp * 0.8f, maxFaceW).coerceAtLeast(20f)
    // Circle always: height follows width when the cell is narrow
    // (one-hand), so keys never turn into ellipses.
    val faceHeight = if (wide) keyH else minOf(keyH, faceWidth)
    val shape = if (wide) RoundedCornerShape(19.dp) else CircleShape
    val innerShape = if (wide) RoundedCornerShape(15.dp) else CircleShape
    val active = key.action == KeyAction.SHIFT && shift != ShiftState.OFF
    val faceTop = if (active) Color(0xFFF4CF7D) else theme.keyFaceTop
    val faceBottom = if (active) Color(0xFFDFAE4E) else theme.keyFaceBottom
    val inkColor = if (active) Color(0xFF3A2A08) else theme.keyText
    val isSpace = key.action == KeyAction.SPACE
    // Deep press: drop ~4dp, scale ~0.92 (space a touch gentler).
    val pressScale = 1f - pressFraction * if (isSpace) 0.04f else 0.08f
    val waveScale = 1f + wave.value * 0.12f
    val pressDropPx = with(density) {
        ((if (isSpace) 4.5f else 4f) * pressFraction).dp.toPx()
    }
    val wavePx = with(density) { (-10f * wave.value).dp.toPx() }
    val tremorPx = with(density) { (0.7f * tremor.value).dp.toPx() }

    Box(contentAlignment = Alignment.Center) {
        // Blurred key shadow: a soft radial pool under the key that
        // tightens and fades as the key sinks — the gap closing.
        val shadowAlpha = 0.38f * (1f - pressFraction * 0.75f)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        0,
                        ((1f - pressFraction) * with(density) { 4.dp.toPx() } +
                            wavePx + tremorPx).roundToInt(),
                    )
                }
                .size((faceWidth + 9f).dp, (faceHeight + 9f).dp)
                .clip(shape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF372A12).copy(alpha = shadowAlpha),
                            Color(0xFF372A12).copy(alpha = shadowAlpha * 0.45f),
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
                    // 4.5dp metal ring (v2: 3dp hairline).
                    .padding(4.5.dp)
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
                    .border(1.dp, Color(0xFF5A4B2D).copy(alpha = 0.25f), innerShape),
                contentAlignment = Alignment.Center,
            ) {
                // Domed face: inset top highlight + bottom shade, so the
                // ivory disc bulges like a real keycap instead of lying flat.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = if (theme.isDark) 0.16f else 0.55f),
                                0.38f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to Color(0xFF785F32).copy(
                                    alpha = if (theme.isDark) 0.30f else 0.22f,
                                ),
                            ),
                        ),
                )
                when (key.action) {
                    KeyAction.SHIFT -> Box(contentAlignment = Alignment.Center) {
                        ShiftIcon(inkColor, Modifier.size(17.dp))
                        if (shift == ShiftState.CAPS) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 12.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(inkColor),
                            )
                        }
                    }
                    KeyAction.BACKSPACE -> BackspaceIcon(inkColor, Modifier.size(17.dp))
                    KeyAction.ENTER -> EnterIcon(inkColor, Modifier.size(17.dp))
                    KeyAction.SPACE -> Text(
                        text = key.label,
                        color = inkColor,
                        fontSize = if (key.hindi) 12.sp else 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = if (key.hindi) 0.sp else 3.sp,
                        maxLines = 1,
                    )
                    else -> Text(
                        text = key.label,
                        color = inkColor,
                        fontSize = when {
                            key.small -> 11.5.sp
                            key.hindi && key.label.length > 2 -> (ks * 0.36f).sp
                            key.hindi -> (ks * 0.44f).sp
                            else -> (ks * 0.42f).sp
                        },
                        fontWeight = if (key.hindi) FontWeight.Medium else FontWeight.Bold,
                        fontFamily = if (key.hindi) FontFamily.Default else FontFamily.Serif,
                        maxLines = 1,
                    )
                }
            }
        }
        if (holding && holdProgress.value > 0f) {
            Canvas(modifier = Modifier.size((faceWidth + 7f).dp, (faceHeight + 7f).dp)) {
                drawArc(
                    color = Ink.GoldLight,
                    startAngle = -90f,
                    sweepAngle = 360f * holdProgress.value,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun AltPopup(popup: PopupState, containerWidthPx: Int) {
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
            .clip(RoundedCornerShape(15.dp))
            .background(Ink.Surface)
            .border(1.5.dp, Ink.BorderStrong, RoundedCornerShape(15.dp))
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
                            Brush.radialGradient(listOf(Color(0xFFF4CF7D), Color(0xFFDFAE4E)))
                        } else {
                            Brush.radialGradient(listOf(Ink.Surface, Ink.SegTrack))
                        },
                    )
                    .border(2.dp, Color(0xFFC9C9C9), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    alt,
                    color = Ink.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PreviewBubble(label: String, anchor: Rect, containerWidthPx: Int) {
    val density = LocalDensity.current
    val sizePx = with(density) { 46.dp.toPx() }
    val leftPx = (anchor.center.x - sizePx / 2).coerceIn(
        0f,
        (containerWidthPx - sizePx).coerceAtLeast(0f),
    )
    val topPx = anchor.top - with(density) { 54.dp.toPx() }
    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(46.dp)
            .clip(CircleShape)
            .background(Ink.Surface)
            .border(1.5.dp, Ink.BorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Ink.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            maxLines = 1,
        )
    }
}
