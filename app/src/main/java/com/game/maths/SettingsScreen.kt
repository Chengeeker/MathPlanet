package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SettingInk = Color(0xFF294369)
private val SettingGray = Color(0xFF506887)
private val SeaBlue = Color(0xFF609AEE)
private val SunGold = Color(0xFFFFB64C)

@Composable
fun SettingsScreen(
    initial: GameSettings,
    audio: AudioDirector,
    onBack: () -> Unit,
    onSave: (GameSettings) -> Unit,
    onPreviewAudio: () -> Unit,
    onAudioPreviewSettings: (GameSettings) -> Unit
) {
    var edit by remember(initial) { mutableStateOf(initial) }
    var maxText by remember(initial) { mutableStateOf(initial.maxNumber.toString()) }
    var customRange by remember(initial) {
        mutableStateOf(initial.maxNumber !in listOf(10, 50, 100, 1000))
    }
    var showError by remember { mutableStateOf(false) }
    val max = maxText.toIntOrNull()
    val valid = max != null && max in 3..1_000_000

    fun update(updated: GameSettings) {
        edit = updated
        onAudioPreviewSettings(updated)
    }
    fun save() {
        if (!valid) {
            audio.retry()
            showError = true
            return
        }
        onSave(edit.copy(
            minNumber = 0,
            maxNumber = max!!,
            gardenExtraChallenge = edit.gardenExtraChallenge && edit.canExtendGarden(max),
            allowNegative = false
        ))
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight
        val padding = if (wide) 20.dp else 15.dp
        Column(Modifier.fillMaxSize().padding(padding)) {
            if(PinyinLayoutPolicy.useStackedPageHeading(LocalPinyinEnabled.current,this@BoxWithConstraints.maxWidth.value)) {
                Column(Modifier.fillMaxWidth()) {
                    SmallPill("← 返回",onBack)
                    PinyinText("⚙️ 探险设置",color=SettingInk,
                        fontSize=20.sp,fontWeight=FontWeight.Black)
                }
            } else {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    SmallPill("← 返回",onBack)
                    Spacer(Modifier.width(12.dp))
                    PinyinText("⚙️ 探险设置",color=SettingInk,
                        fontSize=PinyinLayoutPolicy.pageTitleSp(25f,LocalPinyinEnabled.current).sp,
                        fontWeight=FontWeight.Black,modifier=Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(12.dp))
            val mathOptions: @Composable () -> Unit = {
                AnswerModeSection(edit.answerMode, audio) { mode -> edit = edit.copy(answerMode = mode) }
                RangeSection(
                    maxText = maxText, customRange = customRange,
                    onMax = { maxText = it; showError = false },
                    onPreset = { n ->
                        audio.tap()
                        maxText = n.toString()
                        customRange = false
                        showError = false
                    },
                    onCustom = { audio.tap(); customRange = true },
                    invalid = !valid && (showError || maxText.isNotEmpty())
                )
                OperationSection(edit.operations, audio) { ops -> edit = edit.copy(operations = ops) }
            }
            val moreOptions: @Composable () -> Unit = {
                ComplexitySection(edit, max, audio) { edit = it }
                AudioSection(edit, audio, { update(it) }, onPreviewAudio)
                GameAppInfo { audio.tap() }
                Spacer(Modifier.height(2.dp))
            }
            val spacing = Arrangement.spacedBy(12.dp)
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
                        mathOptions()
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
                        moreOptions()
                    }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
                    mathOptions()
                    moreOptions()
                }
            }
            Spacer(Modifier.height(10.dp))
            KidMainButton("💾 保存设置", { audio.tap(); save() }, SunGold, if (wide) 58.dp else 62.dp)
        }
    }
}

// Use the same generator as the games. A separate seed keeps the preview stable
// while other preferences change, without consuming the next round's random draws.
internal fun GameSettings.previewProblem(upper: Int?): MathProblem? {
    if (upper == null || upper !in 3..1_000_000) return null
    val scope = copy(minNumber = 0, maxNumber = upper, allowNegative = false)
    return MathEngine.generate(scope, kotlin.random.Random(71))
}

internal fun GameSettings.hasNarrowPractice(upper: Int?): Boolean {
    if (upper == null || upper !in 3..1_000_000 || operations.size != 1) return false
    return when (operations.single()) {
        Operation.ADD -> terms >= 3 && upper <= terms + 1
        Operation.SUBTRACT -> terms >= 3 && upper <= terms
        Operation.MULTIPLY, Operation.DIVIDE -> upper < (if (terms == 2) 6 else 12)
    }
}

internal fun GameSettings.canExtendGarden(upper: Int?) =
    upper != null && upper in 3..1_000_000 && (upper < 1_000_000 || terms < 5)

@Composable
private fun AnswerModeSection(
    selected: AnswerMode,
    audio: AudioDirector,
    onChange: (AnswerMode) -> Unit
) {
    SettingCard("✏️ 怎样回答？", "用于算数探险和七款闯关游戏。计算对决固定四选一。") {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            AnswerMode.entries.forEach { mode ->
                val chosen = mode == selected
                val title = if (mode == AnswerMode.MULTIPLE_CHOICE) "🎯 四选一" else "✍️ 数字填空"
                Box(
                    Modifier.weight(1f)
                        .background(if (chosen) SeaBlue.copy(alpha = .19f) else Color(0xFFF3F5FA),
                            RoundedCornerShape(14.dp))
                        .border(2.dp, if (chosen) SeaBlue else Color.Transparent,
                            RoundedCornerShape(14.dp))
                        .semantics { this.selected = chosen }
                        .clickable {
                            audio.tap()
                            onChange(mode)
                        }
                        .padding(vertical = 15.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PinyinText(title, color = SettingInk, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp, textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        PinyinText(
            if (selected == AnswerMode.NUMERIC_INPUT)
                "不显示候选答案，由孩子通过应用内数字键盘独立填写。"
            else "从四个数字中选择答案，适合刚开始接触数学的孩子。",
            color = SettingGray, fontSize = 12.sp
        )
    }
}

@Composable
private fun SettingCard(
    title: String, description: String,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth()
        .background(Color.White.copy(alpha = .94f), RoundedCornerShape(24.dp))
        .border(2.dp, Color.White, RoundedCornerShape(24.dp))
        .padding(15.dp)) {
        PinyinText(title, color = SettingInk, fontWeight = FontWeight.Black, fontSize = 20.sp)
        PinyinText(description, color = SettingGray, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SettingOption(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(modifier.heightIn(min = 48.dp).clip(shape)
        .background(if (active) StarGold else Color(0xFFEFF4FD))
        .border(1.5.dp, if (active) Color(0xFFBB7E27) else Color(0xFFD2E1F9), shape)
        .semantics { selected = active }.clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        PinyinText(label, fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
            color = SettingInk, textAlign = TextAlign.Center, fontSize = 15.sp)
    }
}

@Composable
private fun RangeSection(
    maxText: String,
    customRange: Boolean,
    onMax: (String) -> Unit,
    onPreset: (Int) -> Unit,
    onCustom: () -> Unit,
    invalid: Boolean
) {
    SettingCard("🔢 学习范围设置", "在这里设置日常练习的数字和答案范围") {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val separate = maxWidth / LocalDensity.current.fontScale < 323.dp || LocalPinyinEnabled.current
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 50, 100, 1000).forEach { n ->
                        SettingOption(n.toString(), !customRange && maxText == n.toString(),
                            Modifier.weight(if (n == 1000) 1.35f else 1f)) { onPreset(n) }
                    }
                    if (!separate) SettingOption("自定义", customRange, Modifier.weight(1.3f), onCustom)
                }
                if (separate) SettingOption("自定义", customRange, Modifier.fillMaxWidth(), onCustom)
            }
        }
        if (customRange) {
            Spacer(Modifier.height(9.dp))
            PinyinText("最大数字（3～1,000,000）", color = SettingInk, fontSize = 14.sp)
            Spacer(Modifier.height(5.dp))
            val shape = RoundedCornerShape(15.dp)
            BasicTextField(
                value = maxText, singleLine = true,
                onValueChange = { if (it.length <= 7 && it.all(Char::isDigit)) onMax(it) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(SettingInk),
                textStyle = TextStyle(color = SettingInk, fontWeight = FontWeight.Bold, fontSize = 18.sp),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "最大数字" }
                    .background(AdventureCard, shape)
                    .border(2.dp, if (invalid) Color(0xFFB43C34) else SeaBlue, shape)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        PinyinText(
            if (invalid) "⚠️ 最大数字应为 3～1,000,000。"
            else {
                val upper = maxText.toIntOrNull()
                if (upper == null) "请输入最大数字"
                else "学习范围  0 ～ $upper"
            },
            color = if (invalid) Color(0xFFE15D5C) else SettingInk,
            fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 5.dp)
        )
        PinyinText("算数探险和七款闯关游戏的算式、答案按这里出题。花园大阳光可单独进阶。金币和步数另算，小小商店最多算到 200 元。",
            color = SettingGray, fontSize = 12.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun OperationSection(
    selected: Set<Operation>,
    audio: AudioDirector,
    onChange: (Set<Operation>) -> Unit
) {
    SettingCard("🧮 运算魔法", "选择一种或多种运算") {
        val all = Operation.entries
        all.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { op ->
                    val active = op in selected
                    val color = when(op) {
                        Operation.ADD -> Color(0xFFFF86A1)
                        Operation.SUBTRACT -> SeaBlue
                        Operation.MULTIPLY -> SunGold
                        Operation.DIVIDE -> Color(0xFF58D3B2)
                    }
                    Box(
                        Modifier.weight(1f)
                            .background(if(active) color.copy(alpha=.23f)
                                else Color(0xFFF1F2F8), RoundedCornerShape(15.dp))
                            .border(2.dp, if(active) color else Color.Transparent,
                                RoundedCornerShape(15.dp))
                            .semantics { this.selected = active }
                            .clickable {
                                audio.tap()
                                val ops = if (active) selected - op else selected + op
                                if(ops.isNotEmpty()) onChange(ops)
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PinyinText(op.symbol + " " + when(op){
                            Operation.ADD -> "加法"
                            Operation.SUBTRACT -> "减法"
                            Operation.MULTIPLY -> "乘法"
                            Operation.DIVIDE -> "除法"
                        }, color = SettingInk, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PinyinText("算数探险和七款闯关游戏只出选中的运算。计算对决只用加减法。",
            color = SettingGray, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun ComplexitySection(
    edit: GameSettings, upper: Int?, audio: AudioDirector, onChange: (GameSettings) -> Unit
) {
    SettingCard("🧩 题目复杂度", "每道题可以有几个数字？") {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            (2..5).forEach { n ->
                SettingOption(n.toString(), n == edit.terms, Modifier.weight(1f)) {
                    audio.tap()
                    onChange(edit.copy(terms = n))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val example = remember(upper, edit.operations, edit.terms) { edit.previewProblem(upper) }
        PinyinText(if (example == null) "请先设置有效的学习范围" else "例题  ${example.expression}",
            color = SettingInk, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 22.sp)
        if (edit.hasNarrowPractice(upper)) {
            val hint = if (upper == 3 && edit.terms >= 3 && edit.operations.single() == Operation.DIVIDE)
                "3 以内只练连续除法，商会是 1。可以调大范围或多选一种运算。"
            else "范围较小，答案容易重复。可以调大范围或多选一种运算。"
            PinyinText(hint,
                color = Color(0xFF914818), fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(6.dp))
        val available = edit.canExtendGarden(upper)
        SettingSwitch("花园大阳光进阶题", when {
            example == null -> "请先设置有效的学习范围。"
            !available -> "范围和数字个数都已到上限，大阳光也按当前设置出题。"
            edit.gardenExtraChallenge -> "仅大阳光会扩大数字范围或多算一步，运算种类保持不变。"
            else -> "关闭时，大阳光也按当前设置出题。答对同样得 75 阳光。"
        }, edit.gardenExtraChallenge && available, audio, enabled = available) {
            onChange(edit.copy(gardenExtraChallenge = it))
        }
        Spacer(Modifier.height(9.dp))
        PinyinText("算数探险和小小商店每局 " + edit.roundLength + " 道题",
            color = SettingInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        PinyinText("闯关游戏的题数由玩法决定。关卡改变游戏难度，算式难度按上面的设置。",
            color = SettingGray, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            for (rounds in 5..20 step 5) {
                SettingOption(rounds.toString(), rounds == edit.roundLength, Modifier.weight(1f)) {
                    audio.tap()
                    onChange(edit.copy(roundLength = rounds))
                }
            }
        }
    }
}

@Composable
private fun AudioSection(
    edit: GameSettings,
    audio: AudioDirector,
    onChange: (GameSettings) -> Unit,
    onPreviewAudio: () -> Unit
) {
    SettingCard("🎵 声音与节奏", "像儿童动画一样，有音乐也有小恐龙的鼓励") {
        SettingSwitch("🔤 汉字拼音辅助", "开启后为界面与题目中的汉字标注拼音；默认关闭",
            edit.pinyinEnabled, audio) { onChange(edit.copy(pinyinEnabled=it)) }
        Spacer(Modifier.height(7.dp))
        SettingSwitch("🗣️ 中文语音", "内置离线中文读题和鼓励",
            edit.voiceEnabled, audio) { onChange(edit.copy(voiceEnabled=it)) }
        Spacer(Modifier.height(4.dp))
        PinyinText(audio.voiceStatus, color = Color(0xFF328B75), fontSize = 12.sp)
        PinyinText(audio.playbackStatus, color = SettingInk, fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 5.dp))
        PinyinText("如果试听没声音，请检查平板的媒体音量，而不是铃声音量。",
            color = SettingGray, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        SmallPill("🔊 试听小恐龙配音", { audio.tap(); onPreviewAudio() })
        Spacer(Modifier.height(12.dp))
        PinyinText("🧪 配音播放方式", color = SettingInk,
            fontSize = 15.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // A phonetic annotation consumes vertical space and requires a
            // legible full-width label. Two 50%-width chips on a phone used to
            // split the final "出" of "PCM 软件直出" onto another line.
            val stacked = PinyinLayoutPolicy.stackVoiceModeOptions(
                LocalPinyinEnabled.current, maxWidth.value)
            if (stacked) {
                Column(Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoicePlaybackMode.entries.forEach { mode ->
                        VoiceModeChoice(mode, edit.voicePlaybackMode,
                            Modifier.fillMaxWidth(), audio) {
                            onChange(edit.copy(voicePlaybackMode = mode))
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoicePlaybackMode.entries.forEach { mode ->
                        VoiceModeChoice(mode, edit.voicePlaybackMode,
                            Modifier.weight(1f), audio) {
                            onChange(edit.copy(voicePlaybackMode = mode))
                        }
                    }
                }
            }
        }
        PinyinText(
            if (edit.voicePlaybackMode == VoicePlaybackMode.DIRECT_PCM)
                "推荐尝试：应用内把音频重采样为 48 kHz，整句预加载播放，不使用媒体解码器。"
            else "旧版对照：系统 MediaPlayer 播放本地 WAV。切换后可点击上方试听。",
            color = SettingGray, fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
        )
        Spacer(Modifier.height(5.dp))
        SettingSwitch("🎼 轻快背景音乐", "语音播报期间暂停音乐，朗读结束后恢复",
            edit.musicEnabled, audio) { onChange(edit.copy(musicEnabled=it)) }
        if (edit.musicEnabled) {
            PinyinText("音乐音量 " + (edit.musicVolume*100).toInt() + "%",
                color = SettingGray, fontSize = 12.sp)
            GardenVolume(value = edit.musicVolume, onChange = {
                onChange(edit.copy(musicVolume=it))
            })
        }
        SettingSwitch("🎶 互动音效", "按键、答对与鼓励使用不同音效",
            edit.soundEnabled, audio) { onChange(edit.copy(soundEnabled=it)) }
        SettingSwitch("📳 触摸震动", "轻触、答对、答错都有不同手感",
            edit.hapticsEnabled, audio) { onChange(edit.copy(hapticsEnabled=it)) }
        PinyinText("全部声音均已内置，不需要联网。", fontSize = 12.sp, color = SettingGray)
    }
}

/** Audio output choices remain single-line even with phonetic ruby enabled.
 * On narrow annotated screens the two choices stack vertically for legibility.
 */
@Composable
private fun VoiceModeChoice(
    mode: VoicePlaybackMode,
    selected: VoicePlaybackMode,
    modifier: Modifier,
    audio: AudioDirector,
    onSelect: () -> Unit
) {
    val active = mode == selected
    val annotated = LocalPinyinEnabled.current
    val caption = if (mode == VoicePlaybackMode.DIRECT_PCM)
        "PCM 软件直出" else "系统媒体播放"
    Box(
        modifier
            .heightIn(min = if (annotated) 62.dp else 44.dp)
            .background(if (active) Color(0xFFD9F6EA)
                else Color(0xFFF1F3F9), RoundedCornerShape(15.dp))
            .border(2.dp, if (active) Color(0xFF53C8A8)
                else Color.Transparent, RoundedCornerShape(15.dp))
            .clickable {
                audio.tap()
                onSelect()
            }
            .padding(vertical = 12.dp, horizontal = if (annotated) 9.dp else 3.dp),
        contentAlignment = Alignment.Center
    ) {
        PinyinText(caption,
            modifier = Modifier.fillMaxWidth(),
            color = SettingInk, fontWeight = FontWeight.Bold,
            fontSize = 13.sp, textAlign = TextAlign.Center,
            maxLines = 1, softWrap = false)
    }
}

@Composable
private fun GardenVolume(value: Float, onChange: (Float) -> Unit) {
    val update by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(value)
    val radius = with(LocalDensity.current) { 13.dp.toPx() }
    var width by remember { mutableStateOf(1f) }
    var dragValue by remember { mutableStateOf(value) }
    val drag = rememberDraggableState { delta ->
        dragValue = (dragValue + delta / width).coerceIn(0f, 1f)
        update(dragValue)
    }
    Canvas(Modifier.fillMaxWidth().height(48.dp)
        .onSizeChanged { width = (it.width - 2 * radius).coerceAtLeast(1f) }
        .progressSemantics(value)
        .semantics {
            contentDescription = "音乐音量"
            setProgress { update(it.coerceIn(0f, 1f)); true }
        }
        .onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            val step = when (it.key) {
                Key.DirectionLeft -> -.05f
                Key.DirectionRight -> .05f
                else -> return@onKeyEvent false
            }
            update((current + step).coerceIn(0f, 1f))
            true
        }.focusable()
        .pointerInput(radius) { detectTapGestures { update(((it.x - radius) / width).coerceIn(0f, 1f)) } }
        .draggable(drag, Orientation.Horizontal, onDragStarted = {
            dragValue = ((it.x - radius) / width).coerceIn(0f, 1f)
            update(dragValue)
        })) {
        val left = Offset(radius, center.y)
        val thumb = Offset(radius + value * width, center.y)
        drawLine(Color(0xFFDCE9FA), left, Offset(size.width - radius, center.y), 10.dp.toPx(), StrokeCap.Round)
        drawLine(SeaBlue, left, thumb, 10.dp.toPx(), StrokeCap.Round)
        drawCircle(Color(0xFFBB7E27), radius, thumb)
        drawCircle(StarGold, radius - 1.5.dp.toPx(), thumb)
        drawCircle(AdventureCard, radius * .36f, thumb)
    }
}

@Composable
private fun SettingSwitch(
    label: String, note: String, checked: Boolean,
    audio: AudioDirector, enabled: Boolean = true, onChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch) {
        audio.tap()
        onChange(it)
    }.heightIn(min = 48.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PinyinText(label, color = SettingInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            PinyinText(note, color = SettingGray, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        val track = if (!enabled) Color(0xFFB7C3D1) else if (checked) StarGold else Color(0xFFDCE9FA)
        val border = if (checked) Color(0xFFBB7E27) else Color(0xFF849FBE)
        Box(Modifier.size(54.dp, 32.dp).background(track, CircleShape)
            .border(1.5.dp, border, CircleShape).padding(4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(24.dp).background(if (checked) SpaceInk else Color.White, CircleShape)
                .border(1.dp, border, CircleShape))
        }
    }
}

@Composable
private fun GameAppInfo(tap: () -> Unit) {
    val info = dev.chengeeker.appinfo.rememberAppInfo()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Color.White.copy(alpha = .94f)).padding(vertical = 4.dp)) {
        listOf("检查更新" to info.check, "开放源代码许可" to info.licenses,
            "隐私政策" to info.privacy, "关于应用" to info.about).forEach { (label, open) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .clickable(role = Role.Button) { tap(); open() }
                .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                PinyinText(label, Modifier.weight(1f), color = SettingInk,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold)
                androidx.compose.material3.Text("›", color = SettingInk.copy(alpha = .72f), fontSize = 22.sp)
            }
        }
    }
}
