package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Iconic four slanted parallel slashes mark next to TAKE FOUR wordmark. */
@Composable
fun TakeFourSlashesMark(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val skew = w * 0.22f
        val usableW = w - skew
        val barW = usableW * 0.145f
        val gap = (usableW - barW * 4f) / 3f
        for (i in 0 until 4) {
            val leftBottom = i * (barW + gap)
            val leftTop = leftBottom + skew
            val path = Path().apply {
                moveTo(leftTop, 0f)
                lineTo(leftTop + barW, 0f)
                lineTo(leftBottom + barW, h)
                lineTo(leftBottom, h)
                close()
            }
            drawPath(path, color = accent)
        }
    }
}

/** Custom minimalist stroke icons matching the printed bottom bar on Pages 3-5. */
@Composable
fun NavSongsIcon(color: Color, iconSize: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(iconSize)) {
        val s = size.minDimension
        val sw = s * 0.07f
        val stroke = Stroke(width = sw, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        val cx = s / 2f
        val left = s * 0.10f
        val right = s * 0.90f
        val top = s * 0.20f
        val bot = s * 0.80f
        val dip = s * 0.08f
        val path = Path().apply {
            moveTo(cx, top + dip)
            lineTo(left, top)
            lineTo(left, bot)
            lineTo(cx, bot + dip * 0.7f)
            lineTo(right, bot)
            lineTo(right, top)
            close()
            moveTo(cx, top + dip)
            lineTo(cx, bot + dip * 0.7f)
        }
        drawPath(path, color = color, style = stroke)
    }
}

@Composable
fun NavTunerIcon(color: Color, iconSize: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(iconSize)) {
        val s = size.minDimension
        val sw = s * 0.072f
        val cx = s / 2f
        val prongOffset = s * 0.19f
        val top = s * 0.12f
        val bendY = s * 0.44f
        val baseY = s * 0.58f
        val path = Path().apply {
            moveTo(cx - prongOffset, top)
            lineTo(cx - prongOffset, bendY)
            cubicTo(cx - prongOffset, baseY, cx + prongOffset, baseY, cx + prongOffset, bendY)
            lineTo(cx + prongOffset, top)
            moveTo(cx, baseY - s * 0.02f)
            lineTo(cx, s * 0.88f)
        }
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

@Composable
fun NavRecordIcon(color: Color, iconSize: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(iconSize)) {
        val s = size.minDimension
        val center = Offset(s / 2f, s / 2f)
        drawCircle(
            color = color,
            radius = s * 0.36f,
            center = center,
            style = Stroke(width = s * 0.07f),
        )
        drawCircle(
            color = color,
            radius = s * 0.14f,
            center = center,
        )
    }
}

@Composable
fun NavClickIcon(color: Color, iconSize: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(iconSize)) {
        val s = size.minDimension
        val sw = s * 0.07f
        val stroke = Stroke(width = sw, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        val path = Path().apply {
            moveTo(s * 0.34f, s * 0.14f)
            lineTo(s * 0.66f, s * 0.14f)
            lineTo(s * 0.78f, s * 0.86f)
            lineTo(s * 0.22f, s * 0.86f)
            close()
        }
        drawPath(path, color = color, style = stroke)
        // Pendulum arm & weight
        drawLine(
            color = color,
            start = Offset(s * 0.50f, s * 0.72f),
            end = Offset(s * 0.60f, s * 0.26f),
            strokeWidth = sw * 0.9f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = s * 0.07f,
            center = Offset(s * 0.56f, s * 0.44f),
        )
        // Base notch line
        drawLine(
            color = color,
            start = Offset(s * 0.25f, s * 0.72f),
            end = Offset(s * 0.75f, s * 0.72f),
            strokeWidth = sw * 0.8f,
        )
    }
}

@Composable
fun NavRiffsIcon(color: Color, iconSize: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(iconSize)) {
        val s = size.minDimension
        val sw = s * 0.07f
        val mid = s * 0.50f
        val path = Path().apply {
            moveTo(s * 0.08f, mid)
            lineTo(s * 0.20f, mid)
            lineTo(s * 0.29f, s * 0.28f)
            lineTo(s * 0.40f, s * 0.76f)
            lineTo(s * 0.52f, s * 0.18f)
            lineTo(s * 0.64f, s * 0.80f)
            lineTo(s * 0.74f, s * 0.38f)
            lineTo(s * 0.82f, mid)
            lineTo(s * 0.92f, mid)
        }
        drawPath(
            path,
            color = color,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
