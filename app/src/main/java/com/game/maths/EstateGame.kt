package com.game.maths

import com.game.maths.EstateGoal.*
import com.game.maths.EstatePhase.*
import com.game.maths.EstateTile.*
import kotlin.math.abs

internal enum class EstatePhase { SETUP, WAIT, CHOOSE, THINK, WALK, OFFER, REVIEW, FINISH }

internal const val ESTATE_HAND_CASH = 10
private val estateFirstHand = listOf(1, 2, 4)

internal class EstatePlayer {
    var cash = 100
    var position = 0
    var laps = 0
    var coupon = false
    var pass = false
}

internal class EstateLot {
    var owner = -1
    var level = 0
}

/** Card numbers are distinct. Selection order never creates negative steps or a zero-length move. */
internal data class EstateMove(val first: Int, val second: Int = 0, val minus: Boolean = false) {
    val steps get() = if (minus) abs(first - second) else first + second
    val expression get() = when {
        second == 0 -> "$first 步"
        minus -> "${maxOf(first, second)} − ${minOf(first, second)} = $steps 步"
        else -> "$first + $second = $steps 步"
    }

    fun toggle(number: Int) = when (number) {
        first -> EstateMove(second)
        second -> EstateMove(first)
        else -> if (first == 0) EstateMove(number) else EstateMove(first, number, minus)
    }

    fun valid(hand: List<Int>) = (first == 0 && second == 0 && !minus) ||
        (first in hand && first != second && (second in hand || second == 0 && !minus))
}

internal data class EstateQuote(
    val index: Int,
    val tile: EstateTile,
    val owner: Int,
    val level: Int,
    val passIncome: Int,
    val price: Int,
    val affordable: Boolean,
    val rent: Int,
    val buyout: Boolean,
    val message: String,
    val settles: Boolean = false
) {
    val hasOffer get() = price >= 0
    val action get() = when {
        buyout -> "收购"
        level == 0 -> "买店"
        else -> "升级到 ${level + 1} 星"
    }
    val preview get() = if (passIncome > 0) "过站 +$passIncome · $message" else message
}

internal class EstateGame private constructor(override val stage: Int, seed: Long, private val trial: Boolean) : OrbitGame {
    override val cues = GameCues()
    constructor(stage: Int, seed: Long) : this(stage, seed, false)
    val trip = EstateTrips.at(stage)
    val family get() = trip.goal == FAMILY
    override val sharedPractice get() = family
    var turns = trip.turns
        private set
    var region = trip.region
        private set
    val tiles get() = if (family) EstateTrips.familyMap(region).tiles else trip.tiles
    var players = List(trip.rivals + 1) { EstatePlayer() }
        private set
    val lots = List(ESTATE_STOPS) { EstateLot() }
    private val random = BattleRandom(seed)
    var phase = if (family) SETUP else WAIT
        private set
    var active = 0
        private set
    var round = 1
        private set
    var receipt = ""
        private set
    var previous = ""
        private set
    var hand = emptyList<Int>()
        private set
    var move = EstateMove(0)
        private set
    var inspection: Int? = null
        private set
    var timer = 0
        private set
    var remaining = 0
        private set

    val current get() = players[active]
    val human get() = family || active == 0
    val canInspect get() = human && (phase == WAIT || phase == CHOOSE || phase == OFFER || phase == REVIEW)
    val canBuyOut get() = trip.goal == VARIETY || trip.goal == CHAIN
    val hot: EstateTile? get() = if (region == EstateRegion.SKY) EstateTile.entries[1 + (round - 1) % 4] else null
    val discount get() = if (region == EstateRegion.ALPINE) 15 else 10
    val chainExtra get() = if (region == EstateRegion.GROVE) 10 else 5
    val travelTicks get() = if (human) 4 else 3

    override var result = OrbitResult.PLAYING
        private set
    override val running get() = phase == WALK || phase == THINK || phase == REVIEW && !human
    override val reward get() = if (phase == WAIT && inspection == null && !canClaim) "答题领卡 +${ESTATE_HAND_CASH}元" else null
    override val idleLabel get() = when {
        phase == FINISH -> "已结算"
        canClaim -> "目标达成"
        phase == SETUP -> "准备开局"
        inspection != null -> "查看详情中"
        !human -> "电脑回合"
        phase == WALK -> "移动中"
        else -> "本轮已领卡"
    }
    override val status get() = when (phase) {
        SETUP -> "选择人数、轮数和地图"
        FINISH -> "$round/$turns 轮 · ${if (family) "最高" else "总资产"} ${score}元"
        else -> "$round/$turns 轮 · ${name(active)}"
    }
    override val score get() = if (family) players.indices.maxOf(::wealth) else wealth(0)
    override val scoreUnit get() = "元"

    fun name(index: Int): String = if (family) "${index + 1} 号" else when (index) {
        0 -> "你"
        1 -> "小熊"
        2 -> "小狐"
        else -> "小猫"
    }

    fun shops(index: Int) = lots.count { it.owner == index }
    fun stars(index: Int) = lots.sumOf { if (it.owner == index) it.level else 0 }
    fun storeValue(index: Int) = (tiles[index].price + 5) * lots[index].level
    fun capital(index: Int) = lots.indices.sumOf { if (lots[it].owner == index) storeValue(it) else 0 }
    fun wealth(index: Int) = players[index].cash + capital(index)
    fun leaders(): List<Int> {
        val best = players.indices.maxOf(::wealth)
        return players.indices.filter { wealth(it) == best }
    }

    // While playing, the crown shows whose turn it is. At settlement it
    // belongs to the winners, never automatically to the last computer.
    val crowned get() = when {
        phase != FINISH -> listOf(active)
        result == OrbitResult.LOST -> emptyList()
        family -> leaders()
        else -> listOf(0)
    }

    fun types(index: Int) = lots.indices.filter { lots[it].owner == index }.map { tiles[it] }
    fun passing(index: Int) = 25 + stars(index) * 5
    fun rent(index: Int): Int {
        val lot = lots[index]
        if (lot.owner < 0) return 0
        val tile = tiles[index]
        return lot.level * tile.rent + if (types(lot.owner).count { it == tile } > 1) chainExtra else 0
    }

    val progress: Int get() = when (trip.goal) {
        SHOPS, LEAD -> shops(0)
        STARS -> stars(0)
        VARIETY -> types(0).distinct().size
        CHAIN -> types(0).groupingBy { it }.eachCount().values.maxOrNull() ?: 0
        LEVEL -> lots.maxOf { if (it.owner == 0) it.level else 0 }
        LAPS -> players[0].laps
        FAMILY -> round
    }

    val progressText: String get() {
        // Ranking and lap missions have a second condition. The first counter
        // can keep growing beyond its goal while the player works on the other.
        fun tally(n: Int, target: Int, unit: String) = if (n > target) "$n$unit✓" else "$n/$target$unit"
        val goal = "$progress/${trip.target}"
        return when (trip.goal) {
            SHOPS -> "开店 $goal 家"
            STARS -> "店星 $goal 颗"
            VARIETY -> "店铺 $goal 种"
            CHAIN -> "同类 $goal 家"
            LEVEL -> "单店 $goal 星"
            LAPS -> "走完 ${tally(progress, trip.target, "圈")} · 开店 ${tally(shops(0), 2, "家")}"
            LEAD -> "开店 ${tally(progress, trip.target, "家")} · 总资产第 ${1 + players.indices.count { wealth(it) > wealth(0) }}"
            FAMILY -> "比一比总资产"
        }
    }

    val fulfilled get() = progress >= trip.target && when (trip.goal) {
        LAPS -> shops(0) >= 2
        LEAD -> 0 in leaders()
        else -> true
    }

    // Computer players cannot acquire a human shop. Only a wealth ranking
    // can change after the player has fulfilled the displayed objective.
    // WAIT and CHOOSE also cover games saved before early settlement existed.
    val canClaim get() = active == 0 && !family && trip.goal != LEAD &&
        (phase == WAIT || phase == CHOOSE || phase == OFFER || phase == REVIEW) && fulfilled

    val distanceLeft get() = (trip.target * ESTATE_STOPS -
        players[0].laps * ESTATE_STOPS - players[0].position).coerceAtLeast(0)

    /** Before choosing cards, an inspection is a hypothetical landing, not
     * a purchase at the player's current cash balance. No draw is consumed. */
    fun details(index: Int): String {
        if (phase == REVIEW && current.position == index) return "本次 · $receipt"
        // A race can be won by passing the station, before the stop offers
        // an empty shop or an upgrade. Show the actual bonus, never a purchase
        // the settlement screen no longer allows.
        if (canClaim) {
            val event = if (current.position == index) receipt else ""
            return "${event}目标达成，可以结算"
        }
        if (phase == OFFER && current.position == index) return quote(index, paidRent = true).message
        if (current.position == index) return "${name(active)}在这里"
        if (phase != CHOOSE && phase != WAIT) return "本轮已走完"
        val steps = (index - current.position + ESTATE_STOPS) % ESTATE_STOPS
        val known = if (hand.isEmpty() && stage == 1 && round == 1) estateFirstHand else hand
        // Distinct cards, so the longest possible move is 6 + 5. Inspecting a
        // tile should not reshuffle a hidden hand or consume its random stream.
        val reachable = if (known.isEmpty()) steps <= 11 else known.any { a ->
            a == steps || known.any { b -> a != b && (a + b == steps || abs(a - b) == steps) }
        }
        if (!reachable) return "本轮走不到这里"
        val preview = quote(index, crossed = index < current.position, pendingDeal = phase == WAIT).preview
        return when {
            phase == WAIT -> "领卡后若走 $steps 步 · $preview"
            move.steps == steps -> preview
            else -> "走 $steps 步 · $preview"
        }
    }

    override val summary: String get() {
        val ranks = players.indices.sortedByDescending(::wealth).joinToString(" · ") { "${name(it)} ${wealth(it)}元" }
        return when {
            family -> {
                val top = leaders()
                val names = top.joinToString("、") { name(it) }
                "$names${if (top.size > 1) "并列" else "获得"}第一！\n总资产  $ranks"
            }
            else -> "$progressText\n现金 ${players[0].cash} + 店值 ${capital(0)} = ${wealth(0)} 元\n$ranks"
        }
    }

    fun configure(count: Int = players.size, rounds: Int = turns, map: EstateRegion = region) {
        if (phase != SETUP || count !in 2..4 || rounds !in listOf(6, 10, 14)) return
        if (players.size != count) players = List(count) { EstatePlayer() }
        turns = rounds
        region = map
    }

    fun begin() {
        if (phase == SETUP) phase = WAIT
    }

    fun inspect(index: Int) {
        if (!canInspect || index !in -1 until ESTATE_STOPS) return
        inspection = index.takeUnless { inspection == index }
    }

    override fun cancel(): Boolean {
        if (inspection != null) {
            inspection = null
            return true
        }
        if (phase == CHOOSE && move.first != 0) {
            move = EstateMove(0)
            return true
        }
        return false
    }

    override fun earn() {
        if (reward == null) return
        if (hand.isEmpty()) {
            // An untouched v1 checkpoint also benefits from the route check.
            // Never reroll a displayed hand or a race already in progress.
            if (!trial && trip.goal == LAPS && round == 1) random.state = playableSeed(stage, random.state)
            hand = if (stage == 1 && round == 1) estateFirstHand
                else (1..6).shuffled(random).take(3).sorted()
        }
        current.cash += ESTATE_HAND_CASH
        phase = CHOOSE
    }

    fun select(number: Int) {
        if (phase == CHOOSE && inspection == null && !canClaim && number in hand) {
            move = move.toggle(number)
            cues.emit(GameCue.CARD)
        }
    }

    fun switchOperator() {
        if (phase == CHOOSE && inspection == null && move.second != 0) {
            move = move.copy(minus = !move.minus)
            cues.emit(GameCue.CARD)
        }
    }

    /** Reader shared by the preview, opponent planner and the actual arrival transaction. */
    fun quote(index: Int, crossed: Boolean = false, paidRent: Boolean = false, pendingDeal: Boolean = false): EstateQuote {
        val tile = tiles[index]
        val lot = lots[index]
        val passIncome = if (crossed) passing(active) else 0
        val funds = current.cash + passIncome + if (pendingDeal) ESTATE_HAND_CASH else 0
        // Otherwise the computer can take all three lots of one shop type on turn 3
        // and leave the player with seven turns of a mathematically impossible goal.
        val buyout = active == 0 && canBuyOut && lot.owner > 0
        val rent = rent(index)
        val payment = if (lot.owner == active || current.pass || paidRent) 0 else minOf(rent, funds)
        val canInvest = tile.shop && (lot.owner == -1 || lot.owner == active && lot.level < 3)
        // Only a prospective move has crossed=true. A real landing may still
        // need to pay rent, collect a full-shop bonus, or buy its second shop.
        if (crossed && canInvest && active == 0 && trip.goal == LAPS &&
            current.laps + 1 >= trip.target && shops(0) >= 2) {
            return EstateQuote(index, tile, lot.owner, lot.level, passIncome, -1,
                false, rent, false, "${tile.title} · 目标达成，可以结算", settles = true)
        }
        val price = when {
            buyout -> storeValue(index) + 10
            canInvest -> (tile.price - (if (current.coupon) discount else 0) - (if (hot == tile) 10 else 0)).coerceAtLeast(0)
            else -> -1
        }
        val message = when (tile) {
            START -> "停站再领 10 元"
            MARKET -> "集市 +${market()} 元"
            COUPON -> if (current.coupon) "已有券，换 10 元" else "下次买店或升级省 $discount 元"
            PASS -> if (current.pass) "已有券，换 10 元" else "获得免租券"
            PARADE -> "彩车 +${parade()} 元"
            FUND -> "储蓄 +${interest(funds)} 元"
            else -> when {
                canInvest -> "${tile.title} · ${if (lot.level == 0) "买店" else "升级"} $price 元" +
                    if (price > funds) "（差 ${price - funds} 元）" else ""
                lot.owner == active -> "${tile.title}满星 · 奖 15 元"
                buyout -> "${tile.title} · " +
                    (if (paidRent) "" else if (current.pass) "用券免租，" else "付租金 $payment 元，") +
                    if (price <= funds - payment) "可收购 $price 元"
                    else "收购 $price 元（差 ${price - funds + payment} 元）"
                current.pass -> "${tile.title} · 用券免租"
                else -> "${tile.title} · 付${name(lot.owner)} $payment 元"
            }
        }
        return EstateQuote(index, tile, lot.owner, lot.level, passIncome, price,
            price in 0..(funds - payment), rent, buyout, message)
    }

    fun preview(plan: EstateMove = move): EstateQuote {
        val end = current.position + plan.steps
        return quote(end % ESTATE_STOPS, end >= ESTATE_STOPS)
    }

    private fun market() = 10 + types(active).distinct().size * 5
    private fun interest(balance: Int = current.cash) = (balance / 10).coerceIn(5, 25)
    private fun parade() = 10 + (round % 3) * 5

    fun depart() {
        if (phase != CHOOSE || move.steps <= 0 || inspection != null || canClaim) return
        beginWalk()
        cues.emit(GameCue.DEPART)
    }

    private fun beginWalk() {
        phase = WALK
        remaining = move.steps
        timer = travelTicks
        receipt = ""
    }

    private fun arrive() {
        val index = current.position
        val q = quote(index)
        if (q.hasOffer && !q.buyout) {
            phase = OFFER
            if (!human && q.affordable) invest() else {
                cues.emit(GameCue.LAND)
                if (!human) review(q.message)
            }
            return
        }
        val before = current.cash
        when (q.tile) {
            START -> current.cash += 10
            MARKET -> current.cash += market()
            COUPON -> if (current.coupon) current.cash += 10 else current.coupon = true
            PASS -> if (current.pass) current.cash += 10 else current.pass = true
            PARADE -> current.cash += parade()
            FUND -> current.cash += interest()
            else -> when {
                q.owner == active -> current.cash += 15
                current.pass -> {
                    current.pass = false
                    if (q.buyout) receipt += "用券免租 · "
                }
                else -> {
                    val amount = minOf(q.rent, current.cash)
                    current.cash -= amount
                    players[q.owner].cash += amount
                    if (amount > 0) cues.emit(GameCue.RENT)
                    if (q.buyout) receipt += "已付租金 $amount 元 · "
                }
            }
        }
        if (current.cash > before) cues.emit(GameCue.TILL)
        else if (current.cash == before) cues.emit(GameCue.LAND)
        if (q.buyout) {
            phase = OFFER
            return
        }
        review(q.message)
    }

    private fun review(event: String) {
        receipt += event
        phase = REVIEW
        if (!human) timer = 30
    }

    fun invest() {
        if (phase != OFFER || inspection != null || canClaim) return
        val q = quote(current.position, paidRent = true)
        if (!q.affordable) return
        val lot = lots[q.index]
        current.cash -= q.price
        if (q.buyout) players[q.owner].cash += q.price else {
            current.coupon = false
            lot.level++
        }
        lot.owner = active
        cues.emit(GameCue.STORE)
        review("${if (q.buyout) "收购" else ""}${q.tile.title} ${lot.level} 星 · 花 ${q.price} 元")
    }

    /** A stale click from the buy panel must never end the newly opened turn. */
    fun finishTurn(confirmed: EstatePhase) {
        if (inspection != null || !human || phase != confirmed) return
        if (canClaim) {
            phase = FINISH
            result = OrbitResult.WON
            return
        }
        if (phase != REVIEW && phase != OFFER) return
        if (phase == OFFER) receipt += "路过${tiles[current.position].title}"
        next()
    }

    private fun next() {
        previous = "${name(active)} · $receipt"
        receipt = ""
        move = EstateMove(0)
        if (active == players.lastIndex && round == turns) {
            phase = FINISH
            result = if (fulfilled) OrbitResult.WON else OrbitResult.LOST
            return
        }
        if (++active == players.size) {
            active = 0
            round++
            hand = emptyList()
        }
        if (human) {
            phase = WAIT
        } else {
            current.cash += ESTATE_HAND_CASH
            move = opponent()
            phase = THINK
            timer = 14
        }
    }

    fun plans(): List<EstateMove> = buildList {
        for ((i, first) in hand.withIndex()) {
            add(EstateMove(first))
            for (second in hand.drop(i + 1)) {
                add(EstateMove(first, second))
                add(EstateMove(first, second, minus = true))
            }
        }
    }

    private fun opponent(): EstateMove {
        val skill = trip.skill
        return plans().filter {
            when (skill) {
                0 -> it.second == 0
                1 -> !it.minus
                else -> true
            }
        }.maxBy { plan ->
            val q = preview(plan)
            val chain = q.level == 0 && q.tile in types(active)
            val gain = when {
                q.affordable -> 21 + if (chain) 5 else 0
                q.hasOffer -> 0
                q.tile == MARKET -> market()
                q.tile == PARADE -> parade()
                q.tile == FUND -> interest(current.cash + q.passIncome)
                q.tile == START || !q.tile.shop -> 10
                q.owner == active -> 15
                current.pass -> 0
                else -> -q.rent
            }
            gain + plan.steps * skill + q.passIncome + random.nextInt(1, 20 - 5 * skill)
        }
    }

    override fun advance() {
        if (!running || --timer > 0) return
        when (phase) {
            THINK -> beginWalk()
            WALK -> {
                current.position = (current.position + 1) % ESTATE_STOPS
                // A terminal rent, purchase or payout has its own sound. Only
                // intermediate footfalls use the light step cue.
                if (remaining > 1) cues.emit(GameCue.STEP)
                if (current.position == 0) {
                    current.laps++
                    cues.emit(GameCue.TILL)
                    val bonus = passing(active)
                    current.cash += bonus
                    receipt = "过站 +$bonus · "
                }
                if (--remaining > 0) timer = travelTicks else arrive()
            }
            REVIEW -> next()
            else -> Unit
        }
    }

    fun skipComputer(seat: Int, turn: Int) {
        if (human || !running || active != seat || round != turn) return
        // Run the same events as the visible animation. Never skip another player.
        while (running && active == seat && round == turn) advance()
        cues.take() // The skipped sequence is invisible, including its last footfall.
    }

    override fun save(out: BattleWriter) = with(out) {
        writeInt(1)
        writeLong(random.state)
        enum(region)
        writeInt(turns)
        items(players) {
            writeInt(it.cash)
            writeInt(it.position)
            writeInt(it.laps)
            writeBoolean(it.coupon)
            writeBoolean(it.pass)
        }
        for (lot in lots) {
            writeInt(lot.owner)
            writeInt(lot.level)
        }
        enum(phase)
        writeInt(active)
        writeInt(round)
        writeUTF(receipt)
        writeUTF(previous)
        items(hand) { writeInt(it) }
        writeInt(move.first)
        writeInt(move.second)
        writeBoolean(move.minus)
        optional(inspection) { writeInt(it) }
        writeInt(timer)
        writeInt(remaining)
        enum(result)
    }

    companion object {
        /**
         * Accept a race only after a legal sequence has actually reached both
         * goals. A total of 90 possible steps alone says nothing about open
         * shops, rent or what the two opponents buy. The trial uses the real
         * game with a private stream, so it never consumes the player's draws.
         * Keep the original deal whenever the simple route works. Seed 0 is
         * also replayed in the regression for both maps as a bounded fallback.
         */
        private fun playableSeed(stage: Int, seed: Long): Long {
            repeat(8) { attempt ->
                val candidate = seed + attempt
                if (EstateGame(stage, candidate, true).hasRaceRoute()) return candidate
            }
            return 0L
        }

        fun load(stage: Int, input: BattleReader): EstateGame = with(input) {
            require(readInt() == 1)
            // The saved value is the stream at this exact tick, never a new deal.
            val g = EstateGame(stage, readLong())
            g.region = enum()
            g.turns = readInt()
            g.players = items {
                EstatePlayer().apply {
                    cash = readInt().also { require(it in 0..10000) }
                    position = readInt().also { require(it in 0 until ESTATE_STOPS) }
                    laps = readInt().also { require(it in 0..16) }
                    coupon = readBoolean()
                    pass = readBoolean()
                }
            }
            if (g.family) require(g.turns in listOf(6, 10, 14) && g.players.size in 2..4)
            else require(g.turns == g.trip.turns && g.players.size == g.trip.rivals + 1 && g.region == g.trip.region)
            for ((index, lot) in g.lots.withIndex()) {
                lot.owner = readInt()
                lot.level = readInt()
                require(lot.owner == -1 && lot.level == 0 ||
                    g.tiles[index].shop && lot.owner in g.players.indices && lot.level in 1..3)
            }
            g.phase = enum()
            g.active = readInt().also { require(it in g.players.indices) }
            g.round = readInt().also { require(it in 1..g.turns) }
            g.receipt = readUTF().also { require(it.length < 128) }
            g.previous = readUTF().also { require(it.length < 128) }
            g.hand = items { readInt() }
            g.move = EstateMove(readInt(), readInt(), readBoolean())
            g.inspection = optional { readInt() }
            g.timer = readInt()
            g.remaining = readInt()
            g.result = enum()
            require(g.hand.isEmpty() && g.phase in listOf(WAIT, SETUP, FINISH) ||
                g.hand.size == 3 && g.hand.distinct() == g.hand && g.hand.all { it in 1..6 })
            require(g.move.valid(g.hand) && (g.timer in 0..30) && (!g.running || g.timer > 0))
            require(g.phase != SETUP || g.family)
            require(g.phase != THINK || !g.human && g.move.steps > 0)
            require(g.phase !in listOf(CHOOSE, WAIT, OFFER) || g.human)
            require(g.phase != OFFER || g.quote(g.current.position).hasOffer)
            require(if (g.phase == WALK) g.remaining in 1..g.move.steps else g.remaining == 0)
            require(g.inspection == null || g.canInspect && g.inspection!! in -1 until ESTATE_STOPS)
            require((g.phase == FINISH) == (g.result != OrbitResult.PLAYING))
            g
        }
    }

    private fun hasRaceRoute(): Boolean {
        repeat(turns) {
            earn()
            val needShop = shops(0) < 2
            val best = plans().maxBy { plan ->
                val q = preview(plan)
                // Exchange at most one step for an affordable, unoccupied shop.
                2 * plan.steps + if (needShop && q.level == 0 && q.affordable) 3 else 0
            }
            select(best.first)
            if (best.second != 0) select(best.second)
            if (best.minus) switchOperator()
            depart()
            while (phase == WALK) advance()
            if (phase == OFFER) invest()
            finishTurn(phase)
            while (running) advance()
            if (result != OrbitResult.PLAYING) return result == OrbitResult.WON
        }
        return false
    }
}
