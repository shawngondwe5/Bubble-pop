package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.model.Bubble
import com.example.model.BubbleColor
import com.example.model.BubbleExplosion
import com.example.model.BubbleGrid
import com.example.model.Cannon
import com.example.model.FallingBubble
import com.example.model.FloatingBanner
import com.example.model.GameMode
import com.example.model.GameRenderFrame
import com.example.model.GameScreen
import com.example.model.GameTheme
import com.example.model.HexCoord
import com.example.model.Particle
import com.example.model.ParticleShape
import com.example.model.ShockwaveRing
import com.example.sound.SoundManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class GameUiState(
    val currentScreen: GameScreen = GameScreen.HOME,
    val mode: GameMode = GameMode.CLASSIC,
    val level: Int = 1,
    val score: Int = 0,
    val highScore: Int = 0,
    val grid: BubbleGrid = BubbleGrid(),
    val cannon: Cannon = Cannon(),
    val activeBubble: Bubble? = null,
    val foulCount: Int = 0,
    val aimTrajectory: List<Offset> = emptyList(),
    val dangerLineY: Float = 1400f,
    val fallingBubbles: List<FallingBubble> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val explosions: List<BubbleExplosion> = emptyList(),
    val shockwaves: List<ShockwaveRing> = emptyList(),
    val floatingBanners: List<FloatingBanner> = emptyList(),
    val screenShakeIntensity: Float = 0f,
    val comboStreak: Int = 0,
    val maxComboThisGame: Int = 0,
    val bubblesPoppedThisGame: Int = 0,
    val isNewHighScore: Boolean = false,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val totalBubblesEver: Int = 0,
    val totalGamesEver: Int = 0,
    val maxComboEver: Int = 0,
    val selectedTheme: GameTheme = GameTheme.FARM_MEADOW,
    val timeRemainingSeconds: Int = 0
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application)
    val soundManager = SoundManager(application)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _renderState = MutableStateFlow(GameRenderFrame())
    val renderState: StateFlow<GameRenderFrame> = _renderState.asStateFlow()

    private var cachedGridCenters: List<Offset> = emptyList()
    private var cachedGridRef: BubbleGrid? = null

    private var gameLoopJob: Job? = null
    private var timerJob: Job? = null
    private var nextBubbleId = 1000L
    private var nextFallingId = 1L
    private var nextParticleId = 1L
    private var nextExplosionId = 1L
    private var nextBannerId = 1L
    private var nextShockwaveId = 1L
    private var frameCounter = 0L

    private var hasMeasuredCannon = false
    private var pendingShot = false

    private fun getGridCenters(grid: BubbleGrid): List<Offset> {
        if (cachedGridRef === grid) return cachedGridCenters
        val list = ArrayList<Offset>(grid.cells.size)
        for (gb in grid.cells.values) {
            val coord = gb.coord ?: continue
            list.add(grid.getHexCenter(coord))
        }
        cachedGridRef = grid
        cachedGridCenters = list
        return list
    }

    init {
        loadPreferences()
    }

    private fun loadPreferences() {
        val sound = repository.isSoundEnabled()
        val music = repository.isMusicEnabled()
        val vib = repository.isVibrationEnabled()
        val theme = repository.getSelectedTheme()

        soundManager.isSoundEnabled = sound
        soundManager.isMusicEnabled = music
        soundManager.isVibrationEnabled = vib

        _uiState.update {
            it.copy(
                soundEnabled = sound,
                musicEnabled = music,
                vibrationEnabled = vib,
                totalBubblesEver = repository.getTotalBubblesPopped(),
                totalGamesEver = repository.getTotalGamesPlayed(),
                maxComboEver = repository.getMaxCombo(),
                selectedTheme = theme
            )
        }
        updateHighScoreForMode(_uiState.value.mode)
    }

    fun selectTheme(theme: GameTheme) {
        repository.setSelectedTheme(theme)
        soundManager.playButtonClick()
        _uiState.update { it.copy(selectedTheme = theme) }
    }

    fun selectMode(mode: GameMode) {
        soundManager.playButtonClick()
        _uiState.update { it.copy(mode = mode) }
        updateHighScoreForMode(mode)
    }

    private fun updateHighScoreForMode(mode: GameMode) {
        val modeHighScore = repository.getHighScore(mode)
        _uiState.update { it.copy(highScore = modeHighScore) }
    }

    fun startGame(mode: GameMode = _uiState.value.mode, level: Int = 1) {
        stopAllGameJobs()
        pendingShot = false
        soundManager.playGameStart()
        soundManager.startBackgroundMusic()

        val high = repository.getHighScore(mode)
        val initialShots = mode.initialShots

        val currentGrid = _uiState.value.grid
        val initialGrid = BubbleGrid.generateLevel(
            level = level,
            bubbleRadius = currentGrid.bubbleRadius,
            arenaWidth = currentGrid.arenaWidth,
            arenaHeight = currentGrid.arenaHeight
        )
        val currentColor = getRandomColorFromGrid(initialGrid)
        val nextColor = getRandomColorFromGrid(initialGrid)

        val currentCannon = _uiState.value.cannon
        val fallbackPos = if (hasMeasuredCannon) {
            currentCannon.position
        } else {
            Offset(initialGrid.arenaWidth / 2f, initialGrid.arenaHeight - initialGrid.bubbleRadius * 2.2f)
        }
        val fallbackMuzzle = if (hasMeasuredCannon) {
            currentCannon.muzzleLength
        } else {
            0f
        }

        val initialCannon = Cannon(
            position = fallbackPos,
            muzzleLength = fallbackMuzzle,
            aimAngleDegrees = -90f,
            currentBubble = currentColor,
            nextBubble = nextColor,
            shotsRemaining = initialShots,
            isShooting = false
        )

        _uiState.update {
            it.copy(
                currentScreen = GameScreen.PLAYING,
                mode = mode,
                level = level,
                score = 0,
                highScore = high,
                grid = initialGrid,
                cannon = initialCannon,
                activeBubble = null,
                foulCount = 0,
                aimTrajectory = emptyList(),
                dangerLineY = computeDangerLineY(initialCannon.position.y, initialGrid.bubbleRadius),
                fallingBubbles = emptyList(),
                particles = emptyList(),
                explosions = emptyList(),
                shockwaves = emptyList(),
                floatingBanners = emptyList(),
                screenShakeIntensity = 0f,
                comboStreak = 0,
                maxComboThisGame = 0,
                bubblesPoppedThisGame = 0,
                isNewHighScore = false,
                timeRemainingSeconds = mode.timeLimitSeconds
            )
        }
        _renderState.value = GameRenderFrame(frameTick = ++frameCounter)

        startGameLoop()
        if (mode.timeLimitSeconds > 0) {
            startModeTimer()
        }
    }

    fun updateArenaGeometry(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        _uiState.update { state ->
            val updatedGrid = state.grid.withGeometry(width, height)
            val updatedCannon = if (!hasMeasuredCannon) {
                state.cannon.copy(
                    position = Offset(width / 2f, height - updatedGrid.bubbleRadius * 2.2f),
                    muzzleLength = 0f
                )
            } else {
                state.cannon
            }
            state.copy(
                grid = updatedGrid,
                cannon = updatedCannon,
                dangerLineY = computeDangerLineY(updatedCannon.position.y, updatedGrid.bubbleRadius)
            )
        }
    }

    fun updateCannonGeometry(pivot: Offset, muzzleLength: Float) {
        if (pivot.x <= 0f || pivot.y <= 0f) return
        hasMeasuredCannon = true
        _uiState.update { state ->
            val updatedCannon = state.cannon.copy(
                position = pivot,
                muzzleLength = muzzleLength
            )
            state.copy(
                cannon = updatedCannon,
                dangerLineY = computeDangerLineY(pivot.y, state.grid.bubbleRadius)
            )
        }
    }

    private fun computeDangerLineY(cannonPivotY: Float, bubbleRadius: Float): Float {
        return cannonPivotY - bubbleRadius * 3.0f
    }

    private fun getRandomColorFromGrid(grid: BubbleGrid): BubbleColor {
        val remainingColors = grid.remainingColors()
        return if (remainingColors.isNotEmpty()) {
            remainingColors.random()
        } else {
            BubbleColor.BLUE
        }
    }

    fun getHexCenter(coord: HexCoord): Offset = _uiState.value.grid.getHexCenter(coord)

    fun onAim(touchX: Float, touchY: Float) {
        val state = _uiState.value
        if (state.currentScreen != GameScreen.PLAYING) return

        val cannon = state.cannon
        val dx = touchX - cannon.position.x
        val dy = touchY - cannon.position.y

        val rawAngleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()
        val clampedAngleDeg = if (dy >= -12f) {
            if (dx < 0f) -165f else -15f
        } else {
            rawAngleDeg.coerceIn(-165f, -15f)
        }
        val angleRad = (clampedAngleDeg * PI / 180.0).toFloat()

        val muzzleStart = cannon.muzzlePosition(clampedAngleDeg)
        val trajectory = calculateTrajectory(muzzleStart, angleRad, state.grid)

        _renderState.update {
            it.copy(
                aimTrajectory = trajectory,
                frameTick = ++frameCounter
            )
        }
        _uiState.update {
            it.copy(
                cannon = it.cannon.copy(aimAngleDegrees = clampedAngleDeg),
                aimTrajectory = trajectory
            )
        }
    }

    private fun calculateTrajectory(
        start: Offset,
        angleRad: Float,
        grid: BubbleGrid
    ): List<Offset> {
        val points = ArrayList<Offset>(6)
        points.add(start)

        var curX = start.x
        var curY = start.y
        var dirX = cos(angleRad)
        var dirY = sin(angleRad)
        val r = grid.bubbleRadius
        val step = (r * 0.22f).coerceAtLeast(10f)
        val ceilingY = grid.ceilingY()
        val leftWallX = r
        val rightWallX = (grid.arenaWidth - r).coerceAtLeast(leftWallX + 1f)
        val hitThreshold = r * 1.85f
        val hitThresholdSq = hitThreshold * hitThreshold
        val centers = getGridCenters(grid)
        var bounces = 0
        var iterations = 0

        while (curY > ceilingY && bounces <= 3 && iterations < 650) {
            iterations++
            val prevX = curX
            val prevY = curY
            curX += dirX * step
            curY += dirY * step

            // Exact angled reflection off left wall
            if (curX < leftWallX) {
                val denom = curX - prevX
                val t = if (denom != 0f) ((leftWallX - prevX) / denom).coerceIn(0f, 1f) else 1f
                val hitY = prevY + (curY - prevY) * t
                points.add(Offset(leftWallX, hitY))
                curX = leftWallX + (leftWallX - curX)
                dirX = -dirX
                bounces++
            }
            // Exact angled reflection off right wall
            else if (curX > rightWallX) {
                val denom = curX - prevX
                val t = if (denom != 0f) ((rightWallX - prevX) / denom).coerceIn(0f, 1f) else 1f
                val hitY = prevY + (curY - prevY) * t
                points.add(Offset(rightWallX, hitY))
                curX = rightWallX - (curX - rightWallX)
                dirX = -dirX
                bounces++
            }

            // Squared-distance collision check against precomputed centers (zero sqrt)
            var hitGrid = false
            for (i in 0 until centers.size) {
                val c = centers[i]
                val dx = curX - c.x
                val dy = curY - c.y
                if (dx * dx + dy * dy <= hitThresholdSq) {
                    hitGrid = true
                    break
                }
            }

            if (hitGrid || curY <= ceilingY) {
                points.add(Offset(curX.coerceIn(leftWallX, rightWallX), curY.coerceAtLeast(ceilingY)))
                break
            }
        }

        if (points.size == 1) {
            points.add(Offset(curX.coerceIn(leftWallX, rightWallX), curY.coerceAtLeast(ceilingY)))
        }
        return points
    }

    fun onReleaseShoot() {
        val state = _uiState.value
        if (state.currentScreen != GameScreen.PLAYING) return

        // If a bubble is currently mid-flight, buffer one shot for snappy rapid play
        if (_renderState.value.activeBubble?.isActive == true) {
            pendingShot = true
            return
        }

        fireFromCannon()
    }

    fun swapBubbles() {
        val state = _uiState.value
        if (state.currentScreen != GameScreen.PLAYING) return
        soundManager.playButtonClick()
        val cannon = state.cannon
        if (cannon.currentBubble == cannon.nextBubble) return
        _uiState.update {
            it.copy(
                cannon = it.cannon.copy(
                    currentBubble = cannon.nextBubble,
                    nextBubble = cannon.currentBubble
                )
            )
        }
    }

    private fun fireFromCannon() {
        val state = _uiState.value
        val cannon = state.cannon
        val hasInfiniteShots = state.mode != GameMode.CLASSIC
        if (!hasInfiniteShots && cannon.shotsRemaining <= 0) return

        val angleDeg = cannon.aimAngleDegrees
        val angleRad = (angleDeg * PI / 180.0).toFloat()
        val baseSpeed = if (state.mode == GameMode.TIME_ATTACK) {
            state.grid.bubbleRadius * 2.25f
        } else {
            state.grid.bubbleRadius * 1.85f
        }
        val speed = baseSpeed.coerceAtLeast(52f)
        val muzzleStart = cannon.muzzlePosition(angleDeg)

        val shotBubble = Bubble(
            id = nextBubbleId++,
            color = cannon.currentBubble,
            x = muzzleStart.x,
            y = muzzleStart.y,
            vx = cos(angleRad) * speed,
            vy = sin(angleRad) * speed,
            isActive = true
        )

        soundManager.playBubblePop(1)

        val newShots = if (hasInfiniteShots) {
            cannon.shotsRemaining
        } else {
            (cannon.shotsRemaining - 1).coerceAtLeast(0)
        }
        val nextLoaded = cannon.nextBubble
        val upcoming = getRandomColorFromGrid(state.grid)

        _renderState.update {
            it.copy(
                activeBubble = shotBubble.copy(),
                aimTrajectory = emptyList(),
                frameTick = ++frameCounter
            )
        }
        _uiState.update {
            it.copy(
                activeBubble = shotBubble,
                cannon = it.cannon.copy(
                    shotsRemaining = newShots,
                    currentBubble = nextLoaded,
                    nextBubble = upcoming,
                    isShooting = true
                ),
                aimTrajectory = emptyList()
            )
        }
    }

    private fun startModeTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && _uiState.value.currentScreen == GameScreen.PLAYING) {
                delay(1000L)
                if (_uiState.value.currentScreen != GameScreen.PLAYING) break
                val nextSeconds = (_uiState.value.timeRemainingSeconds - 1).coerceAtLeast(0)
                _uiState.update { it.copy(timeRemainingSeconds = nextSeconds) }
                if (nextSeconds <= 0) {
                    gameOver()
                    break
                }
            }
        }
    }

    private fun startGameLoop() {
        gameLoopJob = viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            while (isActive && _uiState.value.currentScreen == GameScreen.PLAYING) {
                val animating = updatePhysicsLoopTick(lastTime)
                lastTime = System.currentTimeMillis()
                delay(if (animating) 16L else 40L)
            }
        }
    }

    private fun updatePhysicsLoopTick(lastTime: Long): Boolean {
        val now = System.currentTimeMillis()
        val elapsed = (now - lastTime).coerceIn(8L, 32L)
        return updatePhysics(elapsed / 16f)
    }

    internal fun stepPhysicsForTest(dt: Float = 1f): Boolean = updatePhysics(dt)

    private fun updatePhysics(dt: Float): Boolean {
        val state = _uiState.value
        val frame = _renderState.value

        val shot = frame.activeBubble
        val hasMotion = (shot != null && shot.isActive) ||
            frame.fallingBubbles.isNotEmpty() ||
            frame.particles.isNotEmpty() ||
            frame.explosions.isNotEmpty() ||
            frame.shockwaves.isNotEmpty() ||
            frame.floatingBanners.isNotEmpty() ||
            frame.screenShakeIntensity > 0f

        if (!hasMotion) return false

        val grid = state.grid
        val r = grid.bubbleRadius
        var wallBounceParticles: MutableList<Particle>? = null
        var wallBounceShockwaves: MutableList<ShockwaveRing>? = null

        // 1. Update Active Flying Bubble with high substepping and zero-sqrt collision check
        var nextShot: Bubble? = shot
        if (shot != null && shot.isActive) {
            val substeps = 10
            var stepVx = (shot.vx * dt) / substeps
            val stepVy = (shot.vy * dt) / substeps
            val ceilingY = grid.ceilingY()
            val leftWallX = r
            val rightWallX = (grid.arenaWidth - r).coerceAtLeast(leftWallX + 1f)
            val hitThreshold = r * 1.85f
            val hitThresholdSq = hitThreshold * hitThreshold
            val centers = getGridCenters(grid)

            var curX = shot.x
            var curY = shot.y
            var curVx = shot.vx
            val curVy = shot.vy
            var collided = false
            var hitBubble: Bubble? = null

            for (step in 0 until substeps) {
                curX += stepVx
                curY += stepVy

                // Left / Right wall angled reflection (flip both curVx and stepVx!)
                if (curX < leftWallX) {
                    curX = leftWallX + (leftWallX - curX)
                    curVx = -curVx
                    stepVx = -stepVx
                    val sparks = wallBounceParticles ?: mutableListOf<Particle>().also { wallBounceParticles = it }
                    val rings = wallBounceShockwaves ?: mutableListOf<ShockwaveRing>().also { wallBounceShockwaves = it }
                    rings.add(
                        ShockwaveRing(
                            id = nextShockwaveId++,
                            x = leftWallX,
                            y = curY,
                            currentRadius = r * 0.25f,
                            maxRadius = r * 1.35f,
                            color = shot.color.lightColor
                        )
                    )
                    for (s in 0 until 4) {
                        val a = (-1.1f + s * 0.7f)
                        sparks.add(
                            Particle(
                                id = nextParticleId++,
                                x = leftWallX,
                                y = curY,
                                vx = cos(a) * 5.5f,
                                vy = sin(a) * 5.5f,
                                color = if (s % 2 == 0) Color.White else shot.color.lightColor,
                                size = Random.nextFloat() * 4f + 2.5f,
                                shape = ParticleShape.CIRCLE,
                                drag = 0.92f,
                                gravity = 0.15f
                            )
                        )
                    }
                } else if (curX > rightWallX) {
                    curX = rightWallX - (curX - rightWallX)
                    curVx = -curVx
                    stepVx = -stepVx
                    val sparks = wallBounceParticles ?: mutableListOf<Particle>().also { wallBounceParticles = it }
                    val rings = wallBounceShockwaves ?: mutableListOf<ShockwaveRing>().also { wallBounceShockwaves = it }
                    rings.add(
                        ShockwaveRing(
                            id = nextShockwaveId++,
                            x = rightWallX,
                            y = curY,
                            currentRadius = r * 0.25f,
                            maxRadius = r * 1.35f,
                            color = shot.color.lightColor
                        )
                    )
                    for (s in 0 until 4) {
                        val a = (Math.PI.toFloat() - 1.1f + s * 0.7f)
                        sparks.add(
                            Particle(
                                id = nextParticleId++,
                                x = rightWallX,
                                y = curY,
                                vx = cos(a) * 5.5f,
                                vy = sin(a) * 5.5f,
                                color = if (s % 2 == 0) Color.White else shot.color.lightColor,
                                size = Random.nextFloat() * 4f + 2.5f,
                                shape = ParticleShape.CIRCLE,
                                drag = 0.92f,
                                gravity = 0.15f
                            )
                        )
                    }
                }

                // Ceiling collision
                if (curY <= ceilingY) {
                    curY = ceilingY
                    collided = true
                    break
                }

                // Grid bubble collision (fast squared-distance check)
                var hitCenterIndex = -1
                for (i in 0 until centers.size) {
                    val c = centers[i]
                    val dx = curX - c.x
                    val dy = curY - c.y
                    if (dx * dx + dy * dy <= hitThresholdSq) {
                        hitCenterIndex = i
                        break
                    }
                }
                if (hitCenterIndex >= 0) {
                    collided = true
                    val hitCenter = centers[hitCenterIndex]
                    hitBubble = grid.cells.values.firstOrNull { gb ->
                        val coord = gb.coord ?: return@firstOrNull false
                        grid.getHexCenter(coord) == hitCenter
                    }
                    break
                }
            }

            if (collided) {
                attachBubbleToGrid(curX, curY, shot.color, hitBubble)
                return true
            } else {
                nextShot = shot.copy(x = curX, y = curY, vx = curVx, vy = curVy)
            }
        }

        // 2. Update Falling Bubbles
        val updatedFalling = if (frame.fallingBubbles.isEmpty()) {
            emptyList()
        } else {
            frame.fallingBubbles.mapNotNull { fb ->
                fb.x += fb.vx * dt
                fb.y += fb.vy * dt
                fb.vy += 1.25f * dt
                fb.rotation += 5f * dt
                fb.alpha -= 0.022f * dt
                if (fb.y > grid.arenaHeight || fb.alpha <= 0.05f) null else fb
            }
        }

        // 3. Update Particles (with velocity drag, spin, and gravity)
        val updatedParticles = if (frame.particles.isEmpty()) {
            emptyList()
        } else {
            val dragPow94 = Math.pow(0.94, dt.toDouble()).toFloat()
            frame.particles.mapNotNull { p ->
                val dragFactor = if (p.drag == 0.94f) dragPow94 else Math.pow(p.drag.toDouble(), dt.toDouble()).toFloat()
                p.vx *= dragFactor
                p.vy = p.vy * dragFactor + p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.rotation += p.vr * dt
                p.alpha -= 0.032f * dt
                if (p.alpha <= 0.04f) null else p
            }
        }

        // 4. Update Bubble Explosions
        val updatedExplosions = if (frame.explosions.isEmpty()) {
            emptyList()
        } else {
            frame.explosions.mapNotNull { exp ->
                val nextProgress = exp.progress + 0.075f * dt
                if (nextProgress >= 1f) null else exp.copy(progress = nextProgress)
            }
        }

        // 5. Update Shockwaves
        val updatedShockwaves = if (frame.shockwaves.isEmpty()) {
            emptyList()
        } else {
            frame.shockwaves.mapNotNull { s ->
                s.currentRadius += (s.maxRadius - s.currentRadius) * (0.28f * dt).coerceAtMost(0.65f)
                s.alpha -= 0.06f * dt
                if (s.alpha <= 0.04f || s.currentRadius >= s.maxRadius * 0.96f) null else s
            }
        }

        // 6. Update Floating Banners
        val updatedBanners = if (frame.floatingBanners.isEmpty()) {
            emptyList()
        } else {
            frame.floatingBanners.mapNotNull { b ->
                b.y -= 2.6f * dt
                b.alpha -= 0.028f * dt
                b.scale = (b.scale + 0.02f * dt).coerceAtMost(1.35f)
                if (b.alpha <= 0.05f) null else b
            }
        }

        // 7. Decay micro screen-shake smoothly
        val nextShake = if (frame.screenShakeIntensity <= 0f) {
            0f
        } else {
            (frame.screenShakeIntensity * Math.pow(0.75, dt.toDouble()).toFloat())
                .let { if (it < 0.3f) 0f else it }
        }

        val finalParticles = if (wallBounceParticles != null) {
            updatedParticles + wallBounceParticles!!
        } else {
            updatedParticles
        }
        val finalShockwaves = if (wallBounceShockwaves != null) {
            updatedShockwaves + wallBounceShockwaves!!
        } else {
            updatedShockwaves
        }

        _renderState.value = GameRenderFrame(
            activeBubble = nextShot,
            aimTrajectory = frame.aimTrajectory,
            fallingBubbles = updatedFalling,
            particles = finalParticles,
            explosions = updatedExplosions,
            shockwaves = finalShockwaves,
            floatingBanners = updatedBanners,
            screenShakeIntensity = nextShake,
            frameTick = ++frameCounter
        )

        return (nextShot != null && nextShot.isActive) ||
            updatedFalling.isNotEmpty() ||
            finalParticles.isNotEmpty() ||
            updatedExplosions.isNotEmpty() ||
            finalShockwaves.isNotEmpty() ||
            updatedBanners.isNotEmpty() ||
            nextShake > 0f
    }

    private fun attachBubbleToGrid(
        projX: Float,
        projY: Float,
        color: BubbleColor,
        hitBubble: Bubble?
    ) {
        val state = _uiState.value
        var updatedGrid = state.grid
        val placedCoord = updatedGrid.findClosestEmptySlot(projX, projY, hitBubble)
        updatedGrid = updatedGrid.placeBubble(
            coord = placedCoord,
            bubble = Bubble(
                id = nextBubbleId++,
                color = color,
                coord = placedCoord
            )
        )

        // 1. Find Connected Matching Cluster (BFS)
        val matchCluster = updatedGrid.findMatchingCluster(placedCoord, color)

        var newScore = state.score
        var newCombo = state.comboStreak
        var newFoulCount = state.foulCount
        var newPopped = state.bubblesPoppedThisGame

        val newParticles = mutableListOf<Particle>()
        val newExplosions = mutableListOf<BubbleExplosion>()
        val newShockwaves = mutableListOf<ShockwaveRing>()
        val newBanners = mutableListOf<FloatingBanner>()
        val newFalling = mutableListOf<FallingBubble>()
        var shakeImpulse = state.screenShakeIntensity

        if (matchCluster.size >= 3) {
            newCombo++
            soundManager.playBubblePop(newCombo)

            val pointsEarned = matchCluster.size * color.points * newCombo * state.mode.scoreMultiplier
            newScore += pointsEarned
            newPopped += matchCluster.size
            newFoulCount = 0

            val hitCenter = updatedGrid.getHexCenter(placedCoord)
            val r = updatedGrid.bubbleRadius
            val blastScale = 1f + ((matchCluster.size - 3).coerceAtMost(5) * 0.12f)
            shakeImpulse = maxOf(
                shakeImpulse,
                (matchCluster.size * 2.5f + newCombo * 1.8f).coerceAtMost(15f)
            )

            // Primary + Secondary Shockwave Rings at impact center
            newShockwaves.add(
                ShockwaveRing(
                    id = nextShockwaveId++,
                    x = hitCenter.x,
                    y = hitCenter.y,
                    currentRadius = r * 0.35f,
                    maxRadius = r * 3.1f * blastScale,
                    color = color.lightColor
                )
            )
            newShockwaves.add(
                ShockwaveRing(
                    id = nextShockwaveId++,
                    x = hitCenter.x,
                    y = hitCenter.y,
                    currentRadius = r * 0.2f,
                    maxRadius = r * 2.1f * blastScale,
                    color = Color.White
                )
            )
            if (matchCluster.size >= 5 || newCombo >= 2) {
                newShockwaves.add(
                    ShockwaveRing(
                        id = nextShockwaveId++,
                        x = hitCenter.x,
                        y = hitCenter.y,
                        currentRadius = r * 0.5f,
                        maxRadius = r * 4.0f,
                        color = Color(0xFFFFD54F)
                    )
                )
            }

            newBanners.add(
                FloatingBanner(
                    id = nextBannerId++,
                    text = "+$pointsEarned",
                    x = hitCenter.x,
                    y = hitCenter.y - 30f,
                    color = Color(0xFFFFD600),
                    scale = 1.2f
                )
            )

            if (newCombo >= 2) {
                newBanners.add(
                    FloatingBanner(
                        id = nextBannerId++,
                        text = if (newCombo >= 4) "PERFECT!" else "COMBO x$newCombo!",
                        x = hitCenter.x,
                        y = hitCenter.y - 65f,
                        color = Color(0xFFFF4081),
                        scale = 1.35f,
                        isBigCombo = true
                    )
                )
            }

            // Full starburst explosion + multi-shape confetti/shards at every popped bubble
            for (c in matchCluster) {
                val center = updatedGrid.getHexCenter(c)
                newExplosions.add(
                    BubbleExplosion(
                        id = nextExplosionId++,
                        x = center.x,
                        y = center.y,
                        baseColor = color.baseColor,
                        lightColor = color.lightColor,
                        maxRadius = r * 1.95f * blastScale,
                        rayCount = if (matchCluster.size >= 5) 10 else 8,
                        rotationOffset = Random.nextFloat() * 0.8f
                    )
                )

                for (p in 0 until 14) {
                    val angle = (p * (2f * Math.PI.toFloat() / 14f)) + (Random.nextFloat() - 0.5f) * 0.35f
                    val spd = Random.nextFloat() * 11f + 4.5f
                    val shape = when (p % 3) {
                        0 -> ParticleShape.STAR
                        1 -> ParticleShape.SHARD
                        else -> ParticleShape.CIRCLE
                    }
                    val pColor = when {
                        p % 5 == 0 -> Color.White
                        p % 4 == 0 && (newCombo >= 2 || matchCluster.size >= 4) -> Color(0xFFFFD54F)
                        p % 2 == 0 -> color.lightColor
                        else -> color.baseColor
                    }
                    newParticles.add(
                        Particle(
                            id = nextParticleId++,
                            x = center.x,
                            y = center.y,
                            vx = cos(angle) * spd,
                            vy = sin(angle) * spd - 1.2f,
                            color = pColor,
                            size = Random.nextFloat() * 7.5f + 4.5f,
                            isStar = shape == ParticleShape.STAR,
                            shape = shape,
                            rotation = Random.nextFloat() * 360f,
                            vr = (Random.nextFloat() - 0.5f) * 22f,
                            drag = 0.94f,
                            gravity = 0.32f
                        )
                    )
                }
            }
            updatedGrid = updatedGrid.removeCoords(matchCluster)

            // 2. Find Disconnected / Floating Bubbles (Avalanche Drop)
            val disconnected = updatedGrid.findDisconnectedBubbles()
            if (disconnected.isNotEmpty()) {
                val avalancheBonus = disconnected.size * 50 * state.mode.scoreMultiplier
                newScore += avalancheBonus
                newPopped += disconnected.size
                shakeImpulse = maxOf(shakeImpulse, (disconnected.size * 1.5f).coerceAtMost(14f))

                newBanners.add(
                    FloatingBanner(
                        id = nextBannerId++,
                        text = "AVALANCHE +$avalancheBonus!",
                        x = updatedGrid.arenaWidth / 2f,
                        y = updatedGrid.arenaHeight / 2.5f,
                        color = Color(0xFF00E676),
                        scale = 1.3f,
                        isBigCombo = true
                    )
                )

                for (discCoord in disconnected) {
                    val discBubble = updatedGrid.cells[discCoord]
                    if (discBubble != null) {
                        val center = updatedGrid.getHexCenter(discCoord)
                        newExplosions.add(
                            BubbleExplosion(
                                id = nextExplosionId++,
                                x = center.x,
                                y = center.y,
                                baseColor = discBubble.color.baseColor,
                                lightColor = discBubble.color.lightColor,
                                maxRadius = r * 1.55f,
                                rayCount = 6,
                                rotationOffset = Random.nextFloat() * 0.8f
                            )
                        )
                        for (sp in 0 until 6) {
                            val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                            val spd = Random.nextFloat() * 7f + 3f
                            newParticles.add(
                                Particle(
                                    id = nextParticleId++,
                                    x = center.x,
                                    y = center.y,
                                    vx = cos(angle) * spd,
                                    vy = sin(angle) * spd,
                                    color = if (sp % 2 == 0) discBubble.color.lightColor else Color.White,
                                    size = Random.nextFloat() * 6f + 3.5f,
                                    isStar = true,
                                    shape = ParticleShape.STAR,
                                    rotation = Random.nextFloat() * 360f,
                                    vr = (Random.nextFloat() - 0.5f) * 18f,
                                    drag = 0.94f,
                                    gravity = 0.25f
                                )
                            )
                        }
                        newFalling.add(
                            FallingBubble(
                                id = nextFallingId++,
                                x = center.x,
                                y = center.y,
                                vx = (Random.nextFloat() - 0.5f) * 7f,
                                vy = -Random.nextFloat() * 4.5f,
                                color = discBubble.color
                            )
                        )
                    }
                }
                updatedGrid = updatedGrid.removeCoords(disconnected)
            }
        } else {
            // Foul shot: No match — subtle impact puff + ceiling countdown
            val attachCenter = updatedGrid.getHexCenter(placedCoord)
            for (p in 0 until 4) {
                val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                val spd = Random.nextFloat() * 4f + 2f
                newParticles.add(
                    Particle(
                        id = nextParticleId++,
                        x = attachCenter.x,
                        y = attachCenter.y,
                        vx = cos(angle) * spd,
                        vy = sin(angle) * spd,
                        color = color.lightColor,
                        size = Random.nextFloat() * 4f + 2.5f,
                        shape = ParticleShape.CIRCLE,
                        drag = 0.90f,
                        gravity = 0.18f
                    )
                )
            }

            newCombo = 0
            newFoulCount++
            if (newFoulCount >= state.mode.foulLimit) {
                updatedGrid = updatedGrid.dropCeiling()
                newFoulCount = 0
                newBanners.add(
                    FloatingBanner(
                        id = nextBannerId++,
                        text = "CEILING DROP!",
                        x = updatedGrid.arenaWidth / 2f,
                        y = updatedGrid.arenaHeight / 3f,
                        color = Color(0xFFFF3D00),
                        scale = 1.25f,
                        isBigCombo = true
                    )
                )
            }
        }

        // Refresh cannon colors if the remaining grid no longer contains the loaded color
        val validColors = updatedGrid.remainingColors()
        var updatedCannon = state.cannon.copy(isShooting = false)
        if (validColors.isNotEmpty()) {
            if (!validColors.contains(updatedCannon.currentBubble)) {
                updatedCannon = updatedCannon.copy(currentBubble = validColors.random())
            }
            if (!validColors.contains(updatedCannon.nextBubble)) {
                updatedCannon = updatedCannon.copy(nextBubble = validColors.random())
            }
        }

        val isNewHigh = newScore > state.highScore
        if (isNewHigh && !state.isNewHighScore) {
            soundManager.playHighScoreChime()
        }

        val maxCombo = maxOf(state.maxComboThisGame, newCombo)
        val isLevelCleared = updatedGrid.isEmpty()
        val reachedDangerLine = updatedGrid.hasReachedDangerLine(state.dangerLineY)
        val isOutOfShots = state.mode == GameMode.CLASSIC &&
            updatedCannon.shotsRemaining <= 0 &&
            !isLevelCleared
        val isGameOver = (reachedDangerLine || isOutOfShots) && !isLevelCleared

        val frame = _renderState.value
        _renderState.value = frame.copy(
            activeBubble = null,
            particles = frame.particles + newParticles,
            explosions = frame.explosions + newExplosions,
            shockwaves = frame.shockwaves + newShockwaves,
            floatingBanners = frame.floatingBanners + newBanners,
            fallingBubbles = frame.fallingBubbles + newFalling,
            screenShakeIntensity = shakeImpulse,
            frameTick = ++frameCounter
        )

        _uiState.update {
            it.copy(
                grid = updatedGrid,
                cannon = updatedCannon,
                activeBubble = null,
                score = newScore,
                highScore = if (isNewHigh) newScore else it.highScore,
                foulCount = newFoulCount,
                comboStreak = newCombo,
                maxComboThisGame = maxCombo,
                bubblesPoppedThisGame = newPopped,
                isNewHighScore = isNewHigh
            )
        }

        if (isLevelCleared) {
            pendingShot = false
            handleLevelComplete()
        } else if (isGameOver) {
            pendingShot = false
            gameOver()
        } else if (pendingShot) {
            pendingShot = false
            fireFromCannon()
        }
    }

    private fun handleLevelComplete() {
        stopAllGameJobs()
        soundManager.stopBackgroundMusic()
        soundManager.playHighScoreChime()

        val finalScore = _uiState.value.score
        val mode = _uiState.value.mode
        val popped = _uiState.value.bubblesPoppedThisGame
        val maxCombo = _uiState.value.maxComboThisGame

        repository.saveHighScore(mode, finalScore)
        repository.addBubblesPopped(popped)
        repository.incrementGamesPlayed()
        repository.recordMaxCombo(maxCombo)

        _uiState.update {
            it.copy(
                currentScreen = GameScreen.LEVEL_COMPLETED,
                totalBubblesEver = repository.getTotalBubblesPopped(),
                totalGamesEver = repository.getTotalGamesPlayed(),
                maxComboEver = repository.getMaxCombo()
            )
        }
    }

    fun nextLevel() {
        soundManager.playButtonClick()
        val nextLvl = _uiState.value.level + 1
        startGame(_uiState.value.mode, nextLvl)
    }

    fun gameOver() {
        stopAllGameJobs()
        pendingShot = false
        soundManager.stopBackgroundMusic()
        soundManager.playGameOver()

        val finalScore = _uiState.value.score
        val mode = _uiState.value.mode
        val popped = _uiState.value.bubblesPoppedThisGame
        val maxCombo = _uiState.value.maxComboThisGame

        repository.saveHighScore(mode, finalScore)
        repository.addBubblesPopped(popped)
        repository.incrementGamesPlayed()
        repository.recordMaxCombo(maxCombo)

        _renderState.update {
            it.copy(
                activeBubble = null,
                aimTrajectory = emptyList(),
                screenShakeIntensity = 0f,
                frameTick = ++frameCounter
            )
        }
        _uiState.update {
            it.copy(
                currentScreen = GameScreen.GAME_OVER,
                totalBubblesEver = repository.getTotalBubblesPopped(),
                totalGamesEver = repository.getTotalGamesPlayed(),
                maxComboEver = repository.getMaxCombo()
            )
        }
    }

    fun pauseGame() {
        if (_uiState.value.currentScreen != GameScreen.PLAYING) return
        stopAllGameJobs()
        pendingShot = false
        soundManager.playButtonClick()
        soundManager.stopBackgroundMusic()
        _renderState.update {
            it.copy(
                aimTrajectory = emptyList(),
                screenShakeIntensity = 0f,
                frameTick = ++frameCounter
            )
        }
        _uiState.update { it.copy(currentScreen = GameScreen.PAUSED) }
    }

    fun resumeGame() {
        if (_uiState.value.currentScreen != GameScreen.PAUSED) return
        soundManager.playButtonClick()
        soundManager.startBackgroundMusic()
        _uiState.update { it.copy(currentScreen = GameScreen.PLAYING) }
        startGameLoop()
        if (_uiState.value.mode.timeLimitSeconds > 0 && _uiState.value.timeRemainingSeconds > 0) {
            startModeTimer()
        }
    }

    fun restartGame() {
        soundManager.playButtonClick()
        startGame(_uiState.value.mode, _uiState.value.level)
    }

    fun openHowToPlay() {
        soundManager.playButtonClick()
        _uiState.update { it.copy(currentScreen = GameScreen.HOW_TO_PLAY) }
    }

    fun openSettings() {
        soundManager.playButtonClick()
        _uiState.update { it.copy(currentScreen = GameScreen.SETTINGS) }
    }

    fun openStats() {
        soundManager.playButtonClick()
        _uiState.update {
            it.copy(
                currentScreen = GameScreen.STATS,
                totalBubblesEver = repository.getTotalBubblesPopped(),
                totalGamesEver = repository.getTotalGamesPlayed(),
                maxComboEver = repository.getMaxCombo()
            )
        }
    }

    fun exitToHome() {
        stopAllGameJobs()
        pendingShot = false
        soundManager.playButtonClick()
        soundManager.stopBackgroundMusic()
        updateHighScoreForMode(_uiState.value.mode)
        _renderState.value = GameRenderFrame(frameTick = ++frameCounter)
        _uiState.update { it.copy(currentScreen = GameScreen.HOME) }
    }

    fun toggleSound() {
        val newVal = !_uiState.value.soundEnabled
        repository.setSoundEnabled(newVal)
        soundManager.isSoundEnabled = newVal
        _uiState.update { it.copy(soundEnabled = newVal) }
        if (newVal) soundManager.playButtonClick()
    }

    fun toggleMusic() {
        val newVal = !_uiState.value.musicEnabled
        repository.setMusicEnabled(newVal)
        soundManager.isMusicEnabled = newVal
        _uiState.update { it.copy(musicEnabled = newVal) }
        if (newVal && _uiState.value.currentScreen == GameScreen.PLAYING) {
            soundManager.startBackgroundMusic()
        } else {
            soundManager.stopBackgroundMusic()
        }
    }

    fun toggleVibration() {
        val newVal = !_uiState.value.vibrationEnabled
        repository.setVibrationEnabled(newVal)
        soundManager.isVibrationEnabled = newVal
        _uiState.update { it.copy(vibrationEnabled = newVal) }
        if (newVal) soundManager.playButtonClick()
    }

    fun resetStats() {
        repository.resetStatistics()
        soundManager.playButtonClick()
        _uiState.update {
            it.copy(
                highScore = 0,
                totalBubblesEver = 0,
                totalGamesEver = 0,
                maxComboEver = 0
            )
        }
    }

    private fun stopAllGameJobs() {
        gameLoopJob?.cancel()
        gameLoopJob = null
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopAllGameJobs()
        soundManager.stopBackgroundMusic()
    }
}
