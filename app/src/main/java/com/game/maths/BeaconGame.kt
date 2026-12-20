package com.game.maths

/** A wave is funded by real answers, then launched by a separate player action. */
internal class BeaconGame(
    override val stage: Int, seed: Long, profile: String = "", private val originalOpening: Boolean = false
) : OrbitGame {
    override val cues = GameCues()
    val map = if (originalOpening) BeaconStages.originalOpening[stage - 1] else BeaconStages.all[stage - 1]
    val battle = BeaconCombat(map, seed)
    var answers = 0
        private set
    var card: BeaconKind? = null
        private set
    var towerCell: Int? = null
        private set
    var preview: Int? = null
        private set
    var sale = false
        private set
    var guide = false
        private set
    var doubleSpeed = false
        private set
    val tower get() = towerCell?.let(battle.towers::get)
    val maxAnswers get() = if (battle.wave == 1 && stage >= 7) 3 else 2
    val ready get() = editable && !battle.live && battle.towers.isNotEmpty() && answers > 0
    val reinforce get() = !battle.live && stage <= 2 && battle.wave > 1 &&
        battle.towers.values.singleOrNull()?.level == 1
    private val playable get() = result == OrbitResult.PLAYING && !guide
    private val editable get() = playable && !sale

    init { mergeProfile(profile) }

    override var result = OrbitResult.PLAYING
        private set
    override val impactCount get() = battle.impacts
    override val running get() = editable && battle.moving
    override val holdingFrame get() = battle.moving && (guide || sale)
    override val reward get() = if (editable && answers < maxAnswers) "答题 +4 晶石" else null
    override val idleLabel get() = when {
        guide -> "图鉴中"
        sale -> "确认中"
        result != OrbitResult.PLAYING -> "已结算"
        else -> "本波已领完"
    }
    override val status get() = with(battle) {
        val label = when (result) {
            OrbitResult.WON -> "守住 "
            OrbitResult.LOST -> "失守 "
            else -> if (live) "第" else "备战 "
        }
        "$label$wave/${map.waves.size} 波 · ${lives} 心"
    }
    override val score get() = with(battle) { lives * 100 + kills * 10 + cleared * 25 + crystals }
    override val summary get() = with(battle) {
        val first = if (lives > 0) "守住 $wave 波 · 剩 ${lives} 颗心" else
            "第 $wave 波 · ${breach?.title ?: "敌人"}碰到了灯笼"
        val end = if (lives > 0) "剩余 $crystals 晶石" else breach?.let(map::enemyTip).orEmpty()
        "$first\n击退 $kills 只 · 清除障碍 $cleared/${map.blocks.size} 处\n$end"
    }

    override fun profile() = battle.discovered.sortedBy { it.ordinal }.joinToString(",") { it.name }
    override fun mergeProfile(latest: String) {
        if (latest.isEmpty()) return
        require(latest.length <= 256)
        latest.split(',').forEach { battle.discovered += BeaconFoe.valueOf(it) }
    }

    override fun earn() {
        if (reward == null) return
        answers++
        battle.crystals += 4
        if (card == null) battle.note("答对了 · 晶石 +4") else battle.notice = ""
    }

    fun guide(show: Boolean) {
        if (result == OrbitResult.PLAYING && !sale) guide = show
    }

    fun speed() {
        if (editable) doubleSpeed = !doubleSpeed
    }

    override fun cancel(): Boolean {
        if (result != OrbitResult.PLAYING) return false
        when {
            guide -> guide = false
            sale -> sale = false
            towerCell != null -> towerCell = null
            card != null -> { card = null; preview = null }
            preview != null -> preview = null
            battle.markedCell != null || battle.markedId != null -> battle.clearFocus()
            else -> return false
        }
        return true
    }

    fun towerChoices(index: Int): List<BeaconKind> =
        if (index in battle.blocks || index in battle.towers) emptyList()
        else map.reachesRoad.getOrNull(index).orEmpty()

    fun canPlace(kind: BeaconKind, index: Int) = kind in towerChoices(index)

    // Old checkpoints can contain a preview on any patch of grass. Keep it
    // readable, but never draw a build ring or suggest buying out of range.
    val visiblePreview: Int? get() = preview?.takeIf { index ->
        val pick = card
        if (pick == null) towerChoices(index).isNotEmpty() else canPlace(pick, index)
    }

    fun siteAdvice(index: Int): String {
        val choices = towerChoices(index)
        if (choices.isEmpty()) return "离路太远，这格不能建塔"
        if (choices.size == map.towers.size) return "选好塔，再点亮格确认"
        val names = choices.joinToString("、") { it.title }
        return if (card == null) "这格只能建$names" else "射程不够，这格能建$names"
    }

    fun choose(kind: BeaconKind) {
        if (!editable || kind !in map.towers) return
        towerCell = null
        card = if (card == kind) null else kind
        if (card == null) preview = null
        battle.notice = ""
    }

    fun enemyOn(index: Int): BeaconUnit? = battle.enemies.filter { it.cell == index }
        .minByOrNull { it.remaining }

    /** A press follows one live enemy. Never redirect a release to its replacement. */
    fun canFocus(id: Int) = editable && battle.live && card == null && battle.enemies.any { it.id == id }

    fun focus(id: Int) {
        if (!canFocus(id)) return
        towerCell = null
        preview = null
        battle.notice = ""
        battle.markedId = id.takeIf { it != battle.markedId }
        battle.markedCell = null
    }

    /** A tile can be held while a chest breaks or a kill pays out. Recheck both
     * the selected tower and whether the original gesture could spend crystals. */
    fun tap(index: Int, expected: BeaconKind? = card, allowBuild: Boolean = true) {
        if (!editable || index !in 0 until BEACON_SIZE || card != expected) return
        if (!allowBuild && expected != null && battle.crystals >= expected.price && canPlace(expected, index)) return
        battle.notice = ""
        val pick = card
        if (pick != null) {
            preview = null
            when {
                index in map.path -> battle.note("道路上不能建塔")
                index in battle.blocks -> battle.note("先取消炮塔选择，再点障碍清理")
                index in battle.towers -> battle.note("这里已经有塔")
                !canPlace(pick, index) -> battle.note(siteAdvice(index))
                battle.crystals < pick.price -> {
                    preview = index
                }
                else -> {
                    battle.crystals -= pick.price
                    battle.towers[index] = BeaconTower(index, pick)
                    cues.emit(GameCue.TOWER)
                    card = null
                    preview = null
                    battle.note("建好${pick.title} · 晶石 −${pick.price}")
                }
            }
            return
        }
        val previous = towerCell
        towerCell = null
        preview = null
        when {
            index in battle.towers -> towerCell = index.takeIf { it != previous }
            index in battle.blocks -> {
                battle.markedCell = index.takeIf { it != battle.markedCell }
                battle.markedId = null
            }
            index in map.path -> {
                val unit = enemyOn(index)
                if (unit == null) {
                    battle.note(if (index == map.end) "保护这盏灯笼" else "敌人沿这条路走")
                } else focus(unit.id)
            }
            else -> preview = index
        }
    }

    fun clearFocus() {
        if (editable) battle.clearFocus()
    }

    fun upgrade(cell: Int, fromLevel: Int) {
        val t = tower ?: return
        if (!editable || t.cell != cell || t.level != fromLevel || t.level >= 3) return
        val price = t.upgrade
        if (battle.crystals < price) return
        battle.crystals -= price
        t.level++
        cues.emit(GameCue.UPGRADE)
        battle.note("${t.kind.title}升到 ${t.level} 星 · 晶石 −$price")
    }

    fun changeAim(cell: Int) {
        val t = tower ?: return
        if (editable && t.cell == cell) t.aim = BeaconAim.entries[(t.aim.ordinal + 1) % BeaconAim.entries.size]
    }

    fun canSell(t: BeaconTower) = battle.towers.size > 1 ||
        battle.crystals + t.refund >= map.towers.minOf { it.price } || answers < maxAnswers

    fun offerSale(cell: Int) {
        val t = tower ?: return
        if (editable && t.cell == cell && canSell(t)) sale = true
    }

    fun sell(cell: Int) {
        val t = tower ?: return
        if (!playable || !sale || t.cell != cell || !canSell(t)) return
        battle.towers.remove(t.cell)
        battle.crystals += t.refund
        battle.note("已拆除${t.kind.title} · 晶石 +${t.refund}")
        if (battle.markedCell != null && !battle.breaking) battle.clearFocus()
        towerCell = null
        sale = false
    }

    fun launch() {
        if (!ready) return
        towerCell = null
        preview = null
        card = null
        battle.start()
        cues.emit(GameCue.WAVE)
    }

    override fun advance() {
        if (!running) return
        repeat(if (doubleSpeed) 2 else 1) {
            if (!running) return
            val killsBefore = battle.kills
            val lives = battle.lives
            val cleared = battle.cleared
            val hits = battle.impacts
            battle.tick(continued = it > 0)
            when {
                battle.lives < lives -> cues.emit(GameCue.LAMP)
                battle.cleared > cleared -> cues.emit(GameCue.CLEAR)
                battle.impacts != hits -> cues.emit(when (battle.beams.lastOrNull()?.kind) {
                    BeaconKind.ICE -> GameCue.ICE
                    BeaconKind.RAY -> GameCue.PRISM
                    BeaconKind.BOMB -> GameCue.BURST
                    BeaconKind.FORK -> GameCue.ARC
                    BeaconKind.WIND -> GameCue.GUST
                    else -> GameCue.BOLT
                })
            }
            if (!battle.live) return@repeat
            if (battle.lives == 0 || battle.remaining == 0) {
                battle.live = false
                battle.clearFocus()
                card = null
                preview = null
                towerCell = null
                when {
                    battle.lives == 0 -> result = OrbitResult.LOST
                    battle.wave == map.waves.size -> result = OrbitResult.WON
                    else -> {
                        val bonus = battle.kills / 4 - killsBefore / 4
                        val prize = if (bonus > 0) " · 晶石 +$bonus" else ""
                        battle.note("第 ${battle.wave} 波守住了$prize")
                        battle.wave++
                        battle.spawned = 0
                        battle.spawnDelay = 0
                        battle.towers.values.forEach { t -> t.cooldown = 0 }
                        answers = 0
                    }
                }
                return
            }
        }
    }

    /** Focus and resource hints are recomputed from the current board, even when dimmed by a dialog. */
    val hint: String get() {
        if (result == OrbitResult.WON) return "守住了全部 ${map.waves.size} 波！"
        if (result == OrbitResult.LOST) return "${battle.breach?.title ?: "敌人"}碰到了灯笼"
        val selected = card
        val ore = battle.markedCell?.let(battle.blocks::get)
        val target = battle.enemies.firstOrNull { it.id == battle.markedId }
        val note = battle.notice.takeIf { it.isNotBlank() && battle.noticeUntil > battle.clock }
            ?.replace("星灯", "灯笼") // Old checkpoints include the last message verbatim.
        if (selected != null) {
            if (note != null) return note
            preview?.let { if (!canPlace(selected, it)) return siteAdvice(it) }
            val shortage = selected.price - battle.crystals
            if (shortage > 0) return "还差 $shortage 晶石 · " + when {
                answers < maxAnswers -> "点上方答题"
                battle.live && battle.remaining >= 4 - battle.kills % 4 ->
                    "再击退 ${4 - battle.kills % 4} 只可得 1"
                battle.blocks.isNotEmpty() -> "可换塔或先清除障碍"
                else -> "本波先用现有塔"
            }
            if (preview != null) return "再点亮格建${selected.title}，点原卡取消"
            return "${selected.title} · 点亮格建造，点原卡取消"
        }
        if (ore != null) return "${ore.kind.title} ${ore.hp}/${ore.kind.hp} · 晶石 +${ore.kind.loot}，" +
            if (battle.breaking) "再点可停" else "附近还缺塔"
        if (target != null) return "集火${target.kind.title} · ${target.hp}/${target.maxHp}"
        preview?.let { return siteAdvice(it) }
        if (battle.towers.isEmpty()) return when {
            battle.crystals < 4 -> "点上方答题，赚晶石建塔"
            else -> "先选炮塔，再点亮格建造"
        }
        if (reinforce && answers > 0) return "飞耳跑得快，点塔升级或再建一座"
        if (note != null) return note
        if (!battle.live) return if (answers == 0) "本波先答对一题" else "点障碍清理，点塔升级"
        return if (battle.spawned < battle.script.size)
            "下一只 · ${battle.script[battle.spawned].title}，点敌人集火" else "还有 ${battle.remaining} 只 · 点敌人集火"
    }

    override fun save(out: BattleWriter) = with(out) {
        writeInt(if (stage <= 2 && !originalOpening) 2 else 1)
        writeLong(battle.random.state)
        writeUTF(profile())
        writeInt(answers)
        enumOrNull(card)
        optional(towerCell) { writeInt(it) }
        optional(preview) { writeInt(it) }
        writeBoolean(sale)
        writeBoolean(guide)
        writeBoolean(doubleSpeed)
        enum(result)
        writeInt(battle.lives)
        writeInt(battle.crystals)
        writeInt(battle.wave)
        writeInt(battle.nextId)
        writeInt(battle.spawned)
        writeInt(battle.spawnDelay)
        writeInt(battle.entrance)
        writeInt(battle.kills)
        writeInt(battle.escaped)
        writeInt(battle.clock)
        writeBoolean(battle.live)
        enumOrNull(battle.breach)
        optional(battle.markedCell) { writeInt(it) }
        optional(battle.markedId) { writeInt(it) }
        writeUTF(battle.notice)
        writeInt(battle.noticeUntil)
        items(battle.towers.values) {
            writeInt(it.cell); enum(it.kind); writeInt(it.level); writeInt(it.cooldown)
            enum(it.aim); writeBoolean(it.fired); writeFloat(it.heading)
        }
        items(battle.blocks.values) { writeInt(it.cell); writeInt(it.hp) }
        items(battle.enemies) {
            writeInt(it.id); enum(it.kind); writeInt(it.lane); writeInt(it.maxHp); writeInt(it.hp)
            writeInt(it.age); writeInt(it.slow); writeInt(it.pushed); writeInt(it.flash)
            writeInt(it.healed); writeFloat(it.distance)
        }
        items(battle.beams) {
            writeFloat(it.from.x); writeFloat(it.from.y); writeFloat(it.to.x); writeFloat(it.to.y)
            enum(it.kind); writeInt(it.ticks)
        }
    }

    companion object {
        fun load(stage: Int, input: BattleReader): BeaconGame = with(input) {
            fun intIn(values: IntRange) = readInt().also { require(it in values) }
            fun readPoint(): BeaconPoint {
                val x = readFloat().also { require(it in 0f..BEACON_W.toFloat()) }
                val y = readFloat().also { require(it in 0f..BEACON_H.toFloat()) }
                return BeaconPoint(x, y)
            }
            val version = intIn(1..2)
            val g = BeaconGame(stage, readLong(), readUTF(), originalOpening = version == 1 && stage <= 2)
            val b = g.battle
            val map = g.map
            g.answers = readInt()
            g.card = enumOrNull<BeaconKind>()?.also { require(it in map.towers) }
            g.towerCell = optional { readInt() }
            g.preview = optional { intIn(0 until BEACON_SIZE) }
            g.sale = readBoolean()
            g.guide = readBoolean()
            g.doubleSpeed = readBoolean()
            g.result = enum()
            b.lives = intIn(0..map.hearts)
            b.crystals = intIn(0..1000)
            b.wave = intIn(1..map.waves.size)
            b.nextId = intIn(1..1000)
            b.spawned = intIn(0..b.script.size)
            b.spawnDelay = intIn(0..map.interval + 2)
            b.entrance = intIn(map.roads.indices)
            b.kills = intIn(0..b.nextId)
            b.escaped = intIn(0..b.nextId)
            b.clock = intIn(0..10_000_000)
            b.live = readBoolean()
            b.breach = enumOrNull<BeaconFoe>()
            b.markedCell = optional { readInt() }
            b.markedId = optional { readInt() }
            b.notice = readUTF().also { require(it.length <= 128) }
            b.noticeUntil = intIn(0..b.clock + 42)
            // The stream stores towers before remaining obstacles. A cleared tile may now hold a tower.
            b.blocks.clear()
            items {
                val cell = intIn(0 until BEACON_SIZE)
                val kind = enum<BeaconKind>()
                require(g.canPlace(kind, cell))
                val t = BeaconTower(cell, kind)
                t.level = intIn(1..3)
                t.cooldown = intIn(0..kind.interval)
                t.aim = enum()
                t.fired = readBoolean()
                t.heading = readFloat().also { require(it.isFinite()) }
                b.towers[cell] = t
            }
            items {
                val cell = readInt()
                val ore = BeaconOre(cell, requireNotNull(map.blocks[cell]))
                ore.hp = intIn(1..ore.kind.hp)
                require(cell !in b.towers && b.blocks.put(cell, ore) == null)
            }
            b.enemies += items {
                val id = intIn(1 until b.nextId)
                val kind = enum<BeaconFoe>()
                val lane = intIn(map.roads.indices)
                val unit = BeaconUnit(id, kind, lane, map.roads[lane], intIn(1..10000))
                unit.hp = intIn(1..unit.maxHp)
                unit.age = intIn(0..b.clock)
                unit.slow = intIn(0..32); unit.pushed = intIn(0..56)
                unit.flash = intIn(0..4); unit.healed = intIn(0..8)
                unit.distance = readFloat().also { require(it in 0f..unit.road.length) }
                unit
            }
            b.beams += items { BeaconBeam(readPoint(), readPoint(), enum(), intIn(1..5)) }
            require(b.enemies.size <= 100 && b.beams.size <= 100)
            require(b.enemies.distinctBy { it.id }.size == b.enemies.size)
            require(b.markedId == null || b.markedCell == null && b.enemies.any { it.id == b.markedId })
            require(b.markedCell == null || b.blocks.containsKey(b.markedCell!!))
            require(g.towerCell == null || g.tower != null)
            require(!g.sale || g.tower != null && !g.guide)
            require(g.answers in 0..g.maxAnswers)
            require(!b.live || g.answers > 0)
            require(g.result != OrbitResult.PLAYING || b.lives > 0)
            g
        }
    }
}
