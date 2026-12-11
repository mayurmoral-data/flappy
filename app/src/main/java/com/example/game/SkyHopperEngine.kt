package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class StepResult(
    val world: WorldSnapshot,
    val scoredPoints: Int = 0,
    val didCollide: Boolean = false,
)

/**
 * Pure deterministic physics, obstacle generator, particle system, and collision detector
 * operating in height-normalized world units (Y in 0f..1f, X in 0f..aspectRatio).
 */
class SkyHopperEngine(
    private val random: Random = Random.Default,
) {
    private var nextId = 1L
    private fun allocId(): Long = nextId++

    fun createInitialWorld(aspectRatio: Float): WorldSnapshot {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.2f)
        val birdX = (safeAspect * 0.28f).coerceIn(0.14f, 0.40f)
        return WorldSnapshot(
            birdX = birdX,
            birdY = 0.41f,
            birdVelocityY = 0f,
            birdRotationDeg = 0f,
            wingPhase = 0f,
            clouds = createInitialClouds(safeAspect),
        )
    }

    private fun createInitialClouds(aspectRatio: Float): List<CloudSprite> = listOf(
        CloudSprite(x = aspectRatio * 0.16f, y = 0.14f, scale = 1.0f, speedFactor = 0.16f),
        CloudSprite(x = aspectRatio * 0.56f, y = 0.25f, scale = 0.80f, speedFactor = 0.11f),
        CloudSprite(x = aspectRatio * 0.92f, y = 0.12f, scale = 1.15f, speedFactor = 0.20f),
        CloudSprite(x = aspectRatio * 1.28f, y = 0.30f, scale = 0.90f, speedFactor = 0.14f),
    )

    fun stepIdle(
        world: WorldSnapshot,
        dt: Float,
        aspectRatio: Float,
        skin: BirdSkin = BirdSkin.CLASSIC,
    ): WorldSnapshot {
        val safeDt = dt.coerceIn(0f, 0.05f)
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.2f)
        val elapsed = world.elapsedTime + safeDt
        val birdX = (safeAspect * 0.28f).coerceIn(0.14f, 0.40f)
        val hoverY = 0.40f + sin(elapsed * 3.4f) * 0.022f
        val hoverRot = cos(elapsed * 3.4f) * 6f
        val wing = world.wingPhase + safeDt * 12f
        val blink = (world.blinkTimer + safeDt) % 3.8f

        val idleSpeed = 0.16f
        val trail = maybeEmitSkinTrail(world.particles, birdX, hoverY, skin, safeDt, elapsed)
        return world.copy(
            birdX = birdX,
            birdY = hoverY,
            birdRotationDeg = hoverRot,
            wingPhase = wing,
            blinkTimer = blink,
            elapsedTime = elapsed,
            groundScroll = (world.groundScroll + idleSpeed * safeDt) % 1f,
            farHillScroll = (world.farHillScroll + idleSpeed * 0.22f * safeDt) % 1f,
            nearHillScroll = (world.nearHillScroll + idleSpeed * 0.45f * safeDt) % 1f,
            clouds = advanceClouds(world.clouds, idleSpeed, safeDt, safeAspect),
            particles = (advanceParticles(world.particles, safeDt) + trail).takeLast(70),
        )
    }

    fun stepCountdown(world: WorldSnapshot, dt: Float, aspectRatio: Float): WorldSnapshot {
        val safeDt = dt.coerceIn(0f, 0.05f)
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.2f)
        val elapsed = world.elapsedTime + safeDt
        val birdX = (safeAspect * 0.28f).coerceIn(0.14f, 0.40f)
        val hoverY = 0.42f + sin(elapsed * 4.5f) * 0.015f
        return world.copy(
            birdX = birdX,
            birdY = hoverY,
            birdVelocityY = 0f,
            birdRotationDeg = 0f,
            wingPhase = world.wingPhase + safeDt * 14f,
            elapsedTime = elapsed,
            groundScroll = (world.groundScroll + 0.20f * safeDt) % 1f,
            farHillScroll = (world.farHillScroll + 0.045f * safeDt) % 1f,
            nearHillScroll = (world.nearHillScroll + 0.09f * safeDt) % 1f,
            clouds = advanceClouds(world.clouds, 0.20f, safeDt, safeAspect),
        )
    }

    fun applyFlap(world: WorldSnapshot, mode: DifficultyMode): WorldSnapshot {
        val puffParticles = buildList {
            addAll(world.particles)
            repeat(3) { idx ->
                add(
                    GameParticle(
                        id = allocId(),
                        x = world.birdX - 0.024f,
                        y = world.birdY + 0.012f + (idx - 1) * 0.008f,
                        vx = -0.14f - random.nextFloat() * 0.08f,
                        vy = 0.05f + (idx - 1) * 0.04f,
                        radius = 0.008f + random.nextFloat() * 0.005f,
                        life = 0.28f,
                        maxLife = 0.28f,
                        colorIndex = 0,
                        kind = ParticleKind.WIND_PUFF,
                    )
                )
            }
        }
        return world.copy(
            birdVelocityY = mode.flapVelocity,
            birdRotationDeg = -26f,
            wingPhase = world.wingPhase + 1.6f,
            particles = puffParticles.takeLast(60),
        )
    }

    fun stepPlaying(
        world: WorldSnapshot,
        dt: Float,
        mode: DifficultyMode,
        aspectRatio: Float,
        skin: BirdSkin = BirdSkin.CLASSIC,
    ): StepResult {
        val safeDt = dt.coerceIn(0f, 0.05f)
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.2f)
        val elapsed = world.elapsedTime + safeDt

        val birdX = (safeAspect * 0.28f).coerceIn(0.14f, 0.40f)
        val currentSpeed = (mode.baseSpeed + world.score * mode.speedRampPerPoint)
            .coerceAtMost(mode.maxSpeed)

        // Vertical bird physics
        var newVy = (world.birdVelocityY + mode.gravity * safeDt).coerceAtMost(1.15f)
        var newY = world.birdY + newVy * safeDt

        // Soft ceiling clamp so bird cannot fly over pipes off-screen
        val minY = world.birdRadius + 0.008f
        if (newY < minY) {
            newY = minY
            if (newVy < 0f) newVy = 0f
        }

        // Smooth velocity-driven tilt (-28 deg upward to +75 deg diving)
        val targetRot = when {
            newVy < 0f -> -26f
            else -> ((newVy / 0.85f) * 80f - 10f).coerceIn(-18f, 76f)
        }
        val smoothRot = world.birdRotationDeg + (targetRot - world.birdRotationDeg) * (safeDt * 11f).coerceAtMost(1f)
        val wingRate = if (newVy < 0.05f) 22f else 9f
        val newWingPhase = world.wingPhase + safeDt * wingRate

        // Move & spawn pipes
        val pipeWidth = 0.112f
        val movedPipes = world.pipes
            .map { it.copy(x = it.x - currentSpeed * safeDt) }
            .filter { it.x + it.width > -0.20f }
            .toMutableList()

        val spacing = (mode.pipeSpacing * 0.72f).coerceAtLeast(0.32f)
        val rightmostX = movedPipes.maxOfOrNull { it.x }
        val spawnThresholdX = safeAspect + pipeWidth * 0.5f
        if (rightmostX == null) {
            movedPipes.add(spawnPipe(x = spawnThresholdX + 0.12f, score = world.score, mode = mode, prevCenterY = null, groundTopY = world.groundTopY, pipeWidth = pipeWidth))
        } else if (spawnThresholdX - rightmostX >= spacing) {
            val prevCenter = movedPipes.lastOrNull()?.gapCenterY
            movedPipes.add(spawnPipe(x = rightmostX + spacing, score = world.score, mode = mode, prevCenterY = prevCenter, groundTopY = world.groundTopY, pipeWidth = pipeWidth))
        }

        // Check scoring
        var newScore = world.score
        var pointsGained = 0
        val extraParticles = mutableListOf<GameParticle>()
        val extraPopups = mutableListOf<FloatingScorePopup>()

        for (i in movedPipes.indices) {
            val p = movedPipes[i]
            if (!p.passed && p.x + p.width * 0.5f < birdX) {
                movedPipes[i] = p.copy(passed = true)
                newScore += 1
                pointsGained += 1
                extraParticles.addAll(createScoreSparkles(birdX, newY))
                extraPopups.add(
                    FloatingScorePopup(
                        id = allocId(),
                        x = birdX + 0.02f,
                        y = (newY - 0.06f).coerceAtLeast(0.08f),
                        text = "+1",
                        life = 0.75f,
                        maxLife = 0.75f,
                    )
                )
            }
        }

        // Advance particles & popups + cosmetic skin trail
        val trailParticles = maybeEmitSkinTrail(world.particles, birdX, newY, skin, safeDt, elapsed)
        val updatedParticles = (advanceParticles(world.particles, safeDt) + extraParticles + trailParticles).takeLast(75)
        val updatedPopups = (advancePopups(world.scorePopups, safeDt) + extraPopups).takeLast(8)

        // Check collisions
        val hitRadius = world.birdRadius * 0.80f
        val hitGround = newY + hitRadius >= world.groundTopY
        val hitPipe = movedPipes.any { pipe ->
            checkPipeCollision(
                birdX = birdX,
                birdY = newY,
                birdRadius = hitRadius,
                pipe = pipe,
                groundTopY = world.groundTopY,
            )
        }

        val collided = hitGround || hitPipe
        val finalY = if (hitGround) world.groundTopY - hitRadius else newY
        val finalParticles = if (collided) {
            (updatedParticles + createCollisionFeathers(birdX, finalY, skin)).takeLast(85)
        } else {
            updatedParticles
        }

        val nextWorld = world.copy(
            birdX = birdX,
            birdY = finalY,
            birdVelocityY = if (collided) 0f else newVy,
            birdRotationDeg = if (collided) 38f else smoothRot,
            wingPhase = newWingPhase,
            elapsedTime = elapsed,
            groundScroll = (world.groundScroll + currentSpeed * safeDt) % 1f,
            farHillScroll = (world.farHillScroll + currentSpeed * 0.22f * safeDt) % 1f,
            nearHillScroll = (world.nearHillScroll + currentSpeed * 0.45f * safeDt) % 1f,
            clouds = advanceClouds(world.clouds, currentSpeed, safeDt, safeAspect),
            pipes = movedPipes,
            particles = finalParticles,
            scorePopups = updatedPopups,
            score = newScore,
            shakeIntensity = if (collided) 1.0f else (world.shakeIntensity - safeDt * 3.5f).coerceAtLeast(0f),
            flashAlpha = if (collided) 0.75f else (world.flashAlpha - safeDt * 3.8f).coerceAtLeast(0f),
        )

        return StepResult(
            world = nextWorld,
            scoredPoints = pointsGained,
            didCollide = collided,
        )
    }

    fun stepGameOverEffects(world: WorldSnapshot, dt: Float): WorldSnapshot {
        val safeDt = dt.coerceIn(0f, 0.05f)
        val hitRadius = world.birdRadius * 0.80f
        var vy = world.birdVelocityY
        var y = world.birdY
        var rot = world.birdRotationDeg
        if (y + hitRadius < world.groundTopY) {
            vy = (vy + 2.2f * safeDt).coerceAtMost(1.4f)
            y = (y + vy * safeDt).coerceAtMost(world.groundTopY - hitRadius)
            rot = (rot + 240f * safeDt).coerceAtMost(88f)
        }
        return world.copy(
            birdY = y,
            birdVelocityY = vy,
            birdRotationDeg = rot,
            particles = advanceParticles(world.particles, safeDt),
            scorePopups = advancePopups(world.scorePopups, safeDt),
            shakeIntensity = (world.shakeIntensity - safeDt * 3.4f).coerceAtLeast(0f),
            flashAlpha = (world.flashAlpha - safeDt * 3.2f).coerceAtLeast(0f),
        )
    }

    private fun spawnPipe(
        x: Float,
        score: Int,
        mode: DifficultyMode,
        prevCenterY: Float?,
        groundTopY: Float,
        pipeWidth: Float,
    ): PipeObstacle {
        val gapHeight = (mode.initialGapHeight - score * mode.gapShrinkPerPoint)
            .coerceAtLeast(mode.minGapHeight)
        val margin = 0.11f + gapHeight / 2f
        val minCenter = margin
        val maxCenter = (groundTopY - margin).coerceAtLeast(minCenter + 0.02f)

        val center = if (prevCenterY != null) {
            val low = (prevCenterY - 0.30f).coerceAtLeast(minCenter)
            val high = (prevCenterY + 0.30f).coerceAtMost(maxCenter)
            low + random.nextFloat() * (high - low).coerceAtLeast(0.01f)
        } else {
            minCenter + random.nextFloat() * (maxCenter - minCenter).coerceAtLeast(0.01f)
        }

        return PipeObstacle(
            id = allocId(),
            x = x,
            gapCenterY = center,
            gapHeight = gapHeight,
            width = pipeWidth,
            passed = false,
        )
    }

    fun checkPipeCollision(
        birdX: Float,
        birdY: Float,
        birdRadius: Float,
        pipe: PipeObstacle,
        groundTopY: Float,
    ): Boolean {
        val halfGap = pipe.gapHeight * 0.5f
        val gapTop = (pipe.gapCenterY - halfGap).coerceAtLeast(0.04f)
        val gapBottom = (pipe.gapCenterY + halfGap).coerceAtMost(groundTopY - 0.04f)
        val capOverhang = 0.010f
        val capHeight = 0.036f

        // Top shaft
        if (circleIntersectsRect(
                cx = birdX, cy = birdY, r = birdRadius,
                left = pipe.x, top = -0.5f,
                right = pipe.x + pipe.width, bottom = gapTop - capHeight,
            )
        ) return true

        // Top rim cap
        if (circleIntersectsRect(
                cx = birdX, cy = birdY, r = birdRadius,
                left = pipe.x - capOverhang, top = gapTop - capHeight,
                right = pipe.x + pipe.width + capOverhang, bottom = gapTop,
            )
        ) return true

        // Bottom rim cap
        if (circleIntersectsRect(
                cx = birdX, cy = birdY, r = birdRadius,
                left = pipe.x - capOverhang, top = gapBottom,
                right = pipe.x + pipe.width + capOverhang, bottom = gapBottom + capHeight,
            )
        ) return true

        // Bottom shaft
        if (circleIntersectsRect(
                cx = birdX, cy = birdY, r = birdRadius,
                left = pipe.x, top = gapBottom + capHeight,
                right = pipe.x + pipe.width, bottom = groundTopY,
            )
        ) return true

        return false
    }

    private fun circleIntersectsRect(
        cx: Float,
        cy: Float,
        r: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): Boolean {
        val closestX = cx.coerceIn(left, right)
        val closestY = cy.coerceIn(top, bottom)
        val dx = cx - closestX
        val dy = cy - closestY
        return dx * dx + dy * dy < r * r
    }

    private fun advanceClouds(
        clouds: List<CloudSprite>,
        baseSpeed: Float,
        dt: Float,
        aspectRatio: Float,
    ): List<CloudSprite> = clouds.map { c ->
        val nextX = c.x - baseSpeed * c.speedFactor * dt
        if (nextX < -0.25f) {
            c.copy(
                x = aspectRatio + 0.22f + random.nextFloat() * 0.15f,
                y = 0.08f + random.nextFloat() * 0.25f,
            )
        } else {
            c.copy(x = nextX)
        }
    }

    private fun createScoreSparkles(x: Float, y: Float): List<GameParticle> =
        List(12) { idx ->
            val angle = (idx / 12.0) * 2.0 * PI + random.nextDouble(-0.2, 0.2)
            val speed = 0.16f + random.nextFloat() * 0.22f
            GameParticle(
                id = allocId(),
                x = x,
                y = y,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() - 0.08f,
                radius = 0.008f + random.nextFloat() * 0.006f,
                life = 0.55f,
                maxLife = 0.55f,
                colorIndex = idx % 3,
                kind = ParticleKind.SCORE_STAR,
                rotation = random.nextFloat() * 360f,
            )
        }

    private fun createCollisionFeathers(x: Float, y: Float, skin: BirdSkin): List<GameParticle> =
        List(14) { idx ->
            val angle = (idx / 14.0) * 2.0 * PI + random.nextDouble(-0.25, 0.25)
            val speed = 0.18f + random.nextFloat() * 0.28f
            GameParticle(
                id = allocId(),
                x = x,
                y = y,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() - 0.15f,
                radius = 0.011f + random.nextFloat() * 0.006f,
                life = 0.75f,
                maxLife = 0.75f,
                colorIndex = idx % 3,
                kind = ParticleKind.FEATHER,
                rotation = random.nextFloat() * 360f,
                skinHint = skin,
            )
        }

    private fun maybeEmitSkinTrail(
        existing: List<GameParticle>,
        birdX: Float,
        birdY: Float,
        skin: BirdSkin,
        dt: Float,
        elapsed: Float,
    ): List<GameParticle> {
        val emitChance = when (skin) {
            BirdSkin.FIRE, BirdSkin.MAGIC, BirdSkin.RAINBOW -> (dt * 26f).coerceAtMost(0.95f)
            BirdSkin.GOLDEN, BirdSkin.SHADOW -> (dt * 16f).coerceAtMost(0.7f)
            else -> 0f
        }
        if (emitChance <= 0f || existing.count { it.kind == ParticleKind.SKIN_TRAIL } > 22) {
            return emptyList()
        }
        if (random.nextFloat() > emitChance) return emptyList()
        val colorIdx = ((elapsed * 12f).toInt() + random.nextInt(6)) % 6
        return listOf(
            GameParticle(
                id = allocId(),
                x = birdX - 0.025f + random.nextFloat() * 0.01f,
                y = birdY + (random.nextFloat() - 0.5f) * 0.024f,
                vx = -0.14f - random.nextFloat() * 0.08f,
                vy = (random.nextFloat() - 0.5f) * 0.09f,
                radius = 0.0065f + random.nextFloat() * 0.0045f,
                life = 0.42f,
                maxLife = 0.42f,
                colorIndex = colorIdx,
                kind = ParticleKind.SKIN_TRAIL,
                rotation = random.nextFloat() * 360f,
                skinHint = skin,
            )
        )
    }

    private fun advanceParticles(particles: List<GameParticle>, dt: Float): List<GameParticle> =
        particles.mapNotNull { p ->
            val nextLife = p.life - dt
            if (nextLife <= 0f) null
            else {
                val grav = when (p.kind) {
                    ParticleKind.FEATHER -> 0.55f
                    ParticleKind.SCORE_STAR -> 0.30f
                    ParticleKind.WIND_PUFF -> -0.05f
                    ParticleKind.SKIN_TRAIL -> -0.06f
                }
                p.copy(
                    x = p.x + p.vx * dt,
                    y = p.y + p.vy * dt,
                    vy = p.vy + grav * dt,
                    life = nextLife,
                    rotation = p.rotation + 160f * dt,
                )
            }
        }

    private fun advancePopups(popups: List<FloatingScorePopup>, dt: Float): List<FloatingScorePopup> =
        popups.mapNotNull { pop ->
            val nextLife = pop.life - dt
            if (nextLife <= 0f) null
            else pop.copy(y = pop.y - 0.12f * dt, life = nextLife)
        }
}
