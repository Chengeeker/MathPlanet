package com.game.maths

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared controls stay in the same place. Their material belongs to the current board. */
internal class GameLook(
    val kind: OrbitKind, val base: Color, val panel: Color, val accent: Color,
    val detail: Color, val paper: Color, val edge: Color, val cut: Shape
) {
    val quiet = lerp(base, Color.White, .80f)
    val shadow = lerp(base, Color.Black, .24f)
    val tab = lerp(panel, base, .30f)
}

private val chess = GameLook(OrbitKind.CHESS, Color(0xFF583525), Color(0xFF805033), Color(0xFFFFCF78),
    Color(0xFFFFE3B7), Color(0xFFFFF0D4), Color(0xFFBD7937), RoundedCornerShape(9.dp))
private val pets = GameLook(OrbitKind.PET, Color(0xFF194C50), Color(0xFF21615D), Color(0xFFFFD386),
    Color(0xFFAAFFE1), Color(0xFFFFF9EB), Color(0xFFD95054), RoundedCornerShape(22.dp))
private val island = GameLook(OrbitKind.TRIBE, Color(0xFF0D5068), Color(0xFF14657C), Color(0xFFFFDA90),
    Color(0xFFAEF9FF), Color(0xFFFEF1CF), Color(0xFFAA6B38), RoundedCornerShape(11.dp))
private val siege = GameLook(OrbitKind.SIEGE, Color(0xFF262F53), Color(0xFF3A5182), Color(0xFFFFD66A),
    Color(0xFFE6C6FF), Color(0xFFF3F4FF), Color(0xFF607DC6), CutCornerShape(8.dp))
private val shops = GameLook(OrbitKind.ESTATE, Color(0xFF6D293A), Color(0xFF893C4F), Color(0xFFFFDA87),
    Color(0xFFFFE6C3), Color(0xFFFFF7E3), Color(0xFFB65351), RoundedCornerShape(8.dp))
private val lantern = GameLook(OrbitKind.BEACON, Color(0xFF302551), Color(0xFF4C4079), Color(0xFFFFCC69),
    Color(0xFFB2F5FF), Color(0xFFFFF5DD), Color(0xFFB97531), CutCornerShape(11.dp))

internal val OrbitKind.look: GameLook get() = when (this) {
    OrbitKind.CHESS -> chess
    OrbitKind.PET -> pets
    OrbitKind.TRIBE -> island
    OrbitKind.SIEGE -> siege
    OrbitKind.ESTATE -> shops
    OrbitKind.BEACON -> lantern
}

private val LocalBoardLook = staticCompositionLocalOf<GameLook?> { null }
internal val boardLook: GameLook @Composable get() = checkNotNull(LocalBoardLook.current)

@Composable
internal fun BoardBackdrop(kind: OrbitKind, content: @Composable BoxScope.() -> Unit) {
    val look = kind.look
    CompositionLocalProvider(LocalBoardLook provides look) {
        // Painted before the camera cut-out padding so the rail continues to both edges.
        Box(Modifier.fillMaxSize().background(look.base), content = content)
    }
}

@Composable
internal fun Modifier.boardPaper(): Modifier {
    val look = LocalBoardLook.current ?: return gardenSurface()
    return clip(look.cut).background(look.paper).border(3.dp, look.edge, look.cut)
}

@Composable
internal fun BoardButton(
    label: String, modifier: Modifier = Modifier, primary: Boolean = true,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val look = boardLook
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val compact = LocalCompactGameLabels.current
    val fill = when {
        !enabled -> lerp(look.base, Color.White, .17f)
        primary -> look.accent
        else -> look.panel
    }
    val text = when {
        !enabled -> look.quiet
        primary -> SpaceInk
        else -> Color.White
    }
    val edge = when {
        !enabled -> look.base
        primary -> lerp(look.edge, look.base, .39f)
        else -> lerp(look.panel, Color.White, .35f)
    }
    val face = if (pressed) lerp(fill, look.shadow, .13f) else fill
    Box(modifier.heightIn(min = 48.dp).clip(look.cut)
        .background(Brush.verticalGradient(listOf(lerp(face, Color.White, .09f), face)))
        .border(1.5.dp, edge, look.cut)
        .clickable(interactionSource = source, indication = null, enabled = enabled,
            role = Role.Button, onClick = onClick)
        .padding(horizontal = if (compact) 12.dp else 15.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = text, fontSize = if (compact && !primary) 14.sp else 15.sp,
            lineHeight = 20.sp, textAlign = TextAlign.Center,
            fontWeight = if (compact) FontWeight.Bold else FontWeight.Black)
    }
}

/** A small printed pattern, kept at the margin and behind the level label. */
internal fun Modifier.stageTile(look: GameLook, chosen: Boolean, open: Boolean): Modifier {
    val tint = when {
        chosen -> look.accent
        open -> look.panel
        else -> look.tab
    }
    val line = if (chosen) look.paper else if (open) look.detail.copy(.35f) else look.detail.copy(.13f)
    return clip(look.cut).background(tint).border(if (chosen) 2.dp else 1.dp, line, look.cut).drawBehind {
        val mark = if (chosen) look.base.copy(.10f) else Color.White.copy(if (open) .09f else .045f)
        val d = minOf(size.width * .27f, size.height * .51f, 52.dp.toPx())
        val cx = size.width - d * .54f
        val cy = size.height - d * .54f
        fun at(x: Float, y: Float) = Offset(cx + d * x, cy + d * y)
        when (look.kind) {
            OrbitKind.CHESS -> for (row in 0..2) for (col in 0..2) if ((row + col) % 2 == 0) {
                drawRect(mark, at(col * .34f - .48f, row * .34f - .48f), Size(.31f * d, .31f * d))
            }
            OrbitKind.PET -> {
                drawCircle(mark, .22f * d, at(0f, .1f))
                for (i in -1..1) drawCircle(mark, .094f * d, at(i * .245f, if (i == 0) -.28f else -.14f))
            }
            OrbitKind.TRIBE -> {
                drawCircle(mark, .39f * d, at(0f, 0f), style = Stroke(.047f * d))
                drawLine(mark, at(-.18f, .32f), at(.18f, -.32f), .09f * d, StrokeCap.Round)
                drawLine(mark, at(-.32f, -.18f), at(.32f, .18f), .065f * d, StrokeCap.Round)
            }
            OrbitKind.SIEGE -> {
                for (i in -1..1) drawRect(mark, at(i * .26f - .095f, -.27f), Size(.19f * d, .21f * d))
                drawRect(mark, at(-.355f, -.06f), Size(.71f * d, .44f * d))
            }
            OrbitKind.ESTATE -> {
                drawCircle(mark, .38f * d, at(0f, 0f), style = Stroke(.075f * d))
                drawRect(mark, at(-.105f, -.105f), Size(.21f * d, .21f * d))
            }
            OrbitKind.BEACON -> {
                drawCircle(mark, .20f * d, at(0f, 0f))
                drawCircle(mark, .35f * d, at(0f, 0f), style = Stroke(.05f * d))
                drawLine(mark, at(-.12f, .13f), at(-.37f, -.4f), .15f * d, StrokeCap.Round)
            }
        }
    }
}
