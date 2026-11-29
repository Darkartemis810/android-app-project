package com.example.myapplication.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset

const val GRID_COLS = 16
const val GRID_ROWS = 22

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: Direction): Boolean =
        (dx + other.dx == 0) && (dy + other.dy == 0)
}

enum class GameState {
    IDLE, COUNTDOWN, PLAYING, PAUSED, GAME_OVER
}

enum class ControlScheme(val label: String) {
    SWIPE("Swipe"),
    DPAD("D-Pad")
}

enum class GameMode(
    val title: String,
    val badge: String,
    val description: String,
    val baseTickMs: Float,
    val minTickMs: Float,
    val wrapWalls: Boolean,
    val portalsEnabled: Boolean,
    val hazardsEnabled: Boolean
) {
    ARCADE(
        title = "Arcade",
        badge = "PORTALS",
        description = "Combo chains, power-up orbs & warp portals",
        baseTickMs = 135f,
        minTickMs = 68f,
        wrapWalls = false,
        portalsEnabled = true,
        hazardsEnabled = false
    ),
    ZEN(
        title = "Zen",
        badge = "WRAP",
        description = "Borderless wrap-around walls & chill flow",
        baseTickMs = 145f,
        minTickMs = 82f,
        wrapWalls = true,
        portalsEnabled = false,
        hazardsEnabled = false
    ),
    BLITZ(
        title = "Blitz",
        badge = "2X PTS",
        description = "High speed, shifting neon blocks & double score",
        baseTickMs = 108f,
        minTickMs = 56f,
        wrapWalls = false,
        portalsEnabled = true,
        hazardsEnabled = true
    )
}

enum class PowerUpType(
    val label: String,
    val symbol: String,
    val color: Color,
    val durationSec: Float
) {
    GOLDEN_STAR("Star", "★", Color(0xFFFFD740), 0f),
    SHIELD("Shield", "🛡", Color(0xFF40C4FF), 10f),
    CHRONO("Slow-Mo", "⏳", Color(0xFFB388FF), 6f),
    MAGNET("Magnet", "🧲", Color(0xFFFF6E40), 7f)
}

data class SnakeSkin(
    val id: String,
    val name: String,
    val badge: String,
    val headColor: Color,
    val bodyStartColor: Color,
    val bodyEndColor: Color,
    val foodColor: Color,
    val accentGlow: Color,
    val boardBg: Color,
    val boardOuterBg: Color,
    val gridLineColor: Color
)

val SKINS: List<SnakeSkin> = listOf(
    SnakeSkin(
        id = "cyber",
        name = "Cyber Neon",
        badge = "⚡",
        headColor = Color(0xFF00F5D4),
        bodyStartColor = Color(0xFF00BBF9),
        bodyEndColor = Color(0xFF3A0CA3),
        foodColor = Color(0xFFFF2A85),
        accentGlow = Color(0xFF00F5D4),
        boardBg = Color(0xFF090E1A),
        boardOuterBg = Color(0xFF05070E),
        gridLineColor = Color(0xFF131D33)
    ),
    SnakeSkin(
        id = "emerald",
        name = "Emerald Viper",
        badge = "🐍",
        headColor = Color(0xFF69F0AE),
        bodyStartColor = Color(0xFF00E676),
        bodyEndColor = Color(0xFF00695C),
        foodColor = Color(0xFFFF5252),
        accentGlow = Color(0xFF69F0AE),
        boardBg = Color(0xFF081410),
        boardOuterBg = Color(0xFF040A08),
        gridLineColor = Color(0xFF132A21)
    ),
    SnakeSkin(
        id = "dragon",
        name = "Dragon Gold",
        badge = "👑",
        headColor = Color(0xFFFFD740),
        bodyStartColor = Color(0xFFFF9100),
        bodyEndColor = Color(0xFFD50000),
        foodColor = Color(0xFFE040FB),
        accentGlow = Color(0xFFFFD740),
        boardBg = Color(0xFF160E09),
        boardOuterBg = Color(0xFF0B0705),
        gridLineColor = Color(0xFF2B1B12)
    ),
    SnakeSkin(
        id = "cosmic",
        name = "Cosmic Void",
        badge = "🌌",
        headColor = Color(0xFFEA80FC),
        bodyStartColor = Color(0xFF9C27B0),
        bodyEndColor = Color(0xFF311B92),
        foodColor = Color(0xFF1DE9B6),
        accentGlow = Color(0xFFEA80FC),
        boardBg = Color(0xFF11091C),
        boardOuterBg = Color(0xFF08040F),
        gridLineColor = Color(0xFF231338)
    ),
    SnakeSkin(
        id = "lava",
        name = "Molten Core",
        badge = "🔥",
        headColor = Color(0xFFFFFF00),
        bodyStartColor = Color(0xFFFF6D00),
        bodyEndColor = Color(0xFFB71C1C),
        foodColor = Color(0xFF00E5FF),
        accentGlow = Color(0xFFFF6D00),
        boardBg = Color(0xFF170908),
        boardOuterBg = Color(0xFF0B0404),
        gridLineColor = Color(0xFF2D1210)
    )
)

data class PortalPair(
    val a: IntOffset,
    val b: IntOffset,
    val colorA: Color = Color(0xFF00E5FF),
    val colorB: Color = Color(0xFFFF4081)
)

data class SpawnedPowerUp(
    val pos: IntOffset,
    val type: PowerUpType,
    var remainingSec: Float,
    val maxSec: Float = 8.5f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var radius: Float,
    var color: Color
)

data class Shockwave(
    var x: Float,
    var y: Float,
    var radius: Float,
    var maxRadius: Float,
    var life: Float,
    var maxLife: Float,
    var color: Color
)

data class FloatingText(
    var x: Float,
    var y: Float,
    var text: String,
    var color: Color,
    var life: Float,
    var maxLife: Float
)
