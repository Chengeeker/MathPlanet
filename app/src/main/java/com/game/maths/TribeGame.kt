package com.game.maths

internal enum class TribePage(val title: String) {
    HOME("家园"), TRAIN("训练"), PLAN("布阵"), ROUTE("航线"), BATTLE("交战"), REPORT("战报")
}
internal enum class TribeDecision { MOVE, RECYCLE, RISK }

/** No real-time building timers. Every command flag comes from a solved problem in
 * this voyage. The persistent economy helps, but a fort cannot sail by itself. */
internal class TribeGame(
    override val stage: Int,
    private val seed: Long,
    profile: String
) : OrbitGame {
    override val cues = GameCues()
    val voyage = TribeVoyage.at(stage, seed)
    val island = TribeIsland.read(profile)
    var page = TribePage.HOME
        private set
    var cell = -1
        private set
    var recipe: TribeBuilding? = null
        private set
    var trainee = TribeUnit.SHIELD
        private set
    var decision: TribeDecision? = null
        private set
    var waveIndex = 0
        private set
    val wave get() = voyage.waves[waveIndex]
    val phase get() = "第 ${waveIndex + 1}/${voyage.waves.size} 站 · ${wave.name}"
    var hearts = HEARTS
        private set
    var flags = 0
        private set
    var used = 0
        private set
    var frame = 0
        private set
    override var impactCount = 0
        private set
    private val enemies = IntArray(3) { wave.targets[it]?.hp ?: 0 }
    private val formation = List(3) { mutableListOf<TribeUnit>() }
    // An old save may already have committed a sortie (or quoted its risks).
    private var legacySortie = false
    var lane = enemies.indexOfFirst { it > 0 }
        private set
    var notice = ""
        private set

    override var result = OrbitResult.PLAYING
        private set
    override val running get() = page == TribePage.BATTLE && result == OrbitResult.PLAYING
    private val ready get() = !running && result == OrbitResult.PLAYING && decision == null
    private val onIsland get() = ready && page == TribePage.HOME
    private val planning get() = ready && page == TribePage.PLAN
    val canSail get() = !voyage.builder || island.buildings > 0
    val stock get() = island.stock
    val harvest get() = if (stage > 4) 2 else 1
    val collection get() = island.accepted(island.income * harvest)
    val assigned get() = formation.sumOf { it.size }
    val gainFlag get() = minOf(harvest, FLAGS - flags - assigned)
    val committed get() = used + assigned
    val overBudget get() = committed > voyage.thrifty
    // Even with max ranks and support, some coasts require two squads. Reserve
    // those flags too, without assuming a particular build for the later islands.
    private fun required(w: TribeWave, row: Int, hp: Int): Int {
        if (hp == 0) return 0
        val counter = requireNotNull(w.targets[row]).foe.counter
        val bestFirst = basePower(counter, TribeIsland.MAX_RANK, true, w.defending, 0, null)
        return if (hp > TribeIsland.SUPPORT + bestFirst) 2 else 1
    }
    private val reserves = voyage.waves.map { w ->
        w.targets.indices.sumOf { required(w, it, w.targets[it]?.hp ?: 0) }
    }
    private fun required(row: Int) = required(wave, row, hp(row))
    private val unavoidable get() = used + (waveIndex + 1 until reserves.size).sumOf { reserves[it] } +
        enemies.indices.sumOf { required(it) }
    val minimumFlags get() = unavoidable + enemies.indices.sumOf { (formation[it].size - required(it)).coerceAtLeast(0) }
    fun nextExceedsBudget(row: Int) = needsSquad(row) &&
        minimumFlags + (if (formation[row].size < required(row)) 0 else 1) > voyage.thrifty
    override val status get() = "木 ${stock.wood} 石 ${stock.stone} 旗 $flags"
    override val reward: String? get() = when {
        !ready || page == TribePage.REPORT -> null
        gainFlag > 0 -> if (collection.wood + collection.stone > 0) "答题采集 +${gainFlag}旗" else "答题 +$gainFlag 旗"
        collection.wood + collection.stone > 0 -> "答题采集"
        else -> null
    }
    override val idleLabel get() = when {
        result != OrbitResult.PLAYING -> "已结算"
        running -> "交战中"
        decision == TribeDecision.MOVE -> "正在移动"
        decision != null -> "等待确认"
        page == TribePage.REPORT -> "查看战报"
        else -> "仓库已满"
    }

    val incomeLine get() = when {
        collection.wood + collection.stone == 0 && gainFlag == 0 -> "仓库和令旗已满"
        collection.wood + collection.stone == 0 -> "仓库已满，答对只得 $gainFlag 旗"
        else -> "答对 +${collection.wood} 木 +${collection.stone} 石" + if (gainFlag > 0) " +$gainFlag 旗" else "，旗已满"
    }

    override val score get() = when {
        result != OrbitResult.WON -> 0
        hearts < HEARTS -> 1
        used > voyage.thrifty -> 2
        else -> 3
    }
    override val scoreUnit get() = "星"
    override val summary get() = if (result == OrbitResult.WON)
        "家园耐久 $hearts/$HEARTS，共用 $used 面令旗。保持满耐久且用旗不超过 ${voyage.thrifty} 面可得三星。"
    else "家园耐久用完了。下一次按敌人图标配兵，让每路战力都够用。建筑和训练等级已保留。"

    override fun profile() = island.encode()

    override fun earn() {
        if (reward == null) return
        island.collect(harvest)
        flags += gainFlag
        notice = ""
    }

    fun show(next: TribePage) {
        if (!ready || page == TribePage.REPORT || next == TribePage.REPORT || next == TribePage.BATTLE) return
        if (next == page) return
        page = next
        cell = -1
        recipe = null
        notice = ""
    }

    fun pick(index: Int) {
        if (page != TribePage.HOME || index !in 0 until TribeIsland.CELLS || result != OrbitResult.PLAYING) return
        if (decision == TribeDecision.MOVE) {
            if (index == cell) {
                cancel()
                return
            }
            if (!island.move(cell, index)) {
                notice = "大本营不能移动，换一块地吧"
                return
            }
            decision = null
            cell = index
            notice = "移动成功"
        } else if (onIsland) {
            cell = if (index == cell) -1 else index
            recipe = null
            notice = ""
        }
    }

    fun preview(type: TribeBuilding) {
        if (!onIsland || cell < 0 || island.buildReason(cell, type) != null) return
        recipe = type
        notice = ""
    }

    fun construct(type: TribeBuilding, plot: Int = cell) {
        if (!onIsland || plot != cell || recipe != type || !island.build(cell, type)) return
        cues.emit(GameCue.BUILD)
        recipe = null
        notice = "${type.title}建好了"
    }

    fun improve(current: TribeSite, plot: Int = cell) {
        if (!onIsland || plot != cell || island.site(cell) != current || !island.upgrade(cell)) return
        cues.emit(GameCue.BUILD)
        notice = "${current.type.title}升到 ${current.level + 1} 级"
    }

    fun locate(type: TribeBuilding) {
        if (!ready || page !in listOf(TribePage.HOME, TribePage.TRAIN)) return
        val known = island.find(type)
        val empty = (0 until TribeIsland.CELLS).firstOrNull { island.site(it) == null }
        show(TribePage.HOME)
        cell = known.takeIf { it >= 0 } ?: empty ?: -1
        recipe = if (known == -1 && empty != null) type else null
        notice = if (cell < 0) "地块已满，可选一座建筑回收" else ""
    }

    fun rearrange(recycle: Boolean) {
        if (!onIsland || cell == TribeIsland.HALL || island.site(cell) == null) return
        decision = if (recycle) TribeDecision.RECYCLE else TribeDecision.MOVE
        notice = ""
    }

    fun confirmRecycle() {
        if (decision != TribeDecision.RECYCLE || !island.recycle(cell)) return
        decision = null
        notice = "已回收，可重新建造"
    }

    fun selectUnit(unit: TribeUnit) {
        if (ready && page == TribePage.TRAIN) {
            trainee = unit
            notice = ""
        }
    }

    fun train(unit: TribeUnit, rank: Int) {
        if (!ready || page != TribePage.TRAIN || unit != trainee || rank != island.rank(unit)) return
        if (island.train(unit)) {
            cues.emit(GameCue.MARCH)
            notice = "${unit.title}升到 ${rank + 1} 级"
        }
    }

    fun hp(row: Int) = enemies.getOrElse(row) { 0 }
    fun enemy(row: Int) = wave.targets.getOrNull(row)?.foe
    fun team(row: Int): List<TribeUnit> = formation[row]
    fun mark(row: Int) {
        if (!planning || hp(row) <= 0) return
        lane = row
        notice = ""
    }

    fun covered(row: Int) = hp(row) > 0 && formation[row].isNotEmpty() && strength(row) >= hp(row)

    fun needsSquad(row: Int) = planning && canSail && row == lane && hp(row) > 0 &&
        formation[row].size < SQUADS && !covered(row)

    val canReplace get() = planning && canSail && formation[lane].isNotEmpty() && !covered(lane) &&
        support(lane) + power(lane, 0, requireNotNull(enemy(lane)).counter) >= hp(lane)

    val orderAdvice: String get() = when {
        !canSail -> "回家园建箭塔"
        hearts == HEARTS && unavoidable > voyage.thrifty -> "最多二星"
        hearts == HEARTS && minimumFlags > voyage.thrifty -> "超标·可撤"
        canReplace -> "撤回换${requireNotNull(enemy(lane)).counter.title}"
        hearts == HEARTS && nextExceedsBudget(lane) -> "再派超标"
        needsSquad(lane) && flags == 0 -> "先答题拿旗"
        formation[lane].isEmpty() -> "点兵种派兵"
        else -> "点兵撤回"
    }

    fun add(row: Int, unit: TribeUnit) {
        if (!needsSquad(row) || flags == 0) return
        flags--
        formation[row].add(unit)
        cues.emit(GameCue.MARCH)
        notice = ""
    }

    fun withdraw(row: Int, index: Int) {
        if (!planning || row != lane || index !in formation[row].indices) return
        formation[row].removeAt(index)
        flags++
        notice = "已退回 1 面令旗"
    }

    // A matching unit can follow a different squad for a combo. Off-target repeats
    // lose power. Matching units always retain their old guaranteed minimum.
    fun combo(row: Int, index: Int, unit: TribeUnit): Int {
        if (legacySortie || index <= 0) return 0
        val previous = formation[row].getOrNull(index - 1) ?: return 0
        val matches = enemy(row)?.counter == unit
        return when {
            previous != unit && matches -> 3
            previous == unit && !matches -> -2
            else -> 0
        }
    }

    private fun basePower(
        unit: TribeUnit, rank: Int, counter: Boolean, defending: Boolean, index: Int, previous: TribeUnit?
    ): Int {
        val talent = when (unit) {
            TribeUnit.SHIELD -> index == 0
            TribeUnit.ARCHER -> index > 0 && previous == TribeUnit.SHIELD
            TribeUnit.RAM -> !defending
            TribeUnit.RIDER -> defending
        }
        return 2 + rank + (if (counter) 4 else 0) + (if (talent) 2 else 0)
    }

    fun power(row: Int, index: Int, unit: TribeUnit) =
        basePower(unit, island.rank(unit), enemy(row)?.counter == unit, wave.defending,
            index, formation[row].getOrNull(index - 1)) + combo(row, index, unit)

    fun support(row: Int) = enemy(row)?.let { island.support(row, it, wave.defending) } ?: 0
    fun strength(row: Int, count: Int = SQUADS): Int {
        var total = support(row)
        for (i in 0 until minOf(count, formation[row].size)) total += power(row, i, formation[row][i])
        return total
    }

    val uncovered get() = enemies.indices.firstOrNull { hp(it) > 0 && formation[it].isEmpty() }
    val atRisk get() = enemies.indices.filter { hp(it) > strength(it) }
    val cleared get() = enemies.all { it == 0 }
    val canLaunch get() = planning && canSail && !cleared && uncovered == null
    val nextRow get() = enemies.indices.firstOrNull { it != lane && hp(it) > 0 &&
        (formation[it].isEmpty() || hp(it) > strength(it)) }

    fun launch() {
        if (!planning) return
        val skipped = uncovered
        if (!canSail) {
            notice = "先回家园，建一座建筑"
        } else if (skipped != null) {
            lane = skipped
            notice = "${TribeCoast.entries[lane].title}还需要派兵"
        } else if (atRisk.isNotEmpty()) decision = TribeDecision.RISK
        else if (canLaunch) begin()
    }

    fun confirmRisk() {
        if (decision == TribeDecision.RISK) begin()
    }

    private fun begin() {
        decision = null
        notice = ""
        page = TribePage.BATTLE
        cues.emit(GameCue.SAIL)
        frame = 0
    }

    /** Frame zero through the last strike share the same immutable deployment.
     * The preview, impact animation and resolution read the exact same formula. */
    val firing get() = frame / SHOT_FRAMES - 1
    val response get() = formation.maxOf { it.size } + 1
    private val duration get() = (response + 2) * SHOT_FRAMES
    val flight get() = (frame % SHOT_FRAMES).toFloat() / (SHOT_FRAMES - 1)
    fun attackPower(row: Int, volley: Int = firing): Int {
        if (hp(row) <= 0 || volley < 0) return 0
        if (volley == 0) return support(row)
        if (volley == response) return if (hp(row) > strength(row)) 1 else 0
        if (hp(row) <= strength(row, volley - 1)) return 0
        val unit = formation[row].getOrNull(volley - 1) ?: return 0
        return power(row, volley - 1, unit)
    }
    fun visibleHp(row: Int): Int {
        if (page != TribePage.BATTLE || firing < 0) return hp(row)
        val hits = firing + if (frame % SHOT_FRAMES >= TRIBE_CONTACT) 1 else 0
        return (hp(row) - if (hits == 0) 0 else strength(row, hits - 1)).coerceAtLeast(0)
    }

    override fun advance() {
        if (!running) return
        frame++
        if (frame % SHOT_FRAMES == TRIBE_RELEASE && firing >= 0 && enemies.indices.any { attackPower(it) > 0 }) {
            cues.emit(GameCue.VOLLEY)
        }
        if (frame % SHOT_FRAMES == TRIBE_CONTACT && enemies.indices.any { attackPower(it) > 0 }) {
            impactCount++
            cues.emit(GameCue.SPLASH)
        }
        if (frame < duration) return
        val misses = atRisk
        used += assigned
        for (row in enemies.indices) {
            enemies[row] = (hp(row) - strength(row)).coerceAtLeast(0)
            formation[row].clear()
        }
        frame = 0
        legacySortie = false
        hearts = (hearts - misses.size).coerceAtLeast(0)
        when {
            hearts == 0 -> result = OrbitResult.LOST
            cleared && waveIndex == voyage.waves.lastIndex -> result = OrbitResult.WON
            else -> {
                page = TribePage.REPORT
                notice = if (cleared) "本次作战成功，家园耐久 $hearts/$HEARTS。"
                else misses.joinToString("、") { TribeCoast.entries[it].title } +
                    "还需支援，耐久 −${misses.size}。对手失去的体力不会恢复。"
            }
        }
    }

    fun continueVoyage() {
        if (page != TribePage.REPORT || !ready) return
        if (cleared) {
            waveIndex++
            enemies.indices.forEach { enemies[it] = wave.targets[it]?.hp ?: 0 }
        }
        lane = enemies.indexOfFirst { it > 0 }
        page = TribePage.PLAN
        notice = ""
    }

    override fun cancel(): Boolean {
        if (running || result != OrbitResult.PLAYING || page == TribePage.REPORT) return false
        legacySortie = false
        when {
            decision != null -> decision = null
            recipe != null -> recipe = null
            cell >= 0 -> cell = -1
            page == TribePage.ROUTE -> show(TribePage.PLAN)
            page != TribePage.HOME -> show(TribePage.HOME)
            else -> return false
        }
        notice = ""
        return true
    }

    override fun save(out: BattleWriter) = with(out) {
        writeByte(if (legacySortie) 1 else 2)
        writeLong(seed)
        writeUTF(profile())
        enum(page)
        writeInt(cell)
        enumOrNull(recipe)
        enum(trainee)
        enumOrNull(decision)
        writeInt(waveIndex)
        writeInt(hearts)
        writeInt(flags)
        writeInt(used)
        writeInt(frame)
        items(enemies.asList()) { writeInt(it) }
        items(formation) { row -> items(row) { enum(it) } }
        writeInt(lane)
        writeUTF(notice)
        enum(result)
    }

    companion object {
        const val HEARTS = 3
        const val FLAGS = 9
        const val SQUADS = 3
        const val SHOT_FRAMES = 12
        const val FRAMES = 6 * SHOT_FRAMES

        fun load(stage: Int, reader: BattleReader): TribeGame = with(reader) {
            val version = readUnsignedByte()
            require(version in 1..2)
            val game = TribeGame(stage, readLong(), readUTF())
            game.page = enum()
            game.cell = readInt()
            game.recipe = enumOrNull()
            game.trainee = enum()
            game.decision = enumOrNull()
            game.legacySortie = version == 1 &&
                (game.page == TribePage.BATTLE || game.decision == TribeDecision.RISK)
            game.waveIndex = readInt()
            game.hearts = readInt()
            game.flags = readInt()
            game.used = readInt()
            game.frame = readInt()
            val hp = items { readInt() }
            val troops = items { items { enum<TribeUnit>() } }
            game.lane = readInt()
            game.notice = readUTF()
            game.result = enum()
            with(game) {
                require(waveIndex in voyage.waves.indices && cell in -1 until TribeIsland.CELLS)
                require(lane in enemies.indices && hp.size == enemies.size && troops.size == formation.size)
                require(hearts in 0..HEARTS && used in 0..256 && flags in 0..FLAGS)
                require(hearts > 0 || result == OrbitResult.LOST)
                require(frame in 0 until FRAMES && (frame == 0 || running))
                for (r in enemies.indices) {
                    require(hp[r] in 0..(wave.targets[r]?.hp ?: 0))
                    require(troops[r].size <= SQUADS && (hp[r] > 0 || troops[r].isEmpty()))
                    enemies[r] = hp[r]
                    formation[r].addAll(troops[r])
                }
                require(flags + assigned <= FLAGS)
                require(page == TribePage.HOME || cell == -1 && recipe == null)
                require(recipe?.let { island.buildReason(cell, it) == null } != false)
                require(page == TribePage.REPORT || result != OrbitResult.PLAYING || hp[lane] > 0)
                require(!running || canSail && uncovered == null && frame < duration)
                require(page != TribePage.REPORT || !cleared || waveIndex < voyage.waves.lastIndex)
                when (decision) {
                    TribeDecision.RISK -> require(page == TribePage.PLAN && canSail && uncovered == null && atRisk.isNotEmpty())
                    TribeDecision.RECYCLE, TribeDecision.MOVE -> require(page == TribePage.HOME &&
                        cell != TribeIsland.HALL && island.site(cell) != null)
                    null -> Unit
                }
            }
            game
        }
    }
}
