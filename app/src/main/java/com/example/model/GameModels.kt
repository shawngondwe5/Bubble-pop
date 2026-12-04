package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class GameMode(
    val title: String,
    val subtitle: String,
    val initialShots: Int,
    val foulLimit: Int,
    val scoreMultiplier: Int,
    val timeLimitSeconds: Int,
    val description: String
) {
    CLASSIC(
        title = "Classic",
        subtitle = "70 Balls",
        initialShots = 70,
        foulLimit = 4,
        scoreMultiplier = 1,
        timeLimitSeconds = 0,
        description = "Match 3+ bubbles to clear the board within 70 shots!"
    ),
    TIME_ATTACK(
        title = "Time Attack",
        subtitle = "60s • 2x Pts",
        initialShots = 999,
        foulLimit = 4,
        scoreMultiplier = 2,
        timeLimitSeconds = 60,
        description = "Fast 60-second blitz with unlimited balls, faster shots, and 2x points!"
    ),
    ENDLESS(
        title = "Endless",
        subtitle = "Survival",
        initialShots = 999,
        foulLimit = 3,
        scoreMultiplier = 1,
        timeLimitSeconds = 0,
        description = "Unlimited balls! Survive ceiling drops every 3 non-matching shots!"
    )
}

enum class GameTheme(
    val title: String,
    @DrawableRes val backgroundRes: Int,
    val primaryColor: Color,
    val primaryDarkColor: Color,
    val primaryLightColor: Color,
    val accentColor: Color,
    val frameColor: Color,
    val frameDarkColor: Color,
    val titleHighlightColor: Color,
    val titleShadowColor: Color,
    val aimLineColor: Color,
    val ballAuraColor: Color,
    val overlayTopColor: Color,
    val overlayBottomColor: Color
) {
    FARM_MEADOW(
        title = "Meadow",
        backgroundRes = R.drawable.img_farm_landscape,
        primaryColor = Color(0xFF43A047),
        primaryDarkColor = Color(0xFF1B5E20),
        primaryLightColor = Color(0xFFA5D6A7),
        accentColor = Color(0xFFFFCA28),
        frameColor = Color(0xFF6D4C41),
        frameDarkColor = Color(0xFF3E2723),
        titleHighlightColor = Color(0xFFFFEB3B),
        titleShadowColor = Color(0xFF1B5E20),
        aimLineColor = Color.White,
        ballAuraColor = Color(0xFF80D8FF),
        overlayTopColor = Color(0x33000000),
        overlayBottomColor = Color(0x44000000)
    ),
    SUNSET_ORCHARD(
        title = "Sunset",
        backgroundRes = R.drawable.img_theme_sunset,
        primaryColor = Color(0xFFF4511E),
        primaryDarkColor = Color(0xFFBF360C),
        primaryLightColor = Color(0xFFFFAB91),
        accentColor = Color(0xFFFFD54F),
        frameColor = Color(0xFF7B3F28),
        frameDarkColor = Color(0xFF4A1F12),
        titleHighlightColor = Color(0xFFFFF176),
        titleShadowColor = Color(0xFFBF360C),
        aimLineColor = Color(0xFFFFF8E1),
        ballAuraColor = Color(0xFFFFAB40),
        overlayTopColor = Color(0x284A1400),
        overlayBottomColor = Color(0x483E1200)
    ),
    STARRY_NIGHT(
        title = "Starry",
        backgroundRes = R.drawable.img_theme_night,
        primaryColor = Color(0xFF26A69A),
        primaryDarkColor = Color(0xFF004D40),
        primaryLightColor = Color(0xFF80CBC4),
        accentColor = Color(0xFFFFD54F),
        frameColor = Color(0xFF283593),
        frameDarkColor = Color(0xFF1A237E),
        titleHighlightColor = Color(0xFF80DEEA),
        titleShadowColor = Color(0xFF0D1B4C),
        aimLineColor = Color(0xFFE0F7FA),
        ballAuraColor = Color(0xFF64FFDA),
        overlayTopColor = Color(0x22000824),
        overlayBottomColor = Color(0x44000824)
    ),
    OCEAN_COVE(
        title = "Ocean",
        backgroundRes = R.drawable.img_theme_ocean,
        primaryColor = Color(0xFF00ACC1),
        primaryDarkColor = Color(0xFF006064),
        primaryLightColor = Color(0xFF80DEEA),
        accentColor = Color(0xFFFFCA28),
        frameColor = Color(0xFF0277BD),
        frameDarkColor = Color(0xFF01579B),
        titleHighlightColor = Color(0xFFFFF59D),
        titleShadowColor = Color(0xFF004D61),
        aimLineColor = Color.White,
        ballAuraColor = Color(0xFF40C4FF),
        overlayTopColor = Color(0x24003344),
        overlayBottomColor = Color(0x44002838)
    )
}

enum class GameScreen {
    HOME,
    PLAYING,
    PAUSED,
    GAME_OVER,
    LEVEL_COMPLETED,
    SETTINGS,
    STATS,
    HOW_TO_PLAY
}

enum class BubbleColor(
    val points: Int,
    val baseColor: Color,
    val darkColor: Color,
    val lightColor: Color,
    val fruitName: String
) {
    BLUE(
        points = 10,
        baseColor = Color(0xFF2979FF),
        darkColor = Color(0xFF1565C0),
        lightColor = Color(0xFF82B1FF),
        fruitName = "Blueberry"
    ),
    GREEN(
        points = 15,
        baseColor = Color(0xFF00E676),
        darkColor = Color(0xFF2E7D32),
        lightColor = Color(0xFFB9F6CA),
        fruitName = "Lime"
    ),
    YELLOW(
        points = 20,
        baseColor = Color(0xFFFFD600),
        darkColor = Color(0xFFFF8F00),
        lightColor = Color(0xFFFFFF8D),
        fruitName = "Lemon"
    ),
    RED(
        points = 25,
        baseColor = Color(0xFFFF3D00),
        darkColor = Color(0xFFC62828),
        lightColor = Color(0xFFFF8A80),
        fruitName = "Tomato"
    ),
    PURPLE(
        points = 30,
        baseColor = Color(0xFFAB47BC),
        darkColor = Color(0xFF6A1B9A),
        lightColor = Color(0xFFE1BEE7),
        fruitName = "Grape"
    ),
    GOLDEN_STAR(
        points = 50,
        baseColor = Color(0xFFFFC107),
        darkColor = Color(0xFFFF6F00),
        lightColor = Color(0xFFFFF9C4),
        fruitName = "Star"
    )
}

/**
 * Offset coordinate for a staggered honeycomb bubble grid.
 * Even rows have 8 columns; odd rows are shifted right by one radius and have 7 columns.
 */
data class HexCoord(val row: Int, val col: Int) {
    fun getNeighbors(): List<HexCoord> {
        val neighbors = mutableListOf<HexCoord>()
        // Left & right on the same row
        neighbors.add(HexCoord(row, col - 1))
        neighbors.add(HexCoord(row, col + 1))

        if (row % 2 == 0) {
            // Even row
            neighbors.add(HexCoord(row - 1, col - 1))
            neighbors.add(HexCoord(row - 1, col))
            neighbors.add(HexCoord(row + 1, col - 1))
            neighbors.add(HexCoord(row + 1, col))
        } else {
            // Odd row
            neighbors.add(HexCoord(row - 1, col))
            neighbors.add(HexCoord(row - 1, col + 1))
            neighbors.add(HexCoord(row + 1, col))
            neighbors.add(HexCoord(row + 1, col + 1))
        }
        return neighbors
    }
}

/**
 * Core Bubble data model used both on the honeycomb grid and as an active fired projectile.
 */
data class Bubble(
    val id: Long = 0L,
    val color: BubbleColor = BubbleColor.BLUE,
    val coord: HexCoord? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var isActive: Boolean = false,
    var isPopping: Boolean = false,
    var popProgress: Float = 0f
)

/**
 * Cannon launcher data model holding position, aim angle, loaded/next bubbles, and shot count.
 */
@Immutable
data class Cannon(
    val position: Offset = Offset.Zero,
    val muzzleLength: Float = 0f,
    val aimAngleDegrees: Float = -90f,
    val currentBubble: BubbleColor = BubbleColor.BLUE,
    val nextBubble: BubbleColor = BubbleColor.RED,
    val shotsRemaining: Int = 70,
    val isShooting: Boolean = false
) {
    fun muzzlePosition(angleDeg: Float = aimAngleDegrees): Offset {
        val rad = (angleDeg * PI / 180.0).toFloat()
        return Offset(
            x = position.x + cos(rad) * muzzleLength,
            y = position.y + sin(rad) * muzzleLength
        )
    }
}

data class FallingBubble(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: BubbleColor,
    var alpha: Float = 1f,
    var rotation: Float = 0f
)

enum class ParticleShape {
    CIRCLE,
    STAR,
    SHARD
}

data class Particle(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    val size: Float,
    var alpha: Float = 1f,
    val isStar: Boolean = false,
    val shape: ParticleShape = if (isStar) ParticleShape.STAR else ParticleShape.CIRCLE,
    var rotation: Float = 0f,
    val vr: Float = 0f,
    val drag: Float = 0.96f,
    val gravity: Float = 0.35f
)

data class BubbleExplosion(
    val id: Long,
    val x: Float,
    val y: Float,
    val baseColor: Color,
    val lightColor: Color,
    val maxRadius: Float,
    var progress: Float = 0f,
    val rayCount: Int = 8,
    val rotationOffset: Float = 0f
)

data class ShockwaveRing(
    val id: Long,
    val x: Float,
    val y: Float,
    var currentRadius: Float,
    val maxRadius: Float,
    val color: Color,
    var alpha: Float = 1f
)

data class FloatingBanner(
    val id: Long,
    val text: String,
    var x: Float,
    var y: Float,
    val color: Color,
    var alpha: Float = 1f,
    var scale: Float = 1f,
    val isBigCombo: Boolean = false
)

@Immutable
data class GameRenderFrame(
    val activeBubble: Bubble? = null,
    val aimTrajectory: List<Offset> = emptyList(),
    val fallingBubbles: List<FallingBubble> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val explosions: List<BubbleExplosion> = emptyList(),
    val shockwaves: List<ShockwaveRing> = emptyList(),
    val floatingBanners: List<FloatingBanner> = emptyList(),
    val screenShakeIntensity: Float = 0f,
    val frameTick: Long = 0L
)
