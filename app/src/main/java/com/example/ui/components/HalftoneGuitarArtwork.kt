package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Scalable transparent single-ink halftone guitar headstock & neck artwork.
 * Rendered diagonally from lower-left to upper-right with crisp dot shading,
 * 6-in-line tuning pegs, nut, frets, inlay dots, and 6 guitar strings.
 * Directly tinted with [accent] over a 100% transparent background.
 */
@Composable
fun HalftoneGuitarHeroArt(
    accent: Color,
    paperCutout: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Transform into rotated neck coordinate frame where +X runs up-right along the neck
        val angleDeg = -28f
        val pivot = Offset(w * 0.50f, h * 0.52f)

        withTransform({
            rotate(degrees = angleDeg, pivot = pivot)
        }) {
            val neckLen = w * 1.38f
            val leftX = -w * 0.14f
            val nutX = w * 0.62f
            val centerY = h * 0.64f
            val neckHalfH = h * 0.115f
            val headStart = nutX + w * 0.028f
            val headEnd = leftX + neckLen * 0.88f

            // Neck silhouette (fretboard area, tapering gently toward nut)
            val neckPath = Path().apply {
                moveTo(leftX, centerY - neckHalfH * 1.18f)
                lineTo(nutX, centerY - neckHalfH * 0.86f)
                lineTo(nutX, centerY + neckHalfH * 0.86f)
                lineTo(leftX, centerY + neckHalfH * 1.18f)
                close()
            }

            // Classic electric 6-in-line headstock silhouette
            val headPath = Path().apply {
                moveTo(nutX, centerY - neckHalfH * 0.86f)
                lineTo(headStart, centerY - neckHalfH * 0.92f)
                // Lower treble horn flare / chin
                cubicTo(
                    headStart + w * 0.06f, centerY - neckHalfH * 1.35f,
                    headStart + w * 0.12f, centerY - neckHalfH * 1.95f,
                    headEnd - w * 0.09f, centerY - neckHalfH * 2.05f,
                )
                // Rounded nose tip
                cubicTo(
                    headEnd + w * 0.06f, centerY - neckHalfH * 2.10f,
                    headEnd + w * 0.10f, centerY - neckHalfH * 0.95f,
                    headEnd - w * 0.02f, centerY - neckHalfH * 0.55f,
                )
                // Swept upper contour back down to top of neck
                cubicTo(
                    headStart + w * 0.22f, centerY + neckHalfH * 0.25f,
                    headStart + w * 0.14f, centerY + neckHalfH * 0.98f,
                    headStart + w * 0.04f, centerY + neckHalfH * 0.95f,
                )
                lineTo(nutX, centerY + neckHalfH * 0.86f)
                close()
            }

            // 1. Halftone shading across fretboard neck (denser at edges, slightly lighter middle)
            clipPath(neckPath) {
                drawPath(neckPath, color = accent.copy(alpha = 0.22f))
                val step = (h * 0.022f).coerceIn(3.5f, 9f)
                var gx = leftX
                var rowIdx = 0
                while (gx <= nutX + step) {
                    var gy = centerY - neckHalfH * 1.25f
                    var colIdx = 0
                    while (gy <= centerY + neckHalfH * 1.25f) {
                        val ox = gx + if (colIdx % 2 == 0) 0f else step * 0.5f
                        val distFromCenter = kotlin.math.abs(gy - centerY) / (neckHalfH * 1.1f)
                        val wave = 0.5f + 0.5f * sin(ox * 0.025f)
                        val density = (0.58f + distFromCenter * 0.42f + wave * 0.10f).coerceIn(0.32f, 1.0f)
                        drawCircle(
                            color = accent,
                            radius = step * 0.49f * density,
                            center = Offset(ox, gy),
                        )
                        gy += step
                        colIdx++
                    }
                    gx += step
                    rowIdx++
                }
            }

            // 2. Crisp fretboard edge lines & frets
            val fretRatios = listOf(0.08f, 0.19f, 0.30f, 0.405f, 0.505f, 0.60f, 0.69f, 0.775f, 0.855f, 0.93f)
            for (r in fretRatios) {
                val fx = leftX + (nutX - leftX) * r
                val hh = neckHalfH * (1.18f - 0.32f * r)
                drawLine(
                    color = paperCutout.copy(alpha = 0.92f),
                    start = Offset(fx, centerY - hh),
                    end = Offset(fx, centerY + hh),
                    strokeWidth = (h * 0.0085f).coerceAtLeast(1.8f),
                )
            }
            // Fret marker inlay dots (cutout circles for bold print look)
            val inlayPositions = listOf(0.245f, 0.455f, 0.645f, 0.815f)
            for (r in inlayPositions) {
                val ix = leftX + (nutX - leftX) * r
                drawCircle(
                    color = paperCutout,
                    radius = neckHalfH * 0.17f,
                    center = Offset(ix, centerY),
                )
            }

            // 3. Solid thick nut bar
            drawLine(
                color = paperCutout,
                start = Offset(nutX, centerY - neckHalfH * 0.88f),
                end = Offset(nutX, centerY + neckHalfH * 0.88f),
                strokeWidth = (w * 0.019f).coerceAtLeast(4f),
            )
            drawLine(
                color = accent,
                start = Offset(nutX - 1f, centerY - neckHalfH * 0.88f),
                end = Offset(nutX - 1f, centerY + neckHalfH * 0.88f),
                strokeWidth = (w * 0.005f).coerceAtLeast(1.5f),
            )

            // 4. Halftone headstock (dramatic dot-screen gradient from dense lower shadow to lighter highlight)
            clipPath(headPath) {
                drawPath(headPath, color = accent.copy(alpha = 0.10f))
                val step = (h * 0.023f).coerceIn(3.8f, 9.5f)
                var gx = nutX
                var row = 0
                while (gx <= headEnd + w * 0.12f) {
                    var gy = centerY - neckHalfH * 2.25f
                    var col = 0
                    while (gy <= centerY + neckHalfH * 1.15f) {
                        val ox = gx + if (col % 2 == 0) 0f else step * 0.5f
                        // Shade thicker along bottom edge and near tip
                        val normY = ((gy - (centerY - neckHalfH * 2.15f)) / (neckHalfH * 3.15f)).coerceIn(0f, 1f)
                        val normX = ((ox - nutX) / (headEnd - nutX).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val dHighlight = sqrt((normX - 0.52f) * (normX - 0.52f) + (normY - 0.42f) * (normY - 0.42f))
                        val density = (0.38f + normY * 0.55f + (dHighlight - 0.25f) * 0.52f).coerceIn(0.24f, 1.0f)
                        drawCircle(
                            color = accent,
                            radius = step * 0.51f * density,
                            center = Offset(ox, gy),
                        )
                        gy += step
                        col++
                    }
                    gx += step
                    row++
                }
            }

            // Headstock tuning post circles (6 in-line) + protruding halftone tuning pegs
            val pegCount = 6
            for (i in 0 until pegCount) {
                val t = i.toFloat() / (pegCount - 1)
                val postX = headStart + w * 0.055f + t * (headEnd - headStart - w * 0.10f)
                val postY = centerY - neckHalfH * (0.48f + t * 0.90f)

                // Stem going upward/left along headstock tuning edge
                val stemEndX = postX - w * 0.015f
                val stemEndY = postY - neckHalfH * 1.02f
                drawLine(
                    color = accent,
                    start = Offset(postX, postY),
                    end = Offset(stemEndX, stemEndY),
                    strokeWidth = (h * 0.022f).coerceAtLeast(3.5f),
                    cap = StrokeCap.Round,
                )
                // Oval tuning button with crisp halftone dot look
                val btnCenter = Offset(stemEndX, stemEndY)
                val btnRx = h * 0.042f
                val btnRy = h * 0.032f
                drawCircle(
                    color = accent,
                    radius = btnRx,
                    center = btnCenter,
                )
                drawCircle(
                    color = paperCutout.copy(alpha = 0.38f),
                    radius = btnRy * 0.48f,
                    center = Offset(btnCenter.x - btnRx * 0.22f, btnCenter.y - btnRy * 0.2f),
                )

                // Post ring on face of headstock
                drawCircle(
                    color = paperCutout,
                    radius = neckHalfH * 0.145f,
                    center = Offset(postX, postY),
                )
                drawCircle(
                    color = accent,
                    radius = neckHalfH * 0.09f,
                    center = Offset(postX, postY),
                )

                // Guitar string from left end of neck -> nut -> tuning post
                val sFrac = (i - 2.5f) / 3.0f // -0.83 to +0.83
                val leftSy = centerY + sFrac * neckHalfH * 0.95f
                val nutSy = centerY + sFrac * neckHalfH * 0.70f
                val sw = (h * (0.0115f - i * 0.0011f)).coerceAtLeast(1.2f)

                drawLine(
                    color = paperCutout.copy(alpha = 0.95f),
                    start = Offset(leftX, leftSy),
                    end = Offset(nutX, nutSy),
                    strokeWidth = sw,
                )
                drawLine(
                    color = paperCutout.copy(alpha = 0.85f),
                    start = Offset(nutX, nutSy),
                    end = Offset(postX, postY),
                    strokeWidth = (sw * 0.85f).coerceAtLeast(1.0f),
                )
            }
        }
    }
}

/**
 * Compact angled halftone fretboard strip used in the folded scroll header
 * and on the Play / Performance screen (matching Page 5 reference).
 */
@Composable
fun HalftoneFretboardStrip(
    accent: Color,
    paperCutout: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val pivot = Offset(w * 0.5f, h * 0.55f)
        withTransform({
            rotate(degrees = -17f, pivot = pivot)
        }) {
            val leftX = -w * 0.15f
            val rightX = w * 1.15f
            val midY = h * 0.62f
            val halfH = h * 0.44f

            val boardPath = Path().apply {
                moveTo(leftX, midY - halfH * 1.05f)
                lineTo(rightX, midY - halfH * 0.82f)
                lineTo(rightX, midY + halfH * 0.82f)
                lineTo(leftX, midY + halfH * 1.05f)
                close()
            }

            clipPath(boardPath) {
                drawPath(boardPath, color = accent.copy(alpha = 0.25f))
                val step = (h * 0.095f).coerceIn(3.5f, 7.5f)
                var gx = leftX
                while (gx <= rightX) {
                    var gy = midY - halfH * 1.1f
                    var col = 0
                    while (gy <= midY + halfH * 1.1f) {
                        val ox = gx + if (col % 2 == 0) 0f else step * 0.5f
                        val dist = kotlin.math.abs(gy - midY) / halfH
                        val density = (0.55f + dist * 0.45f).coerceIn(0.4f, 1.0f)
                        drawCircle(
                            color = accent,
                            radius = step * 0.49f * density,
                            center = Offset(ox, gy),
                        )
                        gy += step
                        col++
                    }
                    gx += step
                }

                // Frets
                val fretCount = 9
                for (i in 1 until fretCount) {
                    val fx = leftX + (rightX - leftX) * (i.toFloat() / fretCount)
                    drawLine(
                        color = paperCutout.copy(alpha = 0.9f),
                        start = Offset(fx, midY - halfH * 1.1f),
                        end = Offset(fx, midY + halfH * 1.1f),
                        strokeWidth = 2.2f,
                    )
                }

                // Inlay dots
                for (dotPos in listOf(0.27f, 0.61f)) {
                    val ix = leftX + (rightX - leftX) * dotPos
                    drawCircle(
                        color = paperCutout,
                        radius = halfH * 0.2f,
                        center = Offset(ix, midY),
                    )
                }

                // 6 Strings
                for (s in 0 until 6) {
                    val sf = (s - 2.5f) / 3.0f
                    drawLine(
                        color = paperCutout.copy(alpha = 0.92f),
                        start = Offset(leftX, midY + sf * halfH * 0.88f),
                        end = Offset(rightX, midY + sf * halfH * 0.68f),
                        strokeWidth = (2.2f - s * 0.18f).coerceAtLeast(1.1f),
                    )
                }
            }
        }
    }
}
