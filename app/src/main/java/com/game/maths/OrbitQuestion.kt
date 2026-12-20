package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion

private val zeroDivisor = Regex("""÷[+−]*(?:0+(?:\.0*)?|\.0+)(?=$|[+−×÷])""")
private val twoPoints = Regex("""\.\d*\.""")

/** Only give a hint for an incomplete entry. The shared evaluator is the single
 * authority for enabling submission, including valid decimals and unary signs. */
internal fun orbitDraftHint(input: String): String? = when {
    input.isEmpty() || AnswerExpression.evaluate(input) != null -> null
    zeroDivisor.containsMatchIn(input) -> "除数不能是 0"
    twoPoints.containsMatchIn(input) -> "一个数只能有一个小数点"
    input.length >= AnswerExpression.MAX_LENGTH -> "已到上限，请删减后再算"
    input.last() in "+−×÷." -> "请补全算式"
    else -> "请检查数字和符号"
}

@Composable
internal fun OrbitQuestion(
    model: OrbitController, run: OrbitSession, settings: GameSettings, audio: AudioDirector, back: () -> Unit,
    taps: OrbitTapGuard
) {
    @Suppress("UNUSED_VARIABLE") val revision = model.revision
    val prompt = run.pending ?: return
    val typed = prompt.draft
    val attempts = prompt.mistakes
    var explaining by remember(prompt) { mutableStateOf(false) }
    var wrong by remember(prompt) { mutableStateOf<Int?>(null) }
    val numeric = settings.answerMode == AnswerMode.NUMERIC_INPUT
    val hint = if (numeric) orbitDraftHint(typed) else null
    fun submit(value: Double) {
        if (!numeric && wrong == value.toInt()) return
        val outcome = model.answer(prompt, value)
        if (outcome == AttemptOutcome.IGNORED) return
        if (outcome == AttemptOutcome.RETRY && !numeric) wrong = value.toInt()
        audio.stopVoice()
        audio.gameAnswer(outcome != AttemptOutcome.RETRY)
    }
    fun dismiss() {
        if (explaining) explaining = false
        else if (run.pending === prompt && run.asking) back()
    }
    LaunchedEffect(prompt) {
        if (settings.voiceEnabled) audio.sayQuestion(prompt.problem, run.answered + 1)
    }
    DisposableEffect(prompt) { onDispose { audio.stopVoice() } }
    BoardDialog(onDismissRequest = { dismiss() }) {
        val page = remember(prompt, explaining) { Any() }
        BoxWithConstraints(Modifier.orbitTapBoundary(taps) { page }
            .widthIn(max = 960.dp).fillMaxWidth(.95f).padding(vertical = 6.dp)) {
            val stacked = maxWidth < 464.dp && maxHeight > 420.dp
            val compact = maxHeight < 380.dp
            val roomy = maxWidth >= 764.dp && maxHeight >= 488.dp
            val largeText = LocalDensity.current.fontScale >= 1.4f
            val spacing = if (roomy) 16.dp else if (compact) 7.dp else 10.dp
            val question: @Composable () -> Unit = {
                Text(run.game.reward.orEmpty(), color = SpaceInk,
                    fontSize = if (roomy) 20.sp else 15.sp, lineHeight = if (roomy) 27.sp else 20.sp,
                    fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
                Text(prompt.problem.expression, color = SpaceInk,
                    fontSize = if (roomy) 34.sp else if (compact) 22.sp else 27.sp,
                    lineHeight = if (roomy) 43.sp else if (compact) 27.sp else 34.sp,
                    fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = if (roomy) 12.dp else 4.dp))
                if (hint != null || attempts > 0) {
                    Text(hint ?: "再算一次 · 已试 $attempts 次",
                        color = Color(0xFF993A24), fontSize = if (roomy) 17.sp else 13.sp,
                        lineHeight = if (roomy) 23.sp else 18.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                } else {
                    Text("游戏已暂停", fontSize = if (roomy) 17.sp else 13.sp,
                        lineHeight = if (roomy) 23.sp else 18.sp, color = Color(0xFF50617E))
                }
            }
            val commands: @Composable () -> Unit = {
                if (numeric) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(typed, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color.White).border(1.dp, Color(0xFFD8C9A7), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(typed.ifEmpty { "输入答案" }, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp,
                            color = if (typed.isEmpty()) Color(0xFF52627C) else SpaceInk, maxLines = 1,
                            modifier = Modifier.horizontalScroll(scroll))
                    }
                }
                FlowRow(Modifier.fillMaxWidth().padding(top = if (roomy) 16.dp else 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    BoardButton("稍后", primary = false) { audio.tap(); dismiss() }
                    if (attempts > 0) {
                        BoardButton("看讲解", primary = false) { audio.tap(); explaining = true }
                    }
                    if (settings.voiceEnabled) {
                        BoardButton("再听一遍", primary = false) {
                            audio.tap()
                            audio.sayQuestion(prompt.problem, run.answered + 1, repeat = true)
                        }
                    }
                }
            }
            val answers: @Composable () -> Unit = {
                if (numeric) {
                    OrbitKeypad(typed, compact, roomy, dimInactiveSubmit = true, onKey = {
                        audio.keypadTap()
                        model.key(prompt, it)
                    }) {
                        AnswerExpression.evaluate(prompt.draft)?.let(::submit)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                        prompt.problem.choices.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                row.forEach { value ->
                                    val missed = wrong == value
                                    val shape = RoundedCornerShape(14.dp)
                                    Box(Modifier.weight(1f).clip(shape)
                                        .background(if (missed) Color(0xFFFFE1DA) else Color.White)
                                        .border(1.5.dp, if (missed) Color(0xFFAE4329) else Color(0xFFD8C9A7), shape)
                                        .clickable(enabled = !missed, role = Role.Button) { submit(value.toDouble()) }
                                        .heightIn(min = if (roomy) 102.dp else if (compact) 60.dp else 70.dp).padding(5.dp),
                                        contentAlignment = Alignment.Center) {
                                        OrbitFit((if (missed) "× " else "") + value.toString(),
                                            color = if (missed) Color(0xFF993A24) else SpaceInk,
                                            max = if (roomy) 32 else 23, min = if (largeText) 9 else 11)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (explaining) {
                OrbitSheetPanel(Modifier.fillMaxWidth(), body = {
                    Text(prompt.problem.expression, color = SpaceInk, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    PinyinText(prompt.problem.explanation, Modifier.padding(vertical = 12.dp),
                        color = SpaceInk, fontSize = 16.sp, lineHeight = 23.sp)
                }) {
                    BoardButton("自己再算一次") { audio.tap(); explaining = false }
                }
            } else {
                val panel = Modifier.fillMaxWidth().boardPaper()
                val padding = if (roomy) 24.dp else if (compact) 9.dp else 15.dp
                val pinInput = maxHeight >= 240.dp && maxWidth >= 440.dp
                OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) {
                    if (stacked) {
                        Column(panel.orbitScroll(rememberScrollState(), light = true, innerPadding = true)
                            .padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            question()
                            commands()
                            answers()
                        }
                    } else {
                        // A long sum can scroll without moving the draft or the keypad.
                        Row(panel.padding(padding), horizontalArrangement = Arrangement.spacedBy(spacing + 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(Modifier.weight(1f, fill = false).orbitScroll(rememberScrollState(), light = true),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    question()
                                    if (!pinInput) commands()
                                }
                                if (pinInput) commands()
                            }
                            Box(Modifier.weight(if (numeric) 1.15f else 1.08f)
                                .orbitScroll(rememberScrollState(), light = true)) { answers() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrbitKeypad(typed: String, compact: Boolean, roomy: Boolean,
                         onKey: (String) -> Unit, showActions: Boolean = true,
                         dimInactiveSubmit: Boolean = false, submit: () -> Unit) {
    val height = if (roomy) 68.dp else if (compact) 48.dp else 54.dp
    val gap = if (roomy) 9.dp else if (compact) 4.dp else 6.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        GardenKeyRows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { key ->
                    val fill = when (key) {
                        "+", "−", "×", "÷" -> Color(0xFFE4F2E9)
                        "⌫" -> Color(0xFFE5EFFC)
                        else -> Color.White
                    }
                    DefenseAnswerKey(key, fill, Color(0xFFB9AD91),
                        Modifier.weight(1f).heightIn(min = height),
                        enabled = if (key == "⌫") typed.isNotEmpty() else typed.length < AnswerExpression.MAX_LENGTH
                    ) { onKey(key) }
                }
            }
        }
        if (showActions) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            DefenseAnswerKey("清空", Color(0xFFFFE8DF), Color(0xFFE9B29B), Modifier.weight(1f).heightIn(min = height),
                enabled = typed.isNotEmpty()) { onKey("清空") }
            val ready = AnswerExpression.evaluate(typed) != null
            val dim = dimInactiveSubmit && !ready
            DefenseAnswerKey("提交答案", if (dim) Color(0xFFC5CCCF) else StarGold,
                if (dim) Color(0xFF9CAAB4) else Color(0xFFE6AD3B), Modifier.weight(2f).heightIn(min = height),
                enabled = ready, onClick = submit)
        }
    }
}
