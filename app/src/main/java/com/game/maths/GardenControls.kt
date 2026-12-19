package com.game.maths

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal val SpaceInk = Color(0xFF253453)
internal val StarGold = Color(0xFFFFC65A)
private val GardenCream = Color(0xFFF7F0D9)
private val GardenBlue = Color(0xFF34486B)
private val GardenMuted = Color(0xFF52627C)

// Only opted-in game surfaces use lighter labels. Keep the full touch area.
internal val LocalCompactGameLabels = staticCompositionLocalOf { false }

@Composable
internal fun GardenButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(15.dp),
        border = if (!enabled) null else BorderStroke(1.5.dp, if (primary) Color(0xFFBB7E27) else SpaceInk),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) StarGold else GardenBlue,
            contentColor = if (primary) SpaceInk else Color.White,
            disabledContainerColor = GardenMuted, disabledContentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 7.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val compact = LocalCompactGameLabels.current
            Text(label, color = if (enabled && subtitle != null && !primary) StarGold else Color.Unspecified,
                textAlign = TextAlign.Center, fontSize = if (compact && !primary) 14.sp else 15.sp,
                lineHeight = 20.sp, fontWeight = if (compact) FontWeight.Bold else FontWeight.Black)
            if (subtitle != null) {
                Text(subtitle, textAlign = TextAlign.Center, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

internal fun Modifier.gardenSurface(): Modifier {
    val shape = RoundedCornerShape(23.dp)
    return clip(shape).background(GardenCream).border(3.dp, StarGold, shape)
}

@Composable
internal fun GardenPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.gardenSurface()
        .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

/** Keep dialog focus and Back handling separate from the board's pause and result overlays. */
@Composable
internal fun BattleDialog(
    title: String, message: String,
    confirm: String, other: String,
    onConfirm: () -> Unit, onOther: () -> Unit, onDismiss: () -> Unit,
    audio: AudioDirector,
    phase: String? = null,
    details: (@Composable () -> Unit)? = null
) {
    val height = LocalConfiguration.current.screenHeightDp.dp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GardenPanel(Modifier.widthIn(max = 460.dp).fillMaxWidth(.94f)
            .heightIn(max = (height - 32.dp).coerceAtLeast(120.dp))) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PlantPortrait(if (phase == null) DefensePlant.WALL else DefensePlant.SUN,
                    Modifier.size(54.dp).clearAndSetSemantics { })
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = SpaceInk, fontSize = 22.sp, lineHeight = 28.sp,
                        fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
                    if (phase != null) Text(phase, color = GardenBlue, fontSize = 14.sp,
                        lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (details != null) {
                    IconButton(onClick = { audio.tap(); onDismiss() },
                        modifier = Modifier.semantics { contentDescription = "关闭" }) {
                        Box(Modifier.size(32.dp).background(GardenBlue, CircleShape), contentAlignment = Alignment.Center) {
                            Text("×", color = Color.White, fontSize = 22.sp, lineHeight = 25.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
                        }
                    }
                }
            }
            if (details != null) {
                Spacer(Modifier.height(10.dp))
                details()
            }
            Text(message, Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                color = GardenBlue, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                GardenButton(other, Modifier.weight(1f), primary = false) { audio.tap(); onOther() }
                GardenButton(confirm, Modifier.weight(1.18f)) { audio.tap(); onConfirm() }
            }
        }
    }
}
