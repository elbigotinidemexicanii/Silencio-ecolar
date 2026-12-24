package com.example.game

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CarrieAiService
import com.example.audio.HorrorAudioEngine
import com.example.audio.MicrophoneNoiseMonitor
import com.example.data.AppDatabase
import com.example.data.ChapterProgress
import com.example.data.DialogueEntry
import com.example.data.GameHudState
import com.example.data.GameRepository
import com.example.data.GameScreen
import com.example.data.ObjectiveStage
import com.example.data.PhoneTab
import com.example.data.PlayerSettings
import com.example.data.SpeakerRole
import com.example.data.StoryLogEntity
import com.example.data.StoryNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "GameViewModel"

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = GameRepository(db)

    val audioEngine = HorrorAudioEngine(application)
    val aiService = CarrieAiService(application)
    val world = GameWorldState()
    val renderer = SchoolGlRenderer(world)

    private val _screen = MutableStateFlow(GameScreen.MENU)
    val screen: StateFlow<GameScreen> = _screen.asStateFlow()

    val settings: StateFlow<PlayerSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerSettings())

    val progress: StateFlow<ChapterProgress> = repository.progress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChapterProgress())

    val storyLogs: StateFlow<List<StoryLogEntity>> = repository.storyLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hud = MutableStateFlow(GameHudState())
    val hud: StateFlow<GameHudState> = _hud.asStateFlow()

    private val _messages = MutableStateFlow<List<DialogueEntry>>(emptyList())
    val messages: StateFlow<List<DialogueEntry>> = _messages.asStateFlow()

    private val _notes = MutableStateFlow<List<StoryNote>>(SchoolMap.initialNotes())
    val notes: StateFlow<List<StoryNote>> = _notes.asStateFlow()

    private val _introIndex = MutableStateFlow(0)
    val introIndex: StateFlow<Int> = _introIndex.asStateFlow()

    val introScript: List<DialogueEntry> = listOf(
        DialogueEntry(1, SpeakerRole.NARRATOR, "Jueves 15 de octubre · 14:30. La campana de salida se adelantó, pero nadie pudo salir del edificio.", timestampLabel = "14:30"),
        DialogueEntry(2, SpeakerRole.SOFIA, "¡Luisa, escóndete en los baños! Algo le pasó a Carrie en el pasillo... sus ojos brillan y se movió demasiado rápido.", timestampLabel = "14:30"),
        DialogueEntry(3, SpeakerRole.MATEO, "Estoy encerrado en la Biblioteca. Si gritas o hablas fuerte, te escucha al instante. Mira las cámaras desde tu celular.", timestampLabel = "14:31"),
        DialogueEntry(4, SpeakerRole.CARRIE_MIMIC, "Luisa... ¿sigues ahí? Tengo miedo, ábreme la puerta por favor... estoy llorando aquí afuera.", isTrap = true, timestampLabel = "14:31"),
        DialogueEntry(5, SpeakerRole.DON_HECTOR, "La entrada principal tiene candado. La única llave de respaldo está en la Dirección, al otro lado de la escuela. ¡No hagas ruido!", timestampLabel = "14:32"),
        DialogueEntry(6, SpeakerRole.LUISA, "(Tengo que guardar silencio... vigilar a Carrie por las cámaras, llegar a la Dirección por la llave y salir de aquí.)", timestampLabel = "14:32")
    )

    private var hudLoopJob: Job? = null
    private var aiMindLoopJob: Job? = null
    private var autoSaveCounter = 0f
    private var messageIdCounter = 100L
    private var subtitleClearJob: Job? = null
    private var alertClearJob: Job? = null
    private var lastMicDangerAt = 0L

    private val micMonitor = MicrophoneNoiseMonitor(application) { level, danger ->
        _hud.update { it.copy(micLevel = level, micDanger = danger) }
        if (danger && _screen.value == GameScreen.GAMEPLAY && !_hud.value.isPaused) {
            val now = System.currentTimeMillis()
            if (now - lastMicDangerAt > 2500L) {
                lastMicDangerAt = now
                world.notifyNoiseEvent(world.playerX, world.playerZ, fromMic = true)
                audioEngine.playCarrieWhisperSting()
                triggerAiMindGame(micSpike = true, forceTrap = false)
            }
        }
    }

    init {
        wireWorldCallbacks()
        audioEngine.startAmbient()

        // Apply saved settings reactively to renderer, audio, mic, and TTS
        viewModelScope.launch {
            settings.collect { s ->
                renderer.fpsCap = s.fpsCap
                renderer.graphicsQuality = s.graphicsQuality
                audioEngine.atmosphereVolume = s.atmosphereVolume
                audioEngine.monsterVolume = s.monsterVolume
                aiService.voiceVolume = s.voiceVolume
                micMonitor.sensitivity = s.micSensitivity
                micMonitor.enabled = s.micEnabled
                if (s.micEnabled && _screen.value == GameScreen.GAMEPLAY && micMonitor.hasPermission()) {
                    micMonitor.start()
                } else {
                    micMonitor.stop()
                }
            }
        }
    }

    private fun wireWorldCallbacks() {
        world.onFootstep = { sprinting -> audioEngine.playFootstep(sprinting) }
        world.onDoorSound = { audioEngine.playDoorCreak() }
        world.onBellSound = { audioEngine.playSchoolBell() }
        world.onDismissalBell = {
            audioEngine.playSchoolBell()
            postDialogue(
                SpeakerRole.NARRATOR,
                "18:00 — Sonó la hora de salida, pero la entrada sigue cerrada. Encuentra la llave en la Dirección.",
                isTrap = false,
                phone = true
            )
        }
        world.onKeyCollected = {
            audioEngine.playKeyPickup()
            postDialogue(
                SpeakerRole.MATEO,
                "¡La tienes! Corre con cuidado hacia la Entrada Principal al sur. Carrie ya sintió la puerta.",
                isTrap = false,
                phone = true
            )
            saveCurrentCheckpoint()
        }
        world.onNoteCollected = { note ->
            audioEngine.playPhoneBeep()
            _notes.value = world.notes.toList()
            postDialogue(
                SpeakerRole.NARRATOR,
                "Nota encontrada: ${note.title}",
                isTrap = false,
                phone = false
            )
            saveCurrentCheckpoint()
        }
        world.onAlert = { msg -> showAlert(msg) }
        world.onCaughtJumpScare = { reason -> triggerJumpScare(reason) }
        world.onVictory = { triggerVictory() }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _hud.update { it.copy(micPermissionGranted = granted) }
        if (granted && settings.value.micEnabled && _screen.value == GameScreen.GAMEPLAY) {
            micMonitor.start()
        }
    }

    fun openChapterSelect() {
        _screen.value = GameScreen.CHAPTER_SELECT
    }

    fun openSettings() {
        _screen.value = GameScreen.SETTINGS
    }

    fun openStoryArchive() {
        _screen.value = GameScreen.STORY_ARCHIVE
    }

    fun returnFromSettingsToGameplay() {
        _screen.value = GameScreen.GAMEPLAY
        renderer.activeSimulation = !_hud.value.isPaused
    }

    fun backToMenu() {
        renderer.activeSimulation = false
        audioEngine.isPlayingGame = false
        micMonitor.stop()
        hudLoopJob?.cancel()
        aiMindLoopJob?.cancel()
        _hud.update { it.copy(isPaused = false, isPhoneOpen = false) }
        _screen.value = GameScreen.MENU
    }

    fun startNewChapter1(skipIntro: Boolean = false) {
        world.resetNewRun()
        _notes.value = world.notes.toList()
        _messages.value = listOf(
            DialogueEntry(
                ++messageIdCounter,
                SpeakerRole.MATEO,
                "Luisa, usa tu celular para ver las cámaras y encontrar dónde está Carrie.",
                timestampLabel = "14:30",
                isPhoneMessage = true
            ),
            DialogueEntry(
                ++messageIdCounter,
                SpeakerRole.SOFIA,
                "La llave de salida está en la Dirección (lado noreste). ¡No hagas ruido!",
                timestampLabel = "14:31",
                isPhoneMessage = true
            )
        )
        _hud.update {
            it.copy(
                isPaused = false,
                isPhoneOpen = false,
                unreadMessages = 2,
                aiErrorText = null,
                hasMasterKey = false
            )
        }
        if (skipIntro) {
            enterGameplay()
        } else {
            _introIndex.value = 0
            _screen.value = GameScreen.INTRO_STORY
            aiService.speakDialogue(introScript.first())
        }
    }

    fun continueSavedChapter1() {
        val p = progress.value
        if (!p.hasSavedRun) {
            startNewChapter1()
            return
        }
        world.restoreRun(
            x = p.savedX,
            z = p.savedZ,
            yaw = p.savedYaw,
            minutes = p.savedGameMinutes,
            hasKey = p.savedHasKey,
            stage = p.savedStage,
            clueCsv = p.savedClueIds
        )
        _notes.value = world.notes.toList()
        enterGameplay()
    }

    fun advanceIntro() {
        val next = _introIndex.value + 1
        if (next >= introScript.size) {
            aiService.stopSpeaking()
            enterGameplay()
        } else {
            _introIndex.value = next
            val entry = introScript[next]
            if (entry.isTrap) audioEngine.playCarrieWhisperSting()
            aiService.speakDialogue(entry)
        }
    }

    fun skipIntroToGame() {
        aiService.stopSpeaking()
        enterGameplay()
    }

    private fun enterGameplay() {
        _screen.value = GameScreen.GAMEPLAY
        renderer.activeSimulation = true
        audioEngine.isPlayingGame = true
        if (settings.value.micEnabled && micMonitor.hasPermission()) {
            micMonitor.start()
        }
        startHudAndAiLoops()
        // Trigger an initial eerie AI line early so Firebase AI Logic is active right away
        viewModelScope.launch {
            delay(3500L)
            if (_screen.value == GameScreen.GAMEPLAY) {
                triggerAiMindGame(micSpike = false, forceTrap = true)
            }
        }
    }

    private fun startHudAndAiLoops() {
        hudLoopJob?.cancel()
        hudLoopJob = viewModelScope.launch {
            while (isActive && _screen.value == GameScreen.GAMEPLAY) {
                val dist = world.carrieDistance()
                val threat = (1f - (dist / 22f)).coerceIn(0f, 1f)
                audioEngine.threatLevel = threat
                audioEngine.isCrouching = world.isCrouching

                val activeCam = SchoolMap.cctvCameras[world.activeCameraIndex.coerceIn(0, SchoolMap.cctvCameras.lastIndex)]
                val carrieOnCam = SchoolMap.isPointInCameraFov(activeCam, world.carrieX, world.carrieZ)
                val staticAmt = if (world.cctvActive && carrieOnCam) 0.55f else if (world.cctvActive) (threat * 0.28f) else 0f

                val objText = when {
                    world.hasMasterKey -> "Corre a la Entrada Principal (Sur) y abre el candado"
                    world.objectiveStage == ObjectiveStage.FIND_PRINCIPAL_KEY ->
                        "Busca la Llave Principal en la Dirección (Noreste)"
                    else -> "Sobrevive en silencio (salida 18:00) o ve a la Dirección por la llave"
                }

                _hud.update {
                    it.copy(
                        timeLabel = world.formattedTime(),
                        dayPhase = world.currentDayPhase(),
                        currentZone = world.currentZone(),
                        objectiveStage = world.objectiveStage,
                        objectiveText = objText,
                        hasMasterKey = world.hasMasterKey,
                        isCrouching = world.isCrouching,
                        isSprinting = world.isSprinting,
                        isHidingInStall = world.isHidingInStall,
                        flashlightOn = world.flashlightOn,
                        stamina = world.stamina,
                        phoneBattery = world.phoneBattery,
                        carrieDistance = dist,
                        carrieBehavior = world.carrieBehavior,
                        interactPrompt = world.nearestInteractable()?.label,
                        cameraStaticLevel = staticAmt,
                        carrieSeenOnCam = carrieOnCam,
                        collectedNotesCount = world.notes.count { n -> n.isCollected },
                        totalNotesCount = world.notes.size,
                        playerX = world.playerX,
                        playerZ = world.playerZ,
                        playerYaw = world.playerYaw,
                        elapsedRealSeconds = world.elapsedRealSeconds.toInt(),
                        micPermissionGranted = micMonitor.hasPermission()
                    )
                }

                autoSaveCounter += 0.1f
                if (autoSaveCounter >= 12f) {
                    autoSaveCounter = 0f
                    saveCurrentCheckpoint()
                }
                delay(100L)
            }
        }

        aiMindLoopJob?.cancel()
        aiMindLoopJob = viewModelScope.launch {
            while (isActive && _screen.value == GameScreen.GAMEPLAY) {
                delay(28_000L)
                if (!_hud.value.isPaused && _screen.value == GameScreen.GAMEPLAY) {
                    triggerAiMindGame(micSpike = false, forceTrap = Math.random() < 0.65)
                }
            }
        }
    }

    /**
     * Requests a dynamic psychological dialogue line from Firebase AI Logic (Gemini).
     * Transparently surfaces any real error message to the phone/HUD UI state.
     */
    fun triggerAiMindGame(micSpike: Boolean, forceTrap: Boolean) {
        viewModelScope.launch {
            _hud.update { it.copy(aiStatusText = "Señal desconocida...", aiErrorText = null) }
            try {
                val res = aiService.generateMindGameLine(
                    luisaZone = world.currentZone(),
                    carrieZone = world.carrieZone(),
                    timeLabel = world.formattedTime(),
                    hasKey = world.hasMasterKey,
                    micSpike = micSpike,
                    forceTrap = forceTrap
                )
                postDialogue(
                    speaker = res.speaker,
                    text = res.message,
                    isTrap = res.isTrap,
                    phone = true,
                    zoneHint = res.targetZoneHint
                )
                if (res.speaker == SpeakerRole.CARRIE_MIMIC || res.speaker == SpeakerRole.CARRIE_MONSTER) {
                    audioEngine.playCarrieWhisperSting()
                } else {
                    audioEngine.playPhoneBeep()
                }
                _hud.update { it.copy(aiStatusText = null, aiErrorText = null) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI mind-game call timed out", e)
                _hud.update { it.copy(aiStatusText = null, aiErrorText = "IA sin respuesta (tiempo agotado).") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI mind-game generation failed", e)
                _hud.update {
                    it.copy(
                        aiStatusText = null,
                        aiErrorText = e.localizedMessage ?: "Error al conectar con la IA."
                    )
                }
            }
        }
    }

    private fun postDialogue(
        speaker: SpeakerRole,
        text: String,
        isTrap: Boolean,
        phone: Boolean,
        zoneHint: String? = null
    ) {
        val entry = DialogueEntry(
            id = ++messageIdCounter,
            speaker = speaker,
            text = text,
            isTrap = isTrap,
            isPhoneMessage = phone,
            timestampLabel = world.formattedTime(),
            zoneHint = zoneHint
        )
        _hud.update {
            it.copy(
                activeSubtitle = entry,
                unreadMessages = if (phone && !it.isPhoneOpen) it.unreadMessages + 1 else it.unreadMessages
            )
        }
        if (phone) {
            _messages.update { (listOf(entry) + it).take(24) }
        }
        aiService.speakDialogue(entry)

        viewModelScope.launch {
            repository.addStoryLog(speaker, text, isTrap, entry.timestampLabel)
        }

        subtitleClearJob?.cancel()
        subtitleClearJob = viewModelScope.launch {
            delay(6500L)
            _hud.update { if (it.activeSubtitle?.id == entry.id) it.copy(activeSubtitle = null) else it }
        }
    }

    private fun showAlert(text: String) {
        _hud.update { it.copy(alertBanner = text) }
        alertClearJob?.cancel()
        alertClearJob = viewModelScope.launch {
            delay(4200L)
            _hud.update { if (it.alertBanner == text) it.copy(alertBanner = null) else it }
        }
    }

    // === PLAYER ACTIONS ===
    fun toggleCrouch() {
        world.isCrouching = !world.isCrouching
    }

    fun toggleFlashlight() {
        world.flashlightOn = !world.flashlightOn
        audioEngine.playPhoneBeep()
    }

    fun setSprintHeld(held: Boolean) {
        world.sprintHeld = held
    }

    fun interact() {
        val feedback = world.triggerInteract()
        if (feedback != null) showAlert(feedback)
    }

    fun togglePhone() {
        val nextOpen = !_hud.value.isPhoneOpen
        world.cctvActive = nextOpen && _hud.value.phoneTab == PhoneTab.CAMERAS
        audioEngine.playPhoneBeep()
        _hud.update {
            it.copy(
                isPhoneOpen = nextOpen,
                unreadMessages = if (nextOpen && it.phoneTab == PhoneTab.MESSAGES) 0 else it.unreadMessages
            )
        }
    }

    fun selectPhoneTab(tab: PhoneTab) {
        world.cctvActive = _hud.value.isPhoneOpen && tab == PhoneTab.CAMERAS
        audioEngine.playPhoneBeep()
        _hud.update {
            it.copy(
                phoneTab = tab,
                unreadMessages = if (tab == PhoneTab.MESSAGES) 0 else it.unreadMessages
            )
        }
    }

    fun selectCamera(index: Int) {
        val clamped = index.coerceIn(0, SchoolMap.cctvCameras.lastIndex)
        world.activeCameraIndex = clamped
        audioEngine.playPhoneBeep()
        _hud.update { it.copy(activeCameraIndex = clamped) }
    }

    fun togglePause() {
        val next = !_hud.value.isPaused
        renderer.activeSimulation = !next && _screen.value == GameScreen.GAMEPLAY
        _hud.update { it.copy(isPaused = next) }
        if (next) saveCurrentCheckpoint()
    }

    fun updateSettings(newSettings: PlayerSettings) {
        viewModelScope.launch { repository.saveSettings(newSettings) }
    }

    fun saveCurrentCheckpoint() {
        val cur = progress.value
        val clues = world.notes.filter { it.isCollected }.joinToString(",") { it.id }
        viewModelScope.launch {
            repository.saveProgress(
                cur.copy(
                    hasSavedRun = true,
                    savedX = world.playerX,
                    savedZ = world.playerZ,
                    savedYaw = world.playerYaw,
                    savedGameMinutes = world.gameMinutes,
                    savedHasKey = world.hasMasterKey,
                    savedStage = world.objectiveStage,
                    savedClueIds = clues
                )
            )
        }
    }

    private fun triggerJumpScare(reason: String) {
        if (_screen.value != GameScreen.GAMEPLAY) return
        renderer.activeSimulation = false
        world.cctvActive = false
        audioEngine.isPlayingGame = false
        micMonitor.stop()
        audioEngine.playJumpScare()
        _hud.update { it.copy(deathReason = reason, isPhoneOpen = false) }
        _screen.value = GameScreen.JUMP_SCARE
        viewModelScope.launch {
            val cur = progress.value
            repository.saveProgress(cur.copy(totalScares = cur.totalScares + 1))
        }
    }

    private fun triggerVictory() {
        if (_screen.value != GameScreen.GAMEPLAY) return
        renderer.activeSimulation = false
        world.cctvActive = false
        audioEngine.isPlayingGame = false
        micMonitor.stop()
        audioEngine.playSchoolBell()
        val timeSec = world.elapsedRealSeconds.toInt().coerceAtLeast(1)
        _hud.update { it.copy(elapsedRealSeconds = timeSec, isPhoneOpen = false) }
        _screen.value = GameScreen.VICTORY
        viewModelScope.launch {
            val cur = progress.value
            val best = if (cur.bestSurvivalSeconds == 0) timeSec else minOf(cur.bestSurvivalSeconds, timeSec)
            repository.saveProgress(
                cur.copy(
                    chapter1Completed = true,
                    bestSurvivalSeconds = best,
                    totalEscapes = cur.totalEscapes + 1,
                    hasSavedRun = false
                )
            )
        }
    }

    fun onPauseLifecycle() {
        if (_screen.value == GameScreen.GAMEPLAY) {
            saveCurrentCheckpoint()
            renderer.activeSimulation = false
        }
        micMonitor.stop()
    }

    fun onResumeLifecycle() {
        if (_screen.value == GameScreen.GAMEPLAY && !_hud.value.isPaused) {
            renderer.activeSimulation = true
            if (settings.value.micEnabled && micMonitor.hasPermission()) {
                micMonitor.start()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        micMonitor.stop()
        audioEngine.release()
        aiService.release()
    }
}
