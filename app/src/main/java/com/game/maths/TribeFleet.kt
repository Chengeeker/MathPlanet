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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.math.sin

private fun TribeWave.isChief(row: Int): Boolean =
    chief && row == targets.indices.maxByOrNull { targets[it]?.hp ?: 0 }

@Composable
internal fun TribeDeployment(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val dense = maxWidth < 263.dp && density.fontScale < 1.25f
        val labelWidth = if (dense) 44.dp else with(density) { maxOf(62.dp, 13.sp.toDp() * 3.5f) }
        val rowHeight = with(density) { 17.sp.toDp() + 16.sp.toDp() + 8.dp }
        val h = maxOf(maxHeight, 168.dp, 16.dp + rowHeight * 3f)
        val minimum = when {
            dense -> TRIBE_COMPACT_FIELD.dp
            density.fontScale >= 1.25f -> labelWidth + 216.dp
            else -> 263.dp
        }
        val w = maxOf(maxWidth, minimum)
        val pad = if (dense) 2.dp else 4.dp
        val gap = if (dense) 1.dp else 2.dp
        Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())
            .size(w, h).padding(horizontal = pad, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            val tint = if (current) TribePine else if (ready) TribeMint else Color.White
                Row(Modifier.fillMaxWidth().weight(1f).clip(shape)
                .background(TribeNight.copy(if (active) .48f else .55f))
                .drawBehind {
                    val edge = (labelWidth + pad + gap).toPx()
                    drawRect(if (current) TribeTeak else TribeNight, size = Size(edge, size.height))
                    drawLine(TribePine, Offset(edge, 0f), Offset(edge, size.height), 2.dp.toPx())
                    val pathY = size.height * .66f
                    if (active) {
                        val step = (size.width - edge) / 18f
                        repeat(14) { i ->
                            val start = Offset(edge + (i + .25f) * step, pathY)
                            drawLine(TribeSand.copy(.58f), start, start + Offset(.41f * step, 0f),
                                1.4.dp.toPx(), StrokeCap.Round)
                        }
                    } else tribeCompass(Offset(size.width * .91f, center.y),
                        minOf(size.height * .39f, size.width * .08f), TribeMint.copy(.38f))
                }
                    .border(if (current) 2.5.dp else 1.dp, tint, shape)
                    .semantics { contentDescription = description; selected = current }
                    .clickable(enabled = active && g.decision == null, role = Role.Button) {
                        s.change { mark(row) }
                    }.padding(horizontal = pad),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Column(Modifier.width(labelWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        val label = (if (ready) "✓ " else "") + coast.title
                        if (dense) {
                            OrbitFit(label, color = tint, max = 13, min = 10, weight = FontWeight.Black)
                            OrbitFit(text.replace(" ", ""), color = tint, max = 12, min = 10)
                        } else {
                            Text(label, fontWeight = FontWeight.Black, color = tint, fontSize = 13.sp, lineHeight = 17.sp)
                            Text(text, color = tint, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                        }
                    }
                    if (active && foe != null) {
                        val roster = g.team(row).toList()
                        for (slot in 0 until TribeGame.SQUADS) {
                            val member = roster.getOrNull(slot)
                            val entrance = if (member != null) tribeCue(member, s.controls.paused) else null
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
                                val r = size.minDimension * .32f
                                drawCircle(TribeNight.copy(.30f), radius = r)
                                drawCircle(TribeMint.copy(.86f), radius = r, style = Stroke(1.4.dp.toPx()))
                                // A mooring ring shows an unoccupied position. It is not a
                                // second add button. Units are chosen in the command panel.
                                drawCircle(TribeMint.copy(.65f), radius = r * .24f, center = center - Offset(0f, r * .28f),
                                    style = Stroke(r * .105f))
                                drawLine(TribeMint.copy(.65f), center, center + Offset(0f, r * .48f), r * .105f)
                                drawArc(TribeMint.copy(.65f), 12f, 156f, false, center - Offset(r * .47f, r * .19f),
                                    Size(r * .94f, r * .72f), style = Stroke(r * .105f, cap = StrokeCap.Round))
                            } else {
                                val phase = entrance?.floatValue ?: 1f
                                val rowStroke = .34f + sin(phase * PI * 2f).toFloat() * .32f
                                val d = size.minDimension * .95f
                                val pose = TribePose(row = rowStroke, afloat = true,
                                    load = tribePulse(phase, 0f, .22f, .43f),
                                    cheer = .66f * tribePulse(phase, .22f, .46f, .9f))
                                tribeWake(center + Offset(0f, d * .365f), d, rowStroke)
                                rotate((.34f - rowStroke) * 14f, center) {
                                    tribeWarrior(member, center + Offset(0f, d * TRIBE_SOLDIER_Y),
                                        d * TRIBE_SOLDIER_SIZE, pose = pose)
                                    tribeSkiff(center, d, rowStroke, wake = false)
                                }
                            }
                                }
                                if (canWithdraw) Text("−", Modifier.align(Alignment.TopEnd)
                                    .padding(top = 4.dp).background(TribePoppy, RoundedCornerShape(9.dp)).padding(horizontal = 3.dp),
                                    fontWeight = FontWeight.Black, color = SpaceInk, fontSize = 13.sp, lineHeight = 15.sp)
                            }
                        }
                        val chief = g.wave.isChief(row)
                        val guard = if (current) tribeCue(foe, s.controls.paused) else null
                        // The opponent is a preview. Reserve the wider targets for withdrawing squads.
                        Canvas(Modifier.fillMaxHeight().weight(if (dense) .6f else 1f)) {
                            val d = size.minDimension * .95f
                            val time = guard?.floatValue ?: 1f
                            val readiness = tribePulse(time, 0f, .26f, .47f)
                            val snap = tribePulse(time, .27f, .48f, .84f)
                            tribeWake(center + Offset(0f, d * .29f), d, snap)
                            tribeMonster(foe, center, d, chief,
                                pose = TribePose(load = readiness, thrust = snap, row = readiness))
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
        val stationHeight = (maxHeight / rows.toFloat() - 12.dp).coerceAtLeast(60.dp)
        TribeRouteCards(g, area, ship, stationHeight)
    }
}

@Composable
private fun TribeRouteCards(
    g: TribeGame, area: Int, ship: androidx.compose.ui.unit.Dp, stationHeight: androidx.compose.ui.unit.Dp
) {
    Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((i, wave) in g.voyage.waves.withIndex()) {
            val here = i == g.waveIndex && !g.cleared
            val passed = i < g.waveIndex || i == g.waveIndex && g.cleared
            val label = if (passed) "✓ 已通过" else if (here) "当前" else "下一程"
            val edge = if (here) TribePine else if (passed) TribeMint else TribeSand.copy(.6f)
            val shape = RoundedCornerShape(7.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = stationHeight)
                .clip(shape).background(TribeNight.copy(.56f))
                .border(if (here) 2.dp else 1.dp, edge, shape)
                .drawBehind {
                    val spine = size.width * .276f
                    drawRect(TribeSand, size = Size(spine, size.height))
                    drawLine(TribeDeck, Offset(spine, 0f), Offset(spine, size.height), 2.dp.toPx())
                    tribeCompass(Offset(spine * .5f, center.y), minOf(spine * .45f, size.height * .48f),
                        TribeTeak.copy(.11f))
                    val step = (size.width - spine) / 21f
                    repeat(19) { n ->
                        val p = Offset(spine + step * (n + .76f), center.y + size.height * .105f * sin(n * .45f))
                        drawCircle(edge.copy(.64f), minOf(size.height * .018f, 2.dp.toPx()), p)
                    }
                }
                .padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.18f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("第 ${i + 1} 站", color = TribeNight, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
                    Text(wave.name, color = TribeTeak, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    Text(label, color = TribeHarbor, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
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
                        Canvas(Modifier.size(ship).semantics { contentDescription = target?.foe?.title ?: "海面平静" }) {
                            val d = size.minDimension
                            if (target != null) {
                                tribeWake(center + Offset(0f, d * .3f), d, .5f)
                                tribeMonster(target.foe, center, d * .92f, wave.isChief(row))
                            } else {
                                tribeCompass(center, d * .25f, TribeMint.copy(.60f))
                            }
                        }
                        Text("${coast.title} $title", fontSize = 12.sp, lineHeight = 16.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

private fun DrawScope.tribeCompass(p: Offset, r: Float, tint: Color) {
    if (r <= 0f) return
    drawCircle(tint, r * .83f, p, style = Stroke(r * .047f))
    drawCircle(tint, r * .67f, p, style = Stroke(r * .026f))
    repeat(8) { i ->
        rotate(45f * i, p) {
            val needle = p - Offset(0f, r * if (i % 2 == 0) 1f else .56f)
            val path = Path().apply {
                moveTo(needle.x, needle.y)
                lineTo(p.x + .123f * r, p.y)
                lineTo(p.x, p.y)
                close()
            }
            drawPath(path, tint)
            drawLine(tint, needle, p - Offset(r * .113f, 0f), r * .029f)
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
            TribeCommand("调整阵容", Modifier.fillMaxWidth()) { s.change { cancel() } }
            TribeCommand("仍然出发", Modifier.fillMaxWidth(), primary = false) { s.change { confirmRisk() } }
        }
        g.page == TribePage.PLAN -> TribePlanOrders(s)
        g.page == TribePage.REPORT -> {
            TribeText(if (g.cleared) "第 ${g.waveIndex + 1} 站拿下了！" else "派出援军", true)
            TribeText(g.notice)
            if (!g.cleared) TribeText("当前耐久 ${g.hearts}/${TribeGame.HEARTS}")
            TribeCommand(if (g.cleared) "下一站" else "继续布阵", Modifier.fillMaxWidth()) {
                s.change { continueVoyage() }
            }
            TribeText("已用 ${g.used} 旗，未用的令旗继续保留。")
        }
        g.page == TribePage.BATTLE -> {
            TribeText(g.phase, true)
            TribeText(when {
                g.result == OrbitResult.WON -> "所有海岸都安全了"
                g.result == OrbitResult.LOST -> "家园耐久用完了"
                g.firing == -1 -> "小队就位"
                g.firing == g.response -> if (g.atRisk.isEmpty()) "这一站安全了" else "对手反击"
                TribeCoast.entries.indices.none { g.attackPower(it) > 0 } ->
                    if (TribeCoast.entries.indices.all { g.visibleHp(it) == 0 }) "这一站安全了" else "小队准备"
                g.firing == 0 -> "建筑支援"
                else -> "第 ${g.firing} 队出击"
            })
            if (g.result != OrbitResult.PLAYING) {
                TribeText("耐久 ${g.hearts}/${TribeGame.HEARTS} · 共用 ${g.used} 旗")
            }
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
            TribeCommand(if (g.canSail) "去布阵" else "先建家园", Modifier.fillMaxWidth()) {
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
    val budget = g.voyage.thrifty
    val short = g.minimumFlags > budget
    val tooMany = g.nextExceedsBudget(row)
    val replace = g.canReplace
    val risk = g.atRisk.isNotEmpty()
    val boost = g.combo(row, enrolled, foe.counter)
    val headline = when {
        !g.canSail -> "大本营外再建一座"
        ready -> "战力够了"
        !open -> "差$gap·换兵"
        enrolled == 0 && gap == 0 -> "需派1队"
        else -> "还差$gap"
    }
    val narrow = LocalTribeNarrow.current
    TribeFieldScale {
        OrbitFit("${coast.title}·${foe.title} $headline", color = SpaceInk, max = 16, min = if (narrow) 10 else 11)
        val limit = if (g.hearts == TribeGame.HEARTS) "三星 ${g.committed}/$budget 旗 · "
            else "耐久 ${g.hearts}/${TribeGame.HEARTS} · "
        OrbitFit((if (narrow) limit.replace(" ", "") else limit) + g.orderAdvice,
            color = if (g.hearts == TribeGame.HEARTS && (short || tooMany))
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
            else -> if (g.wave.defending) "开始守岛" else "出征"
        }
        TribeCommand(label, Modifier.fillMaxWidth(), enabled = !g.canSail || enrolled > 0,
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
    if (open && narrow && !replace && g.flags > 0 && boost == 0) {
        TribeFieldScale {
            OrbitFit("1旗派1队·${foe.counter.title}克${foe.title}", color = TribeNight, max = 13, min = 10)
        }
    } else if (open) {
        TribeText(when {
            replace -> "撤回本路小队，只派${foe.counter.title}就够了。"
            g.flags == 0 -> "先答题得旗，再点兵种。"
            boost > 0 -> "${foe.counter.title}接力克制，再加 3 战力。"
            else -> "每队用 1 旗，${foe.counter.title}克制${foe.title}。"
        })
    }
    val progress = "${g.phase} · 耐久 ${g.hearts}/${TribeGame.HEARTS}"
    // Boss waves add a second label. Keep durability visible by letting that line wrap.
    if (narrow && !g.wave.chief) {
        TribeFieldScale { OrbitFit(progress.replace(" ", ""), color = TribeNight, max = 13, min = 10) }
    } else TribeText(progress)
    if (short && g.hearts == TribeGame.HEARTS) {
        TribeText("按当前布阵，算上后面的对手，全程至少要 ${g.minimumFlags} 旗。")
    }
    TribeText("本路建筑支援 ${g.support(row)}/${TribeIsland.SUPPORT}。点已派小队收回令旗，出发后不能撤回。")
    if (!ready && g.island.rank(foe.counter) < TribeIsland.MAX_RANK) {
        TribeCommand("训练${foe.counter.title}", Modifier.fillMaxWidth(), primary = false,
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
    val base: TribeSite,
    val shots: TribeShots
)

/** Show a participating building when the coast fires. Its contribution
 * still comes exclusively from the game's existing combined support score. */
private fun TribeGame.firingSite(row: Int, foe: TribeFoe): TribeSite {
    val defending = wave.defending
    val ground = foe == TribeFoe.CLAW || foe == TribeFoe.SHELL
    if (support(row) > 0) {
        for (col in 0 until TribeIsland.COLUMNS) {
            val site = island.site(row * TribeIsland.COLUMNS + col) ?: continue
            val visible = when (site.type) {
                TribeBuilding.TOWER -> defending
                TribeBuilding.WALL -> defending && ground
                TribeBuilding.FORGE -> !defending
                TribeBuilding.LAMP -> !ground
                else -> false
            }
            if (visible) return site
        }
    }
    return if (defending) TribeSite(TribeBuilding.HALL, island.hall)
    else TribeSite(TribeBuilding.PORT, island.level(TribeBuilding.PORT).coerceAtLeast(1))
}

@Composable
internal fun TribeSkirmish(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    val home = g.wave.defending
    val frame = g.frame
    val finished = g.result != OrbitResult.PLAYING
    val lines = remember(g, g.waveIndex) {
        TribeCoast.entries.indices.map { row ->
            val enemy = g.enemy(row)
            if (enemy == null || g.hp(row) == 0) null
            else TribeLine(enemy, g.wave.isChief(row), g.firingSite(row, enemy), TribeShots(g, row))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        tribeWater(area, false)
        val h = size.height / 3f
        for ((row, line) in lines.withIndex()) {
            val y = h * (row + .5f)
            drawLine(TribeNight.copy(if (line != null) .20f else .40f),
                Offset(0f, y), Offset(size.width, y), h * .96f)
            if (line == null) tribeCompass(Offset(size.width * .5f, y),
                minOf(h * .31f, size.width * .09f), TribeMint.copy(.4f))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val h = size.height / 3f
        val sub = if (finished) s.controls.finishTicks() else s.controls.frameFraction()
        if (!finished) tribeSurf((frame % TribeGame.SHOT_FRAMES + sub) / TribeGame.SHOT_FRAMES)
        for ((row, line) in lines.withIndex()) {
            if (line == null) continue
            val clock = (if (finished) line.shots.end else frame) + sub
            clipRect(0f, row * h, size.width, (row + 1) * h) {
                tribeVolley(size.width, (row + .5f) * h, h, line, home, clock)
            }
        }
    }
}

private fun DrawScope.tribeVolley(
    w: Float, y: Float, h: Float, line: TribeLine, home: Boolean, clock: Float
) {
    val d = minOf(h * .79f, w * .154f)
    if (d <= 0f) return
    val shots = line.shots
    val team = shots.team
    val firing = clock.toInt() / TribeGame.SHOT_FRAMES - 1
    val elapsed = clock - tribeStart(firing)
    val responding = firing == shots.reply
    val remaining = shots.hpAt(clock)
    val struck = shots.sinceHit(clock)
    val replyTime = if (shots.risky) clock - tribeStart(shots.reply) else -1f
    val damageAtHome = replyTime - TRIBE_CONTACT
    val ship = Offset(w * .082f, y)
    val enemy = Offset(w * .871f, y + d * .023f)
    val wave = .51f + .4f * sin(clock * .36f)
    val post = tribePose(if (shots.shoots(0)) clock - tribeStart(0) else -1f, damageAtHome)
    if (home || line.base.type != TribeBuilding.PORT) tribeSiteBase(ship, d)
    else tribeWake(ship + Offset(0f, .26f * d), d, wave)
    tribeBuilding(line.base, ship, d * .91f, maxOf(post.load, post.thrust, maxOf(post.flinch, wave * .32f)), post)

    val reaction = tribePose(replyTime, struck, remaining == 0, wave)
    if (reaction.dive < 1f) {
        tribeWake(enemy + Offset(0f, d * .286f), d, wave * .56f + reaction.flinch * .64f)
        clipRect(bottom = enemy.y + .385f * d) {
            tribeMonster(line.foe, enemy + Offset(0f, reaction.dive * d * .76f),
                d * 1.09f, line.boss, pose = reaction, hurt = struck >= 0f && struck < 2.45f)
        }
    }
    if (remaining == 0) {
        val emerged = tribeEase(struck, 5f, 8f)
        val medal = enemy + Offset(0f, d * (1f - emerged) * .18f)
        if (emerged > 0f) {
            val r = d * (.23f * emerged + .034f * tribePulse(struck, 6f, 8f, 10f))
            drawCircle(TribeNight, r * 1.12f, medal)
            drawCircle(TribeMint, r, medal)
            val turn = medal + Offset(-.13f * r, .39f * r)
            drawLine(SpaceInk, medal - Offset(.51f * r, .08f * r), turn, r * .23f, StrokeCap.Round)
            drawLine(SpaceInk, turn, medal + Offset(.52f * r, -.43f * r), r * .23f, StrokeCap.Round)
        }
        tribeSplash(enemy + Offset(0f, d * .32f), d, struck - 2.1f)
    }

    val health = Offset(enemy.x - .49f * d, y - h * .45f)
    drawRect(TribeNight, health, Size(.98f * d, h * .058f))
    if (remaining > 0) drawRect(TribePoppy, health, Size(.98f * d * remaining / shots.hp, h * .058f))
    for (i in team.indices) {
        val fires = shots.shoots(i + 1)
        val deck = tribeDeck(i, team.size, clock, fires, w, y, d)
        tribeWake(deck.center + Offset(0f, .365f * d), d, deck.spray)
        val lift = if (remaining == 0) maxOf(tribePulse(struck - i, 4f, 8f, 13f),
            tribePulse(clock - shots.end, 0f, 3.4f, 6f)) else 0f
        val pose = tribePose(if (fires) clock - tribeStart(i + 1) else -1f, damageAtHome,
            row = deck.oar, cheer = lift)
        rotate(deck.roll, deck.center) {
            tribeWarrior(team[i], deck.center + Offset(0f, d * TRIBE_SOLDIER_Y),
                d * TRIBE_SOLDIER_SIZE, pose = pose)
            tribeSkiff(deck.center, d, deck.oar, wake = false)
        }
    }
    // Reconstruct release from that exact pose. A moving shooter cannot pull
    // the bolt along once it is in flight, even when a save resumes mid-path.
    if (shots.shoots(firing) && elapsed >= TRIBE_RELEASE && elapsed < TRIBE_CONTACT) {
        val released = tribePose(TRIBE_RELEASE.toFloat())
        val unit = if (responding) null else team.getOrNull(firing - 1)
        var aim = released.towerAngle
        val origin = when {
            responding -> enemy + released.foeTip(line.foe) * (d * 1.09f * TRIBE_FOE_SCALE)
            unit != null -> {
                val deck = tribeDeck(firing - 1, team.size, (tribeStart(firing) + TRIBE_RELEASE).toFloat(),
                    true, w, y, d)
                aim = deck.roll
                deck.release(released.unitTip(unit), d)
            }
            else -> ship + tribeBuildingTip(line.base, released) * (d * .91f * TRIBE_WARRIOR_SCALE)
        }
        val destination = if (responding) ship + Offset(.248f * d, .017f * d)
            else enemy - Offset(.31f * d, .018f * d)
        val p = (elapsed - TRIBE_RELEASE) / (TRIBE_CONTACT - TRIBE_RELEASE)
        tribeMissile(origin, destination, d, p, unit, if (responding) line.foe else null, line.base, aim)
    }
    if (struck >= 0f && struck < 4.2f)
        tribeHit(enemy - Offset(.31f * d, .018f * d), d, struck, false)
    if (damageAtHome >= 0f) {
        tribeHit(ship + Offset(.248f * d, .017f * d), d, damageAtHome, true)
        tribeSplash(ship + Offset(.18f * d, .28f * d), d * .79f, damageAtHome)
    }
}
