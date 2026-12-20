package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun BoardDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        // Dialogs install their own Android composition locals, including click sounds.
        SoundEffectOnInteraction(enabled = false, content = content)
    }
}

@Composable
internal fun OrbitScreen(
    settings: GameSettings, audio: AudioDirector, onSettings: () -> Unit, onBack: () -> Unit,
    destination: OrbitKind,
    model: OrbitController = viewModel<OrbitViewModel>().controller
) = SoundEffectOnInteraction(enabled = false) {
    // Keep only the game's feedback, controlled by the interaction sounds setting.
    LaunchedEffect(model, destination, model.loaded) {
        if (model.loaded) model.select(destination)
    }
    DisposableEffect(destination, audio) {
        audio.prepareGame(destination)
        onDispose { audio.releaseGame() }
    }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.foreground(true)
            if (event == Lifecycle.Event.ON_PAUSE) model.foreground(false)
        }
        lifecycle.lifecycle.addObserver(observer)
        model.foreground(lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycle.lifecycle.removeObserver(observer)
            if (model.foreground) model.foreground(false)
        }
    }
    val kind = model.kind
    val book = model.book
    val run = model.session
    // The controller saves the result immediately. Hold only the presentation for
    // the last impact, once, without re-playing it on restore, retry or resume.
    var finalHit by remember(run) { mutableStateOf(false) }
    val finish = remember(run) { mutableFloatStateOf(0f) }
    val finishing = finalHit && model.sheet == OrbitSheet.RESULT && model.foreground
    LaunchedEffect(run, finalHit, finishing) {
        if (!finalHit) return@LaunchedEffect
        if (finishing) {
            val start = withFrameNanos { it }
            while (finish.floatValue < OrbitFrameClock.FINISH_TICKS) {
                val elapsed = withFrameNanos { it } - start
                finish.floatValue = (elapsed.toFloat() / OrbitFrameClock.STEP_NS)
                    .coerceIn(0f, OrbitFrameClock.FINISH_TICKS)
            }
        }
        finish.floatValue = OrbitFrameClock.FINISH_TICKS
        finalHit = false
    }
    // Only the live game announces a result, even if a save retry recreates the dialog.
    var announced by remember(run) { mutableStateOf(run?.game?.result != OrbitResult.PLAYING) }
    if (run != null && model.sheet == OrbitSheet.RESULT && !finishing) {
        LaunchedEffect(run) {
            if (!announced) {
                announced = true
                if (model.foreground && model.session === run) audio.gameResult(run.game.result != OrbitResult.LOST)
            }
        }
    }
    val back: () -> Unit = { if (!finishing) model.back(onBack) }
    BackHandler { back() }
    val taps = remember { OrbitTapGuard() }
    val screen = remember(kind, run, book == null) { Any() }
    BoardBackdrop(destination) {
        BoxWithConstraints(Modifier.fillMaxSize().gameSafeArea()
            .orbitTapBoundary(taps) { screen to run?.game?.touchPage() }) {
            OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) {
                when {
                    kind == null -> {
                        Text("正在进入${destination.title}…", color = boardLook.accent, fontSize = 20.sp,
                            fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.Center))
                    }
                    book == null -> RecoveryPanel(model, kind, audio, back)
                    run == null -> OrbitMap(book, model, settings, audio, onSettings, back)
                    else -> key(run) {
                        OrbitPlay(run, kind, settings, model, audio, taps, finishing, finish) { finalHit = true }
                    }
                }
            }
            if (finishing) {
                Box(Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                })
            } else if (book != null && model.sheet != OrbitSheet.NONE) {
                if (model.sheet == OrbitSheet.QUESTION && run != null) {
                    OrbitQuestion(model, run, settings, audio, back, taps)
                } else {
                    OrbitDialog(model, book, run, settings, audio, onSettings, back, taps)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.RecoveryPanel(
    model: OrbitController, kind: OrbitKind, audio: AudioDirector, back: () -> Unit
) {
    var confirm by remember(kind) { mutableStateOf(false) }
    BackHandler(enabled = confirm) { confirm = false }
    GardenPanel(Modifier.align(Alignment.Center).widthIn(max = 520.dp).padding(12.dp)) {
        Text(if (confirm) "重新开始${kind.title}？" else "暂时无法读取${kind.title}的进度",
            color = SpaceInk, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        if (confirm) {
            Hint("新开一局后，这款游戏的旧进度、收集和记录将被替换。其他游戏不受影响。")
            ConfirmReplacement("新建进度", model.loaded,
                { audio.tap(); model.freshMap() }, { audio.tap(); confirm = false })
        } else {
            Hint("可以重试，或先玩其他游戏。返回不会改动原存档。")
            DialogPair("返回大厅", if (model.loaded) "重新读取" else "读取中", model.loaded,
                { audio.tap(); back() }, { audio.tap(); model.reload() })
            Spacer(Modifier.height(12.dp))
            BoardButton("新建进度", Modifier.align(Alignment.Start).fillMaxWidth(.48f),
                primary = false, enabled = model.loaded) { audio.tap(); confirm = true }
        }
    }
}

@Composable
private fun OrbitPlay(
    run: OrbitSession, kind: OrbitKind, settings: GameSettings, model: OrbitController, audio: AudioDirector,
    taps: OrbitTapGuard, finishing: Boolean, finish: FloatState, onFinish: () -> Unit
) {
    @Suppress("UNUSED_VARIABLE") val revision = model.revision
    val game = run.game
    val status = game.status
    val label = game.reward
    val pending = remember(run.pending, settings) { run.pendingLabel(settings) }
    val paused = !finishing && (model.sheet != OrbitSheet.NONE || !model.foreground || model.saving)
    val quiet = paused || game.holdingFrame
    DisposableEffect(run, audio, quiet) {
        if (quiet) audio.silenceGame()
        onDispose {
            if (!quiet) audio.silenceGame()
        }
    }
    val advancing = !paused && game.running && game.result == OrbitResult.PLAYING
    val clock = remember(run, kind) { OrbitFrameClock(kind) }
    val phase = remember(run) { mutableFloatStateOf(0f) }
    LaunchedEffect(run, advancing) {
        if (!advancing) return@LaunchedEffect
        var previous = withFrameNanos { it }
        fun canAdvance() = game.running && game.result == OrbitResult.PLAYING && model.foreground &&
            model.sheet == OrbitSheet.NONE && model.session === run && !model.saving
        while (canAdvance()) {
            val frame = withFrameNanos { it }
            // A guide can open between the suspension and the next composition.
            if (!canAdvance()) break
            val count = clock.advance(frame - previous)
            previous = frame
            if (count > 0) {
                model.tick(run, count)
                val cue = game.cues?.take()
                if (model.sheet == OrbitSheet.RESULT) onFinish()
                if (cue != null && (model.sheet == OrbitSheet.NONE || model.sheet == OrbitSheet.RESULT)) {
                    audio.gameAction(cue, byTouch = false)
                }
                if (!game.running || game.result != OrbitResult.PLAYING) clock.clear()
            }
            phase.floatValue = clock.fraction
        }
    }
    val controls = OrbitControls(audio, change = { action ->
        model.change(run) {
            action()
            val cue = game.cues?.take()
            if ((!game.running && !game.holdingFrame) || game.result != OrbitResult.PLAYING) {
                clock.clear()
                phase.floatValue = 0f
            }
            if (game.result != OrbitResult.PLAYING) onFinish()
            if (cue != null || game.result == OrbitResult.PLAYING) {
                audio.gameAction(cue, byTouch = true)
            }
        }
    }, ask = { model.ask(run, settings) }, paused = paused, taps = taps,
        frameFraction = { phase.floatValue }, finishTicks = { finish.floatValue })
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomy = orbitRoomy(maxWidth.value.toInt(), maxHeight.value.toInt())
        val barButton = if (roomy) Modifier.heightIn(min = 54.dp).widthIn(min = 85.dp) else Modifier
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(boardLook.base)
                .padding(horizontal = if (roomy) 14.dp else 7.dp, vertical = if (roomy) 5.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (roomy) 15.dp else 8.dp)) {
                BoardButton("暂停", barButton, primary = false) { audio.tap(); model.pause() }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val stage = kind.world.stages[game.stage - 1]
                    val name = if (pending != null && label != null) "$pending · ${stage.name}" else stage.name
                    val large = LocalDensity.current.fontScale > 1.5f
                    if (roomy && maxWidth >= (if (large) 660.dp else 520.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            kind.Emblem(Modifier.size(50.dp))
                            OrbitFit(name, Modifier.weight(1.15f), boardLook.accent, 21)
                            OrbitFit(status, Modifier.weight(1.45f), boardLook.detail, 19)
                            val progress = when {
                                run.answered > 0 -> "答对 ${run.answered} 题"
                                stage.bonus -> "特别挑战"
                                else -> "第 ${game.stage} 关"
                            }
                            OrbitFit(progress, Modifier.weight(.66f), boardLook.quiet, 16)
                        }
                    } else if (maxWidth >= if (large) 460.dp else 370.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            kind.Emblem(Modifier.size(40.dp))
                            OrbitFit(name, Modifier.weight(1f), boardLook.accent, 15)
                            OrbitFit(status, Modifier.weight(1.7f), boardLook.detail, 14)
                        }
                    } else {
                        Column {
                            OrbitFit(name, color = boardLook.accent, max = if (large) 12 else 14, min = 9)
                            OrbitFit(status, color = boardLook.detail, max = if (large) 12 else 14, min = 9)
                        }
                    }
                }
                BoardButton(label ?: game.idleLabel, barButton, enabled = label != null && !paused) {
                    audio.tap()
                    controls.ask()
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { kind.world.Board(game, controls) }
        }
    }
}

@Composable
private fun OrbitDialog(
    model: OrbitController, book: OrbitBook, run: OrbitSession?, settings: GameSettings, audio: AudioDirector,
    onSettings: () -> Unit, back: () -> Unit, taps: OrbitTapGuard
) {
    val stage = book.stages[model.stage - 1]
    val current = model.sheet
    val game = run?.game
    val saving = model.saving
    val title = when (current) {
        OrbitSheet.HELP -> "${book.kind.title}怎么玩"
        OrbitSheet.PAUSE -> "已暂停 · ${stage.name}"
        OrbitSheet.RESTART -> "重新开始这一关？"
        OrbitSheet.SWITCH -> "换到「${stage.name}」？"
        OrbitSheet.BAD_SAVE -> "这局进度暂时读不出来"
        OrbitSheet.NO_MATH -> "暂时出不了题"
        OrbitSheet.WRITE_FAILED -> "这次没能保存进度"
        OrbitSheet.RESULT -> when (game?.result) {
            OrbitResult.WON -> if (stage.bonus) "挑战完成" else "过关啦！"
            OrbitResult.DRAW -> "平局"
            else -> "这次没过关"
        }
        else -> return
    }
    fun command(action: () -> Unit) {
        if (current == model.sheet && !model.saving) {
            audio.tap()
            action()
        }
    }
    val dismiss = {
        if (current == model.sheet && current != OrbitSheet.WRITE_FAILED) back()
    }
    BoardDialog(onDismissRequest = dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnClickOutside = current != OrbitSheet.RESULT && !saving,
        dismissOnBackPress = !saving
    )) {
        key(current) {
            val wide = current == OrbitSheet.HELP || LocalDensity.current.fontScale > 1.15f
            OrbitSheetPanel(Modifier.orbitTapBoundary(taps) { current }
                .widthIn(max = if (wide) 660.dp else 510.dp)
                .fillMaxWidth(.95f).padding(vertical = 8.dp), body = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    book.kind.Emblem(Modifier.size(46.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(title, color = SpaceInk, fontSize = 21.sp, lineHeight = 27.sp,
                        fontWeight = FontWeight.Black, modifier = Modifier.weight(1f).semantics { heading() })
                }
                Spacer(Modifier.height(8.dp))
                when (current) {
                    OrbitSheet.HELP -> {
                        PinyinText(book.kind.howToPlay, color = SpaceInk, fontWeight = FontWeight.Bold,
                            fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(bottom = 12.dp))
                        book.kind.world.instructions.forEachIndexed { index, line ->
                            Row(Modifier.fillMaxWidth().padding(bottom = 9.dp)) {
                                Text("${index + 1}", fontWeight = FontWeight.Black, color = SpaceInk,
                                    textAlign = TextAlign.Center, modifier = Modifier.width(27.dp)
                                        .background(boardLook.accent, RoundedCornerShape(9.dp)))
                                Spacer(Modifier.width(8.dp))
                                PinyinText(line, modifier = Modifier.weight(1f), color = SpaceInk, fontSize = 15.sp, lineHeight = 22.sp)
                            }
                        }
                        Hint("答题时游戏暂停。点「稍后」会保留题目和输入，答错可以重试。")
                    }
                    OrbitSheet.PAUSE -> {
                        Hint(stage.goal)
                        if (run != null) RoundStats(run, settings)
                    }
                    OrbitSheet.RESTART, OrbitSheet.SWITCH, OrbitSheet.BAD_SAVE -> {
                        val previous = book.displacedBy(model.stage)?.let { book.stages[it - 1].name } ?: stage.name
                        val keep = when (book.kind) {
                            OrbitKind.PET -> "已收集的伙伴和已通过的关卡会保留。"
                            OrbitKind.TRIBE -> "岛上的建设和已通过的关卡会保留。"
                            else -> "其他关卡的进度和通关记录会保留。"
                        }
                        Hint("开始后会替换「$previous」的本局进度。$keep")
                    }
                    OrbitSheet.RESULT -> if (game != null && run != null) {
                        Hint(game.summary)
                        RoundStats(run, settings)
                    }
                    OrbitSheet.NO_MATH -> Hint("当前范围内没有生成合适的算式。试试扩大数字范围或减少数字个数，回来接着玩。")
                    OrbitSheet.WRITE_FAILED -> Hint("这局仍在内存中。请检查设备剩余空间后重试，关闭应用可能丢失最近的进度。")
                    else -> Unit
                }
            }) {
                when (current) {
                    OrbitSheet.HELP -> BoardButton(if (run == null) "返回关卡" else "返回暂停菜单",
                        Modifier.fillMaxWidth()) { command(back) }
                    OrbitSheet.PAUSE -> {
                        DialogPair("玩法说明", "继续游戏", !saving, { command(model::help) }, { command(back) })
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            BoardButton("重新开始", Modifier.weight(1f), primary = false, enabled = !saving) {
                                command(model::restart)
                            }
                            BoardButton(if (saving) "保存中…" else "保存退出", Modifier.weight(1f),
                                primary = false, enabled = !saving) { command(model::leave) }
                        }
                    }
                    OrbitSheet.RESTART ->
                        ConfirmReplacement("确认重开", !saving,
                            { command(model::confirmStart) }, { command(back) })
                    OrbitSheet.SWITCH, OrbitSheet.BAD_SAVE ->
                        DialogPair(if (current == OrbitSheet.SWITCH) "确认换关" else "重新开始", "取消", !saving,
                            { command(model::confirmStart) }, { command(back) })
                    OrbitSheet.RESULT -> if (game != null) {
                        val next = book.next(model.stage, BuildConfig.UNLOCK_DEFENSE_CAMPAIGN)
                        val won = game.result == OrbitResult.WON
                        DialogPair("返回关卡", when {
                            saving -> "保存中…"
                            won && next != null && next in book.saves -> "继续下一关"
                            won && next != null -> "下一关"
                            else -> "再玩一次"
                        }, !saving, { command(back) }, { command { model.afterResult(!won || next == null) } })
                    }
                    OrbitSheet.NO_MATH -> {
                        DialogPair("返回暂停菜单", "调整题目", true,
                            { command(back) }, { command { back(); onSettings() } })
                    }
                    OrbitSheet.WRITE_FAILED -> {
                        DialogPair("暂不退出", "重试保存", !saving, { command(model::stay) }, { command(model::retrySave) })
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
internal fun OrbitSheetPanel(
    modifier: Modifier, body: @Composable ColumnScope.() -> Unit, actions: @Composable ColumnScope.() -> Unit
) {
    // Long help, explanations and statistics scroll independently of the controls.
    BoxWithConstraints(modifier) {
        OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) {
            Column(Modifier.fillMaxWidth().boardPaper().padding(horizontal = 15.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f, fill = false).fillMaxWidth()
                    .orbitScroll(rememberScrollState(), light = true),
                    horizontalAlignment = Alignment.CenterHorizontally, content = body)
                Spacer(Modifier.height(8.dp))
                actions()
            }
        }
    }
}

@Composable
private fun ConfirmReplacement(label: String, enabled: Boolean, confirm: () -> Unit, cancel: () -> Unit) {
    // The initiating button is always on the left. Its old hit area must never
    // overlap the destructive action, even after the text reflows.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        BoardButton("取消", Modifier.weight(1f), enabled = enabled, onClick = cancel)
        BoardButton(label, Modifier.weight(1f), primary = false, enabled = enabled, onClick = confirm)
    }
}

@Composable
private fun DialogPair(other: String, primary: String, enabled: Boolean, secondaryClick: () -> Unit, click: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        BoardButton(other, Modifier.weight(1f), primary = false, enabled = enabled, onClick = secondaryClick)
        BoardButton(primary, Modifier.weight(1f), enabled = enabled, onClick = click)
    }
}

@Composable
private fun Hint(text: String) {
    PinyinText(text, Modifier.fillMaxWidth().padding(bottom = 12.dp), color = SpaceInk, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
private fun RoundStats(run: OrbitSession, settings: GameSettings) {
    val game = run.game
    FlowRow(Modifier.fillMaxWidth().background(boardLook.base, boardLook.cut).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val title = when {
            game.result == OrbitResult.PLAYING -> game.status
            game.score > 0 -> "${game.score} ${game.scoreUnit}"
            else -> ""
        }
        if (title.isNotBlank()) Text(title, color = boardLook.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
        Text("答对 ${run.answered} 题 · 一次答对 ${run.firstTry} 题", color = Color.White, fontSize = 14.sp)
        if (game.result == OrbitResult.PLAYING) {
            run.pendingLabel(settings)?.let { Text(it, color = boardLook.detail, fontSize = 14.sp) }
        }
    }
}
