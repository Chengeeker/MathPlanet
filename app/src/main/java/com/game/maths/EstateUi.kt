package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.game.maths.EstatePhase.*
import kotlin.math.sin

private val estateCream = Color(0xFFFFF2CE)
private val estateMint = Color(0xFF8BF0DB)
private val estateBlue = Color(0xFF34486B)
private val estateSky = Color(0xFFD6EAFD)
private val estateRose = Color(0xFFFFCABF)
private val LocalEstateWide = staticCompositionLocalOf { false }

internal object EstateWorld : OrbitWorld {
    override val stages = EstateTrips.all.map { it.info }
    override val instructions = listOf(
        "第一关要在 6 轮内开 2 家店。点右上角「答题领牌」，答对得 3 张数字牌和 10 元。试试点 1，再点「出发」，走到面包店后点「开店」。",
        "每轮大家领到的牌相同。选一张就走这么多步。选两张会相加，点「改减」就用大数减小数。再点选中的牌可取消。金色格子是你会停下的地方。",
        "空店上的数字是开店原价。停在空店可以开店，回到自己的店可以升星。点「路过」就结束回合。满 3 星的店再回来能领 15 元。",
        "对手停在你的店里会付租金。你停在别人店里也要付，最多付到现金用完。开两家同类店，每家租金多 5 元，松果镇多 10 元。免租券和折扣券会自动用。",
        "在凑齐店铺种类或同类连锁的任务里，付租后还可以点「收购」。价格是店值加 10 元，保留原来的星级，不用掉折扣券。",
        "每过车站领 25 元，每颗店星多领 5 元。点格子看详情，点「账本」查总资产。总资产是现金加店值，每颗星的店值是原价加 5 元。",
        "任务完成就点「通关结算」。比总资产的关卡要玩完最后一轮，第一名可以并列。「家人同屏」可选 2 到 4 人轮流玩，答题不计入个人练习统计。"
    )
    override fun start(stage: Int, seed: Long, profile: String) = EstateGame(stage, seed)
    override fun load(stage: Int, input: BattleReader) = EstateGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        val g = game as EstateGame
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            if (maxWidth >= 504.dp || maxWidth > maxHeight * 1.6f) {
                val wide = maxWidth >= 860.dp && maxHeight >= 460.dp
                val base = (maxWidth * .32f).coerceIn(188.dp, if (wide) 392.dp else 330.dp)
                val extra = 44.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
                val rail = base + minOf(extra, (maxWidth - base - 6.dp - 52.dp * ESTATE_COLS).coerceAtLeast(0.dp))
                val showAhead = wide && maxHeight >= 680.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                CompositionLocalProvider(LocalEstateWide provides wide) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EstateLabels(if (wide) 1.2f else 1f) { EstateTable(g, controls, Modifier.weight(1f).fillMaxHeight()) }
                        EstatePanel(g, controls, Modifier.width(rail).fillMaxHeight(), showAhead)
                    }
                }
            } else {
                val tableHeight = minOf(maxWidth * .64f, maxHeight * .55f)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EstateLabels(1f) { EstateTable(g, controls, Modifier.fillMaxWidth().height(tableHeight)) }
                    EstatePanel(g, controls, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

/** Grid labels are height-constrained. The scrollable ledger and property details keep system text size. */
@Composable
private fun EstateLabels(limit: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= limit) content()
    else {
        val bounded = remember(density.density, limit) { Density(density.density, limit) }
        CompositionLocalProvider(LocalDensity provides bounded, content = content)
    }
}

@Composable
private fun EstateButton(label: String, modifier: Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val minHeight = if (LocalEstateWide.current) 58.dp else 48.dp
    EstateLabels(1.25f) { GardenButton(label, modifier.heightIn(min = minHeight), primary = primary, onClick = onClick) }
}

@Composable
private fun EstateFit(
    label: String, color: Color, modifier: Modifier = Modifier,
    maxSp: Int = 14, align: TextAlign = TextAlign.Center, weight: FontWeight = FontWeight.Bold
) {
    val sizes = remember(maxSp) { TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = maxSp.sp, stepSize = .5.sp) }
    BasicText(label, modifier = modifier.wrapContentHeight(), maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontWeight = weight, textAlign = align), autoSize = sizes)
}

@Composable
private fun EstateTable(g: EstateGame, controls: OrbitControls, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(15.dp)).background(SpaceInk)) {
        // In a split-screen or compact window preserve a 48 dp logical square for every stop.
        val w = maxOf(maxWidth, 48.dp * ESTATE_COLS)
        val h = maxOf(maxHeight, 48.dp * ESTATE_ROWS)
        val dx = w / ESTATE_COLS
        val dy = h / ESTATE_ROWS
        val amount = if (g.phase == WALK) g.remaining else if (g.phase == CHOOSE || g.phase == THINK) g.move.steps else 0
        Box(Modifier.horizontalScroll(rememberScrollState(), enabled = w > maxWidth)
            .verticalScroll(rememberScrollState(), enabled = h > maxHeight).size(w, h)) {
            EstateLedgerHeader(g, controls, Modifier.offset(dx, dy).size(dx * (ESTATE_COLS - 2), dy * (ESTATE_ROWS - 2)))
            for ((index, cell) in estateRing.withIndex()) {
                val distance = (index - g.current.position + ESTATE_STOPS) % ESTATE_STOPS
                val step = if (distance in 1..amount) distance else 0
                val quote = g.quote(index)
                val shortName = when {
                    quote.owner >= 0 -> "${g.name(quote.owner).replace(" ", "")}·${quote.level}星"
                    quote.tile.shop -> "${quote.tile.title}${quote.tile.price}"
                    else -> quote.tile.title
                }
                val detail = when {
                    g.phase == REVIEW && index == g.current.position -> g.details(index)
                    g.phase == CHOOSE && step > 0 && step == amount -> g.preview().preview
                    quote.owner >= 0 -> "${g.name(quote.owner)}的 ${quote.level} 星店，租金 ${quote.rent} 元"
                    else -> quote.message.removePrefix(quote.tile.title).trimStart(' ', '·')
                }
                val present = g.players.indices.filter { g.players[it].position == index }.joinToString("、") { g.name(it) }
                val description = listOf(quote.tile.title, detail, if (present.isEmpty()) "" else "$present 在这里",
                    if (step > 0) "前进 $step 步" else "").filter { it.isNotEmpty() }.joinToString("，")
                EstateSquare(quote.tile, shortName, description, quote.owner, step, step > 0 && step == amount,
                    g.hot == quote.tile, g.inspection == index, g.canInspect, dy,
                    Modifier.offset(dx * cell.x, dy * cell.y).size(dx, dy)) {
                    controls.change { g.inspect(index) }
                }
            }
            val positions = g.players.map { it.position }
            val moving = if (g.phase == WALK) 1f - g.timer.toFloat() / g.travelTicks else 0f
            EstatePawns(positions, g.active, moving)
        }
    }
}

@Composable
private fun EstateSquare(
    tile: EstateTile, name: String, description: String, owner: Int, step: Int,
    target: Boolean, hot: Boolean, inspecting: Boolean, canInspect: Boolean, height: Dp,
    modifier: Modifier, onInspect: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val floor = when {
        target -> StarGold
        owner >= 0 -> EstateSuits[owner]
        step > 0 -> estateMint
        tile.shop -> estateCream
        else -> estateSky
    }
    val line = when {
        inspecting -> Color.White
        target -> Color(0xFFFF822B)
        step > 0 -> Color(0xFF208873)
        else -> Color.Transparent
    }
    Box(modifier.semantics(mergeDescendants = true) {
        contentDescription = description
        selected = inspecting || target
    }.clip(shape).clickable(enabled = canInspect, role = Role.Button, onClickLabel = "查看地块", onClick = onInspect)
        .padding(1.5.dp).clip(shape).background(floor).border(if (target || inspecting) 3.dp else 1.5.dp, line, shape)) {
        val wide = LocalEstateWide.current
        val textHeight = minOf((height * .29f).coerceAtLeast(15.dp), if (wide) 34.dp else 22.dp)
        Canvas(Modifier.fillMaxSize().padding(top = 1.dp, bottom = textHeight)) {
            estateSprite(center, size.minDimension * .49f) { icon(tile) }
        }
        EstateFit(name, SpaceInk, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(textHeight)
            .padding(horizontal = 1.dp).clearAndSetSemantics { }, if (wide) 19 else 13)
        if (step > 0 || hot) EstateFit(if (step > 0) "$step" else "热", Color.White,
            Modifier.align(Alignment.TopStart).size(17.dp).background(SpaceInk, RoundedCornerShape(7.dp))
                .clearAndSetSemantics { }, 11)
    }
}

@Composable
private fun EstatePawns(positions: List<Int>, active: Int, moving: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val dx = size.width / ESTATE_COLS
        val dy = size.height / ESTATE_ROWS
        val u = minOf(dx, dy)
        fun centerAt(i: Int) = estateRing[i].let { Offset((it.x + .50f) * dx, (it.y + .37f) * dy) }
        for (order in 1..positions.size) {
            val p = (order + active) % positions.size
            val index = positions[p]
            val others = positions.indices.filter { positions[it] == index }
            val slot = others.indexOf(p)
            var point = centerAt(index)
            if (others.size >= 2) point += Offset((if (slot % 2 == 0) -.214f else .214f) * u,
                if (others.size <= 2) 0f else (if (slot < 2) -.157f else .157f) * u)
            if (p == active && moving > 0f) {
                point += (centerAt((index + 1) % ESTATE_STOPS) - point) * moving
                point -= Offset(0f, sin(moving * 3.141593f) * u * .18f)
            }
            val r = when (others.size) { 1 -> .31f; 2 -> .236f; else -> .179f } * u
            estateSprite(point, r) { pawn(p, p == active) }
        }
    }
}

@Composable
private fun EstateLedgerHeader(g: EstateGame, controls: OrbitControls, modifier: Modifier) {
    val count = g.players.size
    val region = g.region
    BoxWithConstraints(modifier.padding(2.dp).clip(RoundedCornerShape(12.dp))
        .clickable(enabled = g.canInspect, role = Role.Button, onClickLabel = "打开账本") { controls.change { g.inspect(-1) } }) {
        Canvas(Modifier.fillMaxSize()) { estateLandscape(region) }
        val cramped = maxHeight < 112.dp
        val shortRows = count > 2 && maxHeight < 127.dp
        if (g.phase == SETUP) {
            Column(Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(10.dp))
                .background(SpaceInk.copy(.82f)).padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                EstateFit("${region.title} · $count 人轮流玩 ${g.turns} 轮", StarGold, Modifier.fillMaxWidth(), 15)
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(count) { i ->
                        Canvas(Modifier.weight(1f).fillMaxHeight()) {
                            estateSprite(center, size.minDimension * .47f) { pawn(i, false) }
                        }
                    }
                }
                EstateFit("同屏答题不计入个人练习统计", Color.White, Modifier.fillMaxWidth())
            }
            return@BoxWithConstraints
        }
        val wide = LocalEstateWide.current && maxHeight >= 200.dp
        val headerHeight = if (wide) 42.dp else if (cramped || shortRows) 22.dp else 28.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center) {
            Row(Modifier.fillMaxWidth().height(headerHeight).clip(RoundedCornerShape(8.dp))
                .background(SpaceInk.copy(.94f)).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                EstateFit(g.progressText, StarGold, Modifier.weight(1f), if (wide) 21 else 15, TextAlign.Start)
                if (g.canInspect) EstateFit("账本 ›", Color.White, Modifier.width(if (wide) 76.dp else 47.dp), if (wide) 17 else 12)
            }
            Spacer(Modifier.height(3.dp))
            for (row in 0 until (count + 1) / 2) {
                Row(Modifier.fillMaxWidth().weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (col in 0..1) {
                        val p = row * 2 + col
                        if (p < count) {
                            val funds = g.players[p].cash
                            val height = if (wide) 72.dp else if (count > 2 && cramped) 27.dp else 46.dp
                            Row(Modifier.weight(1f).heightIn(max = height).clip(RoundedCornerShape(8.dp))
                                .background(SpaceInk.copy(if (p == g.active) .96f else .83f))
                                .border(1.dp, if (p == g.active) StarGold else Color.Transparent, RoundedCornerShape(8.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(if (wide) 46.dp else if (cramped) 19.dp else 27.dp)) {
                                    estateSprite(center, size.minDimension * .5f) { pawn(p, false) }
                                }
                                Column(Modifier.weight(1f)) {
                                    EstateFit("${g.name(p)}  $funds 元", EstateSuits[p], Modifier.fillMaxWidth(),
                                        if (wide) 20 else if (shortRows && !cramped) 12 else 14)
                                    if (height > 30.dp) {
                                        val assets = if (wide) "资产 ${g.wealth(p)} · ${g.shops(p)} 家店" else "资产 ${g.wealth(p)}"
                                        EstateFit(assets, Color.White, Modifier.fillMaxWidth(),
                                            if (wide) 16 else if (shortRows) 11 else 12,
                                            weight = if (wide) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                        } else Spacer(Modifier.weight(1f))
                    }
                }
                if (row == 0 && count > 2) Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun EstatePanel(g: EstateGame, controls: OrbitControls, modifier: Modifier, showAhead: Boolean = false) {
    val phase = g.phase
    val inspected = g.inspection
    val wide = LocalEstateWide.current
    key(g.round, g.active, phase, inspected) {
        val scroll = rememberScrollState()
        Column(modifier.clip(RoundedCornerShape(16.dp)).background(SpaceInk)
            .orbitScroll(scroll, innerPadding = true).padding(if (wide) 16.dp else if (phase == SETUP) 5.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else if (phase == SETUP) 4.dp else 5.dp)) {
            when {
                inspected != null -> OrbitReadingText { EstateInspect(g, inspected, controls) }
                phase == SETUP -> EstateSetup(g, controls)
                g.canClaim -> {
                    EstateLine("目标达成！", StarGold, true)
                    EstateLine(g.progressText)
                    if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateSky)
                    EstateLine("总资产 ${g.wealth(0)} 元", estateMint)
                    EstateButton("通关结算", Modifier.fillMaxWidth()) { controls.change { g.finishTurn(phase) } }
                }
                else -> {
                    val person = g.current
                    EstateLine("${g.name(g.active)} · 现金 ${person.cash} 元", EstateSuits[g.active], true)
                    when (phase) {
                        WAIT -> {
                            if (g.family) EstateLine("轮到 ${g.name(g.active)}，把设备交给这位玩家。", StarGold)
                            EstateLine("点右上角「答题领牌」", StarGold)
                            EstateLine("答对得 3 张牌和 10 元", estateMint)
                            EstateLine(g.trip.title)
                            if (g.canBuyOut) EstateLine("可付租后收购电脑的店。", estateMint)
                            if (g.previous.isNotEmpty()) EstateLine(g.previous, estateMint)
                            else if (g.stage == 1 && g.round == 1)
                                EstateLine("选 1 走到面包店，再点「开店」。", estateSky)
                            else EstateLine("顺时针走，点格子看详情。", estateSky)
                            if (!wide) EstateLine(g.region.specialty, estateSky)
                        }
                        CHOOSE -> EstatePlay(g, controls)
                        THINK, WALK -> {
                            EstateLine("${if (g.human) "出发" else "电脑选牌"} · ${g.move.expression}", StarGold)
                            if (phase == THINK) EstateLine(g.preview().preview)
                            else {
                                EstateLine("前方 · ${g.tiles[(person.position + g.remaining) % ESTATE_STOPS].title}，还剩 ${g.remaining} 步")
                                if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateMint)
                            }
                        }
                        OFFER -> EstateOffer(g, controls)
                        REVIEW -> {
                            EstateLine(g.receipt, StarGold)
                            val lot = g.lots[person.position]
                            if (lot.owner == g.active) EstateLine("店值 ${g.storeValue(person.position)} 元 · 收租 ${g.rent(person.position)} 元")
                            EstateLine("总资产 ${g.wealth(g.active)} 元", estateMint)
                            if (g.human) {
                                val next = when {
                                    g.active == g.players.lastIndex && g.round == g.turns -> "查看排名"
                                    g.family -> "交给${g.name((g.active + 1) % g.players.size)}"
                                    else -> "结束回合"
                                }
                                EstateButton(next, Modifier.fillMaxWidth()) { controls.change { g.finishTurn(REVIEW) } }
                            }
                        }
                        FINISH -> EstateLine(g.summary)
                        SETUP -> Unit
                    }
                    if (!g.human && g.running) {
                        val seat = g.active
                        val round = g.round
                        EstateButton("跳过动画", Modifier.fillMaxWidth(), primary = false) {
                            controls.change { g.skipComputer(seat, round) }
                        }
                    }
                    if (person.pass || person.coupon) EstateLine(listOfNotNull(
                        "免租券".takeIf { person.pass }, "折扣券 −${g.discount}".takeIf { person.coupon }).joinToString(" · "), estateMint)
                    g.hot?.let { EstateLine("本轮热门 · ${it.title} 省 10 元", estateSky) }
                    if (g.trip.goal == EstateGoal.LAPS && g.human && (phase == WAIT || phase == CHOOSE)) {
                        val left = g.turns + 1 - g.round
                        EstateLine("还剩 $left 轮 · 距终点 ${g.distanceLeft} 步", estateMint)
                    }
                }
            }
            if (wide && phase != SETUP && phase != FINISH && inspected == null) {
                EstateHoldings(g, controls)
                if (showAhead && !g.canClaim && (phase == WAIT || phase == CHOOSE)) {
                    EstateAhead(g.upcomingShops())
                }
            }
        }
    }
}

@Composable
private fun EstateLine(text: String, tint: Color = Color.White, heading: Boolean = false) {
    val wide = LocalEstateWide.current
    val font = if (heading) (if (wide) 21 else 15) else if (wide) 17 else 13
    Text(text, color = tint, fontSize = font.sp, lineHeight = (if (wide) font + 7 else if (heading) 21 else 18).sp,
        fontWeight = if (heading) FontWeight.Bold else if (tint == estateSky) FontWeight.Normal else FontWeight.Medium)
}

private data class EstateNearbyShop(val steps: Int, val tile: EstateTile, val price: String)

// This is a view of the board only. The same three shops are shown before and
// after dealing, regardless of which ones the child can reach with these cards.
private fun EstateGame.upcomingShops(): List<EstateNearbyShop> = buildList {
    for (steps in 1 until ESTATE_STOPS) {
        val index = (current.position + steps) % ESTATE_STOPS
        if (!tiles[index].shop) continue
        val q = quote(index)
        val price = when {
            q.owner < 0 -> "开店 ${q.price} 元"
            q.owner != active -> if (current.pass) "用券免租" else "店租 ${q.rent} 元"
            q.hasOffer -> "升星 ${q.price} 元"
            else -> "回店 +15 元"
        }
        add(EstateNearbyShop(steps, q.tile, price))
        if (size == 3) break
    }
}

@Composable
private fun EstateAhead(shops: List<EstateNearbyShop>) {
    Column(Modifier.fillMaxWidth().background(OrbitNight, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EstateLine("前方的店铺", StarGold, true)
        for (shop in shops) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.size(32.dp)) {
                    estateSprite(center, size.minDimension * .48f) { icon(shop.tile) }
                }
                EstateLine(shop.tile.title)
                EstateLine("${shop.steps} 步", estateMint)
                Spacer(Modifier.weight(1f))
                EstateLine(shop.price, estateSky)
            }
        }
    }
}

/** The tablet keeps the current traveller's portfolio beside the board. */
@Composable
private fun EstateHoldings(g: EstateGame, controls: OrbitControls) {
    val p = g.active
    val own = g.types(p)
    Column(Modifier.fillMaxWidth().background(OrbitNight, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EstateLine("${g.name(p)}的店铺 · ${own.size} 家", EstateSuits[p], true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EstateTile.entries.filter { it.shop }.forEach { tile ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(53.dp)) {
                        estateSprite(center, size.minDimension * .48f) { icon(tile) }
                    }
                    EstateFit("${tile.title} ×${own.count { it == tile }}", Color.White, Modifier.fillMaxWidth(), 15)
                }
            }
        }
        EstateLine("店值 ${g.capital(p)} 元 · ${g.stars(p)} 颗星")
        if (g.region == EstateRegion.COAST) {
            EstateLine("过站领 ${g.passing(p)} 元 · 每颗店星多领 5 元", estateMint)
        } else {
            EstateLine("下次过站可领 ${g.passing(p)} 元", estateMint)
            EstateLine(g.region.specialty, estateSky)
        }
        if (g.canInspect) EstateButton("查看大家的账本", Modifier.fillMaxWidth(), primary = false) {
            controls.change { g.inspect(-1) }
        }
    }
}

@Composable
private fun EstatePlay(g: EstateGame, controls: OrbitControls) {
    val move = g.move
    val wide = LocalEstateWide.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (n in g.hand) {
            val chosen = n == move.first || n == move.second
            val shape = RoundedCornerShape(11.dp)
            Box(Modifier.weight(1f).heightIn(min = if (wide) 78.dp else 48.dp).clip(shape)
                .background(if (chosen) StarGold else estateCream)
                .border(if (chosen) 2.5.dp else 1.dp, if (chosen) Color(0xFFDB8639) else estateSky, shape)
                .semantics { contentDescription = "$n 步牌"; selected = chosen }
                .clickable(role = Role.Checkbox) { controls.change { g.select(n) } }, contentAlignment = Alignment.Center) {
                EstateLabels(1.25f) {
                    Text("$n", fontWeight = FontWeight.Black, fontSize = if (wide) 34.sp else 24.sp, color = SpaceInk, modifier = Modifier.clearAndSetSemantics { })
                    if (chosen) Text("✓", Modifier.align(Alignment.TopEnd).padding(end = 5.dp).clearAndSetSemantics { },
                        color = SpaceInk, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }
        }
    }
    if (move.first == 0) {
        if (g.stage == 1 && g.round == 1 && 1 in g.hand) {
            EstateLine("试试点 1，再点「出发」。", StarGold)
            EstateLine("金色格子是你会停下的地方。", estateSky)
        } else {
            EstateLine("选一两张牌，看金色格子。", StarGold)
            EstateLine("两张能加减，点已选牌取消。", estateSky)
        }
    } else {
        val q = g.preview()
        EstateLine("${move.expression} · ${q.preview}", if (q.hasOffer && !q.affordable) estateRose else StarGold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (move.second != 0) {
                EstateButton(if (move.minus) "改加" else "改减", Modifier.weight(1f), primary = false) {
                    controls.change { g.switchOperator() }
                }
            } else EstateFit("选两张可加减", estateSky, Modifier.weight(1f), if (wide) 16 else 13)
            EstateButton("出发", Modifier.weight(1f)) { controls.change { g.depart() } }
        }
    }
}

@Composable
private fun EstateOffer(g: EstateGame, controls: OrbitControls) {
    val q = g.quote(g.current.position, paidRent = true)
    val cash = g.current.cash
    if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateMint)
    EstateLine("${q.tile.title} · ${q.action} ${q.price} 元", StarGold)
    val increase = if (q.buyout) g.storeValue(q.index) else q.tile.price + 5
    val linked = g.types(g.active).count { it == q.tile } + (if (q.level == 0 || q.buyout) 1 else 0) >= 2
    val rent = q.tile.rent * (if (q.buyout) q.level else q.level + 1) + if (linked) g.chainExtra else 0
    EstateLine("店值 +$increase · 收租 $rent 元")
    if (q.affordable) EstateLine("剩余 $cash − ${q.price} = ${cash - q.price} 元", estateMint)
    else EstateLine("还差 ${q.price - cash} 元", estateRose)
    // Depart is on the right, so a second tap after a short walk lands on
    // the illustration. Both paid and pass decisions are on the left.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (q.affordable) {
                val action = if (q.level > 0 && !q.buyout) "升星" else q.action
                EstateButton(action, Modifier.fillMaxWidth()) { controls.change { g.invest() } }
            }
            EstateButton("路过", Modifier.fillMaxWidth(), primary = !q.affordable) {
                controls.change { g.finishTurn(OFFER) }
            }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(if (LocalEstateWide.current) 82.dp else 48.dp)) {
                estateSprite(center, size.minDimension * .48f) { icon(q.tile) }
            }
            EstateFit("路过即结束回合", estateSky, Modifier.fillMaxWidth(), if (LocalEstateWide.current) 15 else 12)
        }
    }
}

@Composable
private fun EstateSetup(g: EstateGame, controls: OrbitControls) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (n in 2..4) EstateOption("$n 人", n == g.players.size, Modifier.weight(1f)) {
            controls.change { g.configure(count = n) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (n in listOf(6, 10, 14)) EstateOption("$n 轮", n == g.turns, Modifier.weight(1f)) {
            controls.change { g.configure(rounds = n) }
        }
    }
    EstateButton("换地图 · ${g.region.title}", Modifier.fillMaxWidth(), primary = false) {
        controls.change { g.configure(map = EstateRegion.entries[(g.region.ordinal + 1) % EstateRegion.entries.size]) }
    }
    EstateButton("开始轮流玩", Modifier.fillMaxWidth()) { controls.change { g.begin() } }
    EstateLine(g.region.specialty, estateSky)
}

@Composable
private fun EstateOption(label: String, selected: Boolean, modifier: Modifier, action: () -> Unit) {
    Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(11.dp)).background(if (selected) StarGold else estateBlue)
        .selectable(selected, role = Role.RadioButton, onClick = action), contentAlignment = Alignment.Center) {
        EstateLabels(1.25f) {
            EstateFit(if (selected) "✓ $label" else label, if (selected) SpaceInk else Color.White, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EstateInspect(g: EstateGame, index: Int, controls: OrbitControls) {
    EstateButton("返回棋盘", Modifier.fillMaxWidth(), primary = false) {
        controls.change { if (g.inspection == index) g.cancel() }
    }
    if (index == -1) {
        EstateLine("总资产 = 现金 + 店值", StarGold)
        for (i in g.players.indices.sortedByDescending { g.wealth(it) }) {
            EstateLine("${g.name(i)} · ${g.wealth(i)} 元", EstateSuits[i], true)
            EstateLine("现金 ${g.players[i].cash} · 店值 ${g.capital(i)}")
            EstateLine("${g.shops(i)} 家 · ${g.stars(i)} 星 · 已走 ${g.players[i].laps} 圈")
        }
        EstateLine(g.region.specialty, estateSky)
    } else {
        val isLanding = g.phase == CHOOSE && !g.canClaim && g.move.steps > 0 && g.preview().index == index
        val q = if (isLanding) g.preview() else g.quote(index, paidRent = g.phase == OFFER && index == g.current.position)
        val tile = q.tile
        EstateLine("${tile.title} · 第 ${index + 1} 格", StarGold, true)
        if (tile.shop) {
            EstateLine(if (q.owner < 0) "尚未开店" else "店主 ${g.name(q.owner)} · ${q.level} 星")
            EstateLine("每星原价 ${tile.price} 元 · 租金 ${tile.rent} 元")
            if (q.owner >= 0) EstateLine("店值 ${g.storeValue(index)} 元 · 收租 ${q.rent} 元")
            EstateLine("同类两店连锁，每家收租多 ${g.chainExtra} 元。", estateSky)
        } else EstateLine(when (tile) {
            EstateTile.START -> "过站领 ${g.passing(g.active)} 元，停下再加 10 元。"
            EstateTile.MARKET -> "领 10 元，每种店再领 5 元。"
            EstateTile.FUND -> "领现金的十分之一，取整后最低 5 元、最高 25 元。"
            EstateTile.PARADE -> "彩车送 10、15 或 20 元，每轮换一个数。"
            EstateTile.PASS -> "下次到别人店里自动免租。已有券则换 10 元。"
            else -> "下次开店或升星，自动省 ${g.discount} 元。已有券则换 10 元。"
        })
        if (isLanding) {
            EstateLine("${g.move.expression} · ${q.preview}", if (q.hasOffer && !q.affordable) estateRose else estateMint)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                EstateButton("出发", Modifier.fillMaxWidth(.46f)) {
                    controls.change {
                        if (g.inspection == index && g.phase == CHOOSE) {
                            g.cancel()
                            g.depart()
                        }
                    }
                }
            }
        } else EstateLine(g.details(index), estateMint)
    }
}
