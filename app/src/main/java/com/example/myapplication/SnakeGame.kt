package com.example.myapplication

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.random.Random

enum class Direction {
    UP, DOWN, LEFT, RIGHT
}

enum class GameState {
    IDLE, PLAYING, PAUSED, GAME_OVER
}

data class SnakeSkin(
    val id: String,
    val name: String,
    val emoji: String,
    val headColor: Color,
    val bodyColor: Color,
    val foodColor: Color,
    val boardBg: Color,
    val gridLineColor: Color
)

val SKINS: List<SnakeSkin> = listOf(
    SnakeSkin(
        id = "classic",
        name = "Emerald",
        emoji = "🐍",
        headColor = Color(0xFF81C784),
        bodyColor = Color(0xFF4CAF50),
        foodColor = Color(0xFFFF5252),
        boardBg = Color(0xFF1B261B),
        gridLineColor = Color(0xFF283628)
    ),
    SnakeSkin(
        id = "cyber",
        name = "Cyber",
        emoji = "⚡",
        headColor = Color(0xFF00E5FF),
        bodyColor = Color(0xFF2979FF),
        foodColor = Color(0xFFFF007F),
        boardBg = Color(0xFF0B1326),
        gridLineColor = Color(0xFF182642)
    ),
    SnakeSkin(
        id = "dragon",
        name = "Dragon",
        emoji = "👑",
        headColor = Color(0xFFFFD700),
        bodyColor = Color(0xFFFF9800),
        foodColor = Color(0xFFD500F9),
        boardBg = Color(0xFF261B1B),
        gridLineColor = Color(0xFF3B2828)
    ),
    SnakeSkin(
        id = "cosmic",
        name = "Cosmic",
        emoji = "🌌",
        headColor = Color(0xFFE040FB),
        bodyColor = Color(0xFF7C4DFF),
        foodColor = Color(0xFF00E676),
        boardBg = Color(0xFF180B26),
        gridLineColor = Color(0xFF29183D)
    ),
    SnakeSkin(
        id = "lava",
        name = "Lava",
        emoji = "🔥",
        headColor = Color(0xFFFFEE58),
        bodyColor = Color(0xFFFF5722),
        foodColor = Color(0xFF00E5FF),
        boardBg = Color(0xFF24100B),
        gridLineColor = Color(0xFF381B15)
    )
)

private const val GRID_COLS = 14
private const val GRID_ROWS = 18

class CustomAudioSynthesizer {
    private val sampleRate = 22050

    fun playFoodPop() {
        Thread {
            try {
                val durationMs = 35
                val numSamples = sampleRate * durationMs / 1000
                val sample = ByteArray(numSamples)
                val freq = 520.0
                val pi2 = 2.0 * Math.PI
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val envelope = Math.exp(-t * 90.0)
                    val value = (Math.sin(pi2 * freq * t) * 110.0 * envelope).toInt().toByte()
                    sample[i] = value
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_8BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(sample.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(sample, 0, sample.size)
                audioTrack.play()
                Thread.sleep((durationMs + 15).toLong())
                audioTrack.release()
            } catch (_: Exception) {}
        }.start()
    }

    fun playGoldenChime() {
        Thread {
            try {
                val durationMs = 110
                val numSamples = sampleRate * durationMs / 1000
                val sample = ByteArray(numSamples)
                val freq1 = 659.25
                val freq2 = 987.77
                val pi2 = 2.0 * Math.PI
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (i < numSamples / 2) freq1 else freq2
                    val envelope = Math.exp(-t * 22.0)
                    val value = (Math.sin(pi2 * freq * t) * 110.0 * envelope).toInt().toByte()
                    sample[i] = value
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_8BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(sample.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(sample, 0, sample.size)
                audioTrack.play()
                Thread.sleep((durationMs + 15).toLong())
                audioTrack.release()
            } catch (_: Exception) {}
        }.start()
    }

    fun playGameOverThud() {
        Thread {
            try {
                val durationMs = 150
                val numSamples = sampleRate * durationMs / 1000
                val sample = ByteArray(numSamples)
                val freq1 = 220.0
                val freq2 = 130.0
                val pi2 = 2.0 * Math.PI
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (i < numSamples / 2) freq1 else freq2
                    val envelope = Math.exp(-t * 15.0)
                    val value = (Math.sin(pi2 * freq * t) * 110.0 * envelope).toInt().toByte()
                    sample[i] = value
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_8BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(sample.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(sample, 0, sample.size)
                audioTrack.play()
                Thread.sleep((durationMs + 15).toLong())
                audioTrack.release()
            } catch (_: Exception) {}
        }.start()
    }
}

class CustomVibrationManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vibratorManager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun vibrateTurn() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(15)
            }
        } catch (_: Exception) {}
    }

    fun vibrateFood() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 25, 30, 35), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 25, 30, 35), -1)
            }
        } catch (_: Exception) {}
    }

    fun vibrateGoldenFood() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 35, 30, 45, 30, 55), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 35, 30, 45, 30, 55), -1)
            }
        } catch (_: Exception) {}
    }

    fun vibrateGameOver() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 80, 50, 120), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 80, 50, 120), -1)
            }
        } catch (_: Exception) {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnakeGameScreen() {
    var snake by remember { mutableStateOf(listOf(IntOffset(7, 9), IntOffset(7, 10), IntOffset(7, 11))) }
    var direction by remember { mutableStateOf(Direction.UP) }
    var lastTickDirection by remember { mutableStateOf(Direction.UP) }
    var food by remember { mutableStateOf(generateFood(snake)) }
    var goldenFood by remember { mutableStateOf<IntOffset?>(null) }
    var goldenTimer by remember { mutableIntStateOf(0) }
    var foodEatenCount by remember { mutableIntStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var highScore by remember { mutableStateOf(0) }
    var gameState by remember { mutableStateOf(GameState.IDLE) }
    var baseSpeed by remember { mutableLongStateOf(170L) }
    var selectedSkin by remember { mutableStateOf(SKINS[0]) }

    var soundEnabled by remember { mutableStateOf(true) }
    var hapticEnabled by remember { mutableStateOf(true) }

    val audioSynth = remember { CustomAudioSynthesizer() }
    val context = LocalContext.current
    val vibrationManager = remember(context) { CustomVibrationManager(context) }

    val inputQueue = remember { ArrayDeque<Direction>() }

    fun restartGame() {
        snake = listOf(IntOffset(7, 9), IntOffset(7, 10), IntOffset(7, 11))
        direction = Direction.UP
        lastTickDirection = Direction.UP
        inputQueue.clear()
        food = generateFood(snake)
        goldenFood = null
        goldenTimer = 0
        foodEatenCount = 0
        score = 0
        gameState = GameState.PLAYING
    }

    val updateDirection = { newDir: Direction ->
        if (gameState == GameState.PLAYING) {
            val lastDir = if (!inputQueue.isEmpty()) inputQueue.peekLast() else lastTickDirection
            val isValid = when (newDir) {
                Direction.UP -> lastDir != Direction.DOWN
                Direction.DOWN -> lastDir != Direction.UP
                Direction.LEFT -> lastDir != Direction.RIGHT
                Direction.RIGHT -> lastDir != Direction.LEFT
            }
            if (isValid && inputQueue.size < 2) {
                inputQueue.addLast(newDir)
                if (hapticEnabled) {
                    vibrationManager.vibrateTurn()
                }
            }
        }
    }

    // Smooth Controlled Game Loop
    LaunchedEffect(gameState) {
        while (gameState == GameState.PLAYING) {
            val speed = (baseSpeed - (score / 50) * 8).coerceAtLeast(100L)
            delay(speed)

            if (!inputQueue.isEmpty()) {
                direction = inputQueue.removeFirst()
            }
            lastTickDirection = direction

            val head = snake.first()
            val newHead = when (direction) {
                Direction.UP -> IntOffset(head.x, head.y - 1)
                Direction.DOWN -> IntOffset(head.x, head.y + 1)
                Direction.LEFT -> IntOffset(head.x - 1, head.y)
                Direction.RIGHT -> IntOffset(head.x + 1, head.y)
            }

            // Check Wall Collision
            if (newHead.x !in 0 until GRID_COLS || newHead.y !in 0 until GRID_ROWS) {
                gameState = GameState.GAME_OVER
                if (score > highScore) highScore = score
                if (soundEnabled) audioSynth.playGameOverThud()
                if (hapticEnabled) vibrationManager.vibrateGameOver()
                break
            }

            // Check Self Collision
            if (snake.contains(newHead)) {
                gameState = GameState.GAME_OVER
                if (score > highScore) highScore = score
                if (soundEnabled) audioSynth.playGameOverThud()
                if (hapticEnabled) vibrationManager.vibrateGameOver()
                break
            }

            // Handle Golden Food Timer
            if (goldenFood != null) {
                goldenTimer--
                if (goldenTimer <= 0) {
                    goldenFood = null
                }
            }

            // Check Food Collisions
            val newSnake = mutableListOf(newHead)
            var ateFood = false

            if (newHead == food) {
                score += 10
                foodEatenCount++
                food = generateFood(snake)
                ateFood = true
                if (soundEnabled) audioSynth.playFoodPop()
                if (hapticEnabled) vibrationManager.vibrateFood()

                // Spawn Golden Star Food every 3 foods
                if (foodEatenCount % 3 == 0 && goldenFood == null) {
                    goldenFood = generateFood(snake + listOf(food))
                    goldenTimer = 14
                }
            } else if (goldenFood != null && newHead == goldenFood) {
                score += 30 // Bonus +30 pts!
                goldenFood = null
                ateFood = true
                if (soundEnabled) audioSynth.playGoldenChime()
                if (hapticEnabled) vibrationManager.vibrateGoldenFood()
            }

            if (score > highScore) highScore = score

            if (ateFood) {
                newSnake.addAll(snake)
            } else {
                newSnake.addAll(snake.dropLast(1))
            }

            snake = newSnake
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🐍 Snakes & Ladders", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { soundEnabled = !soundEnabled }) {
                        Text(if (soundEnabled) "🔊" else "🔇", fontSize = 18.sp)
                    }
                    IconButton(onClick = { hapticEnabled = !hapticEnabled }) {
                        Text(if (hapticEnabled) "📳" else "🔕", fontSize = 18.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF121212)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Score Board Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("SCORE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("$score", color = selectedSkin.headColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("HIGH SCORE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("$highScore", color = Color(0xFFFFC107), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                IconButton(
                    onClick = {
                        when (gameState) {
                            GameState.PLAYING -> gameState = GameState.PAUSED
                            GameState.PAUSED -> gameState = GameState.PLAYING
                            GameState.IDLE, GameState.GAME_OVER -> restartGame()
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF2C2C2C), shape = CircleShape)
                ) {
                    Text(
                        text = if (gameState == GameState.PLAYING) "⏸" else "▶",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
            }

            // Skin Selector Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(SKINS) { skin ->
                    val isSelected = skin.id == selectedSkin.id
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedSkin = skin }
                            .then(
                                if (isSelected) Modifier.border(2.dp, skin.headColor, RoundedCornerShape(16.dp))
                                else Modifier
                            ),
                        color = if (isSelected) Color(0xFF2C2C2C) else Color(0xFF1E1E1E)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(skin.emoji, fontSize = 12.sp)
                            Text(
                                skin.name,
                                color = if (isSelected) skin.headColor else Color.Gray,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Expanded Full-Screen Game Board Canvas with Larger Tiles
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(selectedSkin.boardBg)
                    .pointerInput(gameState) {
                        if (gameState == GameState.PLAYING) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val (x, y) = dragAmount
                                if (abs(x) > 8 || abs(y) > 8) {
                                    if (abs(x) > abs(y)) {
                                        if (x > 0) updateDirection(Direction.RIGHT)
                                        else updateDirection(Direction.LEFT)
                                    } else {
                                        if (y > 0) updateDirection(Direction.DOWN)
                                        else updateDirection(Direction.UP)
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(gameState) {
                        if (gameState == GameState.PLAYING) {
                            detectTapGestures { offset ->
                                val centerX = size.width / 2
                                val centerY = size.height / 2
                                if (direction == Direction.UP || direction == Direction.DOWN) {
                                    if (offset.x < centerX) updateDirection(Direction.LEFT)
                                    else updateDirection(Direction.RIGHT)
                                } else {
                                    if (offset.y < centerY) updateDirection(Direction.UP)
                                    else updateDirection(Direction.DOWN)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tileW = size.width / GRID_COLS
                    val tileH = size.height / GRID_ROWS

                    // Draw subtle grid lines
                    for (i in 0..GRID_COLS) {
                        drawLine(
                            color = selectedSkin.gridLineColor,
                            start = Offset(i * tileW, 0f),
                            end = Offset(i * tileW, size.height),
                            strokeWidth = 1f
                        )
                    }
                    for (j in 0..GRID_ROWS) {
                        drawLine(
                            color = selectedSkin.gridLineColor,
                            start = Offset(0f, j * tileH),
                            end = Offset(size.width, j * tileH),
                            strokeWidth = 1f
                        )
                    }

                    // Draw Regular Food
                    val foodOffset = Offset(
                        food.x * tileW + tileW / 2,
                        food.y * tileH + tileH / 2
                    )
                    drawCircle(
                        color = selectedSkin.foodColor,
                        radius = tileW / 2.2f,
                        center = foodOffset
                    )

                    // Draw Bonus Golden Star Food ⭐ if active
                    val currentGolden = goldenFood
                    if (currentGolden != null) {
                        val gFoodOffset = Offset(
                            currentGolden.x * tileW + tileW / 2,
                            currentGolden.y * tileH + tileH / 2
                        )
                        drawCircle(
                            color = Color(0xFFFFD700),
                            radius = tileW / 1.8f,
                            center = gFoodOffset
                        )
                    }

                    // Draw Chunky Snake with selected skin colors
                    snake.forEachIndexed { index, segment ->
                        val isHead = index == 0
                        val color = if (isHead) selectedSkin.headColor else selectedSkin.bodyColor
                        val segmentOffset = Offset(segment.x * tileW, segment.y * tileH)

                        drawRoundRect(
                            color = color,
                            topLeft = segmentOffset,
                            size = Size(tileW, tileH),
                            cornerRadius = CornerRadius(tileW / 3.5f, tileH / 3.5f)
                        )
                    }
                }

                // Tap Control Zone Overlay Hints during gameplay
                if (gameState == GameState.PLAYING) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (direction == Direction.UP || direction == Direction.DOWN) "◀ TAP" else "▲ TAP",
                            color = Color.White.copy(alpha = 0.15f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (direction == Direction.UP || direction == Direction.DOWN) "TAP ▶" else "TAP ▼",
                            color = Color.White.copy(alpha = 0.15f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Overlays for IDLE, PAUSED, GAME OVER
                if (gameState != GameState.PLAYING) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when (gameState) {
                                    GameState.IDLE -> "Snakes & Ladders"
                                    GameState.PAUSED -> "PAUSED"
                                    GameState.GAME_OVER -> "GAME OVER"
                                    else -> ""
                                },
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            if (gameState == GameState.GAME_OVER) {
                                Text(
                                    text = "Final Score: $score",
                                    color = Color.LightGray,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )
                            }

                            Button(
                                onClick = { restartGame() },
                                colors = ButtonDefaults.buttonColors(containerColor = selectedSkin.headColor)
                            ) {
                                Text(
                                    if (gameState == GameState.PAUSED) "RESUME"
                                    else if (gameState == GameState.IDLE) "START GAME"
                                    else "PLAY AGAIN",
                                    color = Color.Black,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Compact Ergonomic D-Pad Touch Controls
            DPadControls(
                onDirectionClick = { newDir -> updateDirection(newDir) },
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }
}

@Composable
fun DPadControls(
    onDirectionClick: (Direction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // UP
        IconButton(
            onClick = { onDirectionClick(Direction.UP) },
            modifier = Modifier
                .size(56.dp)
                .background(Color(0xFF2C2C2C), shape = CircleShape)
        ) {
            Text("▲", color = Color.White, fontSize = 22.sp)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT
            IconButton(
                onClick = { onDirectionClick(Direction.LEFT) },
                modifier = Modifier
                    .size(56.dp)
                    .background(Color(0xFF2C2C2C), shape = CircleShape)
            ) {
                Text("◀", color = Color.White, fontSize = 22.sp)
            }

            // RIGHT
            IconButton(
                onClick = { onDirectionClick(Direction.RIGHT) },
                modifier = Modifier
                    .size(56.dp)
                    .background(Color(0xFF2C2C2C), shape = CircleShape)
            ) {
                Text("▶", color = Color.White, fontSize = 22.sp)
            }
        }

        // DOWN
        IconButton(
            onClick = { onDirectionClick(Direction.DOWN) },
            modifier = Modifier
                .size(56.dp)
                .background(Color(0xFF2C2C2C), shape = CircleShape)
        ) {
            Text("▼", color = Color.White, fontSize = 22.sp)
        }
    }
}

private fun generateFood(snake: List<IntOffset>): IntOffset {
    while (true) {
        val x = Random.nextInt(0, GRID_COLS)
        val y = Random.nextInt(0, GRID_ROWS)
        val foodPos = IntOffset(x, y)
        if (!snake.contains(foodPos)) {
            return foodPos
        }
    }
}
