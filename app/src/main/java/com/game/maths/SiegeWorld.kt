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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

internal object SiegeWorld : OrbitWorld {
    override val stages = SiegeRoutes.all.map { it.mapEntry }
    override val instructions = listOf(
        "第一关，点右上角「答题」。答对后点下方的「盾牌兵」，再点上路左边的亮格。第一次出兵就开战。",
        "守住左边的蓝塔，攻破右边的红塔就赢。时间到，防御塔剩余生命多的一方获胜。两塔生命相同算平局。",
        "答对一题用 1 份补给，换 4 点圣水。开战前最多答 3 题，圣水最多攒 12 点。战斗中答题，时间会暂停。",
        "每答对 3 题，战斗中会自动用接下来的 2 份补给，每份换 4 点圣水。用完这两次再答题。显示「手动补给」的旧局需要每次都答题。",
        "补给最多 3 份，开战后自动恢复。圣水超过 8 点时，先出兵或用法术，给下一次补充留出 4 点空位。",
        "先看上方的来敌提示。双方各有一座防御塔，两路共用。塔一次只能打一个敌人。把盾牌兵放在前面，弓箭手放在后面。",
        "紫色标签写着要花几点圣水，秒数是还要等多久。再点已选的卡牌可以取消。法术要点目标附近的亮格，不能直接打塔，点空不花圣水。",
        "第 3 关起，开战前点「配卡」可以换牌。战斗中点「图鉴」可以暂停，看卡牌能力和场地规则。"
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
private val siegeAlly = Color(0xFF9BE1FF)
private val bluePennant = Color(0xFF2B5395)
private val redPennant = Color(0xFF863752)
private val shieldEdge = Color(0xFF182344)

private val minimumRoad = 100.dp // Two 50 dp lanes.

// Reserve the two lanes before stretching the hand. Scroll only when both
// rows can no longer keep their 48 dp hit targets together with the field.
internal fun siegeStackedRowHeight(roadAndHand: Dp, preferred: Dp): Dp =
    minOf(preferred, ((roadAndHand - minimumRoad) / 2).value.toInt().coerceAtLeast(48).dp)

@Composable
private fun SiegeBoard(game: SiegeGame, controls: OrbitControls) {
    val order = game.next
    val wait = siegeSeconds(order.at - game.battle.ticks)
    val forecast = when {
        game.result == OrbitResult.WON -> "攻城胜利"
        game.result == OrbitResult.LOST -> "防守失利"
        game.result == OrbitResult.DRAW -> "双方平局"
        order.at >= game.route.seconds * 20 -> "最后一波 · 不再增援"
        !game.started -> "来敌 · ${siegeRoad(order.lane)}${order.card.title}"
        else -> "${siegeRoad(order.lane)}来敌 · ${wait}秒后${order.card.title}"
    }
    val imminent = game.running && order.at < game.route.seconds * 20 && wait <= 3
    val info = game.hint
    val supply = game.supply
    val home = game.battle.home
    val rival = game.battle.rival
    val supplyColor = when {
        game.automaticReceipt -> Color(0xFFB1F695)
        game.charges == 0 -> StarGold
        else -> OrbitAqua
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = maxWidth < 470.dp
        val font = with(LocalDensity.current) { 18.sp.toDp() }
        val tablet = maxWidth >= 840.dp && maxHeight >= 410.dp
        val header = maxOf(if (tablet) 36.dp else 22.dp, font * 1.20f)
        val footer = maxOf(if (tablet) 34.dp else 22.dp, font * 1.20f)
        val preferredDeck = if (tablet) (maxHeight * .18f).coerceIn(94.dp, 135.dp)
            else maxOf((maxHeight * .22f).coerceIn(54.dp, 88.dp), font * 2.1f + 14.dp)
        val brief = if (tablet && maxHeight >= 490.dp) maxOf(64.dp, font * 2.35f) else 0.dp
        val fixed = header + footer + (if (brief > 0.dp) brief + 2.dp else 0.dp) +
            (if (stacked) 10.dp else 8.dp)
        val deck = if (stacked) siegeStackedRowHeight(maxHeight - fixed, preferredDeck) else preferredDeck
        val reserve = fixed + (if (stacked) deck * 2 else deck)
        val field = maxOf(minimumRoad, maxHeight - reserve)
        val scroll = if (maxHeight < reserve + minimumRoad) Modifier.verticalScroll(rememberScrollState()) else Modifier
        val type = if (tablet) 19 else 14
        Column(Modifier.fillMaxSize().then(scroll).padding(horizontal = 5.dp, vertical = 1.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth().height(header), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SiegeHp(home, game.battle, controls, false, Modifier.weight(1f), type)
                Box(Modifier.weight(1.4f), contentAlignment = Alignment.Center) {
                    OrbitFit(forecast, color = if (imminent) siegeFoe else StarGold,
                        max = type, min = if (stacked) 10 else 11)
                }
                SiegeHp(rival, game.battle, controls, true, Modifier.weight(1f), type)
            }
            SiegeRoad(game, controls, Modifier.height(field).fillMaxWidth())
            if (brief > 0.dp) SiegeBrief(game, game.active, game.battle.ticks, Modifier.fillMaxWidth().height(brief))
            Row(Modifier.fillMaxWidth().height(footer), verticalAlignment = Alignment.CenterVertically) {
                val minLabel = if (LocalDensity.current.fontScale > 1.5f || stacked) 10 else 11
                OrbitFit(info, Modifier.weight(1.62f), Color.White, max = type, min = if (stacked) 9 else minLabel)
                if (stacked) Spacer(Modifier.width(4.dp))
                // Both the recharge time and the automatic-supply count can appear at once.
                Box(Modifier.weight(if (stacked) 1.2f else 1f), contentAlignment = Alignment.CenterEnd) {
                    OrbitFit(supply, color = supplyColor, max = type - 1, min = minLabel)
                }
            }
            SiegeHand(game, controls, deck, stacked, tablet)
        }
    }
    if (game.album && !controls.paused) SiegeAlbum(game, controls)
}

@Composable
private fun SiegeHp(
    current: Int, battle: SiegeBattle, controls: OrbitControls, foe: Boolean, modifier: Modifier, type: Int
) {
    val total = battle.route.integrity
    val gateX = if (foe) SiegeBattle.LENGTH else 0
    val tick = battle.ticks
    val hits = battle.sparks.filter { it.x == gateX && it.wallLoss > 0 && tick - it.at < 7 }
    val finished = battle.result != OrbitResult.PLAYING
    val team = if (foe) siegeFoe else siegeAlly
    val name = if (foe) "对方" else "我方"
    Column(modifier, horizontalAlignment = if (foe) Alignment.End else Alignment.Start) {
        // Reserve the meter before sizing the text, even with 200% system type.
        OrbitFit("$name $current/$total", Modifier.weight(1f, fill = false), color = team, max = type)
        Box(Modifier.fillMaxWidth().height(4.dp).clip(siegeTile).background(shieldEdge),
            contentAlignment = if (foe) Alignment.CenterEnd else Alignment.CenterStart) {
            // Show the actual loss, including simultaneous blows and overkill,
            // without delaying the authoritative number or the team-colour bar.
            if (hits.isNotEmpty()) Canvas(Modifier.matchParentSize()) {
                val clock = tick + if (finished) controls.finishTicks() else controls.frameFraction()
                var lost = 0f
                for (hit in hits) lost += hit.wallLoss * (1f - siegeEase((clock - hit.at - 1f) / 5f))
                val w = size.width * ((current + lost) / total).coerceIn(0f, 1f)
                drawRect(Color.White, Offset(if (foe) size.width - w else 0f, 0f), Size(w, size.height))
            }
            Box(Modifier.fillMaxWidth(current.toFloat() / total).fillMaxHeight()
                .background(Brush.verticalGradient(listOf(team, if (foe) SiegeCoral else SiegeAzure))))
        }
    }
}

@Composable
private fun SiegeBrief(game: SiegeGame, selected: SiegeCard?, ticks: Int, modifier: Modifier) {
    val order = game.next.takeIf { game.result == OrbitResult.PLAYING && it.at in ticks until game.route.seconds * 20 }
    val card = selected ?: order?.card
    val title = when {
        selected != null -> "我方 · ${selected.title} · ${selected.summary}"
        order != null -> "来敌 · ${order.card.title} · ${order.card.summary}"
        else -> game.route.field.title
    }
    val cloth = if (selected == null && order != null) redPennant else bluePennant
    Row(modifier.clip(siegeTile)
        .background(Brush.horizontalGradient(listOf(cloth, shieldEdge, Color(0xFF35446D))))
        .border(1.dp, Color(0xFFBB9968), siegeTile).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (card != null) Canvas(Modifier.fillMaxHeight().aspectRatio(1f)) {
            drawSiegeCard(card, center, size.minDimension, selected == null)
        }
        Column(Modifier.weight(2.55f)) {
            OrbitFit(title, Modifier.weight(1f, fill = false),
                if (selected == null && order != null) siegeFoe else StarGold, max = 18)
            val detail = card?.detail ?: game.route.field.tip
            val short = if (LocalDensity.current.fontScale >= 1.45f) detail.substringBefore('。') else detail
            OrbitFit(short, Modifier.weight(1f, fill = false), max = 16, min = 10)
        }
        Column(Modifier.weight(1f)) {
            for (lane in 0..1) {
                val friends = game.battle.units.count { !it.foe && it.lane == lane }
                val foes = game.battle.units.count { it.foe && it.lane == lane }
                OrbitFit("${siegeRoad(lane)} · 我方 $friends 人 · 对方 $foes 人", Modifier.weight(1f, fill = false),
                    color = if (foes > friends) siegeFoe else OrbitAqua, max = 16, min = 10)
            }
        }
    }
}

@Composable
private fun SiegeHand(game: SiegeGame, controls: OrbitControls, height: Dp, stacked: Boolean, tablet: Boolean) {
    val slots = (0..5).chunked(if (stacked) 3 else 6)
    slots.forEach { row ->
        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(if (tablet) 8.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            row.forEach { i ->
                if (i == 5) {
                    GardenButton(if (game.started || game.available.size == 5) "图鉴" else "配卡",
                        Modifier.widthIn(min = if (tablet) 96.dp else 62.dp).heightIn(min = if (tablet) 62.dp else 48.dp),
                        primary = false) { controls.change { game.openAlbum() } }
                } else {
                    val card = game.deck[i]
                    val remaining = siegeSeconds(game.cooling(card))
                    val selected = game.pick == i
                    val ok = game.ready(card)
                    SiegeHandCard(card, remaining, selected, ok, Modifier.weight(1f).fillMaxHeight()) {
                        if (game.deck[i] == card) controls.change { game.select(i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiegeCost(card: SiegeCard, modifier: Modifier, large: Boolean, compact: Boolean) {
    // The smallest slots keep both the digit and its unit on the purple price tag.
    val icon = if (compact) 0.dp else if (large) 18.dp else 12.dp
    val pad = if (compact) 3.dp else 5.dp
    val price = "${card.energy}点"
    val badge = RoundedCornerShape(7.dp)
    OrbitFit(price, modifier.clip(badge)
        .background(Brush.verticalGradient(listOf(Color(0xFF9539AC), Color(0xFF5E217D))))
        .drawBehind {
            if (!compact) {
                val r = minOf(icon.toPx() * .45f, size.height * .36f)
                val p = Offset(pad.toPx() + icon.toPx() * .42f, center.y)
                val drop = Path().apply {
                    moveTo(p.x, p.y - r)
                    cubicTo(p.x + 2.15f * r, p.y + 1.53f * r, p.x - 2.15f * r, p.y + 1.53f * r,
                        p.x, p.y - r)
                    close()
                }
                drawPath(drop, Color(0xFFFFACFC))
                drawCircle(Color.White, .215f * r, p - Offset(.18f, -.05f) * r)
            }
        }.padding(start = icon + pad, end = pad), color = Color.White,
        max = if (large) 18 else if (compact) 13 else 14, min = if (compact) 9 else 10)
}

/** Gilt edge, bevel and studs stay outside the type and the cooldown overlay. */
private fun DrawScope.drawSiegeFrame(active: Boolean, ready: Boolean) {
    val metal = when { active -> siegeCream; ready -> Color(0xFFF6C069); else -> Color(0xFF94A5C2) }
    val paper = when {
        active && ready -> listOf(Color(0xFFFFF6BB), StarGold, Color(0xFFEBA93F))
        ready -> listOf(Color(0xFFFFF7D9), Color(0xFFFFEDBE), Color(0xFFE7BB7A))
        else -> listOf(Color(0xFF47557A), Color(0xFF344467), Color(0xFF243358))
    }
    drawRect(Brush.verticalGradient(paper))
    val rim = minOf(2.5f * density, size.minDimension * .028f)
    val corner = CornerRadius(10f * density)
    val offset = Offset(rim * 1.45f, rim * 1.45f)
    drawRoundRect(if (ready) Color(0xFF925428) else shieldEdge, offset,
        Size(size.width - 2 * offset.x, size.height - 2 * offset.y), corner, style = Stroke(rim))
    for (y in listOf(rim * 2.7f, size.height - rim * 2.7f)) {
        val point = Offset(size.width - rim * 3.5f, y)
        drawCircle(shieldEdge, rim * 1.24f, point)
        drawCircle(metal, rim * .86f, point)
    }
}

@Composable
private fun SiegeHandCard(
    card: SiegeCard, remaining: Int, active: Boolean, ready: Boolean,
    modifier: Modifier, action: () -> Unit
) {
    val fg = if (ready) shieldEdge else Color(0xFFECF1FF)
    val rim = when { active -> siegeCream; ready -> StarGold; else -> Color(0xFF8FA2C9) }
    BoxWithConstraints(modifier.clip(siegeTile).drawBehind { drawSiegeFrame(active, ready) }
        .border(if (active) 2.dp else 1.dp, rim, siegeTile)
        .semantics { selected = active }
        .clickable(role = Role.Button, onClickLabel = if (active) "取消选择" else "选这张牌", onClick = action)
        .padding(horizontal = 4.dp, vertical = 2.dp)) {
        val name = if (active) "✓ ${card.title}" else card.title
        val roomy = maxWidth >= 125.dp && maxHeight >= 86.dp
        val portrait: @Composable (Modifier) -> Unit = { m ->
            Box(m, contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val u = size.minDimension
                    val glass = when {
                        card.spell -> Color(0xFFAD70BC)
                        card.flying -> Color(0xFF37AEBA)
                        else -> Color(0xFF649BD4)
                    }
                    drawCircle(shieldEdge, u * .47f)
                    drawCircle(if (ready) glass else Color(0xFF5D7094), u * .43f)
                    drawCircle(Color.White.copy(.25f), u * .33f, center - Offset(.045f, .04f) * u)
                    drawSiegeCard(card, center, u * .94f,
                        action = if (active && card != SiegeCard.BOW) .72f else 0f,
                        windup = if (active && card == SiegeCard.BOW) .8f else 0f)
                }
                if (remaining > 0) {
                    // Cost and title stay put while the countdown covers only the illustration.
                    Box(Modifier.clip(siegeTile).background(SpaceInk.copy(.91f)).padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center) {
                        OrbitFit("${remaining}秒", color = siegeFoe, max = if (roomy) 17 else 13, min = 9)
                    }
                }
            }
        }
        val minimum = with(LocalDensity.current) { 11.sp.toDp() }
        val tagFits = maxHeight >= maxOf(66.dp, minimum * 4.6f)
        val timeWidth = maxWidth * .55f
        // Reserve enough width for the check mark AND the full selected name.
        // The compact layout puts the illustration and cost over the title.
        if (maxWidth >= maxOf(92.dp, minimum * 7.8f)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                portrait(Modifier.fillMaxWidth(.42f).fillMaxHeight())
                Column(Modifier.weight(1f)) {
                    OrbitFit(name, Modifier.weight(1f, fill = false), color = fg, max = if (roomy) 19 else 14)
                    SiegeCost(card, Modifier.weight(1f, fill = false), roomy, compact = false)
                    if (tagFits) OrbitFit(if (roomy) card.summary else card.tag,
                        Modifier.weight(1f, fill = false), color = fg, max = if (roomy) 15 else 12)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    portrait(Modifier.weight(1f).fillMaxHeight())
                    SiegeCost(card, Modifier.widthIn(max = timeWidth), large = false, compact = true)
                }
                OrbitFit(name, color = fg, max = 13, min = 9)
            }
        }
    }
}

internal fun SiegeGame.albumTouchPage(slot: Int, candidate: SiegeCard) = Triple(deck, slot, candidate)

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
        val equipped = game.deck.indexOf(item)
        if (equipped >= 0) slot = equipped
        receipt = ""
        controls.audio.tap()
    }

    BoardDialog(onDismissRequest = ::close) {
        // A dialog is a separate window. Share the board's guard, including
        // the slot and candidate whose changed details can move the buttons.
        BoxWithConstraints(Modifier.orbitTapBoundary(controls.taps) { game.albumTouchPage(slot, candidate) }
            .widthIn(max = 860.dp).fillMaxWidth(.96f).heightIn(max = wideHeight)
            .gardenSurface().padding(horizontal = 13.dp, vertical = 8.dp)) {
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
                            val metrics = buildList {
                                if (!selectedCard.spell) add("生命 ${selectedCard.hp} · 攻击 ${selectedCard.power}")
                                if (!selectedCard.boss) add("消耗 ${selectedCard.energy} 点圣水 · 冷却 ${selectedCard.cooldown / 20.0} 秒")
                            }.joinToString("\n")
                            OrbitReadingText {
                                Text(metrics, color = OrbitPanel, fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                    OrbitReadingText {
                        Text(selectedCard.detail, color = SpaceInk, fontSize = 14.sp, lineHeight = 20.sp)
                    }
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
                                        if (candidate in gameDeck) candidate = card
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
                        key(gameDeck, slot, selectedCard) {
                            GardenButton(actionText, Modifier.fillMaxWidth(),
                                enabled = available && activeIndex < 0 && reason == null) {
                                controls.change {
                                    if (game.applyDeck(proposed, gameDeck)) receipt = "${selectedCard.title}已放入卡组"
                                }
                            }
                        }
                        if (receipt.isNotBlank()) Text(receipt, color = SpaceInk, fontSize = 14.sp,
                            lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GardenButton("推荐阵容", Modifier.weight(1f), primary = false,
                                enabled = gameDeck != suggested) {
                                controls.change { if (game.applyDeck(suggested, gameDeck)) receipt = "已换回本关推荐阵容" }
                            }
                            GardenButton(if (game.usingFavourite) "已收藏" else "收藏卡组",
                                Modifier.weight(1f), primary = false, enabled = !game.usingFavourite) {
                                controls.change {
                                    if (game.rememberDeck(gameDeck)) receipt = "已收藏，可在开放这些牌的关卡使用"
                                }
                            }
                        }
                        if (game.favouriteReady && !game.usingFavourite) {
                            GardenButton("使用收藏卡组", Modifier.fillMaxWidth(), primary = false) {
                                controls.change { if (game.useFavourite(gameDeck)) receipt = "已使用收藏卡组" }
                            }
                        }
                    }
                    OrbitReadingText {
                        Text("${game.route.field.title} · ${game.route.field.tip}\n${game.route.tip}",
                            color = OrbitPanel, lineHeight = 20.sp, fontSize = 14.sp)
                        val rule = if (game.assisted) "每答对 3 题，战斗中会自动用接下来的 2 份补给。"
                            else "本局沿用旧存档，每次补圣水都需要答题。"
                        Text(rule + "每份换 4 点圣水。圣水超过 8 点时，先出兵或施法再补充。",
                            color = OrbitPanel, lineHeight = 20.sp, fontSize = 14.sp)
                    }
                }
            }

            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OrbitFit(if (!edit) "卡牌图鉴 · ${game.collectionSize}/${SiegeCard.entries.size}"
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
