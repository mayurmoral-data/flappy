package com.example.game

enum class DifficultyMode(
    val labelResName: String,
    val baseSpeed: Float,
    val maxSpeed: Float,
    val speedRampPerPoint: Float,
    val gravity: Float,
    val flapVelocity: Float,
    val initialGapHeight: Float,
    val minGapHeight: Float,
    val gapShrinkPerPoint: Float,
    val pipeSpacing: Float,
) {
    EASY(
        labelResName = "Easy",
        baseSpeed = 0.30f,
        maxSpeed = 0.46f,
        speedRampPerPoint = 0.0045f,
        gravity = 1.65f,
        flapVelocity = -0.60f,
        initialGapHeight = 0.30f,
        minGapHeight = 0.24f,
        gapShrinkPerPoint = 0.0018f,
        pipeSpacing = 0.62f,
    ),
    NORMAL(
        labelResName = "Normal",
        baseSpeed = 0.37f,
        maxSpeed = 0.56f,
        speedRampPerPoint = 0.006f,
        gravity = 1.95f,
        flapVelocity = -0.66f,
        initialGapHeight = 0.255f,
        minGapHeight = 0.195f,
        gapShrinkPerPoint = 0.0022f,
        pipeSpacing = 0.56f,
    ),
    HARD(
        labelResName = "Hard",
        baseSpeed = 0.44f,
        maxSpeed = 0.66f,
        speedRampPerPoint = 0.0075f,
        gravity = 2.25f,
        flapVelocity = -0.71f,
        initialGapHeight = 0.22f,
        minGapHeight = 0.165f,
        gapShrinkPerPoint = 0.0025f,
        pipeSpacing = 0.50f,
    ),
}

enum class BirdSkin(
    val displayName: String,
    val unlockPipesRequired: Int,
    val tagline: String,
) {
    CLASSIC("Classic Bird", 0, "Unlocked by default"),
    BLUE("Blue Bird", 10, "Cross 10 pipes"),
    FIRE("Fire Bird", 20, "Cross 20 pipes"),
    JUNGLE("Jungle Bird", 35, "Cross 35 pipes"),
    MAGIC("Magic Bird", 50, "Cross 50 pipes"),
    GOLDEN("Golden Bird", 75, "Cross 75 pipes"),
    SHADOW("Shadow Bird", 100, "Cross 100 pipes"),
    RAINBOW("Rainbow Bird", 150, "Cross 150 pipes");

    companion object {
        fun fromName(name: String?): BirdSkin =
            entries.firstOrNull { it.name == name } ?: CLASSIC

        fun nextLockedSkin(unlocked: Set<BirdSkin>): BirdSkin? =
            entries.firstOrNull { it !in unlocked }

        fun newlyEligibleSkins(totalPipesCrossed: Int, alreadyUnlocked: Set<BirdSkin>): List<BirdSkin> =
            entries.filter { it.unlockPipesRequired <= totalPipesCrossed && it !in alreadyUnlocked }
    }
}

enum class MedalTier(val title: String, val minScore: Int) {
    NONE("Keep Flying", 0),
    BRONZE("Bronze Wing", 5),
    SILVER("Silver Sky", 15),
    GOLD("Gold Ace", 30),
    PLATINUM("Sky Legend", 50);

    companion object {
        fun fromScore(score: Int): MedalTier = when {
            score >= PLATINUM.minScore -> PLATINUM
            score >= GOLD.minScore -> GOLD
            score >= SILVER.minScore -> SILVER
            score >= BRONZE.minScore -> BRONZE
            else -> NONE
        }
    }
}

data class PipeObstacle(
    val id: Long,
    val x: Float,
    val gapCenterY: Float,
    val gapHeight: Float,
    val width: Float = 0.135f,
    val passed: Boolean = false,
)

enum class ParticleKind {
    SCORE_STAR,
    FEATHER,
    WIND_PUFF,
    SKIN_TRAIL,
}

data class GameParticle(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val life: Float,
    val maxLife: Float,
    val colorIndex: Int,
    val kind: ParticleKind,
    val rotation: Float = 0f,
    val skinHint: BirdSkin = BirdSkin.CLASSIC,
)

data class FloatingScorePopup(
    val id: Long,
    val x: Float,
    val y: Float,
    val text: String,
    val life: Float,
    val maxLife: Float,
)

data class CloudSprite(
    val x: Float,
    val y: Float,
    val scale: Float,
    val speedFactor: Float,
)

data class WorldSnapshot(
    val birdX: Float = 0.28f,
    val birdY: Float = 0.42f,
    val birdVelocityY: Float = 0f,
    val birdRotationDeg: Float = 0f,
    val wingPhase: Float = 0f,
    val blinkTimer: Float = 0f,
    val groundScroll: Float = 0f,
    val farHillScroll: Float = 0f,
    val nearHillScroll: Float = 0f,
    val clouds: List<CloudSprite> = defaultClouds(),
    val pipes: List<PipeObstacle> = emptyList(),
    val particles: List<GameParticle> = emptyList(),
    val scorePopups: List<FloatingScorePopup> = emptyList(),
    val score: Int = 0,
    val shakeIntensity: Float = 0f,
    val flashAlpha: Float = 0f,
    val elapsedTime: Float = 0f,
    val groundTopY: Float = 0.86f,
    val birdRadius: Float = 0.030f,
) {
    companion object {
        fun defaultClouds(): List<CloudSprite> = listOf(
            CloudSprite(x = 0.15f, y = 0.14f, scale = 1.0f, speedFactor = 0.18f),
            CloudSprite(x = 0.52f, y = 0.24f, scale = 0.78f, speedFactor = 0.12f),
            CloudSprite(x = 0.85f, y = 0.11f, scale = 1.15f, speedFactor = 0.22f),
            CloudSprite(x = 1.18f, y = 0.30f, scale = 0.88f, speedFactor = 0.15f),
        )
    }
}

sealed interface GameScreenState {
    data object StartMenu : GameScreenState
    data class Countdown(val secondsRemaining: Int) : GameScreenState
    data object Playing : GameScreenState
    data object Paused : GameScreenState
    data class SkinUnlocked(
        val skin: BirdSkin,
        val remainingQueue: List<BirdSkin> = emptyList(),
    ) : GameScreenState
    data class GameOver(val isNewBest: Boolean, val medal: MedalTier) : GameScreenState
}

data class GameSettings(
    val selectedDifficulty: DifficultyMode = DifficultyMode.NORMAL,
    val bestScoreEasy: Int = 0,
    val bestScoreNormal: Int = 0,
    val bestScoreHard: Int = 0,
    val musicVolume: Float = 0.7f,
    val sfxVolume: Float = 0.85f,
    val isMuted: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val totalPipesCrossed: Int = 0,
    val unlockedSkins: Set<BirdSkin> = setOf(BirdSkin.CLASSIC),
    val selectedSkin: BirdSkin = BirdSkin.CLASSIC,
) {
    fun bestScoreFor(mode: DifficultyMode): Int = when (mode) {
        DifficultyMode.EASY -> bestScoreEasy
        DifficultyMode.NORMAL -> bestScoreNormal
        DifficultyMode.HARD -> bestScoreHard
    }

    val overallBestScore: Int
        get() = maxOf(bestScoreEasy, bestScoreNormal, bestScoreHard)
}

data class GameUiState(
    val screenState: GameScreenState = GameScreenState.StartMenu,
    val world: WorldSnapshot = WorldSnapshot(),
    val settings: GameSettings = GameSettings(),
    val showSettingsDialog: Boolean = false,
    val showSkinsScreen: Boolean = false,
    val showTutorialOverlay: Boolean = false,
    val pendingStartAfterTutorial: Boolean = false,
    val scorePulseKey: Int = 0,
) {
    val activeBestScore: Int
        get() = settings.bestScoreFor(settings.selectedDifficulty)
}
