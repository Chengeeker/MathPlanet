package com.game.maths

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle

internal val OrbitNight = Color(0xFF17223F)
internal val OrbitPanel = Color(0xFF304569)
internal val OrbitAqua = Color(0xFF8BF0DB)
internal val OrbitPale = Color(0xFFCCD7EC)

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
internal fun OrbitMap(book: OrbitBook, model: OrbitController, settings: GameSettings, audio: AudioDirector,
                      onSettings: () -> Unit, back: () -> Unit) {
    val look = book.kind.look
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
    BoxWithConstraints(Modifier.fillMaxSize().background(look.base)
        .padding(horizontal = 10.dp, vertical = 5.dp)) {
        val short = maxHeight < 410.dp
        val roomy = orbitRoomy(maxWidth.value.toInt(), maxHeight.value.toInt())
        val minSideWidth = orbitSidePanelMinWidth(maxWidth.value.toInt(), maxHeight.value.toInt())
        val side = minSideWidth > 0
        val compactButtons = maxWidth / scale < 485.dp
        val showEmblem = side && !compactButtons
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
                OrbitFit(book.kind.title, Modifier.weight(1f).semantics { heading() }, look.accent,
                    max = if (roomy) 26 else if (side) 18 else 16, min = 10)
                BoardButton(if (compactButtons) "玩法" else "怎么玩", primary = false) { audio.tap(); model.help() }
                BoardButton(if (compactButtons) "题目" else "调整题目", primary = false) { audio.tap(); onSettings() }
                BoardButton(if (compactButtons) "返回" else "返回大厅", primary = false) { audio.tap(); back() }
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
                                    val tint = if (focus) SpaceInk else if (playable) Color.White else look.quiet
                                    val state = when {
                                        !playable -> "未解锁"
                                        id in book.saves -> "可继续"
                                        id in book.best -> "已通过"
                                        else -> "可挑战"
                                    }
                                    val label = if (choice.bonus) "特别" else "第 ${book.campaign.indexOf(id) + 1} 关"
                                    Column(Modifier.stageTile(look, focus, playable)
                                        .semantics { this.selected = focus }
                                        .clickable(role = Role.Button) { audio.tap(); model.preview(id) }
                                        .heightIn(min = plan.heightDp.dp)
                                        .padding(horizontal = if (roomy) 12.dp else 8.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(
                                            if (roomy) 5.dp else 2.dp, Alignment.CenterVertically)) {
                                        val note = if (playable && !focus) look.detail else tint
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
                        .coerceIn(minSideWidth.dp, if (roomy || scale > 1.2f) 490.dp else 350.dp)
                    val available = this@BoxWithConstraints.maxHeight
                    val cover = when {
                        scale > 1.35f || short && (available < 332.dp || detailWidth < 225.dp) -> null
                        roomy -> (available * .27f).coerceAtMost(238.dp)
                        short -> 76.dp
                        else -> 99.dp
                    }
                    StagePanel(
                        book, stage, settings, open, model, audio,
                        Modifier.width(detailWidth).fillMaxHeight().clip(look.cut)
                            .background(look.shadow).padding(
                                horizontal = if (roomy) 18.dp else 10.dp,
                                vertical = if (roomy) 18.dp else if (short) 6.dp else 10.dp
                            ),
                        gap = if (roomy) 12.dp else 6.dp, roomy = roomy, cover = cover
                    )
                }
            }
            if (!side) {
                val available = this@BoxWithConstraints.maxHeight
                // Allow the header, tabs, play action and one whole 54 dp tile.
                val remaining = available - 48.dp * 3 - gap * 4 - 54.dp
                StagePanel(book, stage, settings, open, model, audio, Modifier.fillMaxWidth(),
                    gap, maxDetailHeight = minOf(available * .38f, remaining.coerceAtLeast(42.dp)))
            }
        }
    }
}

@Composable
private fun MapSwitch(text: String, chosen: Boolean, modifier: Modifier, roomy: Boolean, click: () -> Unit) {
    val look = boardLook
    Box(modifier.clip(look.cut).background(if (chosen) look.panel else look.shadow)
        .border(1.5.dp, if (chosen) look.accent else look.panel, look.cut)
        .semantics { selected = chosen }.clickable(role = Role.Tab, onClick = click)
        .heightIn(min = if (roomy) 54.dp else 48.dp).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        OrbitFit(text, color = if (chosen) look.accent else look.quiet, max = if (roomy) 18 else 14, min = 10)
    }
}

@Composable
private fun StageDetails(book: OrbitBook, stage: Int, settings: GameSettings, open: Boolean, roomy: Boolean = false) {
    val level = book.stages[stage - 1]
    val saved = remember(book, stage) {
        if (stage in book.saves) runCatching { book.resume(stage) }.getOrNull() else null
    }
    val pending = saved?.pendingLabel(settings)
    if (book.recovered) Text("一份存档读取失败，已用可读的进度恢复。", color = boardLook.accent, fontSize = 13.sp)
    val header = listOfNotNull(level.region, pending, "开发版".takeIf { BuildConfig.UNLOCK_DEFENSE_CAMPAIGN })
    OrbitFit(header.joinToString(" · "), color = boardLook.detail, max = if (roomy) 16 else 12,
        min = 9, weight = FontWeight.Normal)
    Text(level.name, color = boardLook.accent, fontWeight = FontWeight.Black,
        fontSize = if (roomy) 25.sp else 16.sp, lineHeight = if (roomy) 32.sp else 22.sp)
    PinyinText(level.goal, color = Color.White, fontSize = if (roomy) 18.sp else 13.sp,
        lineHeight = if (roomy) 26.sp else 20.sp, style = OrbitHintStyle)
    if (!open) {
        val first = book.campaign.firstOrNull { it !in book.best }
        PinyinText(first?.let { "先通过「${book.stages[it - 1].name}」" } ?: "先通过前一关",
            color = boardLook.accent, fontSize = 13.sp, style = OrbitHintStyle)
    }
    if (stage in book.saves) {
        OrbitFit(saved?.game?.status ?: "进度读取异常", color = boardLook.detail,
            max = 13, min = 9, weight = FontWeight.Normal)
    }
    book.best[stage]?.let { best ->
        OrbitFit("已通过 · 最好 ${best.score} ${best.unit}", color = boardLook.detail,
            max = 13, min = 9, weight = FontWeight.Normal)
    }
}

@Composable
private fun StageReward(kind: OrbitKind) {
    val text = when (kind) {
        OrbitKind.CHESS -> "答对一题得 3 金币。每轮至少答对一题，再买动物上阵。想攒钱升星可以多答。"
        OrbitKind.PET -> "答对一题最多得 3 点能量。看好对手下一招，再选进攻或反击。"
        OrbitKind.TRIBE -> "答题采集木石和令旗。派一队用一面旗，出发前点队员可以撤回。"
        OrbitKind.SIEGE -> "答对一题得 4 点圣水，第一次出兵才开战。新开的对局里，每答对 3 题，接下来 2 份补给会自动使用。"
        OrbitKind.ESTATE -> "每轮答对一题，领 3 张步数卡和 10 元。可以直接走，也能把两张卡相加或相减。"
        OrbitKind.BEACON -> "答对一题得 4 颗晶石。先看路线再建塔，小怪出发后还能升级和集火。"
    }
    PinyinText(text, Modifier.fillMaxWidth().padding(top = 6.dp), color = boardLook.detail,
        fontSize = 16.sp, lineHeight = 23.sp)
}

@Composable
private fun StagePanel(
    book: OrbitBook, stage: Int, settings: GameSettings, open: Boolean, model: OrbitController,
    audio: AudioDirector, modifier: Modifier, gap: Dp, roomy: Boolean = false,
    cover: Dp? = null, maxDetailHeight: Dp? = null
) {
    // Switching away from a saved level removes a line of detail. Replacing the button
    // separately in the same frame could insert it at the inner column's child index.
    // Keep a stable host and reset scrolling and in-flight presses together, never the grid.
    Box(modifier) {
        key(stage) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                val detail = if (maxDetailHeight == null) Modifier.weight(1f)
                    else Modifier.heightIn(max = maxDetailHeight)
                Column(detail.fillMaxWidth().orbitScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(
                        when {
                            roomy -> 11.dp
                            maxDetailHeight == null -> 5.dp
                            else -> 4.dp
                        },
                        if (roomy) Alignment.CenterVertically else Alignment.Top)) {
                    if (cover != null) {
                        val look = book.kind.look
                        AdventureScene(book.kind, Modifier.size(cover * 1.5f, cover)
                            .align(Alignment.CenterHorizontally).clip(look.cut)
                            .border(2.dp, look.accent.copy(.7f), look.cut))
                    }
                    StageDetails(book, stage, settings, open, roomy)
                    if (roomy) StageReward(book.kind)
                }
                BoardButton(when {
                    !open -> "未解锁"
                    stage in book.saves -> "继续游戏"
                    stage in book.best -> "再玩一次"
                    else -> "开始挑战"
                }, Modifier.fillMaxWidth().heightIn(min = if (roomy) 58.dp else 48.dp),
                    enabled = open) { audio.tap(); model.play(stage) }
            }
        }
    }
}

// Balance short instructions across lines so a final character or unit is not stranded.
internal val OrbitHintStyle = TextStyle(lineBreak = LineBreak.Heading)

@Composable
internal fun OrbitFit(text: String, modifier: Modifier = Modifier, color: Color = Color.White,
                      max: Int = 15, min: Int = 11, weight: FontWeight = FontWeight.Bold) {
    val size = remember(min, max) { TextAutoSize.StepBased(minFontSize = min.sp, maxFontSize = max.sp, stepSize = .5.sp) }
    BasicText(text, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontWeight = weight),
        autoSize = size)
}
