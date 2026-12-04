package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.BubbleColor
import com.example.model.BubbleExplosion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private class CachedBubbleAssets(
    val radius: Float,
    val color: BubbleColor,
    val bodyBrush: Brush,
    val edgeBrush: Brush,
    val highlightBrush: Brush,
    val edgeStroke: Stroke,
    val rimStroke: Stroke,
    val blueCrownStroke: Stroke,
    val tomatoStemPath: Path,
    val goldenStarPath: Path
)

private object BubbleRenderCache {
    private val cache = HashMap<Long, CachedBubbleAssets>(24)
    val scratchPath = Path()

    private fun key(color: BubbleColor, radius: Float): Long {
        val rInt = (radius * 10f).roundToInt().toLong()
        return (color.ordinal.toLong() shl 32) or (rInt and 0xFFFFFFFFL)
    }

    fun get(color: BubbleColor, radius: Float): CachedBubbleAssets {
        val k = key(color, radius)
        cache[k]?.let { return it }

        if (cache.size > 48) {
            cache.clear()
        }

        val highlightCenter = Offset(-radius * 0.36f, -radius * 0.36f)
        val emblemR = radius * 0.46f

        val tomatoStem = Path().apply {
            moveTo(0f, -emblemR * 0.9f)
            lineTo(-emblemR * 0.45f, -emblemR * 0.5f)
            lineTo(-emblemR * 0.15f, -emblemR * 0.4f)
            lineTo(0f, -emblemR * 0.25f)
            lineTo(emblemR * 0.15f, -emblemR * 0.4f)
            lineTo(emblemR * 0.45f, -emblemR * 0.5f)
            close()
        }

        val starPath = Path().apply {
            val points = 5
            val outerR = emblemR * 0.95f
            val innerR = emblemR * 0.45f
            val step = (2 * PI / (points * 2)).toFloat()
            var angle = -PI.toFloat() / 2f
            for (i in 0 until points * 2) {
                val r = if (i % 2 == 0) outerR else innerR
                val x = cos(angle) * r
                val y = sin(angle) * r
                if (i == 0) moveTo(x, y) else lineTo(x, y)
                angle += step
            }
            close()
        }

        val created = CachedBubbleAssets(
            radius = radius,
            color = color,
            bodyBrush = Brush.radialGradient(
                colors = listOf(
                    color.lightColor.copy(alpha = 0.92f),
                    color.baseColor.copy(alpha = 0.96f),
                    color.darkColor
                ),
                center = Offset(-radius * 0.28f, -radius * 0.28f),
                radius = radius * 1.25f
            ),
            edgeBrush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    color.lightColor.copy(alpha = 0.4f),
                    Color.White.copy(alpha = 0.7f)
                ),
                center = Offset.Zero,
                radius = radius
            ),
            highlightBrush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.5f),
                    Color.Transparent
                ),
                center = highlightCenter,
                radius = radius * 0.4f
            ),
            edgeStroke = Stroke(width = radius * 0.08f),
            rimStroke = Stroke(width = radius * 0.09f),
            blueCrownStroke = Stroke(width = emblemR * 0.12f),
            tomatoStemPath = tomatoStem,
            goldenStarPath = starPath
        )
        cache[k] = created
        return created
    }
}

fun DrawScope.drawGlossyBubbleByColor(
    color: BubbleColor,
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
    alpha: Float = 1f
) {
    if (radiusPx <= 0.5f || alpha <= 0.01f) return
    val assets = BubbleRenderCache.get(color, radiusPx)
    val a = alpha.coerceIn(0f, 1f)

    withTransform({
        translate(left = centerX, top = centerY)
    }) {
        // 1. Ambient Drop Shadow underneath
        drawCircle(
            color = Color(0x33000000),
            radius = radiusPx * 0.95f,
            center = Offset(0f, radiusPx * 0.12f),
            alpha = a
        )

        // 2. Translucent outer atmospheric glow ring
        drawCircle(
            color = color.lightColor.copy(alpha = 0.45f * a),
            radius = radiusPx * 1.06f,
            center = Offset.Zero
        )

        // 3. Spherical 3D Radial Gradient Body
        drawCircle(
            brush = assets.bodyBrush,
            radius = radiusPx,
            center = Offset.Zero,
            alpha = a
        )

        // 4. Inner Glass Edge Ring
        drawCircle(
            brush = assets.edgeBrush,
            radius = radiusPx * 0.98f,
            center = Offset.Zero,
            alpha = a,
            style = assets.edgeStroke
        )

        // 5. Center Emblem / Fruit Motif
        drawFruitEmblemCached(
            assets = assets,
            radius = radiusPx * 0.46f,
            alpha = a
        )

        // 6. Secondary bottom-right soft rim reflection
        drawArc(
            color = Color.White.copy(alpha = 0.35f * a),
            startAngle = 35f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = Offset(-radiusPx * 0.85f, -radiusPx * 0.85f),
            size = Size(radiusPx * 1.7f, radiusPx * 1.7f),
            style = assets.rimStroke
        )

        // 7. Specular Top-Left Highlight (Bright Gloss Crescent)
        val highlightX = -radiusPx * 0.36f
        val highlightY = -radiusPx * 0.36f
        drawOval(
            brush = assets.highlightBrush,
            topLeft = Offset(highlightX - radiusPx * 0.32f, highlightY - radiusPx * 0.22f),
            size = Size(radiusPx * 0.64f, radiusPx * 0.44f),
            alpha = a
        )

        // Tiny secondary sparkling dot
        drawCircle(
            color = Color.White.copy(alpha = 0.85f * a),
            radius = radiusPx * 0.08f,
            center = Offset(-radiusPx * 0.54f, -radiusPx * 0.12f)
        )
    }
}

private fun DrawScope.drawFruitEmblemCached(
    assets: CachedBubbleAssets,
    radius: Float,
    alpha: Float
) {
    when (assets.color) {
        BubbleColor.RED -> {
            drawCircle(
                color = Color(0xFFD50000).copy(alpha = 0.9f * alpha),
                radius = radius * 0.88f,
                center = Offset(0f, radius * 0.08f)
            )
            drawPath(
                path = assets.tomatoStemPath,
                color = Color(0xFF2E7D32).copy(alpha = alpha),
                style = Fill
            )
        }
        BubbleColor.BLUE -> {
            drawCircle(
                color = Color(0xFF0D47A1).copy(alpha = 0.9f * alpha),
                radius = radius * 0.82f,
                center = Offset.Zero
            )
            drawCircle(
                color = Color(0xFF1976D2).copy(alpha = alpha),
                radius = radius * 0.35f,
                center = Offset(0f, -radius * 0.25f),
                style = assets.blueCrownStroke
            )
        }
        BubbleColor.YELLOW -> {
            drawOval(
                color = Color(0xFFFFB300).copy(alpha = 0.9f * alpha),
                topLeft = Offset(-radius * 0.8f, -radius * 0.6f),
                size = Size(radius * 1.6f, radius * 1.2f)
            )
            drawOval(
                color = Color(0xFF43A047).copy(alpha = alpha),
                topLeft = Offset(-radius * 0.2f, -radius * 0.95f),
                size = Size(radius * 0.5f, radius * 0.35f)
            )
        }
        BubbleColor.GREEN -> {
            drawCircle(
                color = Color(0xFF1B5E20).copy(alpha = 0.9f * alpha),
                radius = radius * 0.85f,
                center = Offset.Zero
            )
            drawCircle(
                color = Color(0xFF69F0AE).copy(alpha = 0.9f * alpha),
                radius = radius * 0.68f,
                center = Offset.Zero
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.8f * alpha),
                radius = radius * 0.25f,
                center = Offset.Zero
            )
        }
        BubbleColor.PURPLE -> {
            val grapeRadius = radius * 0.34f
            val grapeColor = Color(0xFF4A148C).copy(alpha = 0.9f * alpha)
            drawCircle(grapeColor, grapeRadius, Offset(-grapeRadius * 0.7f, -grapeRadius * 0.5f))
            drawCircle(grapeColor, grapeRadius, Offset(grapeRadius * 0.7f, -grapeRadius * 0.5f))
            drawCircle(grapeColor, grapeRadius, Offset(0f, grapeRadius * 0.5f))
        }
        BubbleColor.GOLDEN_STAR -> {
            drawPath(
                path = assets.goldenStarPath,
                color = Color.White.copy(alpha = alpha),
                style = Fill
            )
        }
    }
}

fun DrawScope.drawStar(
    centerX: Float,
    centerY: Float,
    points: Int,
    outerRadius: Float,
    innerRadius: Float,
    color: Color,
    rotationDeg: Float = 0f
) {
    val path = BubbleRenderCache.scratchPath
    path.reset()
    val angleStep = (2 * PI / (points * 2)).toFloat()
    var currentAngle = (-PI.toFloat() / 2f) + (rotationDeg * PI.toFloat() / 180f)

    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = centerX + cos(currentAngle) * r
        val y = centerY + sin(currentAngle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        currentAngle += angleStep
    }
    path.close()
    drawPath(path, color, style = Fill)
}

fun DrawScope.drawShard(
    centerX: Float,
    centerY: Float,
    size: Float,
    rotationDeg: Float,
    color: Color
) {
    val rad = rotationDeg * PI.toFloat() / 180f
    val cosA = cos(rad)
    val sinA = sin(rad)
    val len = size * 1.45f
    val wid = size * 0.62f

    val path = BubbleRenderCache.scratchPath
    path.reset()
    path.moveTo(centerX + cosA * len, centerY + sinA * len)
    path.lineTo(centerX - sinA * wid, centerY + cosA * wid)
    path.lineTo(centerX - cosA * (len * 0.65f), centerY - sinA * (len * 0.65f))
    path.lineTo(centerX + sinA * wid, centerY - cosA * wid)
    path.close()
    drawPath(path, color, style = Fill)
}

fun DrawScope.drawBubbleExplosion(explosion: BubbleExplosion) {
    val p = explosion.progress.coerceIn(0f, 1f)
    val fade = (1f - p) * (1f - p * 0.35f)
    val cx = explosion.x
    val cy = explosion.y
    val maxR = explosion.maxRadius

    // 1. Expanding luminous plasma flash (layered soft glow without shader allocations)
    val flashAlpha = ((1f - p * 1.5f).coerceIn(0f, 1f)) * 0.92f
    if (flashAlpha > 0.01f) {
        val flashRadius = maxR * (0.35f + p * 0.95f)
        drawCircle(
            color = explosion.baseColor.copy(alpha = flashAlpha * 0.28f),
            radius = flashRadius,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = explosion.lightColor.copy(alpha = flashAlpha * 0.58f),
            radius = flashRadius * 0.65f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = flashAlpha * 0.88f),
            radius = flashRadius * 0.34f,
            center = Offset(cx, cy)
        )
    }

    // 2. Radial starburst blast rays shooting outward
    val innerRayR = maxR * (0.18f + p * 0.62f)
    val outerRayR = maxR * (0.48f + p * 0.88f)
    val angleStep = (2 * PI / explosion.rayCount).toFloat()
    for (i in 0 until explosion.rayCount) {
        val angle = explosion.rotationOffset + i * angleStep
        val cosA = cos(angle)
        val sinA = sin(angle)
        val rayColor = if (i % 2 == 0) Color.White else explosion.lightColor
        drawLine(
            color = rayColor.copy(alpha = fade * 0.92f),
            start = Offset(cx + cosA * innerRayR, cy + sinA * innerRayR),
            end = Offset(cx + cosA * outerRayR, cy + sinA * outerRayR),
            strokeWidth = (maxR * 0.14f * (1f - p * 0.65f)).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )
    }

    // 3. Dual expanding shock rings (colored outer + white inner pop rim)
    val outerRingR = maxR * (0.32f + p * 0.78f)
    drawCircle(
        color = explosion.baseColor.copy(alpha = fade * 0.85f),
        radius = outerRingR,
        center = Offset(cx, cy),
        style = Stroke(width = (maxR * 0.14f * (1f - p * 0.7f)).coerceAtLeast(2f))
    )

    val innerRingR = maxR * (0.2f + p * 0.58f)
    drawCircle(
        color = Color.White.copy(alpha = fade * 0.75f),
        radius = innerRingR,
        center = Offset(cx, cy),
        style = Stroke(width = (maxR * 0.08f * (1f - p * 0.75f)).coerceAtLeast(1.5f))
    )
}
