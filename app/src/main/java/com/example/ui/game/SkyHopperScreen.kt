package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.BirdSkin
import com.example.game.DifficultyMode
import com.example.game.GameScreenState
import com.example.game.GameUiState
import com.example.game.SkyHopperViewModel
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
import com.example.ui.theme.NormalAzure
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SkyHopperRoute(
    viewModel: SkyHopperViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 60fps+ frame-time normalized game loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    viewModel.onFrameTick(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    SkyHopperScreen(
        uiState = uiState,
        onViewportChanged = viewModel::updateViewportAspect,
        onPlayClicked = viewModel::onPlayClicked,
        onFlap = viewModel::onFlap,
        onPauseClicked = viewModel::onPauseClicked,
        onResumeClicked = viewModel::onResumeClicked,
        onRestartClicked = viewModel::onRestartClicked,
        onHomeClicked = viewModel::onHomeClicked,
        onToggleMute = viewModel::onToggleMute,
        onDifficultySelected = viewModel::onDifficultySelected,
        onMusicVolumeChanged = viewModel::onMusicVolumeChanged,
        onSfxVolumeChanged = viewModel::onSfxVolumeChanged,
        onOpenSettings = viewModel::onOpenSettings,
        onCloseSettings = viewModel::onCloseSettings,
        onOpenSkins = viewModel::onOpenSkins,
        onCloseSkins = viewModel::onCloseSkins,
        onSelectSkin = viewModel::onSelectSkin,
        onContinueAfterSkinUnlock = viewModel::onContinueAfterSkinUnlock,
        onDismissTutorial = viewModel::onDismissTutorial,
        onReplayTutorial = viewModel::onReplayTutorialClicked,
        modifier = modifier,
    )
}

@Composable
fun SkyHopperScreen(
    uiState: GameUiState,
    onViewportChanged: (Float, Float) -> Unit,
    onPlayClicked: () -> Unit,
    onFlap: () -> Unit,
    onPauseClicked: () -> Unit,
    onResumeClicked: () -> Unit,
    onRestartClicked: () -> Unit,
    onHomeClicked: () -> Unit,
    onToggleMute: () -> Unit,
    onDifficultySelected: (DifficultyMode) -> Unit,
    onMusicVolumeChanged: (Float) -> Unit,
    onSfxVolumeChanged: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onOpenSkins: () -> Unit,
    onCloseSkins: () -> Unit,
    onSelectSkin: (BirdSkin) -> Unit,
    onContinueAfterSkinUnlock: () -> Unit,
    onDismissTutorial: () -> Unit,
    onReplayTutorial: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Handle system Back button across modals & gameplay states
    val handleBack = uiState.showSettingsDialog ||
        uiState.showSkinsScreen ||
        uiState.showTutorialOverlay ||
        uiState.screenState !is GameScreenState.StartMenu
    BackHandler(enabled = handleBack) {
        when {
            uiState.showSettingsDialog -> onCloseSettings()
            uiState.showSkinsScreen -> onCloseSkins()
            uiState.showTutorialOverlay -> onDismissTutorial()
            uiState.screenState is GameScreenState.SkinUnlocked -> onContinueAfterSkinUnlock()
            uiState.screenState is GameScreenState.Playing ||
                uiState.screenState is GameScreenState.Countdown -> onPauseClicked()
            uiState.screenState is GameScreenState.Paused -> onResumeClicked()
            uiState.screenState is GameScreenState.GameOver -> onHomeClicked()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusTarget()
            .onSizeChanged { size ->
                onViewportChanged(size.width.toFloat(), size.height.toFloat())
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    when (event.key) {
                        Key.Spacebar, Key.DirectionUp -> {
                            if (uiState.screenState is GameScreenState.Playing &&
                                !uiState.showSettingsDialog &&
                                !uiState.showSkinsScreen &&
                                !uiState.showTutorialOverlay
                            ) {
                                onFlap()
                                true
                            } else {
                                false
                            }
                        }
                        Key.Escape, Key.P -> {
                            when {
                                uiState.showSettingsDialog -> {
                                    onCloseSettings()
                                    true
                                }
                                uiState.showSkinsScreen -> {
                                    onCloseSkins()
                                    true
                                }
                                uiState.showTutorialOverlay -> {
                                    onDismissTutorial()
                                    true
                                }
                                uiState.screenState is GameScreenState.Playing ||
                                    uiState.screenState is GameScreenState.Countdown -> {
                                    onPauseClicked()
                                    true
                                }
                                uiState.screenState is GameScreenState.Paused -> {
                                    onResumeClicked()
                                    true
                                }
                                else -> false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        // 1. Live 2D Cartoon World Canvas + Instant Tap Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("gameplay_canvas_area")
                .pointerInput(
                    uiState.screenState,
                    uiState.showSettingsDialog,
                    uiState.showSkinsScreen,
                    uiState.showTutorialOverlay,
                ) {
                    if (uiState.screenState is GameScreenState.Playing &&
                        !uiState.showSettingsDialog &&
                        !uiState.showSkinsScreen &&
                        !uiState.showTutorialOverlay
                    ) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onFlap()
                        }
                    }
                },
        ) {
            SkyHopperWorldCanvas(
                world = uiState.world,
                selectedSkin = uiState.settings.selectedSkin,
                isGameOver = uiState.screenState is GameScreenState.GameOver,
            )
        }

        // 2. Start Menu Screen
        AnimatedVisibility(
            visible = uiState.screenState is GameScreenState.StartMenu && !uiState.showSkinsScreen,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
        ) {
            StartMenuOverlay(
                uiState = uiState,
                onPlayClicked = onPlayClicked,
                onOpenSkins = onOpenSkins,
                onToggleMute = onToggleMute,
                onOpenSettings = onOpenSettings,
                onDifficultySelected = onDifficultySelected,
            )
        }

        // 3. In-Game HUD (Score + Difficulty Pill + Mute + Pause)
        val showHud = uiState.screenState is GameScreenState.Playing ||
            uiState.screenState is GameScreenState.Countdown ||
            uiState.screenState is GameScreenState.Paused ||
            uiState.screenState is GameScreenState.SkinUnlocked
        if (showHud) {
            InGameHudOverlay(
                uiState = uiState,
                onPauseClicked = onPauseClicked,
                onToggleMute = onToggleMute,
            )
        }

        // 4. Countdown 3 - 2 - 1 Overlay
        val countdownState = uiState.screenState as? GameScreenState.Countdown
        if (countdownState != null && !uiState.showTutorialOverlay) {
            CountdownOverlay(secondsRemaining = countdownState.secondsRemaining)
        }

        // 5. Pause Overlay
        if (uiState.screenState is GameScreenState.Paused) {
            PauseModalOverlay(
                settings = uiState.settings,
                onResume = onResumeClicked,
                onRestart = onRestartClicked,
                onHome = onHomeClicked,
                onMusicVolumeChanged = onMusicVolumeChanged,
                onSfxVolumeChanged = onSfxVolumeChanged,
                onToggleMute = onToggleMute,
            )
        }

        // 5b. Skin Unlocked Celebration Popup
        val skinUnlockedState = uiState.screenState as? GameScreenState.SkinUnlocked
        if (skinUnlockedState != null) {
            SkinUnlockPopupOverlay(
                skin = skinUnlockedState.skin,
                onContinue = onContinueAfterSkinUnlock,
            )
        }

        // 6. Game Over Overlay
        val gameOverState = uiState.screenState as? GameScreenState.GameOver
        if (gameOverState != null) {
            GameOverModalOverlay(
                score = uiState.world.score,
                bestScore = uiState.activeBestScore,
                difficulty = uiState.settings.selectedDifficulty,
                gameOverState = gameOverState,
                onRestart = onRestartClicked,
                onHome = onHomeClicked,
            )
        }

        // 7. Skins Collection Screen
        if (uiState.showSkinsScreen) {
            SkinCollectionScreenOverlay(
                settings = uiState.settings,
                onSelectSkin = onSelectSkin,
                onBack = onCloseSkins,
            )
        }

        // 8. Settings Dialog
        if (uiState.showSettingsDialog) {
            SettingsDialogOverlay(
                settings = uiState.settings,
                onDismiss = onCloseSettings,
                onDifficultySelected = onDifficultySelected,
                onMusicVolumeChanged = onMusicVolumeChanged,
                onSfxVolumeChanged = onSfxVolumeChanged,
                onToggleMute = onToggleMute,
                onReplayTutorial = onReplayTutorial,
            )
        }

        // 9. First-Launch / Replayed Tutorial Overlay
        if (uiState.showTutorialOverlay) {
            TutorialOverlay(onDismiss = onDismissTutorial)
        }
    }
}

@Composable
private fun StartMenuOverlay(
    uiState: GameUiState,
    onPlayClicked: () -> Unit,
    onOpenSkins: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit,
    onDifficultySelected: (DifficultyMode) -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "titleFloat")
    val titleFloatPx by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "titleOffset",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        val isCompactHeight = maxHeight < 520.dp

        // Top Bar: Sound ON/OFF + Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onToggleMute,
                shape = RoundedCornerShape(50),
                color = if (uiState.settings.isMuted) ArcadeRed else ArcadeCream,
                border = BorderStroke(2.5.dp, ArcadeInk),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("start_sound_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (uiState.settings.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = stringResource(R.string.cd_sound_toggle),
                        tint = if (uiState.settings.isMuted) Color.White else ArcadeInk,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.settings.isMuted) {
                            stringResource(R.string.sound_off)
                        } else {
                            stringResource(R.string.sound_on)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (uiState.settings.isMuted) Color.White else ArcadeInk,
                    )
                }
            }

            ArcadeIconBadgeButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                onClick = onOpenSettings,
                modifier = Modifier.testTag("start_settings_button"),
            )
        }

        // Title Emblem at Upper Third
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isCompactHeight) 52.dp else 68.dp)
                .offset { IntOffset(0, titleFloatPx.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(26.dp))
                    .background(ArcadeInk)
                    .padding(bottom = 5.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(ArcadeGold, ArcadePlayOrange)
                        )
                    )
                    .border(3.dp, ArcadeInk, RoundedCornerShape(24.dp))
                    .padding(horizontal = 26.dp, vertical = if (isCompactHeight) 8.dp else 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.game_title),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (isCompactHeight) 32.sp else 40.sp,
                        letterSpacing = 1.sp,
                    ),
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = ArcadeCream.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, ArcadeInk),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = ArcadePlayOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.best_score_label)} (${uiState.settings.selectedDifficulty.labelResName}): ${uiState.activeBestScore}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcadeInk,
                        modifier = Modifier.testTag("start_best_score_text"),
                    )
                }
            }
        }

        // Bottom Menu Controls (Difficulty + Play) leaving center open for the flying bird
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(bottom = if (isCompactHeight) 4.dp else 14.dp),
            shape = RoundedCornerShape(28.dp),
            color = ArcadeCream.copy(alpha = 0.96f),
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier.padding(if (isCompactHeight) 14.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DifficultySelectorRow(
                    selected = uiState.settings.selectedDifficulty,
                    onSelect = onDifficultySelected,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArcadePrimaryButton(
                        text = stringResource(R.string.play_button),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onPlayClicked,
                        containerColor = ArcadeGreen,
                        shadowColor = ArcadeGreenDark,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("play_button"),
                    )

                    ArcadePrimaryButton(
                        text = stringResource(R.string.skins_button),
                        icon = Icons.Rounded.Palette,
                        onClick = onOpenSkins,
                        containerColor = ArcadeTeal,
                        shadowColor = ArcadeTealDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("skins_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun InGameHudOverlay(
    uiState: GameUiState,
    onPauseClicked: () -> Unit,
    onToggleMute: () -> Unit,
) {
    var pulseActive by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.scorePulseKey) {
        if (uiState.scorePulseKey > 0) {
            pulseActive = true
            delay(130L)
            pulseActive = false
        }
    }
    val scoreScale by animateFloatAsState(
        targetValue = if (pulseActive) 1.24f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "hudScorePulse",
    )

    val diffColor = when (uiState.settings.selectedDifficulty) {
        DifficultyMode.EASY -> EasyEmerald
        DifficultyMode.NORMAL -> NormalAzure
        DifficultyMode.HARD -> HardCrimson
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Left: Difficulty badge
        Surface(
            modifier = Modifier.align(Alignment.TopStart),
            shape = RoundedCornerShape(50),
            color = diffColor,
            border = BorderStroke(2.dp, ArcadeInk),
            shadowElevation = 4.dp,
        ) {
            Text(
                text = uiState.settings.selectedDifficulty.labelResName,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        // Center: Prominent Live Score Pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .scale(scoreScale)
                .testTag("hud_score_badge"),
            shape = RoundedCornerShape(22.dp),
            color = ArcadeCream,
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 6.dp,
        ) {
            Text(
                text = uiState.world.score.toString(),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                color = ArcadeInk,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        // Right: Mute + Pause buttons
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArcadeIconBadgeButton(
                icon = if (uiState.settings.isMuted) {
                    Icons.AutoMirrored.Rounded.VolumeOff
                } else {
                    Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = stringResource(R.string.cd_sound_toggle),
                onClick = onToggleMute,
                containerColor = if (uiState.settings.isMuted) ArcadeRed else ArcadeCream,
                tint = if (uiState.settings.isMuted) Color.White else ArcadeInk,
                modifier = Modifier.testTag("hud_mute_button"),
            )
            ArcadeIconBadgeButton(
                icon = Icons.Rounded.Pause,
                contentDescription = stringResource(R.string.cd_pause),
                onClick = onPauseClicked,
                containerColor = ArcadePlayOrange,
                tint = Color.White,
                modifier = Modifier.testTag("pause_button"),
            )
        }
    }
}

@Composable
private fun CountdownOverlay(secondsRemaining: Int) {
    val popScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "countdownPop",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("countdown_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.scale(popScale),
            shape = RoundedCornerShape(32.dp),
            color = ArcadeCream.copy(alpha = 0.94f),
            border = BorderStroke(3.dp, ArcadeInk),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.get_ready),
                    style = MaterialTheme.typography.titleLarge,
                    color = ArcadePlayOrangeDark,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = secondsRemaining.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                    color = ArcadeInk,
                    modifier = Modifier.testTag("countdown_number"),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.tutorial_tap_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcadeMutedInk,
                )
            }
        }
    }
}
