package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import com.example.model.BubbleColor
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GameTheme
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.GameGold
import com.example.ui.theme.GamePurpleRibbon
import com.example.ui.theme.GameWoodBrown
import com.example.ui.theme.GameWoodDark
import com.example.ui.theme.LocalGameTheme
import com.example.ui.theme.SurfaceCream
import com.example.ui.theme.TitanOneFontFamily

/**
 * 3D Jelly Game Button with bevel highlight, bottom shadow, and press bounce.
 */
@Composable
fun JellyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "jelly_button",
    primaryColor: Color = Color(0xFF43A047),
    darkColor: Color = Color(0xFF1B5E20),
    lightColor: Color = Color(0xFFA5D6A7),
    icon: ImageVector? = null,
    minHeight: Dp = 56.dp,
    fontSize: Int = 20
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = tween(100),
        label = "btn_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(6.dp, shape = RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(darkColor)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .testTag(testTag)
            .padding(bottom = 5.dp) // creates 3D depth lip
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(minHeight)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            lightColor,
                            primaryColor,
                            primaryColor
                        )
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(26.dp)
                            .padding(end = 8.dp)
                    )
                }

                Box {
                    // Dark drop shadow text
                    Text(
                        text = text,
                        fontFamily = TitanOneFontFamily,
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0x88000000),
                        modifier = Modifier.offset(y = 2.dp)
                    )
                    // White main text
                    Text(
                        text = text,
                        fontFamily = TitanOneFontFamily,
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Wooden framed card with golden borders and rustic game aesthetic.
 */
@Composable
fun WoodFrameCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable () -> Unit
) {
    val theme = LocalGameTheme.current
    Box(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(theme.frameDarkColor)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.frameColor,
                            theme.frameDarkColor
                        )
                    )
                )
                .border(2.dp, theme.accentColor, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (title != null) {
                    Box(
                        modifier = Modifier
                            .offset(y = (-6).dp)
                            .shadow(4.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFFFE082),
                                        theme.accentColor,
                                        Color(0xFFFF8F00)
                                    )
                                )
                            )
                            .border(1.5.dp, Color.White, RoundedCornerShape(16.dp))
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = title,
                            fontFamily = TitanOneFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = theme.frameDarkColor
                        )
                    }
                }
                content()
            }
        }
    }
}

/**
 * Animated Hen and Chick mascot rendered inside a floating 3D glossy bubble ball.
 */
@Composable
fun MascotWidget(
    isCheering: Boolean = false,
    ballSize: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mascot_idle")
    val floatProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_bob"
    )

    val idleBob = floatProgress * 10f
    val shadowScale = 1f - (floatProgress * 0.16f)

    val cheerScale by animateFloatAsState(
        targetValue = if (isCheering) 1.12f else 1.0f,
        animationSpec = tween(200),
        label = "cheer_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .offset(y = (-idleBob).dp)
                .scale(cheerScale),
            contentAlignment = Alignment.Center
        ) {
            // Outer atmospheric bubble glow
            Box(
                modifier = Modifier
                    .size(ballSize * 1.12f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x6680D8FF),
                                Color(0x33FFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Spherical bubble ball enclosing the chicken mascot
            Box(
                modifier = Modifier
                    .size(ballSize)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hen_mascot),
                    contentDescription = "Farm Hen Mascot",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(ballSize)
                        .scale(1.06f)
                )

                // 3D spherical glass shading, rim light & glossy specular highlights
                Canvas(modifier = Modifier.size(ballSize)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.width / 2f

                    // Inner spherical depth shading around perimeter so it reads as a 3D ball
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0x334FC3F7),
                                Color(0x880277BD)
                            ),
                            center = Offset(cx - r * 0.12f, cy - r * 0.12f),
                            radius = r * 1.04f
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )

                    // Crisp glass edge ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x55B3E5FC),
                                Color(0xCCFFFFFF)
                            ),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r * 0.97f,
                        center = Offset(cx, cy),
                        style = Stroke(width = r * 0.08f)
                    )

                    // Bottom-right curved rim reflection
                    drawArc(
                        color = Color.White.copy(alpha = 0.45f),
                        startAngle = 30f,
                        sweepAngle = 78f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.84f, cy - r * 0.84f),
                        size = Size(r * 1.68f, r * 1.68f),
                        style = Stroke(width = r * 0.08f)
                    )

                    // Top-left glossy specular highlight oval
                    val highlightCenter = Offset(cx - r * 0.36f, cy - r * 0.38f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f),
                                Color.White.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = highlightCenter,
                            radius = r * 0.42f
                        ),
                        topLeft = Offset(highlightCenter.x - r * 0.32f, highlightCenter.y - r * 0.2f),
                        size = Size(r * 0.64f, r * 0.4f)
                    )

                    // Secondary sparkling highlight dot
                    drawCircle(
                        color = Color.White.copy(alpha = 0.88f),
                        radius = r * 0.075f,
                        center = Offset(cx - r * 0.56f, cy - r * 0.14f)
                    )
                }
            }

            if (isCheering) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = GameGold,
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                )
            }
        }

        // Subtle floating ball shadow underneath
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(
                    width = (ballSize.value * 0.64f * shadowScale).dp,
                    height = (ballSize.value * 0.09f).dp
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x55000000),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/**
 * Directional cartoon cannon launcher. The barrel follows the player's aim,
 * while the loaded bubble, wooden carriage and shot counter stay visible.
 */
@Composable
fun WoodWheelPedestal(
    currentBubble: BubbleColor,
    shotsRemaining: Int,
    aimAngle: Float = -90f,
    onPivotMeasured: (pivotInRoot: Offset, muzzleLengthPx: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val bubbleScale = remember { androidx.compose.animation.core.Animatable(1f) }
    val recoilAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    var previousShots by remember { mutableStateOf(shotsRemaining) }

    LaunchedEffect(shotsRemaining, currentBubble) {
        if (shotsRemaining < previousShots) {
            recoilAnim.snapTo(1f)
            recoilAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh
                )
            )
        }
        previousShots = shotsRemaining
    }

    LaunchedEffect(shotsRemaining, currentBubble) {
        bubbleScale.snapTo(0.68f)
        bubbleScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 120.dp, height = 116.dp)
                .onGloballyPositioned { coords ->
                    val rootPos = coords.positionInRoot()
                    val cx = coords.size.width / 2f
                    val cy = coords.size.height * 0.56f
                    onPivotMeasured(Offset(rootPos.x + cx, rootPos.y + cy), 0f)
                }
                .testTag("cannon_barrel")
        ) {
            val cx = size.width / 2f
            val cy = size.height * 0.56f
            val barrelWidth = 38.dp.toPx()
            val barrelLength = 56.dp.toPx()
            val recoilPx = recoilAnim.value * 9.dp.toPx()

            // Gun barrel extending directly out from the gun center (cx, cy)
            rotate(degrees = aimAngle + 90f, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = GameWoodDark,
                    topLeft = Offset(cx - barrelWidth / 2f, cy - barrelLength + recoilPx),
                    size = Size(barrelWidth, barrelLength + 12.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFD180), GameWoodBrown, Color(0xFF6D4C41))
                    ),
                    topLeft = Offset(cx - barrelWidth / 2f + 4.dp.toPx(), cy - barrelLength + 4.dp.toPx() + recoilPx),
                    size = Size(barrelWidth - 8.dp.toPx(), barrelLength),
                    cornerRadius = CornerRadius(11.dp.toPx())
                )
                // Barrel bore shadow running from center chamber to muzzle
                drawRoundRect(
                    color = Color(0x5521120B),
                    topLeft = Offset(cx - 11.dp.toPx(), cy - barrelLength + 6.dp.toPx() + recoilPx),
                    size = Size(22.dp.toPx(), barrelLength - 6.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                // Gold muzzle ring
                drawRoundRect(
                    color = GameGold,
                    topLeft = Offset(cx - barrelWidth / 2f - 2.dp.toPx(), cy - barrelLength - 2.dp.toPx() + recoilPx),
                    size = Size(barrelWidth + 4.dp.toPx(), 13.dp.toPx()),
                    cornerRadius = CornerRadius(7.dp.toPx())
                )
                drawRoundRect(
                    color = GameWoodDark,
                    topLeft = Offset(cx - barrelWidth / 2f + 3.dp.toPx(), cy - barrelLength + 1.dp.toPx() + recoilPx),
                    size = Size(barrelWidth - 6.dp.toPx(), 7.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
                if (recoilAnim.value > 0.08f) {
                    drawCircle(
                        color = Color(0xFFFFF59D).copy(alpha = recoilAnim.value * 0.7f),
                        radius = 16.dp.toPx() * recoilAnim.value,
                        center = Offset(cx, cy - barrelLength + recoilPx)
                    )
                }
            }

            // Wooden & gold turret carriage centered directly at (cx, cy)
            drawCircle(color = GameWoodDark, radius = 31.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = GameGold, radius = 27.dp.toPx(), center = Offset(cx, cy))
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFD7A45B), GameWoodBrown, GameWoodDark)),
                radius = 23.dp.toPx(),
                center = Offset(cx, cy)
            )
            // Recessed firing chamber at the center of the gun
            drawCircle(
                color = Color(0xCC2C1810),
                radius = 17.5.dp.toPx(),
                center = Offset(cx, cy)
            )
            // Side bolts on turret ring
            drawCircle(color = GameGold, radius = 2.5.dp.toPx(), center = Offset(cx - 20.dp.toPx(), cy))
            drawCircle(color = GameGold, radius = 2.5.dp.toPx(), center = Offset(cx + 20.dp.toPx(), cy))

            // Loaded ball seated right in the center of the gun
            drawGlossyBubbleByColor(
                color = currentBubble,
                centerX = cx,
                centerY = cy,
                radiusPx = 14.5.dp.toPx() * bubbleScale.value
            )
        }

        // Shot counter remains separate from the moving barrel.
        Box(
            modifier = Modifier
                .offset(y = (-12).dp)
                .shadow(4.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFE082), GameGold, Color(0xFFFF8F00))
                    )
                )
                .border(2.dp, GameWoodDark, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (shotsRemaining >= 900) "∞" else "$shotsRemaining",
                fontFamily = TitanOneFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = GameWoodDark
            )
        }
    }
}

/**
 * Next bubble preview slot (tappable to swap with current cannon bubble).
 */
@Composable
fun NextBubbleSlot(
    nextBubble: BubbleColor,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalGameTheme.current
    val nextScale = remember { androidx.compose.animation.core.Animatable(1f) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.90f else 1f,
        animationSpec = tween(80),
        label = "next_press_scale"
    )

    LaunchedEffect(nextBubble) {
        nextScale.snapTo(0.68f)
        nextScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .scale(pressScale)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { onClick() }
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            theme.frameColor,
                            theme.frameDarkColor
                        )
                    )
                )
                .border(3.dp, theme.accentColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(40.dp)
                    .scale(nextScale.value)
            ) {
                drawGlossyBubbleByColor(
                    color = nextBubble,
                    centerX = size.width / 2f,
                    centerY = size.height / 2f,
                    radiusPx = size.width / 2f
                )
            }
        }

        // Next Indicator Pill
        Box(
            modifier = Modifier
                .offset(y = (-8).dp)
                .shadow(3.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(theme.frameDarkColor)
                .border(1.5.dp, theme.accentColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Text(
                text = "NEXT",
                fontFamily = TitanOneFontFamily,
                fontSize = 10.sp,
                color = theme.accentColor
            )
        }
    }
}

/**
 * Compact 4-option theme selector strip showing miniature theme scenery previews.
 */
@Composable
fun ThemeSelectorStrip(
    selectedTheme: GameTheme,
    onSelectTheme: (GameTheme) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "theme"
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GameTheme.entries.forEach { theme ->
            val isSelected = theme == selectedTheme
            val bgColor = if (isSelected) selectedTheme.accentColor else Color(0xBB000000)
            val borderColor = if (isSelected) Color.White else Color(0x66FFFFFF)
            val labelColor = if (isSelected) theme.frameDarkColor else Color.White

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .shadow(if (isSelected) 6.dp else 2.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgColor)
                    .border(2.dp, borderColor, RoundedCornerShape(16.dp))
                    .clickable { onSelectTheme(theme) }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("${testTagPrefix}_${theme.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (isSelected) theme.frameDarkColor else Color.White, CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = theme.backgroundRes),
                        contentDescription = "${theme.title} Theme",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = theme.title,
                    fontFamily = FredokaFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = labelColor,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/**
 * Purple stitched cartoon ribbon banner at bottom ("Shoot & Match!")
 * directly reproducing the reference image.
 */
@Composable
fun PurpleStitchedRibbon(
    title: String = "Shoot & Match!",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .shadow(8.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFAB47BC),
                        GamePurpleRibbon,
                        Color(0xFF4A148C)
                    )
                )
            )
            .border(
                width = 2.dp,
                color = Color.White.copy(alpha = 0.6f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box {
                Text(
                    text = title,
                    fontFamily = TitanOneFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF311B92),
                    modifier = Modifier.offset(y = 2.dp)
                )
                Text(
                    text = title,
                    fontFamily = TitanOneFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
