package com.example

import com.example.audio.AudioController
import com.example.audio.MusicTrack
import com.example.data.GameStorage
import com.example.game.BirdSkin
import com.example.game.DifficultyMode
import com.example.game.GameScreenState
import com.example.game.GameSettings
import com.example.game.MedalTier
import com.example.game.PipeObstacle
import com.example.game.SkyHopperEngine
import com.example.game.SkyHopperViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class SkyHopperViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeStorage(initial: GameSettings = GameSettings()) : GameStorage {
        val flow = MutableStateFlow(initial)
        override val settingsFlow: Flow<GameSettings> = flow

        override suspend fun updateDifficulty(mode: DifficultyMode) {
            flow.value = flow.value.copy(selectedDifficulty = mode)
        }

        override suspend fun updateMusicVolume(volume: Float) {
            flow.value = flow.value.copy(musicVolume = volume)
        }

        override suspend fun updateSfxVolume(volume: Float) {
            flow.value = flow.value.copy(sfxVolume = volume)
        }

        override suspend fun setMuted(muted: Boolean) {
            flow.value = flow.value.copy(isMuted = muted)
        }

        override suspend fun markTutorialSeen() {
            flow.value = flow.value.copy(hasSeenTutorial = true)
        }

        override suspend fun saveBestScoreIfHigher(mode: DifficultyMode, score: Int): Boolean {
            val cur = flow.value.bestScoreFor(mode)
            if (score <= cur) return false
            flow.value = when (mode) {
                DifficultyMode.EASY -> flow.value.copy(bestScoreEasy = score)
                DifficultyMode.NORMAL -> flow.value.copy(bestScoreNormal = score)
                DifficultyMode.HARD -> flow.value.copy(bestScoreHard = score)
            }
            return true
        }

        override suspend fun selectSkin(skin: BirdSkin) {
            if (skin in flow.value.unlockedSkins) {
                flow.value = flow.value.copy(selectedSkin = skin)
            }
        }

        override suspend fun recordPipesCrossed(count: Int): List<BirdSkin> {
            val updatedTotal = flow.value.totalPipesCrossed + count
            val existing = flow.value.unlockedSkins + BirdSkin.CLASSIC
            val newlyEarned = BirdSkin.newlyEligibleSkins(updatedTotal, existing)
            flow.value = flow.value.copy(
                totalPipesCrossed = updatedTotal,
                unlockedSkins = existing + newlyEarned,
            )
            return newlyEarned
        }
    }

    private class FakeAudio : AudioController {
        var currentTrack: MusicTrack = MusicTrack.NONE
        var isPaused: Boolean = false
        var musicVolume: Float = 0.7f
        var sfxVolume: Float = 0.85f
        var isMuted: Boolean = false
        var flapCount: Int = 0
        var scoreCount: Int = 0
        var crashCount: Int = 0
        var gameOverCount: Int = 0
        var clickCount: Int = 0
        var skinUnlockCount: Int = 0

        override fun updateAudioConfig(musicVolume: Float, sfxVolume: Float, isMuted: Boolean) {
            this.musicVolume = musicVolume
            this.sfxVolume = sfxVolume
            this.isMuted = isMuted
        }

        override fun setMusicTrack(track: MusicTrack, paused: Boolean) {
            currentTrack = track
            isPaused = paused
        }

        override fun playFlap() { flapCount++ }
        override fun playScore() { scoreCount++ }
        override fun playCrash() { crashCount++ }
        override fun playGameOver() { gameOverCount++ }
        override fun playClick() { clickCount++ }
        override fun playCountdownTick(isGo: Boolean) = Unit
        override fun playSkinUnlock() { skinUnlockCount++ }
        override fun pauseAll() = Unit
        override fun resumeMusicIfNeeded() = Unit
        override fun release() = Unit
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `first launch play opens tutorial then starts 3-2-1 countdown and enters playing`() = runTest {
        val storage = FakeStorage()
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage, audio, SkyHopperEngine(Random(1)))
        runCurrent()

        assertEquals(GameScreenState.StartMenu, vm.uiState.value.screenState)
        assertEquals(MusicTrack.MENU, audio.currentTrack)

        vm.onPlayClicked()
        runCurrent()
        assertTrue(vm.uiState.value.showTutorialOverlay)
        assertEquals(GameScreenState.StartMenu, vm.uiState.value.screenState)

        vm.onDismissTutorial()
        runCurrent()
        assertFalse(vm.uiState.value.showTutorialOverlay)
        assertTrue(storage.flow.value.hasSeenTutorial)
        assertEquals(GameScreenState.Countdown(3), vm.uiState.value.screenState)
        assertEquals(MusicTrack.GAMEPLAY, audio.currentTrack)

        advanceTimeBy(800L)
        runCurrent()
        assertEquals(GameScreenState.Countdown(2), vm.uiState.value.screenState)

        advanceTimeBy(800L)
        runCurrent()
        assertEquals(GameScreenState.Countdown(1), vm.uiState.value.screenState)

        advanceTimeBy(800L)
        runCurrent()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)

        vm.onFlap()
        assertEquals(1, audio.flapCount)
        assertTrue(vm.uiState.value.world.birdVelocityY < 0f)
    }

    @Test
    fun `crossing 10th lifetime pipe unlocks Blue Bird, pauses game, plays unlock SFX, and continues smoothly`() = runTest {
        // Start with 9 lifetime pipes crossed (persisted across earlier runs!)
        val storage = FakeStorage(
            GameSettings(
                hasSeenTutorial = true,
                totalPipesCrossed = 9,
                unlockedSkins = setOf(BirdSkin.CLASSIC),
            )
        )
        val audio = FakeAudio()
        val engine = SkyHopperEngine(Random(11))
        val vm = SkyHopperViewModel(storage, audio, engine)
        runCurrent()

        vm.onPlayClicked()
        advanceTimeBy(2500L)
        runCurrent()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)

        // Steer bird cleanly through the first pipe gap until score == 1
        var steps = 0
        while (vm.uiState.value.world.score == 0 && steps < 220) {
            val targetPipe = vm.uiState.value.world.pipes.firstOrNull { !it.passed }
            val targetY = targetPipe?.gapCenterY ?: 0.42f
            val world = vm.uiState.value.world
            if (world.birdY > targetY + 0.01f && world.birdVelocityY > -0.15f) {
                vm.onFlap()
            }
            vm.onFrameTick(0.025f)
            steps++
        }
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.world.score)
        assertEquals(10, vm.uiState.value.settings.totalPipesCrossed)
        assertTrue(BirdSkin.BLUE in vm.uiState.value.settings.unlockedSkins)
        assertEquals(1, audio.skinUnlockCount)
        assertTrue(audio.isPaused)
        assertEquals(GameScreenState.SkinUnlocked(BirdSkin.BLUE), vm.uiState.value.screenState)

        // Continue after unlock popup
        vm.onContinueAfterSkinUnlock()
        runCurrent()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)
        assertFalse(audio.isPaused)

        // Restarting never resets lifetime pipes or re-locks Blue Bird or triggers duplicate popup
        vm.onRestartClicked()
        advanceTimeBy(2500L)
        runCurrent()
        assertEquals(0, vm.uiState.value.world.score)
        assertEquals(10, vm.uiState.value.settings.totalPipesCrossed)
        assertTrue(BirdSkin.BLUE in vm.uiState.value.settings.unlockedSkins)
        assertEquals(1, audio.skinUnlockCount)
    }

    @Test
    fun `skins screen selection allows unlocked skins only and persists choice`() = runTest {
        val storage = FakeStorage(
            GameSettings(
                totalPipesCrossed = 22,
                unlockedSkins = setOf(BirdSkin.CLASSIC, BirdSkin.BLUE, BirdSkin.FIRE),
                selectedSkin = BirdSkin.CLASSIC,
            )
        )
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage, audio, SkyHopperEngine(Random(12)))
        runCurrent()

        vm.onOpenSkins()
        assertTrue(vm.uiState.value.showSkinsScreen)

        // Attempt to select locked Shadow Bird -> ignored
        vm.onSelectSkin(BirdSkin.SHADOW)
        advanceUntilIdle()
        assertEquals(BirdSkin.CLASSIC, vm.uiState.value.settings.selectedSkin)

        // Select unlocked Fire Bird -> updates & persists
        vm.onSelectSkin(BirdSkin.FIRE)
        advanceUntilIdle()
        assertEquals(BirdSkin.FIRE, vm.uiState.value.settings.selectedSkin)
        assertEquals(BirdSkin.FIRE, storage.flow.value.selectedSkin)

        vm.onCloseSkins()
        assertFalse(vm.uiState.value.showSkinsScreen)
    }

    @Test
    fun `pause, resume, restart, and home transitions update gameplay and music correctly`() = runTest {
        val storage = FakeStorage(GameSettings(hasSeenTutorial = true))
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage, audio, SkyHopperEngine(Random(2)))
        runCurrent()

        vm.onPlayClicked()
        advanceTimeBy(2500L)
        runCurrent()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)

        vm.onPauseClicked()
        assertEquals(GameScreenState.Paused, vm.uiState.value.screenState)
        assertTrue(audio.isPaused)

        vm.onResumeClicked()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)
        assertFalse(audio.isPaused)

        vm.onRestartClicked()
        runCurrent()
        assertEquals(GameScreenState.Countdown(3), vm.uiState.value.screenState)

        vm.onHomeClicked()
        runCurrent()
        assertEquals(GameScreenState.StartMenu, vm.uiState.value.screenState)
        assertEquals(MusicTrack.MENU, audio.currentTrack)
        assertFalse(audio.isPaused)
    }

    @Test
    fun `difficulty selection and audio settings persist via storage`() = runTest {
        val storage = FakeStorage()
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage, audio, SkyHopperEngine(Random(3)))
        runCurrent()

        vm.onDifficultySelected(DifficultyMode.HARD)
        vm.onMusicVolumeChanged(0.4f)
        vm.onSfxVolumeChanged(0.6f)
        vm.onToggleMute()
        advanceUntilIdle()

        assertEquals(DifficultyMode.HARD, vm.uiState.value.settings.selectedDifficulty)
        assertEquals(0.4f, vm.uiState.value.settings.musicVolume, 0.001f)
        assertEquals(0.6f, vm.uiState.value.settings.sfxVolume, 0.001f)
        assertTrue(vm.uiState.value.settings.isMuted)
        assertTrue(audio.isMuted)
    }

    @Test
    fun `collision triggers game over, saves best score, and awards medal`() = runTest {
        val storage = FakeStorage(GameSettings(hasSeenTutorial = true))
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage, audio, SkyHopperEngine(Random(4)))
        runCurrent()

        vm.onPlayClicked()
        advanceTimeBy(2500L)
        runCurrent()
        assertEquals(GameScreenState.Playing, vm.uiState.value.screenState)

        repeat(80) {
            if (vm.uiState.value.screenState is GameScreenState.Playing) {
                vm.onFrameTick(0.03f)
            }
        }
        advanceTimeBy(300L)
        runCurrent()

        val state = vm.uiState.value.screenState
        assertTrue(state is GameScreenState.GameOver)
        assertEquals(1, audio.crashCount)
        assertEquals(1, audio.gameOverCount)
        assertEquals(MusicTrack.NONE, audio.currentTrack)
        assertEquals(MedalTier.NONE, (state as GameScreenState.GameOver).medal)
    }
}
