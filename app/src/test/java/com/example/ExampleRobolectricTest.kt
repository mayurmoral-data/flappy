package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioController
import com.example.audio.MusicTrack
import com.example.data.GameStorage
import com.example.game.BirdSkin
import com.example.game.DifficultyMode
import com.example.game.GameScreenState
import com.example.game.GameSettings
import com.example.game.SkyHopperViewModel
import com.example.ui.game.SkyHopperRoute
import com.example.ui.theme.SkyHopperTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeStorage : GameStorage {
        private val flow = MutableStateFlow(GameSettings())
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
        var lastTrack: MusicTrack = MusicTrack.NONE
        var musicPaused: Boolean = false
        var flapCount: Int = 0
        var clickCount: Int = 0
        var mutedState: Boolean = false

        override fun updateAudioConfig(musicVolume: Float, sfxVolume: Float, isMuted: Boolean) {
            mutedState = isMuted
        }

        override fun setMusicTrack(track: MusicTrack, paused: Boolean) {
            lastTrack = track
            musicPaused = paused
        }

        override fun playFlap() {
            flapCount++
        }

        override fun playScore() = Unit
        override fun playCrash() = Unit
        override fun playGameOver() = Unit
        override fun playClick() {
            clickCount++
        }

        override fun playCountdownTick(isGo: Boolean) = Unit
        override fun playSkinUnlock() = Unit
        override fun pauseAll() = Unit
        override fun resumeMusicIfNeeded() = Unit
        override fun release() = Unit
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Sky Hopper", appName)
    }

    @Test
    fun `start screen controls, skins menu, difficulty selection, settings, and tutorial flow work`() {
        val storage = FakeStorage()
        val audio = FakeAudio()
        val vm = SkyHopperViewModel(storage = storage, audio = audio)

        composeTestRule.setContent {
            SkyHopperTheme {
                SkyHopperRoute(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(vm.uiState.value.screenState is GameScreenState.StartMenu)
        assertEquals(MusicTrack.MENU, audio.lastTrack)
        composeTestRule.onNodeWithText("SKY HOPPER").assertIsDisplayed()
        composeTestRule.onNodeWithTag("play_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("skins_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_sound_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_settings_button").assertIsDisplayed()

        // Open and close Skins collection screen
        composeTestRule.onNodeWithTag("skins_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("skins_collection_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("skins_back_button").performClick()
        composeTestRule.waitForIdle()

        // Switch difficulty to Hard
        composeTestRule.onNodeWithTag("difficulty_hard").performClick()
        composeTestRule.waitForIdle()
        assertEquals(DifficultyMode.HARD, vm.uiState.value.settings.selectedDifficulty)

        // Toggle mute ON then OFF
        composeTestRule.onNodeWithTag("start_sound_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.settings.isMuted)
        composeTestRule.onNodeWithTag("start_sound_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, vm.uiState.value.settings.isMuted)

        // Open and close Settings dialog
        composeTestRule.onNodeWithTag("start_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_close_button").performClick()
        composeTestRule.waitForIdle()

        // Click Play on first launch -> shows Tutorial overlay first
        composeTestRule.onNodeWithTag("play_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tutorial_overlay").assertIsDisplayed()

        // Dismiss Tutorial -> starts Countdown and switches to gameplay music
        composeTestRule.onNodeWithTag("tutorial_dismiss_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            vm.uiState.value.screenState is GameScreenState.Countdown ||
                vm.uiState.value.screenState is GameScreenState.Playing
        )
        assertEquals(MusicTrack.GAMEPLAY, audio.lastTrack)

        // Pause -> shows Pause Menu & pauses music -> Home returns to StartMenu
        composeTestRule.onNodeWithTag("pause_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.screenState is GameScreenState.Paused)
        assertTrue(audio.musicPaused)

        composeTestRule.onNodeWithTag("pause_home_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.screenState is GameScreenState.StartMenu)
        assertEquals(MusicTrack.MENU, audio.lastTrack)
    }
}
