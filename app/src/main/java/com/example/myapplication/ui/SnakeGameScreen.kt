package com.example.myapplication.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.BuildConfig
import com.example.myapplication.game.ControlScheme
import com.example.myapplication.game.Direction
import com.example.myapplication.game.GRID_COLS
import com.example.myapplication.game.GRID_ROWS
import com.example.myapplication.game.GameMode
import com.example.myapplication.game.GameState
import com.example.myapplication.game.GameStorage
import com.example.myapplication.game.PowerUpType
import com.example.myapplication.game.SKINS
import com.example.myapplication.game.SnakeAudioEngine
import com.example.myapplication.game.SnakeEngine
import com.example.myapplication.game.SnakeHapticManager
import com.example.myapplication.game.SnakeSkin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SnakeGameScreen() {
    val context = LocalContext.current
    val storage = remember(context) { GameStorage(context) }
    val audio = remember(context) { SnakeAudioEngine(context) }
    val haptics = remember(context) { SnakeHapticManager(context) }
    val engine = remember(storage, audio, haptics) { SnakeEngine(storage, audio, haptics) }

    var showInfoDialog by remember { mutableStateOf(false) }

    DisposableEffect(audio) {
        onDispose { audio.release() }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, engine) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                engine.pauseGame()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Intercept system back during active/paused/game-over runs
    BackHandler(enabled = showInfoDialog || engine.gameState != GameState.IDLE) {
        if (showInfoDialog) {
            showInfoDialog = false
        } else {
            engine.handleBackPress()
        }
    }

    // Display-synced 60/120 FPS loop
    LaunchedEffect(engine) {
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    engine.updateFrame(frameNanos - lastFrameNanos)
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    val skin = engine.selectedSkin
    val bgColor by animateColorAsState(
        targetValue = skin.boardOuterBg,
        animationSpec = tween(350),
        label = "bgColor",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHudBar(
            engine = engine,
            onOpenInfo = {
                if (engine.gameState == GameState.PLAYING || engine.gameState == GameState.COUNTDOWN) {
                    engine.pauseGame()
                }
                showInfoDialog = true
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        ScoreAndComboStrip(engine = engine)

        Spacer(modifier = Modifier.height(4.dp))

        LiveStatusProgressBar(engine = engine)

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            GameArenaCanvas(engine = engine)

            when (engine.gameState) {
                GameState.COUNTDOWN -> CountdownOverlay(engine = engine)
                GameState.IDLE, GameState.PAUSED, GameState.GAME_OVER -> GameOverlay(engine = engine)
                GameState.PLAYING -> Unit
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        BottomControlDock(engine = engine)
    }

    if (showInfoDialog) {
        InfoAndStatsDialog(
            engine = engine,
            onDismiss = { showInfoDialog = false }
        )
    }
}

@Composable
private fun TopHudBar(
    engine: SnakeEngine,
    onOpenInfo: () -> Unit
) {
    val skin = engine.selectedSkin
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "SNAKE GAME FINAL",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(skin.headColor)
                )
                Text(
                    text = "${engine.gameMode.title.uppercase()} · ${engine.gameMode.badge}",
                    color = skin.headColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudVectorButton(
                description = "How to play and stats",
                active = false,
                accent = skin.headColor,
                onClick = onOpenInfo
            ) { tint ->
                Canvas(modifier = Modifier.size(17.dp)) {
                    drawCircle(
                        color = tint,
                        radius = size.minDimension * 0.44f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // 'i' dot & stem
                    drawCircle(
                        color = tint,
                        radius = 1.3.dp.toPx(),
                        center = Offset(size.width / 2f, size.height * 0.30f)
                    )
                    drawLine(
                        color = tint,
                        start = Offset(size.width / 2f, size.height * 0.44f),
                        end = Offset(size.width / 2f, size.height * 0.72f),
                        strokeWidth = 2.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            HudVectorButton(
                description = if (engine.soundEnabled) "Mute sound" else "Enable sound",
                active = engine.soundEnabled,
                accent = skin.headColor,
                onClick = { engine.toggleSound() }
            ) { tint ->
                Canvas(modifier = Modifier.size(17.dp)) {
                    val w = size.width
                    val h = size.height
                    val speaker = Path().apply {
                        moveTo(w * 0.14f, h * 0.38f)
                        lineTo(w * 0.34f, h * 0.38f)
                        lineTo(w * 0.56f, h * 0.20f)
                        lineTo(w * 0.56f, h * 0.80f)
                        lineTo(w * 0.34f, h * 0.62f)
                        lineTo(w * 0.14f, h * 0.62f)
                        close()
                    }
                    drawPath(speaker, color = tint)
                    if (engine.soundEnabled) {
                        drawArc(
                            color = tint,
                            startAngle = -45f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(w * 0.50f, h * 0.28f),
                            size = Size(w * 0.30f, h * 0.44f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = tint,
                            startAngle = -50f,
                            sweepAngle = 100f,
                            useCenter = false,
                            topLeft = Offset(w * 0.54f, h * 0.16f),
                            size = Size(w * 0.42f, h * 0.68f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    } else {
                        drawLine(
                            color = Color(0xFFFF5C77),
                            start = Offset(w * 0.68f, h * 0.34f),
                            end = Offset(w * 0.92f, h * 0.66f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFFF5C77),
                            start = Offset(w * 0.92f, h * 0.34f),
                            end = Offset(w * 0.68f, h * 0.66f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            HudVectorButton(
                description = if (engine.hapticEnabled) "Disable haptics" else "Enable haptics",
                active = engine.hapticEnabled,
                accent = skin.headColor,
                onClick = { engine.toggleHaptic() }
            ) { tint ->
                Canvas(modifier = Modifier.size(17.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.30f, h * 0.14f),
                        size = Size(w * 0.40f, h * 0.72f),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    if (engine.hapticEnabled) {
                        drawLine(
                            color = tint,
                            start = Offset(w * 0.14f, h * 0.32f),
                            end = Offset(w * 0.14f, h * 0.68f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = tint,
                            start = Offset(w * 0.86f, h * 0.32f),
                            end = Offset(w * 0.86f, h * 0.68f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            color = Color(0xFFFF5C77),
                            start = Offset(w * 0.18f, h * 0.22f),
                            end = Offset(w * 0.82f, h * 0.78f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            HudVectorButton(
                description = if (engine.gameState == GameState.PLAYING) "Pause game" else "Play game",
                active = engine.gameState == GameState.PLAYING || engine.gameState == GameState.COUNTDOWN,
                accent = skin.headColor,
                onClick = {
                    if (engine.gameState == GameState.PLAYING || engine.gameState == GameState.COUNTDOWN) {
                        engine.pauseGame()
                    } else {
                        engine.startOrResume()
                    }
                }
            ) { tint ->
                Canvas(modifier = Modifier.size(16.dp)) {
                    val w = size.width
                    val h = size.height
                    if (engine.gameState == GameState.PLAYING || engine.gameState == GameState.COUNTDOWN) {
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(w * 0.20f, h * 0.16f),
                            size = Size(w * 0.22f, h * 0.68f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(w * 0.58f, h * 0.16f),
                            size = Size(w * 0.22f, h * 0.68f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    } else {
                        val tri = Path().apply {
                            moveTo(w * 0.26f, h * 0.16f)
                            lineTo(w * 0.84f, h * 0.50f)
                            lineTo(w * 0.26f, h * 0.84f)
                            close()
                        }
                        drawPath(tri, color = tint)
                    }
                }
            }
        }
    }
}

@Composable
private fun HudVectorButton(
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val tint = if (active) accent else Color(0xFFB3BFD9)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFF141926))
            .border(
                width = 1.dp,
                color = if (active) accent.copy(alpha = 0.48f) else Color(0xFF262D40),
                shape = CircleShape
            )
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon(tint)
    }
}

@Composable
private fun ScoreAndComboStrip(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    val comboScale by animateFloatAsState(
        targetValue = if (engine.comboCount > 1) 1.06f else 1f,
        animationSpec = tween(160),
        label = "comboScale"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatPillCard(
            modifier = Modifier.weight(1f),
            label = "SCORE",
            value = engine.score.toString(),
            valueColor = skin.headColor
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .scale(comboScale)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF121826))
                .border(
                    width = 1.dp,
                    color = when {
                        engine.activeEffectType != null -> engine.activeEffectType!!.color.copy(alpha = 0.7f)
                        engine.comboCount > 1 -> Color(0xFFFFD740).copy(alpha = 0.7f)
                        else -> Color(0xFF1F283D)
                    },
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val activeEffect = engine.activeEffectType
            if (activeEffect != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${engine.activeEffectRemainingSec.toInt() + 1}s",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeEffect.color.copy(alpha = 0.85f)
                    )
                    Text(
                        text = activeEffect.label.uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeEffect.color
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "COMBO",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7B88A8),
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "x${engine.comboCount}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (engine.comboCount > 1) Color(0xFFFFD740) else Color(0xFF9BA7C4)
                    )
                }
            }
        }

        StatPillCard(
            modifier = Modifier.weight(1f),
            label = "BEST",
            value = engine.highScore.toString(),
            valueColor = Color(0xFFFFD740)
        )
    }
}

@Composable
private fun StatPillCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121826))
            .border(1.dp, Color(0xFF1F283D), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7B88A8),
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
    }
}

@Composable
private fun LiveStatusProgressBar(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF151C2C))
    ) {
        val tick = engine.frameCounter
        if (tick < 0L) return@Canvas

        val effect = engine.activeEffectType
        if (effect != null && engine.activeEffectMaxSec > 0f) {
            val frac = (engine.activeEffectRemainingSec / engine.activeEffectMaxSec).coerceIn(0f, 1f)
            drawRoundRect(
                color = effect.color,
                size = Size(size.width * frac, size.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
        } else if (engine.comboCount > 1) {
            val frac = (engine.comboTimerSec / engine.comboWindowSec).coerceIn(0f, 1f)
            drawRoundRect(
                color = Color(0xFFFFD740),
                size = Size(size.width * frac, size.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
        } else if (engine.isBoosting) {
            drawRoundRect(
                color = skin.accentGlow,
                size = size,
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun GameArenaCanvas(engine: SnakeEngine) {
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 20.dp.toPx() } }

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val snakePath = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(engine.gameState) {
                if (engine.gameState != GameState.PLAYING && engine.gameState != GameState.COUNTDOWN) {
                    return@pointerInput
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var anchor = down.position
                    var pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) break
                        pointerId = change.id
                        val dx = change.position.x - anchor.x
                        val dy = change.position.y - anchor.y
                        if (abs(dx) >= swipeThresholdPx || abs(dy) >= swipeThresholdPx) {
                            val dir = if (abs(dx) > abs(dy)) {
                                if (dx > 0f) Direction.RIGHT else Direction.LEFT
                            } else {
                                if (dy > 0f) Direction.DOWN else Direction.UP
                            }
                            engine.queueDirection(dir)
                            anchor = change.position
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val frame = engine.frameCounter
        if (frame < 0L) return@Canvas

        val skin = engine.selectedSkin
        val tile = min(size.width / GRID_COLS, size.height / GRID_ROWS)
        val boardW = tile * GRID_COLS
        val boardH = tile * GRID_ROWS

        val shakeX = if (engine.screenShake > 0.2f) {
            (Random.nextFloat() * 2f - 1f) * engine.screenShake
        } else 0f
        val shakeY = if (engine.screenShake > 0.2f) {
            (Random.nextFloat() * 2f - 1f) * engine.screenShake
        } else 0f

        val ox = (size.width - boardW) / 2f + shakeX
        val oy = (size.height - boardH) / 2f + shakeY

        drawRoundRect(
            color = skin.boardBg,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(tile * 0.6f, tile * 0.6f)
        )

        val dotRadius = (tile * 0.055f).coerceAtLeast(1.2f)
        for (x in 1 until GRID_COLS) {
            val px = ox + x * tile
            for (y in 1 until GRID_ROWS) {
                drawCircle(
                    color = skin.gridLineColor,
                    radius = dotRadius,
                    center = Offset(px, oy + y * tile)
                )
            }
        }

        val borderColor = when {
            engine.hasShield -> PowerUpType.SHIELD.color
            engine.isBoosting -> skin.accentGlow
            engine.eatPulse > 0.05f -> lerp(skin.gridLineColor, skin.foodColor, engine.eatPulse)
            else -> skin.accentGlow.copy(alpha = 0.42f)
        }
        val borderStyle = if (engine.gameMode.wrapWalls) {
            Stroke(
                width = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(tile * 0.45f, tile * 0.35f), engine.elapsedSec * 30f)
            )
        } else {
            Stroke(width = if (engine.isBoosting || engine.hasShield) 4.5f else 2.5f)
        }
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(tile * 0.6f, tile * 0.6f),
            style = borderStyle
        )

        for (hazard in engine.hazards) {
            drawHazard(ox, oy, tile, hazard.x, hazard.y, engine.elapsedSec)
        }

        engine.portals?.let { pair ->
            drawPortal(ox, oy, tile, pair.a.x, pair.a.y, pair.colorA, engine.elapsedSec)
            drawPortal(ox, oy, tile, pair.b.x, pair.b.y, pair.colorB, -engine.elapsedSec)
        }

        drawFoodOrb(
            ox = ox,
            oy = oy,
            tile = tile,
            gx = engine.food.x,
            gy = engine.food.y,
            color = skin.foodColor,
            elapsed = engine.elapsedSec,
            magnetActive = engine.activeEffectType == PowerUpType.MAGNET
        )

        engine.spawnedPowerUp?.let { powerUp ->
            drawPowerUpOrb(
                ox = ox,
                oy = oy,
                tile = tile,
                gx = powerUp.pos.x,
                gy = powerUp.pos.y,
                type = powerUp.type,
                fracRemaining = (powerUp.remainingSec / powerUp.maxSec).coerceIn(0f, 1f),
                elapsed = engine.elapsedSec
            )
        }

        for (sw in engine.shockwaves) {
            val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = sw.color.copy(alpha = alpha * 0.65f),
                radius = sw.radius * tile,
                center = Offset(ox + sw.x * tile, oy + sw.y * tile),
                style = Stroke(width = tile * 0.14f * alpha + 1f)
            )
        }

        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = p.radius * tile * (0.4f + 0.6f * alpha),
                center = Offset(ox + p.x * tile, oy + p.y * tile)
            )
        }

        drawKineticSnake(
            engine = engine,
            skin = skin,
            ox = ox,
            oy = oy,
            tile = tile,
            path = snakePath
        )

        for (ft in engine.floatingTexts) {
            val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            textPaint.color = ft.color.copy(alpha = alpha).toArgb()
            textPaint.textSize = tile * 0.62f
            drawContext.canvas.nativeCanvas.drawText(
                ft.text,
                ox + ft.x * tile,
                oy + ft.y * tile,
                textPaint
            )
        }
    }
}

@Composable
private fun CountdownOverlay(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x5505070E))
            .clickable { engine.startOrResume(immediate = true) },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 5.dp.toPx()
                    drawCircle(
                        color = Color(0xFF1F283D),
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = skin.headColor,
                        startAngle = -90f,
                        sweepAngle = 360f * engine.countdownFraction,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = engine.countdownStep.toString(),
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = "GET READY · SWIPE TO GO",
                color = skin.headColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
        }
    }
}

private fun DrawScope.drawHazard(
    ox: Float,
    oy: Float,
    tile: Float,
    gx: Int,
    gy: Int,
    elapsed: Float
) {
    val cx = ox + (gx + 0.5f) * tile
    val cy = oy + (gy + 0.5f) * tile
    val pulse = 0.88f + 0.12f * sin(elapsed * 5f + gx + gy)
    val half = tile * 0.40f * pulse

    drawRoundRect(
        color = Color(0xFFFF1744).copy(alpha = 0.22f),
        topLeft = Offset(cx - tile * 0.48f, cy - tile * 0.48f),
        size = Size(tile * 0.96f, tile * 0.96f),
        cornerRadius = CornerRadius(tile * 0.24f, tile * 0.24f)
    )
    drawRoundRect(
        color = Color(0xFFFF1744),
        topLeft = Offset(cx - half, cy - half),
        size = Size(half * 2f, half * 2f),
        cornerRadius = CornerRadius(tile * 0.20f, tile * 0.20f),
        style = Stroke(width = tile * 0.10f)
    )
    drawLine(
        color = Color(0xFFFF8A80),
        start = Offset(cx - half * 0.45f, cy - half * 0.45f),
        end = Offset(cx + half * 0.45f, cy + half * 0.45f),
        strokeWidth = tile * 0.09f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFF8A80),
        start = Offset(cx + half * 0.45f, cy - half * 0.45f),
        end = Offset(cx - half * 0.45f, cy + half * 0.45f),
        strokeWidth = tile * 0.09f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPortal(
    ox: Float,
    oy: Float,
    tile: Float,
    gx: Int,
    gy: Int,
    color: Color,
    elapsed: Float
) {
    val center = Offset(ox + (gx + 0.5f) * tile, oy + (gy + 0.5f) * tile)
    val pulse = 0.88f + 0.12f * sin(elapsed * 4.5f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.45f), Color.Transparent),
            center = center,
            radius = tile * 0.85f
        ),
        radius = tile * 0.85f,
        center = center
    )

    val startAngle = (elapsed * 180f) % 360f
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = 240f,
        useCenter = false,
        topLeft = Offset(center.x - tile * 0.42f * pulse, center.y - tile * 0.42f * pulse),
        size = Size(tile * 0.84f * pulse, tile * 0.84f * pulse),
        style = Stroke(width = tile * 0.12f, cap = StrokeCap.Round)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = tile * 0.15f * pulse,
        center = center
    )
}

private fun DrawScope.drawFoodOrb(
    ox: Float,
    oy: Float,
    tile: Float,
    gx: Int,
    gy: Int,
    color: Color,
    elapsed: Float,
    magnetActive: Boolean
) {
    val center = Offset(ox + (gx + 0.5f) * tile, oy + (gy + 0.5f) * tile)
    val pulse = 1f + 0.12f * sin(elapsed * 6.5f)

    if (magnetActive) {
        val ringFrac = (elapsed * 1.6f) % 1f
        drawCircle(
            color = PowerUpType.MAGNET.color.copy(alpha = (1f - ringFrac) * 0.55f),
            radius = tile * (0.4f + ringFrac * 0.8f),
            center = center,
            style = Stroke(width = tile * 0.08f)
        )
    }

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.50f), Color.Transparent),
            center = center,
            radius = tile * 0.85f * pulse
        ),
        radius = tile * 0.85f * pulse,
        center = center
    )
    drawCircle(
        color = color,
        radius = tile * 0.36f * pulse,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.8f),
        radius = tile * 0.11f * pulse,
        center = Offset(center.x - tile * 0.11f, center.y - tile * 0.11f)
    )
}

private fun DrawScope.drawPowerUpOrb(
    ox: Float,
    oy: Float,
    tile: Float,
    gx: Int,
    gy: Int,
    type: PowerUpType,
    fracRemaining: Float,
    elapsed: Float
) {
    val center = Offset(ox + (gx + 0.5f) * tile, oy + (gy + 0.5f) * tile)
    val pulse = 1f + 0.10f * sin(elapsed * 7f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(type.color.copy(alpha = 0.45f), Color.Transparent),
            center = center,
            radius = tile * 0.9f
        ),
        radius = tile * 0.9f,
        center = center
    )

    drawArc(
        color = type.color,
        startAngle = -90f,
        sweepAngle = 360f * fracRemaining,
        useCenter = false,
        topLeft = Offset(center.x - tile * 0.45f, center.y - tile * 0.45f),
        size = Size(tile * 0.90f, tile * 0.90f),
        style = Stroke(width = tile * 0.10f, cap = StrokeCap.Round)
    )

    when (type) {
        PowerUpType.GOLDEN_STAR -> {
            val rOuter = tile * 0.28f * pulse
            val rInner = tile * 0.13f * pulse
            val star = Path()
            for (i in 0 until 10) {
                val angle = (-90.0 + i * 36.0) * PI / 180.0
                val r = if (i % 2 == 0) rOuter else rInner
                val px = center.x + (cos(angle) * r).toFloat()
                val py = center.y + (sin(angle) * r).toFloat()
                if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
            }
            star.close()
            drawPath(star, color = type.color)
        }
        PowerUpType.SHIELD -> {
            val s = tile * 0.25f * pulse
            val shield = Path().apply {
                moveTo(center.x, center.y - s)
                lineTo(center.x + s * 0.85f, center.y - s * 0.45f)
                lineTo(center.x + s * 0.7f, center.y + s * 0.35f)
                lineTo(center.x, center.y + s)
                lineTo(center.x - s * 0.7f, center.y + s * 0.35f)
                lineTo(center.x - s * 0.85f, center.y - s * 0.45f)
                close()
            }
            drawPath(shield, color = type.color)
        }
        PowerUpType.CHRONO -> {
            drawCircle(
                color = type.color,
                radius = tile * 0.24f * pulse,
                center = center,
                style = Stroke(width = tile * 0.08f)
            )
            drawLine(
                color = Color.White,
                start = center,
                end = Offset(center.x, center.y - tile * 0.15f),
                strokeWidth = tile * 0.07f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = center,
                end = Offset(center.x + tile * 0.12f, center.y + tile * 0.06f),
                strokeWidth = tile * 0.07f,
                cap = StrokeCap.Round
            )
        }
        PowerUpType.MAGNET -> {
            drawArc(
                color = type.color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - tile * 0.20f, center.y - tile * 0.20f),
                size = Size(tile * 0.40f, tile * 0.40f),
                style = Stroke(width = tile * 0.11f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawKineticSnake(
    engine: SnakeEngine,
    skin: SnakeSkin,
    ox: Float,
    oy: Float,
    tile: Float,
    path: Path
) {
    val count = engine.snake.size
    if (count == 0) return

    val points = ArrayList<Offset>(count)
    for (i in 0 until count) {
        val (gx, gy) = engine.interpolatedSegment(i)
        points.add(Offset(ox + gx * tile, oy + gy * tile))
    }

    val invulnBlink = engine.invulnTimerSec > 0f && ((engine.elapsedSec * 16f).toInt() % 2 == 0)

    for (i in count - 1 downTo 1) {
        val frac = i.toFloat() / (count - 1).coerceAtLeast(1)
        val segColor = lerp(skin.bodyStartColor, skin.bodyEndColor, frac)
        val displayColor = if (invulnBlink) lerp(segColor, Color.White, 0.55f) else segColor
        val radius = tile * (0.40f - 0.17f * frac)

        val curr = points[i]
        val next = points[i - 1]
        val dist = hypot(next.x - curr.x, next.y - curr.y)

        if (dist <= tile * 1.75f) {
            drawLine(
                color = displayColor,
                start = curr,
                end = next,
                strokeWidth = radius * 2f,
                cap = StrokeCap.Round
            )
        } else {
            drawCircle(
                color = displayColor,
                radius = radius,
                center = curr
            )
        }
    }

    val headCenter = points[0]
    val headRadius = tile * (0.45f + 0.06f * engine.eatPulse)
    val headGlowColor = if (engine.hasShield) PowerUpType.SHIELD.color else skin.accentGlow

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(headGlowColor.copy(alpha = if (engine.isBoosting) 0.55f else 0.30f), Color.Transparent),
            center = headCenter,
            radius = tile * 1.05f
        ),
        radius = tile * 1.05f,
        center = headCenter
    )

    if (engine.hasShield) {
        drawCircle(
            color = PowerUpType.SHIELD.color.copy(alpha = 0.75f),
            radius = headRadius + tile * 0.13f,
            center = headCenter,
            style = Stroke(width = tile * 0.08f)
        )
    }

    val foodCenter = Offset(ox + (engine.food.x + 0.5f) * tile, oy + (engine.food.y + 0.5f) * tile)
    val distToFood = hypot(foodCenter.x - headCenter.x, foodCenter.y - headCenter.y)
    val flickWave = sin(engine.elapsedSec * 12f)
    val dirX = engine.direction.dx.toFloat()
    val dirY = engine.direction.dy.toFloat()
    val perpX = -dirY

    if (distToFood < tile * 4.5f || flickWave > 0.72f) {
        val extend = headRadius + tile * (0.24f + 0.12f * abs(flickWave))
        val tip = Offset(headCenter.x + dirX * extend, headCenter.y + dirY * extend)
        val base = Offset(headCenter.x + dirX * headRadius * 0.7f, headCenter.y + dirY * headRadius * 0.7f)

        path.reset()
        path.moveTo(base.x, base.y)
        path.lineTo(tip.x, tip.y)
        path.moveTo(tip.x, tip.y)
        path.lineTo(tip.x + (dirX * 0.12f + perpX * 0.12f) * tile, tip.y + (dirY * 0.12f + dirX * 0.12f) * tile)
        path.moveTo(tip.x, tip.y)
        path.lineTo(tip.x + (dirX * 0.12f - perpX * 0.12f) * tile, tip.y + (dirY * 0.12f - dirX * 0.12f) * tile)
        drawPath(
            path = path,
            color = Color(0xFFFF3D71),
            style = Stroke(width = tile * 0.06f, cap = StrokeCap.Round)
        )
    }

    val headColor = if (invulnBlink) Color.White else skin.headColor
    drawCircle(
        color = headColor,
        radius = headRadius,
        center = headCenter
    )

    val eyeForward = headRadius * 0.34f
    val eyeSpread = headRadius * 0.48f
    val leftEye = Offset(
        headCenter.x + dirX * eyeForward + perpX * eyeSpread,
        headCenter.y + dirY * eyeForward + dirX * eyeSpread
    )
    val rightEye = Offset(
        headCenter.x + dirX * eyeForward - perpX * eyeSpread,
        headCenter.y + dirY * eyeForward - dirX * eyeSpread
    )

    val lookDist = distToFood.coerceAtLeast(1f)
    val pupilShiftX = ((foodCenter.x - headCenter.x) / lookDist) * headRadius * 0.09f
    val pupilShiftY = ((foodCenter.y - headCenter.y) / lookDist) * headRadius * 0.09f
    val eyeRadius = headRadius * 0.25f
    val pupilRadius = headRadius * 0.13f

    drawCircle(Color.White, radius = eyeRadius, center = leftEye)
    drawCircle(Color.White, radius = eyeRadius, center = rightEye)
    drawCircle(
        color = Color(0xFF0A0E17),
        radius = pupilRadius,
        center = Offset(leftEye.x + pupilShiftX, leftEye.y + pupilShiftY)
    )
    drawCircle(
        color = Color(0xFF0A0E17),
        radius = pupilRadius,
        center = Offset(rightEye.x + pupilShiftX, rightEye.y + pupilShiftY)
    )
}

@Composable
private fun BottomControlDock(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    if (engine.controlScheme == ControlScheme.DPAD) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HoldBoostButton(
                    isBoosting = engine.isBoosting,
                    accent = skin.accentGlow,
                    onBoostChange = { engine.setBoost(it) },
                    modifier = Modifier.width(124.dp)
                )
                ControlToggleChip(
                    current = engine.controlScheme,
                    accent = skin.headColor,
                    onClick = { engine.toggleControlScheme() }
                )
            }

            InstantDPad(
                accent = skin.headColor,
                onDirectionDown = { engine.queueDirection(it) }
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HoldBoostButton(
                isBoosting = engine.isBoosting,
                accent = skin.accentGlow,
                onBoostChange = { engine.setBoost(it) },
                modifier = Modifier.weight(1f)
            )

            ControlToggleChip(
                current = engine.controlScheme,
                accent = skin.headColor,
                onClick = { engine.toggleControlScheme() }
            )
        }
    }
}

@Composable
private fun HoldBoostButton(
    isBoosting: Boolean,
    accent: Color,
    onBoostChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed || isBoosting) 0.97f else 1f,
        animationSpec = tween(90),
        label = "boostScale"
    )
    val active = pressed || isBoosting
    Row(
        modifier = modifier
            .scale(scale)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else Color(0xFF141A29))
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) accent else Color(0xFF242E47),
                shape = RoundedCornerShape(14.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onBoostChange(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        pressed = false
                        onBoostChange(false)
                    }
                }
            }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(15.dp)) {
            val w = size.width
            val h = size.height
            val bolt = Path().apply {
                moveTo(w * 0.58f, h * 0.06f)
                lineTo(w * 0.16f, h * 0.56f)
                lineTo(w * 0.48f, h * 0.56f)
                lineTo(w * 0.40f, h * 0.94f)
                lineTo(w * 0.84f, h * 0.42f)
                lineTo(w * 0.52f, h * 0.42f)
                close()
            }
            drawPath(bolt, color = if (active) accent else Color(0xFFC8D3ED))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isBoosting) "BOOST 1.5x" else "HOLD BOOST",
            color = if (active) accent else Color(0xFFC8D3ED),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp
        )
    }
}

@Composable
private fun ControlToggleChip(
    current: ControlScheme,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141A29))
            .border(1.dp, Color(0xFF242E47), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Canvas(modifier = Modifier.size(15.dp)) {
            val w = size.width
            val h = size.height
            if (current == ControlScheme.SWIPE) {
                // D-Pad plus icon
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.36f, h * 0.08f),
                    size = Size(w * 0.28f, h * 0.84f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.08f, h * 0.36f),
                    size = Size(w * 0.84f, h * 0.28f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            } else {
                // Swipe horizontal arrows
                drawLine(
                    color = accent,
                    start = Offset(w * 0.14f, h * 0.50f),
                    end = Offset(w * 0.86f, h * 0.50f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val arrow = Path().apply {
                    moveTo(w * 0.64f, h * 0.26f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.64f, h * 0.74f)
                }
                drawPath(
                    arrow,
                    color = accent,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        Text(
            text = if (current == ControlScheme.SWIPE) "D-PAD" else "SWIPE",
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun InstantDPad(
    accent: Color,
    onDirectionDown: (Direction) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DPadKey(symbol = "▲", accent = accent) { onDirectionDown(Direction.UP) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DPadKey(symbol = "◀", accent = accent) { onDirectionDown(Direction.LEFT) }
            DPadKey(symbol = "▶", accent = accent) { onDirectionDown(Direction.RIGHT) }
        }
        DPadKey(symbol = "▼", accent = accent) { onDirectionDown(Direction.DOWN) }
    }
}

@Composable
private fun DPadKey(
    symbol: String,
    accent: Color,
    onPressDown: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(70),
        label = "dpadKeyScale"
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .size(48.dp)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.25f) else Color(0xFF161D2E))
            .border(
                width = if (pressed) 1.5.dp else 1.dp,
                color = if (pressed) accent else accent.copy(alpha = 0.35f),
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressDown()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (pressed) accent else Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GameOverlay(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xD805070E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (engine.gameState) {
                GameState.IDLE -> {
                    Text(
                        text = "SNAKE GAME FINAL",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "60/120 FPS · Portals · Combos · Power-Ups",
                        color = skin.headColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                GameState.PAUSED -> {
                    Text(
                        text = "GAME PAUSED",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                }
                GameState.GAME_OVER -> {
                    if (engine.isNewHighScore) {
                        Surface(
                            color = Color(0xFFFFD740).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.border(
                                1.dp,
                                Color(0xFFFFD740),
                                RoundedCornerShape(20.dp)
                            )
                        ) {
                            Text(
                                text = "NEW HIGH SCORE",
                                color = Color(0xFFFFD740),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "GAME OVER",
                        color = Color(0xFFFF4D6D),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatPillCard(
                            modifier = Modifier.weight(1f),
                            label = "SCORE",
                            value = engine.score.toString(),
                            valueColor = skin.headColor
                        )
                        StatPillCard(
                            modifier = Modifier.weight(1f),
                            label = "FOOD",
                            value = engine.foodEaten.toString(),
                            valueColor = Color.White
                        )
                        StatPillCard(
                            modifier = Modifier.weight(1f),
                            label = "MAX COMBO",
                            value = "x${engine.maxComboThisRun}",
                            valueColor = Color(0xFFFFD740)
                        )
                    }
                }
                GameState.PLAYING, GameState.COUNTDOWN -> Unit
            }

            ModeSelectorRow(engine = engine)

            SkinSelectorRow(engine = engine)

            Button(
                onClick = { engine.startOrResume() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = skin.headColor,
                    contentColor = Color(0xFF060911)
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when (engine.gameState) {
                        GameState.IDLE -> "PLAY NOW"
                        GameState.PAUSED -> "RESUME"
                        GameState.GAME_OVER -> "PLAY AGAIN"
                        GameState.PLAYING, GameState.COUNTDOWN -> ""
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }

            if (engine.gameState == GameState.PAUSED) {
                Button(
                    onClick = { engine.restartGame() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1A2236),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("RESTART RUN", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorRow(engine: SnakeEngine) {
    val skin = engine.selectedSkin
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GameMode.entries.forEach { mode ->
                val selected = mode == engine.gameMode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) skin.headColor.copy(alpha = 0.16f) else Color(0xFF121826))
                        .border(
                            width = 1.dp,
                            color = if (selected) skin.headColor else Color(0xFF212B42),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { engine.selectMode(mode) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mode.title,
                        color = if (selected) skin.headColor else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = mode.badge,
                        color = Color(0xFF8C9AB8),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Text(
            text = engine.gameMode.description,
            color = Color(0xFF98A6C7),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SkinSelectorRow(engine: SnakeEngine) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(SKINS, key = { it.id }) { skin: SnakeSkin ->
            val selected = skin.id == engine.selectedSkin.id
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) skin.headColor.copy(alpha = 0.18f) else Color(0xFF121826))
                    .border(
                        width = 1.dp,
                        color = if (selected) skin.headColor else Color(0xFF212B42),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { engine.selectSkin(skin) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    drawCircle(
                        brush = Brush.linearGradient(listOf(skin.headColor, skin.bodyEndColor))
                    )
                }
                Text(
                    text = skin.name,
                    color = if (selected) skin.headColor else Color(0xFFB3BFD9),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun InfoAndStatsDialog(
    engine: SnakeEngine,
    onDismiss: () -> Unit
) {
    val skin = engine.selectedSkin
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E1422))
                .border(1.dp, skin.headColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "HOW TO PLAY & STATS",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )

            // Lifetime Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPillCard(
                    modifier = Modifier.weight(1f),
                    label = "RUNS",
                    value = engine.gamesPlayed.toString(),
                    valueColor = Color.White
                )
                StatPillCard(
                    modifier = Modifier.weight(1f),
                    label = "TOTAL FOOD",
                    value = engine.totalFoodEaten.toString(),
                    valueColor = skin.headColor
                )
                StatPillCard(
                    modifier = Modifier.weight(1f),
                    label = "BEST COMBO",
                    value = "x${engine.bestComboAllTime}",
                    valueColor = Color(0xFFFFD740)
                )
            }

            // Legend items
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendRow(
                    title = "Swipe or Instant D-Pad",
                    detail = "Swipe smoothly without lifting your finger, or switch to D-Pad.",
                    accent = skin.headColor
                )
                LegendRow(
                    title = "Hold Boost (1.5x)",
                    detail = "Hold Boost for turbo speed and 1.5x points per food orb.",
                    accent = skin.accentGlow
                )
                LegendRow(
                    title = "Warp Portals",
                    detail = "Enter a glowing cyan/pink portal ring to warp across the arena.",
                    accent = Color(0xFF00E5FF)
                )
                LegendRow(
                    title = "Star Orb (+35 / +60)",
                    detail = "Awards bonus points and refreshes your combo multiplier window.",
                    accent = PowerUpType.GOLDEN_STAR.color
                )
                LegendRow(
                    title = "Shield Orb (10s)",
                    detail = "Absorbs one fatal wall, hazard, or self collision.",
                    accent = PowerUpType.SHIELD.color
                )
                LegendRow(
                    title = "Slow-Mo & Magnet Orbs",
                    detail = "Slows down tick speed or pulls nearby food toward your snake.",
                    accent = PowerUpType.MAGNET.color
                )
            }

            // Offline privacy notice
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF141B2D))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Snake Game Final v${BuildConfig.VERSION_NAME}\n100% offline · No ads · No analytics or personal data collected.",
                    color = Color(0xFF8FA0C4),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = skin.headColor,
                    contentColor = Color(0xFF060911)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("CLOSE", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
private fun LegendRow(
    title: String,
    detail: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                color = Color(0xFF96A5C7),
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}
