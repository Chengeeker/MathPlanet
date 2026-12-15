package com.game.maths

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    pending: PendingBattle, onResume: (BattleCheckpoint) -> Unit,
    onRestart: () -> Unit, onDismiss: () -> Unit
) {
    val saved = pending.saved
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(battleTitle(pending.slot)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (saved == null) {
                    Text("暂时无法读取这份进度。可以返回重试，或重新开始。")
                } else {
                    val game = saved.game
                    val run = game.garden
                    val phase = when {
                        run?.resting == true -> "已完成 ${run.completed} ${run.unitLabel} · 整备中"
                        run != null && (run.multiFlag || run.level.endless) -> "第 ${run.nextFlag} ${run.unitLabel}"
                        else -> game.battlefield.title
                    }
                    Text("$phase · ${saved.difficulty.title} · 已玩 ${game.elapsedMs / 60_000} 分 ${game.elapsedMs / 1000 % 60} 秒")
                    val balance = game.gardenBalance ?: game.sun.takeIf { game.special == null }
                    Text(listOfNotNull(balance?.let { "阳光 $it" }, "答对 ${game.answeredCorrectly} 题",
                        if (game.question != null) "有题待答" else null).joinToString(" · "))
                }
                Text("重新开始后，只有正式开局才会覆盖这份进度。")
            }
        },
        confirmButton = {
            if (saved != null) Button(onClick = { onResume(saved) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (saved.game.garden?.resting == true) "继续整备" else "继续游戏")
            } else Button(onClick = onDismiss) { Text("返回") }
        },
        dismissButton = {
            TextButton(onClick = onRestart, modifier = Modifier.heightIn(min = 48.dp)) { Text("重新开始") }
        }
    )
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
