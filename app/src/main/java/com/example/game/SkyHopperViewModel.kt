package com.example.game

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.ArcadeAudioEngine
import com.example.audio.AudioController
import com.example.audio.MusicTrack
import com.example.data.GamePreferencesRepository
import com.example.data.GameStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SkyHopperViewModel(
    private val storage: GameStorage,
    private val audio: AudioController,
    private val engine: SkyHopperEngine = SkyHopperEngine(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var aspectRatio: Float = 0.5625f
    private var countdownJob: Job? = null
    private val notifiedSkinsSession = mutableSetOf<BirdSkin>(BirdSkin.CLASSIC)

    init {
        viewModelScope.launch {
            storage.settingsFlow.collect { settings ->
                notifiedSkinsSession.addAll(settings.unlockedSkins)
                audio.updateAudioConfig(
                    musicVolume = settings.musicVolume,
                    sfxVolume = settings.sfxVolume,
                    isMuted = settings.isMuted,
                )
                _uiState.update { current ->
                    val mergedUnlocked = current.settings.unlockedSkins + settings.unlockedSkins
                    val mergedPipes = maxOf(current.settings.totalPipesCrossed, settings.totalPipesCrossed)
                    current.copy(
                        settings = settings.copy(
                            totalPipesCrossed = mergedPipes,
                            unlockedSkins = mergedUnlocked,
                        )
                    )
                }
            }
        }
        audio.setMusicTrack(MusicTrack.MENU, paused = false)
    }

    fun updateViewportAspect(widthPx: Float, heightPx: Float) {
        if (widthPx > 0f && heightPx > 0f) {
            aspectRatio = (widthPx / heightPx).coerceIn(0.45f, 2.2f)
        }
    }

    fun onPlayClicked() {
        audio.playClick()
        val settings = _uiState.value.settings
        val freshWorld = engine.createInitialWorld(aspectRatio)
        if (!settings.hasSeenTutorial) {
            _uiState.update {
                it.copy(
                    world = freshWorld,
                    showTutorialOverlay = true,
                    pendingStartAfterTutorial = true,
                    showSettingsDialog = false,
                    showSkinsScreen = false,
                )
            }
        } else {
            startCountdown()
        }
    }

    fun onDismissTutorial() {
        audio.playClick()
        val shouldStart = _uiState.value.pendingStartAfterTutorial
        _uiState.update {
            it.copy(
                showTutorialOverlay = false,
                pendingStartAfterTutorial = false,
            )
        }
        viewModelScope.launch {
            storage.markTutorialSeen()
        }
        if (shouldStart) {
            startCountdown()
        }
    }

    fun onReplayTutorialClicked() {
        audio.playClick()
        _uiState.update {
            it.copy(
                showSettingsDialog = false,
                showTutorialOverlay = true,
                pendingStartAfterTutorial = false,
            )
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        val freshWorld = engine.createInitialWorld(aspectRatio)
        _uiState.update {
            it.copy(
                world = freshWorld,
                screenState = GameScreenState.Countdown(3),
                showSettingsDialog = false,
                showSkinsScreen = false,
            )
        }
        audio.setMusicTrack(MusicTrack.GAMEPLAY, paused = false)

        countdownJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                _uiState.update { it.copy(screenState = GameScreenState.Countdown(sec)) }
                audio.playCountdownTick(isGo = false)
                delay(780L)
            }
            audio.playCountdownTick(isGo = true)
            _uiState.update { state ->
                val boostedWorld = engine.applyFlap(state.world, state.settings.selectedDifficulty)
                state.copy(
                    screenState = GameScreenState.Playing,
                    world = boostedWorld,
                )
            }
        }
    }

    fun onFlap() {
        val state = _uiState.value
        if (state.showTutorialOverlay || state.showSettingsDialog || state.showSkinsScreen) return
        if (state.screenState !is GameScreenState.Playing) return
        audio.playFlap()
        _uiState.update { current ->
            current.copy(world = engine.applyFlap(current.world, current.settings.selectedDifficulty))
        }
    }

    fun onFrameTick(dtSeconds: Float) {
        val state = _uiState.value
        when (state.screenState) {
            is GameScreenState.StartMenu -> {
                _uiState.update { current ->
                    current.copy(
                        world = engine.stepIdle(
                            world = current.world,
                            dt = dtSeconds,
                            aspectRatio = aspectRatio,
                            skin = current.settings.selectedSkin,
                        )
                    )
                }
            }
            is GameScreenState.Countdown -> {
                _uiState.update { current ->
                    current.copy(world = engine.stepCountdown(current.world, dtSeconds, aspectRatio))
                }
            }
            is GameScreenState.Playing -> {
                if (state.showTutorialOverlay || state.showSettingsDialog || state.showSkinsScreen) return
                val res = engine.stepPlaying(
                    world = state.world,
                    dt = dtSeconds,
                    mode = state.settings.selectedDifficulty,
                    aspectRatio = aspectRatio,
                    skin = state.settings.selectedSkin,
                )
                var newlyUnlocked: List<BirdSkin> = emptyList()
                if (res.scoredPoints > 0) {
                    audio.playScore()
                    newlyUnlocked = processPipesCrossed(res.scoredPoints)
                }
                if (res.didCollide) {
                    handleCollision(res.world)
                } else if (newlyUnlocked.isNotEmpty()) {
                    triggerSkinUnlockCelebration(res.world, newlyUnlocked)
                } else {
                    _uiState.update { current ->
                        current.copy(
                            world = res.world,
                            scorePulseKey = if (res.scoredPoints > 0) current.scorePulseKey + 1 else current.scorePulseKey,
                        )
                    }
                }
            }
            is GameScreenState.Paused,
            is GameScreenState.SkinUnlocked -> Unit
            is GameScreenState.GameOver -> {
                _uiState.update { current ->
                    current.copy(world = engine.stepGameOverEffects(current.world, dtSeconds))
                }
            }
        }
    }

    private fun processPipesCrossed(count: Int): List<BirdSkin> {
        val currentSettings = _uiState.value.settings
        val updatedTotal = currentSettings.totalPipesCrossed + count
        val alreadySeenOrUnlocked = currentSettings.unlockedSkins + notifiedSkinsSession
        val newlyEarned = BirdSkin.newlyEligibleSkins(updatedTotal, alreadySeenOrUnlocked)

        if (newlyEarned.isNotEmpty()) {
            notifiedSkinsSession.addAll(newlyEarned)
        }

        _uiState.update { current ->
            current.copy(
                settings = current.settings.copy(
                    totalPipesCrossed = updatedTotal,
                    unlockedSkins = current.settings.unlockedSkins + newlyEarned,
                )
            )
        }

        viewModelScope.launch {
            storage.recordPipesCrossed(count)
        }

        return newlyEarned
    }

    private fun triggerSkinUnlockCelebration(
        worldAfterPipe: WorldSnapshot,
        newlyUnlocked: List<BirdSkin>,
    ) {
        audio.setMusicTrack(MusicTrack.GAMEPLAY, paused = true)
        audio.playSkinUnlock()
        _uiState.update { current ->
            current.copy(
                world = worldAfterPipe,
                scorePulseKey = current.scorePulseKey + 1,
                screenState = GameScreenState.SkinUnlocked(
                    skin = newlyUnlocked.first(),
                    remainingQueue = newlyUnlocked.drop(1),
                ),
            )
        }
    }

    fun onContinueAfterSkinUnlock() {
        val unlockState = _uiState.value.screenState as? GameScreenState.SkinUnlocked ?: return
        audio.playClick()
        if (unlockState.remainingQueue.isNotEmpty()) {
            audio.playSkinUnlock()
            _uiState.update {
                it.copy(
                    screenState = GameScreenState.SkinUnlocked(
                        skin = unlockState.remainingQueue.first(),
                        remainingQueue = unlockState.remainingQueue.drop(1),
                    )
                )
            }
        } else {
            audio.setMusicTrack(MusicTrack.GAMEPLAY, paused = false)
            _uiState.update { current ->
                // Give a gentle buoyant lift so the player can react smoothly after dismissing the popup
                val safeResumeWorld = current.world.copy(
                    birdVelocityY = -0.22f,
                    birdRotationDeg = -12f,
                )
                current.copy(
                    world = safeResumeWorld,
                    screenState = GameScreenState.Playing,
                )
            }
        }
    }

    private fun handleCollision(collidedWorld: WorldSnapshot) {
        countdownJob?.cancel()
        audio.setMusicTrack(MusicTrack.NONE, paused = true)
        audio.playCrash()

        val score = collidedWorld.score
        val mode = _uiState.value.settings.selectedDifficulty
        val prevBest = _uiState.value.settings.bestScoreFor(mode)
        val optimisticNewBest = score > prevBest
        val medal = MedalTier.fromScore(score)

        _uiState.update { current ->
            current.copy(
                world = collidedWorld,
                screenState = GameScreenState.GameOver(
                    isNewBest = optimisticNewBest,
                    medal = medal,
                ),
            )
        }

        viewModelScope.launch {
            delay(220L)
            if (_uiState.value.screenState is GameScreenState.GameOver) {
                audio.playGameOver()
            }
        }

        viewModelScope.launch {
            val savedNewBest = storage.saveBestScoreIfHigher(mode, score)
            if (savedNewBest && _uiState.value.screenState is GameScreenState.GameOver) {
                _uiState.update { current ->
                    val currentGo = current.screenState as? GameScreenState.GameOver
                    if (currentGo != null) {
                        current.copy(screenState = currentGo.copy(isNewBest = true))
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun onPauseClicked() {
        val state = _uiState.value
        if (state.screenState is GameScreenState.Playing || state.screenState is GameScreenState.Countdown) {
            countdownJob?.cancel()
            audio.playClick()
            audio.setMusicTrack(MusicTrack.GAMEPLAY, paused = true)
            _uiState.update { it.copy(screenState = GameScreenState.Paused) }
        }
    }

    fun onResumeClicked() {
        if (_uiState.value.screenState is GameScreenState.Paused) {
            audio.playClick()
            audio.setMusicTrack(MusicTrack.GAMEPLAY, paused = false)
            _uiState.update { it.copy(screenState = GameScreenState.Playing) }
        }
    }

    fun onRestartClicked() {
        audio.playClick()
        startCountdown()
    }

    fun onHomeClicked() {
        countdownJob?.cancel()
        audio.playClick()
        audio.setMusicTrack(MusicTrack.MENU, paused = false)
        _uiState.update {
            it.copy(
                screenState = GameScreenState.StartMenu,
                world = engine.createInitialWorld(aspectRatio),
                showSettingsDialog = false,
                showSkinsScreen = false,
            )
        }
    }

    fun onOpenSkins() {
        audio.playClick()
        _uiState.update {
            it.copy(
                showSkinsScreen = true,
                showSettingsDialog = false,
            )
        }
    }

    fun onCloseSkins() {
        audio.playClick()
        _uiState.update { it.copy(showSkinsScreen = false) }
    }

    fun onSelectSkin(skin: BirdSkin) {
        val unlocked = _uiState.value.settings.unlockedSkins
        if (skin !in unlocked) return
        audio.playClick()
        _uiState.update { current ->
            current.copy(settings = current.settings.copy(selectedSkin = skin))
        }
        viewModelScope.launch {
            storage.selectSkin(skin)
        }
    }

    fun onToggleMute() {
        val nextMuted = !_uiState.value.settings.isMuted
        audio.updateAudioConfig(
            musicVolume = _uiState.value.settings.musicVolume,
            sfxVolume = _uiState.value.settings.sfxVolume,
            isMuted = nextMuted,
        )
        if (!nextMuted) {
            audio.playClick()
        }
        viewModelScope.launch {
            storage.setMuted(nextMuted)
        }
    }

    fun onDifficultySelected(mode: DifficultyMode) {
        if (_uiState.value.settings.selectedDifficulty == mode) return
        audio.playClick()
        viewModelScope.launch {
            storage.updateDifficulty(mode)
        }
    }

    fun onMusicVolumeChanged(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audio.updateAudioConfig(
            musicVolume = clamped,
            sfxVolume = _uiState.value.settings.sfxVolume,
            isMuted = _uiState.value.settings.isMuted,
        )
        viewModelScope.launch {
            storage.updateMusicVolume(clamped)
        }
    }

    fun onSfxVolumeChanged(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audio.updateAudioConfig(
            musicVolume = _uiState.value.settings.musicVolume,
            sfxVolume = clamped,
            isMuted = _uiState.value.settings.isMuted,
        )
        viewModelScope.launch {
            storage.updateSfxVolume(clamped)
        }
    }

    fun onOpenSettings() {
        audio.playClick()
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun onCloseSettings() {
        audio.playClick()
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun onAppBackgrounded() {
        if (_uiState.value.screenState is GameScreenState.Playing || _uiState.value.screenState is GameScreenState.Countdown) {
            countdownJob?.cancel()
            _uiState.update { it.copy(screenState = GameScreenState.Paused) }
        }
        audio.pauseAll()
    }

    fun onAppForegrounded() {
        audio.resumeMusicIfNeeded()
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val storage = GamePreferencesRepository(application)
            val audio = ArcadeAudioEngine(application)
            return SkyHopperViewModel(storage = storage, audio = audio) as T
        }
    }
}
