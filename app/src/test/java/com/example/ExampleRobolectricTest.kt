package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.data.PreferencesRepository
import com.example.model.Bubble
import com.example.model.BubbleColor
import com.example.model.BubbleGrid
import com.example.model.Cannon
import com.example.model.GameMode
import com.example.model.GameScreen
import com.example.model.GameTheme
import com.example.model.HexCoord
import com.example.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `appName should be Bubble Pop`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Bubble Pop", appName)
    }

    @Test
    fun `preferences repository handles high scores and settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)

        repo.resetStatistics()
        assertEquals(0, repo.getHighScore(GameMode.CLASSIC))
        assertEquals(0, repo.getHighScore(GameMode.TIME_ATTACK))
        assertEquals(0, repo.getHighScore(GameMode.ENDLESS))

        repo.saveHighScore(GameMode.CLASSIC, 350)
        assertEquals(350, repo.getHighScore(GameMode.CLASSIC))
        assertEquals(0, repo.getHighScore(GameMode.TIME_ATTACK))

        repo.saveHighScore(GameMode.CLASSIC, 200) // Lower score shouldn't overwrite
        assertEquals(350, repo.getHighScore(GameMode.CLASSIC))

        repo.saveHighScore(GameMode.CLASSIC, 500) // Higher score should overwrite
        assertEquals(500, repo.getHighScore(GameMode.CLASSIC))

        repo.saveHighScore(GameMode.TIME_ATTACK, 800)
        repo.saveHighScore(GameMode.ENDLESS, 620)
        assertEquals(800, repo.getHighScore(GameMode.TIME_ATTACK))
        assertEquals(620, repo.getHighScore(GameMode.ENDLESS))

        repo.setSoundEnabled(false)
        assertFalse(repo.isSoundEnabled())
        repo.setSoundEnabled(true)
        assertTrue(repo.isSoundEnabled())

        assertEquals(GameTheme.FARM_MEADOW, repo.getSelectedTheme())
        repo.setSelectedTheme(GameTheme.STARRY_NIGHT)
        assertEquals(GameTheme.STARRY_NIGHT, repo.getSelectedTheme())
        repo.setSelectedTheme(GameTheme.FARM_MEADOW)
    }

    @Test
    fun `bubble grid honeycomb layout, matching cluster, and avalanche drop`() {
        var grid = BubbleGrid(
            colsEven = 8,
            colsOdd = 7,
            bubbleRadius = 50f,
            arenaWidth = 800f,
            arenaHeight = 1600f
        )

        // Verify staggered honeycomb geometry
        assertEquals(8, grid.maxColsForRow(0))
        assertEquals(7, grid.maxColsForRow(1))
        val evenCenter = grid.getHexCenter(HexCoord(0, 0))
        val oddCenter = grid.getHexCenter(HexCoord(1, 0))
        assertEquals(evenCenter.x + 50f, oddCenter.x, 0.01f)
        assertTrue(oddCenter.y > evenCenter.y)

        // Anchor 3 matching red bubbles at ceiling + 1 blue bubble hanging only below them
        grid = grid
            .placeBubble(HexCoord(0, 2), Bubble(id = 1, color = BubbleColor.RED))
            .placeBubble(HexCoord(0, 3), Bubble(id = 2, color = BubbleColor.RED))
            .placeBubble(HexCoord(1, 2), Bubble(id = 3, color = BubbleColor.RED))
            .placeBubble(HexCoord(2, 2), Bubble(id = 4, color = BubbleColor.BLUE))

        val cluster = grid.findMatchingCluster(HexCoord(1, 2), BubbleColor.RED)
        assertEquals(setOf(HexCoord(0, 2), HexCoord(0, 3), HexCoord(1, 2)), cluster)

        // Removing the red cluster should detach HexCoord(2, 2) from ceiling row 0
        grid = grid.removeCoords(cluster)
        val disconnected = grid.findDisconnectedBubbles()
        assertEquals(setOf(HexCoord(2, 2)), disconnected)
    }

    @Test
    fun `cannon model muzzle position and game modes`() {
        val cannon = Cannon(
            position = Offset(540f, 1700f),
            muzzleLength = 100f,
            aimAngleDegrees = -90f,
            currentBubble = BubbleColor.BLUE,
            nextBubble = BubbleColor.YELLOW,
            shotsRemaining = 70
        )

        val muzzle = cannon.muzzlePosition()
        assertEquals(540f, muzzle.x, 0.5f)
        assertEquals(1600f, muzzle.y, 0.5f)

        assertEquals(
            listOf(GameMode.CLASSIC, GameMode.TIME_ATTACK, GameMode.ENDLESS),
            GameMode.entries
        )
        assertEquals(70, GameMode.CLASSIC.initialShots)
        assertEquals(60, GameMode.TIME_ATTACK.timeLimitSeconds)
        assertEquals(2, GameMode.TIME_ATTACK.scoreMultiplier)
        assertEquals(3, GameMode.ENDLESS.foulLimit)

        val explosion = com.example.model.BubbleExplosion(
            id = 1L,
            x = 200f,
            y = 300f,
            baseColor = BubbleColor.RED.baseColor,
            lightColor = BubbleColor.RED.lightColor,
            maxRadius = 90f,
            rayCount = 8
        )
        assertEquals(0f, explosion.progress, 0.001f)
        assertEquals(8, explosion.rayCount)
    }

    @Test
    fun `bubble shooter viewModel flow and mechanics test`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        assertEquals(GameScreen.HOME, viewModel.uiState.value.currentScreen)
        assertEquals(GameMode.CLASSIC, viewModel.uiState.value.mode)
        assertEquals(4, GameTheme.entries.size)

        // Test switching theme
        viewModel.selectTheme(GameTheme.OCEAN_COVE)
        assertEquals(GameTheme.OCEAN_COVE, viewModel.uiState.value.selectedTheme)

        // Start Classic Game
        viewModel.startGame(GameMode.CLASSIC, level = 1)
        assertEquals(GameScreen.PLAYING, viewModel.uiState.value.currentScreen)
        assertEquals(1, viewModel.uiState.value.level)
        assertEquals(70, viewModel.uiState.value.cannon.shotsRemaining)
        assertFalse(viewModel.uiState.value.grid.isEmpty())

        val initialCurrent = viewModel.uiState.value.cannon.currentBubble
        val initialNext = viewModel.uiState.value.cannon.nextBubble

        // Test swapping current and next bubbles
        viewModel.swapBubbles()
        assertEquals(initialNext, viewModel.uiState.value.cannon.currentBubble)
        assertEquals(initialCurrent, viewModel.uiState.value.cannon.nextBubble)
        // Swap back before shooting
        viewModel.swapBubbles()
        assertEquals(initialCurrent, viewModel.uiState.value.cannon.currentBubble)
        assertEquals(initialNext, viewModel.uiState.value.cannon.nextBubble)

        // Test arena + cannon geometry, aiming, and center-of-gun shooting
        viewModel.updateArenaGeometry(1080f, 1920f)
        val pivot = Offset(540f, 1720f)
        viewModel.updateCannonGeometry(pivot, 0f)

        viewModel.onAim(540f, 400f)
        val aimTrajectory = viewModel.uiState.value.aimTrajectory
        assertTrue(aimTrajectory.size >= 2)

        val expectedCenter = viewModel.uiState.value.cannon.muzzlePosition()
        assertEquals(pivot.x, expectedCenter.x, 1f)
        assertEquals(pivot.y, expectedCenter.y, 1f)
        assertEquals(expectedCenter.x, aimTrajectory.first().x, 1f)
        assertEquals(expectedCenter.y, aimTrajectory.first().y, 1f)

        viewModel.onReleaseShoot()
        val shot = viewModel.uiState.value.activeBubble
        assertNotNull(shot)
        assertTrue(shot!!.isActive)
        assertEquals(pivot.x, shot.x, 1f)
        assertEquals(pivot.y, shot.y, 1f)
        assertEquals(69, viewModel.uiState.value.cannon.shotsRemaining)
        assertEquals(initialNext, viewModel.uiState.value.cannon.currentBubble)
        assertTrue(hypot(shot.vx, shot.vy) >= 52f)

        // Pause Game
        viewModel.pauseGame()
        assertEquals(GameScreen.PAUSED, viewModel.uiState.value.currentScreen)

        // Resume Game
        viewModel.resumeGame()
        assertEquals(GameScreen.PLAYING, viewModel.uiState.value.currentScreen)

        // Exit to Home
        viewModel.exitToHome()
        assertEquals(GameScreen.HOME, viewModel.uiState.value.currentScreen)

        // Select and start Time Attack mode (60s countdown, unlimited balls)
        viewModel.selectMode(GameMode.TIME_ATTACK)
        assertEquals(GameMode.TIME_ATTACK, viewModel.uiState.value.mode)
        viewModel.startGame()
        assertEquals(GameScreen.PLAYING, viewModel.uiState.value.currentScreen)
        assertEquals(60, viewModel.uiState.value.timeRemainingSeconds)
        assertEquals(999, viewModel.uiState.value.cannon.shotsRemaining)
        viewModel.onAim(540f, 400f)
        viewModel.onReleaseShoot()
        assertEquals(999, viewModel.uiState.value.cannon.shotsRemaining)

        // Exit and switch to Endless mode (3 foul limit)
        viewModel.exitToHome()
        viewModel.selectMode(GameMode.ENDLESS)
        viewModel.startGame()
        assertEquals(GameMode.ENDLESS, viewModel.uiState.value.mode)
        assertEquals(0, viewModel.uiState.value.timeRemainingSeconds)
        assertEquals(999, viewModel.uiState.value.cannon.shotsRemaining)

        // Verify angled side-wall bounce preserves specular reflection angle
        viewModel.updateArenaGeometry(1080f, 1920f)
        viewModel.updateCannonGeometry(Offset(540f, 1720f), 0f)
        viewModel.onAim(40f, 1430f) // Shallow left bank shot toward left wall
        val angledTrajectory = viewModel.uiState.value.aimTrajectory
        assertTrue("Trajectory should bounce off the left wall", angledTrajectory.size >= 3)
        assertEquals(viewModel.uiState.value.grid.bubbleRadius, angledTrajectory[1].x, 1f)
        assertTrue("Reflected segment should angle back to the right", angledTrajectory[2].x > angledTrajectory[1].x)

        viewModel.onReleaseShoot()
        val initialShot = viewModel.renderState.value.activeBubble!!
        assertTrue(initialShot.vx < 0f)
        assertTrue(initialShot.vy < 0f)
        repeat(8) {
            viewModel.stepPhysicsForTest(1f)
        }
        val bouncedShot = viewModel.renderState.value.activeBubble
        if (bouncedShot != null && bouncedShot.isActive) {
            assertTrue("Ball should rebound to the right (vx > 0)", bouncedShot.vx > 0f)
            assertTrue("Ball should keep traveling upward (vy < 0)", bouncedShot.vy < 0f)
            assertEquals(-initialShot.vx, bouncedShot.vx, 0.5f)
            assertEquals(initialShot.vy, bouncedShot.vy, 0.5f)
            assertTrue("Ball should move away from the left wall", bouncedShot.x > viewModel.uiState.value.grid.bubbleRadius)
        }
        viewModel.exitToHome()
    }
}
