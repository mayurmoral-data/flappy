package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BirdSkin
import com.example.game.GameSettings
import com.example.ui.theme.ArcadeCream
import com.example.ui.theme.ArcadeCreamSurface
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeGreenDark
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeMutedInk
import com.example.ui.theme.ArcadePlayOrange
import com.example.ui.theme.ArcadePlayOrangeDark
import com.example.ui.theme.ArcadeTeal
import com.example.ui.theme.ArcadeTealDark
import kotlin.math.PI

@Composable
fun SkinCollectionScreenOverlay(
    settings: GameSettings,
    onSelectSkin: (BirdSkin) -> Unit,
    onBack: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "skinWingAnim")
    val wingPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wingPhase",
    )

    val unlocked = settings.unlockedSkins
    val nextLocked = BirdSkin.nextLockedSkin(unlocked)
    val allUnlocked = nextLocked == null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("skins_collection_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            shape = RoundedCornerShape(30.dp),
            color = ArcadeCream,
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 14.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ArcadeIconBadgeButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        onClick = onBack,
                        modifier = Modifier.testTag("skins_back_button"),
                    )

                    Text(
                        text = stringResource(R.string.skins_screen_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = ArcadeInk,
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ArcadeGold,
                        border = BorderStroke(2.dp, ArcadeInk),
                    ) {
                        Text(
                            text = "${unlocked.size} / ${BirdSkin.entries.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("skins_unlocked_count"),
                        )
                    }
                }

                // Progress Summary Card
                SkinProgressBannerCard(
                    totalPipesCrossed = settings.totalPipesCrossed,
                    unlockedCount = unlocked.size,
                    totalCount = BirdSkin.entries.size,
                    nextLocked = nextLocked,
                    allUnlocked = allUnlocked,
                )

                // 8 Skin Cards Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(BirdSkin.entries, key = { it.name }) { skin ->
                        val isUnlocked = skin in unlocked
                        val isSelected = skin == settings.selectedSkin
                        BirdSkinCard(
                            skin = skin,
                            isUnlocked = isUnlocked,
                            isSelected = isSelected,
                            wingPhase = wingPhase,
                            onSelect = { onSelectSkin(skin) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinProgressBannerCard(
    totalPipesCrossed: Int,
    unlockedCount: Int,
    totalCount: Int,
    nextLocked: BirdSkin?,
    allUnlocked: Boolean,
) {
    val targetFraction = if (allUnlocked || nextLocked == null) {
        1f
    } else {
        (totalPipesCrossed.toFloat() / nextLocked.unlockPipesRequired.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "skinMilestoneProgress",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skins_progress_banner"),
        shape = RoundedCornerShape(22.dp),
        color = if (allUnlocked) ArcadeGold.copy(alpha = 0.35f) else ArcadeCreamSurface,
        border = BorderStroke(2.5.dp, ArcadeInk),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Total Pipes Crossed: $totalPipesCrossed",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcadeInk,
                    modifier = Modifier.testTag("total_pipes_text"),
                )
                Text(
                    text = "$unlockedCount / $totalCount Unlocked",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcadeTealDark,
                )
            }

            if (allUnlocked || nextLocked == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ArcadePlayOrangeDark,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.all_skins_unlocked_msg),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ArcadePlayOrangeDark,
                        modifier = Modifier.testTag("all_skins_unlocked_text"),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Next skin: ${nextLocked.displayName}",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = ArcadeInk,
                        modifier = Modifier.testTag("next_skin_text"),
                    )
                    Text(
                        text = "Progress: $totalPipesCrossed / ${nextLocked.unlockPipesRequired} pipes",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ArcadeMutedInk,
                        modifier = Modifier.testTag("next_skin_progress_text"),
                    )
                }
            }

            // Custom bold arcade progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .border(2.dp, ArcadeInk, RoundedCornerShape(50)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                if (allUnlocked) listOf(ArcadeGold, ArcadePlayOrange)
                                else listOf(ArcadeTeal, ArcadeGreen)
                            )
                        ),
                )
            }
        }
    }
}

@Composable
private fun BirdSkinCard(
    skin: BirdSkin,
    isUnlocked: Boolean,
    isSelected: Boolean,
    wingPhase: Float,
    onSelect: () -> Unit,
) {
    val borderColor = when {
        isSelected -> ArcadeGreen
        isUnlocked -> ArcadeInk
        else -> ArcadeInk.copy(alpha = 0.45f)
    }
    val cardBg = when {
        isSelected -> Color(0xFFECFDF5)
        isUnlocked -> Color.White
        else -> Color(0xFFF1F5F9)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skin_card_${skin.name.lowercase()}"),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(if (isSelected) 3.dp else 2.dp, borderColor),
        shadowElevation = if (isSelected) 6.dp else 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top Status Chip
            val (statusText, statusBg, statusFg) = when {
                isSelected -> Triple(stringResource(R.string.skin_selected_label), ArcadeGreen, Color.White)
                isUnlocked -> Triple(stringResource(R.string.skin_unlocked_label), ArcadeTeal, Color.White)
                else -> Triple(stringResource(R.string.skin_locked_label), Color(0xFFE2E8F0), ArcadeMutedInk)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBg,
                    border = BorderStroke(1.5.dp, ArcadeInk.copy(alpha = if (isUnlocked) 1f else 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isUnlocked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.cd_locked_skin),
                                tint = statusFg,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = statusFg,
                        )
                    }
                }
            }

            // Animated Bird Preview
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(
                        if (isUnlocked) Color(0xFFE0F2FE) else Color(0xFFE2E8F0)
                    )
                    .border(2.dp, ArcadeInk.copy(alpha = if (isUnlocked) 0.85f else 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                BirdSkinPreviewCanvas(
                    skin = skin,
                    wingPhase = if (isUnlocked) wingPhase else 0.4f,
                    isLocked = !isUnlocked,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!isUnlocked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ArcadeCream)
                            .border(1.5.dp, ArcadeInk, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_locked_skin),
                            tint = ArcadeInk,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Skin Name & Requirement
            Text(
                text = skin.displayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ArcadeInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = skin.tagline,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = ArcadeMutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            // Select / Selected / Locked Action Button
            val btnColor = when {
                isSelected -> ArcadeGreen
                isUnlocked -> ArcadePlayOrange
                else -> Color(0xFFCBD5E1)
            }
            val btnTextColor = if (isUnlocked) Color.White else ArcadeMutedInk
            val btnLabel = when {
                isSelected -> stringResource(R.string.skin_selected_label)
                isUnlocked -> stringResource(R.string.skin_select_button)
                else -> stringResource(R.string.skin_locked_label)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(btnColor)
                    .border(
                        2.dp,
                        if (isUnlocked) ArcadeInk else ArcadeInk.copy(alpha = 0.35f),
                        RoundedCornerShape(14.dp),
                    )
                    .then(
                        if (isUnlocked && !isSelected) {
                            Modifier.clickable(onClick = onSelect)
                        } else {
                            Modifier
                        }
                    )
                    .testTag(
                        if (isUnlocked) "select_skin_${skin.name.lowercase()}"
                        else "locked_skin_${skin.name.lowercase()}"
                    )
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = btnTextColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    } else if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = btnTextColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = btnLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = btnTextColor,
                    )
                }
            }
        }
    }
}

@Composable
fun SkinUnlockPopupOverlay(
    skin: BirdSkin,
    onContinue: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "unlockCelebration")
    val wingPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "unlockWing",
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "unlockPulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.64f))
            .padding(20.dp)
            .testTag("skin_unlock_popup"),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = true,
            enter = scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 410.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = ArcadeCream,
                border = BorderStroke(3.dp, ArcadeInk),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ArcadeGold,
                        border = BorderStroke(2.dp, ArcadeInk),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ArcadeInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.new_skin_unlocked_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ArcadeInk,
                            )
                        }
                    }

                    // Animated bird spotlight
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(ArcadeGold.copy(alpha = 0.55f), Color(0xFFE0F2FE))
                                )
                            )
                            .border(3.dp, ArcadeInk, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        BirdSkinPreviewCanvas(
                            skin = skin,
                            wingPhase = wingPhase,
                            isLocked = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Text(
                        text = skin.displayName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ArcadeInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("unlocked_skin_name"),
                    )

                    Text(
                        text = "Unlocked by crossing ${skin.unlockPipesRequired} pipes!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ArcadeMutedInk,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    ArcadePrimaryButton(
                        text = stringResource(R.string.continue_button),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onContinue,
                        containerColor = ArcadeGreen,
                        shadowColor = ArcadeGreenDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("skin_unlock_continue_button"),
                    )
                }
            }
        }
    }
}
