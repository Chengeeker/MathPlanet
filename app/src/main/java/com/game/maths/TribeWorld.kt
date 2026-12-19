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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object TribeWorld : OrbitWorld {
    override val stages = TribeVoyage.campaign.map {
        OrbitStage(it.title, it.goal, it.region)
    } + OrbitStage("漂流瓶委托", "随机海域的三站攻守，最后一站有首领", "特别航线", true)
    override val instructions = listOf(
        "点答题采集，答对得 2 木材、2 石料和 1 面令旗。木石各存 36，令旗含已派小队共 9 面。造伐木场和采石场可提高每题收入。",
        "点家园空地选建筑，再点建造。中湾的议事厅可以升级。移位可以交换两座建筑，固定的议事厅除外。仓库装不下的回收材料会丢失。",
        "盾卫克钳甲蟹，弓手克铁翼鸥，锤匠克岩壳龟，鹰骑克墨团章。克制加 4 战力，还有各自特长。建兵营后可在练兵页提升等级。",
        "布阵时先点一路，再点兵种。每面旗派一队，上限三队。点已派队员可以撤回，出发前全额退旗。每条有敌人的路线都要派兵。",
        "建筑每路最多支援 8 点。每路战力不低于对手体力就能拿下。没拿下的一路扣 1 耐久，下次只需对付剩余体力。耐久耗尽时本次远航结束。",
        "过关得一星，满耐久过关得两星，再达到本关节约令旗的目标得三星。岛上建筑、兵种等级和木石长期保留，新远航从零面旗开始。"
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
                val width = (maxWidth * .37f).coerceIn(minOf(205.dp, maxWidth * .6f), 375.dp)
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TribeScene(s, Modifier.fillMaxHeight().weight(1f))
                    TribePanel(s, Modifier.fillMaxHeight().width(width))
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

@Composable
internal fun TribeText(
    text: String, title: Boolean = false, modifier: Modifier = Modifier, color: Color = SpaceInk
) {
    Text(text, modifier.fillMaxWidth(), color = color, fontSize = if (title) 17.sp else 13.sp,
        lineHeight = if (title) 22.sp else 18.sp, fontWeight = if (title) FontWeight.Black else FontWeight.Medium,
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
    val enlarged = icon != null && LocalDensity.current.fontScale >= 1.25f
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
                Text((if (tab && highlight) "› " else "") + name, fontSize = 14.sp,
                    fontWeight = FontWeight.Black, lineHeight = 18.sp,
                    textAlign = TextAlign.Center, color = if (enabled && highlight) SpaceInk else Color.White)
            }
            if (hint != null) Text(hint, fontSize = 12.sp, lineHeight = 16.sp,
                textAlign = TextAlign.Center, color = if (enabled && highlight) SpaceInk else TribeSand)
        }
    }
}

@Composable
private fun TribeScene(s: TribeSession, modifier: Modifier) {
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
private fun TribePanel(s: TribeSession, modifier: Modifier) {
    val g = s.game
    val shape = RoundedCornerShape(17.dp)
    key(g.page, g.cell, g.recipe, g.trainee, g.lane, g.decision) {
        Column(modifier.clip(shape).background(TribeSand).border(2.dp, StarGold, shape)
            .orbitScroll(rememberScrollState(), light = true, innerPadding = true).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                    if (name && site != null) Text(site.type.title, color = SpaceInk, fontSize = 12.sp,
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
            TribeText(if (large) home else "${g.voyage.title} · $home", true)
            if (large) {
                OrbitFit(g.incomeLine.replace(" ", ""), color = SpaceInk, max = 13, min = 9)
            } else TribeText(g.incomeLine)
            if (!g.canSail) {
                TribeText(if (large) "先建箭塔，再派盾卫守北岸。" else "先建一座箭塔，再招募盾卫守住北岸。")
                GardenButton("在北岸建箭塔", Modifier.fillMaxWidth()) { s.change { locate(TribeBuilding.TOWER) } }
            } else {
                TribeText(g.phase)
                GardenButton("去布阵", Modifier.fillMaxWidth()) { s.change { show(TribePage.PLAN) } }
            }
            TribeText("点空地建造，点已有建筑升级或移位。下次远航仍保留家园。")
            TribeText("木石各存 36，令旗连同小队最多 9 面。")
            TribeBuildMeter(island)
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
            TribeText(type.effect(1))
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
            TribeText(site.type.effect(site.level))
            when {
                reason == null -> TribePurchase(s, "升级", site.cost) { improve(site) }
                site.type != TribeBuilding.HALL && site.level < 3 ->
                    GardenButton("前往议事厅", Modifier.fillMaxWidth(), subtitle = reason) {
                        s.change { locate(TribeBuilding.HALL) }
                    }
                else -> TribeText(reason)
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
}
