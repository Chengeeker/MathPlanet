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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object TribeWorld : OrbitWorld {
    override val stages = TribeVoyage.campaign.map {
        OrbitStage(it.title, it.goal, it.region)
    } + OrbitStage("漂流瓶委托", "随机海域的三站攻守，最后一站有首领", "特别航线", true)
    override val instructions = listOf(
        "第一次上岛，点「在北岸建箭塔」，再点「建造」。右上角答对一题拿旗。点「布阵」，选「盾卫」，再点「开始守岛」。",
        "答对一题，起初得 2 木、2 石、1 面旗。第 5 关起和漂流瓶委托里，奖励翻倍。木材和石头各存 36，旗和待出发的小队合计最多 9。",
        "在「家园」点空地上的加号，选好建筑再点「建造」。点建筑能升级或移位。议事厅不能移。回收前看好能拿回多少木材和石头。",
        "点「航线」看对手。点「布阵」，先选海岸，再点兵种。每面旗派一队，每路最多三队。有敌人的海岸都要派兵。出发前点已派小队能退旗。",
        "兵种选对了，战力加 4。盾卫克大钳蟹，弓手克海鸥，锤匠克硬壳龟，鹰骑克章鱼。建好兵营，点「练兵」能升级。",
        "同一路换兵种接力，后一队克制对手再加 3。连派同种兵又不克制对手，后一队少 2。看牌上的数字，已经算好了。",
        "每路战力达到敌人体力就能拿下。建筑每路最多帮 8 点。每失守一路扣 1 耐久，再派兵只需打掉剩下的体力。耐久用完就失败。",
        "过关得一星，满耐久过关得两星。满耐久又没超过用旗目标，就得三星。建筑、兵种等级和木石都会保留。新一关要重新答题拿旗。"
    )

    override fun start(stage: Int, seed: Long, profile: String) = TribeGame(stage, seed, profile)
    override fun load(stage: Int, input: BattleReader) = TribeGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        val s = TribeSession(game as TribeGame, controls)
        BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp)) {
            if (maxWidth < 480.dp && maxHeight > 340.dp) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    TribeScene(s, Modifier.fillMaxWidth().weight(1f))
                    TribePanel(s, Modifier.fillMaxWidth().weight(1f))
                }
            } else {
                val zoom = minOf(maxWidth / 890.dp, maxHeight / 465.dp).coerceIn(1f, 1.45f)
                val panel = (maxWidth / zoom * .38f).coerceIn(minOf(222.dp, maxWidth * .6f), 380.dp)
                val density = LocalDensity.current
                val roomy = maxWidth >= 800.dp && maxHeight >= 410.dp
                CompositionLocalProvider(LocalDensity provides Density(density.density * zoom, density.fontScale)) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TribeScene(s, Modifier.fillMaxHeight().weight(1f))
                        TribePanel(s, Modifier.fillMaxHeight().width(panel), roomy)
                    }
                }
            }
        }
    }
}

internal class TribeSession(val game: TribeGame, val controls: OrbitControls) {
    fun change(block: TribeGame.() -> Unit) = controls.change { game.block() }
    fun ask() {
        controls.audio.tap()
        controls.ask()
    }
}

/** The three-lane board and two-column card grid have fixed cells. Keep larger
 * system text in scrolling details, descriptions and confirmation panels. */
@Composable
internal fun TribeFieldScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.35f)),
        content = content)
}

@Composable
internal fun TribeText(
    text: String, title: Boolean = false, modifier: Modifier = Modifier, color: Color = SpaceInk
) {
    Text(text, modifier.fillMaxWidth(), color = color, fontSize = when {
        !title -> 13.sp
        LocalCompactGameLabels.current -> 15.sp
        else -> 16.sp
    },
        lineHeight = if (title) 21.sp else 18.sp, fontWeight = if (title) FontWeight.Black else FontWeight.Medium,
        textAlign = TextAlign.Center)
}

@Composable
internal fun TribeTile(
    modifier: Modifier, name: String, hint: String?, highlight: Boolean = false, enabled: Boolean = true,
    tab: Boolean = false,
    icon: (DrawScope.() -> Unit)? = null, onClick: () -> Unit
) {
    val bg = when {
        !enabled -> Color(0xFF52627C)
        highlight -> StarGold
        else -> TribeHarbor
    }
    val shape = RoundedCornerShape(12.dp)
    val enlarged = icon != null && LocalDensity.current.fontScale >= 1.22f
    Row(modifier.heightIn(min = 48.dp).clip(shape).background(bg)
        .border(1.5.dp, if (highlight) Color(0xFF9C6527) else SpaceInk, shape)
        .semantics { if (tab) selected = highlight }
        .clickable(enabled = enabled, role = if (tab) Role.Tab else Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && !enlarged) Canvas(Modifier.size(36.dp), onDraw = icon)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            // With larger text the price/power line needs the full card width.
            if (enlarged && icon != null && name.length > 2) Canvas(Modifier.size(30.dp), onDraw = icon)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (enlarged && icon != null && name.length <= 2) Canvas(Modifier.size(24.dp), onDraw = icon)
                OrbitFit((if (tab && highlight) "› " else "") + name, max = 14, min = 11,
                    color = if (enabled && highlight) SpaceInk else Color.White)
            }
            if (hint != null) OrbitFit(hint, max = 12, min = 10,
                color = if (enabled && highlight) SpaceInk else TribeSand)
        }
    }
}

@Composable
private fun TribeScene(s: TribeSession, modifier: Modifier) {
    TribeFieldScale { TribeField(s, modifier) }
}

@Composable
private fun TribeField(s: TribeSession, modifier: Modifier) {
    val g = s.game
    val overview = g.page != TribePage.BATTLE && g.page != TribePage.REPORT
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(TribeNight)) {
            when (g.page) {
                TribePage.HOME -> TribeLots(s)
                TribePage.TRAIN -> TribeAcademy(s)
                TribePage.PLAN -> TribeDeployment(s)
                TribePage.ROUTE, TribePage.REPORT -> TribeMap(s)
                TribePage.BATTLE -> TribeSkirmish(s)
            }
        }
        if (overview) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (tab in listOf(TribePage.HOME, TribePage.TRAIN, TribePage.PLAN, TribePage.ROUTE)) {
                TribeTile(Modifier.weight(1f), tab.title, null, g.page == tab, g.decision == null, tab = true) {
                    s.change { show(tab) }
                }
            }
        }
    }
}

@Composable
private fun TribePanel(s: TribeSession, modifier: Modifier, roomy: Boolean = false) {
    val g = s.game
    val shape = RoundedCornerShape(17.dp)
    key(g.page, g.cell, g.recipe, g.trainee, g.lane, g.decision) {
        Column(modifier.clip(shape).background(TribeSand).border(2.dp, StarGold, shape)) {
            Column(Modifier.fillMaxWidth()
                .orbitScroll(rememberScrollState(), light = true, innerPadding = true)
                .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (g.notice.isNotEmpty() && g.page != TribePage.REPORT && g.page != TribePage.PLAN) {
                    TribeText(g.notice, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        .background(TribeMint, RoundedCornerShape(9.dp)).padding(4.dp))
                }
                when (g.page) {
                    TribePage.HOME -> TribeBuildActions(s)
                    TribePage.TRAIN -> TribeTrainingActions(s)
                    else -> TribeOrders(s)
                }
            }
            if (roomy) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    if (maxWidth >= 264.dp && maxHeight >= 116.dp) {
                        val tall = maxHeight >= 165.dp
                        TribeFieldScale { TribeOutlook(s, tall) }
                    }
                }
            }
        }
    }
}

/** A non-interactive preview, only drawn in unused space below the controls. */
@Composable
private fun TribeOutlook(s: TribeSession, tall: Boolean) {
    val g = s.game
    val island = g.island
    val recipe = g.recipe
    val site = island.site(g.cell)
    val firstCoast = g.page == TribePage.HOME && !g.canSail && (recipe == null || recipe == TribeBuilding.TOWER) &&
        site == null && g.cell < TribeIsland.COLUMNS
    val next = g.page == TribePage.REPORT && g.cleared && g.waveIndex < g.voyage.waves.lastIndex
    val index = if (next) g.waveIndex + 1 else g.waveIndex
    val wave = g.voyage.waves[index]
    val area = g.voyage.area
    Column(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
        .clip(RoundedCornerShape(13.dp)).background(TribeNight),
        horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            firstCoast -> {
                val tower = TribeSite(TribeBuilding.TOWER, 1)
                val foe = requireNotNull(g.enemy(0))
                val unit = foe.counter
                val power = g.power(0, 0, unit)
                val support = tower.level + 1
                val total = power + support
                OrbitFit("北岸守岛 · 建好箭塔后", Modifier.padding(vertical = 5.dp), StarGold, if (tall) 15 else 13)
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    tribeWater(area, false)
                    val d = minOf(size.width * .27f, size.height * .90f)
                    for (i in 0 until 3) {
                        val p = Offset(size.width * (i + .5f) / 3f, center.y)
                        drawCircle((if (i == 2) TribePoppy else TribeSand).copy(.65f), d * .49f, p)
                        when (i) {
                            0 -> tribeBuilding(tower, p, d)
                            1 -> tribeWarrior(unit, p, d)
                            else -> tribeMonster(foe, p, d, false)
                        }
                    }
                    // The picture and the line below read in the same order as 2 + 9 > 8.
                    val plus = Offset(size.width / 3f, center.y)
                    val compare = Offset(size.width * 2f / 3f, center.y)
                    val dx = Offset(minOf(d * .12f, size.width * .021f), 0f)
                    val dy = Offset(0f, dx.x)
                    fun sign(a: Offset, b: Offset) {
                        drawLine(Color.White, a, b, 2.5.dp.toPx(), StrokeCap.Round)
                    }
                    sign(plus - dx, plus + dx)
                    sign(plus - dy, plus + dy)
                    sign(compare - dx - dy, compare + dx)
                    sign(compare + dx, compare - dx + dy)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    TribeLegend("箭塔 +$support", TribeMint)
                    TribeLegend("${unit.title} +$power", TribeMint)
                    TribeLegend("${foe.title} ${g.hp(0)}", TribePoppy)
                }
                if (tall) OrbitFit("$support + $power = $total，足够守住北岸。", Modifier.padding(bottom = 7.dp), TribeSand, 13)
            }
            g.page == TribePage.HOME && (site != null || recipe != null) -> {
                val building = site ?: TribeSite(checkNotNull(recipe), 1)
                val canUpgrade = site != null && island.upgradeReason(g.cell) == null
                val coast = TribeCoast.entries[g.cell / TribeIsland.COLUMNS]
                val caption = when {
                    g.decision == TribeDecision.RECYCLE -> "准备回收"
                    g.decision == TribeDecision.MOVE -> "准备移位"
                    site == null -> "建造预览"
                    canUpgrade -> "升级预览"
                    else -> "当前建筑"
                }
                if (tall) OrbitFit("${coast.title} · $caption", Modifier.padding(vertical = 6.dp), StarGold)
                val upgrade = canUpgrade && g.decision == null
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    tribeWater(area, home = true)
                    val d = minOf(size.height * .74f, size.width * .37f)
                    if (upgrade) {
                        tribeBuilding(building, Offset(size.width * .28f, center.y), d)
                        tribeBuilding(building.copy(level = building.level + 1), Offset(size.width * .72f, center.y), d)
                    } else tribeBuilding(building, center, d)
                }
                val levels = if (upgrade) "${building.level} 级 → ${building.level + 1} 级" else "${building.level} 级"
                OrbitFit("${building.type.title} · $levels", Modifier.padding(vertical = 6.dp), TribeSand, 13)
            }
            g.page == TribePage.TRAIN -> {
                val unit = g.trainee
                val foe = TribeFoe.entries.first { it.counter == unit }
                if (tall) OrbitFit("兵种克制", Modifier.padding(vertical = 6.dp), StarGold)
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    tribeWater(area, false)
                    val d = minOf(size.width * .39f, size.height * .92f)
                    tribeWarrior(unit, Offset(size.width * .26f, center.y), d)
                    tribeMonster(foe, Offset(size.width * .74f, center.y), d, false)
                }
                OrbitFit("${unit.title}对${foe.title} · 基础 ${island.rank(unit) + 2} 加克制 4",
                    Modifier.padding(vertical = 6.dp), TribeSand, 13)
            }
            else -> {
                val routes = wave.targets.indices.filter { row ->
                    wave.targets[row] != null && (next || g.hp(row) > 0)
                }
                if (tall) OrbitFit(if (next) "下一站 · ${wave.name}" else "各岸对手与克制",
                    Modifier.padding(vertical = 6.dp), StarGold)
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
                    Row(Modifier.fillMaxSize()) {
                        for (row in routes) {
                            val enemy = requireNotNull(wave.targets[row])
                            val chief = wave.chief && row == wave.targets.indices.maxByOrNull { wave.targets[it]?.hp ?: 0 }
                            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                                val d = size.minDimension * .87f
                                drawCircle(TribeSand.copy(.55f), d * .5f, center)
                                tribeMonster(enemy.foe, center, d, chief)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    for (row in routes) {
                        val enemy = requireNotNull(wave.targets[row])
                        val hp = if (next) enemy.hp else g.visibleHp(row)
                        TribeLegend("${TribeCoast.entries[row].title}·${enemy.foe.title} $hp", TribeSand)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)) {
                    for (row in routes) {
                        val foe = requireNotNull(wave.targets[row]).foe
                        TribeLegend("${foe.counter.title}克制", TribeMint)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TribeLegend(text: String, tint: Color) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        OrbitFit(text, color = tint, max = 13, min = 10)
    }
}

@Composable
private fun TribeLots(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    val moving = g.decision == TribeDecision.MOVE
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val nameSpace = with(LocalDensity.current) { 16.sp.toDp() }
        val height = maxOf(166.dp, maxHeight, 16.dp + (nameSpace * 2f + 8.dp) * 3f)
        val width = maxOf(265.dp, maxWidth)
        val name = height / 3f > nameSpace + 55.dp && width / 4f > nameSpace * 3.5f
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
            Box(Modifier.size(width, height)) {
                Canvas(Modifier.fillMaxSize()) { tribeWater(area, home = true) }
                Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (coast in TribeCoast.entries) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(coast.title.toList().joinToString("\n"), color = Color.White,
                                fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.background(SpaceInk, RoundedCornerShape(8.dp)).padding(3.dp))
                            repeat(TribeIsland.COLUMNS) { col ->
                                val index = coast.ordinal * TribeIsland.COLUMNS + col
                                val site = g.island.site(index)
                                val selectedCell = g.cell == index
                                val label = "${coast.title}第 ${col + 1} 格，" + if (site == null) "空地"
                                    else "${site.type.title} ${site.level} 级"
                                val shape = RoundedCornerShape(10.dp)
                                val focus = when {
                                    selectedCell -> Modifier.background(TribeSand.copy(.68f))
                                        .border(3.dp, StarGold, shape)
                                    moving && index != TribeIsland.HALL -> Modifier.background(TribeMint.copy(.25f))
                                        .border(2.dp, TribeMint, shape)
                                    else -> Modifier
                                }
                                Column(Modifier.weight(1f).fillMaxHeight().clip(shape).then(focus)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = label
                                        selected = selectedCell
                                    }.clickable(role = Role.Button, enabled = g.decision != TribeDecision.RECYCLE) {
                                        s.change { pick(index) }
                                    }.padding(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Canvas(Modifier.weight(1f).fillMaxWidth()) {
                                        if (site == null) tribeVacancy(index, selectedCell)
                                        else tribeBuilding(site, center, size.minDimension)
                                        if (selectedCell) {
                                            val p = Offset(9.dp.toPx(), 9.dp.toPx())
                                            drawCircle(SpaceInk, 8.dp.toPx(), p)
                                            drawLine(StarGold, p - Offset(4.dp.toPx(), 0f), p + Offset(-1.dp.toPx(), 3.dp.toPx()),
                                                2.dp.toPx(), StrokeCap.Round)
                                            drawLine(StarGold, p + Offset(-1.dp.toPx(), 3.dp.toPx()), p + Offset(4.dp.toPx(), -3.dp.toPx()),
                                                2.dp.toPx(), StrokeCap.Round)
                                        }
                                    }
                                    if (name && site != null) Text(site.type.title + " " + site.level, color = SpaceInk, fontSize = 12.sp,
                                        lineHeight = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier
                                            .background(TribeSand.copy(.92f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 3.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TribeBuildActions(s: TribeSession) {
    val g = s.game
    val index = g.cell
    val island = g.island
    val site = island.site(index)
    val type = g.recipe
    val coast = if (index < 0) "" else TribeCoast.entries[index / TribeIsland.COLUMNS].title
    when {
        index < 0 -> {
            val large = LocalDensity.current.fontScale >= 1.7f
            val home = "${island.hall} 级家园"
            OrbitFit(home, color = SpaceInk, max = if (LocalCompactGameLabels.current) 15 else 16, min = 12)
            TribeFieldScale {
                OrbitFit(if (large) g.incomeLine.replace(" ", "") else g.incomeLine, color = SpaceInk, max = 13, min = 10)
            }
            if (!g.canSail) {
                TribeText("先选箭塔，再点「建造」。")
                GardenButton("在北岸建箭塔", Modifier.fillMaxWidth()) { s.change { locate(TribeBuilding.TOWER) } }
            } else {
                TribeText(if (g.stage == 1 && g.assigned == 0) {
                    if (g.flags == 0) "右上角答题拿旗，再去布阵。" else "去布阵，派盾卫守北岸。"
                } else g.phase)
                GardenButton("去布阵", Modifier.fillMaxWidth()) { s.change { show(TribePage.PLAN) } }
                val unit = g.enemy(g.lane)?.counter
                val camp = island.level(TribeBuilding.CAMP)
                if (unit != null && island.rank(unit) < TribeIsland.MAX_RANK) {
                    val rank = island.rank(unit)
                    val building = when {
                        camp == 0 -> "建兵营"
                        camp < rank -> "升级兵营"
                        else -> "训练${unit.title}"
                    }
                    GardenButton(building, Modifier.fillMaxWidth(), primary = false,
                        subtitle = "${unit.title}克${g.enemy(g.lane)?.title} · 升级 +1") {
                        s.change {
                            if (camp < rank) locate(TribeBuilding.CAMP)
                            else {
                                show(TribePage.TRAIN)
                                selectUnit(unit)
                            }
                        }
                    }
                }
            }
            TribeText("点加号选建筑，点建筑可升级。\n造好的房子会一直保留。")
            TribeBuildMeter(island)
            OrbitFit("上限 · 木石各${TribeIsland.STORE}，旗和小队共${TribeGame.FLAGS}",
                color = SpaceInk, max = 13, min = 11, weight = FontWeight.Medium)
            OrbitFit("三星 · 满耐久，最多用${g.voyage.thrifty}面旗",
                color = SpaceInk, max = 13, min = 11, weight = FontWeight.Medium)
        }
        site == null && type == null -> {
            TribeText("$coast · 选择建筑", true)
            val choices = TribeBuilding.entries.drop(1)
            for (pair in choices.chunked(2)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (structure in pair) {
                        val found = structure.unique && island.find(structure) >= 0
                        val price = structure.price
                        TribeTile(Modifier.weight(1f), structure.title, if (found) "去查看" else "木${price.wood} 石${price.stone}",
                            icon = { tribeBuilding(TribeSite(structure, 1), center, size.minDimension) }) {
                            s.change { if (found) locate(structure) else preview(structure) }
                        }
                    }
                }
            }
            GardenButton("返回家园", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
        }
        site == null && type != null -> {
            TribeText("$coast · ${type.title}", true)
            TribeText(type.effect(1, g.harvest))
            TribePurchase(s, "建造", type.price) { construct(type) }
            GardenButton("重选建筑", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
            TribeText(g.incomeLine)
        }
        site != null && g.decision == TribeDecision.MOVE -> {
            TribeText("移动${site.type.title}", true)
            TribeText("点空地移过去，点另一座建筑交换位置。议事厅不能动。")
            GardenButton("取消移位", Modifier.fillMaxWidth()) { s.change { cancel() } }
        }
        site != null && g.decision == TribeDecision.RECYCLE -> {
            val refund = island.accepted(site.refund)
            TribeText("回收${site.type.title}吗？", true)
            TribeText("返还 ${refund.label}。" + if (refund != site.refund) "超出仓库容量的部分会丢失。" else "")
            GardenButton("保留建筑", Modifier.fillMaxWidth()) { s.change { cancel() } }
            GardenButton("确认回收", Modifier.fillMaxWidth(), primary = false) { s.change { confirmRecycle() } }
        }
        site != null -> {
            val reason = island.upgradeReason(index)
            TribeText("$coast · ${site.type.title} ${site.level} 级", true)
            TribeText(site.type.effect(site.level, g.harvest))
            if (g.stage == 1 && g.canSail && site.type != TribeBuilding.HALL && g.assigned == 0) {
                TribeText(if (g.flags == 0) "右上角答题拿旗，再点「布阵」。"
                    else "点「布阵」，选盾卫守北岸。", color = Color(0xFF155D51))
            }
            when {
                reason == null -> {
                    TribeText("升级后 · ${site.type.effect(site.level + 1, g.harvest)}")
                    TribePurchase(s, "升到 ${site.level + 1} 级", site.cost) { improve(site) }
                }
                site.type != TribeBuilding.HALL && site.level < 3 ->
                    GardenButton("前往议事厅", Modifier.fillMaxWidth(), subtitle = reason) {
                        s.change { locate(TribeBuilding.HALL) }
                    }
                else -> TribeText(reason)
            }
            if (site.type == TribeBuilding.CAMP) {
                GardenButton("去练兵", Modifier.fillMaxWidth(), primary = false) {
                    s.change {
                        show(TribePage.TRAIN)
                        enemy(lane)?.counter?.let { selectUnit(it) }
                    }
                }
            }
            if (site.type != TribeBuilding.HALL) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    GardenButton("移位", Modifier.weight(1f), primary = false) { s.change { rearrange(false) } }
                    GardenButton("回收", Modifier.weight(1f), primary = false) { s.change { rearrange(true) } }
                }
            }
            GardenButton("收起详情", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
            TribeText(g.incomeLine)
            TribeBuildMeter(island)
        }
    }
}

@Composable
private fun TribeBuildMeter(island: TribeIsland) {
    val used = island.buildings + 1 // Include the permanent hall in the twelve plots.
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("已建 $used/${TribeIsland.CELLS} 座", color = SpaceInk, fontWeight = FontWeight.Bold,
            fontSize = 13.sp, lineHeight = 18.sp)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(TribeIsland.CELLS) { n ->
                Spacer(Modifier.weight(1f).height(8.dp).background(
                    if (n < used) Color(0xFF318164) else Color(0xFFDFD3B2), RoundedCornerShape(3.dp)))
            }
        }
    }
}

@Composable
private fun TribePurchase(s: TribeSession, action: String, price: TribeCost, buy: TribeGame.() -> Unit) {
    val enough = s.game.island.fits(price)
    GardenButton(if (enough) action else "答题采集", Modifier.fillMaxWidth(),
        subtitle = if (enough) price.label else "$action · ${price.label}") {
        if (enough) s.change(buy) else s.ask()
    }
}

@Composable
private fun TribeAcademy(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val labelHeight = with(LocalDensity.current) { 20.sp.toDp() }
        val h = maxOf(maxHeight, (labelHeight + 66.dp) * 2)
        Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (pair in TribeUnit.entries.chunked(2)) {
                Row(Modifier.fillMaxWidth().height(h / 2 - 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (unit in pair) {
                        val current = unit == g.trainee
                        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                            .background(if (current) StarGold else TribeNight.copy(.88f))
                            .semantics { selected = current }.clickable(role = Role.Button) { s.change { selectUnit(unit) } }
                            .padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(Modifier.weight(1f).fillMaxWidth()) { tribeWarrior(unit, center, size.minDimension) }
                            Text("${unit.title} ${g.island.rank(unit)} 级", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                lineHeight = 19.sp, color = if (current) SpaceInk else Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TribeTrainingActions(s: TribeSession) {
    val g = s.game
    val unit = g.trainee
    val rank = g.island.rank(unit)
    val counter = TribeFoe.entries.first { it.counter == unit }
    val reason = g.island.trainReason(unit)
    TribeText("${unit.title} · 基础战力 ${rank + 2}", true)
    TribeText("克制${counter.title}，战力 +4。")
    TribeText(unit.skill)
    when {
        reason == null -> TribePurchase(s, "提升战力 +1", g.island.tuition(unit)) { train(unit, rank) }
        rank == TribeIsland.MAX_RANK -> TribeText(reason)
        else -> GardenButton(if (g.island.find(TribeBuilding.CAMP) < 0) "去建兵营" else "前往兵营",
            Modifier.fillMaxWidth(), subtitle = reason) { s.change { locate(TribeBuilding.CAMP) } }
    }
    TribeText("训练永久有效，所有同类小队都会变强。")
    GardenButton("去布阵", Modifier.fillMaxWidth(), primary = false) { s.change { show(TribePage.PLAN) } }
}
