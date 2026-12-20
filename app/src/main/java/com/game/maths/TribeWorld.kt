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
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.math.PI
import kotlin.math.sin

// Leave room for the coast label, four sites and the four navigation tabs.
// Width is measured in dp after the outer padding and any tablet zoom.
internal const val TRIBE_COMPACT_FIELD = 216
internal fun tribeCommandWidth(width: Float): Float {
    val standard = (width * .38f).coerceIn(minOf(222f, width * .6f), 380f)
    return minOf(standard, (width - TRIBE_COMPACT_FIELD - 6f).coerceAtLeast(156f))
}

internal val LocalTribeNarrow = staticCompositionLocalOf { false }

internal object TribeWorld : OrbitWorld {
    override val stages = TribeVoyage.campaign.map {
        OrbitStage(it.title, it.goal, it.region)
    } + OrbitStage("漂流瓶委托", "随机海域的三站攻守，最后一站有首领", "特别航线", true)
    override val instructions = listOf(
        "第一次上岛，点「答题采集」。答对后点「在北岸建箭塔」，再点「建造」。点「去布阵」，选「盾卫」，再点「开始守岛」。",
        "答对一题，起初得 2 木、2 石、1 面旗。第 5 关起和漂流瓶委托里，奖励翻倍。木材和石头各存 36，旗和待出发的小队合计最多 9。",
        "在「家园」点空地上的加号，选好建筑再点「建造」。点建筑能升级或移动。大本营不能移。回收前看好能拿回多少木材和石头。",
        "点「航线」看对手。点「布阵」，先选海岸，再点兵种。每面令旗派一队，每路最多三队。有敌人的海岸都要派兵。出发前点已派小队能收回令旗。",
        "兵种选对了，战力加 4。盾卫克大钳蟹，弓手克海鸥，锤匠克硬壳龟，鹰骑克章鱼。建好兵营，点「训练」能升级。",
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
                val panel = tribeCommandWidth(maxWidth.value / zoom).dp
                val density = LocalDensity.current
                val roomy = maxWidth >= 800.dp && maxHeight >= 410.dp
                CompositionLocalProvider(LocalDensity provides Density(density.density * zoom, density.fontScale),
                    LocalTribeNarrow provides (panel < 210.dp)) {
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
    text: String, title: Boolean = false, modifier: Modifier = Modifier, color: Color = TribeNight
) {
    Text(text, modifier.fillMaxWidth(), color = color, fontSize = when {
        !title -> 13.sp
        LocalCompactGameLabels.current -> 15.sp
        else -> 16.sp
    },
        lineHeight = if (title) 21.sp else 18.sp, fontWeight = if (title) FontWeight.Black else FontWeight.Medium,
        textAlign = TextAlign.Center, style = OrbitHintStyle)
}

/** Local effects run only for a short interval after a visible action. Pausing
 * suspends them without changing game or save state. Only Canvas reads phase. */
@Composable
internal fun tribeCue(event: Any, paused: Boolean): FloatState {
    val progress = remember(event) { mutableFloatStateOf(0f) }
    LaunchedEffect(progress, paused) {
        if (paused || progress.floatValue >= 1f) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (progress.floatValue < 1f) {
            val now = withFrameNanos { it }
            progress.floatValue = (progress.floatValue + (now - previous).coerceIn(0L, 80_000_000L) / 800_000_000f)
                .coerceAtMost(1f)
            previous = now
        }
    }
    return progress
}

private fun Modifier.tribePlank(light: Boolean, enabled: Boolean, plank: Boolean = false) = drawBehind {
    val dp = 1.dp.toPx()
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind
    val pale = enabled && light
    val (top, bottom) = when {
        !enabled -> Color(0xFF537478) to Color(0xFF47646B)
        pale -> Color(0xFFFFE59D) to Color(0xFFF4B35E)
        plank -> Color(0xFFA45D33) to Color(0xFF824122)
        else -> Color(0xFF1A778B) to TribeHarbor
    }
    drawRect(Brush.verticalGradient(listOf(top, bottom)))
    val grain = if (pale || plank) TribeTeak else TribeNight
    if (plank || pale) {
        for (i in 0..4) {
            val x = (i * 17 % 10) * .08f * w
            val y = h * (.17f + .15f * i)
            drawArc(grain.copy(.15f), 215f, 111f, false, Offset(x, y), Size(w * .32f, dp * 7),
                style = Stroke(dp, cap = StrokeCap.Round))
        }
        drawOval(grain.copy(.17f), Offset(w * .76f, h * .74f), Size(w * .11f, dp * 3), style = Stroke(dp))
    }
    drawLine(Color.White.copy(.48f), Offset(0f, dp * 2f), Offset(w, dp * 2f), dp * 1.8f)
    drawLine(grain.copy(.58f), Offset(0f, h - dp * 1.5f), Offset(w, h - dp * 1.5f), dp * 4)
    for (x in listOf(dp * 6.5f, w - dp * 6.5f)) {
        val rivet = Offset(x, if (plank) dp * 7f else h * .50f)
        drawCircle(grain.copy(.84f), dp * 2.8f, rivet)
        drawCircle(TribePine, dp * 1.9f, rivet - Offset(dp * .4f, dp * .6f))
    }
}

@Composable
internal fun TribeCommand(
    label: String, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true,
    subtitle: String? = null, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val edge = if (primary && enabled) TribeTeak else TribeNight
    val text = if (primary && enabled) Color(0xFF522D21) else Color.White
    val compact = LocalCompactGameLabels.current
    Column(modifier.heightIn(min = 48.dp).clip(shape).tribePlank(primary, enabled)
        .border(1.5.dp, edge, shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(label, textAlign = TextAlign.Center, fontSize = if (compact && !primary) 14.sp else 15.sp,
            lineHeight = 20.sp, fontWeight = FontWeight.Black, color = text)
        if (subtitle != null) Text(subtitle, textAlign = TextAlign.Center,
            fontSize = 12.sp, lineHeight = 17.sp, color = text)
    }
}

private fun Modifier.tribeChart() = drawBehind {
    val dp = 1.dp.toPx()
    val w = size.width
    val h = size.height
    val ink = TribeTeak.copy(.065f)
    for (i in 1..(w / (dp * 26f)).toInt()) {
        val x = dp * i * 26f
        drawLine(ink, Offset(x, 0f), Offset(x, h), dp * .74f)
    }
    for (i in 1..(h / (dp * 26f)).toInt()) {
        val y = dp * i * 26f
        drawLine(ink, Offset(0f, y), Offset(w, y), dp * .74f)
    }
    val p = Offset(w * .91f, h * .83f)
    val r = size.minDimension * .30f
    drawCircle(ink, r, p, style = Stroke(dp * 3f))
    drawCircle(ink, r * .87f, p, style = Stroke(dp * 1.2f))
    repeat(8) { i -> rotate(i * 45f, p) {
        val needle = p + Offset(0f, if (i % 2 == 0) -r else -.69f * r)
        drawLine(ink, needle, p + Offset(.13f * r, 0f), dp * 2f)
        drawLine(ink, needle, p - Offset(.13f * r, 0f), dp * 2f)
    } }
    // Rope binding down both edges with twisted fibres and brass ferrules.
    for (x in listOf(3f * dp, w - 3f * dp)) {
        drawLine(TribeDeck, Offset(x, 0f), Offset(x, h), 5.6f * dp)
        drawLine(TribePine, Offset(x, 0f), Offset(x, h), 3.5f * dp)
        for (i in 1..(h / (dp * 7f)).toInt()) {
            val y = dp * i * 7f
            drawLine(TribeTeak.copy(.72f), Offset(x - 1.7f * dp, y), Offset(x + 1.7f * dp, y - 3.5f * dp), dp)
        }
    }
}

@Composable
internal fun TribeTile(
    modifier: Modifier, name: String, hint: String?, highlight: Boolean = false, enabled: Boolean = true,
    icon: (DrawScope.() -> Unit)? = null, onClick: () -> Unit
) {
    val bg = when {
        !enabled -> Color(0xFF526F76)
        highlight -> TribePine
        else -> TribeHarbor
    }
    val shape = RoundedCornerShape(8.dp)
    val narrow = LocalTribeNarrow.current
    val enlarged = icon != null && (narrow || LocalDensity.current.fontScale >= 1.22f)
    Row(modifier.heightIn(min = 48.dp).clip(shape).background(bg)
        .border(1.5.dp, if (highlight) TribeTeak else TribeNight, shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && !enlarged) Canvas(Modifier.size(36.dp), onDraw = icon)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            // With larger text the price/power line needs the full card width.
            if (enlarged && !narrow && icon != null && name.length > 2) Canvas(Modifier.size(30.dp), onDraw = icon)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (enlarged && icon != null && (narrow || name.length <= 2)) {
                    Canvas(Modifier.size(if (narrow) 19.dp else 24.dp), onDraw = icon)
                }
                OrbitFit(name, max = 14, min = 11,
                    color = if (enabled && highlight) TribeNight else Color.White)
            }
            if (hint != null) OrbitFit(hint, max = 12, min = 10,
                color = if (enabled && highlight) TribeNight else TribeSand)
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
        if (overview) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val pages = listOf(TribePage.HOME, TribePage.TRAIN, TribePage.PLAN, TribePage.ROUTE)
            val columns = if (maxWidth < 204.dp) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (tabs in pages.chunked(columns)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (tab in tabs) TribeDockTab(s, tab, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TribeDockTab(s: TribeSession, page: TribePage, modifier: Modifier) {
    val active = s.game.page == page
    val enabled = s.game.decision == null
    val shape = RoundedCornerShape(7.dp)
    BoxWithConstraints(modifier.heightIn(min = 48.dp).clip(shape)
        .tribePlank(active, enabled, plank = true)
        .border(1.5.dp, if (active) TribePine else TribeTeak, shape)
        .semantics { selected = active }
        .clickable(enabled = enabled, role = Role.Tab) { s.change { show(page) } },
        contentAlignment = Alignment.Center) {
        val icon = maxWidth >= 78.dp && LocalDensity.current.fontScale < 1.25f
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icon) Canvas(Modifier.size(30.dp)) {
                val d = size.minDimension
                when (page) {
                    TribePage.HOME -> tribeBuilding(TribeSite(TribeBuilding.HALL, 1), center, d)
                    TribePage.TRAIN -> tribeWarrior(TribeUnit.RAM, center, d)
                    TribePage.PLAN -> tribeWarrior(TribeUnit.SHIELD, center, d)
                    else -> tribeBuilding(TribeSite(TribeBuilding.PORT, 1), center, d)
                }
            }
            OrbitFit((if (!icon && active) "› " else "") + page.title,
                color = if (active && enabled) Color(0xFF522D21) else Color.White, min = 11, max = 14,
                weight = FontWeight.Black)
        }
    }
}

@Composable
private fun TribePanel(s: TribeSession, modifier: Modifier, roomy: Boolean = false) {
    val g = s.game
    val shape = RoundedCornerShape(10.dp)
    key(g.page, g.cell, g.recipe, g.trainee, g.lane, g.decision) {
        Column(modifier.clip(shape).background(TribeSand).tribeChart().border(1.dp, TribeTeak, shape)) {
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
            if (roomy && g.result == OrbitResult.PLAYING) {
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
                        when (i) {
                            0 -> {
                                tribeSiteBase(p, d)
                                tribeBuilding(tower, p, d)
                            }
                            1 -> {
                                tribeWarrior(unit, p - Offset(0f, d * .052f), d * .95f)
                                tribeSkiff(p, d, 0f)
                            }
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
                    g.decision == TribeDecision.MOVE -> "准备移动"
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
                                tribeWake(center + Offset(0f, d * .29f), d, .4f)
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
    val surf = tribeCue(Triple(g.cell, g.stock, g.recipe), s.controls.paused)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val nameSpace = with(LocalDensity.current) { 16.sp.toDp() }
        val height = maxOf(166.dp, maxHeight, 16.dp + (nameSpace * 2f + 8.dp) * 3f)
        val dense = maxWidth < 265.dp
        val width = maxOf(TRIBE_COMPACT_FIELD.dp, maxWidth)
        val name = height / 3f > nameSpace + 55.dp && width / 4f > nameSpace * 3.5f
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
            Box(Modifier.size(width, height)) {
                Canvas(Modifier.fillMaxSize()) { tribeWater(area, home = true) }
                Canvas(Modifier.fillMaxSize()) { tribeSurf(surf.floatValue) }
                Column(Modifier.fillMaxSize().padding(horizontal = if (dense) 1.dp else 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (coast in TribeCoast.entries) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (dense) 1.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(coast.title.toList().joinToString("\n"), color = Color.White,
                                fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.background(TribeNight, RoundedCornerShape(4.dp))
                                    .border(1.dp, TribePine, RoundedCornerShape(4.dp))
                                    .padding(horizontal = if (dense) 2.dp else 3.dp, vertical = 3.dp))
                            repeat(TribeIsland.COLUMNS) { col ->
                                val index = coast.ordinal * TribeIsland.COLUMNS + col
                                val site = g.island.site(index)
                                val selectedCell = g.cell == index
                                val preview = if (selectedCell && site == null) g.recipe?.let { TribeSite(it, 1) } else null
                                // One site owns its own progress. Loading a saved island does
                                // not play twelve construction effects, or re-run a purchase.
                                val previous = remember(g, index) { arrayOf(site) }
                                val changed = remember(g, index, site) { previous[0] != site }
                                SideEffect { previous[0] = site }
                                val work = if (changed && site != null) tribeCue(site, s.controls.paused) else null
                                val label = "${coast.title}第 ${col + 1} 格，" + when {
                                    site != null -> "${site.type.title} ${site.level} 级"
                                    preview != null -> "待建${preview.type.title}"
                                    else -> "空地"
                                }
                                val shape = RoundedCornerShape(10.dp)
                                val focus = when {
                                    selectedCell -> Modifier.background(TribeSand.copy(.32f))
                                        .border(2.dp, TribeTeak, shape).border(1.dp, TribePine, shape)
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
                                    // A translucent blueprint has no foundation, level or
                                    // completion check. Only a paid site gets those details.
                                    val plot = Modifier.weight(1f).fillMaxWidth()
                                    Canvas(if (preview == null) plot else plot.alpha(.60f)) {
                                        if (preview != null) tribeBuilding(preview, center, size.minDimension * .87f)
                                        else if (site == null) tribeVacancy(index, selectedCell) else {
                                            val progress = work?.floatValue ?: 1f
                                            val d = size.minDimension
                                            val movement = if (progress < 1f) progress
                                                else if (selectedCell) surf.floatValue else 1f
                                            val pulse = sin(movement * PI * 3).toFloat().coerceAtLeast(0f)
                                            tribeSiteBase(center, d)
                                            tribeBuilding(site, center, d * .96f, pulse)
                                            if (progress < 1f) tribeConstruction(center, d, progress)
                                        }
                                        if (selectedCell && preview == null) {
                                            val p = Offset(9.dp.toPx(), 9.dp.toPx())
                                            drawCircle(TribeNight, 8.dp.toPx(), p)
                                            drawLine(StarGold, p - Offset(4.dp.toPx(), 0f), p + Offset(-1.dp.toPx(), 3.dp.toPx()),
                                                2.dp.toPx(), StrokeCap.Round)
                                            drawLine(StarGold, p + Offset(-1.dp.toPx(), 3.dp.toPx()), p + Offset(4.dp.toPx(), -3.dp.toPx()),
                                                2.dp.toPx(), StrokeCap.Round)
                                        }
                                    }
                                    val caption = when {
                                        site != null -> site.type.title + " " + site.level
                                        preview != null -> "待建"
                                        else -> null
                                    }
                                    if (caption != null && (name || dense && height >= 190.dp)) {
                                        val badge = Modifier.background(TribeSand.copy(.92f), RoundedCornerShape(6.dp))
                                        if (dense) OrbitFit(caption.replace(" ", ""), badge.padding(horizontal = 1.dp),
                                            color = TribeTeak, max = 11, min = 9)
                                        else Text(caption, color = TribeTeak, fontSize = 12.sp, lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold, modifier = badge.padding(horizontal = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Derive the suggested action from the actual island. A replay can have
 * timber, stone and buildings in stock but no flags for this voyage. */
internal enum class TribeHomeStep(val button: String, val hint: String) {
    GATHER("答题采集", "答对 1 题，攒够木石。"),
    NORTH("在北岸建箭塔", "选好位置，再点「建造」。"),
    FLAG("答题拿旗", "派盾卫需要 1 面旗。"),
    PLAN("去布阵", "选盾卫守北岸。")
}

internal val TribeGame.homeStep: TribeHomeStep?
    get() = when {
        page != TribePage.HOME || decision != null || recipe != null -> null
        cell >= 0 && (island.site(cell) == null || cell == TribeIsland.HALL) -> null
        !canSail && !island.fits(TribeBuilding.TOWER.price) -> TribeHomeStep.GATHER
        !canSail -> TribeHomeStep.NORTH
        stage != 1 || assigned > 0 -> null
        flags == 0 -> TribeHomeStep.FLAG
        else -> TribeHomeStep.PLAN
    }

@Composable
private fun TribeHomeAction(s: TribeSession, step: TribeHomeStep) {
    val hint = if (LocalTribeNarrow.current) when (step) {
        TribeHomeStep.GATHER -> "答对1题攒够木石"
        TribeHomeStep.NORTH -> "接着点「建造」"
        TribeHomeStep.FLAG -> "派盾卫要1面旗"
        TribeHomeStep.PLAN -> "选盾卫守北岸"
    } else step.hint
    TribeCommand(step.button, Modifier.fillMaxWidth(), subtitle = hint) {
        if (s.game.homeStep == step) when (step) {
            TribeHomeStep.GATHER, TribeHomeStep.FLAG -> s.ask()
            TribeHomeStep.NORTH -> s.change { locate(TribeBuilding.TOWER) }
            TribeHomeStep.PLAN -> s.change { show(TribePage.PLAN) }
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
    val step = g.homeStep
    val coast = if (index < 0) "" else TribeCoast.entries[index / TribeIsland.COLUMNS].title
    when {
        index < 0 -> {
            val narrow = LocalTribeNarrow.current
            val large = narrow || LocalDensity.current.fontScale >= 1.7f
            val home = "${island.hall} 级大本营"
            OrbitFit(home, color = TribeTeak, max = if (LocalCompactGameLabels.current) 15 else 16, min = 12)
            TribeFieldScale {
                OrbitFit(if (large) g.incomeLine.replace(" ", "") else g.incomeLine, color = SpaceInk, max = 13, min = 10)
            }
            if (step != null) {
                TribeHomeAction(s, step)
            } else {
                TribeText(g.phase)
                TribeCommand("去布阵", Modifier.fillMaxWidth()) { s.change { show(TribePage.PLAN) } }
            }
            if (g.canSail) {
                val unit = g.enemy(g.lane)?.counter
                val camp = island.level(TribeBuilding.CAMP)
                if (unit != null && island.rank(unit) < TribeIsland.MAX_RANK) {
                    val rank = island.rank(unit)
                    val building = when {
                        camp == 0 -> "建兵营"
                        camp < rank -> "升级兵营"
                        else -> "训练${unit.title}"
                    }
                    TribeCommand(building, Modifier.fillMaxWidth(), primary = false,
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
            TribeText(when {
                !g.canSail -> "大本营外再建1座。\n点加号选空地。"
                narrow -> "点加号建造，点楼升级。\n建筑一直保留。"
                else -> "点加号建造，点建筑升级。\n造好的建筑会一直保留。"
            })
            TribeBuildMeter(island)
            OrbitFit(if (narrow) "上限 木石各${TribeIsland.STORE}，旗和队共${TribeGame.FLAGS}"
                else "上限 · 木石各${TribeIsland.STORE}，令旗和小队共${TribeGame.FLAGS}",
                color = SpaceInk, max = 13, min = if (narrow) 10 else 11, weight = FontWeight.Medium)
            OrbitFit(if (narrow) "三星 满耐久，最多${g.voyage.thrifty}旗"
                else "三星 · 满耐久，最多用${g.voyage.thrifty}面旗",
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
                            s.change { if (cell == index) { if (found) locate(structure) else preview(structure) } }
                        }
                    }
                }
            }
            TribeCommand("返回家园", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
        }
        site == null && type != null -> {
            TribeText("$coast · 待建${type.title}", true)
            TribeText(type.effect(1, g.harvest))
            TribePurchase(s, "建造", type.price) { construct(type, index) }
            TribeCommand("重选建筑", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
            TribeIncome(g)
        }
        site != null && g.decision == TribeDecision.MOVE -> {
            TribeText("移动${site.type.title}", true)
            TribeText("点空地移过去，点另一座建筑交换位置。大本营不能动。")
            TribeCommand("取消移动", Modifier.fillMaxWidth()) { s.change { cancel() } }
        }
        site != null && g.decision == TribeDecision.RECYCLE -> {
            val refund = island.accepted(site.refund)
            TribeText("回收${site.type.title}吗？", true)
            TribeText("返还 ${refund.label}。" + if (refund != site.refund) "超出仓库容量的部分会丢失。" else "")
            TribeCommand("保留建筑", Modifier.fillMaxWidth()) { s.change { cancel() } }
            TribeCommand("确认回收", Modifier.fillMaxWidth(), primary = false) {
                s.change { if (cell == index) confirmRecycle() }
            }
        }
        site != null -> {
            val reason = island.upgradeReason(index)
            TribeText("$coast · ${site.type.title} ${site.level} 级", true)
            TribeText(site.type.effect(site.level, g.harvest))
            if (step != null) TribeHomeAction(s, step)
            when {
                reason == null -> {
                    TribeText("升级后 · ${site.type.effect(site.level + 1, g.harvest)}")
                    TribePurchase(s, "升到 ${site.level + 1} 级", site.cost, primary = step == null) { improve(site, index) }
                }
                site.type != TribeBuilding.HALL && site.level < 3 ->
                    TribeCommand("前往大本营", Modifier.fillMaxWidth(), primary = step == null, subtitle = reason) {
                        s.change { locate(TribeBuilding.HALL) }
                    }
                else -> TribeText(reason)
            }
            if (site.type == TribeBuilding.CAMP) {
                TribeCommand("去训练", Modifier.fillMaxWidth(), primary = false) {
                    s.change {
                        show(TribePage.TRAIN)
                        enemy(lane)?.counter?.let { selectUnit(it) }
                    }
                }
            }
            if (site.type != TribeBuilding.HALL) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TribeCommand("移动", Modifier.weight(1f), primary = false) { s.change { if (cell == index) rearrange(false) } }
                    TribeCommand("回收", Modifier.weight(1f), primary = false) { s.change { if (cell == index) rearrange(true) } }
                }
            }
            TribeCommand("收起详情", Modifier.fillMaxWidth(), primary = false) { s.change { cancel() } }
            TribeIncome(g)
            TribeBuildMeter(island)
        }
    }
}

@Composable
private fun TribeIncome(g: TribeGame) {
    if (LocalTribeNarrow.current) {
        TribeFieldScale { OrbitFit(g.incomeLine.replace(" ", ""), color = TribeNight, max = 13, min = 10) }
    } else TribeText(g.incomeLine)
}

// Occupied plots include the permanent hall. The first mission's building
// objective excludes it, so this meter reports space, not objective progress.
internal val TribeIsland.occupiedPlots get() = buildings + 1
internal val TribeIsland.plotLabel get() = "已用 $occupiedPlots/${TribeIsland.CELLS} 格"

@Composable
private fun TribeBuildMeter(island: TribeIsland) {
    val used = island.occupiedPlots
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(island.plotLabel, color = SpaceInk, fontWeight = FontWeight.Bold,
            fontSize = 13.sp, lineHeight = 18.sp)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(TribeIsland.CELLS) { n ->
                Spacer(Modifier.weight(1f).height(8.dp).background(
                    if (n < used) TribeHarbor else Color(0xFFD9B681), RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
private fun TribePurchase(
    s: TribeSession, action: String, price: TribeCost, primary: Boolean = true, buy: TribeGame.() -> Unit
) {
    val enough = s.game.island.fits(price)
    TribeCommand(if (enough) action else "答题采集", Modifier.fillMaxWidth(), primary = primary,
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
                        val rank = g.island.rank(unit)
                        val motion = if (current) tribeCue(unit to rank, s.controls.paused) else null
                        val shape = RoundedCornerShape(9.dp)
                        Column(Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .background(if (current) TribeSand else TribeNight.copy(.72f))
                            .border(if (current) 3.dp else 1.dp, if (current) TribeDeck else TribeMint, shape)
                            .semantics { selected = current }.clickable(role = Role.Button) { s.change { selectUnit(unit) } }
                            .padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                                val d = size.minDimension
                                val time = motion?.floatValue ?: 1f
                                tribeSiteBase(center, d)
                                tribeWarrior(unit, center, d * .93f, pose = TribePose(
                                    load = tribePulse(time, 0f, .3f, .51f),
                                    thrust = .7f * tribePulse(time, .26f, .51f, .78f),
                                    spring = tribePulse(time, .51f, .67f, 1f)
                                ))
                            }
                            Text("${unit.title} $rank 级", fontWeight = FontWeight.Bold, fontSize = 14.sp,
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
        else -> TribeCommand(if (g.island.find(TribeBuilding.CAMP) < 0) "去建兵营" else "前往兵营",
            Modifier.fillMaxWidth(), subtitle = reason) { s.change { locate(TribeBuilding.CAMP) } }
    }
    TribeText("训练永久有效，所有同类小队都会变强。")
    TribeCommand("去布阵", Modifier.fillMaxWidth(), primary = false) { s.change { show(TribePage.PLAN) } }
}
