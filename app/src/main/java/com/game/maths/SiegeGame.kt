package com.game.maths

internal class SiegeGame(
    override val stage: Int, seed: Long, profile: String = "", private val version: Int = 3
) : OrbitGame {
    override val cues = GameCues()
    val route = SiegeRoutes.forSave(stage, version)
    val available = SiegeCard.entries.filter { it.unlock in 1..stage }
    val battle = SiegeBattle(route, seed)
    var deck = route.suggested
        private set
    var pick = -1
        private set
    var energy = 0
        private set
    var charges = 3
        private set
    var started = false
        private set
    var album = false
        private set
    private var replenishingAt = 0
    // v3 alternates three solved prompts with two automatic withdrawals. This is
    // a position in the cycle, never a second bank or a grant of extra energy.
    private var supplyStep = 0
    private var automaticAt = 0
    val assisted get() = version >= 3
    val automaticLeft get() = if (supplyStep < MANUAL) 0 else CYCLE - supplyStep
    private val automaticWait get() = maxOf(if (charges == 0) remaining else 0,
        siegeSeconds(automaticAt - battle.ticks))
    val automaticReceipt get() = battle.ticks < automaticAt && (supplyStep == 0 || supplyStep > MANUAL)
    private val cooldowns = IntArray(SiegeCard.entries.size)
    private val discoveries = mutableSetOf<SiegeCard>()
    private var favourite = emptyList<SiegeCard>()
    private var note = ""
    private var noticeUntil = 0

    init { mergeProfile(profile) }

    val active get() = deck.getOrNull(pick)
    val remaining get() = siegeSeconds(replenishingAt - battle.ticks)
    val next get() = battle.next
    override val result get() = battle.result
    override val impactCount get() = battle.impactCount
    override val running get() = started && !album && result == OrbitResult.PLAYING
    override val holdingFrame get() = started && album
    override val status get() = "圣水 $energy/12 · " + if (started) "${battle.seconds} 秒" else "布阵中"
    private val canSupply get() = !album && result == OrbitResult.PLAYING && charges > 0 && energy <= 8
    override val reward get() = if (canSupply && automaticLeft == 0)
        "答题 +4 圣水" else null
    override val idleLabel get() = when {
        result != OrbitResult.PLAYING -> "本局结束"
        album -> "查看卡牌"
        energy == 12 -> "圣水已满"
        energy > 8 -> "圣水将满"
        automaticLeft > 0 -> if (automaticWait > 0) "${automaticWait}秒自动补" else "自动补充"
        else -> "${remaining}秒补给"
    }
    override val score get() = if (result == OrbitResult.WON) {
        route.integrity - battle.rival + battle.home + battle.seconds * 3 + battle.downed * 5
    } else 0
    override val summary get() = when {
        battle.home == 0 && battle.rival == 0 -> "两塔同时倒下！这次打成平手。"
        battle.home == 0 -> "防御塔被攻破。留点圣水，防守来不及的那一路。"
        battle.rival == 0 -> "攻破对方防御塔！我方剩 ${battle.home} 点生命，击退 ${battle.downed} 名对手。"
        result != OrbitResult.PLAYING -> "时间到 · 我方防御塔 ${battle.home} 点，对方 ${battle.rival} 点。"
        else -> route.tip
    }

    val hint: String get() {
        if (result != OrbitResult.PLAYING) return when {
            battle.home == 0 && battle.rival == 0 -> "两塔同时倒下"
            battle.home == 0 -> "我方防御塔被攻破"
            battle.rival == 0 -> "攻破对方防御塔！"
            else -> "时间到 · 我方 ${battle.home} 点，对方 ${battle.rival} 点"
        }
        val card = active
        // A moving target can arrive, die or leave a spell's range during the feedback window.
        if (note.isNotEmpty() && battle.ticks < noticeUntil &&
            (card == null || !card.spell || battle.hasTarget(card))) return note
        return when {
            card != null && card.spell && !started -> "先派一名队员开战，之后再施法"
            card != null && card.energy > energy -> {
                val need = card.energy - energy
                when {
                    automaticLeft > 0 -> "还差 $need 圣水 · $autoHint"
                    charges > 0 -> "还差 $need 圣水 · 点上方答题"
                    else -> "还差 $need 圣水 · ${remaining} 秒后可答题"
                }
            }
            card != null && cooling(card) > 0 -> "${card.title} · 再等 ${siegeSeconds(cooling(card))} 秒"
            card == SiegeCard.WARD && !battle.hasTarget(card) -> "暂无可保护的伙伴 · 再点取消"
            card == SiegeCard.WARD -> "点我方队员所在格，保护附近伙伴"
            card != null && card.spell && !battle.hasTarget(card) ->
                "等对手出现，或再点卡牌取消"
            card != null && card.spell -> "点对手附近亮格 · 不伤塔"
            card != null && !battle.room(card) -> "我方队伍已满 · 稍后再派"
            card != null -> "${card.title} −${card.energy} 圣水 · 点左边亮格${if (started) "出发" else "开战"}"
            !started && energy == 0 -> "点右上角答题 · 答对 1 题就能出兵"
            !started && stage == 1 && SiegeCard.GUARD in deck ->
                "点下方${SiegeCard.GUARD.title}，再点${siegeRoad(next.lane)}左边亮格"
            !started && energy == 12 -> "圣水已满 · 选卡牌点我方亮格出兵"
            !started && assisted -> "选下方队员，再点左边亮格开战"
            !started -> "可再答题备战 · 选卡牌点我方亮格出兵"
            energy < deck.minOf { it.energy } && automaticLeft > 0 -> autoHint
            energy < deck.minOf { it.energy } && charges > 0 -> "圣水不足 · 点上方答题"
            battle.seconds <= 15 -> "还剩 ${battle.seconds} 秒 · 比哪座塔生命多"
            else -> route.field.tip
        }
    }

    private val autoHint get() = if (automaticWait > 0) "${automaticWait} 秒后自动补 4 圣水"
        else "即将自动补 4 圣水"

    val supply: String get() {
        if (result != OrbitResult.PLAYING) return "击退 ${battle.downed} 名对手"
        val stock = "补给 $charges/3" + if (started && charges < 3) " ${remaining}秒+1" else ""
        return when {
            !assisted -> "手动$stock"
            automaticReceipt -> "$stock · 自动 +4 圣水"
            !started && automaticLeft > 0 -> "$stock · 开战后自动补 2 次"
            automaticLeft > 0 -> "$stock · 自动剩${automaticLeft}次"
            !started && supplyStep == 0 -> "$stock · 答对3题自动补2次"
            else -> "$stock · 再答${MANUAL - supplyStep}题自动补"
        }
    }

    fun cooling(card: SiegeCard) = (cooldowns[card.ordinal] - battle.ticks).coerceAtLeast(0)
    fun ready(card: SiegeCard) = !album && result == OrbitResult.PLAYING && energy >= card.energy &&
        cooling(card) == 0 && if (card.spell) started && battle.hasTarget(card) else battle.room(card)
    fun discovered(card: SiegeCard) = card in discoveries
    val collectionSize get() = discoveries.size
    val favouriteReady get() = deckError(favourite) == null
    val usingFavourite get() = favourite == deck

    private fun message(value: String) {
        note = value
        noticeUntil = battle.ticks + NOTICE_TICKS
    }

    override fun earn() {
        if (reward == null) return
        withdrawSupply()
        note = ""
    }

    /** Both paths spend exactly one existing charge. A manual answer can never
     * also withdraw an automatic charge on the same tick, even with a full bank. */
    private fun withdrawSupply() {
        check(canSupply)
        energy += 4
        if (charges == 3 && started) replenishingAt = battle.ticks + route.answerPeriod
        charges--
        if (assisted) {
            supplyStep = (supplyStep + 1) % CYCLE
            // Space out consecutive automatic receipts when several charges were banked.
            automaticAt = if (started && (supplyStep == 0 || supplyStep >= MANUAL))
                battle.ticks + RECEIPT_TICKS else 0
        }
    }

    override fun cancel(): Boolean {
        if (album) {
            album = false
            return true
        }
        if (pick < 0) return false
        pick = -1
        note = ""
        return true
    }

    fun select(index: Int) {
        if (album || result != OrbitResult.PLAYING || index !in deck.indices) return
        note = ""
        pick = if (pick == index) -1 else index
    }

    fun highlight(lane: Int, column: Int): Boolean {
        val card = active ?: return false
        return !album && energy >= card.energy && cooling(card) == 0 && battle.validAt(card, lane, column)
    }

    /** Revalidate against the current tick, including a spell target that might have
     * walked away between press and release. No cost or cooldown on an empty cast. */
    fun play(lane: Int, column: Int, expected: SiegeCard? = active) {
        if (album || result != OrbitResult.PLAYING || active != expected) return
        val card = active
        // A second tap on the same tile should not replace the just-shown spending receipt.
        if (card == null && started && note.isNotEmpty() && noticeUntil - battle.ticks > NOTICE_TICKS - 7) return
        note = ""
        if (card == null) {
            if (energy < deck.minOf { it.energy } && automaticLeft > 0) return
            message(if (energy < 2 && charges > 0) "先答题得圣水，再选下方卡牌" else "先选下方卡牌，再点路线")
            return
        }
        if (card.energy > energy || cooling(card) > 0 || !started && card.spell) return
        if (!battle.place(card, lane, column)) {
            // If no tile is valid, keep the live hint. Don't pin a warning after a
            // new target arrives or a full squad opens up a spot.
            if (ready(card)) message(if (card.spell) "没扣圣水 · 请点亮格施法"
                else "只能放在河的左边 · 不扣圣水")
            return
        }
        if (!started) {
            started = true
            replenishingAt = battle.ticks + route.answerPeriod
        }
        energy -= card.energy
        cues.emit(if (card.spell) GameCue.SPELL else GameCue.DEPLOY)
        cooldowns[card.ordinal] = battle.ticks + card.cooldown
        discoveries += card
        pick = -1
        message("${siegeRoad(lane)} · ${card.title} −${card.energy} 圣水")
    }

    fun openAlbum() {
        if (result == OrbitResult.PLAYING) album = true
    }

    fun deckError(cards: List<SiegeCard>): String? = when {
        cards.size != 5 || cards.distinct().size != 5 -> "要带 5 张不同的牌"
        !available.containsAll(cards) -> "有卡牌尚未解锁"
        cards.count { !it.spell } < 3 -> "至少带 3 张队员牌"
        cards.none { it.antiair } -> "至少带 1 张对空牌"
        cards.none { !it.spell && it.energy <= 4 } -> "需要一张首题就能派出的队员牌"
        else -> null
    }

    fun applyDeck(cards: List<SiegeCard>, expectedDeck: List<SiegeCard> = deck): Boolean {
        if (started || !album || result != OrbitResult.PLAYING || deck != expectedDeck || deckError(cards) != null) return false
        deck = cards.toList()
        pick = -1
        note = ""
        return true
    }

    fun rememberDeck(expectedDeck: List<SiegeCard> = deck): Boolean {
        if (!album || started || deck != expectedDeck) return false
        favourite = deck.toList()
        return true
    }

    fun useFavourite(expectedDeck: List<SiegeCard> = deck) = applyDeck(favourite, expectedDeck)

    override fun advance() {
        if (!running) return
        val durability = battle.home + battle.rival
        val hits = battle.impactCount
        battle.step()
        when {
            durability > battle.home + battle.rival -> cues.emit(GameCue.WALL)
            battle.sparks.any { it.at == battle.ticks && it.effect == SiegeEffect.VANISH } ->
                cues.emit(GameCue.ROUT)
            battle.impactCount != hits -> cues.emit(GameCue.STEEL)
            battle.shots.any { it.born == battle.ticks &&
                (it.card == null || it.card == SiegeCard.MORTAR || it.card == SiegeCard.FLAGSHIP) } ->
                cues.emit(GameCue.CANNON)
            battle.shots.any { it.born == battle.ticks && it.card == SiegeCard.BOW } -> cues.emit(GameCue.BOW)
        }
        if (charges < 3 && battle.ticks >= replenishingAt) {
            charges++
            replenishingAt = if (charges == 3) 0 else battle.ticks + route.answerPeriod
        }
        if (automaticLeft > 0 && battle.ticks >= automaticAt && canSupply) withdrawSupply()
        for (unit in battle.units) if (unit.foe && unit.card.boss) discoveries += unit.card
        if (result != OrbitResult.PLAYING) pick = -1
    }

    override fun profile() = SiegeCard.entries.filter { it in discoveries }.joinToString("") { it.key.toString() } +
        "|" + favourite.joinToString("") { it.key.toString() }

    override fun mergeProfile(latest: String) {
        val found = latest.substringBefore('|')
        discoveries += SiegeCard.entries.filter { it.key in found }
        val stored = latest.substringAfter('|', "")
        val saved = stored.mapNotNull { key -> SiegeCard.entries.firstOrNull { it.key == key } }
        if (saved.size == 5 && saved.distinct().size == 5 && saved.none { it.boss }) favourite = saved
    }

    override fun save(out: BattleWriter) = with(out) {
        writeInt(version)
        writeInt(stage)
        items(deck) { enum(it) }
        writeInt(pick)
        writeInt(energy)
        writeInt(charges)
        writeBoolean(started)
        writeBoolean(album)
        writeInt(replenishingAt)
        items(cooldowns.toList()) { writeInt(it) }
        writeUTF(profile())
        writeUTF(note)
        writeInt(noticeUntil)
        if (assisted) {
            writeInt(supplyStep)
            writeInt(automaticAt)
        }
        battle.save(out)
    }

    companion object {
        private const val NOTICE_TICKS = 48
        private const val MANUAL = 3
        private const val CYCLE = MANUAL + 2
        const val RECEIPT_TICKS = 24

        fun load(stage: Int, input: BattleReader): SiegeGame {
            val version = input.readInt()
            require(version in 1..3 && input.readInt() == stage)
            return SiegeGame(stage, 0, version = version).apply {
                deck = input.items { enum<SiegeCard>() }
                require(deckError(deck) == null)
                pick = input.readInt()
                energy = input.readInt()
                charges = input.readInt()
                started = input.readBoolean()
                album = input.readBoolean()
                replenishingAt = input.readInt()
                val savedTimers = input.items { readInt() }
                require(savedTimers.size == cooldowns.size)
                savedTimers.forEachIndexed { i, value -> cooldowns[i] = value }
                mergeProfile(input.readUTF())
                note = input.readUTF()
                if (version == 1 && (note.startsWith("这里没有") || note.startsWith("队伍已满"))) note = ""
                noticeUntil = input.readInt()
                if (assisted) {
                    supplyStep = input.readInt()
                    automaticAt = input.readInt()
                }
                battle.restore(input)
                require(pick in -1..4 && energy in 0..12 && charges in 0..3)
                require(supplyStep in 0 until CYCLE && automaticAt in 0..(battle.ticks + RECEIPT_TICKS))
                require(savedTimers.all { it in 0..(battle.ticks + 120) })
                if (!started) {
                    require(battle.ticks == 0 && battle.units.isEmpty() && energy == (3 - charges) * 4)
                    require(!assisted || supplyStep == 3 - charges && automaticAt == 0)
                } else if (charges < 3) {
                    require(replenishingAt in (battle.ticks + 1)..(battle.ticks + route.answerPeriod))
                }
            }
        }
    }
}
