package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal object SiegeWorld : OrbitWorld {
    override val stages = SiegeRoutes.all.map { it.mapEntry }
    override val instructions = listOf(
        "左边蓝塔是我方，右边红塔是对手。先攻破对方灯塔就赢。时间到比较剩余生命，相同算平局。",
        "答对一题得 4 能量，可攒 12 点。每次用一份补给，开战后会慢慢补满 3 份。答题时战斗暂停。",
        "选下方队员，再点左边亮格才花能量。第一名队员落地就开战。第 3 关起可以在开战前换牌。",
        "两路共用一座灯塔，塔一次只能打一个对手。看清来敌路线，近战放前面，射手和治疗放后面。",
        "选法术再点目标附近的亮格。法术不能直接伤塔，点空不会消耗能量。再点已选牌可取消。",
        "战斗中可打开图鉴看能力和场地规则，合上再继续。卡牌上标出的秒数是再次使用要等的时间。"
    )
    override fun start(stage: Int, seed: Long, profile: String) = SiegeGame(stage, seed, profile)
    override fun load(stage: Int, input: BattleReader) = SiegeGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        SiegeBoard(game as SiegeGame, controls)
    }
}

private val siegeCream = Color(0xFFFFF4D9)
private val siegeFoe = Color(0xFFFFB39B)
private val siegeTile = RoundedCornerShape(12.dp)

@Composable
private fun SiegeBoard(game: SiegeGame, controls: OrbitControls) {
    val order = game.next
    val wait = siegeSeconds(order.at - game.battle.ticks)
    val forecast = when {
        order.at >= game.route.seconds * 20 -> "最后一波 · 不再增援"
        !game.started -> "首队 · ${siegeRoad(order.lane)}${order.card.title}"
        else -> "${siegeRoad(order.lane)} · ${wait}秒后${order.card.title}"
    }
    val imminent = game.started && wait <= 3
    val info = game.hint
    val supply = game.supply
    val home = game.battle.home
    val rival = game.battle.rival
    val supplyColor = if (game.charges == 0) StarGold else OrbitAqua
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = maxWidth < 470.dp
        val font = with(LocalDensity.current) { 18.sp.toDp() }
        val header = maxOf(22.dp, font * 1.20f)
        val footer = maxOf(22.dp, font * 1.20f)
        val deck = maxOf((maxHeight * .22f).coerceIn(54.dp, 88.dp), font * 2.1f + 14.dp)
        val field = maxOf(100.dp, maxHeight - header - footer -
            (if (stacked) deck * 2 + 6.dp else deck) - 8.dp)
        val total = field + header + footer + (if (stacked) deck * 2 + 6.dp else deck) + 8.dp
        val scroll = if (total > maxHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(Modifier.fillMaxSize().then(scroll).padding(horizontal = 5.dp, vertical = 1.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth().height(header), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SiegeHp(home, game.route.integrity, false, Modifier.weight(1f))
                Box(Modifier.weight(1.4f), contentAlignment = Alignment.Center) {
                    OrbitFit(forecast, color = if (imminent) siegeFoe else StarGold, max = 14)
                }
                SiegeHp(rival, game.route.integrity, true, Modifier.weight(1f))
            }
            SiegeRoad(game, controls, Modifier.height(field).fillMaxWidth())
            Row(Modifier.fillMaxWidth().height(footer), verticalAlignment = Alignment.CenterVertically) {
                val minLabel = if (LocalDensity.current.fontScale > 1.5f) 10 else 11
                OrbitFit(info, Modifier.weight(2f), Color.White, max = 14, min = minLabel)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    OrbitFit(supply, color = supplyColor, max = 13, min = minLabel)
                }
            }
            SiegeHand(game, controls, deck, stacked)
        }
    }
    if (game.album && !controls.paused) SiegeAlbum(game, controls)
}

@Composable
private fun SiegeHp(current: Int, total: Int, foe: Boolean, modifier: Modifier) {
    val team = if (foe) siegeFoe else OrbitAqua
    val name = if (foe) "对方" else "我方"
    Column(modifier, horizontalAlignment = if (foe) Alignment.End else Alignment.Start) {
        // Reserve the meter before sizing the text, even with 200% system type.
        OrbitFit("$name $current/$total", Modifier.weight(1f, fill = false), color = team, max = 14)
        Box(Modifier.fillMaxWidth().height(4.dp).clip(siegeTile).background(OrbitPanel)) {
            Box(Modifier.fillMaxWidth(current.toFloat() / total).fillMaxHeight().background(team))
        }
    }
}

@Composable
private fun SiegeHand(game: SiegeGame, controls: OrbitControls, height: Dp, stacked: Boolean) {
    val slots = (0..5).chunked(if (stacked) 3 else 6)
    slots.forEach { row ->
        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            row.forEach { i ->
                if (i == 5) {
                    GardenButton(if (game.started || game.available.size == 5) "图鉴" else "配卡", Modifier.widthIn(min = 62.dp),
                        primary = false) { controls.change { game.openAlbum() } }
                } else {
                    val card = game.deck[i]
                    val remaining = siegeSeconds(game.cooling(card))
                    val selected = game.pick == i
                    val ok = game.energy >= card.energy && remaining == 0 && (!card.spell || game.started)
                    SiegeHandCard(card, remaining, selected, ok, Modifier.weight(1f).fillMaxHeight()) {
                        controls.change { game.select(i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiegeHandCard(
    card: SiegeCard, remaining: Int, active: Boolean, ready: Boolean,
    modifier: Modifier, action: () -> Unit
) {
    val bg = when { active -> StarGold; ready -> OrbitPanel; else -> SpaceInk }
    val fg = if (active) SpaceInk else if (ready) Color.White else OrbitPale
    val accent = if (active) SpaceInk else if (remaining > 0) siegeFoe else StarGold
    val rim = when { active -> siegeCream; ready -> OrbitAqua; else -> OrbitPale.copy(.33f) }
    BoxWithConstraints(modifier.clip(siegeTile).background(bg).border(if (active) 2.dp else 1.dp, rim, siegeTile)
        .semantics { selected = active }
        .clickable(role = Role.Button, onClickLabel = if (active) "取消选择" else "选这张牌", onClick = action)
        .padding(horizontal = 4.dp, vertical = 2.dp)) {
        val time = if (remaining > 0) "${remaining}秒" else "${card.energy}点"
        val name = if (active) "✓ ${card.title}" else card.title
        val portrait: @Composable (Modifier) -> Unit = { m ->
            Canvas(m) { drawSiegeCard(card, center, size.minDimension) }
        }
        val minimum = with(LocalDensity.current) { 11.sp.toDp() }
        val tagFits = maxHeight >= maxOf(66.dp, minimum * 4.6f)
        val timeWidth = maxWidth * .55f
        // Reserve enough width for the check mark AND the full selected name.
        // The compact layout puts the illustration and cost over the title.
        if (maxWidth >= maxOf(92.dp, minimum * 7.2f)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                portrait(Modifier.fillMaxWidth(.42f).fillMaxHeight())
                Column(Modifier.weight(1f)) {
                    OrbitFit(name, color = fg, max = 14)
                    OrbitFit(time, color = accent, max = 14)
                    if (tagFits) OrbitFit(card.tag, color = fg, max = 12)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    portrait(Modifier.weight(1f).fillMaxHeight())
                    OrbitFit(time, Modifier.widthIn(max = timeWidth), accent, max = 13)
                }
                OrbitFit(name, color = fg, max = 13)
            }
        }
    }
}

@Composable
private fun SiegeAlbum(game: SiegeGame, controls: OrbitControls) {
    var slot by rememberSaveable(game.stage) { mutableIntStateOf(game.pick.coerceAtLeast(0)) }
    var candidate by rememberSaveable(game.stage) { mutableStateOf(game.deck[slot]) }
    var receipt by remember { mutableStateOf("") }
    val wideHeight = (LocalConfiguration.current.screenHeightDp.dp - 22.dp).coerceAtLeast(180.dp)
    val opened = game.available
    fun close() { controls.change { game.cancel() } }
    fun review(item: SiegeCard) {
        candidate = item
        receipt = ""
        controls.audio.tap()
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.widthIn(max = 860.dp).fillMaxWidth(.96f).heightIn(max = wideHeight)
            .clip(RoundedCornerShape(20.dp)).background(siegeCream)
            .border(3.dp, StarGold, RoundedCornerShape(20.dp)).padding(horizontal = 13.dp, vertical = 8.dp)) {
            val dual = maxWidth >= 486.dp
            val minimum = with(LocalDensity.current) { 11.sp.toDp() }
            val columns = if (dual) {
                if (maxWidth >= minimum * 38f) 2 else 1
            } else if (maxWidth >= minimum * 24f) 3 else 2
            val gameDeck = game.deck
            val suggested = game.route.suggested
            val pause = game.started
            val edit = !pause && opened.size > gameDeck.size
            val available = candidate in opened
            val proposed = gameDeck.toMutableList().apply { this[slot] = candidate }
            val reason = game.deckError(proposed)
            val activeIndex = gameDeck.indexOf(candidate)
            val selectedCard = candidate

            val catalog: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(when {
                        pause -> "战斗已暂停 · 点卡看能力"
                        edit -> "先选卡位，再选替换牌"
                        else -> "点卡看能力 · 第 3 关开放配卡"
                    },
                        color = SpaceInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp)
                    val groups = listOf(gameDeck, opened.filterNot { it in gameDeck },
                        SiegeCard.entries.filter { it !in opened })
                    for (group in groups) if (group.isNotEmpty()) {
                        for (pair in group.chunked(columns)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                for (card in pair) {
                                    val chosen = card == selectedCard
                                    val known = game.discovered(card)
                                    val equipped = card in gameDeck
                                    val title = when {
                                        equipped -> "在用 ${card.energy}点"
                                        card.boss -> if (known) "已遇见" else "首领"
                                        card !in opened -> "第${card.unlock}关"
                                        else -> "${card.energy}点 · ${if (known) "用过" else "未用"}"
                                    }
                                    Row(Modifier.weight(1f).heightIn(min = 51.dp).clip(siegeTile)
                                        .background(if (chosen) StarGold else if (equipped) Color(0xFFCAE7E4) else Color.White)
                                        .semantics { selected = chosen }
                                        .clickable(role = Role.Button) { review(card) }.padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Canvas(Modifier.fillMaxWidth(.35f).height(40.dp)) {
                                            drawSiegeCard(card, center, size.minDimension, card.boss)
                                        }
                                        Column(Modifier.weight(1f)) {
                                            OrbitFit(card.title, color = SpaceInk, max = 14)
                                            OrbitFit(title, color = OrbitPanel, max = 12)
                                        }
                                    }
                                }
                                repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            val details: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(58.dp)) {
                            drawSiegeCard(selectedCard, center, size.minDimension, selectedCard.boss)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("${selectedCard.title} · ${selectedCard.summary}", color = SpaceInk, fontSize = 16.sp,
                                fontWeight = FontWeight.Black, lineHeight = 21.sp)
                            val metrics = if (selectedCard.spell) "消耗 ${selectedCard.energy} 能量"
                            else "生命 ${selectedCard.hp} · 攻击 ${selectedCard.power}"
                            Text(metrics, color = OrbitPanel, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                    Text(selectedCard.detail, color = SpaceInk, fontSize = 14.sp, lineHeight = 20.sp)
                    if (edit) {
                        Text("要替换的卡位 · ${gameDeck[slot].title}", fontSize = 14.sp, lineHeight = 18.sp,
                            color = SpaceInk, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            gameDeck.forEachIndexed { index, card ->
                                val current = slot == index
                                Canvas(Modifier.weight(1f).height(48.dp).clip(siegeTile)
                                    .background(if (current) StarGold else Color.White)
                                    .semantics {
                                        selected = current
                                        contentDescription = "卡位 ${index + 1}，${card.title}"
                                    }.clickable(role = Role.Button) {
                                        controls.audio.tap()
                                        slot = index
                                        receipt = ""
                                    }) { drawSiegeCard(card, center, size.minDimension) }
                            }
                        }
                        val actionText = when {
                            selectedCard.boss -> "首领无法上阵"
                            !available -> "第 ${selectedCard.unlock} 关开放"
                            activeIndex >= 0 -> "已在卡组"
                            reason != null -> reason
                            else -> "换入${selectedCard.title}"
                        }
                        GardenButton(actionText, Modifier.fillMaxWidth(), enabled = available && activeIndex < 0 && reason == null) {
                            controls.change {
                                if (game.applyDeck(proposed)) receipt = "${selectedCard.title}已放入卡组"
                            }
                        }
                        if (receipt.isNotBlank()) Text(receipt, color = SpaceInk, fontSize = 14.sp,
                            lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GardenButton("推荐阵容", Modifier.weight(1f), primary = false,
                                enabled = gameDeck != suggested) {
                                controls.change { if (game.applyDeck(suggested)) receipt = "已换回本关推荐阵容" }
                            }
                            GardenButton(if (game.usingFavourite) "已收藏" else "收藏卡组",
                                Modifier.weight(1f), primary = false, enabled = !game.usingFavourite) {
                                controls.change { game.rememberDeck(); receipt = "已收藏，可在开放这些牌的关卡使用" }
                            }
                        }
                        if (game.favouriteReady && !game.usingFavourite) {
                            GardenButton("使用收藏卡组", Modifier.fillMaxWidth(), primary = false) {
                                controls.change { if (game.useFavourite()) receipt = "已使用收藏卡组" }
                            }
                        }
                    }
                    Text("${game.route.field.title} · ${game.route.field.tip}\n${game.route.tip}",
                        color = OrbitPanel, lineHeight = 20.sp, fontSize = 14.sp)
                }
            }

            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OrbitFit(if (!edit) "对决图鉴 · ${game.collectionSize}/${SiegeCard.entries.size}"
                        else "调整卡组 · ${opened.size} 张已开放", Modifier.weight(1f).semantics { heading() },
                        SpaceInk, 19)
                    GardenButton(if (pause) "继续战斗" else "返回战场", onClick = ::close)
                }
                Spacer(Modifier.height(5.dp))
                if (dual) {
                    Row(Modifier.weight(1f, fill = false).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        catalog(Modifier.weight(1f).orbitScroll(rememberScrollState(), light = true))
                        details(Modifier.weight(1.18f).orbitScroll(rememberScrollState(), light = true))
                    }
                } else {
                    Column(Modifier.weight(1f, fill = false).fillMaxWidth().orbitScroll(rememberScrollState(), light = true),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        details(Modifier.fillMaxWidth())
                        catalog(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
