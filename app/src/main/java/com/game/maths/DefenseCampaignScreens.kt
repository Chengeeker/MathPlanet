package com.game.maths

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CampaignInk = SpaceInk
private val CampaignGold = StarGold
private val CampaignCream = Color(0xFFFFF4D8)

@Composable
internal fun DefenseModeMenu(
    audio: AudioDirector,
    recent: String?,
    onResume: (String) -> Unit,
    onAdventure: () -> Unit,
    onGarden: (GardenMode) -> Unit,
    onFreeBattle: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        GardenSky()
        BoxWithConstraints(Modifier.fillMaxSize().gameSafeArea()) {
            val short = maxHeight < 420.dp || maxWidth < 720.dp
            val roomy = orbitRoomy(maxWidth.value.toInt(), maxHeight.value.toInt())
            val modeGap = if (roomy) 14.dp else 4.dp
            OrbitBoardText(maxWidth.value.toInt(), maxHeight.value.toInt()) {
                Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (short) 12.dp else 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = if (roomy) Alignment.CenterHorizontally else Alignment.Start) {
                        if (roomy) {
                            val frame = RoundedCornerShape(24.dp)
                            AdventureScene(null, Modifier.widthIn(max = 310.dp).fillMaxWidth(.76f)
                                .aspectRatio(1.5f).clip(frame).border(3.dp, CampaignCream, frame))
                            Spacer(Modifier.height(16.dp))
                        }
                        Text("花园保卫战", color = CampaignInk, fontSize = if (short) 25.sp else 34.sp,
                            fontWeight = FontWeight.Black)
                        Text(if (roomy) "答题收阳光，种植物守住家门" else "选择任务模式", color = CampaignInk, fontSize = if (short) 16.sp else 19.sp,
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                        Spacer(Modifier.height(15.dp))
                        Text("50 关冒险 · 51 项独立挑战",
                            color = CampaignInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (recent != null) {
                            Spacer(Modifier.height(10.dp))
                            GardenButton("继续上次游戏", primary = false, subtitle = battleTitle(recent)) {
                                audio.tap()
                                onResume(recent)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GardenButton("调整题目", primary = false) { audio.tap(); onSettings() }
                            GardenButton("返回大厅", primary = false) { audio.tap(); onBack() }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        ModeStoneButton(roomy, "冒险模式", "50 个逐步解锁的关卡", CampaignGold, onAdventure)
                        Spacer(Modifier.height(modeGap))
                        ModeStoneButton(roomy, "迷你游戏", "20 个短局挑战", Color(0xFFF3D49B)) { audio.tap(); onGarden(GardenMode.MINI) }
                        Spacer(Modifier.height(modeGap))
                        ModeStoneButton(roomy, "益智模式", "砸罐子、我是僵尸 · 各 10 关", Color(0xFFE8D2A8)) { audio.tap(); onGarden(GardenMode.PUZZLE) }
                        Spacer(Modifier.height(modeGap))
                        ModeStoneButton(roomy, "生存模式", "五片战场 · 11 关", Color(0xFFE9C990)) { audio.tap(); onGarden(GardenMode.SURVIVAL) }
                        Spacer(Modifier.height(modeGap))
                        GardenButton("自由战斗", Modifier.fillMaxWidth(.92f).heightIn(min = if (roomy) 64.dp else 48.dp), primary = false) {
                            audio.tap()
                            onFreeBattle()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GardenSky() {
    Canvas(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF66C5E7), Color(0xFFB8E6D0), Color(0xFF446848))))) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        for (i in 0..34) {
            val x = (i * 173f + 43f) % size.width
            val y = (i * 97f + 31f) % (size.height * .72f)
            drawCircle(Color.White.copy(alpha = if (i % 3 == 0) .52f else .24f),
                if (i % 4 == 0) 2.2f else 1.4f, Offset(x, y))
        }
        drawCircle(Color(0xFFFFD475), size.minDimension * .09f,
            Offset(size.width * .16f, size.height * .26f))
        drawCircle(Color(0xFF78AE83), size.width * .47f,
            Offset(size.width * .49f, size.height * 1.14f))
        drawCircle(Color(0xFF4E805F), size.width * .35f,
            Offset(size.width * .84f, size.height * 1.13f))
    }
}

@Composable
private fun ModeStoneButton(roomy: Boolean, title: String, subtitle: String, tint: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(.92f).heightIn(min = if (roomy) 82.dp else 48.dp).clip(RoundedCornerShape(15.dp))
        .background(Brush.verticalGradient(listOf(tint, tint.copy(red = (tint.red * .82f).coerceAtLeast(0f))))
        ).border(2.dp, Color(0xFF755F46), RoundedCornerShape(15.dp))
        .clickable(onClick = onClick).padding(horizontal = if (roomy) 20.dp else 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = CampaignInk, fontWeight = FontWeight.Black, fontSize = if (roomy) 21.sp else 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = CampaignInk.copy(alpha = .9f), fontSize = if (roomy) 15.sp else 12.sp,
                lineHeight = if (roomy) 21.sp else 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = CampaignInk, fontSize = 28.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
internal fun DefenseCampaignMap(
    audio: AudioDirector,
    saves: List<String>,
    onBack: () -> Unit,
    onStartLevel: (DefenseCampaignLevel) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val unlocked = remember { mutableIntStateOf(DefenseCampaignProgress.unlockedThrough(context)) }
    val recent = saves.firstOrNull { it.startsWith("CAMPAIGN_") }?.substringAfter('_')?.toIntOrNull()
        ?: unlocked.intValue
    var chapter by remember(saves) { mutableIntStateOf(((recent - 1) / 10).coerceIn(0, 4)) }
    var previewId by remember(saves) { mutableIntStateOf(recent) }
    val levels = DefenseCampaign.levels.filter { it.chapter == chapter + 1 }
    val preview = DefenseCampaign.level(previewId)?.takeIf { it.chapter == chapter + 1 }
        ?: levels.first()
    Box(Modifier.fillMaxSize().background(Color(0xFF17223F)).gameSafeArea().padding(horizontal = 10.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("花园保卫战 · 冒险模式", color = CampaignGold, fontSize = 20.sp,
                        fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("已解锁 ${unlocked.intValue.coerceAtMost(50)} / 50 关 · 每章两场特别挑战",
                        color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
                Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF425477)).clickable { audio.tap(); onBack() }
                    .padding(horizontal = 14.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text("‹ 返回", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                DefenseCampaign.themes.forEachIndexed { index, theme ->
                    val selected = index == chapter
                    val firstId = index * 10 + 1
                    val open = firstId <= unlocked.intValue
                    Column(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (selected) CampaignGold else Color(0xFF2B3D5D))
                        .clickable { audio.tap(); chapter = index; previewId = firstId.coerceAtMost(unlocked.intValue) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("${if (open) "✦" else "🔒"} ${theme.title}",
                            color = if (selected) CampaignInk else Color.White,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (open) "第 ${firstId}–${firstId + 9} 关" else "待解锁",
                            color = if (selected) CampaignInk else Color(0xFFD5E1EF), fontSize = 8.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Text("${chapter + 1} 区 · ${DefenseCampaign.themes[chapter].title}  |  路线、关卡与敌种逐步增加",
                color = Color(0xFFD4E0EE), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LazyVerticalGrid(columns = GridCells.Fixed(5), modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(levels) { level ->
                    val open = level.id <= unlocked.intValue
                    val selected = level.id == preview.id
                    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (!open) Color(0xFF25334B) else if (selected) CampaignGold else Color(0xFFEAF0DF))
                        .border(if (selected) 2.dp else 1.dp,
                            if (selected) Color.White else Color(0xFF8B9B9E), RoundedCornerShape(12.dp))
                        .clickable(enabled = open) { audio.tap(); previewId = level.id }
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(if (!open) "🔒" else if (campaignSlot(level.id) in saves) "${level.label} · 继续" else level.label,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (!open) Color(0xFF9EACC0) else CampaignInk,
                            fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text(if (open) level.title else "未解锁", color = if (!open) Color(0xFF9EACC0) else CampaignInk,
                            fontSize = 9.sp, maxLines = 1, textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF283A59)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${preview.label} · ${preview.title}   ${"★".repeat(preview.difficulty)}",
                        color = CampaignGold, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(preview.objective, color = Color.White, fontSize = 10.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (preview.battlefield.hasPool) Text("6×9 棋盘：中间两行为水路，其余为草地。",
                        color = Color(0xFFB9DDF0), fontSize = 9.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                GardenButton(when {
                    preview.id > unlocked.intValue -> "尚未解锁"
                    campaignSlot(preview.id) in saves -> "继续游戏"
                    else -> "开始关卡"
                }, enabled = preview.id <= unlocked.intValue) {
                    audio.tap()
                    onStartLevel(preview)
                }
            }
        }
    }
}
