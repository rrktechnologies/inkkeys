package com.atollixglobal.inkkeys.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpOrCanceled
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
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
import com.atollixglobal.inkkeys.ui.EnterIcon
import com.atollixglobal.inkkeys.ui.MicIcon
import com.atollixglobal.inkkeys.ui.ShiftIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The typewriter itself. Touches are handled at keyboard level (multi-touch,
 * nearest-key resolution with Tap Map bias) while each key face animates:
 * press down fast, spring back with a small settle bounce — trigger,
 * anchor, settle, like the real machine.
 */
@Composable
fun KeyboardUi(
    theme: KbTheme,
    layout: Layout,
    shift: ShiftState,
    suggestions: List<String>,
    stripMessage: String?,
    listening: Boolean,
    waveChar: Char?,
    waveTick: Int,
    bias: Map<String, Prefs.Bias>,
    onKey: (KeyDef, Float, Float, Float, Float) -> Unit,
    onKeyRepeat: (KeyDef) -> Unit,
    onSuggestion: (String) -> Unit,
    onEmojiPick: (String) -> Unit,
) {
    val rows = remember(layout, shift) {
        when (layout) {
            Layout.ALPHA -> KeyDefs.alphaRows(shift)
            Layout.SYMBOLS -> KeyDefs.symbolRows()
            Layout.EMOJI -> listOf(KeyDefs.symbolRows().last().map {
                if (it.id == "layer") it.copy(label = "ABC", action = KeyAction.ALPHA) else it
            })
        }
    }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var containerPos by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var pressedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()
    var repeatJob by remember { mutableStateOf<Job?>(null) }

    fun findKey(pos: Offset): KeyDef? {
        var best: KeyDef? = null
        var bestDist = Float.MAX_VALUE
        for (row in rows) for (key in row) {
            val rect = bounds[key.id] ?: continue
            var centre = rect.center
            val b = bias[key.id]
            if (b != null && b.count >= 3) {
                centre += Offset(b.dx * rect.width * 0.6f, b.dy * rect.height * 0.6f)
            }
            val dx = pos.x - centre.x
            val dy = pos.y - centre.y
            val dist = dx * dx + dy * dy
            if (dist < bestDist) {
                bestDist = dist
                best = key
            }
        }
        return best
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(Brush.verticalGradient(listOf(theme.bodyTop, theme.bodyBottom)))
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        SuggestionStrip(theme, suggestions, stripMessage, onSuggestion)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { containerPos = it.positionInRoot() }
            .onSizeChanged { containerSize = it }
            .pointerInput(rows, bias) {
                awaitPointerEventScope {
                    val active = mutableMapOf<PointerId, KeyDef>()
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            when {
                                change.changedToDown() && !change.isConsumed -> {
                                    val key = findKey(change.position)
                                    if (key != null) {
                                        active[change.id] = key
                                        pressedIds = pressedIds + key.id
                                        val rect = bounds[key.id]
                                        val dxFrac = if (rect != null && rect.width > 0) {
                                            (change.position.x - rect.center.x) / rect.width
                                        } else 0f
                                        val dyFrac = if (rect != null && rect.height > 0) {
                                            (change.position.y - rect.center.y) / rect.height
                                        } else 0f
                                        val normX = if (containerSize.width > 0) {
                                            change.position.x / containerSize.width
                                        } else 0f
                                        val normY = if (containerSize.height > 0) {
                                            change.position.y / containerSize.height
                                        } else 0f
                                        onKey(key, dxFrac, dyFrac, normX, normY)
                                        if (key.action == KeyAction.BACKSPACE) {
                                            repeatJob?.cancel()
                                            repeatJob = scope.launch {
                                                delay(420)
                                                while (isActive) {
                                                    onKeyRepeat(key)
                                                    delay(55)
                                                }
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                                change.changedToUpOrCanceled() -> {
                                    val key = active.remove(change.id)
                                    if (key != null) {
                                        if (active.values.none { it.id == key.id }) {
                                            pressedIds = pressedIds - key.id
                                        }
                                        if (key.action == KeyAction.BACKSPACE) {
                                            repeatJob?.cancel()
                                            repeatJob = null
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
                }
                },
        ) {
            if (layout == Layout.EMOJI) {
            EmojiPanel(onEmojiPick)
        }
        rows.forEach { row ->
            KeyRow(
                theme = theme,
                row = row,
                shift = shift,
                listening = listening,
                pressedIds = pressedIds,
                waveChar = waveChar,
                waveTick = waveTick,
                onBounds = { id, rect -> bounds[id] = rect },
                containerPos = { containerPos },
            )
        }
        }
    }
}

@Composable
private fun SuggestionStrip(
    theme: KbTheme,
    suggestions: List<String>,
    stripMessage: String?,
    onSuggestion: (String) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(42.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            stripMessage != null -> Text(
                text = stripMessage,
                color = theme.stripText,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            suggestions.isNotEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .clickable { onSuggestion(emoji) }
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                    ) {
                        Text(text = emoji, fontSize = 19.sp)
                    }
                }
            }
            else -> Text(
                text = "C L A C K .   C L A C K .   D I N G .",
                color = theme.stripText.copy(alpha = 0.45f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
            )
        }
    }
}

@Composable
private fun EmojiPanel(onEmojiPick: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(8),
        modifier = Modifier.fillMaxWidth().height(232.dp),
    ) {
        items(KeyDefs.emojiPanel) { emoji ->
            Box(
                modifier = Modifier
                    .height(52.dp)
                    .clickable { onEmojiPick(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = emoji, fontSize = 25.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun KeyRow(
    theme: KbTheme,
    row: List<KeyDef>,
    shift: ShiftState,
    listening: Boolean,
    pressedIds: Set<String>,
    waveChar: Char?,
    waveTick: Int,
    onBounds: (String, Rect) -> Unit,
    containerPos: () -> Offset,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
        // The 9-letter home row sits indented, like a real typewriter bank.
        val sidePad = if (row.size == 9) maxWidth / 20 else 0.dp
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = sidePad)) {
            row.forEach { key ->
                val cellWidth = maxWidth * (key.weight / totalWeight)
                Box(
                    modifier = Modifier
                        .weight(key.weight)
                        .height(58.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - containerPos()
                            onBounds(
                                key.id,
                                Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat())),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    KeyFace(
                        theme = theme,
                        key = key,
                        cellWidthDp = cellWidth.value,
                        pressed = key.id in pressedIds,
                        shift = shift,
                        listening = listening,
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
    pressed: Boolean,
    shift: ShiftState,
    listening: Boolean,
    waveChar: Char?,
    waveTick: Int,
) {
    val pressFraction by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) {
            tween(durationMillis = 55)
        } else {
            spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)
        },
        label = "press",
    )
    // Possessed-mode wave: this key rises on its turn, then settles.
    val waveOffset = remember { Animatable(0f) }
    val isWaveTarget = waveChar != null && (
        (key.action == KeyAction.CHAR && key.label.length == 1 &&
            key.label[0].lowercaseChar() == waveChar) ||
            (key.action == KeyAction.SPACE && waveChar == ' ')
        )
    LaunchedEffect(waveTick) {
        if (isWaveTarget && waveTick > 0) {
            waveOffset.animateTo(-10f, tween(durationMillis = 110))
            waveOffset.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }

    val wide = key.weight > 1.05f
    val faceWidth = if (wide) (cellWidthDp - 6f).dp else minOf(cellWidthDp - 4f, 48f).dp
    val faceHeight = if (wide) 46.dp else minOf(cellWidthDp * 1.14f, 54f).dp
    val shape = RoundedCornerShape(50)
    val active = (key.action == KeyAction.SHIFT && shift != ShiftState.OFF) ||
        (key.action == KeyAction.MIC && listening)
    val faceColor = if (active) theme.accent else theme.keyFace
    val inkColor = if (active) theme.bodyBottom else theme.keyText

    Box(contentAlignment = Alignment.Center) {
        // Key shadow: the gap under a real key, closing as it presses.
        Box(
            modifier = Modifier
                .offset { IntOffset(0, ((1f - pressFraction) * 12f).roundToInt()) }
                .size(faceWidth, faceHeight)
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.45f * (1f - pressFraction * 0.8f))),
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(0, (pressFraction * 12f + waveOffset.value * 2.6f).roundToInt()) }
                .scale(1f - pressFraction * 0.06f)
                .size(faceWidth, faceHeight)
                .clip(shape)
                .background(faceColor)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.5f), Color.Transparent),
                        center = Offset(faceWidth.value * 1.1f, faceHeight.value * 0.85f),
                        radius = faceWidth.value * 2.2f,
                    ),
                )
                .border(2.5.dp, theme.ring, shape),
            contentAlignment = Alignment.Center,
        ) {
            when (key.action) {
                KeyAction.SHIFT -> Box(contentAlignment = Alignment.Center) {
                    ShiftIcon(inkColor, Modifier.size(21.dp))
                    if (shift == ShiftState.CAPS) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 13.dp)
                                .size(14.dp, 3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(inkColor),
                        )
                    }
                }
                KeyAction.BACKSPACE -> BackspaceIcon(inkColor, Modifier.size(23.dp))
                KeyAction.ENTER -> EnterIcon(inkColor, Modifier.size(21.dp))
                KeyAction.MIC -> MicIcon(inkColor, Modifier.size(21.dp))
                KeyAction.EMOJI_PANEL -> Text(text = "😊", fontSize = 19.sp)
                KeyAction.SPACE -> Text(
                    text = "SPACE",
                    color = inkColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 3.sp,
                )
                else -> Text(
                    text = key.label,
                    color = inkColor,
                    fontSize = if (key.label.length > 1) 13.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                )
            }
        }
    }
}
