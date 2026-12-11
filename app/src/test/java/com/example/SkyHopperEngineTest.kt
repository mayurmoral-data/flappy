package com.example

import com.example.audio.ChiptuneSynthesizer
import com.example.game.BirdSkin
import com.example.game.DifficultyMode
import com.example.game.PipeObstacle
import com.example.game.SkyHopperEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SkyHopperEngineTest {

    @Test
    fun `flap applies upward velocity and gravity pulls bird down`() {
        val engine = SkyHopperEngine(Random(123))
        val initial = engine.createInitialWorld(aspectRatio = 0.5625f)
        val flapped = engine.applyFlap(initial, DifficultyMode.NORMAL)
        assertTrue(flapped.birdVelocityY < 0f)

        var world = flapped
        repeat(30) {
            world = engine.stepPlaying(world, dt = 0.03f, mode = DifficultyMode.NORMAL, aspectRatio = 0.5625f).world
        }
        assertTrue("Gravity should pull bird downward", world.birdVelocityY > 0f)
    }

    @Test
    fun `changing bird skin does not alter physics or collision`() {
        val pipe = PipeObstacle(
            id = 5L,
            x = 0.14f,
            gapCenterY = 0.41f,
            gapHeight = 0.255f,
            width = 0.112f,
            passed = false,
        )

        val classicEngine = SkyHopperEngine(Random(42))
        val rainbowEngine = SkyHopperEngine(Random(42))
        val start = classicEngine.createInitialWorld(0.5625f).copy(pipes = listOf(pipe))

        val rClassic = classicEngine.stepPlaying(start, 0.016f, DifficultyMode.NORMAL, 0.5625f, BirdSkin.CLASSIC)
        val rRainbow = rainbowEngine.stepPlaying(start, 0.016f, DifficultyMode.NORMAL, 0.5625f, BirdSkin.RAINBOW)

        assertEquals(rClassic.world.birdY, rRainbow.world.birdY, 0.00001f)
        assertEquals(rClassic.world.birdVelocityY, rRainbow.world.birdVelocityY, 0.00001f)
        assertEquals(rClassic.world.birdRadius, rRainbow.world.birdRadius, 0.00001f)
        assertEquals(rClassic.scoredPoints, rRainbow.scoredPoints)
        assertEquals(rClassic.didCollide, rRainbow.didCollide)
    }

    @Test
    fun `bird skin milestones match specification`() {
        assertEquals(8, BirdSkin.entries.size)
        assertEquals(0, BirdSkin.CLASSIC.unlockPipesRequired)
        assertEquals(10, BirdSkin.BLUE.unlockPipesRequired)
        assertEquals(20, BirdSkin.FIRE.unlockPipesRequired)
        assertEquals(35, BirdSkin.JUNGLE.unlockPipesRequired)
        assertEquals(50, BirdSkin.MAGIC.unlockPipesRequired)
        assertEquals(75, BirdSkin.GOLDEN.unlockPipesRequired)
        assertEquals(100, BirdSkin.SHADOW.unlockPipesRequired)
        assertEquals(150, BirdSkin.RAINBOW.unlockPipesRequired)

        assertEquals(BirdSkin.BLUE, BirdSkin.nextLockedSkin(setOf(BirdSkin.CLASSIC)))
        assertNull(BirdSkin.nextLockedSkin(BirdSkin.entries.toSet()))
    }

    @Test
    fun `passing a pipe increments score and emits particles`() {
        val engine = SkyHopperEngine(Random(7))
        val base = engine.createInitialWorld(aspectRatio = 0.5625f)
        val pipeRightBeforeBird = PipeObstacle(
            id = 1L,
            x = base.birdX - 0.055f,
            gapCenterY = base.birdY,
            gapHeight = 0.30f,
            width = 0.112f,
            passed = false,
        )
        val world = base.copy(pipes = listOf(pipeRightBeforeBird))
        val res = engine.stepPlaying(world, dt = 0.03f, mode = DifficultyMode.EASY, aspectRatio = 0.5625f)

        assertFalse(res.didCollide)
        assertEquals(1, res.scoredPoints)
        assertEquals(1, res.world.score)
        assertTrue(res.world.particles.isNotEmpty())
        assertEquals(1, res.world.scorePopups.size)
    }

    @Test
    fun `hitting pipe or ground triggers collision`() {
        val engine = SkyHopperEngine(Random(99))
        val base = engine.createInitialWorld(aspectRatio = 0.5625f)

        val blockingPipe = PipeObstacle(
            id = 10L,
            x = base.birdX - 0.02f,
            gapCenterY = 0.72f,
            gapHeight = 0.20f,
            width = 0.112f,
            passed = false,
        )
        val pipeResult = engine.stepPlaying(
            world = base.copy(pipes = listOf(blockingPipe)),
            dt = 0.016f,
            mode = DifficultyMode.NORMAL,
            aspectRatio = 0.5625f,
        )
        assertTrue("Bird hitting upper pipe must collide", pipeResult.didCollide)

        val groundWorld = base.copy(birdY = base.groundTopY - 0.01f, birdVelocityY = 0.5f)
        val groundResult = engine.stepPlaying(
            world = groundWorld,
            dt = 0.016f,
            mode = DifficultyMode.NORMAL,
            aspectRatio = 0.5625f,
        )
        assertTrue("Bird hitting ground must collide", groundResult.didCollide)
    }

    @Test
    fun `synthesizer generates valid WAV headers including skin unlock fanfare`() {
        val menu = ChiptuneSynthesizer.generateMenuMusicPcm()
        val gameplay = ChiptuneSynthesizer.generateGameplayMusicPcm()
        assertTrue(menu.size > 44100)
        assertTrue(gameplay.size > 44100)

        val wavs = listOf(
            ChiptuneSynthesizer.generateFlapWav(),
            ChiptuneSynthesizer.generateScoreWav(),
            ChiptuneSynthesizer.generateCrashWav(),
            ChiptuneSynthesizer.generateGameOverWav(),
            ChiptuneSynthesizer.generateClickWav(),
            ChiptuneSynthesizer.generateCountdownTickWav(false),
            ChiptuneSynthesizer.generateCountdownTickWav(true),
            ChiptuneSynthesizer.generateSkinUnlockWav(),
        )
        wavs.forEach { wav ->
            assertTrue(wav.size > 44)
            assertEquals('R'.code.toByte(), wav[0])
            assertEquals('I'.code.toByte(), wav[1])
            assertEquals('F'.code.toByte(), wav[2])
            assertEquals('F'.code.toByte(), wav[3])
            assertEquals('W'.code.toByte(), wav[8])
            assertEquals('A'.code.toByte(), wav[9])
            assertEquals('V'.code.toByte(), wav[10])
            assertEquals('E'.code.toByte(), wav[11])
        }
    }
}
