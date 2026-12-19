package com.game.maths

import androidx.compose.foundation.ScrollState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

internal val OrbitNight = Color(0xFF17223F)
internal val OrbitPanel = Color(0xFF304569)
internal val OrbitAqua = Color(0xFF8BF0DB)
internal val OrbitPale = Color(0xFFCCD7EC)
private val scrollEdge = Color(0xFF765D40)

/** Keep long instructions discoverable without covering controls or adding a
 * touch target. Some callers already provide a gutter outside the viewport. */
internal fun Modifier.orbitScroll(
    state: ScrollState, light: Boolean = false, innerPadding: Boolean = false
): Modifier = drawWithContent {
    drawContent()
    val extent = state.maxValue
    val inset = 12.dp.toPx()
    val track = size.height - 2f * inset
    if (extent == Int.MAX_VALUE || extent < 2.dp.toPx() || track <= 0f) return@drawWithContent
    val x = size.width + (if (innerPadding) -4.5f else 3f) * density
    val thumb = (track * size.height / (size.height + extent)).coerceIn(minOf(20.dp.toPx(), track), track)
    val start = inset + (track - thumb) * (state.value.toFloat() / extent).coerceIn(0f, 1f)
    val tint = if (light) SpaceInk else StarGold
    drawLine(tint.copy(alpha = .15f), Offset(x, inset), Offset(x, inset + track), 3.dp.toPx(), StrokeCap.Round)
    drawLine(tint.copy(alpha = .78f), Offset(x, start), Offset(x, start + thumb), 3.dp.toPx(), StrokeCap.Round)
}.verticalScroll(state)

@Composable
internal fun OrbitKind.Emblem(modifier: Modifier) {
    when (this) {
        OrbitKind.CHESS -> ChessEmblem(modifier)
        OrbitKind.PET -> PetEmblem(modifier)
        OrbitKind.TRIBE -> TribeEmblem(modifier)
        OrbitKind.SIEGE -> SiegeEmblem(modifier)
        OrbitKind.ESTATE -> EstateEmblem(modifier)
        OrbitKind.BEACON -> BeaconEmblem(modifier)
    }
}

@Composable
internal fun OrbitEntrance(onOpen: (OrbitKind?) -> Unit) {
    val shape = RoundedCornerShape(23.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).background(AdventureCard).border(2.dp, Color.White, shape)
        .padding(horizontal = 10.dp, vertical = 6.dp)) {
        val cell = (if (LocalPinyinEnabled.current) 86.dp else 80.dp) *
            LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
        val compact = maxWidth < 480.dp
        val columns = when {
            maxWidth >= cell * 6 -> 6
            maxWidth >= cell * 3 -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = "进入星球乐园") { onOpen(null) }
                .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PinyinText("星球乐园", Modifier.weight(1f), color = AdventureInk,
                    fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold)
                PinyinText("进入乐园 →", color = Color(0xFF99501E), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            OrbitKind.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { kind ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                            .clickable(role = Role.Button) { onOpen(kind) }
                            .padding(top = 3.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            kind.Emblem(Modifier.size(if (columns == 6) 74.dp else 52.dp))
                            PinyinText(kind.title, color = AdventureInk, fontWeight = FontWeight.Bold,
                                fontSize = if (columns == 6) 15.sp else 14.sp,
                                lineHeight = if (columns == 6) 22.sp else 20.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrbitLobby(model: OrbitController, settings: GameSettings, audio: AudioDirector,
                        onSettings: () -> Unit, onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        GardenSky()
        val tight = maxHeight < 390.dp
        val roomy = orbitRoomy(maxWidth.value.toInt(), maxHeight.value.toInt())
        val scale = LocalDensity.current.fontScale
        val showRange = maxWidth > 600.dp && (scale <= 1.65f || maxWidth >= 760.dp)
        val narrow = maxWidth < 480.dp || (scale > 1.25f && maxWidth < 760.dp)
        val columns = when {
            maxWidth >= 625.dp -> 3
            maxWidth >= 400.dp -> 2
            else -> 1
        }
        val gap = if (tight) 7.dp else if (roomy) 16.dp else 12.dp
        val space = ((maxHeight - (if (roomy) 64.dp else 56.dp) - gap * 4) / (6 / columns))
            .coerceIn(96.dp, if (roomy) 380.dp else 248.dp)
        val tall = space >= 184.dp && (scale <= 1.25f || space >= 222.dp && scale <= 1.5f)
        val compact = !tall && (scale > 1.12f || maxWidth / columns < 226.dp)
        Column(Modifier.align(Alignment.Center).widthIn(max = 1340.dp).fillMaxSize()
            .padding(horizontal = if (tight) 12.dp else 22.dp, vertical = gap),
            verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OrbitFit("星球乐园", Modifier.weight(1f).semantics { heading() }, SpaceInk,
                    max = if (tight) 19 else if (roomy) 34 else 23)
                if (showRange) {
                    val ops = settings.operations.sortedBy { it.ordinal }.joinToString(" ") { it.symbol }
                    OrbitFit("${settings.minNumber}～${settings.maxNumber}  $ops  ·  ${settings.answerMode.label}",
                        Modifier.weight(1.35f).padding(end = 12.dp), SpaceInk, if (roomy) 18 else 13,
                        weight = if (roomy) FontWeight.Bold else FontWeight.Medium)
                }
                if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) {
                    Text("开发版", color = SpaceInk, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
                }
                GardenButton(if (narrow) "设置" else "调整题目", primary = false) { audio.tap(); onSettings() }
                Spacer(Modifier.width(8.dp))
                GardenButton(if (narrow) "返回" else "返回游戏大厅", primary = false) { audio.tap(); onBack() }
            }
            Column(Modifier.fillMaxWidth().weight(1f).orbitScroll(rememberScrollState(), light = true),
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)) {
                OrbitKind.entries.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { kind ->
                            val book = model.books[kind]
                            val progress = when {
                                !model.loaded -> "读取进度中…"
                                book == null -> "检查存档"
                                book.saves.isNotEmpty() -> {
                                    val stage = book.stages[book.focus - 1]
                                    when {
                                        !compact -> "继续 · ${stage.name}"
                                        stage.bonus -> "继续 · 特别"
                                        else -> "继续 · 第${book.campaign.indexOf(book.focus) + 1}关"
                                    }
                                }
                                book.completed == 0 -> "${book.campaign.size} 关冒险"
                                else -> "已通过 ${book.completed} / ${book.campaign.size} 关"
                            }
                            WorldCard(kind, progress, tall, compact, space, Modifier.weight(1f).fillMaxHeight(),
                                enabled = model.loaded) { audio.tap(); model.select(kind) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldCard(kind: OrbitKind, progress: String, tall: Boolean, compact: Boolean, space: Dp,
                      modifier: Modifier, enabled: Boolean, enter: () -> Unit) {
    val shape = RoundedCornerShape(19.dp)
    val base = when (kind) {
        OrbitKind.CHESS -> Color(0xFFFFD87A)
        OrbitKind.PET -> Color(0xFFA4E7C9)
        OrbitKind.TRIBE -> Color(0xFFFFBE8A)
        OrbitKind.SIEGE -> Color(0xFFAFD8FF)
        OrbitKind.ESTATE -> Color(0xFFFFB7AC)
        OrbitKind.BEACON -> Color(0xFFD1C4FA)
    }
    val card = modifier.heightIn(min = space).clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFFFFF3D5), base)))
        .border(2.dp, scrollEdge, shape).clickable(enabled = enabled, role = Role.Button, onClick = enter)
        .padding(horizontal = 9.dp, vertical = 6.dp)
    val broad = tall && space >= 260.dp
    val legend = @Composable {
        Text(kind.title, color = SpaceInk, fontSize = if (broad) 25.sp else if (tall) 20.sp else 15.sp,
            lineHeight = if (broad) 33.sp else if (tall) 27.sp else 21.sp,
            fontWeight = if (tall) FontWeight.Black else FontWeight.Bold)
        Text(if (tall) kind.hint else kind.hint.replace("，", "\n"),
            color = SpaceInk, fontSize = if (broad) 16.sp else 12.sp, lineHeight = if (broad) 22.sp else 18.sp)
        if (tall) {
            Text(progress, color = SpaceInk, fontSize = if (broad) 16.sp else 12.sp,
                lineHeight = if (broad) 22.sp else 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = if (broad) 9.dp else 4.dp))
        } else {
            OrbitFit(progress, Modifier.padding(top = 4.dp), SpaceInk, max = 12, min = 10, weight = FontWeight.Medium)
        }
    }
    if (compact) {
        Column(card, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                kind.Emblem(Modifier.size((space * .43f).coerceIn(44.dp, 64.dp)))
                Spacer(Modifier.width(5.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    OrbitFit(kind.title, color = SpaceInk, max = 15, min = 11)
                    OrbitFit(progress, color = SpaceInk, max = 12, min = 10, weight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(6.dp))
            OrbitFit(kind.hint, color = SpaceInk, max = 12, min = 10, weight = FontWeight.Normal)
        }
    } else if (tall) {
        Column(card, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            kind.Emblem(Modifier.size((space - (if (broad) 112.dp else 96.dp)).coerceIn(68.dp, 202.dp)))
            legend()
        }
    } else {
        Row(card, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            kind.Emblem(Modifier.size((space * .65f).coerceIn(50.dp, 82.dp)))
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f, fill = false)) { legend() }
        }
    }
}

@Composable
internal fun OrbitMap(book: OrbitBook, model: OrbitController, audio: AudioDirector, back: () -> Unit) {
    val stage = model.stage
    val choice = book.stages[stage - 1]
    val developer = BuildConfig.UNLOCK_DEFENSE_CAMPAIGN
    val open = book.canStart(stage, developer)
    val extra = (1..book.stages.size).filter { book.stages[it - 1].bonus }
    val indices = if (choice.bonus) extra else book.campaign
    val scale = LocalDensity.current.fontScale
    val selected = remember(book.kind) { mutableStateMapOf<Boolean, Int>() }
    fun tab(bonus: Boolean) {
        if (bonus == choice.bonus) return
        selected[choice.bonus] = stage
        val group = if (bonus) extra else book.campaign
        model.preview(selected[bonus] ?: group.lastOrNull { it in book.saves }
            ?: group.firstOrNull { it !in book.best } ?: group.first())
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(OrbitNight)
        .padding(horizontal = 10.dp, vertical = 5.dp)) {
        val short = maxHeight < 410.dp
        val roomy = orbitRoomy(maxWidth.value.toInt(), maxHeight.value.toInt())
        val side = maxWidth >= 490.dp || (short && maxWidth >= 410.dp)
        val showEmblem = side && (maxWidth >= 560.dp || scale < 1.5f)
        val detailFraction = when {
            short && scale > 1.65f -> .44f
            scale > 1.2f -> .39f
            else -> .34f
        }
        val gap = if (short) 5.dp else if (roomy) 14.dp else 10.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (showEmblem) book.kind.Emblem(Modifier.size(if (roomy) 58.dp else 46.dp))
                OrbitFit(book.kind.title, Modifier.weight(1f).semantics { heading() }, StarGold,
                    max = if (roomy) 26 else if (side) 18 else 16, min = 10)
                GardenButton("玩法", primary = false) { audio.tap(); model.help() }
                GardenButton("返回乐园", primary = false) { audio.tap(); back() }
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        val progress = "${book.completed}/${book.campaign.size}"
                        MapSwitch("主线 $progress", !choice.bonus, Modifier.weight(1f), roomy) { audio.tap(); tab(false) }
                        if (extra.isNotEmpty()) {
                            val title = if (book.kind == OrbitKind.ESTATE) "家人 / 挑战" else "特别挑战"
                            MapSwitch(title, choice.bonus, Modifier.weight(1f), roomy) { audio.tap(); tab(true) }
                        }
                    }
                    key(choice.bonus) {
                        val grid = rememberLazyGridState(initialFirstVisibleItemIndex = indices.indexOf(stage).coerceAtLeast(0))
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val plan = orbitGridPlan(indices.size, maxWidth.value.toInt(), maxHeight.value.toInt(),
                                scale, roomy, choice.bonus)
                            val cellGap = plan.gapDp.dp
                            val offset = indices.indexOf(stage).coerceAtLeast(0)
                            LaunchedEffect(plan.columns, maxHeight) {
                                if (grid.layoutInfo.visibleItemsInfo.none { it.index == offset }) {
                                    grid.scrollToItem(offset)
                                }
                            }
                            LazyVerticalGrid(GridCells.Fixed(plan.columns), state = grid,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(cellGap, Alignment.CenterVertically),
                                horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                items(indices, key = { it }) { id ->
                                    val level = book.stages[id - 1]
                                    val playable = book.canStart(id, developer)
                                    val focus = stage == id
                                    val tint = if (focus) SpaceInk else if (playable) Color.White else OrbitPale
                                    val state = when {
                                        !playable -> "未解锁"
                                        id in book.saves -> "可继续"
                                        id in book.best -> "已通过"
                                        else -> "可挑战"
                                    }
                                    val label = if (choice.bonus) "特别" else "第 ${book.campaign.indexOf(id) + 1} 关"
                                    Column(Modifier.clip(RoundedCornerShape(12.dp))
                                        .background(if (focus) StarGold else if (playable) OrbitPanel else SpaceInk)
                                        .semantics { this.selected = focus }
                                        .clickable(role = Role.Button) { audio.tap(); model.preview(id) }
                                        .heightIn(min = plan.heightDp.dp)
                                        .padding(horizontal = if (roomy) 12.dp else 8.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(
                                            if (roomy) 5.dp else 2.dp, Alignment.CenterVertically)) {
                                        val note = if (playable && !focus) OrbitAqua else tint
                                        OrbitFit("$label · $state", color = note, max = if (roomy) 15 else 11, min = 9)
                                        OrbitFit(level.name, color = tint, max = if (roomy) 20 else 14)
                                        if (plan.showRegion) {
                                            if (choice.bonus) {
                                                Text(level.goal, color = tint, fontSize = 16.sp, lineHeight = 23.sp)
                                            } else {
                                                OrbitFit(level.region, color = note, max = 13)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (side) {
                    val detailWidth = (this@BoxWithConstraints.maxWidth * detailFraction)
                        .coerceIn(162.dp, if (roomy || scale > 1.2f) 490.dp else 350.dp)
                    Column(Modifier.width(detailWidth).fillMaxHeight()
                        .clip(RoundedCornerShape(17.dp)).background(SpaceInk).padding(if (roomy) 18.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (roomy) 12.dp else 6.dp)) {
                        val detailsScroll = key(stage) { rememberScrollState() }
                        Column(Modifier.weight(1f).fillMaxWidth().orbitScroll(detailsScroll),
                            verticalArrangement = Arrangement.spacedBy(if (roomy) 11.dp else 5.dp,
                                if (roomy) Alignment.CenterVertically else Alignment.Top)) {
                            if (!short && scale <= 1.35f) {
                                val size = if (roomy) (this@BoxWithConstraints.maxHeight * .20f).coerceIn(88.dp, 163.dp) else 76.dp
                                book.kind.Emblem(Modifier.size(size).align(Alignment.CenterHorizontally))
                            }
                            StageDetails(book, stage, open, roomy)
                            if (roomy) StageReward(book.kind)
                        }
                        StartStage(model, book, open, audio, roomy)
                    }
                }
            }
            if (!side) {
                val detailsScroll = key(stage) { rememberScrollState() }
                Column(Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * .38f)
                    .orbitScroll(detailsScroll), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StageDetails(book, stage, open)
                }
                StartStage(model, book, open, audio)
            }
        }
    }
}

@Composable
private fun MapSwitch(text: String, chosen: Boolean, modifier: Modifier, roomy: Boolean, click: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(modifier.clip(shape).background(if (chosen) OrbitPanel else OrbitNight)
        .border(1.5.dp, if (chosen) StarGold else OrbitPanel, shape)
        .semantics { selected = chosen }.clickable(role = Role.Tab, onClick = click)
        .heightIn(min = if (roomy) 54.dp else 48.dp).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        OrbitFit(text, color = if (chosen) StarGold else OrbitPale, max = if (roomy) 18 else 14, min = 10)
    }
}

@Composable
private fun StageDetails(book: OrbitBook, stage: Int, open: Boolean, roomy: Boolean = false) {
    val level = book.stages[stage - 1]
    if (book.recovered) Text("一份存档读取失败，已用可读的进度恢复。", color = StarGold, fontSize = 13.sp)
    Text(level.region + if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) " · 开发版" else "",
        color = OrbitAqua, fontSize = if (roomy) 16.sp else 12.sp, lineHeight = if (roomy) 22.sp else 17.sp)
    Text(level.name, color = StarGold, fontWeight = FontWeight.Black,
        fontSize = if (roomy) 25.sp else 16.sp, lineHeight = if (roomy) 32.sp else 22.sp)
    PinyinText(level.goal, color = Color.White, fontSize = if (roomy) 18.sp else 13.sp,
        lineHeight = if (roomy) 26.sp else 20.sp)
    if (!open) {
        val first = book.campaign.firstOrNull { it !in book.best }
        PinyinText(first?.let { "先通过「${book.stages[it - 1].name}」" } ?: "先通过前一关",
            color = StarGold, fontSize = 13.sp)
    }
    if (stage in book.saves) {
        val saved = remember(book, stage) { runCatching { book.resume(stage) }.getOrNull() }
        Text(if (saved == null) "进度读取异常" else saved.game.status +
            if (saved.pending != null) " · 有题待答" else "", color = OrbitAqua, fontSize = 13.sp, lineHeight = 18.sp)
    }
    book.best[stage]?.let { best ->
        Text("已通过 · 最好 ${best.score} ${best.unit}", color = OrbitAqua, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun StageReward(kind: OrbitKind) {
    val text = when (kind) {
        OrbitKind.CHESS -> "答对一题得 3 币。每轮答对一题就能带队出战，想招更多伙伴可以再答。"
        OrbitKind.PET -> "答对一题最多得 3 点能量。看好对手下一招，再选进攻或反击。"
        OrbitKind.TRIBE -> "答题采集木石和令旗。派一队用一面旗，出发前点队员可以撤回。"
        OrbitKind.SIEGE -> "答对一题得 4 点能量，第一队出发才开战。新开的对局中，每答对 3 题，接下来 2 份补给会自动使用。"
        OrbitKind.ESTATE -> "每轮答对一题，领 3 张步牌和 10 元。可以直接走，也能把两张牌相加或相减。"
        OrbitKind.BEACON -> "答对一题得 4 颗晶石。先看路线再建塔，开波后还能升级和集火。"
    }
    PinyinText(text, Modifier.fillMaxWidth().padding(top = 6.dp), color = OrbitAqua,
        fontSize = 16.sp, lineHeight = 23.sp)
}

@Composable
private fun StartStage(model: OrbitController, book: OrbitBook, open: Boolean, audio: AudioDirector,
                       roomy: Boolean = false) {
    GardenButton(when {
        !open -> "未解锁"
        model.stage in book.saves -> "继续游戏"
        model.stage in book.best -> "再玩一次"
        else -> "开始挑战"
    }, Modifier.fillMaxWidth().heightIn(min = if (roomy) 58.dp else 48.dp),
        enabled = open) { audio.tap(); model.play() }
}

@Composable
internal fun OrbitFit(text: String, modifier: Modifier = Modifier, color: Color = Color.White,
                      max: Int = 15, min: Int = 11, weight: FontWeight = FontWeight.Bold) {
    val size = remember(min, max) { TextAutoSize.StepBased(minFontSize = min.sp, maxFontSize = max.sp, stepSize = .5.sp) }
    BasicText(text, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontWeight = weight),
        autoSize = size)
}
