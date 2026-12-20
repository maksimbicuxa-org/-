package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.ProceduralHorrorAudio
import com.example.game.engine.FactoryGlRenderer
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.world.FactoryMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("factory13_prefs", Context.MODE_PRIVATE)
    val map = FactoryMap()
    val audio = ProceduralHorrorAudio()

    private val _hudState = MutableStateFlow(GameHudState(settings = loadSettings(), bestTimeSeconds = loadBestTime()))
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private val _lockerSlitAlpha = MutableStateFlow(0f)
    val lockerSlitAlpha: StateFlow<Float> = _lockerSlitAlpha.asStateFlow()

    val renderer: FactoryGlRenderer = FactoryGlRenderer(
        map = map,
        audio = audio,
        onHudUpdate = { state ->
            _hudState.value = state
            _lockerSlitAlpha.value = renderer.getLockerSlitAlpha()
            if (state.phase == GamePhase.ESCAPED && state.bestTimeSeconds != null) {
                saveBestTime(state.bestTimeSeconds)
            }
        },
        onHapticPulse = { ms -> vibrate(ms) }
    ).also {
        it.updateSettings(_hudState.value.settings)
        it.setBestTime(_hudState.value.bestTimeSeconds)
    }

    init {
        audio.start()
    }

    private fun loadSettings(): GameSettings {
        val qName = prefs.getString("quality", GraphicsQuality.HIGH.name) ?: GraphicsQuality.HIGH.name
        val quality = GraphicsQuality.entries.firstOrNull { it.name == qName } ?: GraphicsQuality.HIGH
        return GameSettings(
            quality = quality,
            exposure = prefs.getFloat("exposure", 1.28f),
            volume = prefs.getFloat("volume", 0.8f),
            lookSensitivity = prefs.getFloat("sens", 1.0f),
            showTracker = prefs.getBoolean("tracker", true),
            showSubtitles = prefs.getBoolean("subtitles", true),
            invertY = prefs.getBoolean("invert_y", false)
        )
    }

    private fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putString("quality", s.quality.name)
            .putFloat("exposure", s.exposure)
            .putFloat("volume", s.volume)
            .putFloat("sens", s.lookSensitivity)
            .putBoolean("tracker", s.showTracker)
            .putBoolean("subtitles", s.showSubtitles)
            .putBoolean("invert_y", s.invertY)
            .apply()
    }

    private fun loadBestTime(): Int? {
        val v = prefs.getInt("best_time", -1)
        return if (v >= 0) v else null
    }

    private fun saveBestTime(sec: Int) {
        val prev = loadBestTime()
        if (prev == null || sec < prev) {
            prefs.edit().putInt("best_time", sec).apply()
        }
    }

    fun updateSettings(s: GameSettings) {
        saveSettings(s)
        renderer.updateSettings(s)
        _hudState.value = _hudState.value.copy(settings = s, trackerOpen = s.showTracker)
    }

    fun openSettings(open: Boolean) {
        _settingsOpen.value = open
    }

    fun startWithCutscene() {
        _settingsOpen.value = false
        renderer.startCutscene()
    }

    fun startDirectPlay() {
        _settingsOpen.value = false
        renderer.startDirectPlay()
    }

    fun skipCutscene() = renderer.skipCutsceneToPlay()
    fun pause() = renderer.pauseGame()
    fun resume() = renderer.resumeGame()
    fun returnToMenu() {
        _settingsOpen.value = false
        renderer.returnToMenu()
    }

    fun setMovement(forward: Float, strafe: Float) {
        renderer.moveForward = forward
        renderer.moveStrafe = strafe
    }

    fun addLook(dx: Float, dy: Float) = renderer.addLookDelta(dx, dy)
    fun setSprint(held: Boolean) = renderer.setSprint(held)
    fun toggleCrouch() = renderer.toggleCrouch()
    fun toggleFlashlight() = renderer.toggleFlashlight()
    fun toggleTracker() = renderer.toggleTracker()
    fun interact() = renderer.triggerInteract()
    fun shout() = renderer.triggerShout()

    private fun vibrate(ms: Long) {
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(ms)
                }
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        audio.stop()
        super.onCleared()
    }
}
