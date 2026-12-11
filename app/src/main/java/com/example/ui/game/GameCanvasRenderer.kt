package com.example.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.BirdSkin
import com.example.game.CloudSprite
import com.example.game.GameParticle
import com.example.game.ParticleKind
import com.example.game.PipeObstacle
import com.example.game.WorldSnapshot
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadePlayOrange
import com.example.ui.theme.ArcadeTeal
import com.example.ui.theme.BirdBeakDark
import com.example.ui.theme.BirdBeakOrange
import com.example.ui.theme.BirdBellyCream
import com.example.ui.theme.BirdBodyGold
import com.example.ui.theme.BirdCheekRosy
import com.example.ui.theme.BirdWingAmber
import com.example.ui.theme.CloudShadow
import com.example.ui.theme.CloudWhite
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.GroundDirtDark
import com.example.ui.theme.GroundDirtLight
import com.example.ui.theme.GroundGrassBorder
import com.example.ui.theme.GroundGrassStripe
import com.example.ui.theme.GroundGrassTop
import com.example.ui.theme.HillFarDay
import com.example.ui.theme.HillMidDay
import com.example.ui.theme.HillNearDay
import com.example.ui.theme.PipeBodyMain
import com.example.ui.theme.PipeHighlight
import com.example.ui.theme.PipeOutline
import com.example.ui.theme.PipeShadow
import com.example.ui.theme.SkyDayBottom
import com.example.ui.theme.SkyDayTop
import com.example.ui.theme.SkyNightBottom
import com.example.ui.theme.SkyNightTop
import com.example.ui.theme.SkySunsetBottom
import com.example.ui.theme.SkySunsetMid
import com.example.ui.theme.SkySunsetTop
import com.example.ui.theme.SunGlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SkyHopperWorldCanvas(
    world: WorldSnapshot,
    selectedSkin: BirdSkin,
    isGameOver: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        val h = size.height
        val w = size.width
        if (h <= 0f || w <= 0f) return@Canvas

        // Shake offset on collision
        val shakePx = world.shakeIntensity * h * 0.016f
        val shakeX = if (shakePx > 0.2f) sin(world.elapsedTime * 90f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) cos(world.elapsedTime * 110f) * shakePx * 0.7f else 0f

        translate(left = shakeX, top = shakeY) {
            val skyProgress = computeSkyBlend(world.score)
            drawSkyBackdrop(w = w, h = h, skyBlend = skyProgress, elapsed = world.elapsedTime)

            // Drifting volumetric clouds
            world.clouds.forEach { cloud ->
                drawCartoonCloud(cloud = cloud, unit = h, nightAlpha = skyProgress.nightFactor)
            }

            // Parallax hills
            val groundTopPx = world.groundTopY * h
            drawParallaxHills(
                w = w,
                h = h,
                groundTopPx = groundTopPx,
                farScroll = world.farHillScroll,
                nearScroll = world.nearHillScroll,
                nightFactor = skyProgress.nightFactor,
                sunsetFactor = skyProgress.sunsetFactor,
            )

            // Green pipes with detailed 3D cartoon shading & rivets
            world.pipes.forEach { pipe ->
                drawDetailedPipePair(pipe = pipe, unit = h, groundTopPx = groundTopPx)
            }

            // Scrolling foreground turf & soil
            drawScrollingGround(
                w = w,
                h = h,
                groundTopPx = groundTopPx,
                scroll = world.groundScroll,
            )

            // Particles behind/around bird
            world.particles.forEach { particle ->
                drawParticle(particle = particle, unit = h)
            }

            // Expressive cartoon bird with selected skin
            drawStyledBird(
                cx = world.birdX * h,
                cy = world.birdY * h,
                r = world.birdRadius * h,
                rotationDeg = world.birdRotationDeg,
                wingPhase = world.wingPhase,
                blinkTimer = world.blinkTimer,
                elapsedTime = world.elapsedTime,
                skin = selectedSkin,
                isGameOver = isGameOver,
            )

            // Floating +1 popups
            drawScorePopups(
                world = world,
                unit = h,
                textMeasurer = textMeasurer,
            )
        }

        // Impact white flash
        if (world.flashAlpha > 0.01f) {
            drawRect(
                color = Color.White.copy(alpha = world.flashAlpha.coerceIn(0f, 0.8f)),
                size = size,
            )
        }
    }
}

private data class SkyBlend(
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
    val sunsetFactor: Float,
    val nightFactor: Float,
)

private fun computeSkyBlend(score: Int): SkyBlend {
    // 0..8: Day | 9..20: Sunset | 21..32+: Starry Night (gentle cyclic return every 45 points)
    val cycleScore = score % 48
    return when {
        cycleScore < 8 -> SkyBlend(
            topColor = SkyDayTop,
            midColor = lerp(SkyDayTop, SkyDayBottom, 0.55f),
            bottomColor = SkyDayBottom,
            sunsetFactor = 0f,
            nightFactor = 0f,
        )
        cycleScore < 16 -> {
            val t = ((cycleScore - 8) / 8f).coerceIn(0f, 1f)
            SkyBlend(
                topColor = lerp(SkyDayTop, SkySunsetTop, t),
                midColor = lerp(lerp(SkyDayTop, SkyDayBottom, 0.55f), SkySunsetMid, t),
                bottomColor = lerp(SkyDayBottom, SkySunsetBottom, t),
                sunsetFactor = t,
                nightFactor = 0f,
            )
        }
        cycleScore < 24 -> {
            SkyBlend(
                topColor = SkySunsetTop,
                midColor = SkySunsetMid,
                bottomColor = SkySunsetBottom,
                sunsetFactor = 1f,
                nightFactor = 0f,
            )
        }
        cycleScore < 32 -> {
            val t = ((cycleScore - 24) / 8f).coerceIn(0f, 1f)
            SkyBlend(
                topColor = lerp(SkySunsetTop, SkyNightTop, t),
                midColor = lerp(SkySunsetMid, lerp(SkyNightTop, SkyNightBottom, 0.5f), t),
                bottomColor = lerp(SkySunsetBottom, SkyNightBottom, t),
                sunsetFactor = 1f - t,
                nightFactor = t,
            )
        }
        cycleScore < 42 -> {
            SkyBlend(
                topColor = SkyNightTop,
                midColor = lerp(SkyNightTop, SkyNightBottom, 0.5f),
                bottomColor = SkyNightBottom,
                sunsetFactor = 0f,
                nightFactor = 1f,
            )
        }
        else -> {
            val t = ((cycleScore - 42) / 6f).coerceIn(0f, 1f)
            SkyBlend(
                topColor = lerp(SkyNightTop, SkyDayTop, t),
                midColor = lerp(lerp(SkyNightTop, SkyNightBottom, 0.5f), lerp(SkyDayTop, SkyDayBottom, 0.55f), t),
                bottomColor = lerp(SkyNightBottom, SkyDayBottom, t),
                sunsetFactor = 0f,
                nightFactor = 1f - t,
            )
        }
    }
}

private fun DrawScope.drawSkyBackdrop(
    w: Float,
    h: Float,
    skyBlend: SkyBlend,
    elapsed: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(
            0f to skyBlend.topColor,
            0.55f to skyBlend.midColor,
            1f to skyBlend.bottomColor,
        ),
        size = Size(w, h),
    )

    // Twinkling stars at night
    if (skyBlend.nightFactor > 0.05f) {
        val starCoords = listOf(
            0.12f to 0.08f, 0.25f to 0.17f, 0.39f to 0.06f, 0.54f to 0.21f,
            0.68f to 0.10f, 0.81f to 0.16f, 0.91f to 0.07f, 0.18f to 0.31f,
            0.46f to 0.29f, 0.74f to 0.28f, 0.88f to 0.34f, 0.06f to 0.22f,
        )
        starCoords.forEachIndexed { idx, (sx, sy) ->
            val twinkle = 0.55f + 0.45f * sin(elapsed * 2.8f + idx * 1.3f)
            drawCircle(
                color = Color.White.copy(alpha = skyBlend.nightFactor * twinkle),
                radius = (2.2f + (idx % 3)) * (h / 800f).coerceAtLeast(0.8f),
                center = Offset(w * sx, h * sy),
            )
        }

        // Crescent Moon
        val moonCenter = Offset(w * 0.80f, h * 0.16f)
        val moonR = h * 0.045f
        drawCircle(
            color = SunGlow.copy(alpha = skyBlend.nightFactor * 0.22f),
            radius = moonR * 1.65f,
            center = moonCenter,
        )
        drawCircle(
            color = Color(0xFFFEF9C3).copy(alpha = skyBlend.nightFactor),
            radius = moonR,
            center = moonCenter,
        )
        drawCircle(
            color = skyBlend.topColor.copy(alpha = skyBlend.nightFactor),
            radius = moonR * 0.86f,
            center = Offset(moonCenter.x + moonR * 0.34f, moonCenter.y - moonR * 0.18f),
        )
    }

    // Warm Sun during Day / Sunset
    val sunAlpha = (1f - skyBlend.nightFactor).coerceIn(0f, 1f)
    if (sunAlpha > 0.05f) {
        val sunY = h * (0.17f + skyBlend.sunsetFactor * 0.26f)
        val sunCenter = Offset(w * 0.78f, sunY)
        val sunRadius = h * 0.052f
        val sunColor = lerp(SunGlow, Color(0xFFFB923C), skyBlend.sunsetFactor)
        drawCircle(
            color = sunColor.copy(alpha = 0.20f * sunAlpha),
            radius = sunRadius * 2.1f,
            center = sunCenter,
        )
        drawCircle(
            color = sunColor.copy(alpha = 0.38f * sunAlpha),
            radius = sunRadius * 1.45f,
            center = sunCenter,
        )
        drawCircle(
            color = sunColor.copy(alpha = sunAlpha),
            radius = sunRadius,
            center = sunCenter,
        )
    }
}

private fun DrawScope.drawCartoonCloud(
    cloud: CloudSprite,
    unit: Float,
    nightAlpha: Float,
) {
    val cx = cloud.x * unit
    val cy = cloud.y * unit
    val s = cloud.scale * unit * 0.048f
    val topCol = lerp(CloudWhite, Color(0xFF94A3B8), nightAlpha * 0.6f)
    val shadowCol = lerp(CloudShadow, Color(0xFF64748B), nightAlpha * 0.6f)

    // Soft bottom shadow layer
    drawCircle(color = shadowCol, radius = s * 0.95f, center = Offset(cx - s * 0.95f, cy + s * 0.22f))
    drawCircle(color = shadowCol, radius = s * 1.15f, center = Offset(cx, cy + s * 0.14f))
    drawCircle(color = shadowCol, radius = s * 0.90f, center = Offset(cx + s * 0.95f, cy + s * 0.24f))

    // Fluffy white puffs
    drawCircle(color = topCol, radius = s * 0.90f, center = Offset(cx - s * 0.95f, cy + s * 0.08f))
    drawCircle(color = topCol, radius = s * 1.25f, center = Offset(cx - s * 0.15f, cy - s * 0.22f))
    drawCircle(color = topCol, radius = s * 1.05f, center = Offset(cx + s * 0.60f, cy - s * 0.05f))
    drawCircle(color = topCol, radius = s * 0.82f, center = Offset(cx + s * 1.15f, cy + s * 0.14f))
    drawRoundRect(
        color = topCol,
        topLeft = Offset(cx - s * 1.65f, cy - s * 0.05f),
        size = Size(s * 3.4f, s * 0.95f),
        cornerRadius = CornerRadius(s * 0.5f, s * 0.5f),
    )
}

private fun DrawScope.drawParallaxHills(
    w: Float,
    h: Float,
    groundTopPx: Float,
    farScroll: Float,
    nearScroll: Float,
    nightFactor: Float,
    sunsetFactor: Float,
) {
    val farColorBase = lerp(HillFarDay, Color(0xFFA78BFA), sunsetFactor * 0.5f)
    val farColor = lerp(farColorBase, Color(0xFF1E293B), nightFactor * 0.72f)
    val midColorBase = lerp(HillMidDay, Color(0xFF059669), sunsetFactor * 0.4f)
    val midColor = lerp(midColorBase, Color(0xFF0F3D3E), nightFactor * 0.72f)
    val nearColor = lerp(HillNearDay, Color(0xFF064E3B), nightFactor * 0.75f)

    // Far hills
    val hillSpan = h * 0.42f
    val farOffset = -(farScroll * hillSpan) % hillSpan
    var x = farOffset - hillSpan
    while (x < w + hillSpan) {
        drawCircle(
            color = farColor,
            radius = hillSpan * 0.62f,
            center = Offset(x + hillSpan * 0.5f, groundTopPx + hillSpan * 0.25f),
        )
        x += hillSpan * 0.85f
    }

    // Near lush rolling hills + rounded bushes
    val nearSpan = h * 0.30f
    val nearOffset = -(nearScroll * nearSpan) % nearSpan
    var nx = nearOffset - nearSpan
    while (nx < w + nearSpan) {
        drawCircle(
            color = midColor,
            radius = nearSpan * 0.48f,
            center = Offset(nx + nearSpan * 0.45f, groundTopPx + nearSpan * 0.20f),
        )
        drawCircle(
            color = nearColor,
            radius = nearSpan * 0.24f,
            center = Offset(nx + nearSpan * 0.18f, groundTopPx - nearSpan * 0.01f),
        )
        drawCircle(
            color = nearColor,
            radius = nearSpan * 0.19f,
            center = Offset(nx + nearSpan * 0.35f, groundTopPx + nearSpan * 0.02f),
        )
        nx += nearSpan * 0.78f
    }
}

private fun DrawScope.drawDetailedPipePair(
    pipe: PipeObstacle,
    unit: Float,
    groundTopPx: Float,
) {
    val halfGap = pipe.gapHeight * 0.5f
    val gapTopPx = ((pipe.gapCenterY - halfGap).coerceAtLeast(0.04f)) * unit
    val gapBottomPx = ((pipe.gapCenterY + halfGap).coerceAtMost(0.86f - 0.04f)) * unit
    val pipeX = pipe.x * unit
    val pipeW = pipe.width * unit
    val capOverhang = 0.010f * unit
    val capH = 0.036f * unit
    val strokeW = (unit * 0.0042f).coerceIn(2.5f, 6f)

    // Top Pipe Shaft
    val topShaftH = (gapTopPx - capH).coerceAtLeast(0f)
    if (topShaftH > 0f) {
        drawShadedPipeRect(
            left = pipeX,
            top = -strokeW,
            width = pipeW,
            height = topShaftH + strokeW,
            strokeW = strokeW,
            isCap = false,
        )
    }
    // Top Pipe Cap
    drawShadedPipeRect(
        left = pipeX - capOverhang,
        top = gapTopPx - capH,
        width = pipeW + capOverhang * 2f,
        height = capH,
        strokeW = strokeW,
        isCap = true,
    )

    // Bottom Pipe Cap
    drawShadedPipeRect(
        left = pipeX - capOverhang,
        top = gapBottomPx,
        width = pipeW + capOverhang * 2f,
        height = capH,
        strokeW = strokeW,
        isCap = true,
    )
    // Bottom Pipe Shaft
    val botShaftTop = gapBottomPx + capH
    val botShaftH = (groundTopPx - botShaftTop).coerceAtLeast(0f)
    if (botShaftH > 0f) {
        drawShadedPipeRect(
            left = pipeX,
            top = botShaftTop,
            width = pipeW,
            height = botShaftH,
            strokeW = strokeW,
            isCap = false,
        )
    }
}

private fun DrawScope.drawShadedPipeRect(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    strokeW: Float,
    isCap: Boolean,
) {
    val corner = if (isCap) CornerRadius(strokeW * 1.8f, strokeW * 1.8f) else CornerRadius.Zero
    val brush = Brush.horizontalGradient(
        0.0f to PipeShadow,
        0.16f to PipeBodyMain,
        0.30f to PipeHighlight,
        0.46f to PipeBodyMain,
        0.82f to PipeShadow,
        1.0f to Color(0xFF14532D),
        startX = left,
        endX = left + width,
    )
    drawRoundRect(
        brush = brush,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = corner,
    )

    // Specular gleam band
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(left + width * 0.22f, top + strokeW * 0.6f),
        size = Size(width * 0.11f, (height - strokeW * 1.2f).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(strokeW, strokeW),
    )

    // Subtle rivets on rim collar
    if (isCap) {
        val rivetR = strokeW * 0.65f
        val cy = top + height * 0.5f
        drawCircle(color = PipeOutline.copy(alpha = 0.5f), radius = rivetR, center = Offset(left + width * 0.10f, cy))
        drawCircle(color = PipeHighlight, radius = rivetR * 0.55f, center = Offset(left + width * 0.095f, cy - rivetR * 0.18f))
        drawCircle(color = PipeOutline.copy(alpha = 0.5f), radius = rivetR, center = Offset(left + width * 0.90f, cy))
        drawCircle(color = PipeHighlight, radius = rivetR * 0.55f, center = Offset(left + width * 0.895f, cy - rivetR * 0.18f))
    }

    drawRoundRect(
        color = PipeOutline,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = corner,
        style = Stroke(width = strokeW),
    )
}

private fun DrawScope.drawScrollingGround(
    w: Float,
    h: Float,
    groundTopPx: Float,
    scroll: Float,
) {
    val groundH = (h - groundTopPx).coerceAtLeast(0f)
    val grassH = (groundH * 0.28f).coerceAtLeast(16f)
    val borderH = (h * 0.005f).coerceIn(3f, 7f)

    // Warm layered soil
    drawRect(
        brush = Brush.verticalGradient(
            0f to GroundDirtLight,
            1f to GroundDirtDark,
            startY = groundTopPx + grassH,
            endY = h,
        ),
        topLeft = Offset(0f, groundTopPx + grassH),
        size = Size(w, (groundH - grassH).coerceAtLeast(0f)),
    )

    // Subtle dirt pebbles
    val pebbleSpan = h * 0.14f
    val pebbleShift = -(scroll * h) % pebbleSpan
    var px = pebbleShift - pebbleSpan
    var pIdx = 0
    while (px < w + pebbleSpan) {
        val py = groundTopPx + grassH + groundH * (0.28f + (pIdx % 3) * 0.16f)
        drawRoundRect(
            color = GroundDirtDark.copy(alpha = 0.45f),
            topLeft = Offset(px, py),
            size = Size(pebbleSpan * 0.26f, pebbleSpan * 0.10f),
            cornerRadius = CornerRadius(8f, 8f),
        )
        px += pebbleSpan * 0.65f
        pIdx++
    }

    // Lush grass top strip
    drawRect(
        color = GroundGrassTop,
        topLeft = Offset(0f, groundTopPx),
        size = Size(w, grassH),
    )

    // Scrolling diagonal grass chevrons
    val stripeW = h * 0.055f
    val shift = -(scroll * h) % (stripeW * 2f)
    var sx = shift - stripeW * 2f
    while (sx < w + stripeW * 2f) {
        val path = Path().apply {
            moveTo(sx, groundTopPx + grassH)
            lineTo(sx + stripeW * 0.55f, groundTopPx)
            lineTo(sx + stripeW * 1.15f, groundTopPx)
            lineTo(sx + stripeW * 0.60f, groundTopPx + grassH)
            close()
        }
        drawPath(path = path, color = GroundGrassStripe)
        sx += stripeW * 1.5f
    }

    // Top & bottom crisp outlines on grass turf
    drawLine(
        color = ArcadeInk,
        start = Offset(0f, groundTopPx),
        end = Offset(w, groundTopPx),
        strokeWidth = borderH,
    )
    drawLine(
        color = GroundGrassBorder,
        start = Offset(0f, groundTopPx + grassH),
        end = Offset(w, groundTopPx + grassH),
        strokeWidth = borderH,
    )
}

@Composable
fun BirdSkinPreviewCanvas(
    skin: BirdSkin,
    wingPhase: Float,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f + sin(wingPhase * 0.4f) * minDim * 0.03f
        val r = minDim * 0.25f

        if (!isLocked) {
            // Subtle skin backdrop glow
            val glowColor = when (skin) {
                BirdSkin.CLASSIC -> ArcadeGold
                BirdSkin.BLUE -> Color(0xFF38BDF8)
                BirdSkin.FIRE -> Color(0xFFF97316)
                BirdSkin.JUNGLE -> Color(0xFF22C55E)
                BirdSkin.MAGIC -> Color(0xFFA855F7)
                BirdSkin.GOLDEN -> Color(0xFFFDE047)
                BirdSkin.SHADOW -> Color(0xFF6366F1)
                BirdSkin.RAINBOW -> Color(0xFFEC4899)
            }
            drawCircle(
                color = glowColor.copy(alpha = 0.22f),
                radius = r * 1.75f,
                center = Offset(cx, cy),
            )
        }

        drawStyledBird(
            cx = cx,
            cy = cy,
            r = r,
            rotationDeg = -6f,
            wingPhase = wingPhase,
            blinkTimer = 0f,
            elapsedTime = wingPhase * 0.1f,
            skin = skin,
            isGameOver = false,
            dimmedLocked = isLocked,
        )
    }
}

private data class SkinPalette(
    val bodyBrush: Brush,
    val bellyColor: Color,
    val wingColor: Color,
    val wingAccent: Color,
    val tailColor: Color,
    val beakTop: Color,
    val beakBottom: Color,
    val cheekColor: Color,
    val crestColor: Color,
    val outlineColor: Color,
)

private fun skinPaletteFor(
    skin: BirdSkin,
    cx: Float,
    cy: Float,
    r: Float,
    dimmedLocked: Boolean,
): SkinPalette {
    fun maybeDim(c: Color): Color = if (dimmedLocked) lerp(c, Color(0xFF64748B), 0.72f) else c

    return when (skin) {
        BirdSkin.CLASSIC -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(BirdBodyGold), maybeDim(Color(0xFFEAB308))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(BirdBellyCream),
            wingColor = maybeDim(BirdWingAmber),
            wingAccent = maybeDim(BirdBellyCream.copy(alpha = 0.7f)),
            tailColor = maybeDim(BirdWingAmber),
            beakTop = maybeDim(BirdBeakOrange),
            beakBottom = maybeDim(BirdBeakDark),
            cheekColor = maybeDim(BirdCheekRosy.copy(alpha = 0.72f)),
            crestColor = maybeDim(BirdBodyGold),
            outlineColor = ArcadeInk,
        )
        BirdSkin.BLUE -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(Color(0xFF38BDF8)), maybeDim(Color(0xFF0284C7))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(Color(0xFFE0F2FE)),
            wingColor = maybeDim(Color(0xFF1D4ED8)),
            wingAccent = maybeDim(Color(0xFF93C5FD)),
            tailColor = maybeDim(Color(0xFF1E40AF)),
            beakTop = maybeDim(Color(0xFFFACC15)),
            beakBottom = maybeDim(Color(0xFFEAB308)),
            cheekColor = maybeDim(Color(0xFF7DD3FC)),
            crestColor = maybeDim(Color(0xFF0EA5E9)),
            outlineColor = ArcadeInk,
        )
        BirdSkin.FIRE -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(Color(0xFFEF4444)), maybeDim(Color(0xFFF97316)), maybeDim(Color(0xFFFACC15))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(Color(0xFFFEF08A)),
            wingColor = maybeDim(Color(0xFFDC2626)),
            wingAccent = maybeDim(Color(0xFFFDBA74)),
            tailColor = maybeDim(Color(0xFFF97316)),
            beakTop = maybeDim(Color(0xFFFDE047)),
            beakBottom = maybeDim(Color(0xFFEA580C)),
            cheekColor = maybeDim(Color(0xFFFACC15).copy(alpha = 0.85f)),
            crestColor = maybeDim(Color(0xFFEF4444)),
            outlineColor = ArcadeInk,
        )
        BirdSkin.JUNGLE -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(Color(0xFF4ADE80)), maybeDim(Color(0xFF16A34A))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(Color(0xFFDCFCE7)),
            wingColor = maybeDim(Color(0xFF15803D)),
            wingAccent = maybeDim(Color(0xFFA3E635)),
            tailColor = maybeDim(Color(0xFF0D9488)),
            beakTop = maybeDim(Color(0xFFFB923C)),
            beakBottom = maybeDim(Color(0xFFFACC15)),
            cheekColor = maybeDim(Color(0xFF86EFAC)),
            crestColor = maybeDim(Color(0xFF22C55E)),
            outlineColor = ArcadeInk,
        )
        BirdSkin.MAGIC -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(Color(0xFFA855F7)), maybeDim(Color(0xFF6D28D9))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(Color(0xFFF3E8FF)),
            wingColor = maybeDim(Color(0xFF7E22CE)),
            wingAccent = maybeDim(Color(0xFFE879F9)),
            tailColor = maybeDim(Color(0xFF5B21B6)),
            beakTop = maybeDim(Color(0xFFF472B6)),
            beakBottom = maybeDim(Color(0xFFDB2777)),
            cheekColor = maybeDim(Color(0xFF67E8F9).copy(alpha = 0.8f)),
            crestColor = maybeDim(Color(0xFFC084FC)),
            outlineColor = ArcadeInk,
        )
        BirdSkin.GOLDEN -> SkinPalette(
            bodyBrush = Brush.linearGradient(
                listOf(
                    maybeDim(Color(0xFFFEF9C3)),
                    maybeDim(Color(0xFFFACC15)),
                    maybeDim(Color(0xFFD97706)),
                    maybeDim(Color(0xFFFDE047)),
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r),
            ),
            bellyColor = maybeDim(Color(0xFFFFFBEB)),
            wingColor = maybeDim(Color(0xFFF59E0B)),
            wingAccent = maybeDim(Color(0xFFFEF08A)),
            tailColor = maybeDim(Color(0xFFD97706)),
            beakTop = maybeDim(Color(0xFFFFB703)),
            beakBottom = maybeDim(Color(0xFFEA580C)),
            cheekColor = maybeDim(Color(0xFFFDE68A)),
            crestColor = maybeDim(Color(0xFFFDE047)),
            outlineColor = Color(0xFF78350F),
        )
        BirdSkin.SHADOW -> SkinPalette(
            bodyBrush = Brush.verticalGradient(
                listOf(maybeDim(Color(0xFF312E81)), maybeDim(Color(0xFF0F172A))),
                startY = cy - r,
                endY = cy + r,
            ),
            bellyColor = maybeDim(Color(0xFF4338CA).copy(alpha = 0.7f)),
            wingColor = maybeDim(Color(0xFF1E1B4B)),
            wingAccent = maybeDim(Color(0xFF6366F1)),
            tailColor = maybeDim(Color(0xFF1E1B4B)),
            beakTop = maybeDim(Color(0xFF475569)),
            beakBottom = maybeDim(Color(0xFF334155)),
            cheekColor = maybeDim(Color(0xFF38BDF8).copy(alpha = 0.45f)),
            crestColor = maybeDim(Color(0xFF312E81)),
            outlineColor = Color(0xFF020617),
        )
        BirdSkin.RAINBOW -> SkinPalette(
            bodyBrush = Brush.linearGradient(
                listOf(
                    maybeDim(Color(0xFFEF4444)),
                    maybeDim(Color(0xFFF97316)),
                    maybeDim(Color(0xFFFACC15)),
                    maybeDim(Color(0xFF22C55E)),
                    maybeDim(Color(0xFF0EA5E9)),
                    maybeDim(Color(0xFF8B5CF6)),
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r),
            ),
            bellyColor = maybeDim(Color.White.copy(alpha = 0.88f)),
            wingColor = maybeDim(Color(0xFFEC4899)),
            wingAccent = maybeDim(Color(0xFF38BDF8)),
            tailColor = maybeDim(Color(0xFF8B5CF6)),
            beakTop = maybeDim(Color(0xFFFACC15)),
            beakBottom = maybeDim(Color(0xFFF97316)),
            cheekColor = maybeDim(Color(0xFFF472B6).copy(alpha = 0.85f)),
            crestColor = maybeDim(Color(0xFFEF4444)),
            outlineColor = ArcadeInk,
        )
    }
}

private fun DrawScope.drawStyledBird(
    cx: Float,
    cy: Float,
    r: Float,
    rotationDeg: Float,
    wingPhase: Float,
    blinkTimer: Float,
    elapsedTime: Float,
    skin: BirdSkin,
    isGameOver: Boolean,
    dimmedLocked: Boolean = false,
) {
    val outlineW = (r * 0.12f).coerceIn(2.0f, 5.5f)
    val palette = skinPaletteFor(skin, cx, cy, r, dimmedLocked)

    rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
        // Skin-specific aura behind bird
        if (!dimmedLocked) {
            when (skin) {
                BirdSkin.FIRE -> {
                    drawCircle(
                        color = Color(0xFFF97316).copy(alpha = 0.22f + 0.08f * sin(elapsedTime * 10f)),
                        radius = r * 1.45f,
                        center = Offset(cx, cy),
                    )
                }
                BirdSkin.MAGIC -> {
                    drawCircle(
                        color = Color(0xFFC084FC).copy(alpha = 0.24f + 0.08f * sin(elapsedTime * 7f)),
                        radius = r * 1.48f,
                        center = Offset(cx, cy),
                    )
                }
                BirdSkin.GOLDEN -> {
                    drawCircle(
                        color = Color(0xFFFEF08A).copy(alpha = 0.26f),
                        radius = r * 1.42f,
                        center = Offset(cx, cy),
                    )
                }
                BirdSkin.SHADOW -> {
                    drawCircle(
                        color = Color(0xFF6366F1).copy(alpha = 0.22f),
                        radius = r * 1.42f,
                        center = Offset(cx, cy),
                    )
                }
                BirdSkin.RAINBOW -> {
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.18f),
                        radius = r * 1.46f,
                        center = Offset(cx, cy),
                    )
                }
                else -> Unit
            }
        }

        // Tail feathers (Fire gets flame-shaped tail; Jungle gets leafy tail)
        val tailPath = Path().apply {
            moveTo(cx - r * 0.88f, cy - r * 0.12f)
            if (skin == BirdSkin.FIRE) {
                lineTo(cx - r * 1.62f, cy - r * 0.44f)
                lineTo(cx - r * 1.28f, cy - r * 0.05f)
                lineTo(cx - r * 1.66f, cy + r * 0.12f)
                lineTo(cx - r * 1.25f, cy + r * 0.26f)
            } else {
                lineTo(cx - r * 1.42f, cy - r * 0.36f)
                lineTo(cx - r * 1.24f, cy + r * 0.02f)
                lineTo(cx - r * 1.46f, cy + r * 0.24f)
            }
            lineTo(cx - r * 0.85f, cy + r * 0.22f)
            close()
        }
        drawPath(tailPath, color = palette.tailColor)
        drawPath(tailPath, color = palette.outlineColor, style = Stroke(width = outlineW, join = StrokeJoin.Round))

        // Skin-specific crest / crown / leaf / flame tuft
        when (skin) {
            BirdSkin.GOLDEN -> {
                val crownPath = Path().apply {
                    moveTo(cx - r * 0.34f, cy - r * 0.84f)
                    lineTo(cx - r * 0.42f, cy - r * 1.28f)
                    lineTo(cx - r * 0.12f, cy - r * 1.04f)
                    lineTo(cx + r * 0.02f, cy - r * 1.36f)
                    lineTo(cx + r * 0.18f, cy - r * 1.04f)
                    lineTo(cx + r * 0.40f, cy - r * 1.24f)
                    lineTo(cx + r * 0.32f, cy - r * 0.82f)
                    close()
                }
                drawPath(crownPath, color = Color(0xFFFDE047))
                drawPath(crownPath, color = palette.outlineColor, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
            }
            BirdSkin.JUNGLE -> {
                val leafPath = Path().apply {
                    moveTo(cx - r * 0.10f, cy - r * 0.88f)
                    quadraticTo(cx - r * 0.50f, cy - r * 1.38f, cx + r * 0.14f, cy - r * 1.22f)
                    quadraticTo(cx + r * 0.20f, cy - r * 0.96f, cx + r * 0.06f, cy - r * 0.90f)
                    close()
                }
                drawPath(leafPath, color = Color(0xFF4ADE80))
                drawPath(leafPath, color = palette.outlineColor, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
            }
            else -> {
                val crestPath = Path().apply {
                    moveTo(cx - r * 0.15f, cy - r * 0.88f)
                    quadraticTo(cx - r * 0.38f, cy - r * 1.32f, cx + r * 0.10f, cy - r * 0.96f)
                    close()
                }
                drawPath(crestPath, color = palette.crestColor)
                drawPath(crestPath, color = palette.outlineColor, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
            }
        }

        // Main plump cartoon body
        drawOval(
            brush = palette.bodyBrush,
            topLeft = Offset(cx - r * 1.08f, cy - r * 0.92f),
            size = Size(r * 2.16f, r * 1.84f),
        )
        // Belly highlight
        drawOval(
            color = palette.bellyColor,
            topLeft = Offset(cx - r * 0.58f, cy + r * 0.14f),
            size = Size(r * 1.32f, r * 0.68f),
        )
        // Metallic specular gleam on Golden Bird
        if (skin == BirdSkin.GOLDEN && !dimmedLocked) {
            drawOval(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = Offset(cx - r * 0.58f, cy - r * 0.72f),
                size = Size(r * 0.72f, r * 0.28f),
            )
        }
        // Body outline
        drawOval(
            color = palette.outlineColor,
            topLeft = Offset(cx - r * 1.08f, cy - r * 0.92f),
            size = Size(r * 2.16f, r * 1.84f),
            style = Stroke(width = outlineW),
        )

        // Cheek blush
        drawOval(
            color = palette.cheekColor,
            topLeft = Offset(cx + r * 0.12f, cy + r * 0.08f),
            size = Size(r * 0.36f, r * 0.22f),
        )

        // Expressive cartoon eye
        val eyeCenter = Offset(cx + r * 0.42f, cy - r * 0.24f)
        val eyeR = r * 0.34f
        if (skin == BirdSkin.SHADOW && !dimmedLocked) {
            // Glowing cyan/gold shadow aura eye
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                radius = eyeR * 1.38f,
                center = eyeCenter,
            )
            drawCircle(color = Color(0xFF0F172A), radius = eyeR, center = eyeCenter)
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = eyeR * 0.68f,
                center = Offset(eyeCenter.x + eyeR * 0.12f, eyeCenter.y),
            )
            drawCircle(
                color = Color.White,
                radius = eyeR * 0.26f,
                center = Offset(eyeCenter.x + eyeR * 0.02f, eyeCenter.y - eyeR * 0.18f),
            )
        } else {
            drawCircle(color = Color.White, radius = eyeR, center = eyeCenter)
            drawCircle(color = palette.outlineColor, radius = eyeR, center = eyeCenter, style = Stroke(width = outlineW * 0.85f))

            val isBlinking = !isGameOver && blinkTimer > 3.65f
            if (isGameOver) {
                val d = eyeR * 0.42f
                drawLine(
                    color = palette.outlineColor,
                    start = Offset(eyeCenter.x - d, eyeCenter.y - d),
                    end = Offset(eyeCenter.x + d, eyeCenter.y + d),
                    strokeWidth = outlineW * 0.9f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = palette.outlineColor,
                    start = Offset(eyeCenter.x + d, eyeCenter.y - d),
                    end = Offset(eyeCenter.x - d, eyeCenter.y + d),
                    strokeWidth = outlineW * 0.9f,
                    cap = StrokeCap.Round,
                )
            } else if (isBlinking) {
                drawLine(
                    color = palette.outlineColor,
                    start = Offset(eyeCenter.x - eyeR * 0.6f, eyeCenter.y),
                    end = Offset(eyeCenter.x + eyeR * 0.6f, eyeCenter.y),
                    strokeWidth = outlineW * 0.95f,
                    cap = StrokeCap.Round,
                )
            } else {
                val pupilCenter = Offset(eyeCenter.x + eyeR * 0.20f, eyeCenter.y - eyeR * 0.04f)
                val pupilColor = if (skin == BirdSkin.MAGIC && !dimmedLocked) Color(0xFF4C1D95) else palette.outlineColor
                drawCircle(color = pupilColor, radius = eyeR * 0.50f, center = pupilCenter)
                drawCircle(
                    color = Color.White,
                    radius = eyeR * 0.20f,
                    center = Offset(pupilCenter.x - eyeR * 0.16f, pupilCenter.y - eyeR * 0.18f),
                )
            }
        }

        // Cute two-lip beak
        val upperBeak = Path().apply {
            moveTo(cx + r * 0.78f, cy - r * 0.14f)
            quadraticTo(cx + r * 1.46f, cy - r * 0.06f, cx + r * 1.40f, cy + r * 0.14f)
            lineTo(cx + r * 0.78f, cy + r * 0.16f)
            close()
        }
        val lowerBeak = Path().apply {
            moveTo(cx + r * 0.78f, cy + r * 0.16f)
            lineTo(cx + r * 1.30f, cy + r * 0.18f)
            quadraticTo(cx + r * 1.24f, cy + r * 0.42f, cx + r * 0.76f, cy + r * 0.36f)
            close()
        }
        drawPath(upperBeak, color = palette.beakTop)
        drawPath(upperBeak, color = palette.outlineColor, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
        drawPath(lowerBeak, color = palette.beakBottom)
        drawPath(lowerBeak, color = palette.outlineColor, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))

        // Animated flapping wing
        val flapOffset = sin(wingPhase) * r * 0.32f
        val wingAngle = sin(wingPhase) * 26f
        rotate(degrees = wingAngle, pivot = Offset(cx - r * 0.18f, cy + r * 0.04f)) {
            if (skin == BirdSkin.RAINBOW && !dimmedLocked) {
                drawOval(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8))
                    ),
                    topLeft = Offset(cx - r * 0.68f, cy - r * 0.18f + flapOffset * 0.2f),
                    size = Size(r * 0.86f, r * 0.56f),
                )
            } else {
                drawOval(
                    color = palette.wingColor,
                    topLeft = Offset(cx - r * 0.68f, cy - r * 0.18f + flapOffset * 0.2f),
                    size = Size(r * 0.86f, r * 0.56f),
                )
            }
            drawOval(
                color = palette.wingAccent,
                topLeft = Offset(cx - r * 0.56f, cy - r * 0.10f + flapOffset * 0.2f),
                size = Size(r * 0.56f, r * 0.24f),
            )
            drawOval(
                color = palette.outlineColor,
                topLeft = Offset(cx - r * 0.68f, cy - r * 0.18f + flapOffset * 0.2f),
                size = Size(r * 0.86f, r * 0.56f),
                style = Stroke(width = outlineW * 0.9f),
            )
        }
    }
}

private fun DrawScope.drawParticle(
    particle: GameParticle,
    unit: Float,
) {
    val alpha = (particle.life / particle.maxLife).coerceIn(0f, 1f)
    val px = particle.x * unit
    val py = particle.y * unit
    val r = particle.radius * unit

    when (particle.kind) {
        ParticleKind.WIND_PUFF -> {
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.65f),
                radius = r * (1.25f - alpha * 0.3f),
                center = Offset(px, py),
            )
        }
        ParticleKind.SCORE_STAR -> {
            val col = when (particle.colorIndex) {
                0 -> ArcadeGold
                1 -> ArcadeTeal
                else -> Color.White
            }.copy(alpha = alpha)
            rotate(degrees = particle.rotation, pivot = Offset(px, py)) {
                val path = Path().apply {
                    for (i in 0 until 8) {
                        val ang = (i * PI / 4.0)
                        val rad = if (i % 2 == 0) r * 1.5f else r * 0.55f
                        val vx = px + (cos(ang) * rad).toFloat()
                        val vy = py + (sin(ang) * rad).toFloat()
                        if (i == 0) moveTo(vx, vy) else lineTo(vx, vy)
                    }
                    close()
                }
                drawPath(path, color = col)
            }
        }
        ParticleKind.FEATHER -> {
            val baseCol = when (particle.skinHint) {
                BirdSkin.BLUE -> if (particle.colorIndex == 0) Color(0xFF38BDF8) else Color(0xFF1D4ED8)
                BirdSkin.FIRE -> if (particle.colorIndex == 0) Color(0xFFEF4444) else Color(0xFFFACC15)
                BirdSkin.JUNGLE -> if (particle.colorIndex == 0) Color(0xFF22C55E) else Color(0xFFA3E635)
                BirdSkin.MAGIC -> if (particle.colorIndex == 0) Color(0xFFA855F7) else Color(0xFFE879F9)
                BirdSkin.GOLDEN -> if (particle.colorIndex == 0) Color(0xFFFDE047) else Color(0xFFF59E0B)
                BirdSkin.SHADOW -> if (particle.colorIndex == 0) Color(0xFF312E81) else Color(0xFF38BDF8)
                BirdSkin.RAINBOW -> when (particle.colorIndex) {
                    0 -> Color(0xFFEF4444)
                    1 -> Color(0xFF22C55E)
                    else -> Color(0xFF38BDF8)
                }
                BirdSkin.CLASSIC -> if (particle.colorIndex == 0) BirdBodyGold else ArcadePlayOrange
            }.copy(alpha = alpha)
            rotate(degrees = particle.rotation, pivot = Offset(px, py)) {
                drawOval(
                    color = baseCol,
                    topLeft = Offset(px - r, py - r * 0.45f),
                    size = Size(r * 2f, r * 0.9f),
                )
            }
        }
        ParticleKind.SKIN_TRAIL -> {
            val trailCol = when (particle.skinHint) {
                BirdSkin.FIRE -> if (particle.colorIndex % 2 == 0) Color(0xFFF97316) else Color(0xFFFDE047)
                BirdSkin.MAGIC -> if (particle.colorIndex % 2 == 0) Color(0xFFE879F9) else Color(0xFF67E8F9)
                BirdSkin.GOLDEN -> Color(0xFFFEF08A)
                BirdSkin.SHADOW -> if (particle.colorIndex % 2 == 0) Color(0xFF6366F1) else Color(0xFF38BDF8)
                BirdSkin.RAINBOW -> when (particle.colorIndex % 6) {
                    0 -> Color(0xFFEF4444)
                    1 -> Color(0xFFF97316)
                    2 -> Color(0xFFFACC15)
                    3 -> Color(0xFF22C55E)
                    4 -> Color(0xFF0EA5E9)
                    else -> Color(0xFFA855F7)
                }
                else -> Color.White
            }.copy(alpha = alpha * 0.85f)

            if (particle.skinHint == BirdSkin.MAGIC || particle.skinHint == BirdSkin.GOLDEN) {
                rotate(degrees = particle.rotation, pivot = Offset(px, py)) {
                    val path = Path().apply {
                        for (i in 0 until 8) {
                            val ang = (i * PI / 4.0)
                            val rad = if (i % 2 == 0) r * 1.45f else r * 0.50f
                            val vx = px + (cos(ang) * rad).toFloat()
                            val vy = py + (sin(ang) * rad).toFloat()
                            if (i == 0) moveTo(vx, vy) else lineTo(vx, vy)
                        }
                        close()
                    }
                    drawPath(path, color = trailCol)
                }
            } else {
                drawCircle(color = trailCol, radius = r * alpha, center = Offset(px, py))
            }
        }
    }
}

private fun DrawScope.drawScorePopups(
    world: WorldSnapshot,
    unit: Float,
    textMeasurer: TextMeasurer,
) {
    world.scorePopups.forEach { popup ->
        val alpha = (popup.life / popup.maxLife).coerceIn(0f, 1f)
        val layout = textMeasurer.measure(
            text = popup.text,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = ArcadeGold.copy(alpha = alpha),
            ),
        )
        val x = (popup.x * unit - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
        val y = (popup.y * unit - layout.size.height / 2f).coerceIn(0f, size.height - layout.size.height)

        // Subtle dark drop shadow for legibility
        val shadowLayout = textMeasurer.measure(
            text = popup.text,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = ArcadeInk.copy(alpha = alpha * 0.7f),
            ),
        )
        drawText(shadowLayout, topLeft = Offset(x + 2f, y + 3f))
        drawText(layout, topLeft = Offset(x, y))
    }
}
