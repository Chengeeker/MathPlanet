package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun OrbitQuestion(
    model: OrbitController, run: OrbitSession, settings: GameSettings, audio: AudioDirector, back: () -> Unit
) {
    @Suppress("UNUSED_VARIABLE") val revision = model.revision
    val prompt = run.pending ?: return
    val typed = prompt.draft
    val attempts = prompt.mistakes
    var explaining by remember(prompt) { mutableStateOf(false) }
    var wrong by remember(prompt) { mutableStateOf<Int?>(null) }
    val numeric = settings.answerMode == AnswerMode.NUMERIC_INPUT
    fun submit(value: Double) {
        val outcome = model.answer(prompt, value)
        if (outcome == AttemptOutcome.IGNORED) return
        if (outcome == AttemptOutcome.RETRY && !numeric) wrong = value.toInt()
        audio.stopVoice()
        audio.practiceAnswer(outcome != AttemptOutcome.RETRY)
    }
    fun dismiss() {
        if (explaining) explaining = false
        else if (run.pending === prompt && run.asking) back()
    }
    LaunchedEffect(prompt) {
        if (settings.voiceEnabled) audio.sayQuestion(prompt.problem, run.answered + 1)
    }
    DisposableEffect(prompt) { onDispose { audio.stopVoice() } }
    Dialog(onDismissRequest = { dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.widthIn(max = 790.dp).fillMaxWidth(.95f).padding(vertical = 6.dp)) {
            val stacked = maxWidth < 485.dp
            val compact = maxHeight < 380.dp
            val question: @Composable () -> Unit = {
                Text(run.game.reward.orEmpty(), color = SpaceInk, fontSize = 15.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
                Text(prompt.problem.expression, color = SpaceInk,
                    fontSize = if (compact) 22.sp else 27.sp, lineHeight = if (compact) 27.sp else 34.sp,
                    fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp))
                if (attempts > 0) {
                    Text("再算一次 · 已试 $attempts 次",
                        color = Color(0xFF993A24), fontSize = 13.sp, lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                } else {
                    Text("游戏已暂停", fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFF50617E))
                }
                if (numeric) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(typed) { scroll.scrollTo(scroll.maxValue) }
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color.White).border(1.dp, Color(0xFFD8C9A7), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(typed.ifEmpty { "输入答案" }, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp,
                            color = if (typed.isEmpty()) Color(0xFF52627C) else SpaceInk, maxLines = 1,
                            modifier = Modifier.horizontalScroll(scroll))
                    }
                }
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GardenButton("稍后", primary = false) { audio.tap(); dismiss() }
                    if (attempts > 0) {
                        GardenButton("看讲解", primary = false) { audio.tap(); explaining = true }
                    } else if (settings.voiceEnabled) {
                        GardenButton("再听一遍", primary = false) {
                            audio.tap()
                            audio.sayQuestion(prompt.problem, run.answered + 1, repeat = true)
                        }
                    }
                }
            }
            val answers: @Composable () -> Unit = {
                if (numeric) {
                    OrbitKeypad(typed, compact, onKey = {
                        audio.keypadTap()
                        model.key(prompt, it)
                    }) {
                        AnswerExpression.evaluate(prompt.draft)?.let(::submit)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        prompt.problem.choices.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { value ->
                                    val missed = wrong == value
                                    val shape = RoundedCornerShape(14.dp)
                                    Box(Modifier.weight(1f).clip(shape)
                                        .background(if (missed) Color(0xFFFFE1DA) else Color.White)
                                        .border(1.5.dp, if (missed) Color(0xFFAE4329) else Color(0xFFD8C9A7), shape)
                                        .clickable(role = Role.Button) { submit(value.toDouble()) }
                                        .heightIn(min = if (compact) 56.dp else 66.dp).padding(5.dp),
                                        contentAlignment = Alignment.Center) {
                                        OrbitFit((if (missed) "× " else "") + value.toString(),
                                            color = if (missed) Color(0xFF993A24) else SpaceInk, max = 23, min = 12)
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
                    GardenButton("自己再算一次") { audio.tap(); explaining = false }
                }
            } else {
                val shape = RoundedCornerShape(23.dp)
                val panel = Modifier.fillMaxWidth().clip(shape).background(Color(0xFFF8F2E2))
                    .border(3.dp, StarGold, shape).verticalScroll(rememberScrollState())
                    .padding(if (compact) 10.dp else 17.dp)
                if (stacked) {
                    Column(panel, verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        question()
                        answers()
                    }
                } else {
                    Row(panel, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { question() }
                        Box(Modifier.weight(1.08f)) { answers() }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbitKeypad(typed: String, compact: Boolean, onKey: (String) -> Unit, submit: () -> Unit) {
    val answer = AnswerExpression.evaluate(typed)
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
        GardenKeyRows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { key ->
                    val fill = when (key) {
                        "+", "−", "×", "÷" -> Color(0xFFE4F2E9)
                        "⌫" -> Color(0xFFE5EFFC)
                        else -> Color.White
                    }
                    DefenseAnswerKey(key, fill, Color(0xFFB9AD91),
                        Modifier.weight(1f).heightIn(min = if (compact) 48.dp else 54.dp),
                        enabled = if (key == "⌫") typed.isNotEmpty() else typed.length < AnswerExpression.MAX_LENGTH
                    ) { onKey(key) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DefenseAnswerKey("清空", Color(0xFFFFE8DF), Color(0xFFE9B29B), Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = typed.isNotEmpty()) { onKey("清空") }
            DefenseAnswerKey("提交答案", StarGold, Color(0xFFE6AD3B), Modifier.weight(2f).heightIn(min = 48.dp),
                enabled = answer != null, onClick = submit)
        }
    }
}
