package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BubbleGrid
import com.example.model.GameRenderFrame
import com.example.model.ParticleShape
import com.example.ui.theme.LocalGameTheme
import com.example.ui.theme.TitanOneFontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameCanvas(
    grid: BubbleGrid,
    dangerLineY: Float,
    renderStateFlow: StateFlow<GameRenderFrame> = remember { MutableStateFlow(GameRenderFrame()) },
    onAim: (touchX: Float, touchY: Float) -> Unit,
    onReleaseShoot: () -> Unit,
    onGeometryChanged: (width: Float, height: Float) -> Unit,
    onCanvasOriginMeasured: (Offset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val frameState = renderStateFlow.collectAsStateWithLifecycle()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                onCanvasOriginMeasured(coords.positionInRoot())
            }
            .testTag("bubble_play_area")
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        LaunchedEffect(widthPx, heightPx) {
            onGeometryChanged(widthPx, heightPx)
        }

        // Layer A: Hardware-cached static honeycomb grid (only redraws when grid or dangerLineY changes)
        StaticGridCanvas(
            grid = grid,
            dangerLineY = dangerLineY,
            widthPx = widthPx,
            frameState = frameState
        )

        // Layer B: Zero-recomposition dynamic playfield (aiming line, flying ball, explosions, particles)
        DynamicEffectsCanvas(
            bubbleRadius = grid.bubbleRadius,
            frameState = frameState,
            onAim = onAim,
            onReleaseShoot = onReleaseShoot
        )

        // Layer C: Floating combo & score popups (only composes nodes when banners exist)
        FloatingBannersOverlay(frameState = frameState)
    }
}

@Composable
private fun StaticGridCanvas(
    grid: BubbleGrid,
    dangerLineY: Float,
    widthPx: Float,
    frameState: State<GameRenderFrame>
) {
    val density = LocalDensity.current
    val dangerDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }
    val dangerStrokeWidth = with(density) { 2.dp.toPx() }
    val r = grid.bubbleRadius

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val shake = frameState.value.screenShakeIntensity
                if (shake > 0.3f) {
                    translationX = (Random.nextFloat() - 0.5f) * 2f * shake
                    translationY = (Random.nextFloat() - 0.5f) * 2f * shake
                } else {
                    translationX = 0f
                    translationY = 0f
                }
            }
    ) {
        // Danger Line above the cannon
        drawLine(
            color = Color(0x77FF1744),
            start = Offset(0f, dangerLineY),
            end = Offset(widthPx, dangerLineY),
            strokeWidth = dangerStrokeWidth,
            pathEffect = dangerDash
        )

        // Honeycomb Grid Bubbles hanging from ceiling
        grid.cells.values.forEach { gb ->
            val coord = gb.coord ?: return@forEach
            val center = grid.getHexCenter(coord)
            drawGlossyBubbleByColor(
                color = gb.color,
                centerX = center.x,
                centerY = center.y,
                radiusPx = r
            )
        }
    }
}

@Composable
private fun DynamicEffectsCanvas(
    bubbleRadius: Float,
    frameState: State<GameRenderFrame>,
    onAim: (touchX: Float, touchY: Float) -> Unit,
    onReleaseShoot: () -> Unit
) {
    val density = LocalDensity.current
    val theme = LocalGameTheme.current
    val currentOnAim by rememberUpdatedState(onAim)
    val currentOnReleaseShoot by rememberUpdatedState(onReleaseShoot)

    val aimDash = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 14f), 0f) }
    val aimStrokePx = with(density) { 3.5.dp.toPx() }
    val targetStroke = remember(density) { Stroke(width = with(density) { 2.5.dp.toPx() }) }
    val auraStroke = remember(density) { Stroke(width = with(density) { 3.dp.toPx() }) }
    val shockStroke = remember(density) { Stroke(width = with(density) { 4.dp.toPx() }) }
    val sparkStrokePx = with(density) { 2.dp.toPx() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        currentOnAim(down.position.x, down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                currentOnReleaseShoot()
                                break
                            }
                            if (change.pressed) {
                                change.consume()
                                currentOnAim(change.position.x, change.position.y)
                            } else {
                                change.consume()
                                currentOnAim(change.position.x, change.position.y)
                                currentOnReleaseShoot()
                                break
                            }
                        }
                    }
                }
            }
    ) {
        // Read state ONLY inside DrawScope -> zero recomposition during 60fps motion!
        val frame = frameState.value
        val r = bubbleRadius
        val shake = frame.screenShakeIntensity
        val shakeX = if (shake > 0.3f) (Random.nextFloat() - 0.5f) * 2f * shake else 0f
        val shakeY = if (shake > 0.3f) (Random.nextFloat() - 0.5f) * 2f * shake else 0f

        withTransform({
            if (shakeX != 0f || shakeY != 0f) {
                translate(left = shakeX, top = shakeY)
            }
        }) {
            // 1. Dotted Aiming Trajectory originating from cannon center
            val trajectory = frame.aimTrajectory
            if (trajectory.size >= 2) {
                for (i in 0 until trajectory.size - 1) {
                    drawLine(
                        color = theme.aimLineColor.copy(alpha = 0.92f),
                        start = trajectory[i],
                        end = trajectory[i + 1],
                        strokeWidth = aimStrokePx,
                        pathEffect = aimDash
                    )
                }
                drawCircle(
                    color = theme.accentColor,
                    radius = r * 0.45f,
                    center = trajectory.last(),
                    style = targetStroke
                )
            }

            // 2. Active Flying Bubble shot from the cannon
            val activeBubble = frame.activeBubble
            if (activeBubble != null && activeBubble.isActive) {
                drawCircle(
                    color = theme.ballAuraColor.copy(alpha = 0.78f),
                    radius = r * 1.32f,
                    center = Offset(activeBubble.x, activeBubble.y),
                    style = auraStroke
                )
                drawGlossyBubbleByColor(
                    color = activeBubble.color,
                    centerX = activeBubble.x,
                    centerY = activeBubble.y,
                    radiusPx = r
                )
            }

            // 3. Falling Bubbles (Avalanche detached from ceiling)
            val falling = frame.fallingBubbles
            for (i in 0 until falling.size) {
                val fb = falling[i]
                drawGlossyBubbleByColor(
                    color = fb.color,
                    centerX = fb.x,
                    centerY = fb.y,
                    radiusPx = r,
                    alpha = fb.alpha
                )
            }

            // 4. Per-Bubble Explosions (flash + starburst rays + dual rings)
            val explosions = frame.explosions
            for (i in 0 until explosions.size) {
                drawBubbleExplosion(explosions[i])
            }

            // 5. Shockwaves
            val shockwaves = frame.shockwaves
            for (i in 0 until shockwaves.size) {
                val shock = shockwaves[i]
                drawCircle(
                    color = shock.color.copy(alpha = shock.alpha),
                    radius = shock.currentRadius,
                    center = Offset(shock.x, shock.y),
                    style = shockStroke
                )
                val sparkCount = 8
                val angleStep = (2 * PI / sparkCount).toFloat()
                val startR = shock.currentRadius * 0.85f
                val endR = shock.currentRadius * 1.18f
                for (s in 0 until sparkCount) {
                    val angle = s * angleStep
                    val x1 = shock.x + cos(angle) * startR
                    val y1 = shock.y + sin(angle) * startR
                    val x2 = shock.x + cos(angle + 0.2f) * endR
                    val y2 = shock.y + sin(angle + 0.2f) * endR
                    drawLine(
                        color = Color.White.copy(alpha = shock.alpha),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = sparkStrokePx
                    )
                }
            }

            // 6. Particles (stars, confetti shards, glossy droplets)
            val particles = frame.particles
            for (i in 0 until particles.size) {
                val p = particles[i]
                when (p.shape) {
                    ParticleShape.STAR -> {
                        drawStar(
                            centerX = p.x,
                            centerY = p.y,
                            points = 4,
                            outerRadius = p.size * 1.45f,
                            innerRadius = p.size * 0.52f,
                            color = p.color.copy(alpha = p.alpha),
                            rotationDeg = p.rotation
                        )
                    }
                    ParticleShape.SHARD -> {
                        drawShard(
                            centerX = p.x,
                            centerY = p.y,
                            size = p.size,
                            rotationDeg = p.rotation,
                            color = p.color.copy(alpha = p.alpha)
                        )
                    }
                    ParticleShape.CIRCLE -> {
                        drawCircle(
                            color = p.color.copy(alpha = p.alpha),
                            radius = p.size,
                            center = Offset(p.x, p.y)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = p.alpha * 0.7f),
                            radius = p.size * 0.35f,
                            center = Offset(p.x - p.size * 0.25f, p.y - p.size * 0.25f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBannersOverlay(frameState: State<GameRenderFrame>) {
    val banners = frameState.value.floatingBanners
    if (banners.isEmpty()) return

    banners.forEach { banner ->
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (banner.x - 70).toInt().coerceAtLeast(0),
                        y = (banner.y - 30).toInt().coerceAtLeast(0)
                    )
                }
                .alpha(banner.alpha)
                .scale(banner.scale)
        ) {
            Text(
                text = banner.text,
                fontFamily = TitanOneFontFamily,
                fontSize = if (banner.isBigCombo) 24.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF3E2723),
                modifier = Modifier.offset(x = 2.dp, y = 2.dp)
            )
            Text(
                text = banner.text,
                fontFamily = TitanOneFontFamily,
                fontSize = if (banner.isBigCombo) 24.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                color = banner.color
            )
        }
    }
}
