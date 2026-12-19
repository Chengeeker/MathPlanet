package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

internal data class AdventureChoice(val kind: OrbitKind?, val title: String, val howToPlay: String)

internal val adventureChoices = listOf(
    AdventureChoice(null, "花园保卫战", "答题收阳光，在草坪上种向日葵和射手，把怪物挡在房子外面。")
) + OrbitKind.entries.map { AdventureChoice(it, it.title, it.howToPlay) }

internal fun adventureColumns(widthDp: Float, fontScale: Float) =
    if (widthDp >= 700f && widthDp / fontScale >= 630f) 2 else 1

// Extra room on portrait tablets goes to the game scene, never to a fixed row count.
internal fun adventureSceneWidth(width: Float, height: Float, cell: Float, columns: Int): Float =
    if (columns == 2 && height >= 940 && height > width) {
        minOf(cell * .43f, height * .135f, 207f)
    } else 0f

internal fun GameSettings.arithmeticSummary(): String {
    val signs = Operation.entries.filter { it in operations }.joinToString(" ") { it.symbol }
    return "$signs · 每题 ${terms} 个数 · ${answerMode.label}"
}

@Composable
internal fun AdventureHub(
    settings: GameSettings, portraitState: LazyListState, landscapeState: LazyListState,
    onBack: () -> Unit, onSolo: (SoloGame) -> Unit,
    onClassic: () -> Unit, onDuel: () -> Unit,
    onPractice: () -> Unit, onSettings: () -> Unit, onParents: () -> Unit,
    onGame: (OrbitKind?) -> Unit,
    model: OrbitController = viewModel<OrbitViewModel>().controller
) {
    val context = LocalContext.current
    val unlocked = remember(context) { DefenseCampaignProgress.unlockedThrough(context) }
    AdventureMenu { maxWidth, maxHeight ->
        val scale = LocalDensity.current.fontScale
        val width = minOf(maxWidth, 1160.dp)
        val columns = adventureColumns(width.value, scale)
        val pad = if (width < 600.dp) 14.dp else 22.dp
        val gap = if (width < 600.dp) 10.dp else 14.dp
        val cellWidth = (width - pad * 2 - gap * (columns - 1)) / columns
        val portraitScene = adventureSceneWidth(maxWidth.value, maxHeight.value, cellWidth.value, columns)
        val space = (width - pad * 2) / scale
        val rows = remember(columns) { adventureChoices.chunked(columns) }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = if (maxWidth > maxHeight) landscapeState else portraitState,
                modifier = Modifier.width(width).fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = pad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                item("header") {
                    AdventureHeader(space.value, onBack, onParents)
                }
                item("scope") {
                    Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .72f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            PinyinText("学习范围  ${settings.minNumber}～${settings.maxNumber}", color = AdventureInk,
                                fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            PinyinText(settings.arithmeticSummary(), color = DetailInk,
                                fontSize = 13.sp, lineHeight = 19.sp)
                            if (settings.gardenExtraChallenge) {
                                PinyinText("花园大阳光已启用进阶题", color = ProgressInk, fontSize = 13.sp)
                            }
                        }
                        SmallPill(if (space < 300.dp) "调整" else "调整题目", onSettings)
                    }
                }
                item("practice") {
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        val twoRows = space < 620.dp
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(gap)) {
                            PracticeButton("算数探险", "每局 ${settings.roundLength} 题", onClassic)
                            PracticeButton("综合数学练习", "看图 · 找规律", onPractice)
                            if (!twoRows) ShopAndDuel(settings.roundLength, onSolo, onDuel)
                        }
                        if (twoRows) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(gap)) {
                            ShopAndDuel(settings.roundLength, onSolo, onDuel)
                        }
                    }
                }
                item("games") {
                    PinyinText("闯关游戏", modifier = Modifier.semantics { heading() }, color = AdventureInk,
                        fontSize = if (width < 600.dp) 18.sp else 22.sp, fontWeight = FontWeight.Black)
                }
                items(rows, key = { it.first().kind?.name ?: "garden" }) { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                        row.forEach { game ->
                            val progress = if (game.kind == null) {
                                if (unlocked <= 1 || BuildConfig.UNLOCK_DEFENSE_CAMPAIGN)
                                    "${DefenseCampaign.levels.size} 关冒险" else "已解锁第 $unlocked 关"
                            } else adventureProgress(model.loaded, model.books[game.kind])
                            AdventureCardButton(game, progress, cellWidth.value, scale, portraitScene) { onGame(game.kind) }
                        }
                    }
                }
            }
        }
    }
}

internal fun adventureProgress(loaded: Boolean, book: OrbitBook?): String = when {
    !loaded -> "读取进度中…"
    book == null -> "检查存档"
    book.saves.isNotEmpty() -> {
        val index = book.campaign.indexOf(book.focus)
        if (index < 0) "继续特别关" else "继续第 ${index + 1} 关"
    }
    book.completed == 0 -> "${book.campaign.size} 关冒险"
    else -> "已通过 ${book.completed} / ${book.campaign.size} 关"
}

private val DetailInk = Color(0xFF435E7F)
private val ProgressInk = Color(0xFF914818)

@Composable
private fun AdventureHeader(space: Float, onBack: () -> Unit, onParents: () -> Unit) {
    val stack = space < 345f || (LocalPinyinEnabled.current && space < 410f)
    val title: @Composable (Modifier) -> Unit = { modifier ->
        PinyinText("选择数学冒险", modifier.semantics { heading() }, color = AdventureInk,
            fontSize = if (space < 550f) 20.sp else 24.sp, fontWeight = FontWeight.Black,
            textAlign = if (stack) TextAlign.Start else TextAlign.Center)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            SmallPill("← 首页", onBack)
            if (!stack) title(Modifier.weight(1f))
            SmallPill(if (space < 430f) "家长中心" else "家长数据中心", onParents)
        }
        if (stack) title(Modifier.fillMaxWidth())
    }
}

@Composable
private fun RowScope.ShopAndDuel(rounds: Int, onSolo: (SoloGame) -> Unit, onDuel: () -> Unit) {
    PracticeButton("小小商店", "付钱找零 · $rounds 题") { onSolo(SoloGame.SHOP) }
    PracticeButton("计算对决", "双人或人机比赛", onDuel)
}

@Composable
private fun RowScope.PracticeButton(title: String, line: String, onClick: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(17.dp))
        .background(AdventureCard).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        PinyinText(title, color = AdventureInk, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 21.sp)
        PinyinText(line, color = DetailInk, textAlign = TextAlign.Center,
            fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun AdventureCardButton(
    game: AdventureChoice, progress: String, width: Float, scale: Float, portraitScene: Float, onClick: () -> Unit
) {
    val portraitTablet = portraitScene > 0
    val large = width >= 450f || portraitTablet
    val stacked = portraitTablet || width / scale < 308f || (LocalPinyinEnabled.current && width / scale < 380f)
    val sceneWidth = when {
        portraitTablet -> portraitScene.dp
        stacked -> 92.dp
        large -> 148.dp
        width >= 360f -> 116.dp
        else -> 102.dp
    }
    val explanation: @Composable () -> Unit = {
        PinyinText(game.howToPlay, color = DetailInk, fontSize = if (large) 16.sp else 14.sp,
            lineHeight = if (large) 24.sp else 21.sp)
    }
    Column(Modifier.width(width.dp).fillMaxHeight().clip(RoundedCornerShape(21.dp))
        .background(AdventureCard).clickable(role = Role.Button, onClick = onClick)
        .padding(if (large) 16.dp else 12.dp), verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (portraitTablet) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AdventureScene(game.kind, Modifier.size(sceneWidth, sceneWidth * .7f).clip(RoundedCornerShape(13.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (portraitTablet) 10.dp else 4.dp)) {
                PinyinText(game.title, color = AdventureInk, fontSize = if (large) 20.sp else 17.sp,
                    lineHeight = if (large) 28.sp else 24.sp, fontWeight = FontWeight.Black)
                if (!stacked) explanation()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PinyinText(progress, Modifier.weight(1f), color = ProgressInk, fontSize = if (large) 15.sp else 13.sp,
                        fontWeight = FontWeight.Bold)
                    Text("→", color = ProgressInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
        if (stacked) {
            Spacer(Modifier.height(if (portraitTablet) 12.dp else 8.dp))
            explanation()
        }
    }
}
