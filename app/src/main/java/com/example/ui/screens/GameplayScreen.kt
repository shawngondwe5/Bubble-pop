package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BubbleGrid
import com.example.model.Cannon
import com.example.model.GameMode
import com.example.model.GameRenderFrame
import com.example.ui.components.GameCanvas
import com.example.ui.components.GameHUD
import com.example.ui.components.NextBubbleSlot
import com.example.ui.components.WoodWheelPedestal
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LocalGameTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Composable
fun GameplayScreen(
    level: Int,
    score: Int,
    highScore: Int,
    foulCount: Int,
    mode: GameMode,
    combo: Int,
    grid: BubbleGrid,
    cannon: Cannon,
    dangerLineY: Float,
    renderStateFlow: StateFlow<GameRenderFrame> = remember { MutableStateFlow(GameRenderFrame()) },
    onAim: (touchX: Float, touchY: Float) -> Unit,
    onReleaseShoot: () -> Unit,
    onGeometryChanged: (width: Float, height: Float) -> Unit,
    onCannonGeometryChanged: (pivotInCanvas: Offset, muzzleLengthPx: Float) -> Unit,
    onPauseClick: () -> Unit,
    onSwapBubbles: () -> Unit = {},
    timeRemainingSeconds: Int = 0,
    modifier: Modifier = Modifier
) {
    BackHandler { onPauseClick() }

    val theme = LocalGameTheme.current
    var canvasOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var cannonPivotInRoot by remember { mutableStateOf(Offset.Zero) }
    var cannonMuzzleLen by remember { mutableStateOf(0f) }

    androidx.compose.runtime.LaunchedEffect(cannonPivotInRoot, canvasOriginInRoot, cannonMuzzleLen) {
        if (cannonPivotInRoot != Offset.Zero) {
            onCannonGeometryChanged(cannonPivotInRoot - canvasOriginInRoot, cannonMuzzleLen)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("gameplay_screen")
    ) {
        // 1. Active Theme Scenery Background
        Image(
            painter = painterResource(id = theme.backgroundRes),
            contentDescription = "${theme.title} Background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Gradient overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.overlayTopColor,
                            Color.Transparent,
                            theme.overlayBottomColor
                        )
                    )
                )
        )

        // 2. Bottom Cannon Launcher (behind canvas so launched balls visibly exit from the center of the gun)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            WoodWheelPedestal(
                currentBubble = cannon.currentBubble,
                shotsRemaining = cannon.shotsRemaining,
                aimAngle = cannon.aimAngleDegrees,
                onPivotMeasured = { pivotInRoot, muzzleLen ->
                    cannonPivotInRoot = pivotInRoot
                    cannonMuzzleLen = muzzleLen
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .testTag("cannon_launcher")
            )
        }

        // 3. Main Bubble Shooter Canvas (draws aiming line, grid, fired ball, and explosions smoothly)
        GameCanvas(
            grid = grid,
            dangerLineY = dangerLineY,
            renderStateFlow = renderStateFlow,
            onAim = onAim,
            onReleaseShoot = onReleaseShoot,
            onGeometryChanged = onGeometryChanged,
            onCanvasOriginMeasured = { canvasOriginInRoot = it },
            modifier = Modifier.fillMaxSize()
        )

        // 3b. Tappable Next Bubble Slot (layered above canvas so pressing the next ball swaps colours)
        NextBubbleSlot(
            nextBubble = cannon.nextBubble,
            onClick = onSwapBubbles,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 24.dp, bottom = 10.dp)
                .testTag("next_bubble_preview")
        )

        // 4. Top HUD and Initial Aim Helper Hint
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameHUD(
                level = level,
                score = score,
                highScore = highScore,
                shotsRemaining = cannon.shotsRemaining,
                foulCount = foulCount,
                mode = mode,
                combo = combo,
                onPauseClick = onPauseClick,
                timeRemainingSeconds = timeRemainingSeconds
            )

            if (score == 0 && cannon.shotsRemaining >= 68) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .background(
                            Color(0xCC000000),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "🎯 Drag to aim • Release to shoot!",
                        fontFamily = FredokaFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
