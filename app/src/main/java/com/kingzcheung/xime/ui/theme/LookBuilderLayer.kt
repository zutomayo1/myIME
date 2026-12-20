package com.kingzcheung.xime.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext

/**
 * Visual Style Builder：只在开启时叠一层可调的高光 / 边框 / 阴影 / 纹理，位于键帽底色/材质之上、文字之下。
 * 放在 .clip(keyClipShape) 之后调用，所以一切都在键帽轮廓内。
 */
internal fun Modifier.lookBuilderLayer(radius: Dp, capsule: Boolean, accent: Color, foreground: Color,
    allowKeyFill: Boolean = true, layersOverride: LookLayers? = null): Modifier = composed {
    val look = LookBuilder.current
    val layers = layersOverride ?: run {
        if (!look.enabled) return@composed this
        look.layers
    }
    val wantedFill = if (allowKeyFill) layers.keyFill else LookKeyFill.NONE
    val context = LocalContext.current
    val keyImage: ImageBitmap? = if (wantedFill == LookKeyFill.IMAGE && layers.hasKeyImage) {
        val file = LookBuilder.keyImageFile(context)
        remember(file.path, file.lastModified()) {
            if (file.isFile) runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull() else null
        }
    } else null
    drawWithCache {
        val w = size.width
        val h = size.height
        val pad = 0.5f * density
        val r = (if (capsule) minOf(w, h) / 2f else radius.toPx()).coerceIn(0f, minOf(w, h) / 2f)
        val corner = CornerRadius((r - pad).coerceAtLeast(0f))
        val path = Path().apply { addRoundRect(RoundRect(Rect(pad, pad, w - pad, h - pad), corner)) }
        val borderColor = when (layers.borderTone) {
            LookBorderTone.ACCENT -> accent
            LookBorderTone.WHITE -> Color.White
            LookBorderTone.BLACK -> Color.Black
        }
        val borderPx = layers.borderWidth.dp.toPx()
        val glowPx = layers.borderGlow * 5.dp.toPx()
        val highlightAlpha = layers.highlight.coerceIn(0f, 1f) * 0.5f
        val highlightEnd = (h * layers.highlightReach.coerceIn(0.05f, 1f)).coerceAtLeast(1f)
        val shadowAlpha = layers.shadowDepth.coerceIn(0f, 1f) * 0.45f
        val shadow = when (layers.shadowDirection) {
            LookShadowDirection.BOTTOM -> Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = shadowAlpha)), startY = h * 0.55f, endY = h)
            LookShadowDirection.TOP -> Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent), startY = 0f, endY = h * 0.45f)
            LookShadowDirection.LEFT -> Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent), startX = 0f, endX = w * 0.45f)
            LookShadowDirection.RIGHT -> Brush.horizontalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = shadowAlpha)), startX = w * 0.55f, endX = w)
        }
        val texture = layers.texture
        val textureColor = foreground.copy(alpha = layers.textureOpacity.coerceIn(0f, 0.5f))
        val keyFill = wantedFill
        onDrawWithContent {
            clipPath(path) {
                when (keyFill) {
                    LookKeyFill.GRADIENT -> drawRect(
                        brush = Brush.verticalGradient(listOf(Color(layers.keyGradientFrom), Color(layers.keyGradientTo))),
                        size = size)
                    LookKeyFill.IMAGE -> if (keyImage != null) drawImage(keyImage,
                        dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()),
                        filterQuality = FilterQuality.Low)
                    LookKeyFill.NONE -> Unit
                }
                if (shadowAlpha > 0f) drawRect(brush = shadow, size = size)
                if (highlightAlpha > 0f) {
                    drawRect(brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = highlightAlpha), Color.Transparent), startY = 0f, endY = highlightEnd),
                        size = Size(w, highlightEnd))
                }
                if (texture != LookTexture.NONE && textureColor.alpha > 0f) drawLookTexture(texture, textureColor)
            }
            if (borderPx > 0f) {
                if (glowPx > 0f) {
                    drawPath(path, borderColor.copy(alpha = layers.borderGlow * 0.30f),
                        style = Stroke(width = borderPx + glowPx))
                }
                drawPath(path, borderColor.copy(alpha = 0.65f), style = Stroke(width = borderPx))
            }
            drawContent()
        }
    }
}

private fun DrawScope.drawLookTexture(texture: LookTexture, color: Color) {
    val w = size.width
    val h = size.height
    when (texture) {
        LookTexture.STRIPES -> {
            val step = 10.dp.toPx()
            val thick = 2.dp.toPx()
            var x = -h
            while (x < w) {
                drawLine(color, Offset(x, h), Offset(x + h, 0f), strokeWidth = thick)
                x += step
            }
        }
        LookTexture.DOTS -> {
            val step = 14.dp.toPx()
            val radius = 1.4.dp.toPx()
            var y = step / 2f
            while (y < h) {
                var x = step / 2f
                while (x < w) {
                    drawCircle(color, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        LookTexture.HONEYCOMB -> {
            val side = 9.dp.toPx()
            val dx = side * 1.5f
            val dy = side * 1.7320508f
            val stroke = Stroke(width = 1.dp.toPx())
            var col = -1
            while (col * dx < w + side * 2) {
                val offset = if (col % 2 == 0) 0f else dy / 2f
                var row = -1
                while (row * dy + offset < h + dy) {
                    val cx = col * dx
                    val cy = row * dy + offset
                    val hex = Path()
                    for (i in 0 until 6) {
                        val a = Math.PI / 3.0 * i
                        val x = cx + (Math.cos(a) * side).toFloat()
                        val y = cy + (Math.sin(a) * side).toFloat()
                        if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                    }
                    hex.close()
                    drawPath(hex, color, style = stroke)
                    row++
                }
                col++
            }
        }
        LookTexture.NONE -> Unit
    }
}
