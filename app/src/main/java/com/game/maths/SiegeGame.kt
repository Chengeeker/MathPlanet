package com.game.maths

internal class SiegeGame(
    override val stage: Int, seed: Long, profile: String = "", private val version: Int = 2
) : OrbitGame {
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
    override val status get() = "能量 $energy/12 · " + if (started) "${battle.seconds} 秒" else "布阵中"
    override val reward get() = if (!album && result == OrbitResult.PLAYING && charges > 0 && energy <= 8)
        "答题 +4 能量" else null
    override val idleLabel get() = when {
        result != OrbitResult.PLAYING -> "本局结束"
        album -> "查看卡牌"
        energy == 12 -> "能量已满"
        energy > 8 -> "能量将满"
        else -> "${remaining}秒补给"
    }
    override val score get() = if (result == OrbitResult.WON) {
        route.integrity - battle.rival + battle.home + battle.seconds * 3 + battle.downed * 5
    } else 0
    override val summary get() = when {
        battle.home == 0 && battle.rival == 0 -> "两塔同时倒下！这次打成平手。"
        battle.home == 0 -> "灯塔被攻破。留点能量，防守来不及的那一路。"
        battle.rival == 0 -> "攻破对方灯塔！我方剩 ${battle.home} 点生命，击退 ${battle.downed} 名对手。"
        result != OrbitResult.PLAYING -> "时间到 · 我方灯塔 ${battle.home} 点，对方 ${battle.rival} 点。"
        else -> route.tip
    }

    val hint: String get() {
        val card = active
        // A moving target can arrive, die or leave a spell's range during the feedback window.
        if (note.isNotEmpty() && battle.ticks < noticeUntil &&
            (card == null || !card.spell || battle.hasTarget(card))) return note
        return when {
            card != null && card.spell && !started -> "先派一名队员开战，之后再施法"
            card != null && card.energy > energy -> {
                val need = card.energy - energy
                if (charges > 0) "还差 $need 能量 · 点上方答题"
                else "还差 $need 能量 · ${remaining} 秒后可答题"
            }
            card != null && cooling(card) > 0 -> "${card.title} · 再等 ${siegeSeconds(cooling(card))} 秒"
            card == SiegeCard.WARD && !battle.hasTarget(card) -> "暂无可保护的伙伴 · 再点取消"
            card == SiegeCard.WARD -> "点我方队员所在格，保护附近伙伴"
            card != null && card.spell && !battle.hasTarget(card) ->
                "等对手出现，或再点卡牌取消"
            card != null && card.spell -> "点对手附近亮格 · 不伤塔"
            card != null && !battle.room(card) -> "我方队伍已满 · 稍后再派"
            card != null -> "${card.title} −${card.energy} 能量 · 点左边亮格${if (started) "出发" else "开战"}"
            !started && energy == 0 -> "先答题攒能量，再选队员点左边开战"
            !started && energy == 12 -> "能量已满 · 选队员点我方亮格开战"
            !started -> "可再答题备战 · 选队员点我方亮格开战"
            energy < deck.minOf { it.energy } && charges > 0 -> "能量不足 · 点上方答题"
            battle.seconds <= 15 -> "还剩 ${battle.seconds} 秒 · 时间到比较塔血"
            else -> route.field.tip
        }
    }

    val supply get() = when {
        charges == 3 -> "补给 3/3"
        !started -> "补给 $charges/3 · 开战后补充"
        else -> "补给 $charges/3 · ${remaining}秒后 +1"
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
        energy += 4
        if (charges == 3 && started) replenishingAt = battle.ticks + route.answerPeriod
        charges--
        note = ""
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
            message(if (energy < 2 && charges > 0) "先答题得能量，再选下方卡牌" else "先选下方卡牌，再点路线")
            return
        }
        if (card.energy > energy || cooling(card) > 0 || !started && card.spell) return
        if (!battle.place(card, lane, column)) {
            // If no tile is valid, keep the live hint. Don't pin a warning after a
            // new target arrives or a full squad opens up a spot.
            if (ready(card)) message(if (card.spell) "没扣能量 · 请点亮格施法"
                else "只能放在河的左边 · 不扣能量")
            return
        }
        if (!started) {
            started = true
            replenishingAt = battle.ticks + route.answerPeriod
        }
        energy -= card.energy
        cooldowns[card.ordinal] = battle.ticks + card.cooldown
        discoveries += card
        pick = -1
        message("${siegeRoad(lane)} · ${card.title} −${card.energy} 能量")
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

    fun applyDeck(cards: List<SiegeCard>): Boolean {
        if (started || !album || result != OrbitResult.PLAYING || deckError(cards) != null) return false
        deck = cards.toList()
        pick = -1
        note = ""
        return true
    }

    fun rememberDeck() {
        if (album && !started) favourite = deck.toList()
    }

    fun useFavourite() = applyDeck(favourite)

    override fun advance() {
        if (!running) return
        battle.step()
        if (charges < 3 && battle.ticks >= replenishingAt) {
            charges++
            replenishingAt = if (charges == 3) 0 else battle.ticks + route.answerPeriod
        }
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
        battle.save(out)
    }

    companion object {
        private const val NOTICE_TICKS = 48

        fun load(stage: Int, input: BattleReader): SiegeGame {
            val version = input.readInt()
            require(version in 1..2 && input.readInt() == stage)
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
                battle.restore(input)
                require(pick in -1..4 && energy in 0..12 && charges in 0..3)
                require(savedTimers.all { it in 0..(battle.ticks + 120) })
                if (!started) {
                    require(battle.ticks == 0 && battle.units.isEmpty() && energy == (3 - charges) * 4)
                } else if (charges < 3) {
                    require(replenishingAt in (battle.ticks + 1)..(battle.ticks + route.answerPeriod))
                }
            }
        }
    }
}
