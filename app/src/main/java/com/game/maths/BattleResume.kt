package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

internal fun battleTitle(slot: String): String {
    val garden = GardenLevels.get(slot)
    val campaign = slot.removePrefix("CAMPAIGN_").toIntOrNull()?.let(DefenseCampaign::level)
    return when {
        garden?.mode == GardenMode.SURVIVAL -> "${garden.title} · ${garden.route}"
        garden != null -> garden.title
        campaign != null -> "${campaign.label} · ${campaign.title}"
        else -> "自由战斗"
    }
}

internal data class PendingBattle(val slot: String, val saved: BattleCheckpoint?)

@Composable
internal fun ResumeDialog(
    pending: PendingBattle, audio: AudioDirector, onResume: (BattleCheckpoint) -> Unit,
    onRestart: () -> Unit, onDismiss: () -> Unit
) {
    val saved = pending.saved
    val title = battleTitle(pending.slot)
    val notice = "只有正式开局才会覆盖上次进度。"
    if (saved == null) {
        BattleDialog(title, "暂时无法读取这份进度。可以返回重试，或重新开始。\n$notice",
            "返回", "重新开始", onDismiss, onRestart, onDismiss, audio)
        return
    }
    val game = saved.game
    val run = game.garden
    val phase = when {
        run?.resting == true -> "已完成 ${run.completed} ${run.unitLabel} · 整备中"
        run != null && (run.multiFlag || run.level.endless) -> "第 ${run.nextFlag} ${run.unitLabel}"
        else -> game.battlefield.title
    }
    val balance = game.gardenBalance ?: game.sun.takeIf { game.special == null }
    BattleDialog(
        title, notice, if (run?.resting == true) "继续整备" else "继续游戏", "重新开始",
        onConfirm = { onResume(saved) }, onOther = onRestart, onDismiss = onDismiss, audio = audio,
        phase = listOfNotNull(phase, saved.difficulty.title, "有题待答".takeIf { game.question != null })
            .joinToString(" · ")
    ) {
        FlowRow(Modifier.fillMaxWidth().background(SpaceInk, RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (balance != null) Text("阳光 $balance", color = StarGold, fontSize = 14.sp,
                lineHeight = 20.sp, fontWeight = FontWeight.Black)
            Text("答对 ${game.answeredCorrectly} 题", color = Color.White, fontSize = 14.sp,
                lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Text("已玩 ${game.elapsedMs / 60_000} 分 ${game.elapsedMs / 1000 % 60} 秒",
                color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

// An action or transition resets the 3-second timer. Capturing on pause also covers
// the question panel and the guide, where the combat frame loop can be suspended.
@Composable
internal fun BattleAutosave(
    game: DefenseEngine, deck: List<DefensePlant>, action: Int, paused: Boolean,
    onBackground: () -> Unit, save: () -> Unit
) {
    val owner = LocalLifecycleOwner.current
    val latestSave = rememberUpdatedState(save)
    val latestPause = rememberUpdatedState(onBackground)
    DisposableEffect(owner, game) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !game.finished) {
                latestPause.value()
                latestSave.value()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val run = game.garden
    LaunchedEffect(game, deck, action, paused, run?.completed, run?.resting) {
        while (!game.finished) {
            latestSave.value()
            if (paused || run?.resting == true) break
            delay(3_000)
        }
    }
}
