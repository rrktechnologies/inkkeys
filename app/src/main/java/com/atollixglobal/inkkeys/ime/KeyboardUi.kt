package com.atollixglobal.inkkeys.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.StrokeJoin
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
import com.atollixglobal.inkkeys.ui.GlobeIcon
import com.atollixglobal.inkkeys.ui.MenuIcon
import com.atollixglobal.inkkeys.ui.MicIcon
import com.atollixglobal.inkkeys.ui.SearchIcon
import com.atollixglobal.inkkeys.ui.ShieldIcon
import com.atollixglobal.inkkeys.ui.ShiftIcon
import com.atollixglobal.inkkeys.ui.SmileIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ToolbarAction {
    CLIPBOARD, EMOJI, VOICE, LANG, LANG_EN, LANG_HI,
    CURSOR_LEFT, CURSOR_RIGHT, RESIZE, SETTINGS,
    MENU, INCOGNITO, NUMBER_ROW, THEME_CYCLE, AUTOCORRECT, SWIPE,
    ONE_HAND_FLIP,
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
    /** Emoji picked from search: commit and close the panel. */
    val onEmojiSearchPick: (String) -> Unit,
    val onToolbar: (ToolbarAction) -> Unit,
    val onResize: (Int) -> Unit,
    val onCursorStep: (Int) -> Unit,
    val onClipPaste: (Prefs.ClipItem) -> Unit,
    val onClipDelete: (Prefs.ClipItem) -> Unit,
    val onClipPin: (Prefs.ClipItem) -> Unit,
    val onClipPasteLatest: () -> Unit,
    val onClipCopySelection: () -> Unit,
    val onClipClear: () -> Unit,
    /** Glide composing preview (null clears it). */
    val onGlidePreview: (String?) -> Unit,
    /** Glide finished: word + alternatives for the strip. */
    val onGlideCommit: (String, List<String>) -> Unit,
    val onGlideCancel: () -> Unit,
    /** Backspace swiped left: delete the whole word. */
    val onDeleteWord: () -> Unit,
    /** android.R.id.* context-menu action (select all/copy/cut/paste/undo). */
    val onContextAction: (Int) -> Unit,
)

private data class PopupState(
    val key: KeyDef,
    val anchor: Rect,
    val selected: Int,
    val cancelled: Boolean,
)

/**
 * The typewriter itself, v5: white plate, one-size round keys on
 * single clean lever rods gathering into an evenly spaced basket
 * comb, one red backspace, a plain suggestion strip (menu,
 * suggestions, mic, clipboard). Language lives on the globe key
 * and space long-press. Voice lifts one key at a time by at most
 * 4dp — keys never scatter.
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
    stripMessageError: Boolean,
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
    val scale = settings.heightPercent / 100f // 0.85..1.15
    val rowH = 44f * scale
    val basketDp = 24f * scale
    val gapDp = 2f
    val sidePadDp = 6f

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

    // Emoji / clipboard search: full keyboard below, search bar +
    // results row above. Query typing is intercepted here and
    // never reaches the editor.
    var emojiSearch by remember { mutableStateOf(false) }
    var clipSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchActive = emojiSearch || clipSearch
    LaunchedEffect(panel) {
        if (panel != Panel.EMOJI) emojiSearch = false
        if (panel != Panel.CLIPBOARD) clipSearch = false
        if (panel == Panel.NONE) searchQuery = ""
    }

    // Search always types on a letter layout: opening emoji/clipboard
    // search from the symbols or Hindi-shift layer must not leave the
    // user with only symbols/matra keys for the query.
    val searchRows = remember(layout, shift, settings.numberRow, emailField, settings.language) {
        when (layout) {
            Layout.SYMBOLS -> if (settings.language == Prefs.LANG_HI) {
                KeyDefs.hindiRows(settings.numberRow)
            } else {
                KeyDefs.alphaRows(shift, settings.numberRow, emailField)
            }
            Layout.HINDI_SHIFT -> KeyDefs.hindiRows(settings.numberRow)
            else -> fullRows
        }
    }
    val rows = when {
        searchActive -> searchRows
        panel == Panel.NONE -> fullRows
        else -> listOf(fullRows.last())
    }
    // Panel takes the basket + upper rows' place; the bottom row
    // never moves, so the keyboard height never jumps.
    val panelHeight = (basketDp + fullRows.dropLast(1).sumOf { row ->
        if (row.firstOrNull()?.id?.startsWith("n_") == true) {
            (40f * scale).toDouble()
        } else {
            rowH.toDouble()
        }
    }.toFloat()).dp

    val pressFractions = remember { mutableStateMapOf<String, Float>() }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var containerPos by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var pressedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var holdingId by remember { mutableStateOf<String?>(null) }
    var popup by remember { mutableStateOf<PopupState?>(null) }
    var langPopup by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // ---- voice wave: ONE state for the whole keyboard (v5 fix) ----
    // Per-key animatables froze mid-leap when a new voice letter
    // cancelled every key's effect. Now a single fraction drives a
    // single key; every other key's fraction is literal 0.
    var waveKeyId by remember { mutableStateOf<String?>(null) }
    val waveAnim = remember { Animatable(0f) }
    val rowsForWave by rememberUpdatedState(fullRows)
    LaunchedEffect(waveTick) {
        if (waveTick == 0) return@LaunchedEffect
        val ch = waveChar
        waveKeyId = if (ch == null) {
            null
        } else {
            rowsForWave.flatten().firstOrNull { key ->
                when {
                    key.action == KeyAction.SPACE -> ch == ' '
                    key.action == KeyAction.ENTER -> ch == '\n'
                    key.label.length == 1 ->
                        key.label[0].lowercaseChar() == ch ||
                            (key.output.length == 1 && key.output[0] == ch)
                    else -> key.output.length == 1 && key.output[0] == ch
                }
            }?.id
        }
        waveAnim.snapTo(0f)
        if (waveKeyId != null) {
            waveAnim.animateTo(1f, tween(90, easing = FastOutSlowInEasing))
            delay(40)
            waveAnim.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            waveKeyId = null
        }
    }
    LaunchedEffect(voiceState) {
        if (voiceState == VoiceState.IDLE) {
            waveAnim.animateTo(0f, tween(120, easing = FastOutSlowInEasing))
            waveKeyId = null
        }
    }

    // Glide trail (points in container px) + crossed-letter dots.
    val trailPoints = remember { mutableStateListOf<Offset>() }
    val trailDots = remember { mutableStateListOf<Offset>() }
    var trailFading by remember { mutableStateOf(false) }
    LaunchedEffect(trailFading) {
        if (trailFading) {
            delay(180)
            trailPoints.clear()
            trailDots.clear()
            trailFading = false
        }
    }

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
        langPopup = false
    }
    DisposableEffect(layout, panel) {
        onDispose { cancelTracks() }
    }
    DisposableEffect(Unit) {
        onDispose { cancelTracks() }
    }
    LaunchedEffect(windowShown) {
        if (!windowShown) {
            cancelTracks()
            emojiSearch = false
            clipSearch = false
            searchQuery = ""
        }
    }

    val rowsState by rememberUpdatedState(rows)
    val biasState by rememberUpdatedState(bias)
    val boostState by rememberUpdatedState(nextBoost)
    val callbacksState by rememberUpdatedState(callbacks)
    val searchState by rememberUpdatedState(searchActive)
    val emojiSearchState by rememberUpdatedState(emojiSearch)
    val queryState by rememberUpdatedState(searchQuery)
    val shiftState by rememberUpdatedState(shift)
    val glideEnabledState by rememberUpdatedState(
        settings.swipeTyping && layout == Layout.ALPHA && panel == Panel.NONE &&
            !secureField && !emailField && !searchActive,
    )

    fun findKey(pos: Offset): KeyDef? {
        // Taps in the basket comb zone (above the top row) or the
        // bottom spacer are not key taps — nearest-centre matching
        // would otherwise type the closest letter.
        val rects = rowsState.flatten().mapNotNull { bounds[it.id] }
        if (rects.isNotEmpty()) {
            val slack = with(density) { 4.dp.toPx() }
            if (pos.y < rects.minOf { it.top } - slack ||
                pos.y > rects.maxOf { it.bottom } + slack
            ) {
                return null
            }
        }
        var best: KeyDef? = null
        var bestDist = Float.MAX_VALUE
        for (row in rowsState) for (key in row) {
            val rect = bounds[key.id] ?: continue
            var centre = rect.center
            val b = biasState[key.id]
            if (b != null && b.count >= 3) {
                centre += Offset(
                    (b.dx * 0.6f).coerceIn(-0.15f, 0.15f) * rect.width,
                    (b.dy * 0.6f).coerceIn(-0.15f, 0.15f) * rect.height,
                )
            }
            val dx = pos.x - centre.x
            val dy = (pos.y - centre.y) * 1.15f
            var dist = dx * dx + dy * dy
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
            when {
                voiceState != VoiceState.IDLE -> {
                    VoiceBar(theme, voiceState, rmsLevel, partialText) {
                        callbacks.onToolbar(ToolbarAction.VOICE)
                    }
                }
                searchActive -> {
                    SearchStrip(
                        theme = theme,
                        query = searchQuery,
                        hint = if (emojiSearch) "Search emoji" else "Search clipboard",
                        onBack = {
                            emojiSearch = false
                            clipSearch = false
                            searchQuery = ""
                        },
                        onClear = { searchQuery = "" },
                    )
                    if (emojiSearch) {
                        EmojiResultsRow(
                            theme = theme,
                            query = searchQuery,
                            recentEmoji = recentEmoji,
                            onPick = { emoji ->
                                emojiSearch = false
                                searchQuery = ""
                                callbacks.onEmojiSearchPick(emoji)
                            },
                        )
                    } else {
                        ClipResultsRow(
                            theme = theme,
                            query = searchQuery,
                            items = clipHistory,
                            onPick = { item ->
                                clipSearch = false
                                searchQuery = ""
                                callbacks.onClipPaste(item)
                            },
                        )
                    }
                }
                else -> TopStrip(
                    theme = theme,
                    panel = panel,
                    secureField = secureField,
                    incognito = incognito,
                    suggestions = suggestions,
                    stripMessage = stripMessage,
                    stripMessageError = stripMessageError,
                    onSuggestion = callbacks.onSuggestion,
                    onToolbar = callbacks.onToolbar,
                )
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                // One face diameter D for the WHOLE keyboard (v5).
                val kbWidthDp = maxWidth.value * widthFraction
                val pitch = (kbWidthDp - 2 * sidePadDp - 9 * gapDp) / 10f
                val dBase = (pitch - 6f).coerceIn(24f, 30f)
                // Narrowest round-key cell across all rows. Hindi and
                // symbols row 3 pack 9 round keys between shift/back,
                // so their cells are narrower than the top-row pitch;
                // without this cap faces overlap at 115% (and the old
                // coerceIn(22, pitch-4) crashed when pitch < 26, e.g.
                // one-hand on a small phone or split-screen).
                val minRoundCell = fullRows.minOf { row ->
                    val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
                    var available = kbWidthDp - 2 * sidePadDp - gapDp * (row.size - 1)
                    if (row.size == 9 && row.first().id == "c_a") available -= pitch
                    row.filter {
                        it.action == KeyAction.CHAR || it.action == KeyAction.PERIOD ||
                            it.action == KeyAction.COMMA || it.action == KeyAction.EMOJI ||
                            it.action == KeyAction.GLOBE
                    }.minOf { available * it.weight / totalWeight }
                }
                val faceD = minOf(dBase * scale, pitch - 4f, minRoundCell - 1f)
                    .coerceAtLeast(14f)
                val faceDState by rememberUpdatedState(faceD)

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
                        if (!searchActive) {
                            when (panel) {
                                Panel.EMOJI -> EmojiPanel(
                                    theme = theme,
                                    height = panelHeight,
                                    recentEmoji = recentEmoji,
                                    onEmojiPick = callbacks.onEmojiPick,
                                    onSearchTap = {
                                        searchQuery = ""
                                        emojiSearch = true
                                    },
                                )
                                Panel.CLIPBOARD -> ClipboardPanel(
                                    theme = theme,
                                    height = panelHeight,
                                    items = clipHistory,
                                    secureField = secureField,
                                    incognito = incognito,
                                    callbacks = callbacks,
                                    onSearchTap = {
                                        searchQuery = ""
                                        clipSearch = true
                                    },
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
                                        var glideCandidate: String? = null,
                                        var glideAlternatives: List<String> = emptyList(),
                                        var wordDeleted: Boolean = false,
                                    )

                                    // kind: 0 committed, 1 pending-alt, 2 popup,
                                    // 3 space-pending, 4 backspace, 5 glide,
                                    // 6 globe-pending
                                    val tracks = mutableMapOf<PointerId, Track>()
                                    val glideCrossed = mutableListOf<KeyDef>()
                                    var glidePathPx = 0f
                                    var glideLastPos: Offset? = null

                                    fun exitSearch() {
                                        // State writes from pointerInput go
                                        // through the composition scope.
                                        scope.launch {
                                            emojiSearch = false
                                            clipSearch = false
                                            searchQuery = ""
                                        }
                                    }

                                    fun searchPickFirst() {
                                        if (emojiSearchState) {
                                            val first = EmojiSearch
                                                .search(queryState, recentEmoji)
                                                .firstOrNull()
                                            if (first != null) {
                                                exitSearch()
                                                callbacksState.onEmojiSearchPick(first)
                                            }
                                        } else {
                                            val q = queryState.trim().lowercase()
                                            val first = clipHistory.firstOrNull {
                                                q.isEmpty() || it.text.lowercase().contains(q)
                                            }
                                            if (first != null) {
                                                exitSearch()
                                                callbacksState.onClipPaste(first)
                                            }
                                        }
                                    }

                                    /** Route a key: search query or the editor. */
                                    fun routeKey(t: Track) {
                                        val key = t.key
                                        if (!searchState) {
                                            callbacksState.onKey(
                                                key, t.dxFrac, t.dyFrac, t.normX, t.normY,
                                            )
                                            return
                                        }
                                        when (key.action) {
                                            KeyAction.CHAR, KeyAction.PERIOD,
                                            KeyAction.COMMA -> scope.launch {
                                                searchQuery += key.output.lowercase()
                                            }
                                            KeyAction.SPACE -> scope.launch {
                                                searchQuery += " "
                                            }
                                            KeyAction.BACKSPACE -> {
                                                if (queryState.isEmpty()) {
                                                    exitSearch()
                                                } else {
                                                    scope.launch {
                                                        searchQuery = searchQuery.dropLast(1)
                                                    }
                                                }
                                            }
                                            KeyAction.ENTER -> searchPickFirst()
                                            KeyAction.EMOJI -> exitSearch()
                                            else -> Unit // globe etc. disabled in search
                                        }
                                    }

                                    fun refreshPressed() {
                                        pressedIds = tracks.values
                                            .filter { it.kind != 5 }
                                            .map { it.key.id }
                                            .toSet()
                                    }

                                    fun glideDecode(t: Track) {
                                        val qRect = bounds["c_q"] ?: return
                                        val pitchPx = qRect.width +
                                            with(density) { gapDp.dp.toPx() }
                                        val rowPx = with(density) { rowH.dp.toPx() }
                                        if (pitchPx <= 0f || rowPx <= 0f) return
                                        fun grid(p: Offset) = Glide.Pt(
                                            (p.x - qRect.center.x) / pitchPx,
                                            (p.y - qRect.center.y) / rowPx,
                                        )
                                        val centers = mutableMapOf<Char, Glide.Pt>()
                                        for (row in rowsState) for (k in row) {
                                            if (k.action == KeyAction.CHAR &&
                                                k.label.length == 1 &&
                                                k.label[0].isLetter()
                                            ) {
                                                bounds[k.id]?.let {
                                                    centers[k.label[0].lowercaseChar()] =
                                                        grid(it.center)
                                                }
                                            }
                                        }
                                        val crossed = glideCrossed
                                            .joinToString("") { it.label.lowercase() }
                                        val results = Glide.decode(
                                            trail = trailPoints.map { grid(it) },
                                            centers = centers,
                                            crossed = crossed,
                                            words = Suggestions.englishWords(),
                                            learned = Suggestions.learnedEnglish(),
                                        )
                                        t.glideCandidate = results.firstOrNull()
                                        t.glideAlternatives = results.drop(1)
                                        callbacksState.onGlidePreview(t.glideCandidate)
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
                                                routeKey(t)
                                                if (!searchState) {
                                                    t.job = scope.launch {
                                                        delay(350)
                                                        val started = System.currentTimeMillis()
                                                        while (isActive) {
                                                            callbacksState.onKeyRepeat(key)
                                                            val elapsed =
                                                                System.currentTimeMillis() - started
                                                            delay(if (elapsed > 1150) 35 else 55)
                                                        }
                                                    }.also { registerTrackJob(it) }
                                                }
                                            }
                                            key.action == KeyAction.SPACE -> {
                                                t.kind = 3
                                                if (!searchState) {
                                                    // Long-press space = language.
                                                    t.job = scope.launch {
                                                        delay(350)
                                                        if (tracks[id] === t && !t.swiped) {
                                                            t.swiped = true
                                                            callbacksState.onToolbar(
                                                                ToolbarAction.LANG,
                                                            )
                                                        }
                                                    }.also { registerTrackJob(it) }
                                                }
                                            }
                                            key.action == KeyAction.GLOBE -> {
                                                t.kind = 6
                                                if (!searchState) {
                                                    t.job = scope.launch {
                                                        delay(350)
                                                        if (tracks[id] === t && t.kind == 6) {
                                                            t.kind = 0
                                                            t.swiped = true
                                                            langPopup = true
                                                        }
                                                    }.also { registerTrackJob(it) }
                                                }
                                            }
                                            (key.alts.isNotEmpty() &&
                                                (key.action == KeyAction.CHAR ||
                                                    key.action == KeyAction.PERIOD ||
                                                    key.action == KeyAction.COMMA)) ||
                                                (glideEnabledState &&
                                                    key.action == KeyAction.CHAR &&
                                                    key.label.length == 1 &&
                                                    key.label[0].isLetter()) -> {
                                                // Pending: tap commits on lift,
                                                // a slide becomes glide. Letters
                                                // without alts (h, k, d, f…)
                                                // must pend too, or glide can
                                                // never start on them.
                                                t.kind = 1
                                                if (key.alts.isNotEmpty()) {
                                                    holdingId = key.id
                                                }
                                                t.job = if (key.alts.isEmpty()) {
                                                    null
                                                } else scope.launch {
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
                                            else -> routeKey(t)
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
                                                        for (other in tracks.values) {
                                                            if (other.kind == 1 || other.kind == 3) {
                                                                other.job?.cancel()
                                                                if (other.kind == 1 || !other.swiped) {
                                                                    routeKey(other)
                                                                }
                                                                other.kind = 0
                                                                if (holdingId == other.key.id) {
                                                                    holdingId = null
                                                                }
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
                                                                if ((pos - t.downPos).getDistance() >
                                                                    with(density) { 10.dp.toPx() }
                                                                ) {
                                                                    // Moving: cursor swipe,
                                                                    // not a language hold.
                                                                    t.job?.cancel()
                                                                }
                                                                val steps =
                                                                    ((pos.x - t.anchorX) / swipeStepPx)
                                                                        .toInt()
                                                                if (steps != 0 && !searchState) {
                                                                    repeat(abs(steps)) {
                                                                        callbacksState.onCursorStep(
                                                                            if (steps > 0) 1 else -1,
                                                                        )
                                                                    }
                                                                    t.anchorX += steps * swipeStepPx
                                                                    t.swiped = true
                                                                }
                                                            }
                                                            4 -> {
                                                                // Swipe left on backspace:
                                                                // delete the whole word.
                                                                if (!searchState && !t.wordDeleted &&
                                                                    pos.x - t.downPos.x <
                                                                    -with(density) { 38.dp.toPx() }
                                                                ) {
                                                                    t.wordDeleted = true
                                                                    t.job?.cancel()
                                                                    callbacksState.onDeleteWord()
                                                                }
                                                            }
                                                            1 -> {
                                                                val movedDist =
                                                                    (pos - t.downPos).getDistance()
                                                                val glideStart =
                                                                    glideEnabledState &&
                                                                        t.key.action == KeyAction.CHAR &&
                                                                        t.key.label.length == 1 &&
                                                                        t.key.label[0].isLetter() &&
                                                                        movedDist >
                                                                        with(density) { 18.dp.toPx() }
                                                                if (glideStart) {
                                                                    val near = findKey(pos)
                                                                    val nearRect = near?.let { bounds[it.id] }
                                                                    val within = near != null &&
                                                                        near.action == KeyAction.CHAR &&
                                                                        nearRect != null &&
                                                                        (pos - nearRect.center)
                                                                            .getDistance() <=
                                                                        with(density) {
                                                                            (faceDState * 0.62f).dp.toPx()
                                                                        }
                                                                    if (within) {
                                                                        t.job?.cancel()
                                                                        if (holdingId == t.key.id) {
                                                                            holdingId = null
                                                                        }
                                                                        t.kind = 5
                                                                        trailFading = false
                                                                        trailPoints.clear()
                                                                        trailDots.clear()
                                                                        trailPoints += t.downPos
                                                                        trailPoints += pos
                                                                        glideCrossed.clear()
                                                                        glideCrossed += t.key
                                                                        bounds[t.key.id]?.let {
                                                                            trailDots += it.center
                                                                        }
                                                                        if (near.id != t.key.id) {
                                                                            glideCrossed += near
                                                                            trailDots += nearRect.center
                                                                        }
                                                                        glidePathPx = movedDist
                                                                        glideLastPos = pos
                                                                        if (glideCrossed.size >= 2) {
                                                                            glideDecode(t)
                                                                        }
                                                                        refreshPressed()
                                                                    }
                                                                } else {
                                                                    // Slide-over commit
                                                                    // (glide off / other layouts).
                                                                    val rect = bounds[t.key.id]
                                                                    val moved = rect != null &&
                                                                        abs(pos.x - t.downPos.x) >
                                                                        rect.width * 0.85f
                                                                    if (moved && !glideEnabledState) {
                                                                        val next = findKey(pos)
                                                                        if (next != null &&
                                                                            next.id != t.key.id
                                                                        ) {
                                                                            t.job?.cancel()
                                                                            if (holdingId == t.key.id) {
                                                                                holdingId = null
                                                                            }
                                                                            routeKey(t)
                                                                            tracks.remove(id)
                                                                            startTrack(id, next, pos)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            5 -> {
                                                                val last = glideLastPos ?: pos
                                                                glidePathPx += (pos - last).getDistance()
                                                                glideLastPos = pos
                                                                val lastPoint = trailPoints.lastOrNull()
                                                                if (lastPoint == null ||
                                                                    (pos - lastPoint).getDistance() >=
                                                                    with(density) { 8.dp.toPx() }
                                                                ) {
                                                                    trailPoints += pos
                                                                }
                                                                val near = findKey(pos)
                                                                val nearRect = near?.let { bounds[it.id] }
                                                                if (near != null &&
                                                                    near.action == KeyAction.CHAR &&
                                                                    near.label.length == 1 &&
                                                                    near.label[0].isLetter() &&
                                                                    nearRect != null &&
                                                                    (pos - nearRect.center)
                                                                        .getDistance() <=
                                                                    with(density) {
                                                                        (faceDState * 0.62f).dp.toPx()
                                                                    } &&
                                                                    glideCrossed.lastOrNull()?.id !=
                                                                    near.id
                                                                ) {
                                                                    glideCrossed += near
                                                                    trailDots += nearRect.center
                                                                    glideDecode(t)
                                                                }
                                                            }
                                                            2 -> {
                                                                val p = popup
                                                                if (p != null && p.key.id == t.key.id) {
                                                                    val movedFar =
                                                                        (pos - t.downPos).getDistance() >
                                                                            with(density) { 6.dp.toPx() }
                                                                    val outY = pos.y < p.anchor.top -
                                                                        with(density) { 96.dp.toPx() } ||
                                                                        pos.y > p.anchor.bottom +
                                                                        with(density) { 36.dp.toPx() }
                                                                    if (movedFar) {
                                                                        val popupWidth =
                                                                            popupBtnPx * p.key.alts.size +
                                                                                with(density) { 9.dp.toPx() }
                                                                        val left =
                                                                            (p.anchor.center.x - popupWidth / 2)
                                                                                .coerceIn(
                                                                                    with(density) { 6.dp.toPx() },
                                                                                    (containerSize.width -
                                                                                        popupWidth -
                                                                                        with(density) { 6.dp.toPx() })
                                                                                        .coerceAtLeast(
                                                                                            with(density) {
                                                                                                6.dp.toPx()
                                                                                            },
                                                                                        ),
                                                                                )
                                                                        val idx =
                                                                            ((pos.x - left) / popupBtnPx)
                                                                                .toInt()
                                                                                .coerceIn(
                                                                                    0,
                                                                                    p.key.alts.lastIndex,
                                                                                )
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
                                                                1 -> routeKey(t)
                                                                2 -> {
                                                                    val p = popup
                                                                    popup = null
                                                                    when {
                                                                        p == null || p.cancelled -> Unit
                                                                        p.selected >= 0 -> {
                                                                            if (searchState) {
                                                                                scope.launch {
                                                                                    searchQuery +=
                                                                                        p.key.alts[p.selected]
                                                                                            .lowercase()
                                                                                }
                                                                            } else {
                                                                                callbacksState.onAltPick(
                                                                                    p.key.alts[p.selected],
                                                                                    p.key,
                                                                                )
                                                                            }
                                                                        }
                                                                        else -> routeKey(t)
                                                                    }
                                                                }
                                                                3 -> {
                                                                    val held =
                                                                        System.currentTimeMillis() -
                                                                            t.downTime
                                                                    if (!t.swiped && held < 600) {
                                                                        routeKey(t)
                                                                    }
                                                                }
                                                                5 -> {
                                                                    trailFading = true
                                                                    val candidate = t.glideCandidate
                                                                    val longEnough = glidePathPx >=
                                                                        with(density) { 45.dp.toPx() }
                                                                    when {
                                                                        candidate != null &&
                                                                            glideCrossed.size >= 2 &&
                                                                            longEnough ->
                                                                            callbacksState.onGlideCommit(
                                                                                candidate,
                                                                                t.glideAlternatives,
                                                                            )
                                                                        glideCrossed.size >= 2 &&
                                                                            longEnough -> {
                                                                            // No dictionary word:
                                                                            // crossed letters as
                                                                            // typed, no space.
                                                                            callbacksState.onGlideCancel()
                                                                            val crossedRaw =
                                                                                glideCrossed.joinToString("") {
                                                                                    it.label.lowercase()
                                                                                }
                                                                            val crossedText = when (shiftState) {
                                                                                ShiftState.CAPS ->
                                                                                    crossedRaw.uppercase()
                                                                                ShiftState.ON ->
                                                                                    crossedRaw.replaceFirstChar {
                                                                                        it.uppercaseChar()
                                                                                    }
                                                                                ShiftState.OFF -> crossedRaw
                                                                            }
                                                                            callbacksState.onKey(
                                                                                t.key.copy(
                                                                                    output = crossedText,
                                                                                ),
                                                                                t.dxFrac, t.dyFrac,
                                                                                t.normX, t.normY,
                                                                            )
                                                                        }
                                                                        else -> {
                                                                            callbacksState.onGlideCancel()
                                                                            routeKey(t)
                                                                        }
                                                                    }
                                                                    glideCrossed.clear()
                                                                }
                                                                6 -> {
                                                                    if (!searchState) routeKey(t)
                                                                }
                                                            }
                                                            if (t.kind != 3 || !t.swiped) {
                                                                if (t.kind != 5) {
                                                                    callbacksState.onKeyRelease(t.key)
                                                                }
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
                            LeverLayer(
                                theme = theme,
                                rows = rows,
                                bounds = bounds,
                                pressFractions = pressFractions,
                                waveKeyId = waveKeyId,
                                waveAnim = waveAnim,
                                pressedIds = pressedIds,
                                scale = scale,
                                faceD = faceD,
                                showBasket = panel == Panel.NONE || searchActive,
                                modifier = Modifier.matchParentSize(),
                            )
                            Column {
                                if (panel == Panel.NONE || searchActive) {
                                    Spacer(Modifier.height(basketDp.dp))
                                }
                                rows.forEach { row ->
                                    KeyRow(
                                        theme = theme,
                                        row = row,
                                        faceD = faceD,
                                        rowHeightDp = if (row.firstOrNull()?.id
                                                ?.startsWith("n_") == true
                                        ) {
                                            40f * scale
                                        } else {
                                            rowH
                                        },
                                        gapDp = gapDp,
                                        shift = shift,
                                        pressedIds = pressedIds,
                                        holdingId = holdingId,
                                        waveKeyId = waveKeyId,
                                        waveAnim = waveAnim,
                                        voiceActive = voiceState != VoiceState.IDLE,
                                        emojiActive = panel == Panel.EMOJI && !searchActive,
                                        onBounds = { id, rect -> bounds[id] = rect },
                                        containerPos = { containerPos },
                                        onPressFraction = { id, value ->
                                            pressFractions[id] = value
                                        },
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            // Glide trail above the keys, below popups.
                            if (trailPoints.size >= 2) {
                                GlideTrail(
                                    theme = theme,
                                    points = trailPoints.toList(),
                                    dots = trailDots.toList(),
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            popup?.let { p ->
                                AltPopup(
                                    theme = theme,
                                    popup = p,
                                    containerWidthPx = containerSize.width,
                                )
                            }
                            if (langPopup) {
                                LanguagePopup(
                                    theme = theme,
                                    hindi = settings.language == Prefs.LANG_HI,
                                    onPick = { hindi ->
                                        langPopup = false
                                        callbacks.onToolbar(
                                            if (hindi) {
                                                ToolbarAction.LANG_HI
                                            } else {
                                                ToolbarAction.LANG_EN
                                            },
                                        )
                                    },
                                    modifier = Modifier.align(Alignment.BottomStart)
                                        .padding(start = 8.dp, bottom = 64.dp),
                                )
                            }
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
                    // One-hand flip arrow in the empty side.
                    if (settings.oneHand) {
                        Box(
                            modifier = Modifier
                                .align(
                                    if (settings.oneHandSide == "left") {
                                        Alignment.CenterEnd
                                    } else {
                                        Alignment.CenterStart
                                    },
                                )
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(theme.activeBg)
                                .clickable {
                                    callbacks.onToolbar(ToolbarAction.ONE_HAND_FLIP)
                                }
                                .semantics { contentDescription = "Flip one-hand side" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (settings.oneHandSide == "left") "⇥" else "⇤",
                                color = theme.toolbarIcon,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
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

// ---- top strip / menu / voice / search ---------------------------------------

@Composable
private fun TopStrip(
    theme: KbTheme,
    panel: Panel,
    secureField: Boolean,
    incognito: Boolean,
    suggestions: List<Suggestions.Item>,
    stripMessage: String?,
    stripMessageError: Boolean,
    onSuggestion: (Suggestions.Item) -> Unit,
    onToolbar: (ToolbarAction) -> Unit,
) {
    // One plain strip, 44dp: menu, three plain suggestion slots,
    // mic (in a soft circle so voice is obvious), clipboard.
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(44.dp)
                .clickable { onToolbar(ToolbarAction.MENU) }
                .semantics { contentDescription = "Keyboard menu" },
            contentAlignment = Alignment.Center,
        ) {
            MenuIcon(
                color = if (panel == Panel.MENU) theme.control else theme.toolbarIcon,
                modifier = Modifier.size(20.dp),
            )
            if (incognito) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(theme.control),
                )
            }
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            when {
                stripMessage != null -> Text(
                    text = stripMessage,
                    color = if (stripMessageError) theme.accent else theme.hintText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                incognito || secureField -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ShieldIcon(theme.hintText, Modifier.size(16.dp))
                    Text(
                        text = "Incognito",
                        color = theme.hintText,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                    )
                }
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
                else -> Spacer(modifier = Modifier.height(1.dp))
            }
        }
        StripIconButton(
            label = "Voice typing",
            active = false,
            dimmed = secureField,
            circled = true,
            theme = theme,
            onClick = { onToolbar(ToolbarAction.VOICE) },
        ) { color -> MicIcon(color, Modifier.size(21.dp)) }
        StripIconButton(
            label = "Clipboard",
            active = panel == Panel.CLIPBOARD,
            dimmed = secureField || incognito,
            circled = false,
            theme = theme,
            onClick = { onToolbar(ToolbarAction.CLIPBOARD) },
        ) { color -> ClipboardIcon(color, Modifier.size(21.dp)) }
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
            .height(44.dp)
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = item.text,
                color = if (item.isRaw) theme.hintText else theme.suggText,
                fontSize = when {
                    item.isEmoji -> 17.sp
                    emphasised -> 15.5.sp
                    else -> 15.sp
                },
                fontWeight = if (emphasised) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Underline = "space will apply this correction".
            if (item.isCorrection) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(2.dp)
                        .background(theme.control),
                )
            }
        }
    }
}

@Composable
private fun StripIconButton(
    label: String,
    active: Boolean,
    dimmed: Boolean,
    circled: Boolean,
    theme: KbTheme,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    Box(
        modifier = Modifier
            .width(40.dp)
            .height(44.dp)
            .clickable { onClick() }
            .semantics { contentDescription = label }
            .alpha(if (dimmed) 0.35f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (circled) theme.activeBg else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                icon(if (active) theme.control else theme.toolbarIcon)
            }
            if (active) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(theme.control),
                )
            }
        }
    }
}

@Composable
private fun SearchStrip(
    theme: KbTheme,
    query: String,
    hint: String,
    onBack: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(44.dp)
                .clickable { onBack() }
                .semantics { contentDescription = "Close search" },
            contentAlignment = Alignment.Center,
        ) {
            Text("←", color = theme.toolbarIcon, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.activeBg)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchIcon(theme.hintText, Modifier.size(16.dp))
            Text(
                text = query.ifEmpty { hint },
                color = if (query.isEmpty()) theme.hintText else theme.suggText,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(44.dp)
                    .clickable { onClear() }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = theme.toolbarIcon, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmojiResultsRow(
    theme: KbTheme,
    query: String,
    recentEmoji: List<String>,
    onPick: (String) -> Unit,
) {
    val results = remember(query, recentEmoji) {
        if (query.isBlank()) recentEmoji else EmojiSearch.search(query, recentEmoji)
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (results.isEmpty()) {
            Text(
                if (query.isBlank()) "Type to search emoji" else "No emoji found",
                color = theme.hintText,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                results.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onPick(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 28.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipResultsRow(
    theme: KbTheme,
    query: String,
    items: List<Prefs.ClipItem>,
    onPick: (Prefs.ClipItem) -> Unit,
) {
    val q = query.trim().lowercase()
    val results = items.filter { q.isEmpty() || it.text.lowercase().contains(q) }
    Box(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (results.isEmpty()) {
            Text(
                "No clips found",
                color = theme.hintText,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                results.forEach { item ->
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.activeBg)
                            .clickable { onPick(item) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            item.text.replace("\n", " "),
                            color = theme.suggText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(140.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguagePopup(
    theme: KbTheme,
    hindi: Boolean,
    onPick: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(theme.panelBg)
            .border(1.dp, theme.divider, RoundedCornerShape(14.dp))
            .padding(vertical = 4.dp),
    ) {
        listOf(false to "English", true to "हिंदी").forEach { (isHindi, label) ->
            Row(
                modifier = Modifier
                    .width(170.dp)
                    .height(44.dp)
                    .clickable { onPick(isHindi) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    color = theme.suggText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (hindi == isHindi) {
                    Text("✓", color = theme.control, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MenuSwitch(theme: KbTheme, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Text(
                    "✓",
                    color = theme.control,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            // Thumb = plate colour, check = control: visible on the
            // light Midnight track and on dark light-theme tracks.
            checkedThumbColor = theme.plateBottom,
            checkedTrackColor = theme.control,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = if (theme.isDark) Color(0xFF3A3A3E) else Color(0xFFD8DDE3),
            uncheckedBorderColor = Color.Transparent,
            checkedBorderColor = Color.Transparent,
        ),
    )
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
            onValueChange = { onResize(it.roundToInt().coerceIn(85, 115)) },
            valueRange = 85f..115f,
            steps = 0,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = theme.control,
                inactiveTrackColor = if (theme.isDark) Color(0xFF3A3A3E) else Color(0xFFD8DDE3),
            ),
        )
        Text("Big", color = theme.hintText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(
            "$percent%",
            color = theme.control,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(46.dp),
            textAlign = TextAlign.End,
        )
    }
}

/** Menu panel: incognito, size, autocorrect, swipe, cursor, edit, theme. */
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
                    "Always on in password fields"
                } else {
                    "Suggestions, clipboard and learning off"
                },
                leading = { ShieldIcon(theme.toolbarIcon, Modifier.size(20.dp)) },
            ) {
                MenuSwitch(theme, incognito || secureField, enabled = !secureField) {
                    callbacks.onToolbar(ToolbarAction.INCOGNITO)
                }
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
            MenuRow(
                theme = theme,
                title = "Auto-correct",
                detail = "Fix typos when you press space — teh becomes the",
            ) {
                MenuSwitch(theme, settings.autocorrect) {
                    callbacks.onToolbar(ToolbarAction.AUTOCORRECT)
                }
            }
            MenuDivider(theme)
            MenuRow(
                theme = theme,
                title = "Swipe typing",
                detail = "Glide over letters to type a word",
            ) {
                MenuSwitch(theme, settings.swipeTyping) {
                    callbacks.onToolbar(ToolbarAction.SWIPE)
                }
            }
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
            MenuRow(theme = theme, title = "Edit text", detail = "Select, copy, cut, paste, undo") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "All" to android.R.id.selectAll,
                        "Copy" to android.R.id.copy,
                        "Cut" to android.R.id.cut,
                        "Paste" to android.R.id.paste,
                        "Undo" to android.R.id.undo,
                    ).forEach { (label, action) ->
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(theme.activeBg)
                                .clickable { callbacks.onContextAction(action) }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = theme.suggText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            MenuDivider(theme)
            MenuRow(theme = theme, title = "Number row", detail = "A 1-0 row always on top") {
                MenuSwitch(theme, settings.numberRow) {
                    callbacks.onToolbar(ToolbarAction.NUMBER_ROW)
                }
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
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        leading?.invoke()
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

/**
 * Voice strip, 44dp — exactly the strip it replaces. Red recording
 * dot, "Listening", one wavy line that breathes with the voice,
 * stop button, partial words underneath.
 */
@Composable
private fun VoiceBar(
    theme: KbTheme,
    state: VoiceState,
    rmsLevel: Float,
    partialText: String,
    onStop: () -> Unit,
) {
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        while (state != VoiceState.IDLE) {
            delay(50)
            phase++
        }
    }
    val level by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(90),
        label = "rms",
    )
    Column(
        modifier = Modifier.fillMaxWidth().height(44.dp)
            .padding(horizontal = 14.dp, vertical = 1.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pulse = 0.35f + 0.65f * abs(sin(phase * 0.18)).toFloat()
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(theme.accent.copy(alpha = pulse)),
            )
            Text(
                text = when (state) {
                    VoiceState.CONNECTING -> "Connecting"
                    VoiceState.PROCESSING -> "Processing"
                    else -> "Listening"
                },
                color = theme.suggText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Canvas(modifier = Modifier.weight(1f).height(26.dp)) {
                val dp = 1.dp.toPx()
                val amplitude = (2f + level * 11f) * dp
                val wavelength = 18f * dp
                val midY = size.height / 2f
                val path = Path()
                var x = 0f
                while (x <= size.width) {
                    val y = midY + amplitude *
                        sin((x / wavelength) * 2f * PI.toFloat() + phase * 0.55f)
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += 3f * dp
                }
                drawPath(
                    path,
                    theme.control,
                    style = Stroke(width = 2.5f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(theme.activeBg)
                    .clickable { onStop() }
                    .semantics { contentDescription = "Stop voice typing" },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = theme.toolbarIcon, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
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
    onSearchTap: () -> Unit,
) {
    var selected by remember { mutableIntStateOf(1) }
    val labels = listOf("Recent") + KeyDefs.emojiCategories.map { it.first }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(theme.panelBg),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
        // Search bar: tap and type on the keyboard below.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.activeBg)
                .clickable { onSearchTap() }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchIcon(theme.hintText, Modifier.size(16.dp))
            Text("Search emoji", color = theme.hintText, fontSize = 14.sp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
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
                            .background(if (isSelected) theme.control else Color.Transparent),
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
                            .height(40.dp)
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
    theme: KbTheme,
    height: androidx.compose.ui.unit.Dp,
    items: List<Prefs.ClipItem>,
    secureField: Boolean,
    incognito: Boolean,
    callbacks: KbCallbacks,
    onSearchTap: () -> Unit,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.activeBg)
                .clickable { onSearchTap() }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchIcon(theme.hintText, Modifier.size(16.dp))
            Text("Search clipboard", color = theme.hintText, fontSize = 14.sp)
        }
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Paste latest",
                color = if (items.isEmpty()) theme.hintText else theme.control,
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
                            Text(
                                clipTimeLabel(item.timeMs) +
                                    if (item.pinned) " · Pinned" else "",
                                color = theme.hintText,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            if (item.pinned) "Unpin" else "Pin",
                            color = theme.control,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { callbacks.onClipPin(item) },
                        )
                        Text(
                            "Paste",
                            color = theme.control,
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

// ---- lever layer ---------------------------------------------------------------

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

/**
 * The lever layer: one Canvas behind all the keys. Every key
 * stands on ONE clean rod (2.2dp, single line) running to its
 * slot in the basket comb — slots are evenly spaced across the
 * width so loops never collide. Space (and 123/enter) also sit
 * on spring coils. Press/wave fractions are read in the draw
 * phase, so only this Canvas redraws while a key strokes.
 */
@Composable
private fun LeverLayer(
    theme: KbTheme,
    rows: List<List<KeyDef>>,
    bounds: Map<String, Rect>,
    pressFractions: Map<String, Float>,
    waveKeyId: String?,
    waveAnim: Animatable<Float, AnimationVector1D>,
    pressedIds: Set<String>,
    scale: Float,
    faceD: Float,
    showBasket: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val dp = 1.dp.toPx()
        val centreX = size.width / 2f
        val waveValue = waveAnim.value.coerceIn(0f, 1f)

        // Basket comb slots: rod keys sorted by x, evenly spaced.
        val rodKeys = rows.flatten()
            .filter { it.action != KeyAction.SPACE }
            .sortedBy { bounds[it.id]?.center?.x ?: 0f }
        val slotLeft = 10f * dp
        val slotRight = size.width - 10f * dp
        val slotX = HashMap<String, Float>()
        rodKeys.forEachIndexed { index, key ->
            slotX[key.id] = if (rodKeys.size <= 1) {
                centreX
            } else {
                slotLeft + (slotRight - slotLeft) * index / (rodKeys.size - 1)
            }
        }
        val railY = 20f * scale * dp
        if (showBasket && rodKeys.isNotEmpty()) {
            drawLine(
                color = theme.rail,
                start = Offset(slotLeft, railY),
                end = Offset(slotRight, railY),
                strokeWidth = 1.2f * dp,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.05f),
                start = Offset(slotLeft, railY + 2f * dp),
                end = Offset(slotRight, railY + 2f * dp),
                strokeWidth = 1f * dp,
            )
        }

        rows.forEachIndexed { rowIndex, row ->
            val isBottomRow = rowIndex == rows.lastIndex
            row.forEachIndexed { index, key ->
                val rect = bounds[key.id] ?: return@forEachIndexed
                val press = (pressFractions[key.id] ?: 0f).coerceIn(0f, 1.1f)
                val wave = if (key.id == waveKeyId) waveValue else 0f
                val cx = rect.center.x
                val cy = rect.center.y
                val faceBottomY = cy + faceD * dp / 2f
                val dropDp = if (key.action == KeyAction.SPACE) 3.5f else 3f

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
                    val coilTop = faceBottomY +
                        (dropDp * press - 4f * wave + 1f) * dp
                    val coilH = 8f * dp * (1f - 0.35f * press)
                    coilXs.forEach { coilX ->
                        val coil = Path().apply {
                            val halfW = 3f * dp
                            moveTo(coilX, coilTop)
                            for (turn in 1..6) {
                                val x = coilX + if (turn % 2 == 1) halfW else -halfW
                                lineTo(x, coilTop + coilH * turn / 7f)
                            }
                            lineTo(coilX, coilTop + coilH)
                        }
                        drawPath(
                            coil,
                            theme.rod,
                            style = Stroke(width = 1.8f * dp, cap = StrokeCap.Round),
                        )
                    }
                    if (key.action == KeyAction.SPACE) return@forEachIndexed
                }

                if (!showBasket) return@forEachIndexed
                val slot = slotX[key.id] ?: cx
                val sideSign = if (cx >= centreX) 1f else -1f
                val stub = if (isBottomRow) 8f else 6f
                val topAnchor = Offset(slot, 12f * scale * dp)
                val bottomAnchor = Offset(
                    cx,
                    cy + (faceD / 2f + stub + dropDp * press - 4f * wave) * dp,
                )
                val control = Offset(
                    (cx + slot) / 2f + sideSign * 2f * dp * press,
                    (topAnchor.y + bottomAnchor.y) / 2f,
                )
                val rodPath = Path().apply {
                    moveTo(topAnchor.x, topAnchor.y)
                    quadraticBezierTo(control.x, control.y, bottomAnchor.x, bottomAnchor.y)
                }
                val rodAlpha = (theme.rod.alpha + 0.1f * press).coerceAtMost(1f)
                // ONE line. No shadow line, no highlight line.
                drawPath(
                    rodPath,
                    theme.rod.copy(alpha = rodAlpha),
                    style = Stroke(
                        width = (2.2f + 0.4f * press) * dp,
                        cap = StrokeCap.Round,
                    ),
                )
                // U-loop comb tooth.
                val loopR = 3f * dp
                val loopCentre = Offset(slot, 9f * scale * dp)
                drawArc(
                    color = theme.rod.copy(alpha = rodAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(loopCentre.x - loopR, loopCentre.y - loopR),
                    size = Size(loopR * 2f, loopR * 2f),
                    style = Stroke(width = 2.2f * dp, cap = StrokeCap.Round),
                )
                // Type slug under the loop; tilts and jumps on press.
                val slugCentre = Offset(
                    slot,
                    (16f * scale - 2f * press) * dp,
                )
                withTransform({
                    rotate(degrees = sideSign * 15f * press, pivot = slugCentre)
                }) {
                    drawRoundRect(
                        color = theme.rod.copy(alpha = 0.85f * rodAlpha),
                        topLeft = Offset(slugCentre.x - 2.5f * dp, slugCentre.y - 1.5f * dp),
                        size = Size(5f * dp, 3f * dp),
                        cornerRadius = CornerRadius(1f * dp, 1f * dp),
                    )
                }
            }
        }
    }
}

/** Glide trail: tapered control-colour line with a soft glow. */
@Composable
private fun GlideTrail(
    theme: KbTheme,
    points: List<Offset>,
    dots: List<Offset>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val dp = 1.dp.toPx()
        // Glow underneath.
        val glow = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val mid = Offset(
                    (points[i - 1].x + points[i].x) / 2f,
                    (points[i - 1].y + points[i].y) / 2f,
                )
                quadraticBezierTo(points[i - 1].x, points[i - 1].y, mid.x, mid.y)
            }
            lineTo(points.last().x, points.last().y)
        }
        drawPath(
            glow,
            theme.control.copy(alpha = 0.12f),
            style = Stroke(width = 11f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Tapered segments: 7dp/0.55 at the head, 2dp/0.08 at tail.
        for (i in 1 until points.size) {
            val t = i.toFloat() / points.size
            drawLine(
                color = theme.control.copy(alpha = 0.08f + 0.47f * t),
                start = points[i - 1],
                end = points[i],
                strokeWidth = (2f + 5f * t) * dp,
                cap = StrokeCap.Round,
            )
        }
        dots.forEach { dot ->
            drawCircle(theme.control, radius = 2.5f * dp, center = dot)
            drawCircle(
                if (theme.isDark) theme.plateBottom else Color.White,
                radius = 2.5f * dp,
                center = dot,
                style = Stroke(width = 1.5f * dp),
            )
        }
    }
}

// ---- keys --------------------------------------------------------------------

@Composable
private fun KeyRow(
    theme: KbTheme,
    row: List<KeyDef>,
    faceD: Float,
    rowHeightDp: Float,
    gapDp: Float,
    shift: ShiftState,
    pressedIds: Set<String>,
    holdingId: String?,
    waveKeyId: String?,
    waveAnim: Animatable<Float, AnimationVector1D>,
    voiceActive: Boolean,
    emojiActive: Boolean,
    onBounds: (String, Rect) -> Unit,
    containerPos: () -> Offset,
    onPressFraction: (String, Float) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
        val isHomeRow = row.size == 9 && row.first().id == "c_a"
        val pitch = (maxWidth.value - 9f * gapDp) / 10f
        val sidePad = if (isHomeRow) (pitch / 2f).dp else 0.dp
        val innerWidth = maxWidth - sidePad * 2
        val available = innerWidth.value - gapDp * (row.size - 1)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = sidePad),
            horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
        ) {
            row.forEachIndexed { index, keyDef ->
                val cellWidth = available * (keyDef.weight / totalWeight)
                val neighbourPressed = !voiceActive && (
                    (index > 0 && row[index - 1].id in pressedIds) ||
                        (index < row.lastIndex && row[index + 1].id in pressedIds)
                    )
                val description = when (keyDef.action) {
                    KeyAction.SPACE -> "Space"
                    KeyAction.SHIFT -> "Shift"
                    KeyAction.BACKSPACE -> "Backspace"
                    KeyAction.ENTER -> "Enter"
                    KeyAction.EMOJI -> "Emoji"
                    KeyAction.GLOBE -> "Switch language"
                    else -> keyDef.label
                }
                key(keyDef.id) {
                    Box(
                        modifier = Modifier
                            .weight(keyDef.weight)
                            .height(rowHeightDp.dp)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot() - containerPos()
                                onBounds(
                                    keyDef.id,
                                    Rect(
                                        pos,
                                        Size(
                                            coords.size.width.toFloat(),
                                            coords.size.height.toFloat(),
                                        ),
                                    ),
                                )
                            }
                            .semantics { contentDescription = description },
                        contentAlignment = Alignment.Center,
                    ) {
                        KeyFace(
                            theme = theme,
                            key = keyDef,
                            cellWidthDp = cellWidth,
                            faceD = faceD,
                            pressed = keyDef.id in pressedIds,
                            neighbourPressed = neighbourPressed,
                            holding = keyDef.id == holdingId,
                            shift = shift,
                            waveFraction = if (keyDef.id == waveKeyId) {
                                waveAnim.value.coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            emojiActive = emojiActive && keyDef.action == KeyAction.EMOJI,
                            onPressFraction = onPressFraction,
                        )
                    }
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
    faceD: Float,
    pressed: Boolean,
    neighbourPressed: Boolean,
    holding: Boolean,
    shift: ShiftState,
    waveFraction: Float,
    emojiActive: Boolean,
    onPressFraction: (String, Float) -> Unit,
) {
    val density = LocalDensity.current
    val heavy = key.action == KeyAction.SPACE || key.action == KeyAction.SHIFT ||
        key.action == KeyAction.BACKSPACE || key.action == KeyAction.ENTER

    // Committed stroke: plunge, dwell, spring return — even if the
    // finger lifts early. Bound to the key id so layout changes
    // never hand one key's animation to another.
    val press = remember(key.id) { Animatable(0f) }
    var downAtMs by remember(key.id) { mutableStateOf(0L) }
    LaunchedEffect(pressed) {
        val plungeMs = if (heavy) 56 else 44
        val dwellMs = if (heavy) 54L else 46L
        if (pressed) {
            downAtMs = System.currentTimeMillis()
            press.animateTo(1f, tween(plungeMs, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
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
    val pressFraction = press.value.coerceIn(0f, 1.1f)
    LaunchedEffect(key.id) {
        snapshotFlow { press.value }.collect { onPressFraction(key.id, it) }
    }

    // Neighbour tremor, max 0.4dp, always returns to 0 (state-driven,
    // cannot freeze).
    val tremor by animateFloatAsState(
        targetValue = if (neighbourPressed && !pressed) 1f else 0f,
        animationSpec = tween(80),
        label = "tremor",
    )
    val holdProgress = remember(key.id) { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            holdProgress.snapTo(0f)
            holdProgress.animateTo(1f, tween(280, easing = LinearEasing))
        } else {
            holdProgress.snapTo(0f)
        }
    }

    // Face geometry: round = D, pill height = D, space fills cell.
    val pillWidth = when (key.action) {
        KeyAction.SHIFT -> 40f * (faceD / 27f)
        KeyAction.BACKSPACE -> 46f * (faceD / 27f)
        KeyAction.ENTER -> 52f * (faceD / 27f)
        KeyAction.SYMBOLS, KeyAction.ALPHA -> 46f * (faceD / 27f)
        else -> null
    }
    val faceWidth = when {
        key.action == KeyAction.SPACE -> cellWidthDp - 4f
        pillWidth != null -> minOf(pillWidth, cellWidthDp - 2f)
        else -> faceD
    }
    val faceHeight = faceD
    val isPill = pillWidth != null || key.action == KeyAction.SPACE
    val shape = if (isPill) RoundedCornerShape((faceHeight / 2f).dp) else CircleShape
    val innerShape = if (isPill) {
        RoundedCornerShape(((faceHeight / 2f) - 1.6f).coerceAtLeast(4f).dp)
    } else {
        CircleShape
    }
    val shiftActive = key.action == KeyAction.SHIFT && shift != ShiftState.OFF
    val controlFill = shiftActive || emojiActive
    val isBackspace = key.action == KeyAction.BACKSPACE
    val faceTop = when {
        isBackspace -> theme.accent
        controlFill -> theme.control
        else -> theme.keyFaceTop
    }
    val faceBottom = when {
        isBackspace -> theme.accentDeep
        controlFill -> theme.control
        else -> theme.keyFaceBottom
    }
    val inkColor = when {
        isBackspace -> Color.White
        controlFill -> theme.plateBottom
        else -> theme.keyText
    }
    val isSpace = key.action == KeyAction.SPACE
    // Press drop 3dp (space 3.5), scale 0.94 (space 0.97).
    // Voice: lift max 4dp, scale max 1.06, X displacement 0.
    val pressScale = 1f - pressFraction.coerceAtMost(1f) * if (isSpace) 0.03f else 0.06f
    val waveScale = 1f + waveFraction * 0.06f
    val offsetYDp = ((if (isSpace) 3.5f else 3f) * pressFraction - 4f * waveFraction +
        0.4f * tremor).coerceIn(-4f, 3.5f)
    val offsetYPx = with(density) { offsetYDp.dp.toPx() }

    Box(contentAlignment = Alignment.Center) {
        val shadowAlpha = (if (theme.isDark) 0.45f else 0.16f) *
            (1f - pressFraction.coerceAtMost(1f) * 0.7f) *
            (1f - 0.3f * waveFraction)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        0,
                        ((2f - 1.5f * pressFraction.coerceAtMost(1f)) *
                            with(density) { 1.dp.toPx() } + offsetYPx).roundToInt(),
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
                .offset { IntOffset(0, offsetYPx.roundToInt()) }
                .scale(pressScale * waveScale)
                .size(faceWidth.dp, faceHeight.dp)
                .clip(shape)
                .background(theme.ring),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.6.dp)
                    .clip(innerShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(faceTop, faceBottom),
                            center = Offset(
                                with(density) { (faceWidth * 0.38f).dp.toPx() },
                                with(density) { (faceHeight * 0.30f).dp.toPx() },
                            ),
                            radius = with(density) {
                                (maxOf(faceWidth, faceHeight) * 0.85f).dp.toPx()
                            },
                        ),
                    )
                    .border(0.75.dp, theme.divider, innerShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(
                                    alpha = if (theme.isDark) 0.10f else 0.35f,
                                ),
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
                        ShiftIcon(inkColor, Modifier.size((faceD * 0.55f).dp))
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
                    KeyAction.BACKSPACE ->
                        BackspaceIcon(inkColor, Modifier.size((faceD * 0.58f).dp))
                    KeyAction.ENTER -> EnterIcon(inkColor, Modifier.size((faceD * 0.55f).dp))
                    KeyAction.EMOJI -> SmileIcon(
                        inkColor,
                        Modifier.size((faceD * 0.66f).coerceIn(16f, 20f).dp),
                    )
                    KeyAction.GLOBE -> GlobeIcon(
                        inkColor,
                        Modifier.size((faceD * 0.66f).coerceIn(16f, 20f).dp),
                    )
                    KeyAction.SPACE -> Unit // long plain pill, no text
                    else -> {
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
                                    key.action == KeyAction.COMMA -> 15.sp
                                key.hindi && key.label.length > 2 ->
                                    (faceD * 0.46f).coerceIn(12f, 14.5f).sp
                                key.hindi -> (faceD * 0.55f).coerceIn(13.5f, 17f).sp
                                key.label.length == 1 && !key.label[0].isLetter() -> 14.sp
                                else -> (faceD * 0.52f).coerceIn(13f, 16f).sp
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
            Canvas(modifier = Modifier.size((faceWidth + 8f).dp, (faceHeight + 8f).dp)) {
                drawArc(
                    color = theme.control,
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
                            Brush.radialGradient(listOf(theme.control, theme.control))
                        } else {
                            Brush.radialGradient(
                                listOf(theme.keyFaceTop, theme.keyFaceBottom),
                            )
                        },
                    )
                    .border(1.6.dp, theme.ring, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    alt,
                    color = if (selected) theme.plateBottom else theme.keyText,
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
