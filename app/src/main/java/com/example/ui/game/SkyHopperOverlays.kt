package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.DifficultyMode
import com.example.game.GameScreenState
import com.example.game.GameSettings
import com.example.game.MedalTier
import com.example.ui.theme.ArcadeCream
import com.example.ui.theme.ArcadeCreamSurface
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeGreenDark
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeMutedInk
import com.example.ui.theme.ArcadePlayOrange
import com.example.ui.theme.ArcadePlayOrangeDark
import com.example.ui.theme.ArcadeRed
import com.example.ui.theme.ArcadeTeal
import com.example.ui.theme.ArcadeTealDark
import com.example.ui.theme.EasyEmerald
import com.example.ui.theme.HardCrimson
import com.example.ui.theme.MedalBronze
import com.example.ui.theme.MedalGold
import com.example.ui.theme.MedalPlatinum
import com.example.ui.theme.MedalSilver
import com.example.ui.theme.NormalAzure

@Composable
fun ArcadePrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ArcadePlayOrange,
    shadowColor: Color = ArcadePlayOrangeDark,
    contentColor: Color = Color.White,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "arcadeBtnScale",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .background(shadowColor)
            .padding(bottom = 5.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(containerColor)
            .border(2.5.dp, ArcadeInk, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                ),
            )
        }
    }
}

@Composable
fun ArcadeIconBadgeButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ArcadeCream,
    tint: Color = ArcadeInk,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(50.dp),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(2.5.dp, ArcadeInk),
        shadowElevation = 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
fun DifficultySelectorRow(
    selected: DifficultyMode,
    onSelect: (DifficultyMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ArcadeCreamSurface)
            .border(2.dp, ArcadeInk, RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DifficultyMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val accent = when (mode) {
                DifficultyMode.EASY -> EasyEmerald
                DifficultyMode.NORMAL -> NormalAzure
                DifficultyMode.HARD -> HardCrimson
            }
            val label = when (mode) {
                DifficultyMode.EASY -> stringResource(R.string.difficulty_easy)
                DifficultyMode.NORMAL -> stringResource(R.string.difficulty_normal)
                DifficultyMode.HARD -> stringResource(R.string.difficulty_hard)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) accent else Color.Transparent)
                    .then(
                        if (isSelected) Modifier.border(2.dp, ArcadeInk, RoundedCornerShape(14.dp))
                        else Modifier
                    )
                    .clickable { onSelect(mode) }
                    .testTag("difficulty_${mode.name.lowercase()}")
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (isSelected) Color.White else ArcadeInk,
                        fontSize = 15.sp,
                    ),
                )
            }
        }
    }
}

@Composable
fun AudioControlsBlock(
    settings: GameSettings,
    onMusicVolumeChanged: (Float) -> Unit,
    onSfxVolumeChanged: (Float) -> Unit,
    onToggleMute: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Mute toggle row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ArcadeCreamSurface)
                .border(1.5.dp, ArcadeInk.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (settings.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = if (settings.isMuted) ArcadeRed else ArcadeTealDark,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.mute_all),
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcadeInk,
                )
            }
            Switch(
                checked = settings.isMuted,
                onCheckedChange = { onToggleMute() },
                modifier = Modifier.testTag("mute_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ArcadeRed,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = ArcadeGreen,
                ),
            )
        }

        // Music Volume
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ArcadePlayOrange, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.music_volume), style = MaterialTheme.typography.titleMedium, color = ArcadeInk)
                }
                Text(
                    text = "${(settings.musicVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcadeMutedInk,
                )
            }
            Slider(
                value = settings.musicVolume,
                onValueChange = onMusicVolumeChanged,
                enabled = !settings.isMuted,
                modifier = Modifier.testTag("music_volume_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = ArcadePlayOrange,
                    activeTrackColor = ArcadePlayOrange,
                ),
            )
        }

        // SFX Volume
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = ArcadeTeal, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sfx_volume), style = MaterialTheme.typography.titleMedium, color = ArcadeInk)
                }
                Text(
                    text = "${(settings.sfxVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcadeMutedInk,
                )
            }
            Slider(
                value = settings.sfxVolume,
                onValueChange = onSfxVolumeChanged,
                enabled = !settings.isMuted,
                modifier = Modifier.testTag("sfx_volume_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = ArcadeTeal,
                    activeTrackColor = ArcadeTeal,
                ),
            )
        }
    }
}

@Composable
fun PauseModalOverlay(
    settings: GameSettings,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
    onMusicVolumeChanged: (Float) -> Unit,
    onSfxVolumeChanged: (Float) -> Unit,
    onToggleMute: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.52f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = ArcadeCream,
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = ArcadeInk,
                )

                AudioControlsBlock(
                    settings = settings,
                    onMusicVolumeChanged = onMusicVolumeChanged,
                    onSfxVolumeChanged = onSfxVolumeChanged,
                    onToggleMute = onToggleMute,
                )

                ArcadePrimaryButton(
                    text = stringResource(R.string.resume_button),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    containerColor = ArcadeGreen,
                    shadowColor = ArcadeGreenDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resume_button"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArcadePrimaryButton(
                        text = stringResource(R.string.restart_button),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRestart,
                        containerColor = ArcadePlayOrange,
                        shadowColor = ArcadePlayOrangeDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_restart_button"),
                    )
                    ArcadePrimaryButton(
                        text = stringResource(R.string.home_button),
                        icon = Icons.Rounded.Home,
                        onClick = onHome,
                        containerColor = ArcadeTeal,
                        shadowColor = ArcadeTealDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_home_button"),
                    )
                }
            }
        }
    }
}

@Composable
fun GameOverModalOverlay(
    score: Int,
    bestScore: Int,
    difficulty: DifficultyMode,
    gameOverState: GameScreenState.GameOver,
    onRestart: () -> Unit,
    onHome: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.48f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = true,
            enter = scaleIn(
                initialScale = 0.78f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .testTag("game_over_card"),
                shape = RoundedCornerShape(30.dp),
                color = ArcadeCream,
                border = BorderStroke(3.dp, ArcadeInk),
                shadowElevation = 14.dp,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header banner
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ArcadePlayOrange, Color(0xFFFB7185))
                                )
                            )
                            .border(2.5.dp, ArcadeInk, RoundedCornerShape(16.dp))
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.game_over_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                    }

                    // New Best celebration badge
                    if (gameOverState.isNewBest) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ArcadeGold,
                            border = BorderStroke(2.dp, ArcadeInk),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = ArcadeInk,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.new_best_badge),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ArcadeInk,
                                )
                            }
                        }
                    }

                    // Score & Medal Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = ArcadeCreamSurface,
                        border = BorderStroke(2.dp, ArcadeInk),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Medal badge
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(104.dp),
                            ) {
                                val medalColor = when (gameOverState.medal) {
                                    MedalTier.PLATINUM -> MedalPlatinum
                                    MedalTier.GOLD -> MedalGold
                                    MedalTier.SILVER -> MedalSilver
                                    MedalTier.BRONZE -> MedalBronze
                                    MedalTier.NONE -> Color(0xFFE5E7EB)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(medalColor)
                                        .border(2.5.dp, ArcadeInk, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = gameOverState.medal.title,
                                        tint = ArcadeInk,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = gameOverState.medal.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ArcadeInk,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            // Final & Best Score
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${stringResource(R.string.score_label)} (${difficulty.labelResName})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ArcadeMutedInk,
                                    )
                                    Text(
                                        text = score.toString(),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = ArcadeInk,
                                        modifier = Modifier.testTag("final_score_text"),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.best_score_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ArcadeMutedInk,
                                    )
                                    Text(
                                        text = bestScore.toString(),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = ArcadePlayOrangeDark,
                                        modifier = Modifier.testTag("gameover_best_score_text"),
                                    )
                                }
                            }
                        }
                    }

                    // Actions
                    ArcadePrimaryButton(
                        text = stringResource(R.string.restart_button),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRestart,
                        containerColor = ArcadeGreen,
                        shadowColor = ArcadeGreenDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restart_button"),
                    )

                    ArcadePrimaryButton(
                        text = stringResource(R.string.home_button),
                        icon = Icons.Rounded.Home,
                        onClick = onHome,
                        containerColor = ArcadeTeal,
                        shadowColor = ArcadeTealDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_button"),
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsDialogOverlay(
    settings: GameSettings,
    onDismiss: () -> Unit,
    onDifficultySelected: (DifficultyMode) -> Unit,
    onMusicVolumeChanged: (Float) -> Unit,
    onSfxVolumeChanged: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onReplayTutorial: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.55f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .testTag("settings_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = ArcadeCream,
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 14.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = ArcadePlayOrange, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = ArcadeInk,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = ArcadeInk,
                        )
                    }
                }

                DifficultySelectorRow(
                    selected = settings.selectedDifficulty,
                    onSelect = onDifficultySelected,
                )

                AudioControlsBlock(
                    settings = settings,
                    onMusicVolumeChanged = onMusicVolumeChanged,
                    onSfxVolumeChanged = onSfxVolumeChanged,
                    onToggleMute = onToggleMute,
                )

                ArcadePrimaryButton(
                    text = stringResource(R.string.show_tutorial_again),
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    onClick = onReplayTutorial,
                    containerColor = ArcadeTeal,
                    shadowColor = ArcadeTealDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replay_tutorial_button"),
                )
            }
        }
    }
}

@Composable
fun TutorialOverlay(
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeInk.copy(alpha = 0.58f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 410.dp)
                .fillMaxWidth()
                .testTag("tutorial_overlay"),
            shape = RoundedCornerShape(28.dp),
            color = ArcadeCream,
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 14.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(ArcadeGold)
                        .border(2.5.dp, ArcadeInk, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = ArcadeInk,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.tutorial_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = ArcadeInk,
                )

                TutorialStepRow(number = "1", text = stringResource(R.string.tutorial_tap_instruction))
                TutorialStepRow(number = "2", text = stringResource(R.string.tutorial_gravity_instruction))
                TutorialStepRow(number = "3", text = stringResource(R.string.tutorial_pause_instruction))

                Spacer(modifier = Modifier.height(4.dp))

                ArcadePrimaryButton(
                    text = stringResource(R.string.tutorial_got_it),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onDismiss,
                    containerColor = ArcadeGreen,
                    shadowColor = ArcadeGreenDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tutorial_dismiss_button"),
                )
            }
        }
    }
}

@Composable
private fun TutorialStepRow(number: String, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ArcadeCreamSurface)
            .border(1.5.dp, ArcadeInk.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ArcadePlayOrange)
                .border(1.5.dp, ArcadeInk, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = ArcadeInk,
        )
    }
}
