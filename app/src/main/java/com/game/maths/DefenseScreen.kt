package com.game.maths

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.atan2
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SpaceNight = Color(0xFF17223F)
private val OrbitMint = Color(0xFF8BD9B4)
private val DangerCoral = Color(0xFFF47C78)

internal fun DefenseBattlefield.roofSurfaceOffset(column: Float, cellH: Float) =
    if (roof) (5f - column).coerceIn(0f, 5f) * cellH * .048f else 0f

private fun DefenseBattlefield.boardCellHeight(height: Float) =
    height / (rowCount + if (roof) roofSurfaceOffset(0f, 1f) else 0f)

private const val BATTLE_PLANT_RADIUS = .347f

private fun plantStackOffset(layer: Int, base: DefensePlant?): Float {
    val lift = when (base) {
        DefensePlant.FLOWERPOT -> .137f
        DefensePlant.LILYPAD -> .09f
        else -> 0f
    }
    return when (layer) {
        0 -> .213f
        2 -> .095f - lift
        else -> -lift
    }
}

@Composable
internal fun DefenseScreen(
    settings: GameSettings,
    audio: AudioDirector,
    onSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val initialDifficulty = remember { DefensePreferences.load(context) }
    var difficulty by rememberSaveable { mutableStateOf(initialDifficulty) }
    var deckNames by rememberSaveable {
        mutableStateOf((DefensePlant.entries.take(7) + DefensePlant.LILYPAD).joinToString(",") { it.name })
    }
    var battlefield by rememberSaveable { mutableStateOf(DefenseBattlefield.LAWN_POOL) }
    var flowPage by remember { mutableStateOf("MODES") }
    var campaignLevelId by rememberSaveable { mutableIntStateOf(0) }
    var gardenMode by rememberSaveable { mutableStateOf(GardenMode.MINI) }
    var gardenKey by rememberSaveable { mutableStateOf("") }
    val gardenLevel = remember(gardenKey) { GardenLevels.get(gardenKey) }
    val records = remember(context) { GardenProgress(context) }
    val store = remember(context) {
        BattleStore(context.filesDir.resolve(if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) "battles_lab" else "battles"))
    }
    val scope = rememberCoroutineScope()
    var saves by remember { mutableStateOf(emptyList<String>()) }
    var loaded by remember { mutableStateOf<BattleCheckpoint?>(null) }
    var pending by remember { mutableStateOf<PendingBattle?>(null) }
    var busy by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    var cleanupError by remember { mutableStateOf<String?>(null) }
    val mapPage = if (gardenLevel != null) "GARDEN" else if (campaignLevelId > 0) "CAMPAIGN" else "MODES"
    val deck = remember(deckNames) {
        deckNames.split(',').mapNotNull { name -> DefensePlant.entries.firstOrNull { it.name == name } }
    }
    val campaignLevel = remember(campaignLevelId) { DefenseCampaign.level(campaignLevelId) }
    val battleDeck = deck
    // A recreated activity must not start a fresh game from an old "started" flag.
    var started by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var guideOpen by remember { mutableStateOf(false) }
    var guideZombieName by rememberSaveable { mutableStateOf<String?>(null) }
    var guidePlantName by rememberSaveable { mutableStateOf<String?>(null) }
    var statusMessage by rememberSaveable { mutableStateOf("先选左侧植物，再点高亮格种下") }
    var statusTone by remember { mutableStateOf(Color.White) }
    var focusedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var actionRevision by remember { mutableIntStateOf(0) }
    var hudRevision by remember { mutableIntStateOf(0) }
    val boardFrame = remember { mutableIntStateOf(0) }
    val activeBattlefield = gardenLevel?.field ?: campaignLevel?.battlefield ?: battlefield
    val engine = remember(activeBattlefield, campaignLevel?.id, gardenKey, loaded) {
        loaded?.game ?: DefenseEngine(battlefield = activeBattlefield, campaignLevel = campaignLevel, gardenLevel = gardenLevel)
    }
    @Suppress("UNUSED_VARIABLE") val actionFrame = actionRevision
    val cardElapsedMs = remember(engine, hudRevision) { engine.elapsedMs }
    val run = engine.garden
    val resting = run?.resting == true
    // Snapshot the record at the start of this run, before completed boards are persisted.
    val previousBest = remember(run) { loaded?.previousBest ?: gardenLevel?.takeIf { it.endless }?.let(records::best) ?: 0 }
    var milestone by remember(run) { mutableStateOf("") }
    fun accessible(slot: String): Boolean {
        val garden = GardenLevels.get(slot)
        if (garden != null) return GardenLevels.unlocked(garden, records.cleared, BuildConfig.UNLOCK_DEFENSE_CAMPAIGN)
        return slot == FREE_BATTLE || (slot.startsWith("CAMPAIGN_") &&
            slot.substringAfter('_').toIntOrNull()?.let { it in 1..DefenseCampaignProgress.unlockedThrough(context) } == true)
    }
    LaunchedEffect(started, flowPage) {
        if (!started) saves = store.slots().await().getOrNull().orEmpty().filter(::accessible)
    }
    fun leaveRun() {
        if (gardenLevel != null && run != null) records.record(gardenLevel, run.completed, engine.won)
        started = false
        paused = false
        focusedCell = null
        loaded = null
        engine.reset()
        flowPage = mapPage
    }
    fun saveBattle(exit: Boolean) {
        if (!started || engine.finished || busy) return
        val snapshot = try {
            BattleCheckpoint(engine, deck, difficulty, previousBest).encode()
        } catch (_: Exception) {
            saveError = true
            paused = !resting
            return
        }
        if (exit) busy = true
        val write = store.write(engine.slot, snapshot, automatic = !exit)
        scope.launch {
            val result = write.await()
            if (exit) busy = false
            if (result.isFailure) {
                paused = !resting
                saveError = true
            } else if (exit) leaveRun()
        }
    }
    if (started && !engine.finished) {
        BattleAutosave(engine, deck, actionRevision, paused,
            onBackground = {
                if (engine.question != null) audio.stopVoice()
                if (!resting) paused = true
            }, save = { if (!saveError) saveBattle(false) })
    }
    fun removeFinished(slot: String) {
        val removal = store.remove(slot)
        scope.launch {
            if (removal.await().isFailure) cleanupError = slot
            else saves = saves - slot
        }
    }
    LaunchedEffect(engine, engine.finished) {
        if (engine.finished) removeFinished(engine.slot)
    }
    fun askToLeave() {
        if (engine.finished) leaveRun() else saveBattle(true)
    }
    var inspected by remember(engine) { mutableStateOf<DefenseZombieUnit?>(null) }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardExtent by remember { mutableStateOf(Offset.Zero) }
    var starTarget by remember { mutableStateOf(Offset.Zero) }

    BackHandler(enabled = guideOpen) { guideOpen = false; guideZombieName = null; guidePlantName = null; inspected = null }
    BackHandler(enabled = flowPage == "CAMPAIGN" || flowPage == "GARDEN") { flowPage = "MODES" }
    BackHandler(enabled = flowPage == "SETUP" && !started && !guideOpen) {
        flowPage = mapPage
    }
    BackHandler(enabled = started && !guideOpen) {
        if (busy) return@BackHandler
        if (engine.finished || resting) {
            askToLeave()
            return@BackHandler
        }
        if (!paused && engine.question?.card != null) {
            engine.abandonQuestion()
            statusMessage = "卡片保留，点卡可继续原题"
            actionRevision++
            return@BackHandler
        }
        paused = !paused
        statusMessage = if (paused) "已暂停，可继续、查看图鉴或保存退出" else "战局继续"
    }
    cleanupError?.let { slot ->
        BattleDialog("旧存档未能清除", "本局已结束，但选关页可能仍显示之前的进度。",
            "重试清除", "关闭",
            onConfirm = { cleanupError = null; removeFinished(slot) },
            onOther = { cleanupError = null }, onDismiss = { cleanupError = null }, audio = audio)
    }
    if (saveError) {
        BattleDialog("这次进度未保存", "战局仍在。请检查手机剩余空间，稍后再试。",
            "重试保存", if (resting) "返回整备" else "返回战局",
            onConfirm = { saveError = false; saveBattle(false) },
            onOther = { saveError = false }, onDismiss = { saveError = false }, audio = audio)
    }
    LaunchedEffect(milestone) {
        if (milestone.isNotEmpty()) { delay(2_000); milestone = "" }
    }
    LaunchedEffect(statusMessage, actionRevision) {
        if (statusMessage.isNotEmpty()) {
            delay(2_200)
            statusMessage = ""
        }
    }
    LaunchedEffect(engine, started, difficulty, paused, guideOpen, resting) {
        if (!started || paused || guideOpen || resting) return@LaunchedEffect
        var lastFrame = 0L
        var lastHudFrame = 0L
        var lastBossHealth = -1
        var lastExposed = false
        var lastPlantHitSoundEvent = engine.plantHitSoundEvents
        var lastZombieBiteSoundEvent = engine.zombieBiteSoundEvents
        var allOpened = engine.special?.vasesOpened == true
        while (!engine.finished && engine.garden?.resting != true) {
            val frameTime = withFrameNanos { it }
            if (lastFrame != 0L) {
                val previous = run?.completed
                engine.step(((frameTime - lastFrame) / 1_000_000L).coerceIn(1L, 100L), difficulty)
                if (!allOpened && engine.special?.vasesOpened == true) {
                    allOpened = true
                    milestone = "罐子全开！"
                    hudRevision++
                }
                if (run != null && run.completed != previous && !run.resting && !engine.finished) {
                    milestone = "第 ${run.completed} 旗守住了！" +
                        if (run.reserve) "  ☀ 补给 +300" else "  ·  再守 1 旗可以换卡"
                    audio.success()
                    hudRevision++
                }
                if (engine.plantHitSoundEvents != lastPlantHitSoundEvent) audio.plantHit()
                if (engine.zombieBiteSoundEvents != lastZombieBiteSoundEvent) audio.zombieBite()
                lastPlantHitSoundEvent = engine.plantHitSoundEvents
                lastZombieBiteSoundEvent = engine.zombieBiteSoundEvents
                if (engine.finished || engine.garden?.resting == true) {
                    hudRevision++
                    if (engine.won || engine.garden?.resting == true) audio.success() else audio.retry()
                }
            }
            boardFrame.intValue++
            val boss = engine.special?.mech
            val bossChanged = boss != null && (boss.health != lastBossHealth || boss.vulnerable != lastExposed)
            if (bossChanged || lastHudFrame == 0L || frameTime - lastHudFrame >= 250_000_000L) {
                hudRevision++
                lastHudFrame = frameTime
                lastBossHealth = boss?.health ?: -1
                lastExposed = boss?.vulnerable == true
            }
            lastFrame = frameTime
        }
    }
    LaunchedEffect(campaignLevel?.id, engine.finished, engine.won) {
        if (campaignLevel != null && engine.finished && engine.won) {
            DefenseCampaignProgress.complete(context, campaignLevel.id)
        }
    }
    LaunchedEffect(engine, run?.completed, engine.finished) {
        if (gardenLevel != null && run != null && (run.completed > 0 || engine.finished))
            records.record(gardenLevel, run.completed, engine.won)
    }

    fun enter(slot: String, saved: BattleCheckpoint? = null) {
        val garden = GardenLevels.get(slot)
        val adventure = slot.removePrefix("CAMPAIGN_").toIntOrNull()?.let(DefenseCampaign::level)
        loaded = saved
        gardenKey = garden?.key.orEmpty()
        if (garden != null) gardenMode = garden.mode
        campaignLevelId = adventure?.id ?: 0
        if (saved != null) {
            battlefield = saved.game.battlefield
            difficulty = saved.difficulty
        } else difficulty = DefensePreferences.load(context)
        val cards = saved?.deck ?: garden?.deck ?: adventure?.let(DefenseCampaign::defaultDeck)
            ?: (DefensePlant.entries.take(7) + DefensePlant.LILYPAD)
        deckNames = cards.distinct().joinToString(",") { it.name }
        flowPage = "SETUP"
        started = saved != null
        paused = false
        focusedCell = null
        pending = null
        statusMessage = saved?.game?.resumePractice(settings) ?: if (saved != null) "已恢复上次进度" else ""
        statusTone = OrbitMint
        actionRevision++
    }
    fun open(slot: String) {
        if (busy || pending != null || !accessible(slot)) return
        busy = true
        val from = flowPage
        scope.launch {
            val result = store.read(slot).await()
            busy = false
            if (from != flowPage) return@launch
            val bytes = result.getOrNull()
            if (result.isSuccess && bytes == null) enter(slot)
            else pending = PendingBattle(slot, bytes?.let {
                try { BattleCheckpoint.decode(slot, it) } catch (_: Exception) { null }
            })
        }
    }
    pending?.let { choice ->
        ResumeDialog(choice, audio, onResume = { enter(choice.slot, it) },
            onRestart = { enter(choice.slot) }, onDismiss = { pending = null })
    }

    if (flowPage == "MODES") {
        DefenseModeMenu(
            audio = audio,
            recent = saves.firstOrNull(),
            onResume = ::open,
            onAdventure = { audio.tap(); gardenKey = ""; flowPage = "CAMPAIGN" },
            onGarden = { gardenMode = it; flowPage = "GARDEN" },
            onFreeBattle = { open(FREE_BATTLE) },
            onSettings = onSettings,
            onBack = onBack
        )
        return
    }
    if (flowPage == "GARDEN") {
        GardenMap(gardenMode, records, gardenKey, saves, audio, onBack = { flowPage = "MODES" },
            onOpen = { open(it.key) })
        return
    }
    if (flowPage == "CAMPAIGN") {
        DefenseCampaignMap(
            audio = audio,
            saves = saves,
            onBack = { flowPage = "MODES" },
            onStartLevel = { open(campaignSlot(it.id)) }
        )
        return
    }

    if (guideOpen) {
        DefenseGuidebook(onBack = { guideOpen = false; guideZombieName = null; guidePlantName = null; inspected = null },
            battlefield = activeBattlefield, inspected = inspected, gardenExtraChallenge = settings.gardenExtraChallenge,
            initialZombie = guideZombieName?.let { name -> ZombieKind.entries.firstOrNull { it.name == name } },
            initialPlant = guidePlantName?.let { name -> DefensePlant.entries.firstOrNull { it.name == name } })
        return
    }

    if (!started || resting) {
        DefenseSetup(difficulty, deck, activeBattlefield, audio, campaignLevel, run, engine, previousBest, busy,
            onDeckChange = { updated ->
                val required = when {
                    activeBattlefield.hasPool -> DefensePlant.LILYPAD
                    activeBattlefield.roof -> DefensePlant.FLOWERPOT
                    else -> null
                }
                val validDeck = if (required == null) updated.take(8)
                    else (updated.filterNot { it == required }.take(7) + required)
                deckNames = validDeck.joinToString(",") { it.name }
            },
            onBattlefield = { battlefield = it }, onDifficulty = {
            difficulty = it
            DefensePreferences.save(context, it)
        },
            onBack = { if (resting) askToLeave() else flowPage = mapPage },
            onGuide = { guideOpen = true }, onStart = {
                if (busy || (started && engine.garden?.resting != true)) return@DefenseSetup
                if (resting) run?.resume(engine) else engine.start()
                started = true
                focusedCell = null
                milestone = ""
                statusTone = StarGold
                actionRevision++
                statusMessage = when {
                    run?.task == GardenTask.RAIN -> "点落下的种子，再解锁卡片"
                    run?.task == GardenTask.VASES -> "先砸绿色罐子，点卡答题"
                    run?.reverse == true -> "吃掉向日葵，自动获得 125 阳光"
                    engine.special?.fixedDeck == true -> "点卡答题，答对后直接点棋盘使用"
                    run?.survival == true && resting -> "第 ${run.nextFlag} 旗开始，阵地和阳光已保留"
                    engine.special != null -> "点卡答题解锁，再点选卡"
                    else -> "战斗开始：先布置产能，再部署火力"
                }
                audio.tap()
            })
        return
    }

    val question = engine.question
    if (question != null && !engine.finished && !paused && settings.voiceEnabled) {
        // A new prompt or a deliberate resume speaks once. HUD frames, attempts
        // on a retained card and keyboard edits do not restart the narration.
        DisposableEffect(question) {
            val retries = question.card?.mistakes ?: 0
            val index = engine.answeredCorrectly.toLong() + engine.answeredIncorrectly + 1 - retries
            audio.sayQuestion(question.problem, index.coerceIn(1L, 1_000_000L).toInt())
            onDispose { audio.stopVoice() }
        }
    }
    val special = engine.special
    val mech = special?.mech
    val balance = engine.gardenBalance
    val prompt = special?.promptCard(engine)
    val answerTaps = remember(engine) { OrbitTapGuard() }
    DefenseWindow(Modifier.padding(4.dp).orbitTapBoundary(answerTaps) {
        when {
            engine.finished -> "result"
            paused -> "paused"
            else -> engine.question ?: engine
        }
    }) {
        // Read these inside the subcomposition too. The engine changes in place,
        // so an action or a HUD-only update may otherwise skip this subtree.
        @Suppress("UNUSED_VARIABLE") val action = actionRevision
        @Suppress("UNUSED_VARIABLE") val hud = hudRevision
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (special == null || balance != null) {
                    val change = engine.lastSunChange
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        HudPill("☀ ${balance ?: engine.sun}", StarGold, modifier = Modifier.onGloballyPositioned {
                            val position = it.positionInRoot()
                            starTarget = Offset(position.x + it.size.width / 2f, position.y + it.size.height / 2f)
                        })
                        if (balance != null) Text(when {
                            change != null -> "${change.reason} ${change.signedAmount()}"
                            run?.reverse == true -> "派出才扣阳光"
                            run?.planning == true -> "铲除可退还"
                            else -> "剩余阳光"
                        }, color = if (change != null && change.amount > 0) OrbitMint else Color.White,
                            maxLines = 1, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (special != null) {
                    if (run?.reverse != true && run?.task != GardenTask.AQUARIUM) HudPill("♥ ${engine.lives}", DangerCoral)
                    if (mech != null) {
                        MechStatus(mech.phase, mech.remainingPercent, mech.remainingFraction, mech.damageTrail,
                            ((mech.exposedMs + 999) / 1000).toInt())
                    }
                    Text(if (run != null && special.customSupply) run.hint(engine) else special.hint(engine, statusMessage),
                        color = StarGold, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                } else if (run != null) {
                    HudPill("♥ ${engine.lives}", DangerCoral)
                    if (engine.autoPickupCharges > 0) HudPill("自动 ×${engine.autoPickupCharges}", OrbitMint)
                    if (run.level.endless && run.completed > 0) HudPill("已守 ${run.completed} 旗", OrbitMint)
                    Text(run.hint(engine), color = StarGold, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                } else Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudPill("♥ ${engine.lives}/5", DangerCoral)
                    if (engine.autoPickupCharges > 0) HudPill("自动收集 ×${engine.autoPickupCharges}", OrbitMint)
                    if (campaignLevel != null) HudPill("${campaignLevel.label} ${campaignLevel.title}", StarGold, SpaceInk)
                    (engine.flagWarning() ?: engine.campaignWarning())?.let { HudPill(it, DangerCoral, Color.White) }
                    HudPill(engine.battlefield.title, Color(0xFF34486B), Color.White)
                    HudPill("波 ${engine.attackWaveCount} · ${engine.elapsedMs / 60_000}:${(engine.elapsedMs / 1_000 % 60).toString().padStart(2, '0')}", Color(0xFF34486B), Color.White)
                }
                if (run?.planning == true) GardenButton("出击", onClick = {
                    statusMessage = run.launchRequirement(engine) ?: if (run.launch(engine)) "已出击" else "请先完成当前题目"
                    statusTone = StarGold
                    actionRevision++
                }, enabled = !paused && question == null)
                if (special?.actionOnly != true && run?.canShovel != false) Box(Modifier.width(64.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(9.dp))
                    .background(if (engine.shovelMode) StarGold else Color(0xFFE8F2E9))
                    .clickable(enabled = question == null && !paused) {
                        engine.toggleShovel()
                        statusMessage = if (engine.shovelMode) "已选铲除：点击要移除的植物" else "已取消铲除"
                        statusTone = if (engine.shovelMode) StarGold else Color.White
                        audio.tap()
                        actionRevision++
                    }.padding(horizontal = 5.dp, vertical = 4.dp)) {
                    Text(if (engine.shovelMode) "取消" else "⌑ 铲除",
                        color = SpaceInk, fontSize = 11.sp, fontWeight = FontWeight.Black,
                        maxLines = 1, softWrap = false,
                        modifier = Modifier.align(Alignment.Center))
                }
                GardenButton("暂停", enabled = !engine.finished && !paused) {
                    audio.tap()
                    paused = true
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (special != null) {
                    SupplyRail(special, special.cards.toList(), special.picked, prompt, balance,
                        battleTime = { boardFrame.intValue.let { engine.elapsedMs } },
                        enabled = question == null && !paused && !engine.finished &&
                            (run?.reserve != true || run.planning)) { card ->
                        val shortage = engine.sunShortage(card)
                        statusMessage = engine.tapSupply(card, settings)
                        statusTone = if (shortage != null) DangerCoral else StarGold
                        audio.tap()
                        actionRevision++
                    }
                } else Column(Modifier.width(88.dp).fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)).background(Color(0xFF27385C)).padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("植物 · 费用", color = StarGold, fontSize = 9.sp, fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = GridCells.Fixed(1), modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                    items(battleDeck) { plant ->
                        val selected = engine.selected == plant
                        val copyTarget = engine.selected == DefensePlant.IMITATER && engine.imitaterTarget == plant
                        val cost = engine.cost(plant)
                        val unaffordable = cost != null && engine.sun < cost
                        val remaining = ((engine.readyAt[plant] ?: 0L) - cardElapsedMs).coerceAtLeast(0L)
                        val cooldownFraction = if (remaining > 0) (remaining.toFloat() /
                            engine.rechargeMs(plant).coerceAtLeast(1L)).coerceIn(0f, 1f) else 0f
                        val cardShape = RoundedCornerShape(9.dp)
                        Box(Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(cardShape)
                            .background(if (selected) StarGold else if (copyTarget) Color(0xFFC3E8D5) else Color(0xFFE8F2E9))
                            .border(if (selected || copyTarget) 2.dp else 1.dp,
                                if (selected) StarGold else if (copyTarget) OrbitMint else Color(0xFFD8E8D8), cardShape)
                            .clickable(enabled = question == null && !paused) {
                                val wasSelected = engine.selected == plant
                                val choosingCopy = engine.selected == DefensePlant.IMITATER && plant != DefensePlant.IMITATER
                                statusMessage = if (choosingCopy) engine.chooseImitaterTarget(plant) else engine.select(plant)
                                statusTone = if (wasSelected || engine.selected == plant ||
                                    choosingCopy && engine.imitaterTarget == plant) { audio.tap(); OrbitMint }
                                    else { audio.retry(); DangerCoral }
                                actionRevision++
                            }
                            .padding(horizontal = 2.dp, vertical = 1.dp)) {
                            Column(Modifier.fillMaxWidth().align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.Center) {
                                    PlantPortrait(plant, Modifier.size(30.dp))
                                    if (remaining > 0) {
                                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                            .fillMaxHeight(cooldownFraction).background(Color(0xC8334159)))
                                        Text("${(remaining + 999) / 1_000}s", color = Color.White, fontSize = 15.sp,
                                            lineHeight = 18.sp, fontWeight = FontWeight.Black,
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xCC1B2944)).padding(horizontal = 4.dp, vertical = 1.dp))
                                    }
                                }
                                Text(plant.title, color = SpaceInk, fontSize = 8.sp, lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Text(cost?.let { "☀ $it" } ?: "复制", color = Color(0xFF23314D),
                                    fontSize = 9.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black,
                                    modifier = Modifier.fillMaxWidth()
                                        .background(if (selected) Color(0xFFFFE2A1) else Color(0xFFE5EAD8))
                                        .padding(horizontal = 1.dp, vertical = 2.dp), textAlign = TextAlign.Center)
                            }
                            if (remaining == 0L && unaffordable) {
                                Box(Modifier.matchParentSize().background(Color(0x80334159)))
                            }
                        }
                    }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize().onGloballyPositioned {
                    val position = it.positionInRoot()
                    boardOrigin = position
                    boardExtent = Offset(it.size.width.toFloat(), it.size.height.toFloat())
                }) {
                    DefenseBoard(engine, boardFrame, question == null && !paused, focusedCell,
                        onTapCell = { row, col ->
                            focusedCell = row to col
                            val action = engine.playCell(row, col)
                            statusMessage = action.message
                            statusTone = when (action.cue) {
                                BoardCue.REWARD -> { audio.success(); OrbitMint }
                                BoardCue.OPEN -> { audio.tap(); StarGold }
                                BoardCue.TAP -> { audio.tap(); Color.White }
                            }
                            actionRevision++
                        },
                        onTapZombie = { unit ->
                            inspected = unit
                            guideZombieName = unit.type.name
                            guidePlantName = null
                            paused = true
                            guideOpen = true
                        },
                        onTapPlant = { type ->
                            guidePlantName = type.name
                            guideZombieName = null
                            paused = true
                            guideOpen = true
                        },
                        onTapStar = { id ->
                            val tapped = engine.tapStar(id, settings)
                            val opened = engine.question
                            if (tapped != null && opened != null) {
                                statusMessage = if (opened.largeSun)
                                    "大阳光 · ${opened.challengeHint} · 答对得 ${opened.value} 阳光"
                                else "阳光题已开启：答对可得 ${opened.value} 阳光"
                                statusTone = StarGold
                                audio.tap()
                            }
                            else {
                                statusMessage = if (engine.sunQuestion(id)?.largeSun == true && settings.gardenExtraChallenge)
                                    GARDEN_NO_CHALLENGE
                                else "暂时无法打开这份阳光"
                                statusTone = StarGold
                            }
                            actionRevision++
                        })
                    if (paused && !engine.finished) {
                        GardenPanel(Modifier.align(Alignment.Center).widthIn(max = 340.dp).fillMaxWidth()) {
                            Text("Ⅱ 战局已暂停", color = SpaceInk, fontSize = 23.sp, lineHeight = 30.sp,
                                fontWeight = FontWeight.Black)
                            Text("敌人和植物冷却均已暂停", color = SpaceInk, fontSize = 13.sp,
                                modifier = Modifier.padding(top = 3.dp, bottom = 11.dp))
                            GardenButton("▶ 继续守护", Modifier.fillMaxWidth(), enabled = !busy) {
                                audio.tap()
                                paused = false
                                statusMessage = "战局继续"
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GardenButton("📖 打开图鉴", Modifier.weight(1f), primary = false, enabled = !busy) {
                                    audio.tap()
                                    guideZombieName = null
                                    guidePlantName = null
                                    guideOpen = true
                                }
                                GardenButton(if (busy) "保存中…" else "保存并退出", Modifier.weight(1f),
                                    primary = false, enabled = !busy) {
                                    audio.tap()
                                    askToLeave()
                                }
                            }
                        }
                    }
                    if (question != null && !paused && !engine.finished) {
                        var missed by remember(question) { mutableStateOf<Int?>(null) }
                        DefenseQuestionPanel(question.problem, question.value, difficulty, settings.answerMode,
                            question.largeSun, question.challengeHint,
                            draft = question.draft, planning = run?.planning == true,
                            onKey = { key ->
                                if (engine.question === question && !engine.finished && !paused) {
                                    audio.keypadTap()
                                    question.enterKey(key)
                                    actionRevision++
                                }
                            },
                            cardName = question.card?.let { it.label(checkNotNull(special).rule) },
                            fixedDeck = special?.fixedDeck == true,
                            mistakes = question.card?.mistakes ?: 0,
                            missed = missed,
                            onAnswer = { choice ->
                                if (engine.question !== question || engine.finished || paused) return@DefenseQuestionPanel
                                if (choice != null && missed == choice.toInt()) return@DefenseQuestionPanel
                                val answer = choice ?: AnswerExpression.evaluate(question.draft) ?: return@DefenseQuestionPanel
                                val correct = engine.answer(answer, difficulty)
                                if (!correct && engine.question === question) missed = choice?.toInt()
                                audio.stopVoice()
                                audio.practiceAnswer(correct)
                                val autoPickupEarned = correct && engine.lastAutoPickupAward > 0
                                statusMessage = when {
                                    question.card != null && correct && special?.fixedDeck == true -> when {
                                        run?.reverse == true -> "已选${question.card.attacker?.title}，点蓝格派出"
                                        question.card.tool == null -> "已选${question.card.plant.title}，${question.card.plant.plantingHint()}"
                                        else -> "已选${question.card.tool.title}，点棋盘使用"
                                    }
                                    question.card != null && special?.fixedDeck == true && difficulty == DefenseDifficulty.NIGHTMARE ->
                                        "答错了，点原来的位置重新答题"
                                    question.card != null && correct ->
                                        "${question.card.label(checkNotNull(special).rule)}已解锁，需要时再点这张卡"
                                    question.card != null && difficulty == DefenseDifficulty.NIGHTMARE -> "答错了，这张卡已销毁"
                                    question.card != null -> "再算一次，卡片还在"
                                    correct && question.largeSun && autoPickupEarned -> "大阳光答对！+${question.value} 阳光；另获 2 次自动收集"
                                    correct && question.largeSun -> "大阳光答对！+${question.value} 阳光"
                                    autoPickupEarned -> "答对3题！+${question.value} 阳光，获得 2 次自动收集"
                                    correct -> "答对了！+${question.value} 阳光"
                                    difficulty == DefenseDifficulty.NIGHTMARE -> "答错了！扣除 25 阳光，这份阳光已消散"
                                    else -> if (question.largeSun) "大阳光题答错，这份阳光已消散"
                                        else "答错了，这份阳光已消散；已有阳光不受影响"
                                }
                                statusTone = if (correct) OrbitMint else DangerCoral
                                actionRevision++
                            }, onAbandon = {
                                if (engine.question !== question || engine.finished || paused) return@DefenseQuestionPanel
                                engine.abandonQuestion()
                                statusMessage = when {
                                    question.card != null -> "卡片保留，下次继续原题"
                                    question.largeSun -> "已放弃，大阳光消散"
                                    else -> "已放弃，这份阳光消散"
                                }
                                statusTone = StarGold; actionRevision++ })
                    }
                    if (engine.finished) {
                        GardenPanel(Modifier.align(Alignment.Center).widthIn(max = 420.dp).fillMaxWidth()) {
                            Text(if (run != null) (if (engine.won) "挑战完成！" else "本局结束")
                                else if (engine.won) "轨道守住了！" else "星球核心失守", color = SpaceInk,
                                fontSize = 25.sp, fontWeight = FontWeight.Black)
                            Text(if (run != null) "${run.level.label} · ${run.level.title} · 战斗 ${engine.elapsedMs / 1000} 秒"
                                else if (special != null) "${special.rule.title} · 战斗 ${engine.elapsedMs / 1000} 秒"
                                else "守护 ${(engine.elapsedMs / 60_000)} 分 ${(engine.elapsedMs / 1_000 % 60)} 秒  ·  到达第 ${engine.elapsedMs / 45_000 + 1} 波",
                                color = SpaceInk, fontSize = 13.sp)
                            Text("答对 ${engine.answeredCorrectly} 题  ·  答错 ${engine.answeredIncorrectly} 题" +
                                (if (special == null) "  ·  收集 ${engine.collectedStars} 份阳光" else ""),
                                color = SpaceInk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(when {
                                run != null -> run.resultDetail(engine, previousBest)
                                engine.won -> "核心生命：${engine.lives}/5"
                                else -> "核心已被突破，试试换一种布阵。"
                            },
                                color = SpaceInk, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            val next = when {
                                !engine.won -> null
                                gardenLevel != null -> GardenLevels.get("${gardenLevel.mode.name}_${gardenLevel.number + 1}")
                                    ?.takeIf { GardenLevels.unlocked(it, records.cleared + gardenLevel.key,
                                        BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) }?.key
                                campaignLevel != null -> DefenseCampaign.level(campaignLevel.id + 1)?.let { campaignSlot(it.id) }
                                else -> null
                            }
                            if (next != null) {
                                GardenButton("下一关", Modifier.fillMaxWidth(), enabled = !busy) {
                                    audio.tap()
                                    open(next)
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GardenButton(if (gardenLevel != null) "再来一局" else "再守一局",
                                    Modifier.weight(1f), primary = next == null, enabled = !busy) {
                                    audio.tap()
                                    leaveRun()
                                    flowPage = "SETUP"
                                }
                                GardenButton(when {
                                    gardenLevel != null -> "返回选关"
                                    campaignLevel != null -> "返回关卡地图"
                                    else -> "返回模式选择"
                                }, Modifier.weight(1f), primary = false, enabled = !busy) {
                                    audio.tap()
                                    leaveRun()
                                }
                            }
                        }
                    }
                    if (milestone.isNotEmpty() && question == null && !engine.finished && !paused) {
                        Text(milestone, color = SpaceNight, fontSize = 16.sp, fontWeight = FontWeight.Black,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(12.dp)).background(StarGold)
                                .padding(horizontal = 16.dp, vertical = 7.dp))
                    } else if (statusMessage.isNotEmpty() && special?.actionOnly != true && question == null && !engine.finished && !paused) {
                        Text(statusMessage, color = statusTone, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 520.dp)
                                .clip(RoundedCornerShape(9.dp)).background(Color(0xDD1B2944))
                                .padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }
        Canvas(Modifier.fillMaxSize().onGloballyPositioned { overlayOrigin = it.positionInRoot() }) {
            boardFrame.intValue
            if (boardExtent.x > 0f && starTarget.x > 0f && starTarget.y > 0f) {
                engine.starFlights.forEach { flight ->
                    drawStarFlight(flight, boardOrigin - overlayOrigin, boardExtent,
                        starTarget - overlayOrigin, engine.battlefield)
                }
            }
        }
    }
}

@Composable
private fun DefenseWindow(inner: Modifier, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(SpaceNight).gameSafeArea().then(inner)) {
        OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) { content(this@BoxWithConstraints) }
    }
}

@Composable
private fun DefenseSetupColumn(content: @Composable ColumnScope.() -> Unit) {
    DefenseWindow(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun DefenseSupplyPreview(rule: DefenseRule, deck: List<DefensePlant>, run: GardenRun?) {
    val cards = remember(run, run?.completed, deck) {
        when {
            run?.puzzle != null -> run.puzzle.previewCards(run.completed)
            run?.arcade != null -> run.arcade.previewCards()
            else -> deck.map { SupplyCard(it, 0L) }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { card ->
            Column(Modifier.widthIn(min = 84.dp).clip(RoundedCornerShape(14.dp)).background(SpaceInk).padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    card.attacker != null -> ZombiePortrait(card.attacker, Modifier.size(46.dp))
                    card.tool != null -> GardenToolIcon(card.tool, 46.dp)
                    else -> SupplyIcon(card.plant, rule, Modifier.size(46.dp))
                }
                Text(card.label(rule), color = Color.White, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
    val grafts = remember(run) { run?.arcade?.previewGrafts().orEmpty() }
    if (grafts.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("本关敌人", color = StarGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (unit in grafts) {
                Canvas(Modifier.size(38.dp)) {
                    drawGraftZombie(unit, center, size.minDimension * .31f, frame = 0)
                }
                Text(when (unit.bud) {
                    DefensePlant.WALL -> "坚果护甲"
                    DefensePlant.DOUBLE -> "双发连射"
                    DefensePlant.JALAPENO -> "辣椒炸整行"
                    else -> "豌豆远射"
                }, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SurvivalPreview(run: GardenRun) {
    val waves = remember(run.level, run.nextFlag) {
        run.level.survivalPreview(run.nextFlag).map { (flag, enemies) ->
            flag to enemies.groupingBy { it }.eachCount()
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)
        .clip(RoundedCornerShape(10.dp)).background(SpaceInk).padding(horizontal = 10.dp, vertical = 4.dp)) {
        // Drop the portraits before letting a narrow screen hide names or counts.
        val scale = LocalDensity.current.fontScale
        val portraits = waves.all { (_, counts) ->
            val labelChars = counts.entries.sumOf { (kind, n) ->
                kind.title.removeSuffix("僵尸").length + if (n > 1) 2 else 0
            }
            maxWidth.value >= (94 + labelChars * 12) * scale + counts.size * 37
        }
        Column(Modifier.heightIn(max = 100.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for ((flag, counts) in waves) {
                val total = counts.values.sum()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("第 $flag 旗", color = StarGold, fontWeight = FontWeight.Black,
                        fontSize = 13.sp, lineHeight = 17.sp)
                    Text("$total 只", color = OrbitMint, fontSize = 12.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(start = 6.dp, end = 12.dp))
                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((kind, count) in counts) {
                            Row(Modifier.clearAndSetSemantics { contentDescription = "${kind.title} $count 只" },
                                verticalAlignment = Alignment.CenterVertically) {
                                if (portraits) ZombiePortrait(kind, Modifier.size(24.dp))
                                val name = kind.title.removeSuffix("僵尸")
                                Text(if (count > 1) "$name×$count" else name,
                                    color = Color.White, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefenseSetup(
    difficulty: DefenseDifficulty, deck: List<DefensePlant>, battlefield: DefenseBattlefield,
    audio: AudioDirector, campaignLevel: DefenseCampaignLevel?, run: GardenRun?, engine: DefenseEngine, previousBest: Int, busy: Boolean,
    onDeckChange: (List<DefensePlant>) -> Unit,
    onBattlefield: (DefenseBattlefield) -> Unit, onDifficulty: (DefenseDifficulty) -> Unit,
    onBack: () -> Unit, onGuide: () -> Unit, onStart: () -> Unit
) {
    val rule = run?.level?.rule ?: campaignLevel?.rule
    DefenseSetupColumn {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(run?.setupTitle()
                    ?: campaignLevel?.let { "${it.label} · ${it.title}" } ?: "花园保卫战",
                    color = StarGold, fontSize = 25.sp, fontWeight = FontWeight.Black)
                Text(run?.setupGoal(engine) ?: campaignLevel?.objective ?: "开局 200 阳光 · 选择植物种植",
                    color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (run?.level?.endless == true) {
                HudPill(run.recordLabel(previousBest), OrbitMint)
                Spacer(Modifier.width(8.dp))
            }
            Text("📖 单位图鉴", color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF34486B))
                    .clickable(onClick = onGuide).heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 9.dp))
            Spacer(Modifier.width(8.dp))
            if (rule == null) Text("${deck.size}/8", color = StarGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        if (run?.resting == true && run.survival && run.level.number > 5) SurvivalPreview(run)
        if (rule != null) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(when (run?.task) {
                    GardenTask.VASES -> "开局和罐中的植物 · 点卡答题解锁，再选卡种植"
                    GardenTask.BREACH -> "点僵尸答题 · 答对后直接点右侧蓝格派出"
                    GardenTask.REELS -> "点摇杆答题后点棋盘 · 抽到的植物卡也要答题"
                    GardenTask.RESERVE -> "点植物答题 · 答对后点高亮格种下"
                    GardenTask.AQUARIUM, GardenTask.SWAP, GardenTask.TWIST ->
                        "点工具答题 · 答对后直接点棋盘使用"
                    else -> "点卡答题解锁 · 再点选卡 · 点棋盘使用"
                }, color = OrbitMint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                DefenseSupplyPreview(rule, deck, run)
                Text(when {
                    run?.task == GardenTask.VASES -> "绿色罐子里有植物。灯笼草能照亮附近的罐子，植物击倒才计分。"
                    run?.reverse == true -> "派出才扣阳光，吃掉向日葵自动获得 125 阳光。场上没有队员且买不起新队员时结束。"
                    run?.arcade?.match != null -> "左侧六列是花圃。没有三连不扣次数，空位可用一步补种。"
                    run?.task == GardenTask.AQUARIUM -> "点鱼喂食，等 4 秒点金泡。鱼变红时尽快投喂，选好奖杯后点水面兑换。"
                    run?.reserve == true -> "布阵时答题再种植，铲除退还费用。首旗出击前至少答对五题。"
                    rule == DefenseRule.FINALE -> "可以提前解锁反制卡。机甲蓄力或球滚动时选卡反制，不占花盆。"
                    run?.arcade != null -> "守住全部进攻，完成上方目标。清扫器击倒不计分，需要时会预告补防行。"
                    else -> "不消耗阳光，可以趁空闲先解锁多张卡，留到出怪时使用。"
                }, color = StarGold, fontSize = 13.sp)
            }
        } else LazyVerticalGrid(columns = GridCells.Fixed(7), modifier = Modifier.weight(1f).fillMaxWidth()
            .padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(DefensePlant.entries.filter { campaignLevel == null || it in campaignLevel.allowedPlants }) { plant ->
                val inDeck = plant in deck
                Column(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(9.dp))
                    .semantics { selected = inDeck }
                    .border(if (inDeck) 2.dp else 1.dp, if (inDeck) StarGold else Color(0xFF485C7B), RoundedCornerShape(9.dp))
                    .background(if (inDeck) StarGold else Color(0xFF29395C))
                    .clickable {
                        when {
                            inDeck && deck.size > 1 -> { onDeckChange(deck - plant); audio.tap() }
                            !inDeck && deck.size < 8 -> { onDeckChange(deck + plant); audio.tap() }
                        }
                    }.padding(horizontal = 3.dp, vertical = 2.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    PlantPortrait(plant, Modifier.size(29.dp))
                    Text(plant.title, color = if (inDeck) SpaceInk else Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 11.sp)
                    Text(if (plant == DefensePlant.IMITATER) "战斗中选复制对象" else "${plant.cost} 阳光",
                        color = if (inDeck) SpaceInk else Color(0xFFD5E3F4), fontSize = 8.sp, lineHeight = 10.sp)
                }
            }
        }
        if (campaignLevel == null && run == null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("场景", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            DefenseBattlefield.entries.forEach { option ->
                Column(Modifier.width(132.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (option == battlefield) StarGold else Color(0xFF29395C))
                    .clickable { if (option != battlefield) { onBattlefield(option); audio.tap() } }
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(option.title, color = if (option == battlefield) SpaceInk else Color.White,
                        fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Text(option.detail, color = if (option == battlefield) SpaceInk else Color.White,
                        fontSize = 8.sp, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (run?.resting == true) {
                Text(if (run.survival) run.refitHint() else "新阵型 · ${run.level.title}",
                    color = OrbitMint, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            } else {
                Text("答题节奏", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                DefenseDifficulty.entries.forEach { option ->
                    Column(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (option == difficulty) StarGold else Color(0xFF29395C))
                        .clickable {
                            if (option != difficulty) { onDifficulty(option); audio.tap() }
                        }.padding(horizontal = 5.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text(option.title, color = if (option == difficulty) SpaceInk else Color.White,
                            fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text(when (option) {
                            DefenseDifficulty.RELAXED -> "答题暂停"
                            DefenseDifficulty.HARD -> "继续计时"
                            DefenseDifficulty.NIGHTMARE -> when {
                                engine.special?.fixedDeck == true -> "不停战 · 答错换题"
                                rule != null -> "不停战 · 答错毁卡"
                                else -> "不停战 · 答错扣25"
                            }
                        }, color = if (option == difficulty) SpaceInk else Color.White, fontSize = 10.sp)
                    }
                }
            }
            GardenButton(when {
                run?.resting != true -> "返回"
                busy -> "保存中…"
                else -> "保存并退出"
            }, primary = false, enabled = !busy) { audio.tap(); onBack() }
            GardenButton(when {
                run?.resting == true -> "继续第 ${run.nextFlag} ${run.unitLabel}"
                run != null -> "开始挑战"
                else -> "开始守护"
            }, enabled = !busy, onClick = onStart)
        }
    }
}

@Composable
private fun MechStatus(phase: Int, percent: Int, health: Float, trail: Float, seconds: Int) {
    val color = when (phase) {
        1 -> OrbitMint
        2 -> StarGold
        3 -> Color(0xFFFF913D)
        else -> DangerCoral
    }
    val state = when {
        percent == 0 -> "已击破"
        seconds > 0 -> "低头可打 ${seconds}秒"
        else -> "抬头防护"
    }
    Column(Modifier.width(146.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("机甲 $percent%", color = color, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text(state, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
            drawRect(Color(0xFF46516D))
            if (health > 0f) {
                drawRect(Color.White, size = Size(size.width * trail, size.height))
                drawRect(color, size = Size(size.width * health, size.height))
            }
            for (i in 1..3) {
                val x = size.width * i / 4f
                drawLine(SpaceNight, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
            }
        }
    }
}

@Composable
private fun HudPill(text: String, tint: Color, contentColor: Color = SpaceInk, modifier: Modifier = Modifier) {
    Text(text, color = contentColor,
        fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(13.dp)).background(tint)
            .padding(horizontal = 9.dp, vertical = 6.dp))
}

@Composable
private fun DefenseBoard(
    engine: DefenseEngine, frameState: MutableIntState, enabled: Boolean, focusedCell: Pair<Int, Int>?,
    onTapCell: (Int, Int) -> Unit, onTapZombie: (DefenseZombieUnit) -> Unit,
    onTapPlant: (DefensePlant) -> Unit, onTapStar: (Long) -> Unit
) {
    val changePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }
    Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(15.dp))
        .pointerInput(engine, enabled) {
            detectTapGestures { point ->
                val cellW = size.width / 9f
                val cellH = engine.battlefield.boardCellHeight(size.height.toFloat())
                val pointerCol = (point.x / cellW).toInt().coerceIn(0, 8)
                val pointerY = point.y - engine.battlefield.roofSurfaceOffset(pointerCol + .5f, cellH)
                val pointerRow = (pointerY / cellH).toInt()
                val run = engine.garden
                val vase = engine.special?.vases?.any { it.row == pointerRow && it.col == pointerCol } == true
                if (enabled && (vase || run != null && (run.sideBoard || run.task == GardenTask.RAIN ||
                        run.task == GardenTask.STEALTH || run.task == GardenTask.VASES))) {
                    onTapCell(pointerRow, pointerCol)
                    return@detectTapGestures
                }
                if (enabled && engine.cobTargeting != null) {
                    onTapCell(pointerRow, pointerCol)
                    return@detectTapGestures
                }
                val star = if (enabled) engine.stars.lastOrNull {
                    kotlin.math.abs(point.x - (it.col + .5f) * cellW) < cellW * .43f &&
                        kotlin.math.abs(point.y - ((it.row + .15f + it.progress.coerceIn(0f, 1f) * .35f) * cellH +
                            engine.battlefield.roofSurfaceOffset(it.col + .5f, cellH))) < cellH * .43f
                } else null
                if (enabled && star == null && engine.selected == null && !engine.shovelMode && engine.plants.any {
                        it.type == DefensePlant.COB && it.row == pointerRow && it.occupiesColumn(pointerCol)
                    }) {
                    onTapCell(pointerRow, pointerCol)
                    return@detectTapGestures
                }
                val zombie = if (enabled && star == null && engine.selected == null && !engine.shovelMode) engine.zombies.lastOrNull {
                    !it.underground && it.mowerCrushedMs == 0L && it.swallowedMs == 0L &&
                        !engine.isFogged(it.row, it.x.toInt().coerceIn(0, 8)) &&
                        it.pose(cellW, cellH, engine.battlefield, engine.special?.rule == DefenseRule.MINI).contains(point, it)
                } else null
                val plant = if (enabled && star == null && zombie == null && engine.selected == null && !engine.shovelMode) {
                    val field = engine.battlefield
                    engine.plants.asSequence().filter { unit ->
                        if (kotlin.math.abs(point.x - (unit.col + .5f) * cellW) >= cellW * .36f) return@filter false
                        val base = engine.plants.firstOrNull {
                            it.row == unit.row && it.col == unit.col && it.stackLayer == 0
                        }?.let { it.disguiseType ?: it.type } ?: DefensePlant.LILYPAD.takeIf {
                            unit.row in field.waterRows && engine.plants.any { other ->
                                other.row == unit.row && other.col == unit.col && other.type == DefensePlant.CATTAIL
                            }
                        }
                        val y = (unit.row + .53f) * cellH + field.roofSurfaceOffset(unit.col + .5f, cellH) +
                            min(cellW, cellH) * plantStackOffset(unit.stackLayer, base)
                        val halfHeight = if (unit.stackLayer == 2) .18f else .33f
                        kotlin.math.abs(point.y - y) < cellH * halfHeight
                    }.maxByOrNull { it.stackLayer }
                } else null
                when {
                    enabled && engine.special?.actionOnly == true -> onTapCell(pointerRow, pointerCol)
                    star != null -> onTapStar(star.id)
                    zombie != null -> onTapZombie(zombie)
                    plant != null -> onTapPlant(plant.type)
                    enabled -> onTapCell((pointerY / cellH).toInt(), (point.x / cellW).toInt())
                }
            }
        }) {
        val frame = frameState.intValue
        val cellW = size.width / 9f
        val field = engine.battlefield
        val rowCount = field.rowCount
        val cellH = field.boardCellHeight(size.height)
        val base = when {
            field.roof && field.night -> Color(0xFF272B39)
            field.roof -> Color(0xFF6F4038)
            field.night -> Color(0xFF26344A)
            else -> Color(0xFF6F9E73)
        }
        drawRect(base)
        for (r in 0 until rowCount) for (c in 0..8) {
            val left = c * cellW
            val offset = field.roofSurfaceOffset(c + .5f, cellH)
            val top = r * cellH + offset
            val isWater = r in field.waterRows
            val terrain = when {
                isWater && field.night -> if ((r + c) % 2 == 0) Color(0xFF315A70) else Color(0xFF294D65)
                isWater -> if ((r + c) % 2 == 0) Color(0xFF4FA6BD) else Color(0xFF4299B1)
                field.roof && field.night -> if ((r + c) % 2 == 0) Color(0xFF604D55) else Color(0xFF55434D)
                field.roof -> if ((r + c) % 2 == 0) Color(0xFFB65E43) else Color(0xFFA9513B)
                field.night -> if ((r + c) % 2 == 0) Color(0xFF536548) else Color(0xFF46583F)
                (r + c) % 2 == 0 -> Color(0xFF95C887)
                else -> Color(0xFF7EB779)
            }
            drawRoundRect(terrain,
                Offset(left + 1, top + 1), androidx.compose.ui.geometry.Size(cellW - 2, cellH - 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(if (field.roof) 4f else 7f))
            if (field.roof) {
                drawLine(Color(0x4A4B2524), Offset(left + 3, top + cellH * .28f),
                    Offset(left + cellW - 3, top + cellH * .28f), strokeWidth = 1.5f)
                drawLine(Color(0x55F0A077), Offset(left + 3, top + cellH * .34f),
                    Offset(left + cellW - 3, top + cellH * .34f), strokeWidth = 1f)
                drawLine(Color(0x563E292A), Offset(left + cellW * .7f, top + cellH * .1f),
                    Offset(left + cellW * .7f, top + cellH * .9f), strokeWidth = 1f)
            } else if (isWater) {
                val rippleX = left + cellW * (.18f + (c % 3) * .19f)
                val rippleY = top + cellH * (.3f + (r % 2) * .34f)
                drawArc(Color(0x66E7FFFF), 190f, 155f, false,
                    Offset(rippleX, rippleY), androidx.compose.ui.geometry.Size(cellW * .42f, cellH * .17f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .025f))
                drawArc(Color(0x4498E6F2), 10f, 155f, false,
                    Offset(left + cellW * .52f, top + cellH * .61f),
                    androidx.compose.ui.geometry.Size(cellW * .32f, cellH * .12f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .02f))
            } else {
                val bladeX = left + cellW * (.22f + (c % 3) * .2f)
                val bladeY = top + cellH * .77f
                drawLine(Color(0x4487E08C), Offset(bladeX, bladeY),
                    Offset(bladeX + cellW * .08f, bladeY - cellH * .11f), strokeWidth = 1.2f)
                if ((r + c) % 4 == 0) drawLine(Color(0x3385D884),
                    Offset(left + cellW * .76f, top + cellH * .7f),
                    Offset(left + cellW * .81f, top + cellH * .59f), strokeWidth = 1f)
            }
            engine.craters[r to c]?.let { expires ->
                val remaining = ((expires - engine.elapsedMs).toFloat() / DOOM_CRATER_MS).coerceIn(0f, 1f)
                val center = Offset(left + cellW * .5f, top + cellH * .56f)
                val rx = cellW * (.26f + .15f * remaining)
                val ry = cellH * (.17f + .14f * remaining)
                val rim = if (isWater) Color(0xFF70CFDC) else Color(0xFFC59666)
                drawOval(rim, center - Offset(rx, ry), Size(rx * 2, ry * 2))
                drawOval(if (isWater) Color(0xFF155168) else Color(0xFF644337),
                    center - Offset(rx * .92f, ry * .93f), Size(rx * 1.84f, ry * 1.65f))
                drawOval(if (isWater) Color(0xFF12364D) else Color(0xFF392B36),
                    center - Offset(rx * .72f, ry * .32f), Size(rx * 1.44f, ry * .9f))
                drawArc(StarGold, -90f, 360f * remaining, false,
                    center - Offset(rx, ry), Size(2 * rx, 2 * ry),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .028f))
            }
            if (focusedCell == (r to c)) drawRoundRect(StarGold.copy(alpha = .32f),
                Offset(left + 2, top + 2), androidx.compose.ui.geometry.Size(cellW - 4, cellH - 4),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f))
            if ((r to c) in engine.iceTrails) {
                drawRoundRect(Color(0xAA9BE6F3), Offset(left + 2, top + cellH * .62f),
                    androidx.compose.ui.geometry.Size(cellW - 4, cellH * .25f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellH * .12f))
                drawLine(Color(0xFFE6FAFF), Offset(left + cellW * .18f, top + cellH * .74f),
                    Offset(left + cellW * .78f, top + cellH * .69f), strokeWidth = 2f)
            }
            if ((r to c) in engine.gravestones) drawGravestone(Offset(left + cellW * .5f, top + cellH * .63f),
                min(cellW, cellH) * .3f)
            if (engine.showsPlantingHint(r, c)) {
                if ((r to c) in engine.gravestones || engine.plants.any { it.row == r && it.col == c }) {
                    // A support, upgrade target or sleeping mushroom would hide a central dot.
                    drawRoundRect(OrbitMint, Offset(left + 4, top + 4), Size(cellW - 8, cellH - 8),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(min(cellW, cellH) * .04f))
                } else drawCircle(OrbitMint.copy(alpha = .22f), min(cellW, cellH) * .34f,
                    Offset(left + cellW / 2, top + cellH / 2))
            }
        }
        if (field.roof) {
            val pitchStart = Offset(0f, field.roofSurfaceOffset(0f, cellH))
            val ridgeStart = Offset(cellW * 5f, 0f)
            val pitchEnd = Offset(0f, size.height + field.roofSurfaceOffset(0f, cellH))
            val ridgeEnd = Offset(cellW * 5f, size.height)
            drawLine(Color(0xFF6B342E), pitchStart, ridgeStart, cellH * .075f)
            drawLine(Color(0xFFD78C63), Offset(0f, pitchStart.y - cellH * .035f),
                Offset(ridgeStart.x, ridgeStart.y - cellH * .035f), cellH * .022f)
            drawLine(Color(0xFF6B342E), pitchEnd, ridgeEnd, cellH * .075f)
            drawLine(Color(0xFFD78C63), Offset(0f, pitchEnd.y + cellH * .035f),
                Offset(ridgeEnd.x, ridgeEnd.y + cellH * .035f), cellH * .022f)
            drawLine(Color(0xFF5B332F), ridgeStart, ridgeEnd, cellW * .035f)
            drawLine(Color(0xFFE5A175), Offset(ridgeStart.x + cellW * .035f, 0f),
                Offset(ridgeEnd.x + cellW * .035f, size.height), cellW * .018f)
            drawLine(Color(0xFF8B4135), Offset(cellW * 5f, cellH * .1f),
                Offset(size.width, cellH * .1f), cellH * .02f)
            drawLine(Color(0xFF8B4135), Offset(cellW * 5f, size.height - cellH * .1f),
                Offset(size.width, size.height - cellH * .1f), cellH * .02f)
            val chimney = Offset(cellW * .32f, cellH * .48f)
            drawRoundRect(Color(0xFF743D34), Offset(chimney.x - cellW * .14f, chimney.y - cellH * .12f),
                androidx.compose.ui.geometry.Size(cellW * .28f, cellH * .24f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellW * .035f))
            drawRoundRect(Color(0xFF332D35), Offset(chimney.x - cellW * .08f, chimney.y - cellH * .08f),
                androidx.compose.ui.geometry.Size(cellW * .16f, cellH * .13f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellW * .04f))
            val dish = Offset(size.width - cellW * .32f, cellH * .35f)
            drawArc(Color(0xFF7B8180), 205f, 130f, false,
                Offset(dish.x - cellW * .16f, dish.y - cellH * .12f),
                androidx.compose.ui.geometry.Size(cellW * .32f, cellH * .22f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(cellW * .035f))
            drawLine(Color(0xFF717777), dish, Offset(dish.x, dish.y + cellH * .13f), cellW * .025f)
        }
        if (field.hasPool) {
            val waterTop = field.waterRows.min() * cellH
            val waterBottom = (field.waterRows.max() + 1) * cellH
            drawRect(Color(0xFFB9A988), Offset(0f, waterTop - cellH * .055f),
                androidx.compose.ui.geometry.Size(size.width, cellH * .09f))
            drawLine(Color(0xFFE8D5AE), Offset(0f, waterTop - cellH * .035f),
                Offset(size.width, waterTop - cellH * .035f), cellH * .025f)
            drawRect(Color(0xFF9F927A), Offset(0f, waterBottom - cellH * .035f),
                androidx.compose.ui.geometry.Size(size.width, cellH * .09f))
            drawLine(Color(0xFFE8D5AE), Offset(0f, waterBottom + cellH * .015f),
                Offset(size.width, waterBottom + cellH * .015f), cellH * .025f)
        }
        if (field.night) {
            val moon = Offset(size.width * .84f, cellH * .32f)
            drawCircle(Color(0x223D64A1), cellW * .34f, moon)
            drawCircle(Color(0xFFFFE8A2), cellW * .17f, moon)
            repeat(8) { index ->
                val x = (index * 37f % 83f + 7f) / 100f * size.width
                val y = (index * 19f % 45f + 8f) / 100f * cellH
                drawCircle(Color(0x99E1E9FF), min(cellW, cellH) * .018f,
                    Offset(x, y), alpha = .75f + (frame % 12) * .01f)
            }
        }
        engine.campaignLevel?.activeRows?.let { activeRows ->
            for (r in 0 until rowCount) if (r !in activeRows) {
                drawRect(Color(0xB5182030), Offset(0f, r * cellH),
                    androidx.compose.ui.geometry.Size(size.width, cellH))
            }
        }
        engine.special?.let { drawSpecialBoard(it, engine, cellW, cellH) }
        engine.garden?.let { drawGardenBoard(it, engine, cellW, cellH) }
        engine.mowerRows.forEach { row ->
            drawLaneCleaner(field, row, MOWER_START_X, cellW, cellH)
        }
        var potCells = 0L
        var padCells = 0L
        var plantedCells = 0L
        var protectedCells = 0L
        for (plant in engine.plants) {
            val cell = 1L shl (plant.row * 9 + plant.col)
            when (plant.stackLayer) {
                0 -> if ((plant.disguiseType ?: plant.type) == DefensePlant.FLOWERPOT) {
                    potCells = potCells or cell
                } else {
                    padCells = padCells or cell
                }
                1 -> {
                    plantedCells = plantedCells or cell
                    if (plant.type == DefensePlant.COB) plantedCells = plantedCells or (cell shl 1)
                    if (plant.type == DefensePlant.CATTAIL) padCells = padCells or cell
                }
                2 -> protectedCells = protectedCells or cell
            }
        }
        fun baseAt(cell: Long) = when {
            potCells and cell != 0L -> DefensePlant.FLOWERPOT
            padCells and cell != 0L -> DefensePlant.LILYPAD
            else -> null
        }
        val cellSize = min(cellW, cellH)
        for (layer in 0..2) for (plant in engine.plants) {
            if (plant.stackLayer != layer) continue
            val cell = 1L shl (plant.row * 9 + plant.col)
            val stackY = plantStackOffset(layer, baseAt(cell)) * cellSize
            val covered = when (layer) {
                0 -> (plantedCells or protectedCells) and cell != 0L
                1 -> protectedCells and cell != 0L
                else -> false
            }
            drawPlant(plant, cellW, cellH, frame, field.roofSurfaceOffset(plant.centerColumn, cellH) + stackY,
                showHealth = !covered, enclosesPlant = layer == 2 && plantedCells and cell != 0L)
        }
        engine.shots.forEach { shot ->
            if (shot.delayMs > 0) return@forEach
            val shotColor = when {
                shot.butter -> Color(0xFFFFE7A1)
                shot.burning -> Color(0xFFFF4D2E)
                shot.slows -> Color(0xFF76D8FF)
                shot.sourceType == DefensePlant.KERNEL -> Color(0xFFFFC93D)
                shot.targetKind == PlantKind.LOB -> if (shot.sourceType == DefensePlant.MELON) Color(0xFF82C94D) else Color(0xFFE7C94B)
                shot.targetKind == PlantKind.LOB_SLOW -> Color(0xFF70D9F2)
                shot.targetKind == PlantKind.COB -> Color(0xFFFF9D42)
                shot.targetKind == PlantKind.PIERCE -> Color(0xFFB6E878)
                shot.targetKind == PlantKind.STAR_SHOT -> StarGold
                shot.targetKind == PlantKind.CATTAIL -> Color(0xFF65D9D0)
                shot.highSpike -> Color(0xFFFFED91)
                else -> Color(0xFF72C94A)
            }
            var pointX = shot.x * cellW
            val spikeLift = if (shot.highSpike) (BALLOON_LANE_Y - .5f) * cellH else 0f
            var launchY = spikeLift
            var scoopWeight = 0f
            if (shot.targetKind == PlantKind.LOB || shot.targetKind == PlantKind.LOB_SLOW) {
                // Blend the draw position from the scoop into the existing hit path.
                val travel = if (shot.flightDurationMs > 0L) shot.flightElapsedMs * shot.speed
                    else abs(shot.x - shot.launchX)
                scoopWeight = (1f - travel / .7f).coerceIn(0f, 1f)
                if (scoopWeight > 0f) {
                    val sourceCell = 1L shl (shot.row * 9 + shot.sourceCol)
                    val plantRadius = cellSize * BATTLE_PLANT_RADIUS
                    val scoopX = (shot.sourceCol + .5f) * cellW + PULT_AMMO_X * plantRadius * shot.direction
                    pointX += (scoopX - shot.launchX * cellW) * scoopWeight
                    launchY = (.03f * cellH + PULT_AMMO_Y * plantRadius +
                        plantStackOffset(1, baseAt(sourceCell)) * cellSize) * scoopWeight
                }
            } else if (abs(shot.x - shot.launchX) < .8f) {
                val lip = shot.plantMuzzle()
                if (lip != Offset.Unspecified) {
                    val weight = 1f - abs(shot.x - shot.launchX) / .8f
                    val source = 1L shl (shot.sourceRow * 9 + shot.sourceCol)
                    val r = cellSize * BATTLE_PLANT_RADIUS
                    pointX += ((shot.sourceCol + .5f - shot.launchX) * cellW + lip.x * r * shot.direction) * weight
                    launchY += ((shot.sourceRow - shot.lane + .03f) * cellH +
                        lip.y * r + plantStackOffset(1, baseAt(source)) * cellSize - spikeLift) * weight
                }
            }
            val point = Offset(pointX, (shot.lane + .5f - shot.arcOffsetCells) * cellH + launchY +
                field.roofSurfaceOffset(pointX / cellW, cellH))
            if (shot.targetKind == PlantKind.LOB || shot.targetKind == PlantKind.LOB_SLOW) {
                val flightRadius = cellSize * when (shot.sourceType) {
                    DefensePlant.KERNEL -> if (shot.butter) .121f else .092f
                    DefensePlant.CABBAGE -> .128f
                    else -> .173f
                }
                val loaded = cellSize * BATTLE_PLANT_RADIUS * shot.sourceType.ammoRadius()
                drawLobFruit(shot.sourceType, point, flightRadius + (loaded - flightRadius) * scoopWeight,
                    shot.flightElapsedMs * .26f * shot.direction, shot.butter)
            } else if (shot.homing || shot.sourceType == DefensePlant.CACTUS) {
                val angle = if (shot.homing) atan2((shot.targetLane - shot.lane) * cellH,
                    (shot.targetX - shot.x) * cellW) else 0f
                val length = min(cellW, cellH) * if (shot.homing) .27f else .2f
                val halfWidth = length * .35f
                val dx = cos(angle) * length
                val dy = sin(angle) * length
                val px = -sin(angle) * halfWidth
                val py = cos(angle) * halfWidth
                drawCircle(shotColor.copy(alpha = .24f), length * .9f, point)
                val spike = Path().apply {
                    moveTo(point.x + dx, point.y + dy)
                    lineTo(point.x - dx * .55f + px, point.y - dy * .55f + py)
                    lineTo(point.x - dx * .55f - px, point.y - dy * .55f - py)
                    close()
                }
                drawPath(spike, shotColor)
            } else if (shot.vectorShot) {
                val outer = min(cellW, cellH) * .19f
                val inner = outer * .44f
                val star = Path().apply {
                    for (index in 0 until 10) {
                        val angle = -Math.PI.toFloat() / 2f + index * Math.PI.toFloat() / 5f
                        val radius = if (index % 2 == 0) outer else inner
                        val x = point.x + cos(angle) * radius
                        val y = point.y + sin(angle) * radius
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(star, shotColor)
            } else {
                val radius = cellSize * if (shot.sourceType == DefensePlant.COB) .25f else .09f
                drawCircle(shotColor.copy(alpha = .32f), radius * 1.65f, point)
                drawCircle(shotColor, radius, point)
                if (shot.targetKind == PlantKind.PIERCE) {
                    drawCircle(shotColor.copy(alpha = .55f), radius * .52f,
                        Offset(point.x - radius * 1.5f, point.y + radius * .3f))
                }
            }
        }
        engine.zombies.forEach { unit ->
            if (engine.garden?.arcade?.visible(engine, unit) == false) {
                val c = Offset(unit.x * cellW, (unit.row + .85f) * cellH)
                drawOval(Color(0xAAF5FFFF), c - Offset(.25f * cellW, .04f * cellH),
                    Size(.5f * cellW, .08f * cellH), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            } else {
                drawZombie(unit, cellW, cellH, engine.elapsedMs,
                    field, engine.special?.rule == DefenseRule.MINI)
            }
        }
        engine.garden?.let { drawGardenOverlay(it, engine, cellW, cellH) }
        engine.special?.let { drawSpecialEffects(it, field, cellW, cellH) }
        engine.graftPeas.forEach { pea ->
            val mouth = graftMuzzle(Offset(pea.origin * cellW, (pea.row + .53f) * cellH), cellSize * .28f)
            val weight = (1f - (pea.launchX - pea.x) / .75f).coerceIn(0f, 1f)
            val point = Offset(pea.x * cellW + (mouth.x - pea.launchX * cellW) * weight, mouth.y)
            val r = cellSize * .092f
            drawLine(Color(0x9BFF8429), point, point + Offset(2.4f * r * (1f - weight), 0f), r * 1.18f)
            drawCircle(Color(0xFF772D23), r * 1.18f, point)
            drawCircle(Color(0xFFD0E748), r * .93f, point)
            drawCircle(Color(0xFFFFFFBD), r * .3f, point - Offset(.3f * r, .31f * r))
        }
        engine.zombieShots.forEach { shot ->
            val ball = shot.ballPosition(cellW, cellH, field, engine.special?.rule == DefenseRule.MINI)
            val r = cellSize * .117f
            val seam = Color(0xFF623929)
            drawCircle(seam, r, ball)
            drawCircle(Color(0xFFFF984C), r * .86f, ball)
            rotate(shot.remainingMs * -.50f, ball) {
                drawLine(seam, ball - Offset(r, 0f), ball + Offset(r, 0f), .12f * r)
                drawOval(seam, ball - Offset(r*.42f, r*.92f), Size(r*.84f, r*1.84f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(r*.105f))
            }
        }
        val highlightSun = engine.garden?.awaitingSunAnswer(engine) == true && engine.question == null
        engine.stars.forEach { star ->
            val y = (star.row + .15f + star.progress.coerceIn(0f, 1f) * .35f) * cellH +
                field.roofSurfaceOffset(star.col + .5f, cellH)
            val x = (star.col + .5f) * cellW
            val radius = min(cellW, cellH) * when {
                star.largeSun -> .2f
                star.coin -> .13f
                else -> .14f
            }
            if (highlightSun && !star.coin && !star.largeSun) {
                drawCircle(SpaceNight, radius * 2f, Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx()))
                drawCircle(StarGold, radius * 2f, Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
            if (star.largeSun) {
                val center = Offset(x, y)
                drawCircle(Color(0x55FFF0A2), radius * 2.2f, center)
                repeat(8) { ray ->
                    val angle = ray * Math.PI.toFloat() / 4f
                    val inner = radius * 1.12f
                    val outer = radius * 1.68f
                    drawLine(Color(0xFFFFD75B),
                        Offset(x + cos(angle) * inner, y + sin(angle) * inner),
                        Offset(x + cos(angle) * outer, y + sin(angle) * outer),
                        strokeWidth = radius * .2f)
                }
                drawCircle(Color(0xFFFFB82E), radius * 1.12f, center)
                drawCircle(Color(0xFFFFE879), radius, center)
                drawCircle(Color(0xFFFFF8CE), radius * .34f, Offset(x - radius * .18f, y - radius * .2f))
            } else {
                drawCircle(StarGold.copy(alpha = .22f + (frame % 12) * .002f), radius * 1.9f, Offset(x, y))
                drawCircle(if (star.coin) Color(0xFFFFD34F) else StarGold, radius, Offset(x, y))
            }
            if (star.coin) drawCircle(Color(0xFFB8862C), radius * .62f, Offset(x, y),
                style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .12f))
            else if (!star.largeSun) drawCircle(Color(0xFFFFF2B3), radius * .36f, Offset(x, y))
        }
        if (field.fog) for (r in 0 until rowCount) for (c in 0..8) if (engine.isFogged(r, c)) {
            val offset = field.roofSurfaceOffset(c + .5f, cellH)
            drawRoundRect(if (c == engine.fogStartColumn) Color(0xD9B9C3CC) else Color(0xF2B9C3CC),
                Offset(c * cellW, r * cellH + offset),
                androidx.compose.ui.geometry.Size(cellW, cellH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f))
        }
        engine.explosions.forEach { blast ->
            val progress = blast.progress
            val grow = 1f - (1f - progress) * (1f - progress)
            val fade = 1f - progress * .72f
            val center = Offset(blast.x * cellW, (blast.row + .53f) * cellH +
                field.roofSurfaceOffset(blast.x, cellH))
            val radius = min(cellW, cellH) * blast.radiusCells * (.08f + .92f * grow)
            when (blast.kind) {
                DefenseEffectKind.NUT_IMPACT, DefenseEffectKind.NUT_BLAST ->
                    drawNutImpact(center, min(cellW, cellH) * blast.radiusCells, progress, blast.kind == DefenseEffectKind.NUT_BLAST)
                DefenseEffectKind.FLAME_ROW -> {
                    val y = (blast.row + .53f) * cellH
                    drawLine(Color(0xFFFF4C2F).copy(alpha = fade), Offset(0f, y),
                        Offset(size.width, y), strokeWidth = cellH * (.12f + .22f * grow))
                    drawLine(Color(0xFFFFD86F).copy(alpha = fade), Offset(0f, y),
                        Offset(size.width, y), strokeWidth = cellH * .06f)
                }
                DefenseEffectKind.FREEZE -> {
                    drawRect(Color(0xFF77DEFF).copy(alpha = .33f * fade), size = size)
                    drawCircle(Color(0x5577DEFF).copy(alpha = fade), radius, center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .07f))
                }
                DefenseEffectKind.WIND -> repeat(10) { index ->
                    val y = (index / 2f) * cellH / 2f
                    val x = ((frame % 18) / 18f) * size.width
                    drawLine(Color(0xFFDAF6FF).copy(alpha = fade), Offset(x, y),
                        Offset(x + cellW * 1.5f, y - cellH * .08f), strokeWidth = cellH * .025f)
                }
                DefenseEffectKind.MAGNET -> drawLine(Color(0xFFFFC85B).copy(alpha = fade), center,
                    Offset(blast.endX * cellW, (blast.endRow + .53f) * cellH),
                    strokeWidth = cellH * (.03f + .05f * (1f - progress)))
                DefenseEffectKind.SHIELD -> {
                    drawCircle(Color(0xFF75D9EF).copy(alpha = .25f * fade), radius, center)
                    drawCircle(Color(0xFFB9F6FF).copy(alpha = fade), radius,
                        center, style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .08f))
                }
                DefenseEffectKind.ROOF_IMPACT -> {
                    drawCircle(Color(0xB54E3432).copy(alpha = fade), radius, center)
                    drawCircle(Color(0xFFEAB176).copy(alpha = fade), radius * .58f, center)
                    drawLine(Color(0xFFFFE0A3).copy(alpha = fade),
                        Offset(center.x - radius * .8f, center.y),
                        Offset(center.x + radius * .8f, center.y), cellH * .025f)
                }
                DefenseEffectKind.MOWER -> {
                    drawLaneCleaner(field, blast.row, blast.mowerX, cellW, cellH, fade)
                }
                else -> {
                    val tint = when (blast.kind) {
                        DefenseEffectKind.CHARM -> Color(0xFFBD7EFF)
                        DefenseEffectKind.WAKE -> Color(0xFFFFD76E)
                        DefenseEffectKind.TRANSFORM -> Color(0xFF8FE8B7)
                        DefenseEffectKind.SQUASH -> Color(0xFFFFC85B)
                        DefenseEffectKind.KELP -> Color(0xFF55CBD0)
                        else -> Color(0xFFE94732)
                    }
                    drawCircle(tint.copy(alpha = .34f * fade), radius, center)
                    drawCircle(tint.copy(alpha = .9f * fade), radius * .72f, center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(cellH * .06f))
                    repeat(8) { index ->
                        val angle = index * (Math.PI / 4).toFloat() + progress * Math.PI.toFloat()
                        drawLine(tint.copy(alpha = fade),
                            Offset(center.x + cos(angle) * radius * .68f, center.y + sin(angle) * radius * .68f),
                            Offset(center.x + cos(angle) * radius * 1.08f, center.y + sin(angle) * radius * 1.08f),
                            strokeWidth = min(cellW, cellH) * .06f)
                    }
                }
            }
        }
        (engine.special?.promptRow(engine) ?: engine.garden?.promptRow(engine))?.let { row ->
            for (col in 0..8) {
                val corner = Offset(col * cellW, row * cellH + field.roofSurfaceOffset(col + .5f, cellH))
                drawRect(StarGold.copy(alpha = .16f), corner, Size(cellW, cellH))
                repeat(2) { side ->
                    val edge = if (side == 0) 2f else cellH - 2f
                    drawLine(StarGold, corner + Offset(0f, edge), corner + Offset(cellW, edge), 2.dp.toPx())
                }
            }
        }
        engine.sunChanges.forEach { change ->
            if (change.row < 0) return@forEach
            val age = ((engine.sunEffectMs - change.at).toFloat() / SUN_CHANGE_MS).coerceIn(0f, 1f)
            val opacity = min(1f, (1f - age) * 4)
            val label = "☀ " + change.signedAmount()
            val reverse = engine.garden?.reverse == true
            val deployment = reverse && change.amount < 0
            val font = min(cellW, cellH) * if (deployment) .248f else .29f
            changePaint.textSize = font
            val half = changePaint.measureText(label) * .5f + font * .4f
            val x = (change.labelColumn(reverse) * cellW).coerceIn(half, size.width - half)
            val offset = if (deployment) .78f - age * .18f else .2f - age * .42f
            val y = ((change.row + offset) * cellH).coerceAtLeast(font * .85f)
            drawRoundRect(SpaceNight.copy(alpha = opacity * .94f), Offset(x - half, y - font * .77f),
                Size(half * 2, font * 1.54f), androidx.compose.ui.geometry.CornerRadius(font * .45f))
            changePaint.color = if (change.amount > 0) android.graphics.Color.rgb(255, 204, 88) else android.graphics.Color.WHITE
            changePaint.alpha = (opacity * 255).toInt()
            drawContext.canvas.nativeCanvas.drawText(label, x, y + font * .36f, changePaint)
        }
        // The direction hint spans the first cell and part of the second.
        if (engine.garden?.sideBoard == true ||
            engine.plants.any { it.row == 0 && it.col < 2 } ||
            engine.zombies.any { it.row == 0 && it.x < 2f }) return@Canvas
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(37, 52, 83)
            textAlign = Paint.Align.CENTER
            textSize = min(cellW, cellH) * .25f
            typeface = android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD)
        }
        drawContext.canvas.nativeCanvas.drawText("← 核心方向", cellW * .6f,
            cellH * .22f + field.roofSurfaceOffset(.5f, cellH), labelPaint)
    }
}

private fun DrawScope.drawLaneCleaner(
    field: DefenseBattlefield, row: Int, column: Float, cellW: Float, cellH: Float,
    wake: Float = 0f
) {
    val water = row in field.waterRows
    val center = Offset(column * cellW, (row + .83f) * cellH + field.roofSurfaceOffset(column, cellH))
    val w = cellW * .36f
    val h = cellH * .24f
    fun at(x: Float, y: Float) = center + Offset(w * x, h * y)
    fun body(color: Long, x: Float, y: Float, width: Float, height: Float) {
        drawRoundRect(Color(color), at(x, y), androidx.compose.ui.geometry.Size(w * width, h * height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * .09f))
    }
    if (wake > 0f) {
        val trail = Color(if (water) 0xFFB4F4FF else 0xFFF4D49A).copy(alpha = .75f * wake)
        drawLine(trail, at(-.92f, .39f), at(-.25f, .34f), strokeWidth = h * .12f)
        if (water) drawLine(trail, at(-.74f, .58f), at(-.38f, .53f), strokeWidth = h * .08f)
    }
    when {
        field.roof -> {
            val rise = field.roofSurfaceOffset(column + .2f, cellH) -
                field.roofSurfaceOffset(column - .2f, cellH)
            rotate(atan2(rise, cellW * .4f) * 180f / Math.PI.toFloat(), center) {
                body(0xFF34334E, -.43f, .04f, .86f, .43f)
                body(0xFF7763A2, -.36f, -.39f, .67f, .59f)
                body(0xFFC4B2E0, -.27f, -.50f, .38f, .18f)
                body(0xFFF3C25B, .19f, -.32f, .29f, .59f)
                drawLine(Color(0xFF59446D), at(.34f, -.25f), at(.34f, .16f), strokeWidth = h * .11f)
                drawCircle(Color(0xFFB9AFD0), h * .10f, at(-.23f, .28f))
            }
        }
        water -> {
            body(0xFF164C6D, -.45f, -.23f, .90f, .69f)
            body(0xFF4DBDD0, -.48f, -.32f, .91f, .26f)
            body(0xFF7FDBE7, -.48f, .19f, .91f, .26f)
            body(0xFF287EAA, -.36f, -.48f, .48f, .53f)
            body(0xFFFFCF68, -.25f, -.43f, .27f, .24f)
            drawLine(Color(0xFFA6F1F6), at(.20f, -.07f), at(.43f, .06f), strokeWidth = h * .10f)
            drawLine(Color(0xFFA6F1F6), at(.43f, .06f), at(.20f, .17f), strokeWidth = h * .10f)
        }
        else -> drawLawnMower(center, w, h)
    }
}

private fun DrawScope.drawLawnMower(
    center: Offset, width: Float, height: Float
) {
    drawLine(Color(0xFF454C49), Offset(center.x - width * .24f, center.y - height * .17f),
        Offset(center.x - width * .43f, center.y - height * .72f), strokeWidth = width * .035f)
    drawCircle(Color(0xFF283348), height * .16f, Offset(center.x - width * .25f, center.y + height * .28f))
    drawCircle(Color(0xFF283348), height * .16f, Offset(center.x + width * .25f, center.y + height * .28f))
    drawCircle(Color(0xFF939AA1), height * .065f, Offset(center.x - width * .25f, center.y + height * .28f))
    drawCircle(Color(0xFF939AA1), height * .065f, Offset(center.x + width * .25f, center.y + height * .28f))
    drawRoundRect(Color(0xFFCB3F39), Offset(center.x - width * .38f, center.y - height * .27f),
        androidx.compose.ui.geometry.Size(width * .76f, height * .5f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(height * .09f))
    drawRoundRect(Color(0xFFFFC94F), Offset(center.x - width * .04f, center.y - height * .39f),
        androidx.compose.ui.geometry.Size(width * .21f, height * .2f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(height * .05f))
    drawCircle(Color(0xFFFFEBA5), height * .045f, Offset(center.x + width * .23f, center.y - height * .05f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlant(
    plant: DefensePlantUnit, cellW: Float, cellH: Float, frame: Int, surfaceYOffset: Float,
    showHealth: Boolean, enclosesPlant: Boolean
) {
    val jump = if (plant.type == DefensePlant.SQUASH && plant.activated)
        .22f * (plant.attackMs / 420f).coerceIn(0f, 1f) else 0f
    val center = Offset(plant.centerColumn * cellW, (plant.row + .53f - jump) * cellH + surfaceYOffset)
    val pop = if (plant.type == DefensePlant.CHERRY)
        .42f + .78f * (plant.elapsedMs / CHERRY_FUSE_MS.toFloat()).coerceIn(0f, 1f) else 1f
    val radius = min(cellW, cellH) * BATTLE_PLANT_RADIUS * pop
    val biteProgress = if (plant.type == DefensePlant.CHOMPER && plant.attackMs > 0)
        1f - plant.attackMs / CHOMPER_BITE_MS.toFloat() else 0f
    val actionProgress = if (plant.attackMs <= 0) 0f else when (plant.type.kind) {
        PlantKind.GLOOM -> (plant.attackMs.toFloat() / FUME_STEP_MS).coerceIn(0f, 1f)
        PlantKind.UMBRELLA -> (plant.attackMs / 480f).coerceIn(0f, 1f)
        else -> (plant.attackMs / 260f).coerceIn(0f, 1f)
    }
    if (plant.type == DefensePlant.GLOOM && actionProgress > 0f) {
        val reach = .27f + (1f - actionProgress) * .87f
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0 || plant.col+dc !in 0..8 || plant.row+dr < 0) continue
            val point = center + Offset(dc*cellW, dr*cellH)*reach
            if (point.y >= size.height) continue
            drawCircle(Color(0xFFDAB9FF).copy(alpha = .54f * actionProgress), radius * .58f, point)
            drawCircle(Color(0xFF813DAE).copy(alpha = .66f * actionProgress), radius * .51f, point,
                style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .081f))
        }
    }
    val ready = when (plant.type) {
        DefensePlant.MINE -> plant.armed
        DefensePlant.COB -> plant.elapsedMs >= plant.type.intervalMs
        else -> true
    }
    fun DrawScope.glyph() = drawPlantGlyph(plant.type, center, radius, biteProgress, actionProgress,
        frame, ready, mature = plant.mature, scared = plant.frightened, covered = enclosesPlant,
        stretch = plant.stretch)
    if (plant.facingLeft) scale(-1f, 1f, pivot = center) { glyph() } else glyph()
    if (plant.transformingMs > 0L) {
        val progress = (1f - plant.transformingMs / 800f).coerceIn(0f, 1f)
        val reveal = radius * (.16f + .72f * progress)
        drawArc(Color(0xFFFFE89A).copy(alpha = .9f - progress * .25f), frame * 7f, 245f,
            false, Offset(center.x - radius * 1.18f, center.y - radius * 1.18f),
            androidx.compose.ui.geometry.Size(radius * 2.36f, radius * 2.36f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .08f))
        plant.disguiseType?.let { drawPlantGlyph(it, center, reveal, actionProgress = progress, phase = frame) }
    }
    if (!plant.awake) {
        drawCircle(Color(0xAA78859A), radius * .32f, Offset(center.x + radius * .62f, center.y - radius * .72f))
        drawCircle(Color(0xFFDDE8F3), radius * .13f, Offset(center.x + radius * .62f, center.y - radius * .72f))
    }
    if (plant.hurtMs > 0L) {
        val t = plant.hurtMs / 175f
        drawCircle(Color(0xFFFFE891).copy(alpha = t), radius * (.58f - t * .36f),
            center + Offset(.65f * radius, -.28f * radius),
            style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .13f))
    }
    if (showHealth) {
        val hp = (plant.health.toFloat() / plant.type.health).coerceIn(0f, 1f)
        val hpY = center.y + radius * when (plant.stackLayer) {
            0 -> .61f
            2 -> .98f
            else -> 1.16f
        }
        val barHeight = maxOf(2f, radius * .085f)
        drawLine(Color(0xFF34415B), Offset(center.x - radius, hpY),
            Offset(center.x + radius, hpY), strokeWidth = barHeight)
        drawLine(if (plant.hurtMs > 0) Color.White else OrbitMint, Offset(center.x - radius, hpY),
            Offset(center.x - radius + radius * 2 * hp, hpY), strokeWidth = barHeight)
    }
    if (plant.type.kind == PlantKind.MINE && !plant.armed) {
        drawCircle(Color.White, radius * .18f, center)
        drawArc(Color(0xFFFFE08A), -90f, 360f * (plant.elapsedMs / MINE_ARMING_MS.toFloat()).coerceIn(0f, 1f),
            false, Offset(center.x - radius * .72f, center.y - radius * .72f),
            androidx.compose.ui.geometry.Size(radius * 1.44f, radius * 1.44f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .1f))
    }
    if (plant.type == DefensePlant.COB) {
        val load = (plant.elapsedMs / plant.type.intervalMs.toFloat()).coerceIn(0f, 1f)
        drawArc(Color(0xFFFFE08A), -90f, 360f * load, false,
            Offset(center.x - radius * .8f, center.y - radius * .8f),
            androidx.compose.ui.geometry.Size(radius * 1.6f, radius * 1.6f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .1f))
    }
    if (plant.laddered) drawLadder(center, radius)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGravestone(center: Offset, r: Float) {
    drawRoundRect(Color(0xFF3E4656), Offset(center.x - r * .72f, center.y - r * .9f),
        androidx.compose.ui.geometry.Size(r * 1.44f, r * 1.7f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * .3f))
    drawRoundRect(Color(0xFF828B94), Offset(center.x - r * .57f, center.y - r * .8f),
        androidx.compose.ui.geometry.Size(r * 1.14f, r * 1.47f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * .27f))
    drawLine(Color(0xFF58636E), Offset(center.x - r * .32f, center.y - r * .3f),
        Offset(center.x + r * .3f, center.y - r * .3f), r * .09f)
    drawLine(Color(0xFF58636E), Offset(center.x, center.y - r * .58f),
        Offset(center.x, center.y + r * .06f), r * .09f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLadder(center: Offset, r: Float) {
    drawLine(Color(0xFFC49B64), Offset(center.x + r * .52f, center.y - r * .65f),
        Offset(center.x + r * .7f, center.y + r * .7f), r * .09f)
    drawLine(Color(0xFFC49B64), Offset(center.x + r * .86f, center.y - r * .65f),
        Offset(center.x + r * 1.04f, center.y + r * .7f), r * .09f)
    repeat(4) { index ->
        val y = center.y - r * .48f + index * r * .32f
        drawLine(Color(0xFFE0BD83), Offset(center.x + r * .58f, y),
            Offset(center.x + r * .89f, y + r * .04f), r * .07f)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawZombie(
    zombie: DefenseZombieUnit, cellW: Float, cellH: Float, time: Long, field: DefenseBattlefield, mini: Boolean
) {
    val surfaceYOffset = field.roofSurfaceOffset(zombie.x, cellH)
    if (zombie.mowerCrushedMs > 0) {
        val center = Offset(zombie.x * cellW, (zombie.row + .77f) * cellH + surfaceYOffset)
        val radius = min(cellW, cellH) * .3f
        drawOval(Color(0xFF697B48), Offset(center.x - radius, center.y - radius * .3f),
            androidx.compose.ui.geometry.Size(radius * 2f, radius * .6f))
        drawOval(Color(0xFFB6C17A), Offset(center.x - radius * .8f, center.y - radius * .18f),
            androidx.compose.ui.geometry.Size(radius * 1.6f, radius * .36f))
        drawCircle(Color(0xFF4C5838), radius * .08f, Offset(center.x - radius * .3f, center.y))
        drawCircle(Color(0xFF4C5838), radius * .08f, Offset(center.x + radius * .25f, center.y))
        return
    }
    val swallowed = if (zombie.swallowedMs > 0)
        (1f - zombie.swallowedMs / CHOMPER_BITE_MS.toFloat()).coerceIn(0f, 1f) else 0f
    val pose = zombie.pose(cellW, cellH, field, mini)
    if (zombie.underground) {
        drawZombieArt(zombie.type, pose.center, pose.radius, zombie, time)
        return
    }
    val radius = pose.radius * (1f - swallowed * .82f)
    val target = Offset((zombie.swallowedByCol + .5f) * cellW,
        (zombie.row + .48f) * cellH + field.roofSurfaceOffset(zombie.swallowedByCol + .5f, cellH))
    val center = pose.center + (target - pose.center) * swallowed
    val graft = zombie.graft
    val swimming = zombie.row in field.waterRows
    val shape = zombie.bodyShape
    if (graft != null) {
        drawGraftZombie(zombie, center, radius, (time / 16).toInt(), graft.charge, graft.recoil, swimming)
    } else {
        if (!swimming && zombie.swallowedMs == 0L && zombie.emergingMs == 0L) {
            val half = radius * shape.touchWidth * (.74f - .28f * pose.lift)
            drawOval(Color(0x46203144), Offset(center.x - half, pose.ground - .115f * radius),
                Size(2f * half, .2f * radius))
        }
        if (zombie.type == ZombieKind.BUNGEE) {
            val x = center.x + (if (zombie.retreating || zombie.friendly) -.43f else .43f) * radius
            val end = Offset(x, center.y - 1.30f * radius)
            drawLine(Color(0xFF253453), Offset(x, 0f), end, .12f * radius)
            drawLine(StarGold, Offset(x, 0f), end, .051f * radius)
        }
        if (zombie.fallingMs > 0L) {
            val burst = Offset(center.x + radius * .31f,
                ((zombie.row + BALLOON_LANE_Y) * cellH + surfaceYOffset).coerceAtLeast(radius * .62f))
            drawBalloonBurst(burst, radius, 1f - pose.lift)
        }
        val grip = if (zombie.type == ZombieKind.GIANT && (zombie.throwMs > 0L || zombie.actionMs > 260L)) {
            val release = impGrip(zombie.x, zombie.row, cellW, cellH, field, mini)
            ImpGrip((release.center - pose.center) / pose.radius, release.radius / pose.radius)
        } else null
        drawZombieArt(zombie.type, center, radius, zombie, time, pose.lift,
            swimming = swimming && zombie.type in FLOAT_VARIANT_ZOMBIES, grip = grip)
    }
    zombie.capturedPlantType?.let { carried ->
        drawPlantGlyph(carried, Offset(center.x - radius * (if (zombie.retreating) -.32f else .32f),
            center.y + radius * (1.01f + .055f * sin(time * .009f))), radius * .42f, phase = (time / 16).toInt())
    }
    if (zombie.slowedMs > 0 && zombie.swallowedMs <= 0) {
        drawCircle(Color(0x554FC8EE), radius * 1.42f, center)
        drawCircle(Color(0xFFD2F7FF), radius * 1.24f, center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .09f))
        drawCircle(Color.White, radius * .13f, Offset(center.x - radius * .92f, center.y - radius * .72f))
        drawCircle(Color(0xFF8DE3FF), radius * .12f, Offset(center.x + radius * .94f, center.y + radius * .56f))
    }
    if (zombie.stunnedMs > 0 && zombie.swallowedMs <= 0) {
        drawRoundRect(Color(0xFFFFE7A1), Offset(center.x - radius * .5f, center.y - radius * .9f),
            androidx.compose.ui.geometry.Size(radius, radius * .2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * .05f))
    }
    if (zombie.swallowedMs <= 0 && !zombie.thrownImp) {
        val halfWidth = if (graft != null) radius else radius * shape.touchWidth.coerceIn(.87f, 1.47f)
        val startBar = Offset(center.x - halfWidth,
            if (graft == null) pose.ground + cellH * .052f else center.y + radius * 1.25f)
        val endBar = startBar + Offset(halfWidth * 2 * zombie.healthFraction, 0f)
        val barHeight = maxOf(2f, radius * .095f)
        drawLine(Color(0xFF34415B), startBar, startBar + Offset(2 * halfWidth, 0f), barHeight)
        drawLine(if (zombie.friendly) OrbitMint else DangerCoral, startBar, endBar, barHeight)
        if (zombie.armor > 0) {
            val width = 2 * halfWidth * zombie.armor / zombie.spawnHealth.coerceAtLeast(1)
            drawLine(StarGold, endBar - Offset(width, 0f), endBar, barHeight)
        }
    }
}

private fun DrawScope.drawBalloonBurst(center: Offset, r: Float, t: Float) {
    val fade = 1f - t
    drawCircle(Color(0xFFFFF7CA).copy(alpha = fade * fade), r * (.48f + .23f * t), center)
    for (i in 0..7) {
        val angle = i * .7854f + .23f
        val ray = Offset(cos(angle), sin(angle)) * r
        val start = center + ray * (.28f + .72f * t)
        val color = if (i % 2 == 0) Color(0xFFE34439) else Color(0xFFFFE979)
        drawLine(color.copy(alpha = fade), start, start + ray * (.42f * fade), .14f * r)
    }
}

private fun DrawScope.drawStarFlight(
    flight: StarFlight, boardOrigin: Offset, boardSize: Offset, target: Offset, field: DefenseBattlefield
) {
    val progress = ((flight.elapsedMs - flight.delayMs).toFloat() / STAR_FLIGHT_MS).coerceIn(0f, 1f)
    if (flight.elapsedMs < flight.delayMs) return
    val cellH = boardSize.y / field.rowCount
    val start = Offset(boardOrigin.x + (flight.col + .5f) * boardSize.x / 9f,
        boardOrigin.y + (flight.row + .15f + flight.dropProgress.coerceIn(0f, 1f) * .35f) * cellH +
            field.roofSurfaceOffset(flight.col + .5f, cellH))
    val control = Offset((start.x + target.x) / 2f, min(start.y, target.y) - size.height * .04f)
    fun pointAt(t: Float): Offset {
        val inverse = 1f - t
        return Offset(start.x * inverse * inverse + 2f * control.x * inverse * t + target.x * t * t,
            start.y * inverse * inverse + 2f * control.y * inverse * t + target.y * t * t)
    }
    val point = pointAt(progress)
    val radius = min(size.width, size.height) * (if (flight.largeSun) .025f else .018f) * (1f - .33f * progress)
    val color = if (flight.largeSun) Color(0xFFFFD24A) else StarGold
    val tail = pointAt((progress - .12f).coerceAtLeast(0f))
    val inverse = 1f - progress
    drawLine(color.copy(alpha = .55f * inverse), tail, point, radius * .55f)
    drawCircle(color.copy(alpha = .24f * inverse), radius * if (flight.largeSun) 3f else 2.2f, point)
    drawCircle(color, radius, point)
    drawCircle(Color.White, radius * .36f, Offset(point.x - radius * .18f, point.y - radius * .18f))
}

@Composable
private fun BoxScope.DefenseQuestionPanel(
    problem: MathProblem, reward: Int, difficulty: DefenseDifficulty, answerMode: AnswerMode,
    largeSun: Boolean, challengeHint: String?, cardName: String?, fixedDeck: Boolean,
    mistakes: Int, missed: Int?, draft: String, planning: Boolean, onKey: (String) -> Unit,
    onAnswer: (Double?) -> Unit, onAbandon: () -> Unit
) {
    val numeric = answerMode == AnswerMode.NUMERIC_INPUT
    val heading = when {
        largeSun -> "大阳光 · 答对得 $reward 阳光"
        cardName == null -> "答对领取 $reward 阳光"
        fixedDeck -> "答对选中 · $cardName"
        else -> "答对解锁 · $cardName"
    }
    val live = !planning && difficulty.keepsRunningWhileAnswering
    val phase = when {
        planning -> "布阵中"
        live -> "战斗继续"
        else -> "战局已暂停"
    }
    val warning = when {
        difficulty != DefenseDifficulty.NIGHTMARE -> if (live) "$phase，尽快作答" else phase
        fixedDeck -> "$phase，答错原位换题"
        cardName != null -> "$phase，答错销毁这张卡"
        else -> "$phase，答错扣 25 阳光"
    }
    // Measure what the board actually has left after the HUD, insets and plant/supply rail.
    // Stay in the board so live battles and the pause button remain visible.
    BoxWithConstraints(Modifier.align(Alignment.Center).fillMaxWidth()) {
        val roomy = maxWidth >= 780.dp && maxHeight >= 480.dp
        val compact = maxHeight < 345.dp || maxWidth < 530.dp
        val gap = if (roomy) 12.dp else if (compact) 5.dp else 8.dp
        val inset = if (roomy) 18.dp else if (compact) 7.dp else 12.dp
        val shape = RoundedCornerShape(22.dp)
        val revealLane = live && maxWidth >= 460.dp
        val narrowKeypad = numeric && maxWidth < 480.dp
        val panel = Modifier.align(if (revealLane) Alignment.CenterStart else Alignment.Center)
            .widthIn(max = if (roomy) 820.dp else 660.dp)
            .fillMaxWidth(when {
                revealLane -> .88f
                maxWidth < 530.dp -> .98f
                else -> .93f
            })
            .clip(shape).background(Color(0xFFF8F2E2)).border(3.dp, StarGold, shape)
        val prompt: @Composable () -> Unit = {
            OrbitFit(heading, color = SpaceInk, max = if (roomy) 20 else 15, weight = FontWeight.Black)
            if (mistakes > 0) OrbitFit("再算一次，卡片已保留", color = Color(0xFF993A24),
                max = if (roomy) 16 else 13)
            if (largeSun) OrbitFit(challengeHint.orEmpty(), color = Color(0xFF895300),
                max = if (roomy) 17 else 13, min = 10)
            val size = remember(roomy, compact) {
                TextAutoSize.StepBased(minFontSize = 11.sp,
                    maxFontSize = if (roomy) 32.sp else if (compact) 22.sp else 26.sp, stepSize = .5.sp)
            }
            BasicText(problem.expression, Modifier.fillMaxWidth().padding(vertical = gap)
                .heightIn(max = if (roomy) 152.dp else if (compact) 67.dp else 100.dp),
                style = TextStyle(color = SpaceInk, fontWeight = FontWeight.Black, textAlign = TextAlign.Center),
                autoSize = size, maxLines = 4)
            OrbitFit(warning, color = if (live || difficulty == DefenseDifficulty.NIGHTMARE)
                Color(0xFF993A24) else Color(0xFF50617E), max = if (roomy) 16 else 12, min = 10)
        }
        val actions: @Composable () -> Unit = {
            if (numeric) {
                val scroll = rememberScrollState()
                LaunchedEffect(draft, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
                val field = RoundedCornerShape(12.dp)
                Box(Modifier.fillMaxWidth().heightIn(min = if (roomy) 52.dp else 36.dp)
                    .clip(field).background(Color.White).border(1.dp, Color(0xFFD8C9A7), field)
                    .padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(draft.ifEmpty { "输入答案" }, color = if (draft.isEmpty()) Color(0xFF52627C) else SpaceInk,
                        fontWeight = FontWeight.Bold, fontSize = if (roomy) 24.sp else 20.sp,
                        maxLines = 1, modifier = Modifier.horizontalScroll(scroll))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                val height = if (roomy) 62.dp else 48.dp
                val cancel = if (numeric) Modifier.weight(1f) else Modifier.widthIn(max = 180.dp).fillMaxWidth()
                val label = when {
                    cardName != null -> if (numeric) "稍后" else "稍后再答"
                    numeric -> "放弃"
                    else -> "放弃这份阳光"
                }
                DefenseAnswerKey(label, Color(0xFFE5EAF1), Color(0xFF9AA8BC),
                    cancel.heightIn(min = height), onClick = onAbandon)
                if (numeric) {
                    DefenseAnswerKey("清空", Color(0xFFFFE8DF), Color(0xFFE9B29B),
                        Modifier.weight(1f).heightIn(min = height), enabled = draft.isNotEmpty()) { onKey("清空") }
                    DefenseAnswerKey("提交答案", StarGold, Color(0xFFE6AD3B),
                        Modifier.weight(1.5f).heightIn(min = height),
                        enabled = AnswerExpression.evaluate(draft) != null) { onAnswer(null) }
                }
            }
        }
        val answers: @Composable () -> Unit = {
            if (numeric) {
                OrbitKeypad(draft, compact, roomy, onKey, showActions = false) { onAnswer(null) }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    problem.choices.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { value ->
                                val key = RoundedCornerShape(14.dp)
                                val wrong = missed == value
                                Box(Modifier.weight(1f).clip(key)
                                    .background(if (wrong) Color(0xFFFFE1DA) else Color.White)
                                    .border(1.5.dp, if (wrong) Color(0xFFAE4329) else Color(0xFFD8C9A7), key)
                                    .clickable(enabled = !wrong, role = Role.Button) { onAnswer(value.toDouble()) }
                                    .heightIn(min = if (roomy) 92.dp else if (compact) 60.dp else 70.dp).padding(4.dp),
                                    contentAlignment = Alignment.Center) {
                                    OrbitFit(if (wrong) "× $value" else value.toString(),
                                        color = if (wrong) Color(0xFF993A24) else SpaceInk,
                                        max = if (roomy) 30 else 23, min = 10)
                                }
                            }
                        }
                    }
                }
            }
        }
        OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) {
            if (maxWidth < 390.dp) {
                Column(panel.orbitScroll(rememberScrollState(), light = true, innerPadding = true).padding(inset),
                    verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
                    prompt()
                    actions()
                    answers()
                }
            } else {
                Row(panel.padding(inset), horizontalArrangement = Arrangement.spacedBy(gap + 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(gap)) {
                        Column(Modifier.weight(1f, fill = false).orbitScroll(rememberScrollState(), light = true),
                            horizontalAlignment = Alignment.CenterHorizontally) { prompt() }
                        actions()
                    }
                    val keypad = if (narrowKeypad) Modifier.width(204.dp)
                        else Modifier.weight(1.06f)
                    Box(keypad.orbitScroll(rememberScrollState(), light = true)) { answers() }
                }
            }
        }
    }
}

internal val GardenKeyRows = listOf(
    listOf("7", "8", "9", "÷"),
    listOf("4", "5", "6", "×"),
    listOf("1", "2", "3", "−"),
    listOf("⌫", "0", ".", "+")
)

@Composable
internal fun DefenseAnswerKey(
    label: String, fill: Color, stroke: Color, modifier: Modifier,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.clip(shape).background(fill.copy(alpha = if (enabled) 1f else .48f))
        .border(1.dp, stroke, shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(label, color = SpaceInk, fontSize = if (label.length > 1) 13.sp else 18.sp,
            fontWeight = FontWeight.Black, maxLines = 1)
    }
}
