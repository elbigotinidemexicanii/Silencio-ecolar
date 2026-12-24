package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.data.GameScreen
import com.example.game.GameViewModel
import com.example.ui.ChapterSelectScreen
import com.example.ui.GameplayHudOverlay
import com.example.ui.IntroStoryScreen
import com.example.ui.JumpScareScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SettingsScreen
import com.example.ui.SmartphoneOverlay
import com.example.ui.StoryArchiveScreen
import com.example.ui.VictoryScreen
import com.example.ui.theme.SilencioEscolarTheme
import com.example.ui.theme.VoidNight
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()
    private var glSurfaceView: GLSurfaceView? = null

    // Hardware keyboard held key states
    private val pressedKeys = mutableSetOf<Int>()
    private var lastMouseX: Float? = null
    private var lastMouseY: Float? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI or ViewModel/Firebase access
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge immersive landscape setup
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            SilencioEscolarTheme {
                SilencioEscolarApp(
                    viewModel = gameViewModel,
                    onGlViewCreated = { glSurfaceView = it }
                )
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
        hideSystemBars()
        glSurfaceView?.onResume()
        gameViewModel.onResumeLifecycle()
    }

    override fun onPause() {
        gameViewModel.onPauseLifecycle()
        glSurfaceView?.onPause()
        super.onPause()
    }

    // === KEYBOARD & GAMEPAD INPUT (Bluetooth / USB OTG) ===
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameViewModel.screen.value != GameScreen.GAMEPLAY) {
            return super.onKeyDown(keyCode, event)
        }
        val wasDown = !pressedKeys.add(keyCode)
        syncKeyboardMovement()

        if (!wasDown) {
            when (keyCode) {
                KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                    gameViewModel.interact(); return true
                }
                KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_B -> {
                    gameViewModel.toggleCrouch(); return true
                }
                KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_BUTTON_X -> {
                    gameViewModel.toggleFlashlight(); return true
                }
                KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_BUTTON_Y -> {
                    gameViewModel.togglePhone(); return true
                }
                KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                    gameViewModel.togglePause(); return true
                }
                KeyEvent.KEYCODE_1 -> { gameViewModel.selectCamera(0); return true }
                KeyEvent.KEYCODE_2 -> { gameViewModel.selectCamera(1); return true }
                KeyEvent.KEYCODE_3 -> { gameViewModel.selectCamera(2); return true }
                KeyEvent.KEYCODE_4 -> { gameViewModel.selectCamera(3); return true }
                KeyEvent.KEYCODE_5 -> { gameViewModel.selectCamera(4); return true }
                KeyEvent.KEYCODE_6 -> { gameViewModel.selectCamera(5); return true }
            }
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> true
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        pressedKeys.remove(keyCode)
        if (gameViewModel.screen.value == GameScreen.GAMEPLAY) {
            syncKeyboardMovement()
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun syncKeyboardMovement() {
        var fwd = 0f
        var right = 0f
        if (KeyEvent.KEYCODE_W in pressedKeys || KeyEvent.KEYCODE_DPAD_UP in pressedKeys) fwd += 1f
        if (KeyEvent.KEYCODE_S in pressedKeys || KeyEvent.KEYCODE_DPAD_DOWN in pressedKeys) fwd -= 1f
        if (KeyEvent.KEYCODE_D in pressedKeys || KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeys) right += 1f
        if (KeyEvent.KEYCODE_A in pressedKeys || KeyEvent.KEYCODE_DPAD_LEFT in pressedKeys) right -= 1f
        val sprint = KeyEvent.KEYCODE_SHIFT_LEFT in pressedKeys ||
            KeyEvent.KEYCODE_SHIFT_RIGHT in pressedKeys ||
            KeyEvent.KEYCODE_BUTTON_L1 in pressedKeys ||
            KeyEvent.KEYCODE_BUTTON_R1 in pressedKeys
        gameViewModel.world.moveForward = fwd
        gameViewModel.world.moveRight = right
        gameViewModel.setSprintHeld(sprint)
    }

    // === GAMEPAD STICKS & BLUETOOTH/OTG MOUSE LOOK ===
    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null || gameViewModel.screen.value != GameScreen.GAMEPLAY) {
            return super.onGenericMotionEvent(event)
        }
        val source = event.source
        if ((source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            val deadzone = 0.16f
            gameViewModel.world.moveRight = if (abs(lx) > deadzone) lx else 0f
            gameViewModel.world.moveForward = if (abs(ly) > deadzone) -ly else 0f
            val sens = 1.6f + gameViewModel.settings.value.lookSensitivity * 2.8f
            if (abs(rx) > deadzone) gameViewModel.world.lookDeltaYaw += rx * sens
            if (abs(ry) > deadzone) {
                val sign = if (gameViewModel.settings.value.invertY) 1f else -1f
                gameViewModel.world.lookDeltaPitch += ry * sens * sign
            }
            val lt = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            val rt = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            if (lt > 0.3f || rt > 0.3f) gameViewModel.setSprintHeld(true)
            return true
        }

        if ((source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
            if (event.action == MotionEvent.ACTION_HOVER_MOVE || event.action == MotionEvent.ACTION_MOVE) {
                val x = event.x
                val y = event.y
                val px = lastMouseX
                val py = lastMouseY
                if (px != null && py != null) {
                    val dx = x - px
                    val dy = y - py
                    val sens = 0.10f + gameViewModel.settings.value.lookSensitivity * 0.22f
                    val ySign = if (gameViewModel.settings.value.invertY) 1f else -1f
                    gameViewModel.world.lookDeltaYaw += dx * sens
                    gameViewModel.world.lookDeltaPitch += dy * sens * ySign
                }
                lastMouseX = x
                lastMouseY = y
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }
}

@Composable
private fun SilencioEscolarApp(
    viewModel: GameViewModel,
    onGlViewCreated: (GLSurfaceView) -> Unit
) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val storyLogs by viewModel.storyLogs.collectAsStateWithLifecycle()
    val introIndex by viewModel.introIndex.collectAsStateWithLifecycle()

    var returnToGameplayFromSettings by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
    }

    // Request microphone permission gracefully once player enters gameplay
    LaunchedEffect(screen) {
        if (screen == GameScreen.GAMEPLAY && settings.micEnabled && !hud.micPermissionGranted) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        when (screen) {
            GameScreen.MENU -> MainMenuScreen(
                progress = progress,
                onPlayClick = { viewModel.openChapterSelect() },
                onSettingsClick = {
                    returnToGameplayFromSettings = false
                    viewModel.openSettings()
                },
                onArchiveClick = { viewModel.openStoryArchive() }
            )

            GameScreen.CHAPTER_SELECT -> ChapterSelectScreen(
                progress = progress,
                onBack = { viewModel.backToMenu() },
                onStartNewChapter1 = { viewModel.startNewChapter1(skipIntro = false) },
                onContinueChapter1 = { viewModel.continueSavedChapter1() }
            )

            GameScreen.SETTINGS -> SettingsScreen(
                settings = settings,
                onUpdate = { viewModel.updateSettings(it) },
                onBack = {
                    if (returnToGameplayFromSettings) {
                        returnToGameplayFromSettings = false
                        viewModel.returnFromSettingsToGameplay()
                    } else {
                        viewModel.backToMenu()
                    }
                }
            )

            GameScreen.STORY_ARCHIVE -> StoryArchiveScreen(
                logs = storyLogs,
                onBack = { viewModel.backToMenu() }
            )

            GameScreen.INTRO_STORY -> IntroStoryScreen(
                entry = viewModel.introScript[introIndex.coerceIn(0, viewModel.introScript.lastIndex)],
                stepIndex = introIndex,
                totalSteps = viewModel.introScript.size,
                onNext = { viewModel.advanceIntro() },
                onSkip = { viewModel.skipIntroToGame() }
            )

            GameScreen.GAMEPLAY -> {
                BackHandler {
                    if (hud.isPhoneOpen) viewModel.togglePhone() else viewModel.togglePause()
                }

                // Live 3D OpenGL ES 2.0 School World (also renders live CCTV feeds when phone is open!)
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setEGLContextClientVersion(2)
                            preserveEGLContextOnPause = true
                            setRenderer(viewModel.renderer)
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            onGlViewCreated(this)
                        }
                    }
                )

                // Render scale hint based on Graphics Quality
                DisposableEffect(settings.graphicsQuality) {
                    onDispose { }
                }

                GameplayHudOverlay(
                    hud = hud,
                    lookSensitivity = settings.lookSensitivity,
                    invertY = settings.invertY,
                    micEnabledInSettings = settings.micEnabled,
                    onMoveJoystick = { fwd, right ->
                        viewModel.world.moveForward = fwd
                        viewModel.world.moveRight = right
                    },
                    onLookDrag = { dx, dy ->
                        viewModel.world.lookDeltaYaw += dx
                        viewModel.world.lookDeltaPitch += dy
                    },
                    onSprintChanged = { viewModel.setSprintHeld(it) },
                    onToggleCrouch = { viewModel.toggleCrouch() },
                    onToggleFlashlight = { viewModel.toggleFlashlight() },
                    onInteract = { viewModel.interact() },
                    onTogglePhone = { viewModel.togglePhone() },
                    onRequestMicPermission = {
                        val granted = ContextCompat.checkSelfPermission(
                            // checked inside launcher callback
                            viewModel.getApplication(),
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) viewModel.onMicPermissionResult(true)
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onTogglePause = { viewModel.togglePause() },
                    onOpenSettingsFromPause = {
                        returnToGameplayFromSettings = true
                        viewModel.openSettings()
                    },
                    onExitToMenu = {
                        viewModel.saveCurrentCheckpoint()
                        viewModel.backToMenu()
                    }
                )

                if (hud.isPhoneOpen && !hud.isPaused) {
                    SmartphoneOverlay(
                        hud = hud,
                        messages = messages,
                        notes = notes,
                        onClose = { viewModel.togglePhone() },
                        onSelectTab = { viewModel.selectPhoneTab(it) },
                        onSelectCamera = { viewModel.selectCamera(it) },
                        onRequestAiCheck = { viewModel.triggerAiMindGame(micSpike = false, forceTrap = true) }
                    )
                }
            }

            GameScreen.JUMP_SCARE -> JumpScareScreen(
                deathReason = hud.deathReason,
                onRetry = { viewModel.startNewChapter1(skipIntro = true) },
                onMenu = { viewModel.backToMenu() }
            )

            GameScreen.VICTORY -> VictoryScreen(
                elapsedSeconds = hud.elapsedRealSeconds,
                notesFound = hud.collectedNotesCount,
                totalNotes = hud.totalNotesCount,
                onReturnToMenu = { viewModel.backToMenu() }
            )
        }
    }
}
