package com.game.maths

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

// Settings controls, focus indicators and button ripples share the planet palette.
private val PlanetColors = lightColorScheme(
    primary = Color(0xFF3466A8), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEBFF), onPrimaryContainer = Color(0xFF294369),
    secondary = Color(0xFF435E85), secondaryContainer = Color(0xFFD8E7FC),
    onSecondaryContainer = Color(0xFF294369), onSurface = Color(0xFF294369),
    surfaceVariant = Color(0xFFE6EFF9), onSurfaceVariant = Color(0xFF435E85),
    surfaceContainerHighest = Color(0xFFDDE8F4), outline = Color(0xFF637D9E)
)

class MainActivity : ComponentActivity() {
    private var defenseFullscreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(clear, clear),
            navigationBarStyle = SystemBarStyle.light(clear, clear)
        )
        setContent { MaterialTheme(colorScheme = PlanetColors) { PrivacyNotice { MathPlanetApp() } } }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && defenseFullscreen) setDefenseFullscreen(true)
    }

    fun setDefenseFullscreen(enabled: Boolean) {
        defenseFullscreen = enabled
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = if (enabled)
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        else androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        if (enabled) controller.hide(WindowInsetsCompat.Type.systemBars())
        else controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

// Draw scenery before this inset. Only interactive content avoids the camera cutout.
@Composable
internal fun Modifier.gameSafeArea() = windowInsetsPadding(WindowInsets.displayCutout)

private enum class ExitPrompt { NONE, LEAVE_ROUND, EXIT_APP }

@Composable
private fun MathPlanetApp(model: MathViewModel = viewModel()) {
    // Leaving a landscape game can measure the hub for a frame before rotation.
    // Its shorter list must not clamp the saved position of the portrait list.
    val portraitAdventures = rememberLazyListState()
    val landscapeAdventures = rememberLazyListState()
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycle = LocalLifecycleOwner.current
    // Saved audio settings are applied before HOME/PLAY effects issue first speech.
    // Previously initial configure happened later in an asynchronous LaunchedEffect.
    val audio = remember {
        AudioDirector(context.applicationContext).also { it.configure(model.settings) }
    }
    val screen = model.screen
    val settings = model.settings
    // Read this Compose state so mutations inside the pure-Kotlin session trigger recomposition.
    @Suppress("UNUSED_VARIABLE")
    val revision = model.revision
    val session = model.session
    val questionIndex = session?.questionIndex
    var exitPrompt by remember { mutableStateOf(ExitPrompt.NONE) }
    var saidHello by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(audio, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> audio.setResumed(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> audio.setResumed(false)
                else -> Unit
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        if (lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            audio.setResumed(true)
        }
        onDispose {
            lifecycle.lifecycle.removeObserver(observer)
            audio.close()
        }
    }
    DisposableEffect(screen, activity) {
        val oldOrientation = activity?.requestedOrientation
        val landscape = screen == Screen.DEFENSE || screen == Screen.ORBIT
        if (landscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            (activity as? MainActivity)?.setDefenseFullscreen(true)
        }
        onDispose {
            if (landscape) {
                (activity as? MainActivity)?.setDefenseFullscreen(false)
                if (oldOrientation != null && !activity.isChangingConfigurations) {
                    activity.requestedOrientation = if (oldOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else oldOrientation
                }
            }
        }
    }
    LaunchedEffect(settings) { audio.configure(settings) }
    LaunchedEffect(screen) {
        if (screen == Screen.HOME && !saidHello) {
            delay(600)
            audio.sayWelcome()
            saidHello = true
        }
    }
    LaunchedEffect(screen, questionIndex, session) {
        delay(230)
        when (screen) {
            Screen.PLAY -> session?.problem?.let { audio.sayQuestion(it, session.questionNumber) }
            Screen.RESULT -> audio.sayFinish()
            else -> Unit
        }
    }

    fun goBack(fromSystem: Boolean = false) {
        // Android performs its own back-gesture haptic. Do not overlay a second vibration.
        if (BackFeedbackPolicy.playAppTap(fromSystem)) audio.tap()
        when (screen) {
            Screen.HOME -> exitPrompt = ExitPrompt.EXIT_APP
            Screen.HUB -> model.home()
            Screen.SOLO -> { audio.stopVoice(); model.hub() }
            Screen.DEFENSE, Screen.ORBIT -> { audio.stopVoice(); model.hub() }
            Screen.DUEL_PICK -> model.hub()
            Screen.DUEL -> { audio.stopVoice(); model.duelPicker() }
            Screen.PARENTS -> model.hub()
            Screen.PRACTICE -> { audio.stopVoice(); model.hub() }
            Screen.PLAY -> exitPrompt = ExitPrompt.LEAVE_ROUND
            Screen.SETTINGS -> {
                audio.configure(settings)
                model.exitSettings()
            }
            Screen.RESULT -> {
                audio.stopVoice()
                model.home()
            }
        }
    }
    BackHandler(enabled = true) {
        if (exitPrompt != ExitPrompt.NONE) {
            // System back dismisses the confirmation; no additional app vibration.
            exitPrompt = ExitPrompt.NONE
        } else goBack(fromSystem = true)
    }

    CompositionLocalProvider(LocalPinyinEnabled provides settings.pinyinEnabled) {
    Box(Modifier.fillMaxSize().background(PlanetBackground)) {
        when (screen) {
            Screen.HOME -> HomeScreen(
                settings = settings,
                totalStars = model.allStars,
                completedRounds = model.allRounds,
                audio = audio,
                onStart = { audio.tap(); model.hub() },
                onSettings = { audio.tap(); model.settings() }
            )
            Screen.HUB -> AdventureHub(
                settings = settings, portraitState = portraitAdventures, landscapeState = landscapeAdventures,
                onBack = { audio.tap(); model.home() },
                onSolo = { audio.tap(); model.launchSolo(it) },
                onClassic = { audio.tap(); model.start() },
                onPractice = { audio.stopVoice(); audio.tap(); model.practice() },
                onDuel = { audio.tap(); model.duelPicker() },
                onGame = { kind -> audio.stopVoice(); audio.tap(); model.launchGame(kind) },
                onSettings = { audio.tap(); model.settings() },
                onParents = { audio.tap(); model.parentDashboard() }
            )
            Screen.SOLO -> androidx.compose.runtime.key(model.adventureRun, model.shopRole) {
                SoloAdventureScreen(
                    game = model.soloGame,
                    rounds = model.soloRounds, maxNumber = settings.maxNumber,
                    shopRole = model.shopRole, onShopRoleChange = model::switchShopRole,
                    context = context, audio = audio,
                    review = model.reviewQuestions,
                    onBack = { audio.stopVoice(); model.hub() },
                    onAgain = { audio.stopVoice(); model.replayAdventure() }
                )
            }
            Screen.DUEL_PICK -> ArithmeticDuelPicker(
                maxNumber = settings.maxNumber,
                onBack = { audio.tap(); model.hub() },
                onStart = { audio.tap(); model.launchDuel(it) }
            )
            Screen.DUEL -> androidx.compose.runtime.key(model.adventureRun) {
                ArithmeticDuelScreen(
                    options = model.duelOptions,
                    maxNumber = settings.maxNumber, context = context, audio = audio,
                    onBack = { audio.stopVoice(); model.duelPicker() },
                    onAgain = { audio.stopVoice(); model.replayAdventure() }
                )
            }
            Screen.PRACTICE -> PracticeScreen(audio = audio,
                onBack = { audio.stopVoice(); model.hub() })
            Screen.DEFENSE -> DefenseScreen(settings, audio,
                onSettings = { audio.stopVoice(); model.settings() },
                onBack = { audio.stopVoice(); model.hub() })
            Screen.ORBIT -> OrbitScreen(settings, audio,
                destination = model.orbitKind,
                onSettings = { audio.stopVoice(); model.settings() },
                onBack = { audio.stopVoice(); model.hub() })
            Screen.PARENTS -> ParentDashboard(
                context = context, settings = settings,
                onBack = { audio.tap(); model.hub() },
                onPractice = { problems ->
                    audio.tap()
                    model.launchSolo(SoloGame.REVIEW, problems)
                }
            )
            Screen.PLAY -> {
                val round = session
                if (round != null) PlayScreen(
                    round = round,
                    revision = revision,
                    audio = audio,
                    onBack = { goBack() },
                    onChoose = { value ->
                        val outcome = model.choose(value)
                        if (outcome != AttemptOutcome.IGNORED) {
                            if (outcome == AttemptOutcome.CORRECT ||
                                outcome == AttemptOutcome.CORRECT_AFTER_RETRY) audio.success()
                            else audio.retry()
                            round.problem?.let { audio.sayAttempt(outcome, it, value) }
                        }
                    },
                    // High-frequency keypad presses give tactile feedback, but must not
                    // spawn overlapping SoundPool clicks during PCM narration.
                    onEnterDigit = { digit -> audio.keypadTap(); model.enterDigit(digit) },
                    onDeleteDigit = { audio.keypadTap(); model.deleteDigit() },
                    onToggleSign = { audio.keypadTap(); model.toggleNumericSign() },
                    onSubmitNumeric = {
                        val entered = round.numericDigits.toIntOrNull()
                        if (entered != null) {
                            val outcome = model.submitNumericAnswer()
                            if (outcome != AttemptOutcome.IGNORED) {
                                if (outcome == AttemptOutcome.CORRECT ||
                                    outcome == AttemptOutcome.CORRECT_AFTER_RETRY) audio.success()
                                else audio.retry()
                                round.problem?.let { audio.sayAttempt(outcome, it, entered) }
                            }
                        }
                    },
                    onSkip = {
                        audio.tap()
                        audio.stopVoice()
                        if (model.skip()) model.next()
                    },
                    onNext = { audio.tap(); audio.stopVoice(); model.next() },
                    onAdjust = { audio.tap(); model.settings() }
                )
            }
            Screen.SETTINGS -> SettingsScreen(
                initial = settings,
                audio = audio,
                onBack = { goBack() },
                onSave = { updated ->
                    model.save(updated)
                    audio.configure(model.settings)
                },
                onPreviewAudio = { audio.preview() },
                onAudioPreviewSettings = { audio.configure(it) }
            )
            Screen.RESULT -> ResultScreen(
                round = session,
                allStars = model.allStars,
                audio = audio,
                onAgain = { audio.tap(); model.start() },
                onHome = { audio.tap(); audio.stopVoice(); model.home() }
            )
        }

        if (exitPrompt != ExitPrompt.NONE) {
            PlanetExitDialog(
                isExitApp = exitPrompt == ExitPrompt.EXIT_APP,
                // The OS supplies feedback for system back; don't add a second haptic.
                onDismiss = { exitPrompt = ExitPrompt.NONE },
                onStay = {
                    audio.tap()
                    exitPrompt = ExitPrompt.NONE
                },
                onConfirm = {
                    audio.tap()
                    val confirm = exitPrompt
                    exitPrompt = ExitPrompt.NONE
                    audio.stopVoice()
                    if (confirm == ExitPrompt.EXIT_APP) activity?.finish() else model.home()
                }
            )
        }
    }
    }
}
