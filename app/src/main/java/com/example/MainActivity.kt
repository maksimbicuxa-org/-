package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.game.model.GamePhase
import com.example.game.ui.AtmosphericOverlay
import com.example.game.ui.CutsceneOverlay
import com.example.game.ui.EndScreenOverlay
import com.example.game.ui.GameplayHud
import com.example.game.ui.MainMenuScreen
import com.example.game.ui.PauseOverlay
import com.example.game.ui.SettingsOverlay
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            MyApplicationTheme {
                val state by gameViewModel.hudState.collectAsStateWithLifecycle()
                val settingsOpen by gameViewModel.settingsOpen.collectAsStateWithLifecycle()
                val lockerSlit by gameViewModel.lockerSlitAlpha.collectAsStateWithLifecycle()

                BackHandler(enabled = state.phase != GamePhase.MENU || settingsOpen) {
                    when {
                        settingsOpen -> gameViewModel.openSettings(false)
                        state.phase == GamePhase.CUTSCENE -> gameViewModel.skipCutscene()
                        state.phase == GamePhase.PLAYING -> gameViewModel.pause()
                        state.phase == GamePhase.PAUSED -> gameViewModel.resume()
                        state.phase == GamePhase.CAUGHT || state.phase == GamePhase.ESCAPED -> gameViewModel.returnToMenu()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Always-live OpenGL ES 2.0 3D Factory #13 World
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(gameViewModel.renderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                            }
                        }
                    )

                    // Atmospheric vignette, danger pulse, locker slits, flash surge
                    if (state.phase != GamePhase.MENU) {
                        AtmosphericOverlay(
                            dangerLevel = state.dangerLevel,
                            flashAlpha = state.flashAlpha,
                            lockerSlitAlpha = lockerSlit
                        )
                    }

                    // Active screen overlay
                    when (state.phase) {
                        GamePhase.MENU -> MainMenuScreen(
                            bestTimeSeconds = state.bestTimeSeconds,
                            onStartCutscene = { gameViewModel.startWithCutscene() },
                            onStartDirect = { gameViewModel.startDirectPlay() },
                            onOpenSettings = { gameViewModel.openSettings(true) }
                        )
                        GamePhase.CUTSCENE -> CutsceneOverlay(
                            state = state,
                            onSkip = { gameViewModel.skipCutscene() }
                        )
                        GamePhase.PLAYING -> GameplayHud(
                            state = state,
                            onMoveChange = { fwd, str -> gameViewModel.setMovement(fwd, str) },
                            onLookDelta = { dx, dy -> gameViewModel.addLook(dx, dy) },
                            onSprintChange = { gameViewModel.setSprint(it) },
                            onToggleCrouch = { gameViewModel.toggleCrouch() },
                            onToggleFlashlight = { gameViewModel.toggleFlashlight() },
                            onToggleTracker = { gameViewModel.toggleTracker() },
                            onInteract = { gameViewModel.interact() },
                            onShout = { gameViewModel.shout() },
                            onPause = { gameViewModel.pause() }
                        )
                        GamePhase.PAUSED -> PauseOverlay(
                            onResume = { gameViewModel.resume() },
                            onSettings = { gameViewModel.openSettings(true) },
                            onRestart = { gameViewModel.startDirectPlay() },
                            onMenu = { gameViewModel.returnToMenu() }
                        )
                        GamePhase.CAUGHT -> EndScreenOverlay(
                            escaped = false,
                            state = state,
                            onRestart = { gameViewModel.startDirectPlay() },
                            onMenu = { gameViewModel.returnToMenu() }
                        )
                        GamePhase.ESCAPED -> EndScreenOverlay(
                            escaped = true,
                            state = state,
                            onRestart = { gameViewModel.startWithCutscene() },
                            onMenu = { gameViewModel.returnToMenu() }
                        )
                    }

                    if (settingsOpen) {
                        SettingsOverlay(
                            settings = state.settings,
                            onChange = { gameViewModel.updateSettings(it) },
                            onClose = { gameViewModel.openSettings(false) }
                        )
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        hideSystemBars()
    }

    override fun onPause() {
        glView?.onPause()
        gameViewModel.pause()
        super.onPause()
    }
}
