package com.example.myapplication

import com.example.myapplication.game.ControlScheme
import com.example.myapplication.game.Direction
import com.example.myapplication.game.GRID_COLS
import com.example.myapplication.game.GRID_ROWS
import com.example.myapplication.game.GameMode
import com.example.myapplication.game.GamePreferences
import com.example.myapplication.game.GameState
import com.example.myapplication.game.HapticFeedback
import com.example.myapplication.game.SKINS
import com.example.myapplication.game.SnakeEngine
import com.example.myapplication.game.SoundFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeGamePreferences : GamePreferences {
    private val highScores = mutableMapOf<GameMode, Int>()
    private var bestCombo = 1
    private var gamesPlayed = 0
    private var totalFood = 0
    private var skinId = SKINS.first().id
    private var mode = GameMode.ARCADE
    private var controlScheme = ControlScheme.SWIPE
    private var sound = true
    private var haptic = true

    override fun getHighScore(mode: GameMode): Int = highScores[mode] ?: 0
    override fun saveHighScore(mode: GameMode, score: Int) { highScores[mode] = score }
    override fun getBestCombo(): Int = bestCombo
    override fun saveBestCombo(combo: Int) { if (combo > bestCombo) bestCombo = combo }
    override fun getGamesPlayed(): Int = gamesPlayed
    override fun incrementGamesPlayed(): Int = ++gamesPlayed
    override fun getTotalFoodEaten(): Int = totalFood
    override fun addFoodEaten(delta: Int): Int { totalFood += delta; return totalFood }
    override fun getSelectedSkinId(): String = skinId
    override fun saveSelectedSkinId(skinId: String) { this.skinId = skinId }
    override fun getSelectedMode(): GameMode = mode
    override fun saveSelectedMode(mode: GameMode) { this.mode = mode }
    override fun getControlScheme(): ControlScheme = controlScheme
    override fun saveControlScheme(scheme: ControlScheme) { controlScheme = scheme }
    override fun isSoundEnabled(): Boolean = sound
    override fun setSoundEnabled(enabled: Boolean) { sound = enabled }
    override fun isHapticEnabled(): Boolean = haptic
    override fun setHapticEnabled(enabled: Boolean) { haptic = enabled }
}

private class FakeSoundFeedback : SoundFeedback {
    override fun playTurn() = Unit
    override fun playCountdownTick(step: Int) = Unit
    override fun playFoodPop(comboStep: Int) = Unit
    override fun playPowerUp() = Unit
    override fun playPortalWarp() = Unit
    override fun playShieldBreak() = Unit
    override fun playGameOver() = Unit
}

private class FakeHapticFeedback : HapticFeedback {
    override fun vibrateTurn() = Unit
    override fun vibrateFood() = Unit
    override fun vibratePowerUp() = Unit
    override fun vibratePortal() = Unit
    override fun vibrateShieldBreak() = Unit
    override fun vibrateGameOver() = Unit
}

class SnakeEngineTest {

    @Test
    fun directionOppositeCheckIsSymmetric() {
        assertTrue(Direction.UP.isOpposite(Direction.DOWN))
        assertTrue(Direction.LEFT.isOpposite(Direction.RIGHT))
        assertFalse(Direction.UP.isOpposite(Direction.LEFT))
    }

    @Test
    fun startEntersCountdownAndFirstTurnSkipsStraightToPlaying() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.startOrResume()
        assertEquals(GameState.COUNTDOWN, engine.gameState)
        assertEquals(1, engine.gamesPlayed)

        // Swiping/tapping a direction during countdown skips immediately into PLAYING
        engine.queueDirection(Direction.LEFT)
        assertEquals(GameState.PLAYING, engine.gameState)
    }

    @Test
    fun countdownFinishesNaturallyIntoPlaying() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.startOrResume()
        assertEquals(GameState.COUNTDOWN, engine.gameState)

        // Advance > 1.05s in <=50ms frames
        repeat(25) { engine.updateFrame(45_000_000L) }
        assertEquals(GameState.PLAYING, engine.gameState)
    }

    @Test
    fun backPressPausesPlayingAndReturnsToIdleFromPause() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        assertFalse(engine.handleBackPress())

        engine.startOrResume(immediate = true)
        assertEquals(GameState.PLAYING, engine.gameState)
        assertTrue(engine.handleBackPress())
        assertEquals(GameState.PAUSED, engine.gameState)
        assertTrue(engine.handleBackPress())
        assertEquals(GameState.IDLE, engine.gameState)
    }

    @Test
    fun turnBufferAcceptsRapidUTurnAndRejects180Flip() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.startOrResume(immediate = true)
        assertEquals(Direction.UP, engine.direction)

        engine.queueDirection(Direction.DOWN)
        engine.queueDirection(Direction.LEFT)
        engine.queueDirection(Direction.DOWN)

        repeat(4) { engine.updateFrame(40_000_000L) }
        assertEquals(Direction.LEFT, engine.direction)

        repeat(4) { engine.updateFrame(40_000_000L) }
        assertEquals(Direction.DOWN, engine.direction)
    }

    @Test
    fun subFrameInterpolationAdvancesBetweenZeroAndOne() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.selectMode(GameMode.ZEN)
        engine.startOrResume(immediate = true)

        val initialHead = engine.snake.first()
        engine.updateFrame(40_000_000L)
        assertTrue(engine.tickProgress > 0f && engine.tickProgress < 1f)
        assertEquals(initialHead, engine.snake.first())
    }

    @Test
    fun zenModeWrapsAroundWallsInsteadOfGameOver() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.selectMode(GameMode.ZEN)
        engine.startOrResume(immediate = true)

        repeat(80) {
            engine.updateFrame(45_000_000L)
        }

        assertEquals(GameState.PLAYING, engine.gameState)
        assertTrue(engine.snake.first().x in 0 until GRID_COLS)
        assertTrue(engine.snake.first().y in 0 until GRID_ROWS)
    }

    @Test
    fun arcadeModeHitsWallAndTriggersGameOver() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.selectMode(GameMode.ARCADE)
        engine.startOrResume(immediate = true)

        repeat(80) {
            if (engine.gameState == GameState.PLAYING) {
                engine.updateFrame(45_000_000L)
            }
        }

        assertEquals(GameState.GAME_OVER, engine.gameState)
    }

    @Test
    fun foodAlwaysSpawnsInsideGridAndOffSnake() {
        val engine = SnakeEngine(FakeGamePreferences(), FakeSoundFeedback(), FakeHapticFeedback())
        engine.startOrResume(immediate = true)
        val food = engine.food
        assertTrue(food.x in 0 until GRID_COLS)
        assertTrue(food.y in 0 until GRID_ROWS)
        assertNotEquals(engine.snake.first(), food)
    }
}
