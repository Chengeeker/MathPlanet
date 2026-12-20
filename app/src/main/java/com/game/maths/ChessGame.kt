package com.game.maths

internal class ChessGame(
    override val stage: Int, seed: Long, profile: String = ""
) : OrbitGame {
    override val cues = GameCues()
    val route = ChessRoutes.all[stage - 1]
    private val random = BattleRandom(seed)
    private val pool = ChessBeast.entries.filter {
        !it.royal && (it.clan == ChessClan.GROVE || it.clan == ChessClan.SUN ||
            stage >= 7 && it.clan == ChessClan.TIDE || stage >= 13)
    }

    var wave = 1
        private set
    var earned = 0
        private set
    var coins = 0
        private set
    var rescued = false
        private set
    var party: List<ChessPiece?> = List(6) { null }
        private set
    var shelves: List<ChessBeast> = listOf(ChessBeast.BEAR, ChessBeast.SQUIRREL, ChessBeast.DEER)
        private set
    var stock = -1
        private set
    var origin = -1
        private set
    var charms = emptySet<ChessCharm>()
        private set
    var prizes = emptyList<ChessCharm>()
        private set
    private var freeRoll = false
    private var journal = decodeJournal(profile)
    private var note = ""
    var fight: ChessFight? = null
        private set
    // Retain only the terminal snapshot for the short result transition. No save
    // fields, no extra simulation ticks, no live fight after a win or defeat.
    private var lastBattle: ChessFight? = null
    val visibleFight get() = fight ?: lastBattle
    val visibleTicks get() = lastBattle?.let { it.rounds.size * ChessFight.TICKS - 1 } ?: ticks
    var ticks = 0
        private set
    override var impactCount = 0
        private set
    var fast = false
        private set
    override var result = OrbitResult.PLAYING
        private set

    init {
        if (stage > 2) restock(opening = true)
    }

    val ground get() = if (route.field != ChessGround.PRISM) route.field else cycle[(wave - 1) % cycle.size]
    val enemy get() = route.waves[wave - 1]
    val bonds get() = chessBonds(party, ground)
    val tideBlocked get() = ground == ChessGround.ECLIPSE && ChessClan.TIDE in chessBonds(party)
    val capacity get() = minOf(6, wave + 2)
    val deployed get() = party.count { it != null }
    val rollCost get() = if (freeRoll) 0 else 1
    val choosing get() = prizes.isNotEmpty()
    val planning get() = result == OrbitResult.PLAYING && !running && !choosing
    val selected get() = shelves.getOrNull(stock)
    val focused get() = party.getOrNull(origin)
    val ready get() = planning && earned > 0 && deployed > 0
    val canRefresh get() = planning && coins >= rollCost &&
        (deployed > 0 || earned < QUOTA || coins - rollCost >= 3)
    val canSell get() = planning && focused != null &&
        (deployed > 1 || earned < QUOTA || coins + checkNotNull(focused).resale >= shelves.minOf { it.cost })

    override val running get() = fight != null && result == OrbitResult.PLAYING
    override val reward get() = if (planning && earned < QUOTA) "答题 +3 金币" else null
    override val idleLabel get() = when {
        result != OrbitResult.PLAYING -> "本局结束"
        running -> "自动对战中"
        choosing -> "待选装备"
        else -> "本轮答满"
    }
    override val status get() = "$wave/${route.waves.size} 轮 · " + when {
        running -> "第 ${ticks / ChessFight.TICKS + 1} 拍"
        choosing -> "选装备 · $coins 金币"
        else -> "$coins 金币 · $earned/$QUOTA 题"
    }
    override val score get() = if (result == OrbitResult.WON) {
        wave * 100 + (if (!rescued) 35 else 0) + party.filterNotNull().sumOf { it.stars } * 5 +
            bonds.size * 10 + coins
    } else 0
    override val summary get() = when (result) {
        OrbitResult.WON -> "守住全部 $wave 轮！${party.filterNotNull().maxOf { it.stars }} 星领队 · " +
            "激活 ${bonds.size} 族羁绊 · 剩余 $coins 金币"
        OrbitResult.LOST -> "守到第 $wave 轮，护符已用完。${route.hint}"
        else -> route.hint
    }

    fun rank(beast: ChessBeast) = journal[beast.ordinal]
    override fun profile() = journal.joinToString("")
    override fun mergeProfile(latest: String) {
        val current = decodeJournal(latest)
        journal.indices.forEach { journal[it] = maxOf(journal[it], current[it]) }
    }
    private fun decodeJournal(value: String) = IntArray(ChessBeast.entries.size) { i ->
        (value.getOrNull(i)?.digitToIntOrNull() ?: 0).coerceIn(0, 3)
    }

    private fun remember(piece: ChessPiece) {
        val i = piece.beast.ordinal
        journal[i] = maxOf(journal[i], piece.stars)
    }

    private fun restock(opening: Boolean) {
        if (stage == 5 && opening && wave == 1 && !rescued) {
            shelves = listOf(ChessBeast.BEAR, ChessBeast.BEAR, ChessBeast.BEAR)
            return
        }
        val friends = party.filterNotNull().filter { it.stars <= 2 }.map { it.beast }
        val preferred = friends.groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
        val pair = when {
            preferred.isNotEmpty() -> preferred.random(random)
            friends.isNotEmpty() -> friends.random(random)
            else -> pool.filter { it.cost == 2 }.random(random)
        }
        val partner = pool.filter { it.clan == pair.clan && it != pair }.random(random)
        val other = pool.filter { it != pair && it != partner && (opening || it !in shelves) }
        shelves = listOf(pair, partner, other.ifEmpty { pool }.random(random)).shuffled(random)
    }

    override fun earn() {
        if (reward == null) return
        coins += 3
        earned++
        note = ""
    }

    private fun release() {
        stock = -1
        origin = -1
        note = ""
    }

    override fun cancel(): Boolean {
        if (stock < 0 && origin < 0) return false
        release()
        return true
    }

    fun refresh() {
        if (!canRefresh) return
        val cost = rollCost
        release()
        coins -= cost
        cues.emit(GameCue.REFRESH)
        freeRoll = false
        restock(opening = false)
        val price = if (cost == 0) "免费刷新" else "刷新 −1 金币"
        note = when {
            deployed >= capacity -> "$price · $fullAdvice"
            !affordable -> "$price · $shortageAdvice"
            else -> "$price · 选动物，再点左边"
        }
    }

    fun select(index: Int) {
        if (!planning || index !in shelves.indices) return
        val same = index == stock
        release()
        if (!same) stock = index
    }

    /** A third copy is merged only after the player chooses one of the matching
     * slots. It can be bought on a full board and can cascade to three stars. */
    fun matches(kind: ChessBeast, stars: Int = 1) =
        party.indices.filter { party[it] == ChessPiece(kind, stars) }

    fun promotion(kind: ChessBeast) = when {
        matches(kind).size < 2 -> 1
        matches(kind, 2).size < 2 -> 2
        else -> 3
    }

    // The shop, ability panel and final purchase must all describe the same piece.
    fun offer(kind: ChessBeast) = ChessPiece(kind, promotion(kind))

    fun canPlace(index: Int): Boolean {
        val kind = selected ?: return false
        if (!planning || coins < kind.cost || index !in party.indices) return false
        val pair = matches(kind)
        return if (pair.size == 2) index in pair else party[index] == null && deployed < capacity
    }

    fun tap(index: Int) {
        if (!planning || index !in party.indices) return
        note = ""
        val picked = selected
        when {
            picked != null -> {
                if (!canPlace(index)) {
                    note = placementHint(picked)
                    return
                }
                val piece = offer(picked)
                val rank = piece.stars
                val next = party.toMutableList()
                if (rank >= 2) matches(picked).forEach { next[it] = null }
                if (rank == 3) matches(picked, 2).forEach { next[it] = null }
                next[index] = piece
                party = next
                remember(piece)
                coins -= picked.cost
                cues.emit(if (rank > 1) GameCue.PROMOTE else GameCue.PLACE)
                val refill = when {
                    // Early tutorial: one pair is always within reach without shopping at random.
                    stage == 1 && wave == 1 && rank == 1 -> picked
                    rank == 1 && random.nextInt(4) == 0 -> picked
                    else -> pool.filterNot { it == picked }.random(random)
                }
                shelves = shelves.toMutableList().apply { this[stock] = refill }
                release()
                val bond = picked.clan.takeIf { it in bonds }
                note = (if (rank > 1) "升至 $rank 星" else "上阵") + "${picked.label} −${picked.cost} 金币" + when {
                    !ready -> " · 再答对 1 题可出战"
                    picked.clan == ChessClan.TIDE && tideBlocked -> " · 无月夜禁疗"
                    bond != null -> " · ${bond.label}族羁绊"
                    else -> " · 可出战"
                }
            }
            origin >= 0 -> {
                if (origin == index) {
                    release()
                    return
                }
                val moved = checkNotNull(focused)
                party = party.toMutableList().apply {
                    this[origin] = this[index]
                    this[index] = moved
                }
                cues.emit(GameCue.PLACE)
                release()
                note = "${moved.beast.label}换到第 ${chessRow(index) + 1} 行${if (chessFront(index)) "前排" else "后排"}"
            }
            party[index] != null -> origin = index
            else -> note = if (deployed >= capacity) fullAdvice
                else if (!affordable) shortageAdvice
                else "点商店里的动物，再点左边空格上阵"
        }
    }

    fun sell(expected: Int) {
        if (!canSell || origin != expected) return
        val item = checkNotNull(focused)
        party = party.toMutableList().apply { this[expected] = null }
        coins += item.resale
        cues.emit(GameCue.COIN)
        release()
        note = "送回${item.beast.label} +${item.resale} 金币"
    }

    private val affordable get() = shelves.any { it.cost <= coins && (deployed < capacity || promotion(it) > 1) }

    private val shortageAdvice get() = when {
        reward == null -> "金币不够，可换位或出战"
        ready -> "可出战，想招募先答题"
        else -> "先答题赚金币，再到商店选动物"
    }

    private fun availableMerge() = shelves.firstOrNull {
        promotion(it) > 1 && (coins >= it.cost || reward != null)
    }

    private val fullAdvice get() = when {
        availableMerge() != null -> "已满员，升星或换位"
        ready -> "已满员，换位或出战"
        else -> "已满员，换位或送回"
    }

    private fun placementHint(kind: ChessBeast): String {
        val rank = promotion(kind)
        val role = if (kind.healingBlocked(ground)) "只攻击" else kind.trick
        return when {
            // A correct answer cannot open up a fourth slot this round.
            deployed >= capacity && rank == 1 -> {
                val merge = availableMerge()
                if (merge == null) "本轮已满 · 取消后选队员送回"
                else "已满员 · 选${merge.label}升星，或取消"
            }
            coins < kind.cost && reward != null -> "还差 ${kind.cost - coins} 金币 · 先点上方答题"
            coins < kind.cost && !affordable -> "金币不够 · 取消后换位或出战"
            coins < kind.cost -> if (deployed == 0) "点一只更便宜的动物" else "金币不够 · 换便宜的或取消后出战"
            rank > 1 -> "点亮框里的${kind.label}，合成 $rank 星"
            else -> "${kind.label} · $role · 点左侧空位 −${kind.cost} 金币"
        }
    }

    val activeBoss: ChessBeast? get() {
        val beat = fight?.rounds?.getOrNull(ticks / ChessFight.TICKS) ?: return null
        val health = if (ticks % ChessFight.TICKS < ChessFight.IMPACT) beat.before else beat.after
        return enemy.indices.firstOrNull { i -> enemy[i]?.beast?.royal == true && health[i + 6] > 0 }
            ?.let { enemy[it]?.beast }
    }

    val hint: String get() {
        if (running) return when {
            ticks / ChessFight.TICKS >= 12 -> "决胜拍 · 停止回复，双方逐拍失去生命"
            ground == ChessGround.BELL -> "金钟响 · 每第三拍双方攻击翻倍"
            activeBoss != null -> "首领每第三拍发动绝招"
            else -> "${ground.label} · ${ground.rule}"
        }
        if (choosing) return "守住第 ${wave - 1} 轮 · 选一件装备"
        // A checkpoint may carry an old affordability hint from a missed tap.
        selected?.let { return placementHint(it) }
        // Only the displayed copy changes when resuming an older checkpoint.
        if (note.isNotEmpty()) return note.replace("星兽", "动物")
        focused?.let { return "${it.name} · 点另一格换位，原地再点取消" }
        return when {
            earned == 0 && deployed == 0 -> "先点上方答题，再去商店选动物"
            earned == 0 -> "本轮答对 1 题就能出战"
            deployed == 0 -> "点商店里的动物，再点左边空格上阵"
            deployed >= capacity -> fullAdvice
            !affordable -> shortageAdvice
            else -> "可出战，也可继续招募 · ${ground.label}"
        }
    }

    fun deploy() {
        if (!ready || origin >= 0 || stock >= 0) return
        release()
        ticks = 0
        fight = ChessFight(party + enemy, ground, charms)
    }

    fun toggleSpeed() {
        if (running) fast = !fast
    }

    override fun advance() {
        val battle = fight ?: return
        if (!running) return
        val previous = ticks
        val round = previous / ChessFight.TICKS
        val start = round * ChessFight.TICKS
        ticks += if (fast) 2 else 1
        fun crossed(event: Int) = previous < start + event && ticks >= start + event
        if (crossed(ChessFight.SWING)) cues.emit(GameCue.SWING)
        if (crossed(ChessFight.IMPACT)) {
            impactCount++
            cues.emit(GameCue.CLASH)
        }
        if (crossed(ChessFight.FALL)) {
            val beat = battle.rounds[round]
            if (beat.before.indices.any { beat.before[it] > 0 && beat.after[it] == 0 }) cues.emit(GameCue.KNOCKOUT)
        }
        if (ticks < battle.rounds.size * ChessFight.TICKS) return
        ticks = 0
        fight = null
        if (!battle.won) {
            if (rescued) {
                lastBattle = battle
                result = OrbitResult.LOST
            } else {
                rescued = true
                earned = 0
                restock(opening = true)
                note = RESCUE
            }
            return
        }
        enemy.filterNotNull().filter { it.beast.royal }.forEach(::remember)
        if (wave == route.waves.size) {
            lastBattle = battle
            result = OrbitResult.WON
            return
        }
        wave++
        earned = 0
        freeRoll = ChessCharm.PURSE in charms
        // Picks after rounds 1, 3, 5 and 7 let the squad grow without an
        // unbounded stack of permanent buffs or a modal after every battle.
        if (wave % 2 == 0) {
            prizes = usablePrizes(ChessCharm.entries.filterNot { it in charms }.shuffled(random))
        } else {
            note = "守住第 ${wave - 1} 轮 · 再答对 1 题可出战"
        }
        restock(opening = true)
    }

    // Keep the random stream and the other offer stable, including pending choices in v1 saves.
    internal fun usablePrizes(options: List<ChessCharm>): List<ChessCharm> {
        if (ground != ChessGround.ECLIPSE || ChessCharm.DEW !in options) return options.take(2)
        val replacement = options.getOrNull(2) ?: ChessCharm.entries.first { it !in charms && it !in options }
        return options.take(2).map { if (it == ChessCharm.DEW) replacement else it }
    }

    fun equip(charm: ChessCharm) {
        if (charm !in prizes || result != OrbitResult.PLAYING) return
        charms = charms + charm
        if (charm == ChessCharm.PURSE) {
            coins += 5
            freeRoll = true
        }
        prizes = emptyList()
        note = "${charm.label}已装备 · 再答对 1 题可出战"
    }

    override fun save(out: BattleWriter) = with(out) {
        writeInt(1)
        writeInt(stage)
        writeLong(random.state)
        writeInt(wave)
        writeInt(earned)
        writeInt(coins)
        writeBoolean(rescued)
        items(party) { piece -> optional(piece) { enum(it.beast); writeInt(it.stars) } }
        items(shelves) { enum(it) }
        writeInt(stock)
        writeInt(origin)
        items(charms) { enum(it) }
        items(prizes) { enum(it) }
        writeBoolean(freeRoll)
        writeUTF(profile())
        writeUTF(note)
        writeBoolean(running)
        writeInt(ticks)
        writeBoolean(fast)
        enum(result)
    }

    companion object {
        const val QUOTA = 3
        private val cycle = listOf(ChessGround.MEADOW, ChessGround.VINES, ChessGround.EMBERS, ChessGround.BROOK,
            ChessGround.RIDGE, ChessGround.ECLIPSE, ChessGround.BELL)
        private const val RESCUE = "护符救援 · 双方回满，答题重战本轮"

        fun load(stage: Int, input: BattleReader): ChessGame {
            require(input.readInt() == 1 && input.readInt() == stage)
            val game = ChessGame(stage, 0)
            game.apply {
                random.state = input.readLong()
                wave = input.readInt()
                earned = input.readInt()
                coins = input.readInt()
                rescued = input.readBoolean()
                party = input.items { optional { ChessPiece(enum(), readInt()) } }
                shelves = input.items { enum<ChessBeast>() }
                stock = input.readInt()
                origin = input.readInt()
                charms = input.items { enum<ChessCharm>() }.toSet()
                prizes = input.items { enum<ChessCharm>() }
                freeRoll = input.readBoolean()
                journal = decodeJournal(input.readUTF())
                note = input.readUTF()
                val fighting = input.readBoolean()
                ticks = input.readInt()
                fast = input.readBoolean()
                result = input.enum()
                require(wave in 1..route.waves.size && earned in 0..QUOTA && coins in 0..120)
                require(party.size == 6 && deployed <= capacity && party.none { it?.beast?.royal == true })
                require(shelves.size == 3 && shelves.all { it in pool })
                require(stock in -1..2 && origin in -1..5 && (origin < 0 || stock < 0 && focused != null))
                require(prizes.size <= 2 && prizes.distinct() == prizes && prizes.none { it in charms })
                require(charms.size + (if (choosing) 1 else 0) == wave / 2)
                prizes = usablePrizes(prizes)
                if (note.startsWith("护符救援")) note = RESCUE
                if (tideBlocked && (note.contains("潮族羁绊") || note.contains("潮族联手"))) note = "无月夜 · 潮族本轮无法回复"
                require(!freeRoll || ChessCharm.PURSE in charms)
                if (fighting) {
                    require(ready && origin == -1 && stock == -1)
                    fight = ChessFight(party + enemy, ground, charms)
                    require(ticks in 0 until checkNotNull(fight).rounds.size * ChessFight.TICKS)
                } else require(ticks == 0)
            }
            return game
        }
    }
}
