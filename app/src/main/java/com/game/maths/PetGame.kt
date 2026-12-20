package com.game.maths

import com.game.maths.PetIntent.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlin.math.min

/** Only friendship, evolution and the leader persist between expeditions. */
internal class PetJournal private constructor(private val exp: IntArray, active: Int) {
    var active = active
        private set

    val count get() = exp.count { it >= 0 }
    fun knows(id: Int) = id in exp.indices && exp[id] >= 0
    fun xp(id: Int) = exp[id]
    fun form(id: Int) = PetRoster.form(xp(id))
    fun name(id: Int) = PetRoster.all[id].name(form(id))

    fun befriend(id: Int) {
        require(id in exp.indices && !knows(id))
        exp[id] = 0
    }

    fun lead(id: Int) {
        require(knows(id))
        active = id
    }

    fun train(id: Int): Boolean {
        require(knows(id))
        val before = form(id)
        exp[id] = min(exp[id] + 1, 8)
        return form(id) != before
    }

    fun encode(): String {
        val bytes = ByteArrayOutputStream()
        with(BattleWriter(bytes)) {
            writeByte(1)
            writeByte(active)
            items(exp.asList()) { writeByte(it) }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    companion object {
        fun read(source: String): PetJournal {
            val exp = IntArray(PetRoster.all.size) { if (it in PetRoster.starters) 0 else -1 }
            if (source.isEmpty()) return PetJournal(exp, PetRoster.starters.first())
            require(source.length <= 512)
            return with(BattleReader(ByteArrayInputStream(Base64.getDecoder().decode(source)))) {
                require(readUnsignedByte() == 1)
                val active = readUnsignedByte()
                val values = items { readByte().toInt() }
                require(values.size in PetRoster.starters.size..exp.size && values.all { it in -1..8 })
                values.forEachIndexed { id, value -> exp[id] = value }
                require(available() == 0 && active in values.indices && exp[active] >= 0)
                require(PetRoster.starters.all { exp[it] >= 0 })
                PetJournal(exp, active)
            }
        }
    }
}

internal enum class PetStop(val title: String, val perk: String) {
    SWORD("剑馆", "拿到徽章后每招多打 2 点"),
    GUARD("盾馆", "拿到徽章后每次少受 2 点伤害"),
    GATE("关口", "这里是去找首领的必经之路"),
    DEN("秘境", "住着本区稀有伙伴"),
    PEAK("首领", "获胜即可结束远征")
}

internal enum class PetScene { TRAIL, DUEL, REWARD }
internal enum class PetAction(val cost: Int) { POKE(2), PARRY(2), GIFT(4), INVITE(3) }
internal enum class PetIntent(val title: String) {
    SWIPE("轻扑"), CRASH("重击"), SHELL("护甲"), SIP("汲取"), REST("自愈")
}

internal data class PetForecast(
    val hit: Int,
    val taken: Int,
    val heal: Int = 0,
    val steal: Int = 0,
    val enemyHeal: Int = 0,
    val refund: Int = 0,
    val stun: Boolean = false
)

/** A single in-progress turn. No RNG or answer events can mutate it mid-animation.
 * The cost is committed up front, effects land together at the end, exactly once. */
internal class PetGame(
    override val stage: Int,
    private val seed: Long,
    profile: String
) : OrbitGame {
    override val cues = GameCues()
    val trail = PetTrail.at(stage, seed)
    val journal = PetJournal.read(profile)
    private val level = if (trail.bonus) 11 else stage
    var scene = PetScene.TRAIL
        private set
    var selected = PetStop.SWORD
        private set
    var book: Int? = null
        private set
    var confirming = false
        private set
    var energy = 0
        private set
    var hp = HEALTH
        private set
    var targetHp = 0
        private set
    var turns = 0
        private set
    var cooling = false
        private set
    var rally = false
        private set
    var captured = false
        private set
    var joined = 0
        private set
    var feedback = ""
        private set
    var queued: PetAction? = null
        private set
    var frame = 0
        private set
    override var impactCount = 0
        private set
    private val party = linkedSetOf<Int>()
    private val passed = linkedSetOf<PetStop>()
    // Finish a parry already paid for in a version-1 checkpoint at its quoted damage.
    private var legacyParry = false

    override var result = OrbitResult.PLAYING
        private set

    val active get() = PetRoster.all[journal.active]
    fun resident(stop: PetStop) = PetRoster.all[trail.residents[stop.ordinal]]
    val target get() = resident(selected)
    fun done(stop: PetStop) = stop in passed
    val visited get() = passed.size
    fun hidden(stop: PetStop) = trail.route == PetRoute.VEIL && stop == PetStop.PEAK && !done(PetStop.GATE)
    val stamps get() = listOf(PetStop.GUARD, PetStop.SWORD).count { done(it) }
    val strength get() = active.type.against(target.type)
    /** Never send a new player looking for a counter they have not collected.
     * A neutral starter can still replace a disadvantaged leader. */
    val alternative: PetSpecies? get() {
        val current = strength
        if (current > 0) return null
        val foe = target.type
        return PetRoster.all.filter { journal.knows(it.id) && it.type.against(foe) > current }
            .maxByOrNull { it.type.against(foe) * 3 + journal.form(it.id) }
    }
    val battleForm get() = when {
        selected == PetStop.PEAK -> 2
        selected == PetStop.DEN || trail.biome >= 3 -> 1
        else -> 0
    }
    val targetName get() = target.name(battleForm)
    val maxTargetHp get() = 16 + (level - 1) / 2 + when (selected) {
        PetStop.SWORD -> 0
        PetStop.GUARD -> 2
        PetStop.GATE -> 4
        PetStop.DEN -> 7 + trail.biome
        PetStop.PEAK -> 12 + 3 * trail.biome
    }
    val canInvite get() = playable && !journal.knows(target.id) && when (scene) {
        PetScene.DUEL -> selected != PetStop.PEAK && targetHp * 2 <= maxTargetHp
        PetScene.REWARD -> !captured
        else -> false
    }
    val intent: PetIntent get() {
        val cycle = tactics[(target.id + level + selected.ordinal) % tactics.size]
        return cycle[turns % cycle.size]
    }
    private val third get() = turns % 3 == 2
    private val heat get() = if (third && trail.biome == 2) 3 else 0
    private val armor get() = intent == PetIntent.SHELL || trail.biome == 3 && turns == 0
    private val tailwind get() = if (turns % 2 == 0) PetAction.POKE else PetAction.PARRY
    val weatherText: String? get() = when {
        trail.biome == 1 && third -> "潮汐 最多回 3"
        trail.biome == 2 && third -> "热浪 双方 +3"
        trail.biome == 3 && turns == 0 -> if (intent == SHELL) "晶壳" else "晶壳 挡 5"
        trail.biome == 4 && third -> "电雨 返 2"
        trail.biome == 5 -> if (tailwind == PetAction.POKE) "轻击 +3" else "反击 +3"
        else -> null
    }
    val incoming get() = (4 + (level - 1) / 7 + (if (selected == PetStop.PEAK) trail.biome / 2 else 0) +
        ((turns - 5).coerceIn(0, 8) * 2) +
        when (intent) {
            PetIntent.CRASH -> 7
            PetIntent.SHELL, PetIntent.REST -> -2
            PetIntent.SIP -> -1
            PetIntent.SWIPE -> 0
        } + heat - strength - if (done(PetStop.GUARD)) 2 else 0).coerceAtLeast(1)

    val intentText get() = when (intent) {
        PetIntent.SHELL -> "挡 5 点再打 $incoming"
        PetIntent.REST -> "打 $incoming，最多回 4"
        PetIntent.SIP -> "打 $incoming，尝试吸 1"
        else -> "${intent.title} $incoming 点"
    }

    val parryBlock get() = if (intent == CRASH || legacyParry) 10 else 2

    override val running get() = queued != null
    private val playable get() = result == OrbitResult.PLAYING && !running
    private val gain get() = min(3, LIMIT - energy)
    override val reward: String? get() = if (playable && book == null && !confirming && gain > 0 &&
        (scene != PetScene.REWARD || canInvite)) "答题 +$gain 能量" else null
    override val idleLabel get() = when {
        result == OrbitResult.LOST -> "体力耗尽"
        result == OrbitResult.WON -> "已通关"
        book != null -> "查看图鉴中"
        confirming -> "等待确认"
        running -> "出招中"
        scene == PetScene.REWARD && !canInvite -> "已获胜"
        else -> "能量已满"
    }
    override val status get() = when {
        book != null -> "图鉴 ${journal.count}/${PetRoster.all.size}"
        scene == PetScene.TRAIL -> "能量 $energy/$LIMIT · 徽章 $stamps/2"
        // A knockout keeps the arena on screen, but there is no next turn.
        else -> "能量 $energy/$LIMIT · 第 ${turns + if (scene == PetScene.DUEL && result == OrbitResult.PLAYING) 1 else 0} 回合"
    }
    override val score get() = if (result == OrbitResult.WON) passed.size - 2 else 0
    override val scoreUnit get() = "星"
    override val summary get() = if (result == OrbitResult.WON)
        "走过 ${passed.size}/5 个地点，新收服 $joined 只宠物。图鉴已收集 ${journal.count}/${PetRoster.all.size}。"
    else {
        val swap = alternative?.let { "也可以换上${journal.name(it.id)}。" }.orEmpty()
        "全队体力用完了。看到重击用反击。${swap}已收服的宠物和成长都会保留。"
    }

    override fun profile() = journal.encode()

    override fun earn() {
        if (reward != null) energy += gain
    }

    fun lock(stop: PetStop): String? = when (stop) {
        PetStop.SWORD, PetStop.GUARD -> null
        PetStop.GATE -> when {
            trail.route == PetRoute.TWINS && stamps < 2 -> "先拿齐剑馆和盾馆的徽章"
            stamps == 0 -> "先去剑馆或盾馆拿徽章"
            else -> null
        }
        PetStop.DEN -> if (stamps < 2) "拿齐两枚徽章，秘境就会打开" else null
        PetStop.PEAK -> when {
            !done(PetStop.GATE) -> "先通过关口"
            trail.route == PetRoute.RARE && !done(PetStop.DEN) -> "还要通过秘境"
            else -> null
        }
    }

    fun focus(stop: PetStop) {
        if (playable && scene == PetScene.TRAIL && book == null) selected = stop
    }

    fun enter(stop: PetStop) {
        if (!playable || scene != PetScene.TRAIL || book != null ||
            selected != stop || done(stop) || lock(stop) != null) return
        hp = HEALTH
        targetHp = maxTargetHp
        turns = 0
        cooling = false
        rally = false
        captured = false
        confirming = false
        feedback = ""
        party.clear()
        scene = PetScene.DUEL
    }

    fun inspect(id: Int) {
        if (playable && !confirming && scene != PetScene.REWARD && id in PetRoster.all.indices) book = id
    }

    fun choose(id: Int) {
        if (!playable || book != id || !journal.knows(id)) return
        journal.lead(id)
        book = null
    }

    fun forecast(action: PetAction): PetForecast {
        if (action == PetAction.INVITE) return PetForecast(0, 0)
        val gift = active.gift.takeIf { action == PetAction.GIFT }
        val strike = when (action) {
            PetAction.POKE -> 8
            PetAction.PARRY -> when {
                legacyParry -> 4
                intent == CRASH -> 6
                else -> 2
            }
            else -> 12
        } + journal.form(active.id) + (if (done(PetStop.SWORD)) 2 else 0) + heat +
            (if (trail.biome == 5 && action == tailwind) 3 else 0) +
            (if (strength > 0) 3 else strength) + (if (rally) 8 else 0)
        val damage = (strike + when {
            gift == PetGift.BURST -> 4
            gift == PetGift.BREAK && armor -> 7
            else -> 0
        } - if (armor && gift != PetGift.BREAK) 5 else 0).coerceAtLeast(1)
        val refund = if (trail.biome == 4 && third) 2 else 0
        val remaining = (if (queued == action) energy else energy - action.cost) + refund
        val heal = (if (gift == PetGift.MEND) 8 else 0) + if (trail.biome == 1 && third) 3 else 0
        val stun = gift == PetGift.DAZE
        val responds = damage < targetHp && !stun
        val block = when {
            action == PetAction.PARRY -> parryBlock
            gift == PetGift.AEGIS -> 8
            else -> 0
        }
        return PetForecast(
            hit = min(targetHp, damage),
            taken = if (responds) (incoming - block).coerceAtLeast(0) else 0,
            heal = min(HEALTH - hp, heal),
            refund = refund,
            steal = if (responds && intent == PetIntent.SIP && remaining > 0) 1 else 0,
            enemyHeal = if (responds && intent == PetIntent.REST)
                min(4, maxTargetHp - targetHp + damage) else 0,
            stun = stun && damage < targetHp
        )
    }

    fun available(action: PetAction) = playable && book == null && !confirming &&
        scene == PetScene.DUEL && when (action) {
            PetAction.GIFT -> !cooling
            PetAction.INVITE -> canInvite
            else -> true
        }

    /** Prompts can refill energy without advancing time, so a safe move is worth
     * highlighting even when it needs another answer. Never endorse a knockout. */
    val suggestion: PetAction? get() {
        if (!available(PetAction.POKE)) return null
        if (canInvite) return PetAction.INVITE
        val poke = forecast(PetAction.POKE)
        val parry = forecast(PetAction.PARRY)
        val gift = if (!cooling) forecast(PetAction.GIFT) else null
        fun safe(move: PetForecast) = hp + move.heal > move.taken
        return when {
            poke.hit == targetHp -> PetAction.POKE
            gift?.hit == targetHp -> PetAction.GIFT
            intent == CRASH && safe(parry) -> PetAction.PARRY
            gift != null && safe(gift) && (!safe(poke) || armor || gift.heal >= 8 || hp < 13 ||
                active.gift in listOf(PetGift.BURST, PetGift.DAZE, PetGift.RALLY)) -> PetAction.GIFT
            safe(poke) -> PetAction.POKE
            safe(parry) -> PetAction.PARRY
            else -> null
        }
    }

    fun move(action: PetAction) {
        if (!available(action) || energy < action.cost) return
        energy -= action.cost
        queued = action
        when (action) {
            PetAction.POKE -> cues.emit(GameCue.SWIPE)
            PetAction.PARRY -> cues.emit(GameCue.PARRY)
            PetAction.GIFT -> cues.emit(GameCue.PET_MAGIC)
            PetAction.INVITE -> Unit // Play the call when the new pet actually joins.
        }
        frame = 0
    }

    override fun advance() {
        val action = queued ?: return
        frame++
        if (action != PetAction.INVITE && (frame == PET_CONTACT || frame == PET_RETURN_HIT)) {
            val response = if (frame == PET_RETURN_HIT) forecast(action) else null
            if (response == null || response.taken > 0) {
                impactCount++
                cues.emit(GameCue.petHit(if (frame == PET_CONTACT) active.type else target.type))
            } else if (response.replies(action, targetHp)) {
                // No damage event for a full block. A sleeping or defeated foe never fires.
                cues.emit(GameCue.PET_GUARD)
            }
        }
        if (frame < FRAMES) return
        frame = 0
        val forecast = forecast(action)
        queued = null
        legacyParry = false
        turns++
        if (action == PetAction.INVITE) {
            complete(true)
            return
        }
        energy += forecast.refund - forecast.steal
        targetHp = targetHp - forecast.hit + forecast.enemyHeal
        hp = (hp + forecast.heal - forecast.taken).coerceAtLeast(0)
        party += active.id
        cooling = action == PetAction.GIFT
        rally = cooling && active.gift == PetGift.RALLY
        feedback = buildString {
            append("打出 ${forecast.hit}")
            if (forecast.enemyHeal > 0) append("，对手回 ${forecast.enemyHeal}")
            if (forecast.heal > 0) append("，恢复 ${forecast.heal}")
            append(if (forecast.stun) "，对手睡着了" else "，受到 ${forecast.taken}")
            if (forecast.steal > 0) append("，失去 1 能量")
            if (forecast.refund > 0) append("，返 2 能量")
        }
        if (targetHp == 0) complete(false)
        else if (hp == 0) result = OrbitResult.LOST
    }

    private fun complete(invited: Boolean) {
        check(passed.add(selected))
        scene = PetScene.REWARD
        val learners = party.filter { journal.form(it) < 2 }
        val evolved = learners.filter { journal.train(it) }.map(journal::name)
        feedback = when {
            evolved.isNotEmpty() -> "进化成功！${evolved.joinToString("、")}"
            learners.isEmpty() -> "出战宠物都已进化到最后一阶，下一场可以让新伙伴出招成长。"
            learners.size == 1 -> {
                val id = learners.first()
                "${journal.name(id)}成长 +1 · ${journal.xp(id)}/${if (journal.form(id) == 0) 3 else 8}"
            }
            else -> "${learners.size} 位伙伴各得 1 点成长。"
        }
        if (invited) addFriend()
        if (evolved.isNotEmpty()) cues.emit(GameCue.EVOLVE)
    }

    private fun addFriend() {
        journal.befriend(target.id)
        captured = true
        cues.emit(GameCue.FRIEND)
        joined++
    }

    fun invite() {
        val cost = PetAction.INVITE.cost
        if (scene != PetScene.REWARD || !canInvite || energy < cost || confirming) return
        energy -= cost
        addFriend()
    }

    fun leave() {
        if (!playable || confirming || scene == PetScene.TRAIL || book != null) return
        if (scene == PetScene.DUEL || canInvite) {
            confirming = true
            return
        }
        depart()
    }

    fun confirmLeave() {
        if (playable && confirming) depart()
    }

    private fun depart() {
        confirming = false
        if (scene == PetScene.REWARD && selected == PetStop.PEAK) {
            result = OrbitResult.WON
            return
        }
        if (scene == PetScene.REWARD) {
            selected = listOf(PetStop.GATE, PetStop.PEAK, PetStop.DEN, PetStop.SWORD, PetStop.GUARD)
                .first { !done(it) && lock(it) == null }
        }
        scene = PetScene.TRAIL
    }

    override fun cancel(): Boolean {
        when {
            confirming -> confirming = false
            book != null -> book = null
            else -> return false
        }
        return true
    }

    override fun save(out: BattleWriter) = with(out) {
        writeByte(if (legacyParry) 1 else 2)
        writeLong(seed)
        writeUTF(profile())
        enum(scene)
        enum(selected)
        optional(book) { writeInt(it) }
        writeBoolean(confirming)
        writeInt(energy)
        writeInt(hp)
        writeInt(targetHp)
        writeInt(turns)
        writeBoolean(cooling)
        writeBoolean(rally)
        writeBoolean(captured)
        writeInt(joined)
        writeUTF(feedback)
        enumOrNull(queued)
        writeInt(frame)
        items(party) { writeInt(it) }
        items(passed) { enum(it) }
        enum(result)
    }

    companion object {
        const val HEALTH = 30
        const val LIMIT = 12
        const val FRAMES = 14
        private val tactics = listOf(
            listOf(SWIPE, CRASH, SHELL, SWIPE),
            listOf(SHELL, SWIPE, CRASH, REST),
            listOf(SIP, REST, SWIPE, CRASH),
            listOf(CRASH, SWIPE, SIP, SHELL),
            listOf(REST, SHELL, CRASH, SIP, SWIPE)
        )

        fun load(stage: Int, source: BattleReader): PetGame = with(source) {
            val version = readUnsignedByte()
            require(version in 1..2)
            val g = PetGame(stage, readLong(), readUTF())
            g.scene = enum()
            g.selected = enum()
            g.book = optional { readInt() }
            g.confirming = readBoolean()
            g.energy = readInt()
            g.hp = readInt()
            g.targetHp = readInt()
            g.turns = readInt()
            g.cooling = readBoolean()
            g.rally = readBoolean()
            g.captured = readBoolean()
            g.joined = readInt()
            g.feedback = readUTF()
            g.queued = enumOrNull()
            g.legacyParry = version == 1 && g.queued == PetAction.PARRY
            g.frame = readInt()
            g.party += items { readInt() }
            g.passed += items { enum<PetStop>() }
            g.result = enum()
            require(g.energy in 0..LIMIT && g.hp in 0..HEALTH && g.turns in 0..1000)
            require(g.book?.let { it in PetRoster.all.indices } != false && g.party.all(g.journal::knows))
            require(g.frame in 0 until FRAMES && g.joined in 0..g.passed.size)
            require(g.passed.all { g.lock(it) == null })
            require(g.result != OrbitResult.PLAYING || g.hp > 0)
            require(g.scene == PetScene.TRAIL || g.lock(g.selected) == null)
            require(g.scene != PetScene.DUEL || !g.done(g.selected) && g.targetHp in 1..g.maxTargetHp)
            require(g.scene != PetScene.REWARD || g.done(g.selected) && g.book == null)
            require(!g.running || g.scene == PetScene.DUEL && !g.confirming && g.book == null)
            require(!g.confirming || g.scene != PetScene.TRAIL && g.book == null)
            require(!g.done(PetStop.PEAK) || g.scene == PetScene.REWARD && g.selected == PetStop.PEAK)
            g
        }
    }
}
