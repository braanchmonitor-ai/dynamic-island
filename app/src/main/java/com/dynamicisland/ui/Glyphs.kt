package com.dynamicisland.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

enum class GlyphType { PLAY, PAUSE, NEXT, PREV, BARS }

/** Vector glyphs drawn on a Canvas: no icon library, no bitmaps, nothing animating. */
@Composable
fun MediaGlyph(type: GlyphType, modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (type) {
            GlyphType.PLAY -> drawPath(Path().apply {
                moveTo(w * 0.2f, 0f); lineTo(w, h / 2f); lineTo(w * 0.2f, h); close()
            }, color)
            GlyphType.PAUSE -> {
                drawRoundRect(color, Offset(w * 0.12f, 0f), Size(w * 0.28f, h), CornerRadius(w * 0.06f))
                drawRoundRect(color, Offset(w * 0.60f, 0f), Size(w * 0.28f, h), CornerRadius(w * 0.06f))
            }
            GlyphType.NEXT -> {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(w * 0.72f, h / 2f); lineTo(0f, h); close() }, color)
                drawRoundRect(color, Offset(w * 0.8f, 0f), Size(w * 0.2f, h), CornerRadius(w * 0.05f))
            }
            GlyphType.PREV -> {
                drawPath(Path().apply { moveTo(w, 0f); lineTo(w * 0.28f, h / 2f); lineTo(w, h); close() }, color)
                drawRoundRect(color, Offset(0f, 0f), Size(w * 0.2f, h), CornerRadius(w * 0.05f))
            }
            GlyphType.BARS -> {
                val fr = floatArrayOf(0.5f, 1f, 0.7f, 0.35f)
                val bw = w / 7f
                fr.forEachIndexed { i, f ->
                    val bh = h * f
                    drawRoundRect(color, Offset(i * bw * 2f, (h - bh) / 2f), Size(bw, bh), CornerRadius(bw / 2f))
                }
            }
        }
    }
}

@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, color: Color = Color(0xFF30D158)) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.16f, cap = StrokeCap.Round)
        val inset = stroke.width / 2f
        val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
        drawArc(Color(0x33FFFFFF), 0f, 360f, false, Offset(inset, inset), arcSize, style = stroke)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = stroke)
    }
}
