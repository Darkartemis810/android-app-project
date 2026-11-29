package com.example.myapplication.game

import android.content.Context
import android.content.SharedPreferences

interface GamePreferences {
    fun getHighScore(mode: GameMode): Int
    fun saveHighScore(mode: GameMode, score: Int)
    fun getBestCombo(): Int
    fun saveBestCombo(combo: Int)
    fun getGamesPlayed(): Int
    fun incrementGamesPlayed(): Int
    fun getTotalFoodEaten(): Int
    fun addFoodEaten(delta: Int): Int
    fun getSelectedSkinId(): String
    fun saveSelectedSkinId(skinId: String)
    fun getSelectedMode(): GameMode
    fun saveSelectedMode(mode: GameMode)
    fun getControlScheme(): ControlScheme
    fun saveControlScheme(scheme: ControlScheme)
    fun isSoundEnabled(): Boolean
    fun setSoundEnabled(enabled: Boolean)
    fun isHapticEnabled(): Boolean
    fun setHapticEnabled(enabled: Boolean)
}

class GameStorage(context: Context) : GamePreferences {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("snake_game_final_prefs", Context.MODE_PRIVATE)

    override fun getHighScore(mode: GameMode): Int =
        prefs.getInt("high_score_${mode.name}", 0)

    override fun saveHighScore(mode: GameMode, score: Int) {
        prefs.edit().putInt("high_score_${mode.name}", score).apply()
    }

    override fun getBestCombo(): Int =
        prefs.getInt("best_combo", 1)

    override fun saveBestCombo(combo: Int) {
        if (combo > getBestCombo()) {
            prefs.edit().putInt("best_combo", combo).apply()
        }
    }

    override fun getGamesPlayed(): Int =
        prefs.getInt("games_played", 0)

    override fun incrementGamesPlayed(): Int {
        val next = getGamesPlayed() + 1
        prefs.edit().putInt("games_played", next).apply()
        return next
    }

    override fun getTotalFoodEaten(): Int =
        prefs.getInt("total_food_eaten", 0)

    override fun addFoodEaten(delta: Int): Int {
        val next = getTotalFoodEaten() + delta
        prefs.edit().putInt("total_food_eaten", next).apply()
        return next
    }

    override fun getSelectedSkinId(): String =
        prefs.getString("selected_skin", SKINS.first().id) ?: SKINS.first().id

    override fun saveSelectedSkinId(skinId: String) {
        prefs.edit().putString("selected_skin", skinId).apply()
    }

    override fun getSelectedMode(): GameMode {
        val name = prefs.getString("selected_mode", GameMode.ARCADE.name)
        return GameMode.entries.firstOrNull { it.name == name } ?: GameMode.ARCADE
    }

    override fun saveSelectedMode(mode: GameMode) {
        prefs.edit().putString("selected_mode", mode.name).apply()
    }

    override fun getControlScheme(): ControlScheme {
        val name = prefs.getString("control_scheme", ControlScheme.SWIPE.name)
        return ControlScheme.entries.firstOrNull { it.name == name } ?: ControlScheme.SWIPE
    }

    override fun saveControlScheme(scheme: ControlScheme) {
        prefs.edit().putString("control_scheme", scheme.name).apply()
    }

    override fun isSoundEnabled(): Boolean =
        prefs.getBoolean("sound_enabled", true)

    override fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    override fun isHapticEnabled(): Boolean =
        prefs.getBoolean("haptic_enabled", true)

    override fun setHapticEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("haptic_enabled", enabled).apply()
    }
}
