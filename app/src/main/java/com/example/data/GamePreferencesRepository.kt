package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.BirdSkin
import com.example.game.DifficultyMode
import com.example.game.GameSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.skyHopperDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sky_hopper_prefs"
)

interface GameStorage {
    val settingsFlow: Flow<GameSettings>
    suspend fun updateDifficulty(mode: DifficultyMode)
    suspend fun updateMusicVolume(volume: Float)
    suspend fun updateSfxVolume(volume: Float)
    suspend fun setMuted(muted: Boolean)
    suspend fun markTutorialSeen()
    suspend fun saveBestScoreIfHigher(mode: DifficultyMode, score: Int): Boolean
    suspend fun selectSkin(skin: BirdSkin)
    suspend fun recordPipesCrossed(count: Int): List<BirdSkin>
}

class GamePreferencesRepository(context: Context) : GameStorage {

    private val dataStore = context.applicationContext.skyHopperDataStore

    private object Keys {
        val SELECTED_DIFFICULTY = stringPreferencesKey("selected_difficulty")
        val BEST_EASY = intPreferencesKey("best_score_easy")
        val BEST_NORMAL = intPreferencesKey("best_score_normal")
        val BEST_HARD = intPreferencesKey("best_score_hard")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val HAS_SEEN_TUTORIAL = booleanPreferencesKey("has_seen_tutorial")
        val TOTAL_PIPES_CROSSED = intPreferencesKey("total_pipes_crossed")
        val UNLOCKED_SKINS = stringSetPreferencesKey("unlocked_skins")
        val SELECTED_SKIN = stringPreferencesKey("selected_skin")
    }

    override val settingsFlow: Flow<GameSettings> = dataStore.data.map { prefs ->
        val modeName = prefs[Keys.SELECTED_DIFFICULTY] ?: DifficultyMode.NORMAL.name
        val mode = DifficultyMode.entries.firstOrNull { it.name == modeName } ?: DifficultyMode.NORMAL
        val totalPipes = (prefs[Keys.TOTAL_PIPES_CROSSED] ?: 0).coerceAtLeast(0)

        val storedUnlocked = prefs[Keys.UNLOCKED_SKINS].orEmpty()
            .mapNotNull { name -> BirdSkin.entries.firstOrNull { it.name == name } }
            .toSet()
        // Never re-lock a previously unlocked skin; Classic is always unlocked
        val unlocked = storedUnlocked +
            setOf(BirdSkin.CLASSIC) +
            BirdSkin.newlyEligibleSkins(totalPipes, storedUnlocked)

        val selectedCandidate = BirdSkin.fromName(prefs[Keys.SELECTED_SKIN])
        val selectedSkin = if (selectedCandidate in unlocked) selectedCandidate else BirdSkin.CLASSIC

        GameSettings(
            selectedDifficulty = mode,
            bestScoreEasy = prefs[Keys.BEST_EASY] ?: 0,
            bestScoreNormal = prefs[Keys.BEST_NORMAL] ?: 0,
            bestScoreHard = prefs[Keys.BEST_HARD] ?: 0,
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.7f).coerceIn(0f, 1f),
            sfxVolume = (prefs[Keys.SFX_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            hasSeenTutorial = prefs[Keys.HAS_SEEN_TUTORIAL] ?: false,
            totalPipesCrossed = totalPipes,
            unlockedSkins = unlocked,
            selectedSkin = selectedSkin,
        )
    }

    override suspend fun updateDifficulty(mode: DifficultyMode) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_DIFFICULTY] = mode.name
        }
    }

    override suspend fun updateMusicVolume(volume: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    override suspend fun updateSfxVolume(volume: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.SFX_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    override suspend fun setMuted(muted: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_MUTED] = muted
        }
    }

    override suspend fun markTutorialSeen() {
        dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_TUTORIAL] = true
        }
    }

    override suspend fun saveBestScoreIfHigher(mode: DifficultyMode, score: Int): Boolean {
        var isNewBest = false
        dataStore.edit { prefs ->
            val key = when (mode) {
                DifficultyMode.EASY -> Keys.BEST_EASY
                DifficultyMode.NORMAL -> Keys.BEST_NORMAL
                DifficultyMode.HARD -> Keys.BEST_HARD
            }
            val current = prefs[key] ?: 0
            if (score > current) {
                prefs[key] = score
                isNewBest = true
            }
        }
        return isNewBest
    }

    override suspend fun selectSkin(skin: BirdSkin) {
        dataStore.edit { prefs ->
            val unlockedNames = prefs[Keys.UNLOCKED_SKINS].orEmpty() + BirdSkin.CLASSIC.name
            if (skin.name in unlockedNames) {
                prefs[Keys.SELECTED_SKIN] = skin.name
            }
        }
    }

    override suspend fun recordPipesCrossed(count: Int): List<BirdSkin> {
        if (count <= 0) return emptyList()
        var newlyUnlocked = emptyList<BirdSkin>()
        dataStore.edit { prefs ->
            val currentPipes = (prefs[Keys.TOTAL_PIPES_CROSSED] ?: 0).coerceAtLeast(0)
            val updatedPipes = currentPipes + count
            prefs[Keys.TOTAL_PIPES_CROSSED] = updatedPipes

            val existingUnlocked = prefs[Keys.UNLOCKED_SKINS].orEmpty()
                .mapNotNull { name -> BirdSkin.entries.firstOrNull { it.name == name } }
                .toSet() + BirdSkin.CLASSIC

            val newlyEarned = BirdSkin.newlyEligibleSkins(updatedPipes, existingUnlocked)
            newlyUnlocked = newlyEarned

            val mergedNames = (existingUnlocked + newlyEarned).map { it.name }.toSet()
            prefs[Keys.UNLOCKED_SKINS] = mergedNames
        }
        return newlyUnlocked
    }
}
