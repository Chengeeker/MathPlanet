package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

internal object ChessWorld : OrbitWorld {
    override val stages = ChessRoutes.all.map { it.mapEntry }
    override val instructions = listOf(
        "答对 1 题得 3 金币。每轮至少答对 1 题才能出战，最多 3 题。剩余金币留到下一轮。",
        "点商店里的动物，再点左边空格上阵，才扣金币。点自己的动物能换位或送回。靠中线是前排，通常先挨打。",
        "同族两种动物上阵能激活羁绊，互相加强。同种动物能升星。买第 3 只，点亮框升到 2 星。3 只同种 2 星能升到 3 星。",
        "点出战自动对战。每轮都打赢右边的对手就过关。每轮回满生命，双数轮先选装备。首次落败，护符自动生效，双方回满再战。",
        "点图鉴查站位、关卡效果和技能。每局阵容独立，图鉴保留已招募的最高星级和击败过的首领。"
    )
    override fun start(stage: Int, seed: Long, profile: String) = ChessGame(stage, seed, profile)
    override fun load(stage: Int, input: BattleReader) = ChessGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        ChessBoard(game as ChessGame, controls)
    }
}

private val paper = Color(0xFFFFF4D9)
private val mintInlay = Color(0xFFA2F5CF)
private val cocoa = Color(0xFF492618)
private val biscuit = Color(0xFFFFDCA1)
private val rounding = RoundedCornerShape(11.dp)

private val ChessClan.printInk: Color get() = when (this) {
    ChessClan.GROVE -> Color(0xFF15513C)
    ChessClan.SUN -> Color(0xFF892D15)
    ChessClan.TIDE -> Color(0xFF144E6A)
    ChessClan.SKY -> Color(0xFF583583)
    ChessClan.ROYAL -> cocoa
}

private fun Modifier.shelf(selected: Boolean = false, dark: Boolean = false) =
    clip(rounding).drawBehind { drawChessShelf(selected, dark) }
        .border(if (selected) 2.dp else 1.dp, if (selected) paper else Color(0xFF955526), rounding)

/** The same screen position switches from Equip to Refresh and from Cancel to
 * Fight. Keep a double tap on the old action from also invoking the new one. */
private class ChessButtonGuard(private val interval: Long) {
    private var availableAt = 0L
    fun allow(): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now < availableAt) return false
        availableAt = now + interval
        return true
    }
}

@Composable
private fun ChessLabel(
    text: String, color: Color, modifier: Modifier = Modifier,
    large: Int = 15, lines: Int = 1, centered: Boolean = false,
    compact: Int = large, secondary: Boolean = false
) {
    val minimum = if (LocalDensity.current.fontScale > 1.5f) 9.5.sp else 11.sp
    val config = LocalConfiguration.current
    val extra = when {
        config.screenWidthDp >= 1150 && config.screenHeightDp >= 640 -> 5
        config.screenWidthDp >= 840 && config.screenHeightDp >= 480 -> 3
        else -> 0
    }
    val limit = if (extra == 0) compact else large + extra
    val weight = if (secondary && extra == 0) FontWeight.Medium else FontWeight.Bold
    val fit = remember(limit, minimum) {
        TextAutoSize.StepBased(minFontSize = minimum, maxFontSize = limit.sp, stepSize = .5.sp)
    }
    BasicText(text, modifier, style = TextStyle(color = color, fontWeight = weight,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start),
        autoSize = fit, maxLines = lines)
}

/** Point the two enamel pennants towards each other from the existing hint rail.
 * They never cover a piece, an empty landing square, or its touch area. */
@Composable
private fun ChessSide(ally: Boolean, modifier: Modifier) {
    val tint = if (ally) Color(0xFF176A60) else Color(0xFF9E382E)
    ChessLabel(if (ally) "我方" else "对手", paper,
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val nose = minOf(.19f * w, .38f * h)
            fun x(v: Float) = if (ally) v else w - v
            val flag = Path().apply {
                moveTo(x(0f), 0f)
                lineTo(x(w - nose), 0f)
                lineTo(x(w), h * .5f)
                lineTo(x(w - nose), h)
                lineTo(x(0f), h)
                close()
            }
            onDrawBehind {
                drawPath(flag, tint)
                drawLine(biscuit, Offset(x(0f), 0f), Offset(x(0f), h), 3.dp.toPx())
            }
        }.padding(start = if (ally) 3.dp else 8.dp, end = if (ally) 8.dp else 3.dp)
            .wrapContentHeight(), large = 13, compact = 12, centered = true)
}

// Four columns with a 15% inset at the two front cells leave 48 dp per target
// on a 228 dp board. Beside it allow 8 dp of space and a 152 dp shop.
// A tall portrait window can still use both full-width panes at once.
internal fun chessStackedShop(width: Int, height: Int) =
    width < 388 || (width < 480 && height >= 520)

// On a narrow screen the shop cards and the landing squares occupy the same pixels.
internal fun ChessGame.shopTouchPage(shelf: Boolean) = Triple(choosing, stock, shelf)

@Composable
private fun ChessBoard(game: ChessGame, controls: OrbitControls) {
    val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
    val storeAction = remember(game, timeout) { ChessButtonGuard(timeout) }
    var showBook by remember(game) { mutableStateOf(false) }
    var details by remember(game) { mutableStateOf<ChessPiece?>(null) }
    var sellSlot by remember(game) { mutableIntStateOf(-1) }
    fun open(piece: ChessPiece?) {
        if (game.result == OrbitResult.PLAYING && !game.running && !controls.paused) {
            controls.audio.tap()
            details = piece
            showBook = true
        }
    }

    // A compact game at 560×230 keeps three full-height rows and stationary buttons.
    // Very tall text or portrait multi-window gets additional scroll space instead.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = chessStackedShop(maxWidth.value.toInt(), maxHeight.value.toInt())
        val narrowArena = !stacked && maxWidth < 480.dp
        val tablet = maxWidth >= 840.dp && maxHeight >= 410.dp
        val title = with(LocalDensity.current) { 17.sp.toDp() }
        val small = with(LocalDensity.current) { 11.sp.toDp() }
        val control = maxOf(if (tablet) 62.dp else 48.dp, title * 1.95f + 8.dp)
        val message = maxOf(if (narrowArena) 38.dp else if (tablet) 34.dp else 21.dp, title * 1.24f)
        // The arena needs three 48 dp touch rows. The shop needs three two-line
        // cards plus one button, not four copies of the full two-line toolbar.
        val shopButton = maxOf(48.dp, with(LocalDensity.current) { 20.sp.toDp() } + 14.dp)
        val cardHeight = maxOf(48.dp, small * 2.5f)
        val minPane = maxOf(144.dp + control + 8.dp, cardHeight * 3 + shopButton + 16.dp) + message
        val paneHeight = maxOf(if (stacked) maxHeight * .54f else maxHeight, minPane)
        val shopWidth = maxOf(if (tablet) (maxWidth * .28f).coerceIn(238.dp, 420.dp)
            else (maxWidth * .255f).coerceIn(152.dp, 260.dp),
            minOf(maxWidth * .36f, small * 8.9f + 13.dp))
        val scrollShop = stacked && paneHeight + 6.dp + minPane > maxHeight
        // A second press can interrupt a scroll animation. Start the new selection
        // at the board immediately, keeping ordinary drags and same-page taps intact.
        val scroll = if (scrollShop) key(game, game.choosing, game.stock) { rememberScrollState() }
            else rememberScrollState()
        val outer = if (maxHeight < minPane || stacked) Modifier.verticalScroll(scroll) else Modifier
        val scope = rememberCoroutineScope()
        fun showShop(show: Boolean) {
            controls.audio.tap()
            scope.launch { scroll.scrollTo(if (show) scroll.maxValue else 0) }
        }
        val browse: (() -> Unit)? = if (scrollShop) ({ showShop(true) }) else null
        val arenaWidth = if (stacked) maxWidth else maxWidth - shopWidth - 8.dp
        val arena: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val closing = game.result != OrbitResult.PLAYING
                val hint = when {
                    closing -> game.summary
                    scrollShop && game.choosing -> "点「选装备」查看奖励"
                    scrollShop && game.planning && game.deployed == 0 &&
                        game.earned > 0 && game.selected == null -> "点「选动物」，再点左边空格上阵"
                    else -> game.hint
                }
                val width = maxOf(message * 1.95f, small * 2f + 14.dp)
                // Give a long hint the entire rail in narrow multi-window mode.
                val teams = !closing && !game.running &&
                    arenaWidth >= width * 2f + 8.dp + small * (hint.length + 1)
                Row(Modifier.fillMaxWidth().height(message), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val flag = Modifier.fillMaxHeight().width(width)
                    if (teams) ChessSide(true, flag)
                    ChessLabel(hint, if (closing || game.running || game.choosing) StarGold else paper,
                        Modifier.weight(1f).fillMaxHeight().wrapContentHeight(), 15, 2, true,
                        compact = 14, secondary = !game.running && !game.choosing)
                    if (teams) ChessSide(false, flag)
                }
                ChessArena(game, controls, Modifier.weight(1f).fillMaxWidth(), showBook || sellSlot >= 0) { open(it) }
                ChessBar(game, controls, Modifier.fillMaxWidth().height(control),
                    narrow = narrowArena, browse = browse, inspect = { open(it) }, onSale = { controls.audio.tap(); sellSlot = game.origin })
            }
        }
        val store: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth().height(if (scrollShop) shopButton else message),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (scrollShop) BoardButton("回棋盘", primary = false) { showShop(false) }
                    ChessLabel(when {
                        game.visibleFight != null -> "战报"
                        game.choosing -> "选择装备"
                        else -> "动物商店"
                    }, paper, Modifier.weight(1f).fillMaxHeight().drawBehind {
                        for (x in listOf(.13f, .87f)) {
                            val pin = Offset(size.width * x, center.y)
                            val d = size.width * .063f
                            drawLine(StarGold, pin - Offset(d, 0f), pin + Offset(d, 0f), size.height * .055f)
                            drawCircle(StarGold, size.height * .119f, pin)
                        }
                    }.wrapContentHeight(), 15, centered = true, compact = 14)
                }
                when {
                    game.visibleFight != null -> ChessReport(game, controls, Modifier.weight(1f))
                    game.choosing -> ChessRewards(game, controls, storeAction, Modifier.weight(1f))
                    else -> ChessShop(game, controls, storeAction, Modifier.weight(1f))
                }
            }
        }
        if (stacked) {
            val arenaHeight = if (scrollShop) maxOf(paneHeight, maxHeight) else paneHeight
            val storeHeight = if (scrollShop) maxOf(maxHeight, minPane - message + shopButton)
                else maxOf(minPane, maxHeight - paneHeight - 6.dp)
            val pane = if (scrollShop) {
                val taps = remember(game) { OrbitTapGuard() }
                Modifier.orbitTapBoundary(taps) { game.shopTouchPage(scroll.value > scroll.maxValue / 2) }
            } else Modifier
            Column(Modifier.fillMaxSize().then(pane).then(outer), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                arena(Modifier.height(arenaHeight).fillMaxWidth())
                store(Modifier.height(storeHeight).fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxSize().then(outer), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                arena(Modifier.weight(1f).height(paneHeight))
                store(Modifier.width(shopWidth).height(paneHeight))
            }
        }
    }

    if (showBook && !controls.paused && !game.running) {
        ChessJournal(game, details, controls.taps) { controls.audio.tap(); showBook = false }
    }
    val sale = game.party.getOrNull(sellSlot)
    if (sale != null && sellSlot == game.origin && !controls.paused) {
        val expected = sellSlot
        ChessModal("送回${sale.beast.label}？", controls.taps, { sellSlot = -1 }) {
            Text("${sale.name}将离开本局，返还 ${sale.resale} 金币。送回后剩 ${game.coins + sale.resale} 金币。",
                color = SpaceInk, fontSize = 16.sp, lineHeight = 23.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GardenButton("保留", Modifier.weight(1f)) { controls.audio.tap(); sellSlot = -1 }
                GardenButton("确认送回", Modifier.weight(1f), primary = false, enabled = game.canSell) {
                    if (sellSlot == expected && game.focused === sale) controls.change { game.sell(expected) }
                    sellSlot = -1
                }
            }
        }
    }
}

@Composable
private fun ChessBar(
    game: ChessGame, controls: OrbitControls, modifier: Modifier, inspect: (ChessPiece?) -> Unit,
    narrow: Boolean, browse: (() -> Unit)?, onSale: () -> Unit
) {
    val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
    val rightAction = remember(game, timeout) { ChessButtonGuard(timeout) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        val friend = game.focused
        val purchase = game.selected
        val battle = game.visibleFight
        when {
            battle != null -> {
                val beat = game.visibleTicks / ChessFight.TICKS
                val health = if (game.visibleTicks % ChessFight.TICKS < ChessFight.IMPACT)
                    battle.rounds[beat].before else battle.rounds[beat].after
                ChessLabel("我方 ${health.take(6).count { it > 0 }} 只", mintInlay, Modifier.weight(1f), centered = true)
                ChessLabel("对手 ${health.drop(6).count { it > 0 }} 只", Color(0xFFFFBB94),
                    Modifier.weight(1f), centered = true)
                if (game.running) BoardButton(if (game.fast) "恢复原速" else "两倍速", primary = false) {
                    if (rightAction.allow()) controls.change { game.toggleSpeed() }
                }
            }
            friend != null || purchase != null -> {
                BoardButton("能力", primary = false) {
                    inspect(friend ?: purchase?.let(game::offer))
                }
                if (friend != null && game.canSell) {
                    val slot = game.origin
                    BoardButton("送回 +${friend.resale} 金币", Modifier.weight(1f), primary = false) {
                        if (game.origin == slot && game.focused === friend && game.canSell) onSale()
                    }
                } else {
                    ChessLabel(if (friend != null) "保留最后一只" else "余额 ${game.coins} 金币",
                        StarGold, Modifier.weight(1f), lines = 2, centered = true)
                }
                BoardButton("取消", primary = false) {
                    if (rightAction.allow()) controls.change { game.cancel() }
                }
            }
            else -> {
                BoardButton("图鉴", primary = false) { inspect(null) }
                val bonds = game.bonds
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val count = "${game.deployed}/${game.capacity}"
                    val charms = if (game.rescued) 0 else 1
                    ChessLabel(if (narrow) "上阵$count・护符$charms" else "上阵 $count · 护符 $charms",
                        paper, Modifier.fillMaxWidth().weight(1f, fill = false), 13, centered = true)
                    val support = when {
                        narrow && game.tideBlocked -> "无月夜 · 禁疗"
                        narrow && bonds.isNotEmpty() -> bonds.joinToString("、") { it.label } + "族羁绊"
                        narrow && game.ground == ChessGround.MEADOW -> "靠中线是前排"
                        narrow -> "场地 · ${game.ground.label}"
                        game.tideBlocked && bonds.isNotEmpty() -> bonds.joinToString("、") { it.label } + "族生效 · 潮族禁疗"
                        game.tideBlocked -> "无月夜 · 潮族禁疗"
                        bonds.isEmpty() -> "${game.ground.label} · 靠中线是前排"
                        else -> bonds.joinToString("、") { it.label } + "族羁绊已生效"
                    }
                    ChessLabel(support, mintInlay, Modifier.fillMaxWidth().weight(1f, fill = false), 12,
                        centered = true, secondary = true)
                }
                val openShelf = browse != null && (game.choosing || game.deployed == 0 && game.earned > 0)
                if (browse != null && !openShelf && game.planning) {
                    BoardButton("商店", primary = false, onClick = browse)
                }
                val label = when {
                    openShelf -> if (game.choosing) "选装备" else "选动物"
                    game.choosing -> "待装备"
                    game.earned == 0 -> "待答题"
                    game.deployed == 0 -> "待上阵"
                    else -> "出战"
                }
                BoardButton(label, enabled = game.ready || openShelf) {
                    if (rightAction.allow()) {
                        if (openShelf) browse?.invoke() else controls.change { game.deploy() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChessShop(game: ChessGame, controls: OrbitControls, button: ChessButtonGuard, modifier: Modifier) {
    val shelves = game.shelves
    val prior = remember(game) { ChessPrevious(shelves) }
    val changed = remember(shelves) { shelves.indices.filter { shelves[it] != prior.value[it] } }
    SideEffect { prior.value = shelves }
    val reveal = chessProgress(shelves, if (changed.isEmpty()) 0 else 350, controls.paused)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shelves.forEachIndexed { index, beast ->
            val active = game.stock == index
            val piece = game.offer(beast)
            val rank = piece.stars
            val full = rank == 1 && game.deployed >= game.capacity
            val canPay = !full && game.coins >= beast.cost
            val tone = if (canPay || active) cocoa else Color(0xFF675044)
            val muted = beast.healingBlocked(game.ground)
            val subtitle = when {
                full -> if (active) "✓ 已满员" else "本轮已满"
                rank > 1 && muted -> "$rank 星 · 禁疗"
                rank > 1 -> (if (active) "✓ " else "") + "升到 $rank 星"
                active -> if (muted) "✓ 只攻击" else "✓ 已选 · ${beast.trick}"
                muted -> "${beast.clan.label}族 · 禁疗"
                else -> "${beast.clan.label}族 · ${beast.trick}"
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().shelf(active)
                .semantics { selected = active }
                .clickable(role = Role.Button, onClickLabel = if (active) "取消选择" else "选这只动物") {
                    if (game.shelves === shelves) controls.change { game.select(index) }
                }.padding(horizontal = 5.dp)) {
                val small = with(LocalDensity.current) { 13.sp.toDp() }
                val stats = maxWidth >= maxOf(215.dp, small * 13) && maxHeight >= maxOf(95.dp, small * 5)
                val details = stats && maxWidth >= maxOf(250.dp, small * 15) &&
                    maxHeight >= maxOf(148.dp, small * 9)
                Column(Modifier.fillMaxSize().padding(vertical = if (stats) 6.dp else 0.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (stats) 9.dp else 4.dp)) {
                        Canvas(Modifier.fillMaxWidth(if (stats) .36f else .30f).fillMaxHeight(.94f)) {
                            val phase = if (index !in changed) 1f else
                                ((reveal.value - index * .08f) / .84f).coerceIn(0f, 1f)
                            drawChessStock(beast, active, canPay, phase)
                        }
                        Column(Modifier.weight(1f)) {
                            ChessLabel("${beast.label} ${beast.cost}金币", tone,
                                Modifier.fillMaxWidth().weight(1f, fill = false), if (stats) 18 else 15,
                                compact = if (stats) 18 else 14)
                            ChessLabel(subtitle, if (active) cocoa else if (rank > 1) Color(0xFF822D13) else beast.clan.printInk,
                                Modifier.fillMaxWidth().weight(1f, fill = false), if (stats) 15 else 13,
                                compact = if (stats) 15 else 12, secondary = !active && rank == 1)
                            if (stats) {
                                ChessLabel("生命 ${piece.health} · 攻击 ${piece.power}", tone,
                                    Modifier.fillMaxWidth().weight(1f, fill = false), 13)
                            }
                        }
                    }
                    if (details) {
                        ChessLabel(if (muted) "无月夜无法回复，仍可攻击。" else beast.detail,
                            cocoa, Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                                .height(maxOf(48.dp, small * 3)).wrapContentHeight(), 12, 2)
                    }
                }
            }
        }
        val cost = game.rollCost
        key(shelves, cost) {
            BoardButton(if (cost == 0) "免费刷新" else "刷新 −1 金币",
                Modifier.fillMaxWidth(), primary = false, enabled = game.canRefresh) {
                if (game.shelves === shelves && game.rollCost == cost && button.allow()) controls.change { game.refresh() }
            }
        }
    }
}

@Composable
private fun ChessRewards(game: ChessGame, controls: OrbitControls, button: ChessButtonGuard, modifier: Modifier) {
    val choices = game.prizes
    var selectedItem by remember(game, game.wave) { mutableStateOf(choices.singleOrNull()) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (charm in choices) {
            val chosen = selectedItem == charm
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).shelf(chosen)
                .semantics { selected = chosen }.clickable(role = Role.Button) {
                    controls.audio.tap()
                    selectedItem = charm
                }.padding(horizontal = 7.dp, vertical = 3.dp)) {
                val roomForText = maxOf(62.dp, with(LocalDensity.current) { 15.sp.toDp() } * 4.45f)
                val imageHeight = (maxHeight - roomForText).coerceAtMost(136.dp)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    if (imageHeight >= 40.dp) {
                        Canvas(Modifier.fillMaxWidth().height(imageHeight)) { drawChessCharm(charm) }
                    }
                    val label = if (chosen) "✓ ${charm.label}" else charm.label
                    val ink = if (chosen) cocoa else Color(0xFF843512)
                    if (imageHeight >= 12.dp && imageHeight < 40.dp) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.size(34.dp)) { drawChessCharm(charm) }
                            Spacer(Modifier.width(6.dp))
                            ChessLabel(label, ink, large = 16)
                        }
                    } else {
                        ChessLabel(label, ink, Modifier.fillMaxWidth().weight(1f, fill = false), 16, centered = true)
                    }
                    ChessLabel(charm.effect, cocoa,
                        Modifier.fillMaxWidth().weight(2f, fill = false), 13, lines = 2, centered = true)
                }
            }
        }
        val item = selectedItem
        key(item) {
            BoardButton("确认装备", Modifier.fillMaxWidth(), enabled = item != null) {
                if (item != null && selectedItem == item && game.prizes === choices && button.allow())
                    controls.change { game.equip(item) }
            }
        }
    }
}

@Composable
private fun ChessReport(game: ChessGame, controls: OrbitControls, modifier: Modifier) {
    val fight = game.visibleFight ?: return
    val ticks = game.visibleTicks
    val fast = game.fast
    val closing = game.result != OrbitResult.PLAYING
    val beat = fight.rounds[ticks / ChessFight.TICKS]
    val exchange = remember(beat) { ChessExchange(fight, beat) }
    fun frame() = if (closing) ChessFight.TICKS.toFloat() else chessFrame(ticks, fast, controls.frameFraction())
    val dealt = beat.strikes.filterNot { it.healing }.filter { it.from < 6 }.sumOf { it.amount }
    val taken = beat.strikes.filterNot { it.healing }.filter { it.from >= 6 }.sumOf { it.amount }
    val hit = ticks % ChessFight.TICKS >= ChessFight.IMPACT
    val chief = (6..11).firstOrNull { beat.before[it] > 0 && fight.pieces[it]?.beast?.royal == true }
    Column(modifier.fillMaxWidth().shelf(dark = true).padding(9.dp),
        verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
        ChessLabel("${game.ground.label} · ${if (closing) "对战结束" else "自动战斗"}",
            StarGold, Modifier.fillMaxWidth(), 14, centered = true)
        if (chief != null) {
            val boss = checkNotNull(fight.pieces[chief]).beast
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                drawChessBeast(boss, center, size.minDimension * .88f, motion = exchange.pose(chief, frame()))
            }
            ChessLabel(boss.label + " · " + boss.trick, paper, Modifier.fillMaxWidth(), 13, centered = true)
        } else {
            // Keep the same actor from wind-up to impact. The figures below still
            // total the whole team, including multiple attacks and counters.
            val action = remember(beat) {
                val moves = beat.strikes.filter { it.from < 6 }
                moves.firstOrNull { it.healing && it.from != it.to } ?:
                    moves.filter { it.attack }.maxBy { it.amount }
            }
            val actor = checkNotNull(fight.pieces[action.from]).beast
            val target = checkNotNull(fight.pieces[action.to]).beast.label
            val detail = when {
                action.healing && !hit -> "治疗$target"
                action.healing -> "$target +${action.amount} 生命"
                !hit -> "瞄准$target"
                else -> "击中$target ${action.amount}点"
            }
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                drawChessBeast(actor, center, size.minDimension * .88f, motion = exchange.pose(action.from, frame()))
            }
            ChessLabel("我方${actor.label}", paper, Modifier.fillMaxWidth(), 14, centered = true)
            ChessLabel(detail, if (action.healing) mintInlay else Color.White, Modifier.fillMaxWidth(), 13, centered = true)
        }
        Column {
            ChessLabel(if (hit) "我方打出 $dealt 点" else "我方蓄力中", mintInlay, Modifier.fillMaxWidth(), 14, centered = true)
            ChessLabel(if (hit) "对手打出 $taken 点" else "对手蓄力中", biscuit,
                Modifier.fillMaxWidth(), 14, centered = true)
        }
    }
}

@Composable
private fun ChessModal(title: String, taps: OrbitTapGuard, close: () -> Unit,
                       body: @Composable ColumnScope.() -> Unit) {
    val height = (LocalConfiguration.current.screenHeightDp.dp - 24.dp).coerceAtLeast(162.dp)
    val page = remember(title) { Any() }
    BoardDialog(onDismissRequest = close) {
        Column(Modifier.orbitTapBoundary(taps) { page }
            .widthIn(max = 590.dp).fillMaxWidth(.94f).heightIn(max = height)
            .gardenSurface()
            .padding(horizontal = 16.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, color = SpaceInk, fontSize = 19.sp,
                    lineHeight = 24.sp, fontWeight = FontWeight.Black)
                GardenButton("关闭", primary = false, onClick = close)
            }
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().orbitScroll(rememberScrollState(), light = true)
                .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(11.dp), content = body)
        }
    }
}

@Composable
private fun ChessJournal(game: ChessGame, detail: ChessPiece?, taps: OrbitTapGuard, close: () -> Unit) {
    val discovered = ChessBeast.entries.count { game.rank(it) > 0 }
    ChessModal(detail?.name ?: "动物图鉴 · $discovered/${ChessBeast.entries.size}", taps, close) {
        OrbitReadingText { ChessJournalBody(game, detail) }
    }
}

@Composable
private fun ChessJournalBody(game: ChessGame, detail: ChessPiece?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        if (detail != null) JournalEntry(detail, game.rank(detail.beast), game.ground)
        Text("${game.ground.label} · ${game.ground.rule}。\n${game.route.hint}", color = SpaceInk,
            fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
        val eclipse = game.ground == ChessGround.ECLIPSE
        if (game.charms.isNotEmpty()) Text(game.charms.joinToString("\n") {
            "${it.label} · " + if (eclipse && it == ChessCharm.DEW) "无月夜无法回复" else it.effect },
            color = SpaceInk, fontSize = 14.sp, lineHeight = 20.sp)
        val active = game.bonds
        Text("同族不同种，至少两种组成羁绊。无月夜和决胜拍无法回复。\n" +
            ChessClan.entries.filterNot { it == ChessClan.ROYAL }.joinToString("\n") {
                (if (it in active) "✓ " else "") + it.label + "族 · " +
                    if (eclipse && it == ChessClan.TIDE) "无月夜无法回复" else it.effect
            }, color = SpaceInk, fontSize = 14.sp, lineHeight = 21.sp)
        Text("通常先找同一行前排，再找后排。前 12 拍可恢复已损失的生命，之后双方逐拍流失生命。同时倒下也算守住。" +
            "每局首次落败时，护符自动生效，双方回满生命，再给你 3 次答题机会。",
            color = SpaceInk, fontSize = 14.sp, lineHeight = 21.sp)
        Text("松果谷可招募林、焰两族，鲸歌湾加入潮族，逐风峰和特别挑战开放四族。图鉴记录招募和首领战绩。",
            color = SpaceInk, fontSize = 14.sp, lineHeight = 21.sp)
        for (beast in ChessBeast.entries) if (beast != detail?.beast) {
            JournalEntry(ChessPiece(beast), game.rank(beast), game.ground)
        }
    }
}

@Composable
private fun JournalEntry(piece: ChessPiece, rank: Int, ground: ChessGround) {
    val beast = piece.beast
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(61.dp)) {
            drawCircle(beast.clan.tint.copy(.58f), size.minDimension * .48f)
            drawChessBeast(beast, center, size.minDimension)
        }
        Column(Modifier.weight(1f)) {
            val mark = when {
                rank > 0 && beast.royal -> "已击败"
                rank > 0 -> "最高 $rank 星"
                beast.royal -> "待挑战"
                else -> "未招募"
            }
            Text("${beast.label} · ${if (beast.royal) "首领" else "${beast.clan.label}族 ${beast.cost} 金币"} · $mark",
                color = SpaceInk, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            val ability = if (beast.healingBlocked(ground)) "无月夜，本轮只能攻击。" else beast.detail
            Text("基础生命 ${piece.health} · 攻击 ${piece.power}\n${beast.trick} · $ability",
                color = cocoa, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}
