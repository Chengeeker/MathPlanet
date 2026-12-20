package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.game.maths.EstatePhase.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val estateCream = Color(0xFFFFF4D8)
private val estateWine = Color(0xFF6D293A)
private val estateInk = Color(0xFF452334)
private val estateMint = Color(0xFF006B58)
private val estateBlue = Color(0xFF146558)
private val estateSky = Color(0xFF654D48)
private val estateRose = Color(0xFFAC2140)
private val estateAccent = Color(0xFF963C1B)
private val estateNames = listOf(estateMint, Color(0xFF993908), Color(0xFF9A245B), Color(0xFF573799))

private val EstateTile.stripe: Color get() = when (this) {
    EstateTile.BAKERY -> Color(0xFFF49D2A)
    EstateTile.FLORIST -> Color(0xFFDE4756)
    EstateTile.BOOKS -> Color(0xFF2989BB)
    EstateTile.TOYS -> Color(0xFF8855BA)
    else -> estateMint
}

private data class EstateSnapshot(
    val phase: EstatePhase, val player: Int, val position: Int, val money: List<Int>,
    val deeds: List<Pair<Int, Int>>
)

private fun EstateGame.snapshot() = EstateSnapshot(phase, active, current.position,
    players.map { it.cash }, lots.map { it.owner to it.level })

/** A pass bonus can still be flying to the ledger when an offer appears.
 * Keep its clock independent of changes which do not touch the balances. */
private class EstatePayment(before: EstateSnapshot, now: EstateSnapshot) {
    private val valid = before.player == now.player && before.money.size == now.money.size &&
        (now.phase == WALK || now.phase == REVIEW || now.phase == OFFER)
    val site = now.position
    val payee = if (!valid) -1 else
        now.money.indices.firstOrNull { it != now.player && now.money[it] > before.money[it] }
            ?: now.player.takeIf { now.money[it] > before.money[it] } ?: -1
    val purchase = valid && now.deeds[site] != before.deeds[site] && now.money[now.player] < before.money[now.player]
    val progress = Animatable(if (payee >= 0 || purchase) 0f else 1f)
}

/** A restored snapshot has no transition and cannot replay a deal or purchase. */
private class EstateMotion(before: EstateSnapshot, now: EstateSnapshot, val payment: EstatePayment) {
    private val sameSeat = before.player == now.player && before != now
    val dealing = sameSeat && now.phase == CHOOSE && before.phase == WAIT
    val landed = sameSeat && before.phase == WALK && (now.phase == OFFER || now.phase == REVIEW)
    val opening = now.position.takeIf { sameSeat && now.deeds[it] != before.deeds[it] } ?: -1
    val duration = when {
        dealing -> 410
        opening >= 0 -> 730
        landed -> 450
        else -> 0
    }
    val progress = Animatable(if (duration == 0) 1f else 0f)
}

private class EstatePrevious(var value: EstateSnapshot)

@Composable
private fun runEstateEffect(progress: Animatable<Float, AnimationVector1D>, ms: Int, paused: Boolean) {
    LaunchedEffect(progress, paused) {
        if (!paused && progress.value < 1f) {
            val left = (ms * (1f - progress.value)).toInt().coerceAtLeast(1)
            progress.animateTo(1f, tween(left, easing = LinearEasing))
        }
    }
}

@Composable
private fun rememberEstateMotion(g: EstateGame, controls: OrbitControls): EstateMotion {
    val now = g.snapshot()
    val previous = remember(g) { EstatePrevious(now) }
    val payment = remember(g, now.player, now.money) { EstatePayment(previous.value, now) }
    val fx = remember(g, now.phase, now.player, now.money, now.deeds) { EstateMotion(previous.value, now, payment) }
    SideEffect { previous.value = now }
    val paused = controls.paused || g.inspection != null
    runEstateEffect(fx.progress, fx.duration, paused)
    runEstateEffect(payment.progress, 690, paused)
    return fx
}

/** All four possible account targets in the same coordinate system as the pawns.
 * Using placements keeps money transfers accurate in split screens and scrolled boards. */
private class EstateAccounts {
    var board: LayoutCoordinates? = null
    val faces = arrayOfNulls<LayoutCoordinates>(4)
    fun at(player: Int): Offset? {
        val root = board?.takeIf { it.isAttached } ?: return null
        val face = faces.getOrNull(player)?.takeIf { it.isAttached } ?: return null
        return root.localPositionOf(face, Offset(face.size.width * .50f, face.size.height * .50f))
    }
}

private val LocalEstateWide = staticCompositionLocalOf { false }

internal object EstateWorld : OrbitWorld {
    override val stages = EstateTrips.all.map { it.info }
    override val instructions = listOf(
        "第一关要在 6 轮内买 2 家店。点右上角「答题领卡」，答对得 3 张步数卡和 10 元。试试点 1，再点「出发」，走到面包店后点「买店」。",
        "每轮大家领到的步数卡相同。选一张就走这么多步。选两张会相加，点「改减」就用大数减小数。再点选中的卡可取消。金色格子是你会停下的地方。",
        "空店上的数字是买店原价。停在空店可以买店，回到自己的店可以升级。点「路过」就结束回合。满 3 星的店再回来能领 15 元。",
        "对手停在你的店里会付租金。你停在别人店里也要付，最多付到现金用完。买两家同类店，每家租金多 5 元，松果镇多 10 元。免租券和折扣券会自动用。",
        "在凑齐店铺种类或同类连锁的任务里，付租后还可以点「收购」。价格是店值加 10 元，保留原来的星级，不用掉折扣券。",
        "每过车站领 25 元，每颗店星多领 5 元。点格子看详情，点「账本」查总资产。总资产是现金加店值，每颗星的店值是原价加 5 元。",
        "任务完成就点「通关结算」。比总资产的关卡要玩完最后一轮，第一名可以并列。「家人同屏」可选 2 到 4 人轮流玩，答题不计入个人练习统计。"
    )
    override fun start(stage: Int, seed: Long, profile: String) = EstateGame(stage, seed)
    override fun load(stage: Int, input: BattleReader) = EstateGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        val g = game as EstateGame
        val motion = rememberEstateMotion(g, controls)
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            if (maxWidth >= 504.dp || maxWidth > maxHeight * 1.6f) {
                val wide = maxWidth >= 860.dp && maxHeight >= 460.dp
                val base = (maxWidth * .32f).coerceIn(188.dp, if (wide) 392.dp else 330.dp)
                val extra = 44.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
                val rail = base + minOf(extra, (maxWidth - base - 6.dp - 52.dp * ESTATE_COLS).coerceAtLeast(0.dp))
                val showAhead = wide && maxHeight >= 680.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                CompositionLocalProvider(LocalEstateWide provides wide) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EstateLabels(if (wide) 1.2f else 1f) { EstateTable(g, controls, motion, Modifier.weight(1f).fillMaxHeight()) }
                        EstatePanel(g, controls, motion, Modifier.width(rail).fillMaxHeight(), showAhead)
                    }
                }
            } else {
                val tableHeight = minOf(maxWidth * .64f, maxHeight * .55f, (maxHeight - 118.dp).coerceAtLeast(96.dp))
                val shortPanel = maxWidth >= 296.dp && maxHeight - tableHeight - 6.dp < 180.dp
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EstateLabels(1f) { EstateTable(g, controls, motion, Modifier.fillMaxWidth().height(tableHeight)) }
                    EstatePanel(g, controls, motion, Modifier.fillMaxWidth().weight(1f), compact = shortPanel)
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
    val wide = LocalEstateWide.current
    val shape = RoundedCornerShape(11.dp)
    val face = if (primary) listOf(Color(0xFFFFEAA3), StarGold, Color(0xFFF3A041))
        else listOf(Color(0xFF247B68), estateBlue)
    val edge = if (primary) Color(0xFF973E23) else Color(0xFF084B43)
    Box(modifier.heightIn(min = if (wide) 58.dp else 48.dp).clip(shape)
        .background(Brush.verticalGradient(face)).border(2.dp, edge, shape)
        .clickable(role = Role.Button, onClick = onClick).padding(4.dp)
        .border(1.dp, estateCream.copy(.62f), RoundedCornerShape(7.dp)).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center) {
        EstateLabels(1.25f) {
            EstateFit(label, if (primary) estateInk else Color.White, Modifier.fillMaxWidth(),
                if (wide) 18 else 15, weight = FontWeight.Black)
        }
    }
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
private fun EstateTable(g: EstateGame, controls: OrbitControls, motion: EstateMotion, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(15.dp)).background(estateInk)) {
        // In a split-screen or compact window preserve a 48 dp logical square for every stop.
        val w = maxOf(maxWidth, 48.dp * ESTATE_COLS)
        val h = maxOf(maxHeight, 48.dp * ESTATE_ROWS)
        val dx = w / ESTATE_COLS
        val dy = h / ESTATE_ROWS
        val claim = g.canClaim
        val amount = when {
            claim -> 0
            g.phase == WALK -> g.remaining
            g.phase == CHOOSE || g.phase == THINK -> g.move.steps
            else -> 0
        }
        val positions = g.players.map { it.position }
        val remaining = if (g.phase == WALK) g.remaining else 0
        val completed = if (remaining > 0) g.move.steps - remaining else 0
        val travel = remember(g, positions, g.active, completed, remaining, g.timer) {
            EstateTravel(positions, g.active, completed, remaining, g.timer, g.travelTicks)
        }
        val accounts = remember(g) { EstateAccounts() }
        val crowned = g.crowned
        val across = rememberScrollState()
        val down = rememberScrollState()
        if (w > maxWidth || h > maxHeight) {
            // Reveal a preview once when the move changes, then follow each step.
            // Do not pull the board back every frame while a player inspects a shop.
            val ahead = if (travel.walking) 1 else amount
            val focus = g.inspection ?: (g.current.position + ahead) % ESTATE_STOPS
            val cell = estateRing.getOrNull(focus)
            val viewport = constraints
            if (cell != null) {
                val column = with(LocalDensity.current) { dx.toPx() }
                val row = with(LocalDensity.current) { dy.toPx() }
                // A one-step preview, the walk and the final offer share one cell.
                // Recheck it on departure and arrival if the board was dragged away.
                LaunchedEffect(cell, viewport, g.phase) {
                    fun target(scroll: Int, index: Int, extent: Float, size: Int) =
                        estateReveal(scroll, (index * extent).roundToInt(), ((index + 1) * extent).roundToInt(), size)
                    val x = target(across.value, cell.x, column, viewport.maxWidth)
                    val y = target(down.value, cell.y, row, viewport.maxHeight)
                    if (x != across.value) launch { across.animateScrollTo(x, tween(145)) }
                    if (y != down.value) down.animateScrollTo(y, tween(145))
                }
            }
        }
        Box(Modifier.horizontalScroll(across, enabled = w > maxWidth)
            .orbitScroll(down, innerPadding = true).size(w, h)) {
            EstateLedgerHeader(g, controls, accounts, crowned,
                Modifier.offset(dx, dy).size(dx * (ESTATE_COLS - 2), dy * (ESTATE_ROWS - 2)))
            for ((index, cell) in estateRing.withIndex()) {
                val distance = (index - g.current.position + ESTATE_STOPS) % ESTATE_STOPS
                // The stamped route keeps the original numbers as we pass each
                // stop. Only the receipt counts down the remaining steps.
                val step = if (distance in 1..amount) completed + distance else 0
                val target = step > 0 && distance == amount
                val quote = if (target && g.phase == CHOOSE) g.preview() else g.quote(index)
                val shortName = when {
                    quote.owner >= 0 -> "${g.name(quote.owner).replace(" ", "")}·${quote.level}星"
                    claim || g.phase == FINISH || quote.settles -> quote.tile.title
                    quote.tile.shop -> "${quote.tile.title}${quote.price}"
                    else -> quote.tile.title
                }
                val detail = when {
                    g.phase == FINISH -> "本局结束"
                    claim -> g.details(index)
                    g.phase == REVIEW && index == g.current.position -> g.details(index)
                    g.phase == CHOOSE && target -> quote.preview
                    quote.owner >= 0 -> "${g.name(quote.owner)}的 ${quote.level} 星店，租金 ${quote.rent} 元"
                    // The list of occupants below already names everyone at the active stop.
                    g.phase == WAIT || g.phase == CHOOSE -> if (index == g.current.position) "" else g.details(index)
                    else -> quote.message.removePrefix(quote.tile.title).trimStart(' ', '·')
                }
                val present = g.players.indices.filter { g.players[it].position == index }.joinToString("、") { g.name(it) }
                val description = listOf(quote.tile.title, detail, if (present.isEmpty()) "" else "$present 在这里",
                    if (step > 0) "前进 $distance 步" else "").filter { it.isNotEmpty() }.joinToString("，")
                EstateSquare(quote.tile, shortName, description, quote.owner, step, target,
                    g.hot == quote.tile, g.inspection == index, g.canInspect, dy, index, motion, travel, controls,
                    Modifier.offset(dx * cell.x, dy * cell.y).size(dx, dy)) {
                    controls.change { g.inspect(index) }
                }
            }
            EstatePawns(travel, controls, motion, accounts, crowned, g.phase == FINISH)
        }
    }
}

@Composable
private fun EstateSquare(
    tile: EstateTile, name: String, description: String, owner: Int, step: Int,
    target: Boolean, hot: Boolean, inspecting: Boolean, canInspect: Boolean, height: Dp,
    index: Int, motion: EstateMotion, travel: EstateTravel, controls: OrbitControls,
    modifier: Modifier, onInspect: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val floor = when {
        target -> StarGold
        owner >= 0 -> EstateSuits[owner]
        step > 0 -> Color(0xFF94F3C0)
        tile.shop -> estateCream
        else -> Color(0xFFABEDCF)
    }
    val line = when {
        inspecting -> Color(0xFF1E408B)
        target -> Color(0xFFDE581C)
        step > 0 -> estateMint
        owner >= 0 -> estateNames[owner]
        else -> Color(0xFFC99961)
    }
    Box(modifier.semantics(mergeDescendants = true) {
        contentDescription = description
        selected = inspecting || target
    }.clip(shape).clickable(enabled = canInspect, role = Role.Button, onClickLabel = "查看地块", onClick = onInspect)
        .padding(1.5.dp).clip(shape).background(floor)
        .border(if (target || inspecting) 3.dp else if (owner >= 0 || step > 0) 2.dp else 1.dp, line, shape)) {
        val wide = LocalEstateWide.current
        val textHeight = minOf((height * .29f).coerceAtLeast(15.dp), if (wide) 34.dp else 22.dp)
        val cap = minOf(height * .097f, if (wide) 16.dp else 8.dp)
        val band = if (target) estateAccent else if (owner >= 0) estateNames[owner] else tile.stripe
        Canvas(Modifier.fillMaxSize()) {
            val seam = size.height - textHeight.toPx()
            val radius = minOf(size.width * .038f, 3.5.dp.toPx())
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(.31f), Color.Transparent), endY = seam))
            if (tile.shop) {
                val bandHeight = cap.toPx()
                drawRect(band, size = Size(size.width, bandHeight))
                drawLine(estateCream.copy(.56f), Offset(0f, bandHeight * .23f),
                    Offset(size.width, bandHeight * .23f), 1.dp.toPx())
                repeat(2) { drawCircle(estateCream, radius * .58f,
                    Offset(size.width * (.12f + it * .76f), bandHeight * .58f)) }
            }
            val gap = size.width / 12
            repeat(11) { i ->
                drawLine(band.copy(.64f), Offset((i + .6f) * gap, seam), Offset((i + 1.2f) * gap, seam), 1.dp.toPx())
            }
            drawCircle(estateInk, radius, Offset(0f, seam))
            drawCircle(estateInk, radius, Offset(size.width, seam))
        }
        Canvas(Modifier.fillMaxSize().padding(top = cap, bottom = textHeight)) {
            val opening = if (motion.opening == index) motion.progress.value else 1f
            val t = if (travel.movesShop(index)) travel.fraction(controls.frameFraction()) else 0f
            val shift = travel.shopShift(index, t)
            val unit = minOf(size.width, height.toPx())
            val r = minOf(size.minDimension * .47f, unit * (.45f - shift * .20f))
            val point = center - Offset(.20f * unit * shift, 0f)
            estateSprite(point, r) { icon(tile, opening) }
        }
        EstateFit(name, estateInk, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(textHeight)
            .padding(horizontal = 1.dp).clearAndSetSemantics { }, if (wide) 19 else 13)
        if (step > 0 || hot) EstateFit(if (step > 0) "$step" else "热", Color.White,
            Modifier.align(Alignment.TopStart).size(17.dp).background(estateInk, RoundedCornerShape(7.dp))
                .clearAndSetSemantics { }, 11)
    }
}

@Composable
private fun EstatePawns(
    travel: EstateTravel, controls: OrbitControls, motion: EstateMotion,
    accounts: EstateAccounts, crowned: List<Int>, finished: Boolean
) {
    val active = travel.active
    val positions = travel.positions
    Canvas(Modifier.fillMaxSize().onPlaced { accounts.board = it }) {
        val dx = size.width / ESTATE_COLS
        val dy = size.height / ESTATE_ROWS
        val u = minOf(dx, dy)
        val time = motion.progress.value
        val t = if (travel.walking) travel.fraction(controls.frameFraction()) else 0f
        val celebration = if (finished && crowned.isNotEmpty())
            sin(controls.finishTicks() * .523599f).coerceAtLeast(0f) else 0f
        val puff = when {
            travel.walking && travel.completed > 0 -> estateEase(t, 0f, .72f)
            motion.landed -> estateEase(time, 0f, .49f)
            else -> 1f
        }
        if (puff < 1f) {
            val mark = travel.place(active, dx, dy, 0f)
            val foot = mark.offset + Offset(0f, .72f * mark.radius)
            val radius = mark.radius * (.69f + .63f * puff)
            drawOval(estateCream.copy(1f - puff), foot - Offset(radius, .245f * radius),
                Size(2f * radius, .49f * radius), style = Stroke(.031f * u))
            for (i in -1..1 step 2) {
                drawCircle(StarGold.copy(1f - puff), .046f * u,
                    foot + Offset(i * radius, -u * (.08f + .15f * puff)))
            }
        }
        val still = EstatePace()
        for (order in 1..positions.size) {
            val p = (order + active) % positions.size
            val place = travel.place(p, dx, dy, t)
            val r = place.radius
            val highlighted = p in crowned
            val pose = when {
                finished -> if (highlighted) EstatePace(wave = celebration) else still
                p != active -> still
                travel.walking -> travel.pace(t)
                motion.landed && time < 1f -> travel.landing(time)
                motion.opening >= 0 && time < 1f -> EstatePace(wave = sin(time * 3.14159f))
                else -> still
            }
            val hop = minOf(pose.airborne * .146f * u, (place.offset.y - 1.18f * r).coerceAtLeast(0f))
            estateSprite(place.offset, r) { plinth(highlighted, pose.airborne) }
            val point = place.offset - Offset(0f, hop)
            estateSprite(point, r) { pawn(p, highlighted, pose, onBase = false) }
            if (highlighted && celebration > .01f) {
                for (i in -1..1 step 2) {
                    val sparkle = point + Offset(i * .84f, -.42f - .27f * celebration) * r
                    estateSprite(sparkle, r * .25f * celebration) { coin(0f, 0f, 1f) }
                }
            }
        }
        val payment = motion.payment
        val paid = payment.progress.value
        if (paid < 1f && (payment.payee >= 0 || payment.purchase)) {
            val site = EstateTravel.center(payment.site, dx, dy) -
                Offset(u * .20f * travel.shopShift(payment.site, t), 0f)
            val a = if (payment.purchase) accounts.at(active) ?: return@Canvas else site
            val b = if (payment.payee >= 0) accounts.at(payment.payee) ?: return@Canvas else site
            for (i in 0..2) {
                val progress = ((paid - .095f * i) * 1.24f).coerceIn(0f, 1f)
                if (progress <= 0f || progress >= 1f) continue
                val arc = sin(progress * 3.14159f)
                val point = a + (b - a) * progress
                val lift = minOf(.57f * u * arc, (point.y - .16f * u).coerceAtLeast(0f))
                val r = u * .142f * sin(3.14159f * progress).coerceAtLeast(0f)
                estateSprite(point - Offset(0f, lift), r) {
                    val face = .27f + .73f * abs(cos(progress * 9.425f))
                    scope.withTransform({ scale(face, 1f, Offset.Zero) }) { coin(0f, 0f, 1f) }
                }
            }
        }
    }
}

@Composable
private fun EstateLedgerHeader(
    g: EstateGame, controls: OrbitControls, accounts: EstateAccounts, crowned: List<Int>, modifier: Modifier
) {
    val count = g.players.size
    val region = g.region
    BoxWithConstraints(modifier.padding(2.dp).clip(RoundedCornerShape(12.dp))
        .clickable(enabled = g.canInspect, role = Role.Button, onClickLabel = "打开账本") { controls.change { g.inspect(-1) } }) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { estateLandscape(region) }
        val cramped = maxHeight < 112.dp
        val shortRows = count > 2 && maxHeight < 127.dp
        if (g.phase == SETUP) {
            Column(Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(10.dp))
                .background(estateWine.copy(.86f)).padding(horizontal = 4.dp, vertical = 2.dp),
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
                .background(estateWine).border(1.dp, StarGold, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(if (wide) 30.dp else 17.dp)) {
                    estateSprite(center, size.minDimension * .41f) { coin(0f, 0f, 1f) }
                }
                EstateFit(g.progressText, estateCream, Modifier.weight(1f).padding(start = 4.dp), if (wide) 21 else 15, TextAlign.Start)
                if (g.canInspect) EstateFit("账本 ›", estateInk,
                    Modifier.width(if (wide) 76.dp else 47.dp).background(StarGold, RoundedCornerShape(6.dp)),
                    if (wide) 17 else 12)
            }
            Spacer(Modifier.height(3.dp))
            for (row in 0 until (count + 1) / 2) {
                Row(Modifier.fillMaxWidth().weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (col in 0..1) {
                        val p = row * 2 + col
                        if (p < count) {
                            val funds = g.players[p].cash
                            val highlighted = p in crowned
                            val height = if (wide) 72.dp else if (count > 2 && cramped) 27.dp else 46.dp
                            Row(Modifier.weight(1f).heightIn(max = height).clip(RoundedCornerShape(8.dp))
                                .background(estateCream)
                                .border(if (highlighted) 2.dp else 1.dp, estateNames[p], RoundedCornerShape(8.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(if (wide) 46.dp else if (cramped) 19.dp else 27.dp)
                                    .onPlaced { accounts.faces[p] = it }) {
                                    estateSprite(center, size.minDimension * .46f) { pawn(p, highlighted) }
                                }
                                Column(Modifier.weight(1f)) {
                                    EstateFit("${g.name(p)}  $funds 元", estateNames[p], Modifier.fillMaxWidth(),
                                        if (wide) 20 else if (shortRows && !cramped) 12 else 14)
                                    if (height > 30.dp) {
                                        val assets = if (wide) "总资产 ${g.wealth(p)} · ${g.shops(p)} 家店" else "总资产 ${g.wealth(p)}"
                                        EstateFit(assets, estateInk, Modifier.fillMaxWidth(),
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
private fun EstatePanel(
    g: EstateGame, controls: OrbitControls, motion: EstateMotion, modifier: Modifier,
    showAhead: Boolean = false, compact: Boolean = false
) {
    val phase = g.phase
    val inspected = g.inspection
    val wide = LocalEstateWide.current
    key(g.round, g.active, phase, inspected) {
        val scroll = rememberScrollState()
        Column(modifier.clip(RoundedCornerShape(14.dp)).background(estateCream)
            .border(1.5.dp, Color(0xFFBF8A5F), RoundedCornerShape(14.dp)).drawBehind {
                // Pin holes along the edges of the paper receipt.
                val edge = if (wide) 6.dp.toPx() else 3.5.dp.toPx()
                var y = 17.dp.toPx()
                while (y < size.height - 8.dp.toPx()) {
                    drawCircle(estateWine.copy(.42f), edge * .31f, Offset(edge, y))
                    drawCircle(estateWine.copy(.42f), edge * .31f, Offset(size.width - edge, y))
                    y += if (wide) 16.dp.toPx() else 12.dp.toPx()
                }
            }
            .orbitScroll(scroll, innerPadding = true).padding(if (wide) 16.dp else if (compact || phase == SETUP) 5.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else if (compact || phase == SETUP) 4.dp else 5.dp)) {
            when {
                inspected != null -> OrbitReadingText { EstateInspect(g, inspected, controls) }
                phase == SETUP -> EstateSetup(g, controls)
                phase == FINISH -> {
                    EstateLine(if (g.family) "最终排名" else if (g.fulfilled) "目标达成！" else "挑战结束",
                        estateAccent, true)
                    EstateLine(g.summary)
                }
                g.canClaim -> EstateReceipt(compact, next = {
                    EstateButton("通关结算", Modifier.fillMaxWidth()) { controls.change { g.finishTurn(phase) } }
                }) {
                    EstateLine("目标达成！", estateAccent, true)
                    EstateLine(g.progressText)
                    if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateSky)
                    EstateLine("总资产 ${g.wealth(0)} 元", estateMint)
                }
                else -> {
                    val person = g.current
                    if (!compact || phase != OFFER) Row(Modifier.fillMaxWidth().background(Color(0xFFD1F0D4), RoundedCornerShape(7.dp))
                        .border(1.dp, Color(0xFF8AC2A4), RoundedCornerShape(7.dp)).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Canvas(Modifier.size(if (wide) 26.dp else 19.dp)) {
                            estateSprite(center, size.minDimension * .42f) { coin(0f, 0f, 1f) }
                        }
                        EstateFit("${g.name(g.active)} · 现金 ${person.cash} 元", estateNames[g.active],
                            Modifier.weight(1f), if (wide) 21 else 15, TextAlign.Start)
                    }
                    when (phase) {
                        WAIT -> {
                            if (g.family) EstateLine("请把设备交给 ${g.name(g.active)}。", estateAccent)
                            EstateLine("点右上角「答题领卡」", estateAccent)
                            EstateLine("答对得 3 张卡和 $ESTATE_HAND_CASH 元", estateMint)
                            EstateLine(g.trip.title)
                            if (g.canBuyOut) EstateLine("可付租后收购电脑的店。", estateMint)
                            if (g.previous.isNotEmpty()) EstateLine(g.previous, estateMint)
                            else if (g.stage == 1 && g.round == 1)
                                EstateLine("选 1 走到面包店，再点「买店」。", estateSky)
                            else EstateLine("顺时针走，点格子看详情。", estateSky)
                            if (!wide) EstateLine(g.region.specialty, estateSky)
                        }
                        CHOOSE -> EstatePlay(g, controls, motion, compact)
                        THINK, WALK -> {
                            EstateTicket(g, controls, compact)
                            if (phase == THINK) EstateLine(g.preview().preview)
                            else {
                                EstateLine("前方 · ${g.tiles[(person.position + g.remaining) % ESTATE_STOPS].title}，还剩 ${g.remaining} 步")
                                if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateMint)
                            }
                        }
                        OFFER -> EstateOffer(g, controls, compact)
                        REVIEW -> EstateReceipt(compact && g.human, next = {
                            if (g.human) {
                                val next = when {
                                    g.active == g.players.lastIndex && g.round == g.turns -> "查看排名"
                                    g.family -> "交给${g.name((g.active + 1) % g.players.size)}"
                                    else -> "结束回合"
                                }
                                EstateButton(next, Modifier.fillMaxWidth()) { controls.change { g.finishTurn(REVIEW) } }
                            }
                        }) {
                            EstateLine(g.receipt, estateAccent)
                            val lot = g.lots[person.position]
                            if (lot.owner == g.active) EstateLine("店值 ${g.storeValue(person.position)} 元 · 租金 ${g.rent(person.position)} 元")
                            EstateLine("总资产 ${g.wealth(g.active)} 元", estateMint)
                        }
                        FINISH, SETUP -> Unit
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
private fun EstateLine(text: String, tint: Color = estateInk, heading: Boolean = false) {
    val wide = LocalEstateWide.current
    val font = if (heading) (if (wide) 21 else 15) else if (wide) 17 else 13
    BasicText(text, style = TextStyle(
        color = tint, fontSize = font.sp, lineHeight = (if (wide) font + 7 else if (heading) 21 else 18).sp,
        lineBreak = LineBreak.Heading,
        fontWeight = if (heading) FontWeight.Bold else if (tint == estateSky) FontWeight.Normal else FontWeight.Medium
    ))
}

private data class EstateNearbyShop(val steps: Int, val tile: EstateTile, val price: String)

// This is a view of the board only. The same three shops are shown before and
// after dealing, regardless of which ones the child can reach with these cards.
private fun EstateGame.upcomingShops(): List<EstateNearbyShop> = buildList {
    for (steps in 1 until ESTATE_STOPS) {
        val index = (current.position + steps) % ESTATE_STOPS
        if (!tiles[index].shop) continue
        val q = quote(index, crossed = index < current.position)
        val price = when {
            q.settles -> "达标结算"
            q.owner < 0 -> "买店 ${q.price} 元"
            q.owner != active -> if (current.pass) "用券免租" else "租金 ${q.rent} 元"
            q.hasOffer -> "升级 ${q.price} 元"
            else -> "回店 +15 元"
        }
        add(EstateNearbyShop(steps, q.tile, price))
        if (size == 3) break
    }
}

@Composable
private fun EstateAhead(shops: List<EstateNearbyShop>) {
    Column(Modifier.fillMaxWidth().background(Color(0xFFFFFCED), RoundedCornerShape(9.dp))
        .border(1.dp, Color(0xFFDDB27A), RoundedCornerShape(9.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EstateLine("前方的店铺", estateAccent, true)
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
    Column(Modifier.fillMaxWidth().background(Color(0xFFFFFCED), RoundedCornerShape(9.dp))
        .border(1.dp, Color(0xFFDDB27A), RoundedCornerShape(9.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EstateLine("${g.name(p)}的店铺 · ${own.size} 家", estateNames[p], true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EstateTile.entries.filter { it.shop }.forEach { tile ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(53.dp)) {
                        estateSprite(center, size.minDimension * .48f) { icon(tile) }
                    }
                    EstateFit("${tile.title} ×${own.count { it == tile }}", estateInk, Modifier.fillMaxWidth(), 15)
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
private fun EstatePrint(n: Int, chosen: Boolean, modifier: Modifier, turn: () -> Float = { 1f }) {
    val wide = LocalEstateWide.current
    val shape = RoundedCornerShape(8.dp)
    val color = if (chosen) estateAccent else estateMint
    Box(modifier.clip(shape).drawWithContent {
        if (turn() < .50f) {
            drawRect(estateMint)
            val u = size.minDimension
            val pad = .062f * u
            drawRoundRect(StarGold, Offset(pad, pad), Size(size.width - 2 * pad, size.height - 2 * pad),
                androidx.compose.ui.geometry.CornerRadius(.09f * u), style = Stroke(.033f * u))
            estateSprite(center, .276f * u) { coin(0f, 0f, 1f) }
            for (i in -1..1 step 2) drawCircle(estateCream, .042f * u,
                center + Offset(i * size.width * .34f, 0f))
        } else drawContent()
    }.background(if (chosen) StarGold else Color(0xFFFFFDF4))
        .border(if (chosen) 2.5.dp else 1.5.dp, color, shape)
        .drawBehind {
            val u = size.minDimension
            repeat(2) { i ->
                val x = size.width * (.155f + i * .69f)
                repeat(5) { j ->
                    drawCircle(color.copy(.60f), .023f * u, Offset(x, size.height * (.30f + j * .10f)))
                }
            }
            drawCircle(estateCream, .081f * u, Offset(0f, center.y))
            drawCircle(estateCream, .081f * u, Offset(size.width, center.y))
        }, contentAlignment = Alignment.Center) {
        EstateLabels(1.25f) {
            Text("$n", fontWeight = FontWeight.Black, fontSize = if (wide) 34.sp else 24.sp,
                color = if (chosen) estateInk else estateMint, modifier = Modifier.clearAndSetSemantics { })
            if (chosen) Text("✓", Modifier.align(Alignment.TopEnd).padding(end = 5.dp).clearAndSetSemantics { },
                color = estateInk, fontWeight = FontWeight.Bold, fontSize = 10.sp)
        }
    }
}

/** The same printed tickets leave their slots, collect into the selected equation
 * and travel above the stops. The non-interactive ticket never replaces a button. */
@Composable
private fun EstateTicket(g: EstateGame, controls: OrbitControls, compact: Boolean) {
    val move = g.move
    val pair = move.second != 0
    val lead = if (move.minus) maxOf(move.first, move.second) else move.first
    val human = g.human
    val walking = g.phase == WALK
    val done = if (walking) move.steps - g.remaining else 0
    val timer = g.timer
    val ticks = g.travelTicks
    val wide = LocalEstateWide.current
    val caption = (if (human) "出发 · " else "电脑选卡 · ") + move.expression
    fun travel() = if (walking) done + estateFraction(timer, ticks, controls.frameFraction()) else 0f
    fun gather() = if (human && done == 0) estateEase(travel(), 0f, .86f) else 1f
    BoxWithConstraints(Modifier.fillMaxWidth().height(if (wide) 78.dp else 48.dp)
        .clearAndSetSemantics { contentDescription = caption }) {
        // The ticket starts where the selected cards were before the walk.
        val card = if (compact && human) (maxWidth - 20.dp) / 5 else (maxWidth - 10.dp) / 3
        val gap = 5.dp
        val width = maxWidth
        val height = maxHeight
        for ((order, n) in g.hand.withIndex()) {
            val picked = n == move.first || n == move.second
            val x = (card + gap) * order
            val target = when {
                !pair -> .30f
                n == lead -> .124f
                else -> .437f
            }
            val delta = width * target - x - card * .5f
            if (picked || human && done == 0) {
                EstatePrint(n, picked, Modifier.offset(x).width(card).fillMaxHeight().graphicsLayer {
                    val t = gather()
                    val scale = 1f - t * (if (picked) .42f else .76f)
                    scaleX = scale
                    scaleY = scale
                    alpha = if (picked) 1f else 1f - t
                    translationX = if (picked) delta.toPx() * t else 0f
                    translationY = height.toPx() * (if (picked) -.11f else .30f) * t
                })
            }
        }
        if (pair) EstateFit(if (move.minus) "−" else "+", estateInk,
            Modifier.offset(width * .22f).width(width * .12f).height(height * .77f)
                .graphicsLayer { alpha = gather() }, if (wide) 24 else 18)
        val total = if (pair) "= ${move.steps} 步" else "步"
        EstateFit(total, estateAccent, Modifier.offset(width * (if (pair) .54f else .407f))
            .width(width * .445f).height(height * .77f).graphicsLayer { alpha = gather() },
            if (wide) 24 else 18, if (pair) TextAlign.Center else TextAlign.Start)
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth(.94f).fillMaxHeight(.2f)) {
            val alpha = gather()
            val r = minOf(size.width / (move.steps + 1f) * .23f, size.height * .32f)
            val step = (size.width - 2f * r) / move.steps.coerceAtLeast(1)
            val start = Offset(r, center.y)
            val current = start + Offset(step * travel(), 0f)
            drawLine(estateMint.copy(alpha * .52f), start, Offset(size.width - r, center.y), r * .78f)
            drawLine(estateMint.copy(alpha), start, current, r * 1.1f)
            for (i in 0..move.steps) drawCircle(estateMint.copy(alpha), r * .73f, start + Offset(i * step, 0f))
            drawCircle(estateWine.copy(alpha), r * 1.48f, current)
            drawCircle(StarGold.copy(alpha), r, current)
        }
    }
}

private class EstateSelection(var chosen: Boolean)

@Composable
private fun EstateReceipt(compact: Boolean, next: @Composable () -> Unit, details: @Composable () -> Unit) {
    if (compact) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { details() }
            Box(Modifier.width(96.dp)) { next() }
        }
    } else {
        details()
        next()
    }
}

@Composable
private fun RowScope.EstateDeparture(g: EstateGame, controls: OrbitControls) {
    val move = g.move
    if (move.second != 0) {
        EstateButton(if (move.minus) "改加" else "改减", Modifier.weight(1f), primary = false) {
            controls.change { g.switchOperator() }
        }
    } else EstateFit("选两张可加减", estateSky, Modifier.weight(1f), if (LocalEstateWide.current) 16 else 13)
    EstateButton("出发", Modifier.weight(1f)) { controls.change { g.depart() } }
}

@Composable
private fun EstatePlay(g: EstateGame, controls: OrbitControls, motion: EstateMotion, compact: Boolean) {
    val move = g.move
    val wide = LocalEstateWide.current
    val seen = remember(motion) { EstateSelection(move.first != 0) }
    if (move.first != 0) SideEffect { seen.chosen = true }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        for ((order, n) in g.hand.withIndex()) {
            val chosen = n == move.first || n == move.second
            val was = remember(n) { EstateSelection(chosen) }
            val press = remember(n, chosen) { Animatable(if (chosen != was.chosen) 0f else 1f) }
            SideEffect { was.chosen = chosen }
            runEstateEffect(press, 175, controls.paused)
            fun turn(): Float = if (!motion.dealing || seen.chosen || move.first != 0) 1f
                else estateEase(motion.progress.value, .074f * order, .76f + .074f * order)
            // Only the printed face turns. Even the narrowest frame has the full
            // stationary hit area. A quick selection exposes the whole hand at once.
            Box(Modifier.weight(1f).heightIn(min = if (wide) 78.dp else 48.dp)
                .semantics { contentDescription = "$n 步卡"; selected = chosen }
                .clickable(role = Role.Checkbox) { controls.change { g.select(n) } },
                contentAlignment = Alignment.Center) {
                EstatePrint(n, chosen, Modifier.matchParentSize().graphicsLayer {
                    val t = turn()
                    val push = sin(press.value * 3.141593f)
                    cameraDistance = 14f * density
                    rotationY = if (t < .5f) 176f * t else 176f * (t - 1f)
                    rotationZ = (1f - t) * (order - 1) * 7f + (order - 1) * push * 3.8f
                    scaleX = 1f - .075f * push
                    scaleY = 1f - .128f * push
                    translationY = -size.height * (.046f * push + .078f * sin(3.141593f * t))
                }, ::turn)
            }
        }
        // Reserve the two action slots from the start. Selecting a card must
        // never slide Depart under the finger that just selected it.
        if (compact) {
            if (move.first != 0) EstateDeparture(g, controls) else {
                EstateFit("选一两张", estateSky, Modifier.weight(1f), 13)
                EstateFit("再出发", estateSky, Modifier.weight(1f), 13)
            }
        }
    }
    if (move.first == 0) {
        if (g.stage == 1 && g.round == 1 && 1 in g.hand) {
            EstateLine("试试点 1，再点「出发」。", estateAccent)
            EstateLine("金色格子是你会停下的地方。", estateSky)
        } else {
            EstateLine("选一两张卡，看金色格子。", estateAccent)
            EstateLine("两张能加减，点已选卡取消。", estateSky)
        }
    } else {
        val q = g.preview()
        EstateLine("${move.expression} · ${q.preview}", if (q.hasOffer && !q.affordable) estateRose else estateAccent)
        if (!compact) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            EstateDeparture(g, controls)
        }
    }
}

@Composable
private fun EstateOffer(g: EstateGame, controls: OrbitControls, compact: Boolean) {
    val q = g.quote(g.current.position, paidRent = true)
    if (compact) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            EstatePurchase(g, controls, q, Modifier.width(96.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EstatePrice(g, q)
                EstateLine("路过即结束回合", estateSky)
            }
        }
    } else {
        EstatePrice(g, q)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            EstatePurchase(g, controls, q, Modifier.weight(1f))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(if (LocalEstateWide.current) 82.dp else 48.dp)) {
                    estateSprite(center, size.minDimension * .48f) { icon(q.tile) }
                }
                EstateFit("路过即结束回合", estateSky, Modifier.fillMaxWidth(), if (LocalEstateWide.current) 15 else 12)
            }
        }
    }
}

@Composable
private fun EstatePrice(g: EstateGame, q: EstateQuote) {
    val cash = g.current.cash
    if (g.receipt.isNotEmpty()) EstateLine(g.receipt.removeSuffix(" · "), estateMint)
    EstateLine("${q.tile.title} · ${q.action} ${q.price} 元", estateAccent)
    val increase = if (q.buyout) g.storeValue(q.index) else q.tile.price + 5
    val linked = g.types(g.active).count { it == q.tile } + (if (q.level == 0 || q.buyout) 1 else 0) >= 2
    val rent = q.tile.rent * (if (q.buyout) q.level else q.level + 1) + if (linked) g.chainExtra else 0
    EstateLine("店值 +$increase · 租金 $rent 元")
    if (q.affordable) EstateLine("剩余 $cash − ${q.price} = ${cash - q.price} 元", estateMint)
    else EstateLine("现金 $cash 元，还差 ${q.price - cash} 元", estateRose)
}

// Keep both decisions opposite Depart, even when the receipt is only two buttons high.
@Composable
private fun EstatePurchase(g: EstateGame, controls: OrbitControls, q: EstateQuote, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (q.affordable) {
            val action = if (q.level > 0 && !q.buyout) "升级" else q.action
            EstateButton(action, Modifier.fillMaxWidth()) { controls.change { g.invest() } }
        }
        EstateButton("路过", Modifier.fillMaxWidth(), primary = !q.affordable) {
            controls.change { g.finishTurn(OFFER) }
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
            EstateFit(if (selected) "✓ $label" else label, if (selected) estateInk else Color.White, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EstateInspect(g: EstateGame, index: Int, controls: OrbitControls) {
    EstateButton("返回棋盘", Modifier.fillMaxWidth(), primary = false) {
        controls.change { if (g.inspection == index) g.cancel() }
    }
    if (index == -1) {
        EstateLine("总资产 = 现金 + 店值", estateAccent)
        for (i in g.players.indices.sortedByDescending { g.wealth(it) }) {
            EstateLine("${g.name(i)} · ${g.wealth(i)} 元", estateNames[i], true)
            EstateLine("现金 ${g.players[i].cash} · 店值 ${g.capital(i)}")
            EstateLine("${g.shops(i)} 家 · ${g.stars(i)} 星 · 已走 ${g.players[i].laps} 圈")
        }
        EstateLine(g.region.specialty, estateSky)
    } else {
        val isLanding = g.phase == CHOOSE && !g.canClaim && g.move.steps > 0 && g.preview().index == index
        val q = if (isLanding) g.preview() else g.quote(index, paidRent = g.phase == OFFER && index == g.current.position)
        val tile = q.tile
        EstateLine("${tile.title} · 第 ${index + 1} 格", estateAccent, true)
        if (tile.shop) {
            EstateLine(if (q.owner < 0) "尚未开店" else "店主 ${g.name(q.owner)} · ${q.level} 星")
            EstateLine("每星原价 ${tile.price} 元 · 租金 ${tile.rent} 元")
            if (q.owner >= 0) EstateLine("店值 ${g.storeValue(index)} 元 · 租金 ${q.rent} 元")
            EstateLine("同类两店连锁，每家收租多 ${g.chainExtra} 元。", estateSky)
        } else EstateLine(when (tile) {
            EstateTile.START -> "过站领 ${g.passing(g.active)} 元，停下再加 10 元。"
            EstateTile.MARKET -> "领 10 元，每种店再领 5 元。"
            EstateTile.FUND -> "领现金的十分之一，取整后最低 5 元、最高 25 元。"
            EstateTile.PARADE -> "彩车送 10、15 或 20 元，每轮换一个数。"
            EstateTile.PASS -> "下次到别人店里自动免租。已有券则换 10 元。"
            else -> "下次买店或升级，自动省 ${g.discount} 元。已有券则换 10 元。"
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
