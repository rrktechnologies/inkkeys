package com.atollixglobal.inkkeys.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Hand-drawn line icons — no icon font, no extra dependency. */

@Composable
fun ShiftIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.86f, h * 0.48f)
            lineTo(w * 0.66f, h * 0.48f)
            lineTo(w * 0.66f, h * 0.88f)
            lineTo(w * 0.34f, h * 0.88f)
            lineTo(w * 0.34f, h * 0.48f)
            lineTo(w * 0.14f, h * 0.48f)
            close()
        }
        drawPath(path, color, style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round))
    }
}

@Composable
fun BackspaceIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val body = Path().apply {
            moveTo(w * 0.34f, h * 0.18f)
            lineTo(w * 0.9f, h * 0.18f)
            lineTo(w * 0.9f, h * 0.82f)
            lineTo(w * 0.34f, h * 0.82f)
            lineTo(w * 0.1f, h * 0.5f)
            close()
        }
        drawPath(body, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.52f, h * 0.36f), Offset(w * 0.74f, h * 0.64f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.74f, h * 0.36f), Offset(w * 0.52f, h * 0.64f), stroke, StrokeCap.Round)
    }
}

@Composable
fun EnterIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.85f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.55f)
            lineTo(w * 0.25f, h * 0.55f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.25f, h * 0.55f), Offset(w * 0.45f, h * 0.35f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.25f, h * 0.55f), Offset(w * 0.45f, h * 0.75f), stroke, StrokeCap.Round)
    }
}

@Composable
fun MicIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.36f, h * 0.08f),
            size = Size(w * 0.28f, h * 0.5f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.28f),
            size = Size(w * 0.64f, h * 0.52f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(color, Offset(w * 0.5f, h * 0.8f), Offset(w * 0.5f, h * 0.94f), stroke, StrokeCap.Round)
    }
}

@Composable
fun HomeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val roof = Path().apply {
            moveTo(w * 0.12f, h * 0.48f)
            lineTo(w * 0.5f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.48f)
        }
        drawPath(roof, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val walls = Path().apply {
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.24f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.42f)
        }
        drawPath(walls, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ThemesIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawCircle(color, radius = w * 0.36f, center = Offset(w / 2, h / 2), style = Stroke(width = stroke))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
        )
    }
}

@Composable
fun SettingsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val center = Offset(w / 2, h / 2)
        drawCircle(color, radius = w * 0.16f, center = center, style = Stroke(width = stroke))
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val inner = w * 0.27f
            val outer = w * 0.4f
            drawLine(
                color,
                Offset(center.x + (inner * kotlin.math.cos(angle)).toFloat(), center.y + (inner * kotlin.math.sin(angle)).toFloat()),
                Offset(center.x + (outer * kotlin.math.cos(angle)).toFloat(), center.y + (outer * kotlin.math.sin(angle)).toFloat()),
                stroke,
                StrokeCap.Round,
            )
        }
    }
}

@Composable
fun PrivacyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.82f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.5f)
            cubicTo(w * 0.82f, h * 0.74f, w * 0.68f, h * 0.86f, w * 0.5f, h * 0.92f)
            cubicTo(w * 0.32f, h * 0.86f, w * 0.18f, h * 0.74f, w * 0.18f, h * 0.5f)
            lineTo(w * 0.18f, h * 0.22f)
            close()
        }
        drawPath(shield, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        val check = Path().apply {
            moveTo(w * 0.36f, h * 0.5f)
            lineTo(w * 0.47f, h * 0.62f)
            lineTo(w * 0.66f, h * 0.38f)
        }
        drawPath(check, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ClipboardIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.2f, h * 0.14f),
            size = Size(w * 0.6f, h * 0.74f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.36f, h * 0.06f),
            size = Size(w * 0.28f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = stroke),
        )
        drawLine(color, Offset(w * 0.34f, h * 0.42f), Offset(w * 0.66f, h * 0.42f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.6f), Offset(w * 0.66f, h * 0.6f), stroke, StrokeCap.Round)
    }
}

@Composable
fun SmileIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawCircle(color, radius = w * 0.38f, center = Offset(w / 2, h / 2), style = Stroke(width = stroke))
        drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.36f, h * 0.42f))
        drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.64f, h * 0.42f))
        drawArc(
            color = color,
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.34f),
            size = Size(w * 0.4f, h * 0.4f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun CursorLeftIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.64f, h * 0.2f)
            lineTo(w * 0.36f, h * 0.5f)
            lineTo(w * 0.64f, h * 0.8f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CursorRightIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.2f)
            lineTo(w * 0.64f, h * 0.5f)
            lineTo(w * 0.36f, h * 0.8f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ResizeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), stroke, StrokeCap.Round)
        val up = Path().apply {
            moveTo(w * 0.3f, h * 0.32f)
            lineTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.7f, h * 0.32f)
        }
        val down = Path().apply {
            moveTo(w * 0.3f, h * 0.68f)
            lineTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.7f, h * 0.68f)
        }
        drawPath(up, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(down, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Globe: language switch key (bottom row). Own line icon. */
@Composable
fun GlobeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val r = w * 0.38f
        val centre = Offset(w / 2, h / 2)
        drawCircle(color, radius = r, center = centre, style = Stroke(width = stroke))
        // Vertical ellipse (meridian).
        drawOval(
            color = color,
            topLeft = Offset(centre.x - w * 0.18f, centre.y - r),
            size = Size(w * 0.36f, r * 2),
            style = Stroke(width = stroke),
        )
        // Equator + two latitude lines.
        drawLine(color, Offset(centre.x - r, centre.y), Offset(centre.x + r, centre.y), stroke, StrokeCap.Round)
        val lat = h * 0.22f
        val latHalf = r * 0.82f
        drawLine(color, Offset(centre.x - latHalf, centre.y - lat), Offset(centre.x + latHalf, centre.y - lat), stroke, StrokeCap.Round)
        drawLine(color, Offset(centre.x - latHalf, centre.y + lat), Offset(centre.x + latHalf, centre.y + lat), stroke, StrokeCap.Round)
    }
}

/** Menu: three plain lines (top strip, opens the menu panel). */
@Composable
fun MenuIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        for (i in 0..2) {
            val y = h * (0.28f + i * 0.22f)
            drawLine(color, Offset(w * 0.18f, y), Offset(w * 0.82f, y), stroke, StrokeCap.Round)
        }
    }
}

/** Magnifier for emoji / clipboard search. */
@Composable
fun SearchIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawCircle(
            color = color,
            radius = w * 0.30f,
            center = Offset(w * 0.42f, h * 0.42f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color,
            Offset(w * 0.64f, h * 0.64f),
            Offset(w * 0.86f, h * 0.86f),
            stroke,
            StrokeCap.Round,
        )
    }
}

/** Shield: incognito (menu panel + strip label). */
@Composable
fun ShieldIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.82f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.5f)
            cubicTo(w * 0.82f, h * 0.74f, w * 0.68f, h * 0.86f, w * 0.5f, h * 0.92f)
            cubicTo(w * 0.32f, h * 0.86f, w * 0.18f, h * 0.74f, w * 0.18f, h * 0.5f)
            lineTo(w * 0.18f, h * 0.22f)
            close()
        }
        drawPath(shield, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}
