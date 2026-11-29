package com.example.myapplication.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import java.util.ArrayDeque
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class SnakeEngine(
    private val storage: GamePreferences,
    private val audio: SoundFeedback,
    private val haptics: HapticFeedback,
) {
    // Persistent settings & scores
    var gameMode by mutableStateOf(storage.getSelectedMode())
        private set
    var selectedSkin by mutableStateOf(
        SKINS.firstOrNull { it.id == storage.getSelectedSkinId() } ?: SKINS.first()
    )
        private set
    var controlScheme by mutableStateOf(storage.getControlScheme())
        private set
    var soundEnabled by mutableStateOf(storage.isSoundEnabled())
        private set
    var hapticEnabled by mutableStateOf(storage.isHapticEnabled())
        private set

    // HUD / UI State
    var gameState by mutableStateOf(GameState.IDLE)
        private set
    var score by mutableIntStateOf(0)
        private set
    var highScore by mutableIntStateOf(storage.getHighScore(gameMode))
        private set
    var bestComboAllTime by mutableIntStateOf(storage.getBestCombo())
        private set
    var gamesPlayed by mutableIntStateOf(storage.getGamesPlayed())
        private set
    var totalFoodEaten by mutableIntStateOf(storage.getTotalFoodEaten())
        private set
    var isNewHighScore by mutableStateOf(false)
        private set
    var foodEaten by mutableIntStateOf(0)
        private set
    var comboCount by mutableIntStateOf(1)
        private set
    var maxComboThisRun by mutableIntStateOf(1)
        private set
    var hasShield by mutableStateOf(false)
        private set
    var activeEffectType by mutableStateOf<PowerUpType?>(null)
        private set
    var isBoosting by mutableStateOf(false)
        private set
    var countdownStep by mutableIntStateOf(3)
        private set
    var countdownFraction by mutableFloatStateOf(1f)
        private set

    // Frame-synced render trigger (read ONLY inside Canvas draw scope to avoid recomposition)
    var frameCounter by mutableLongStateOf(0L)
        private set

    // Internal simulation & 60/120fps interpolation state (read in Canvas)
    var snake: List<IntOffset> = initialSnake()
        private set
    var prevSnake: List<IntOffset> = snake
        private set
    var direction: Direction = Direction.UP
        private set
    private var lastTickDirection: Direction = Direction.UP
    private val inputQueue = ArrayDeque<Direction>()

    var food: IntOffset = IntOffset(8, 5)
        private set
    var spawnedPowerUp: SpawnedPowerUp? = null
        private set
    var portals: PortalPair? = null
        private set
    var hazards: List<IntOffset> = emptyList()
        private set

    var tickProgress: Float = 1f
        private set
    var elapsedSec: Float = 0f
        private set
    var comboTimerSec: Float = 0f
        private set
    val comboWindowSec: Float = 4.2f
    var activeEffectRemainingSec: Float = 0f
        private set
    var activeEffectMaxSec: Float = 1f
        private set
    var invulnTimerSec: Float = 0f
        private set
    var screenShake: Float = 0f
        private set
    var eatPulse: Float = 0f
        private set

    private var accumulatorMs: Float = 0f
    private var boostTrailTimer: Float = 0f
    private var countdownRemainingSec: Float = 0f
    private val countdownDurationSec: Float = 1.05f
    private var lastPlayedCountdownStep: Int = -1

    // Pre-allocated visual effect pools
    val particles = ArrayList<Particle>(128)
    val shockwaves = ArrayList<Shockwave>(16)
    val floatingTexts = ArrayList<FloatingText>(16)

    init {
        resetBoard(targetState = GameState.IDLE)
    }

    fun selectMode(mode: GameMode) {
        gameMode = mode
        storage.saveSelectedMode(mode)
        highScore = storage.getHighScore(mode)
        if (gameState != GameState.PLAYING && gameState != GameState.COUNTDOWN) {
            resetBoard(targetState = GameState.IDLE)
        }
    }

    fun selectSkin(skin: SnakeSkin) {
        selectedSkin = skin
        storage.saveSelectedSkinId(skin.id)
        frameCounter++
    }

    fun toggleControlScheme() {
        controlScheme = if (controlScheme == ControlScheme.SWIPE) ControlScheme.DPAD else ControlScheme.SWIPE
        storage.saveControlScheme(controlScheme)
    }

    fun toggleSound() {
        soundEnabled = !soundEnabled
        storage.setSoundEnabled(soundEnabled)
    }

    fun toggleHaptic() {
        hapticEnabled = !hapticEnabled
        storage.setHapticEnabled(hapticEnabled)
    }

    fun setBoost(active: Boolean) {
        isBoosting = active && gameState == GameState.PLAYING
    }

    fun startOrResume(immediate: Boolean = false) {
        when (gameState) {
            GameState.IDLE, GameState.GAME_OVER -> {
                gamesPlayed = storage.incrementGamesPlayed()
                resetBoard(targetState = if (immediate) GameState.PLAYING else GameState.COUNTDOWN)
            }
            GameState.PAUSED -> {
                if (immediate) {
                    gameState = GameState.PLAYING
                } else {
                    beginCountdown()
                }
            }
            GameState.COUNTDOWN -> {
                if (immediate) {
                    finishCountdown()
                }
            }
            GameState.PLAYING -> Unit
        }
    }

    fun pauseGame() {
        if (gameState == GameState.PLAYING || gameState == GameState.COUNTDOWN) {
            isBoosting = false
            gameState = GameState.PAUSED
        }
    }

    fun restartGame(immediate: Boolean = false) {
        gamesPlayed = storage.incrementGamesPlayed()
        resetBoard(targetState = if (immediate) GameState.PLAYING else GameState.COUNTDOWN)
    }

    fun handleBackPress(): Boolean {
        return when (gameState) {
            GameState.PLAYING, GameState.COUNTDOWN -> {
                pauseGame()
                true
            }
            GameState.PAUSED, GameState.GAME_OVER -> {
                resetBoard(targetState = GameState.IDLE)
                true
            }
            GameState.IDLE -> false
        }
    }

    fun queueDirection(newDir: Direction) {
        if (gameState == GameState.COUNTDOWN) {
            finishCountdown()
        }
        if (gameState != GameState.PLAYING) return
        val referenceDir = if (inputQueue.isNotEmpty()) inputQueue.peekLast() else lastTickDirection
        if (newDir == referenceDir || newDir.isOpposite(referenceDir)) return
        if (inputQueue.size < 2) {
            inputQueue.addLast(newDir)
            if (soundEnabled) audio.playTurn()
            if (hapticEnabled) haptics.vibrateTurn()
        }
    }

    fun updateFrame(deltaNanos: Long) {
        val dt = (deltaNanos / 1_000_000_000f).coerceIn(0f, 0.05f)
        elapsedSec += dt

        updateVisualEffects(dt)

        if (gameState == GameState.COUNTDOWN) {
            countdownRemainingSec -= dt
            if (countdownRemainingSec <= 0f) {
                finishCountdown()
            } else {
                val stepDuration = countdownDurationSec / 3f
                val step = ceil(countdownRemainingSec / stepDuration).toInt().coerceIn(1, 3)
                countdownStep = step
                countdownFraction = ((countdownRemainingSec % stepDuration) / stepDuration)
                    .let { if (it == 0f) 1f else it }
                if (step != lastPlayedCountdownStep) {
                    lastPlayedCountdownStep = step
                    if (soundEnabled) audio.playCountdownTick(step)
                }
            }
            frameCounter++
            return
        }

        if (gameState != GameState.PLAYING) {
            frameCounter++
            return
        }

        if (comboCount > 1) {
            comboTimerSec -= dt
            if (comboTimerSec <= 0f) {
                comboCount = 1
                comboTimerSec = 0f
            }
        }

        if (invulnTimerSec > 0f) {
            invulnTimerSec = max(0f, invulnTimerSec - dt)
        }

        if (activeEffectType != null) {
            activeEffectRemainingSec -= dt
            if (activeEffectRemainingSec <= 0f) {
                if (activeEffectType == PowerUpType.SHIELD) {
                    hasShield = false
                }
                activeEffectType = null
                activeEffectRemainingSec = 0f
            }
        }

        spawnedPowerUp?.let { p ->
            p.remainingSec -= dt
            if (p.remainingSec <= 0f) {
                spawnedPowerUp = null
            }
        }

        if (isBoosting) {
            boostTrailTimer += dt
            if (boostTrailTimer >= 0.04f) {
                boostTrailTimer = 0f
                val tail = interpolatedSegment(snake.lastIndex)
                spawnParticles(
                    gridX = tail.first,
                    gridY = tail.second,
                    color = selectedSkin.accentGlow,
                    count = 2,
                    speed = 1.6f,
                    life = 0.25f
                )
            }
        }

        val tickDurationMs = currentTickDurationMs()
        accumulatorMs += dt * 1000f

        while (accumulatorMs >= tickDurationMs && gameState == GameState.PLAYING) {
            accumulatorMs -= tickDurationMs
            stepSimulation()
        }

        tickProgress = if (gameState == GameState.PLAYING) {
            (accumulatorMs / tickDurationMs).coerceIn(0f, 1f)
        } else {
            1f
        }

        frameCounter++
    }

    private fun beginCountdown() {
        countdownRemainingSec = countdownDurationSec
        countdownStep = 3
        countdownFraction = 1f
        lastPlayedCountdownStep = 3
        gameState = GameState.COUNTDOWN
        if (soundEnabled) audio.playCountdownTick(3)
    }

    private fun finishCountdown() {
        countdownRemainingSec = 0f
        countdownFraction = 0f
        gameState = GameState.PLAYING
        if (soundEnabled) audio.playCountdownTick(1)
    }

    private fun currentTickDurationMs(): Float {
        val speedReduction = (foodEaten * 1.85f)
        var tick = (gameMode.baseTickMs - speedReduction).coerceAtLeast(gameMode.minTickMs)
        if (activeEffectType == PowerUpType.CHRONO) {
            tick *= 1.65f
        }
        if (isBoosting) {
            tick *= 0.56f
        }
        return tick.coerceAtLeast(38f)
    }

    private fun stepSimulation() {
        prevSnake = snake

        if (inputQueue.isNotEmpty()) {
            direction = inputQueue.removeFirst()
        }
        lastTickDirection = direction

        val head = snake.first()
        var nextX = head.x + direction.dx
        var nextY = head.y + direction.dy

        val outOfBounds = nextX !in 0 until GRID_COLS || nextY !in 0 until GRID_ROWS
        if (outOfBounds) {
            if (gameMode.wrapWalls) {
                nextX = (nextX + GRID_COLS) % GRID_COLS
                nextY = (nextY + GRID_ROWS) % GRID_ROWS
            } else if (hasShield) {
                consumeShieldAndBounceWall(head)
                return
            } else {
                triggerGameOver(head)
                return
            }
        }

        var nextHead = IntOffset(nextX, nextY)

        portals?.let { pair ->
            if (nextHead == pair.a) {
                val exit = IntOffset(pair.b.x + direction.dx, pair.b.y + direction.dy)
                if (exit.x in 0 until GRID_COLS && exit.y in 0 until GRID_ROWS) {
                    nextHead = exit
                    onPortalWarped(pair.a, pair.b, pair.colorA, pair.colorB)
                }
            } else if (nextHead == pair.b) {
                val exit = IntOffset(pair.a.x + direction.dx, pair.a.y + direction.dy)
                if (exit.x in 0 until GRID_COLS && exit.y in 0 until GRID_ROWS) {
                    nextHead = exit
                    onPortalWarped(pair.b, pair.a, pair.colorB, pair.colorA)
                }
            }
        }

        if (activeEffectType == PowerUpType.MAGNET && nextHead != food) {
            pullFoodToward(nextHead)
        }

        val willEatFood = nextHead == food
        val bodyToCheck = if (willEatFood) snake else snake.dropLast(1)

        val hitSelf = invulnTimerSec <= 0f && bodyToCheck.contains(nextHead)
        val hitHazard = invulnTimerSec <= 0f && hazards.contains(nextHead)

        if (hitSelf || hitHazard) {
            if (hasShield) {
                hasShield = false
                if (activeEffectType == PowerUpType.SHIELD) {
                    activeEffectType = null
                    activeEffectRemainingSec = 0f
                }
                invulnTimerSec = 1.5f
                screenShake = 12f
                spawnParticles(nextHead.x + 0.5f, nextHead.y + 0.5f, PowerUpType.SHIELD.color, 18, 5.5f, 0.45f)
                spawnShockwave(nextHead.x + 0.5f, nextHead.y + 0.5f, PowerUpType.SHIELD.color, 3.2f)
                spawnFloatingText(nextHead.x + 0.5f, nextHead.y + 0.2f, "SHIELD SAVED!", PowerUpType.SHIELD.color)
                if (soundEnabled) audio.playShieldBreak()
                if (hapticEnabled) haptics.vibrateShieldBreak()
            } else {
                triggerGameOver(head)
                return
            }
        }

        val updatedSnake = ArrayList<IntOffset>(snake.size + 1)
        updatedSnake.add(nextHead)
        if (willEatFood) {
            updatedSnake.addAll(snake)
        } else {
            for (i in 0 until snake.size - 1) {
                updatedSnake.add(snake[i])
            }
        }
        snake = updatedSnake

        if (willEatFood) {
            handleFoodCollected(nextHead)
        }

        spawnedPowerUp?.let { powerUp ->
            if (nextHead == powerUp.pos) {
                handlePowerUpCollected(powerUp)
                spawnedPowerUp = null
            }
        }
    }

    private fun consumeShieldAndBounceWall(head: IntOffset) {
        hasShield = false
        if (activeEffectType == PowerUpType.SHIELD) {
            activeEffectType = null
            activeEffectRemainingSec = 0f
        }
        invulnTimerSec = 1.5f
        screenShake = 12f

        val candidates = if (direction == Direction.UP || direction == Direction.DOWN) {
            listOf(Direction.LEFT, Direction.RIGHT)
        } else {
            listOf(Direction.UP, Direction.DOWN)
        }
        val safeTurn = candidates.firstOrNull { dir ->
            val tx = head.x + dir.dx
            val ty = head.y + dir.dy
            tx in 0 until GRID_COLS && ty in 0 until GRID_ROWS && !snake.contains(IntOffset(tx, ty))
        } ?: candidates.firstOrNull { dir ->
            val tx = head.x + dir.dx
            val ty = head.y + dir.dy
            tx in 0 until GRID_COLS && ty in 0 until GRID_ROWS
        }

        if (safeTurn != null) {
            direction = safeTurn
            lastTickDirection = safeTurn
            val bounceHead = IntOffset(head.x + safeTurn.dx, head.y + safeTurn.dy)
            snake = listOf(bounceHead) + snake.dropLast(1)
        }

        spawnParticles(head.x + 0.5f, head.y + 0.5f, PowerUpType.SHIELD.color, 18, 5.5f, 0.45f)
        spawnShockwave(head.x + 0.5f, head.y + 0.5f, PowerUpType.SHIELD.color, 3.2f)
        spawnFloatingText(head.x + 0.5f, head.y + 0.3f, "SHIELD SAVED!", PowerUpType.SHIELD.color)
        if (soundEnabled) audio.playShieldBreak()
        if (hapticEnabled) haptics.vibrateShieldBreak()
    }

    private fun onPortalWarped(entry: IntOffset, exit: IntOffset, colorA: Color, colorB: Color) {
        spawnParticles(entry.x + 0.5f, entry.y + 0.5f, colorA, 14, 4.5f, 0.35f)
        spawnParticles(exit.x + 0.5f, exit.y + 0.5f, colorB, 14, 4.5f, 0.35f)
        spawnShockwave(exit.x + 0.5f, exit.y + 0.5f, colorB, 2.8f)
        if (soundEnabled) audio.playPortalWarp()
        if (hapticEnabled) haptics.vibratePortal()
    }

    private fun handleFoodCollected(cell: IntOffset) {
        foodEaten++
        totalFoodEaten = storage.addFoodEaten(1)
        eatPulse = 1f

        comboCount = if (comboTimerSec > 0f) {
            (comboCount + 1).coerceAtMost(5)
        } else {
            1
        }
        comboTimerSec = comboWindowSec
        if (comboCount > maxComboThisRun) {
            maxComboThisRun = comboCount
            if (maxComboThisRun > bestComboAllTime) {
                bestComboAllTime = maxComboThisRun
                storage.saveBestCombo(bestComboAllTime)
            }
        }

        val modeMult = if (gameMode == GameMode.BLITZ) 2f else 1f
        val boostMult = if (isBoosting) 1.5f else 1f
        val earned = (10 * comboCount * modeMult * boostMult).toInt()
        addScore(earned)

        val label = buildString {
            append("+$earned")
            if (comboCount > 1) append("  x$comboCount")
        }
        spawnParticles(cell.x + 0.5f, cell.y + 0.5f, selectedSkin.foodColor, 16, 4.8f, 0.42f)
        spawnShockwave(cell.x + 0.5f, cell.y + 0.5f, selectedSkin.foodColor, 2.4f)
        spawnFloatingText(cell.x + 0.5f, cell.y + 0.3f, label, selectedSkin.foodColor)

        if (soundEnabled) audio.playFoodPop(comboCount)
        if (hapticEnabled) haptics.vibrateFood()

        food = findFreeCell() ?: cell

        if (gameMode.portalsEnabled && foodEaten % 5 == 0) {
            portals = generatePortals()
        }

        if (gameMode.hazardsEnabled && foodEaten % 6 == 0) {
            hazards = generateHazards()
        }

        if (spawnedPowerUp == null && foodEaten % 3 == 0) {
            val type = pickPowerUpType()
            findFreeCell()?.let { pos ->
                spawnedPowerUp = SpawnedPowerUp(pos = pos, type = type, remainingSec = 8.5f)
            }
        }
    }

    private fun handlePowerUpCollected(powerUp: SpawnedPowerUp) {
        val pos = powerUp.pos
        when (powerUp.type) {
            PowerUpType.GOLDEN_STAR -> {
                val bonus = if (gameMode == GameMode.BLITZ) 60 else 35
                addScore(bonus)
                comboTimerSec = comboWindowSec
                spawnFloatingText(pos.x + 0.5f, pos.y + 0.25f, "+$bonus ★", powerUp.type.color)
            }
            PowerUpType.SHIELD -> {
                hasShield = true
                activeEffectType = PowerUpType.SHIELD
                activeEffectRemainingSec = PowerUpType.SHIELD.durationSec
                activeEffectMaxSec = PowerUpType.SHIELD.durationSec
                spawnFloatingText(pos.x + 0.5f, pos.y + 0.25f, "SHIELD ON", powerUp.type.color)
            }
            PowerUpType.CHRONO -> {
                activeEffectType = PowerUpType.CHRONO
                activeEffectRemainingSec = PowerUpType.CHRONO.durationSec
                activeEffectMaxSec = PowerUpType.CHRONO.durationSec
                spawnFloatingText(pos.x + 0.5f, pos.y + 0.25f, "SLOW-MO", powerUp.type.color)
            }
            PowerUpType.MAGNET -> {
                activeEffectType = PowerUpType.MAGNET
                activeEffectRemainingSec = PowerUpType.MAGNET.durationSec
                activeEffectMaxSec = PowerUpType.MAGNET.durationSec
                spawnFloatingText(pos.x + 0.5f, pos.y + 0.25f, "MAGNET", powerUp.type.color)
            }
        }

        spawnParticles(pos.x + 0.5f, pos.y + 0.5f, powerUp.type.color, 20, 5.2f, 0.48f)
        spawnShockwave(pos.x + 0.5f, pos.y + 0.5f, powerUp.type.color, 3.0f)
        if (soundEnabled) audio.playPowerUp()
        if (hapticEnabled) haptics.vibratePowerUp()
    }

    private fun addScore(points: Int) {
        score += points
        if (score > highScore) {
            highScore = score
            isNewHighScore = true
            storage.saveHighScore(gameMode, highScore)
        }
    }

    private fun triggerGameOver(head: IntOffset) {
        isBoosting = false
        gameState = GameState.GAME_OVER
        screenShake = 18f
        spawnParticles(head.x + 0.5f, head.y + 0.5f, selectedSkin.headColor, 28, 6.2f, 0.6f)
        spawnShockwave(head.x + 0.5f, head.y + 0.5f, Color(0xFFFF3D57), 4.0f)
        if (soundEnabled) audio.playGameOver()
        if (hapticEnabled) haptics.vibrateGameOver()
    }

    private fun pullFoodToward(head: IntOffset) {
        val dx = (head.x - food.x).coerceIn(-1, 1)
        val dy = (head.y - food.y).coerceIn(-1, 1)
        val candidates = listOf(
            IntOffset(food.x + dx, food.y),
            IntOffset(food.x, food.y + dy)
        ).distinct()
        for (c in candidates) {
            if (c != food &&
                c.x in 0 until GRID_COLS &&
                c.y in 0 until GRID_ROWS &&
                !snake.contains(c) &&
                !hazards.contains(c) &&
                portals?.let { it.a != c && it.b != c } != false
            ) {
                food = c
                return
            }
        }
    }

    private fun pickPowerUpType(): PowerUpType {
        val roll = Random.nextFloat()
        return when {
            roll < 0.36f -> PowerUpType.GOLDEN_STAR
            roll < 0.60f -> PowerUpType.SHIELD
            roll < 0.82f -> PowerUpType.MAGNET
            else -> PowerUpType.CHRONO
        }
    }

    fun interpolatedSegment(index: Int): Pair<Float, Float> {
        val curr = snake[index]
        val prev = prevSnake[min(index, prevSnake.lastIndex)]
        val dx = curr.x - prev.x
        val dy = curr.y - prev.y
        return if (abs(dx) <= 1 && abs(dy) <= 1) {
            val ix = prev.x + dx * tickProgress + 0.5f
            val iy = prev.y + dy * tickProgress + 0.5f
            ix to iy
        } else {
            (curr.x + 0.5f) to (curr.y + 0.5f)
        }
    }

    private fun resetBoard(targetState: GameState) {
        snake = initialSnake()
        prevSnake = snake
        direction = Direction.UP
        lastTickDirection = Direction.UP
        inputQueue.clear()

        score = 0
        highScore = storage.getHighScore(gameMode)
        isNewHighScore = false
        foodEaten = 0
        comboCount = 1
        maxComboThisRun = 1
        comboTimerSec = 0f
        hasShield = false
        activeEffectType = null
        activeEffectRemainingSec = 0f
        activeEffectMaxSec = 1f
        invulnTimerSec = 0f
        isBoosting = false
        screenShake = 0f
        eatPulse = 0f
        accumulatorMs = 0f
        tickProgress = 1f

        particles.clear()
        shockwaves.clear()
        floatingTexts.clear()

        spawnedPowerUp = null
        hazards = if (gameMode.hazardsEnabled) generateHazards() else emptyList()
        portals = if (gameMode.portalsEnabled) generatePortals() else null
        food = findFreeCell() ?: IntOffset(8, 5)

        if (targetState == GameState.COUNTDOWN) {
            beginCountdown()
        } else {
            gameState = targetState
        }
        frameCounter++
    }

    private fun initialSnake(): List<IntOffset> {
        val cx = GRID_COLS / 2
        val cy = GRID_ROWS / 2 + 2
        return listOf(
            IntOffset(cx, cy),
            IntOffset(cx, cy + 1),
            IntOffset(cx, cy + 2),
            IntOffset(cx, cy + 3)
        )
    }

    private fun findFreeCell(): IntOffset? {
        val occupied = HashSet<IntOffset>(snake.size + hazards.size + 6)
        occupied.addAll(snake)
        occupied.addAll(hazards)
        occupied.add(food)
        spawnedPowerUp?.let { occupied.add(it.pos) }
        portals?.let {
            occupied.add(it.a)
            occupied.add(it.b)
        }

        val free = ArrayList<IntOffset>(GRID_COLS * GRID_ROWS)
        for (x in 0 until GRID_COLS) {
            for (y in 0 until GRID_ROWS) {
                val cell = IntOffset(x, y)
                if (!occupied.contains(cell)) {
                    free.add(cell)
                }
            }
        }
        return if (free.isEmpty()) null else free[Random.nextInt(free.size)]
    }

    private fun generatePortals(): PortalPair? {
        val occupied = HashSet<IntOffset>(snake.size + hazards.size + 4)
        occupied.addAll(snake)
        occupied.addAll(hazards)
        occupied.add(food)

        val head = snake.first()
        val candidates = ArrayList<IntOffset>()
        for (x in 2 until GRID_COLS - 2) {
            for (y in 2 until GRID_ROWS - 2) {
                val c = IntOffset(x, y)
                val distFromHead = abs(c.x - head.x) + abs(c.y - head.y)
                if (!occupied.contains(c) && distFromHead >= 4) {
                    candidates.add(c)
                }
            }
        }
        if (candidates.size < 2) return null
        val a = candidates[Random.nextInt(candidates.size)]
        val farCandidates = candidates.filter { abs(it.x - a.x) + abs(it.y - a.y) >= 8 }
        val b = if (farCandidates.isNotEmpty()) {
            farCandidates[Random.nextInt(farCandidates.size)]
        } else {
            candidates.firstOrNull { it != a } ?: return null
        }
        return PortalPair(a, b)
    }

    private fun generateHazards(): List<IntOffset> {
        val head = snake.first()
        val occupied = HashSet<IntOffset>(snake)
        occupied.add(food)
        portals?.let {
            occupied.add(it.a)
            occupied.add(it.b)
        }

        val candidates = ArrayList<IntOffset>()
        for (x in 2 until GRID_COLS - 2) {
            for (y in 2 until GRID_ROWS - 2) {
                val c = IntOffset(x, y)
                val distFromHead = abs(c.x - head.x) + abs(c.y - head.y)
                val inStartLane = c.x == head.x && c.y < head.y
                if (!occupied.contains(c) && distFromHead >= 4 && !inStartLane) {
                    candidates.add(c)
                }
            }
        }
        candidates.shuffle()
        return candidates.take(5)
    }

    private fun spawnParticles(
        gridX: Float,
        gridY: Float,
        color: Color,
        count: Int,
        speed: Float,
        life: Float
    ) {
        if (particles.size > 110) return
        repeat(count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val mag = speed * (0.4f + Random.nextFloat() * 0.8f)
            particles.add(
                Particle(
                    x = gridX,
                    y = gridY,
                    vx = cos(angle) * mag,
                    vy = sin(angle) * mag,
                    life = life,
                    maxLife = life,
                    radius = 0.10f + Random.nextFloat() * 0.14f,
                    color = color
                )
            )
        }
    }

    private fun spawnShockwave(gridX: Float, gridY: Float, color: Color, maxRadius: Float) {
        if (shockwaves.size > 12) return
        shockwaves.add(
            Shockwave(
                x = gridX,
                y = gridY,
                radius = 0.25f,
                maxRadius = maxRadius,
                life = 0.35f,
                maxLife = 0.35f,
                color = color
            )
        )
    }

    private fun spawnFloatingText(gridX: Float, gridY: Float, text: String, color: Color) {
        if (floatingTexts.size > 10) floatingTexts.removeAt(0)
        floatingTexts.add(
            FloatingText(
                x = gridX.coerceIn(1.5f, GRID_COLS - 1.5f),
                y = gridY.coerceIn(1.0f, GRID_ROWS - 1.0f),
                text = text,
                color = color,
                life = 0.85f,
                maxLife = 0.85f
            )
        )
    }

    private fun updateVisualEffects(dt: Float) {
        if (screenShake > 0f) {
            screenShake = max(0f, screenShake - dt * 42f)
        }
        if (eatPulse > 0f) {
            eatPulse = max(0f, eatPulse - dt * 4.5f)
        }

        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= 0.93f
                p.vy *= 0.93f
            }
            i--
        }

        var j = shockwaves.size - 1
        while (j >= 0) {
            val s = shockwaves[j]
            s.life -= dt
            if (s.life <= 0f) {
                shockwaves.removeAt(j)
            } else {
                val frac = 1f - (s.life / s.maxLife)
                s.radius = 0.25f + (s.maxRadius - 0.25f) * frac
            }
            j--
        }

        var k = floatingTexts.size - 1
        while (k >= 0) {
            val f = floatingTexts[k]
            f.life -= dt
            if (f.life <= 0f) {
                floatingTexts.removeAt(k)
            } else {
                f.y -= dt * 1.4f
            }
            k--
        }
    }
}
