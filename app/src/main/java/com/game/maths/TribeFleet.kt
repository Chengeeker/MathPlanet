package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun TribeWave.isChief(row: Int): Boolean =
    chief && row == targets.indices.maxByOrNull { targets[it]?.hp ?: 0 }

@Composable
internal fun TribeDeployment(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val labelWidth = with(density) { maxOf(62.dp, 13.sp.toDp() * 3.5f) }
        val rowHeight = with(density) { 17.sp.toDp() + 16.sp.toDp() + 8.dp }
        val h = maxOf(maxHeight, 168.dp, 16.dp + rowHeight * 3f)
        val w = maxOf(maxWidth, if (density.fontScale >= 1.25f) labelWidth + 216.dp else 263.dp)
        Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())
            .size(w, h).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (coast in TribeCoast.entries) {
                val row = coast.ordinal
                val foe = g.enemy(row)
                val current = g.lane == row
                val active = g.hp(row) > 0
                val power = g.strength(row)
                val ready = g.covered(row)
                val text = when {
                    foe == null -> "平静"
                    !active -> "已拿下"
                    else -> "$power / ${g.hp(row)}"
                }
                val description = "${coast.title}，" + if (active) {
                    "战力 $power，对手${foe?.title}体力 ${g.hp(row)}，已派 ${g.team(row).size} 队"
                } else text
                val shape = RoundedCornerShape(12.dp)
                val tint = if (current) StarGold else if (ready) TribeMint else Color.White
                Row(Modifier.fillMaxWidth().weight(1f).clip(shape)
                    .background(TribeNight.copy(if (active) .91f else .52f))
                    .border(if (current) 2.5.dp else 1.dp, tint, shape)
                    .semantics { contentDescription = description; selected = current }
                    .clickable(enabled = active && g.decision == null, role = Role.Button) {
                        s.change { mark(row) }
                    }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Column(Modifier.width(labelWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text((if (ready) "✓ " else "") + coast.title, fontWeight = FontWeight.Black,
                            color = tint, fontSize = 13.sp, lineHeight = 17.sp)
                        Text(text, color = tint, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    }
                    if (active && foe != null) {
                        val roster = g.team(row).toList()
                        for (slot in 0 until TribeGame.SQUADS) {
                            val member = roster.getOrNull(slot)
                            val canWithdraw = current && member != null && g.decision == null
                            val button = if (!canWithdraw) Modifier else Modifier.semantics {
                                contentDescription = "撤回第 ${slot + 1} 队${member?.title}，退回 1 旗"
                            }.clickable(role = Role.Button) {
                                // A second pointer on the old slot must not withdraw the
                                // squad that moved into its place after the first tap.
                                s.change { if (team(row) == roster) withdraw(row, slot) }
                            }
                            Box(Modifier.fillMaxHeight().weight(1f).clip(RoundedCornerShape(8.dp)).then(button)) {
                                Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                                    if (member == null) {
                                        drawCircle(Color.White.copy(.16f), radius = size.minDimension * .33f)
                                        drawCircle(Color.White.copy(.45f), radius = size.minDimension * .33f, style = Stroke(1.4.dp.toPx()))
                                    } else tribeWarrior(member, center, size.minDimension)
                                }
                                if (canWithdraw) Text("−", Modifier.align(Alignment.TopEnd)
                                    .padding(top = 4.dp).background(TribePoppy, RoundedCornerShape(9.dp)).padding(horizontal = 3.dp),
                                    fontWeight = FontWeight.Black, color = SpaceInk, fontSize = 13.sp, lineHeight = 15.sp)
                            }
                        }
                        val chief = g.wave.isChief(row)
                        Canvas(Modifier.fillMaxHeight().weight(1f)) {
                            drawCircle(TribePoppy.copy(.58f), size.minDimension * .43f)
                            tribeMonster(foe, center, size.minDimension, chief)
                        }
                    } else {
                        Text(if (foe == null) "本次不必派兵" else "这里已经安全了",
                            Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.White,
                            fontSize = 13.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TribeMap(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rows = g.voyage.waves.size
        val ship = minOf(maxWidth * .195f, maxHeight / rows.toFloat() - 40.dp).coerceIn(36.dp, 108.dp)
        TribeRouteCards(g, area, ship)
    }
}

@Composable
private fun TribeRouteCards(g: TribeGame, area: Int, ship: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((i, wave) in g.voyage.waves.withIndex()) {
            val here = i == g.waveIndex && !g.cleared
            val passed = i < g.waveIndex || i == g.waveIndex && g.cleared
            val label = if (passed) "✓ 已通过" else if (here) "当前" else "下一程"
            Row(Modifier.fillMaxWidth().background(TribeNight.copy(.91f), RoundedCornerShape(11.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.18f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("第 ${i + 1} 站", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp)
                    Text(wave.name, color = StarGold, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    Text(label, color = TribeMint, fontSize = 12.sp, lineHeight = 16.sp)
                }
                for (coast in TribeCoast.entries) {
                    val row = coast.ordinal
                    val target = wave.targets[row]
                    val cleared = passed || here && g.hp(row) == 0
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val title = when {
                            target == null -> "—"
                            cleared -> "✓"
                            here -> g.hp(row).toString()
                            else -> target.hp.toString()
                        }
                        if (target != null) Canvas(Modifier.size(ship).semantics { contentDescription = target.foe.title }) {
                            tribeMonster(target.foe, center, size.minDimension, wave.isChief(row))
                        }
                        Text("${coast.title} $title", fontSize = 12.sp, lineHeight = 16.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TribeOrders(s: TribeSession) {
    val g = s.game
    when {
        g.decision == TribeDecision.RISK -> {
            TribeText("还有对手会反击", true)
            val gaps = g.atRisk.joinToString("、") { "${TribeCoast.entries[it].title}差 ${g.hp(it) - g.strength(it)}" }
            val damage = g.atRisk.size
            TribeText("$gaps。出发会损失 $damage 耐久，" +
                if (damage >= g.hearts) "本次远航会失败。" else "之后还需支援。")
            GardenButton("调整阵容", Modifier.fillMaxWidth()) { s.change { cancel() } }
            GardenButton("仍然出发", Modifier.fillMaxWidth(), primary = false) { s.change { confirmRisk() } }
        }
        g.page == TribePage.PLAN -> TribePlanOrders(s)
        g.page == TribePage.REPORT -> {
            TribeText(if (g.cleared) "第 ${g.waveIndex + 1} 站拿下了！" else "派出援军", true)
            TribeText(g.notice)
            if (!g.cleared) TribeText("当前耐久 ${g.hearts}/${TribeGame.HEARTS}")
            GardenButton(if (g.cleared) "下一站" else "继续布阵", Modifier.fillMaxWidth()) {
                s.change { continueVoyage() }
            }
            TribeText("已用 ${g.used} 旗，未用的令旗继续保留。")
        }
        g.page == TribePage.BATTLE -> {
            TribeText(g.phase, true)
            TribeText(when (g.firing) {
                -1 -> "小队就位"
                0 -> "建筑支援"
                g.response -> if (g.atRisk.isEmpty()) "这一站安全了" else "对手反击"
                else -> "第 ${g.firing} 队出击"
            })
            for (row in TribeCoast.entries.indices) {
                if (g.hp(row) == 0) continue
                val remaining = g.visibleHp(row)
                TribeText("${TribeCoast.entries[row].title} · " + if (remaining > 0) "还剩 $remaining 点体力" else "成功")
            }
        }
        else -> {
            TribeText(g.voyage.title, true)
            TribeText(g.phase)
            TribeText("耐久 ${g.hearts}/${TribeGame.HEARTS} · 已用 ${g.used} 旗")
            GardenButton(if (g.canSail) "去布阵" else "先建家园", Modifier.fillMaxWidth()) {
                s.change { show(if (canSail) TribePage.PLAN else TribePage.HOME) }
            }
            TribeText("满耐久且总共不超过 ${g.voyage.thrifty} 面旗，拿三星。")
            TribeText("数字是对手体力。每个有对手的海岸都要派兵。")
        }
    }
}

@Composable
private fun TribePlanOrders(s: TribeSession) {
    val g = s.game
    val row = g.lane
    val foe = requireNotNull(g.enemy(row))
    val coast = TribeCoast.entries[row]
    val roster = g.team(row).toList()
    val enrolled = roster.size
    val open = g.needsSquad(row)
    val ready = g.covered(row)
    val gap = (g.hp(row) - g.strength(row)).coerceAtLeast(0)
    val next = g.nextRow
    val navigate = ready && next != null
    val over = g.overBudget
    val budget = g.voyage.thrifty
    val short = g.minimumFlags > budget
    val tooMany = g.nextExceedsBudget(row)
    val replace = open && enrolled > 0 && g.support(row) + g.power(row, 0, foe.counter) >= g.hp(row)
    val risk = g.atRisk.isNotEmpty()
    val boost = g.combo(row, enrolled, foe.counter)
    val headline = when {
        !g.canSail -> "议事厅外再建一座"
        ready -> "战力够了"
        !open -> "差$gap·换兵"
        enrolled == 0 && gap == 0 -> "需派1队"
        else -> "还差$gap"
    }
    TribeFieldScale {
        OrbitFit("${coast.title}·${foe.title} $headline", color = SpaceInk, max = 16, min = 11)
        val warning = when {
            g.hearts < TribeGame.HEARTS -> "耐久 ${g.hearts}/3 · 点兵撤回"
            over -> if (g.used > budget) "已超标" else "超标·可撤"
            short -> "三星用旗超额"
            tooMany -> "再派超标"
            enrolled == 0 -> "点兵种派兵"
            else -> "点兵撤回"
        }
        val limit = if (g.hearts == TribeGame.HEARTS) "三星 ${g.committed}/$budget 旗 · " else ""
        OrbitFit(limit + warning, color = if (g.hearts == TribeGame.HEARTS && (short || tooMany))
            Color(0xFF9B3024) else SpaceInk, max = 13, min = 10)
        if (g.canSail) {
            // Keep the launch button below the card grid even when the final squad
            // fills a lane. A second tap lands on a non-interactive summary.
            val height = if (LocalDensity.current.fontScale >= 1.25f) 57.dp else 50.dp
            if (ready || !open) {
                val detail = "建筑 ${g.support(row)}" + roster.mapIndexed { i, unit ->
                    " + ${g.power(row, i, unit)}"
                }.joinToString("")
                Column(Modifier.fillMaxWidth().height(height * 2f + 5.dp)
                    .background(if (ready) TribeMint else Color(0xFFFFD4AA), RoundedCornerShape(13.dp))
                    .padding(horizontal = 3.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    TribeText(if (ready) "✓ ${g.strength(row)} / ${g.hp(row)} 已就位" else "三队已满，点兵撤回")
                    OrbitFit(detail, color = SpaceInk, max = 13, min = 10)
                    TribeText(if (ready) "已派 $enrolled 队" else "试试${foe.counter.title}克制")
                }
            } else for (pair in TribeUnit.entries.chunked(2)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (unit in pair) {
                        val counter = foe.counter == unit
                        val prefix = when {
                            g.combo(row, enrolled, unit) > 0 -> "接力"
                            g.combo(row, enrolled, unit) < 0 -> "重复"
                            counter -> "克制"
                            else -> "战力"
                        }
                        TribeTile(Modifier.weight(1f).height(height), unit.title,
                            "$prefix+${g.power(row, enrolled, unit)}", highlight = counter && !replace,
                            icon = { tribeWarrior(unit, center, size.minDimension) }) {
                            if (g.needsSquad(row) && g.team(row) == roster) {
                                if (g.flags == 0) s.ask() else s.change { add(row, unit) }
                            }
                        }
                    }
                }
            }
        }
        val label = when {
            !g.canSail -> "先建家园"
            navigate -> "去${TribeCoast.entries[checkNotNull(next)].title}配兵"
            enrolled == 0 && g.flags == 0 -> "点右上角答题拿旗"
            enrolled == 0 && g.stage == 1 -> "点盾卫守北岸"
            enrolled == 0 -> "1 旗派 1 队"
            g.uncovered != null -> "查看未派兵处"
            risk -> "查看出发风险"
            short && g.hearts == TribeGame.HEARTS -> "出发 · 最多二星"
            else -> if (g.wave.defending) "开始守岛" else "出发攻岛"
        }
        GardenButton(label, Modifier.fillMaxWidth(), enabled = !g.canSail || enrolled > 0,
            primary = !g.canSail || ready || !open) {
            s.change {
                if (page != TribePage.PLAN || lane != row || team(row) != roster) return@change
                when {
                    !canSail -> show(TribePage.HOME)
                    navigate -> mark(checkNotNull(next))
                    else -> launch()
                }
            }
        }
    }
    if (g.notice.isNotEmpty()) TribeText(g.notice)
    if (open) {
        TribeText(when {
            replace -> "撤回本路小队，只派${foe.counter.title}就够了。"
            boost > 0 -> "${foe.counter.title}接力克制，再加 3 战力。"
            g.flags == 0 -> "先答题得旗，再点兵种。"
            else -> "每队用 1 旗，${foe.counter.title}克制${foe.title}。"
        })
    }
    TribeText("${g.phase} · 耐久 ${g.hearts}/${TribeGame.HEARTS}")
    if (short && !over && g.hearts == TribeGame.HEARTS) {
        TribeText("给每条未布阵的海岸留 1 旗后，至少要 ${g.minimumFlags} 旗。可先撤回换兵。")
    }
    TribeText("本路建筑支援 ${g.support(row)}/${TribeIsland.SUPPORT}。点已派小队退旗，出发后不能撤回。")
    if (!ready && g.island.rank(foe.counter) < TribeIsland.MAX_RANK) {
        GardenButton("训练${foe.counter.title}", Modifier.fillMaxWidth(), primary = false,
            subtitle = "升级后每队多 1 战力") {
            s.change {
                show(TribePage.TRAIN)
                selectUnit(foe.counter)
            }
        }
    }
}

private data class TribeLine(
    val foe: TribeFoe,
    val boss: Boolean,
    val hp: Int,
    val remaining: Int,
    val team: List<TribeUnit>,
    val support: Int,
    val damage: Int,
    val risk: Boolean
)

@Composable
internal fun TribeSkirmish(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    val firing = g.firing
    val travel = g.flight
    val reply = firing == g.response
    val home = g.wave.defending
    val lines = TribeCoast.entries.indices.map { row ->
        val enemy = g.enemy(row)
        val team = g.team(row)
        val power = g.attackPower(row)
        if (enemy == null || g.hp(row) == 0) null else TribeLine(enemy, g.wave.isChief(row),
            g.hp(row), g.visibleHp(row), team.toList(), g.support(row), power, row in g.atRisk)
    }
    Canvas(Modifier.fillMaxSize()) {
        tribeWater(area, false)
        val h = size.height / 3f
        val w = size.width
        for ((row, line) in lines.withIndex()) {
            val y = h * (row + .5f)
            drawLine(TribeNight.copy(.4f), Offset(0f, y), Offset(w, y), h * .96f)
            if (line != null) tribeVolley(w, y, h, line, home, firing, travel, reply)
        }
    }
}

private fun DrawScope.tribeVolley(
    w: Float, y: Float, h: Float, line: TribeLine, home: Boolean,
    firing: Int, t: Float, reply: Boolean
) {
    val size = minOf(h * .80f, w * .162f)
    val marching = if (firing < 0) 1f - t else 0f
    val ship = Offset(w * .08f, y)
    val enemy = Offset(w * .86f, y)
    val arc = sin(PI * t).toFloat()
    val team = line.team
    val struck = line.damage > 0 && t >= .76f
    val base = if (home) TribeBuilding.HALL else TribeBuilding.PORT
    tribeBuilding(TribeSite(base, if (line.support > 0) 2 else 1), ship, size * .91f)
    if (line.remaining > 0 || struck && !reply) {
        tribeMonster(line.foe, enemy, size * 1.13f, line.boss, hurt = struck && !reply,
            swing = if (reply && line.risk) arc else 0f)
    } else {
        drawCircle(TribeMint, size * .23f, enemy)
        val turn = enemy + Offset(-.03f * size, .09f * size)
        drawLine(SpaceInk, enemy - Offset(.12f * size, .02f * size), turn, size * .053f, StrokeCap.Round)
        drawLine(SpaceInk, turn, enemy + Offset(.12f * size, -.1f * size), size * .053f, StrokeCap.Round)
    }
    val health = Offset(enemy.x - .49f * size, y - h * .45f)
    drawRect(TribeNight, health, Size(.98f * size, h * .058f))
    if (line.remaining > 0) drawRect(TribePoppy, health, Size(.98f * size * line.remaining / line.hp, h * .058f))
    var origin = ship
    for (i in team.indices) {
        val active = !reply && firing == i + 1 && line.damage > 0
        val at = Offset(w * (.255f + i * .164f - marching * .085f + if (active) arc * .04f else 0f),
            y - if (active) arc * .08f * h else 0f)
        tribeWarrior(team[i], at, size * .95f, swing = if (active) arc else 0f)
        if (active) origin = at
    }
    if (line.damage == 0) return
    if (reply) origin = enemy
    val target = if (reply) ship else enemy
    val hue = if (reply) TribePoppy else StarGold
    if (t <= .76f) {
        val p = t / .76f
        val pos = origin + (target - origin) * p - Offset(0f, sin(PI * p).toFloat() * h * .25f)
        drawCircle(hue.copy(.45f), size * .16f, pos)
        drawCircle(TribeNight, size * .106f, pos)
        drawCircle(hue, size * .075f, pos)
    } else {
        val center = target - Offset(0f, size * .13f)
        val radius = size * (.23f + .85f * (t - .76f))
        drawCircle(hue, radius, center, style = Stroke(size * .04f))
        repeat(8) { i ->
            val delta = Offset(cos(i * .785f), sin(i * .785f)) * radius
            drawLine(hue, center + delta, center + delta * 1.34f, size * .043f, StrokeCap.Round)
        }
    }
}
