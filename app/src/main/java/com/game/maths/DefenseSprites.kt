package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

private val PlantLeafShape = Path().apply {
    moveTo(0f, 0f)
    cubicTo(.24f, .56f, .72f, .45f, 1f, 0f)
    cubicTo(.72f, -.45f, .24f, -.56f, 0f, 0f)
    close()
}

@Composable
internal fun PlantPortrait(type: DefensePlant, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = type.title }) {
        drawPlantGlyph(type, Offset(size.width / 2, size.height / 2), min(size.width, size.height) * .42f)
    }
}

@Composable
internal fun ZombiePortrait(type: ZombieKind, modifier: Modifier = Modifier, animate: Boolean = false) {
    val clock = remember(type) { mutableLongStateOf(0L) }
    if (animate) LaunchedEffect(type) {
        val start = withFrameMillis { it }
        while (true) {
            clock.longValue = withFrameMillis { it } - start
            kotlinx.coroutines.delay(30L)
        }
    }
    Canvas(modifier.semantics { contentDescription = type.title }) {
        val time = clock.longValue
        val shape = type.shape
        val hop = if (type == ZombieKind.POGO) pogoLift(time) else 0f
        val space = if (type == ZombieKind.POGO && animate) .4f else 0f
        val r = .94f * min(size.width / (2f * shape.width), size.height / (shape.top + shape.bottom + space))
        val y = center.y + r * ((shape.top - shape.bottom + space) * .5f - hop * space)
        drawZombieArt(type, Offset(center.x, y), r, time = time, lift = hop)
    }
}

private fun DrawScope.drawPlantEyes(center: Offset, r: Float, color: Color = Color(0xFF263149)) {
    drawOval(Color(0xFF5D4938), Offset(center.x - r * .47f, center.y - r * .32f), Size(r * .4f, r * .48f))
    drawOval(Color(0xFF5D4938), Offset(center.x + r * .07f, center.y - r * .32f), Size(r * .4f, r * .48f))
    drawOval(Color.White, Offset(center.x - r * .44f, center.y - r * .35f), Size(r * .34f, r * .42f))
    drawOval(Color.White, Offset(center.x + r * .1f, center.y - r * .35f), Size(r * .34f, r * .42f))
    drawCircle(color, r * .09f, Offset(center.x - r * .18f, center.y - r * .13f))
    drawCircle(color, r * .09f, Offset(center.x + r * .35f, center.y - r * .13f))
    drawCircle(Color.White, r * .035f, Offset(center.x - r * .2f, center.y - r * .17f))
    drawCircle(Color.White, r * .035f, Offset(center.x + r * .33f, center.y - r * .17f))
}

private fun DrawScope.drawPlantLeaf(base: Offset, tip: Offset, width: Float, color: Color) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val angle = atan2(dy, dx) * 180f / Math.PI.toFloat()
    withTransform({
        translate(base.x, base.y)
        rotate(angle, Offset.Zero)
        scale(length, width, Offset.Zero)
    }) {
        drawPath(PlantLeafShape, Color(0xFF24694B))
    }
    withTransform({
        translate(base.x, base.y)
        rotate(angle, Offset.Zero)
        scale(length * .96f, width * .78f, Offset.Zero)
    }) {
        drawPath(PlantLeafShape, color)
    }
    drawLine(Color(0xFF9BD48B), base, tip, width * .055f)
}

private fun DrawScope.drawPlantStem(center: Offset, r: Float, leaf: Color = Color(0xFF3D9A70)) {
    drawLine(Color(0xFF24694B), Offset(center.x, center.y + r * .16f), Offset(center.x, center.y + r * .92f), r * .24f)
    drawLine(leaf, Offset(center.x, center.y + r * .16f), Offset(center.x, center.y + r * .92f), r * .15f)
    drawLine(Color(0xFF8BCB81), Offset(center.x - r * .025f, center.y + r * .34f),
        Offset(center.x - r * .025f, center.y + r * .8f), r * .025f)
    drawPlantLeaf(Offset(center.x, center.y + r * .55f), Offset(center.x - r * 1.02f, center.y + r * .34f), r * .48f, leaf)
    drawPlantLeaf(Offset(center.x + r * .04f, center.y + r * .62f), Offset(center.x + r * .98f, center.y + r * .37f), r * .46f, leaf)
}

private fun DrawScope.drawPlantFlower(center: Offset, r: Float, petals: Int, petal: Color, core: Color) {
    repeat(petals) { index ->
        val angle = index * (Math.PI * 2 / petals).toFloat()
        val x = center.x + cos(angle) * r * .43f - r * .19f
        val y = center.y + sin(angle) * r * .43f - r * .19f
        drawOval(Color(0xFF88533E), Offset(x, y), Size(r * .4f, r * .4f))
        drawOval(petal, Offset(x + r * .025f, y + r * .025f), Size(r * .35f, r * .35f))
    }
    drawCircle(Color(0xFF70432F), r * .34f, center)
    drawCircle(core, r * .29f, center)
    drawCircle(Color(0xFFFFE19A), r * .055f, Offset(center.x - r * .12f, center.y - r * .14f))
}

private fun DrawScope.drawPeaHead(center: Offset, r: Float) {
    drawOval(Color(0xFF39763D), Offset(center.x - r * .72f, center.y - r * .66f), Size(r * 1.48f, r * 1.25f))
    drawOval(Color(0xFF7FCF59), Offset(center.x - r * .66f, center.y - r * .72f), Size(r * 1.35f, r * 1.2f))
    val h = r * .46f
    val top = center.y - h * .5f
    drawRoundRect(Color(0xFF3C813F), Offset(center.x + r * .22f, top - r * .025f),
        Size(r * .83f, h + r * .05f), CornerRadius(h * .48f))
    drawRoundRect(Color(0xFF91D967), Offset(center.x + r * .25f, top),
        Size(r * .73f, h), CornerRadius(h * .48f))
    drawOval(Color(0xFF29613A), Offset(center.x + r * .79f, top + h * .17f), Size(r * .22f, h * .66f))
    drawOval(Color(0xFF182D2C), Offset(center.x + r * .83f, top + h * .26f), Size(r * .15f, h * .48f))
    drawPlantEyes(Offset(center.x - r * .12f, center.y - r * .34f), r * .58f)
}

internal fun DrawScope.drawPlantGlyph(
    type: DefensePlant, center: Offset, r: Float, biteProgress: Float = 0f,
    actionProgress: Float = 0f, phase: Int = 0, ready: Boolean = true
) {
    when (type) {
        DefensePlant.CABBAGE, DefensePlant.KERNEL, DefensePlant.MELON, DefensePlant.WINTERMELON ->
            drawPult(type, center, r, actionProgress)
        DefensePlant.SUN, DefensePlant.PEA, DefensePlant.CHERRY, DefensePlant.WALL,
        DefensePlant.MINE, DefensePlant.SNOW, DefensePlant.CHOMPER, DefensePlant.DOUBLE,
        DefensePlant.PUFF, DefensePlant.SUNSHROOM, DefensePlant.FUME, DefensePlant.GRAVE,
        DefensePlant.HYPNO, DefensePlant.SCAREDY, DefensePlant.ICE, DefensePlant.DOOM,
        DefensePlant.LILYPAD, DefensePlant.SQUASH, DefensePlant.THREEPEATER, DefensePlant.TANGLE,
        DefensePlant.JALAPENO, DefensePlant.SPIKEWEED -> drawPlantGlyphPartOne(type, center, r, biteProgress, phase, ready)
        else -> drawPlantGlyphPartTwo(type, center, r, biteProgress, phase, actionProgress, ready)
    }
    if (actionProgress > 0f) when (type.kind) {
        PlantKind.GENERATOR, PlantKind.TWIN_GENERATOR -> {
            drawCircle(Color(0xFFFFE07A).copy(alpha = .32f + actionProgress * .32f), r * 1.25f,
                Offset(center.x, center.y - r * .35f), style = Stroke(r * .08f))
            drawCircle(Color.White.copy(alpha = .8f), r * .1f, Offset(center.x, center.y - r * .82f))
        }
        PlantKind.SHOT, PlantKind.SLOW_SHOT, PlantKind.DOUBLE_SHOT, PlantKind.TRIPLE_SHOT,
        PlantKind.PIERCE, PlantKind.SPLIT_SHOT, PlantKind.STAR_SHOT, PlantKind.CACTUS,
        PlantKind.CATTAIL, PlantKind.GATLING -> {
            val muzzle = Offset(center.x + r * .9f, center.y - r * .28f)
            drawCircle(Color.White.copy(alpha = actionProgress * .75f), r * (.12f + actionProgress * .1f), muzzle)
            drawLine(Color(0xFFFFF0B2).copy(alpha = actionProgress * .7f), muzzle,
                Offset(muzzle.x + r * .6f, muzzle.y), r * .09f)
        }
        PlantKind.GLOOM -> repeat(8) { index ->
            val angle = index * (Math.PI / 4).toFloat() + phase * .05f
            drawLine(Color(0xFFCAAFE9).copy(alpha = actionProgress),
                Offset(center.x + cos(angle) * r * .45f, center.y - r * .12f + sin(angle) * r * .45f),
                Offset(center.x + cos(angle) * r * 1.3f, center.y - r * .12f + sin(angle) * r * 1.3f), r * .08f)
        }
        PlantKind.SUPPORT, PlantKind.MAGNET, PlantKind.COFFEE, PlantKind.GARLIC,
        PlantKind.UMBRELLA, PlantKind.UPGRADE, PlantKind.KELP -> {
            drawCircle(Color(0xFFFFE18A).copy(alpha = actionProgress * .8f), r * 1.1f,
                center, style = Stroke(r * .07f))
        }
        else -> Unit
    }
    when (type) {
        DefensePlant.TORCHWOOD -> {
            val flicker = .72f + .16f * sin(phase * .32f)
            drawOval(Color(0xFFFF922F).copy(alpha = .72f), Offset(center.x - r * .13f,
                center.y - r * 1.13f), Size(r * .36f, r * flicker))
            drawOval(Color(0xFFFFE68A), Offset(center.x - r * .04f, center.y - r * .98f),
                Size(r * .17f, r * .42f))
        }
        DefensePlant.PLANTERN -> drawCircle(Color(0xFFFFE794).copy(alpha = .2f + .1f * sin(phase * .12f)),
            r * 1.35f, Offset(center.x, center.y - r * .2f))
        DefensePlant.SUNSHROOM -> if (phase % 30 < 15) drawCircle(Color(0xFFFFE58A).copy(alpha = .38f),
            r * .16f, Offset(center.x + r * .7f, center.y - r * .6f))
        else -> Unit
    }
}

internal const val PULT_AMMO_X = -.85f
internal const val PULT_AMMO_Y = -.91f

private fun DrawScope.drawPult(type: DefensePlant, center: Offset, r: Float, progress: Float) {
    fun at(x: Float, y: Float) = Offset(center.x + r * x, center.y + r * y)

    val frozen = type == DefensePlant.WINTERMELON
    val corn = type == DefensePlant.KERNEL
    val cabbage = type == DefensePlant.CABBAGE
    val stalk = Color(if (frozen) 0xFF37778F else 0xFF365F43)
    val leaf = Color(if (frozen) 0xFF79B8CF else 0xFF629B58)
    val pivot = at(-.22f, .52f)
    val swing = sin(progress * Math.PI.toFloat()).coerceAtLeast(0f)
    val scoop = at(PULT_AMMO_X + swing * 1.29f, PULT_AMMO_Y + .20f - swing * .41f)

    drawOval(stalk, at(-1.02f, .55f), Size(r * 2.02f, r * .36f))
    drawPlantLeaf(at(-.28f, .68f), at(-1.09f, .41f), r * .45f, leaf)
    drawPlantLeaf(at(.24f, .72f), at(1.05f, .42f), r * .43f, leaf)
    drawLine(stalk, pivot, scoop, r * .15f, StrokeCap.Round)
    drawLine(leaf, pivot + Offset(r * .06f, 0f), scoop, r * .06f, StrokeCap.Round)

    when {
        corn -> {
            val corner = androidx.compose.ui.geometry.CornerRadius(r * .31f)
            drawRoundRect(Color(0xFFAF682F), at(-.45f, -.96f), Size(r * .89f, r * 1.54f), corner)
            drawRoundRect(Color(0xFFFFCB51), at(-.39f, -.96f), Size(r * .77f, r * 1.39f), corner)
            for (row in 0..4) for (col in 0..2) {
                drawOval(Color(if ((row + col) % 2 == 0) 0xFFFFEA8B else 0xFFDA9A38),
                    at(-.30f + col * .18f, -.76f + row * .23f), Size(r * .16f, r * .17f))
            }
            drawPlantLeaf(at(-.03f, .59f), at(-.56f, -.20f), r * .41f, leaf)
            drawPlantLeaf(at(-.01f, .62f), at(.45f, .10f), r * .38f, stalk)
        }
        cabbage -> {
            drawOval(stalk, at(-.70f, -.61f), Size(r * 1.39f, r * 1.19f))
            drawOval(Color(0xFF9CCA69), at(-.62f, -.61f), Size(r * 1.20f, r * 1.08f))
            drawPlantLeaf(at(-.07f, .41f), at(-.60f, -.52f), r * .65f, Color(0xFF60974F))
            drawPlantLeaf(at(-.01f, .41f), at(.54f, -.46f), r * .60f, Color(0xFF76A955))
            drawArc(Color(0xFFD3EB9D), 203f, 130f, false, at(-.35f, -.51f),
                Size(r * .71f, r * .75f), style = Stroke(r * .06f))
        }
        else -> {
            val rind = Color(if (frozen) 0xFF4D99BD else 0xFF438248)
            val stripe = Color(if (frozen) 0xFFAFE3F2 else 0xFFA3C86C)
            drawOval(stalk, at(-.83f, -.58f), Size(r * 1.66f, r * 1.16f))
            drawOval(rind, at(-.78f, -.58f), Size(r * 1.56f, r * 1.05f))
            for (i in 0..2) {
                drawArc(stripe, 68f, 198f, false, at(-.63f + i * .27f, -.50f),
                    Size(r * .48f, r * .88f), style = Stroke(r * .075f))
            }
            if (frozen) {
                val frost = Color(0xFFD6F4F9)
                drawLine(frost, at(-.38f, -.54f), at(-.38f, -.88f), r * .08f, StrokeCap.Round)
                drawLine(frost, at(-.57f, -.71f), at(-.20f, -.71f), r * .08f, StrokeCap.Round)
            }
        }
    }
    drawPlantEyes(at(.03f, -.06f), r * .49f)
    drawCircle(Color(0xFFDBBD74), r * .13f, pivot)
    drawOval(stalk, scoop - Offset(r * .32f, r * .07f), Size(r * .64f, r * .22f))
    drawOval(leaf, scoop - Offset(r * .28f, r * .10f), Size(r * .56f, r * .16f))

    if (progress == 0f) {
        val ammo = scoop - Offset(0f, r * .20f)
        if (corn) {
            drawRoundRect(Color(0xFFFFDF68), ammo - Offset(r * .18f, r * .17f),
                Size(r * .36f, r * .30f), androidx.compose.ui.geometry.CornerRadius(r * .08f))
        } else {
            val ammoColor = Color(if (frozen) 0xFF92D9EC else if (cabbage) 0xFFA9CF68 else 0xFF7DB658)
            drawCircle(stalk, r * .26f, ammo)
            drawCircle(ammoColor, r * .22f, ammo - Offset(r * .02f, r * .025f))
            drawArc(leaf, 200f, 120f, false, ammo - Offset(r * .13f, r * .15f),
                Size(r * .24f, r * .23f), style = Stroke(r * .055f))
        }
    }
}
private fun DrawScope.drawPlantGlyphPartOne(
    type: DefensePlant, center: Offset, r: Float, biteProgress: Float, phase: Int, ready: Boolean
) {
    fun at(x: Float, y: Float) = Offset(center.x + x * r, center.y + y * r)
    val leaf = Color(0xFF3D9A70)
    when (type) {
        DefensePlant.SUN -> {
            drawPlantStem(center, r)
            val head = Offset(center.x, center.y - r * .2f)
            drawPlantFlower(head, r * 1.02f, 12, Color(0xFFFFA92E), Color(0xFF8C4D2E))
            drawCircle(Color(0xFFFFD36C), r * .39f, head)
            drawPlantEyes(Offset(head.x, head.y - r * .02f), r * .36f)
            drawArc(Color(0xFF713C2A), 15f, 150f, false,
                Offset(head.x - r * .18f, head.y + r * .04f), Size(r * .36f, r * .2f), style = Stroke(r * .045f))
            drawCircle(Color(0xFFFF8C72), r * .055f, Offset(head.x - r * .28f, head.y + r * .12f))
            drawCircle(Color(0xFFFF8C72), r * .055f, Offset(head.x + r * .28f, head.y + r * .12f))
        }
        DefensePlant.PEA -> {
            drawPlantStem(center, r)
            drawPeaHead(Offset(center.x - r * .12f, center.y - r * .22f), r * .64f)
        }
        DefensePlant.CHERRY -> {
            drawLine(leaf, Offset(center.x, center.y - r * .25f), Offset(center.x - r * .12f, center.y - r), r * .12f)
            drawOval(leaf, Offset(center.x - r * .1f, center.y - r * .94f), Size(r * .62f, r * .3f))
            drawCircle(Color(0xFFE4484E), r * .48f, Offset(center.x - r * .38f, center.y + r * .05f))
            drawCircle(Color(0xFFFF8053), r * .48f, Offset(center.x + r * .38f, center.y + r * .05f))
            drawCircle(Color(0xFFFFA29A), r * .11f, Offset(center.x - r * .52f, center.y - r * .1f))
            drawCircle(Color(0xFFFFB192), r * .11f, Offset(center.x + r * .25f, center.y - r * .1f))
            drawPlantEyes(Offset(center.x - r * .38f, center.y + r * .05f), r * .35f)
            drawPlantEyes(Offset(center.x + r * .38f, center.y + r * .05f), r * .35f)
        }
        DefensePlant.WALL -> {
            drawOval(Color(0xFF805639), Offset(center.x - r * .7f, center.y - r * .76f), Size(r * 1.4f, r * 1.72f))
            drawOval(Color(0xFFC99A69), Offset(center.x - r * .62f, center.y - r * .82f), Size(r * 1.24f, r * 1.62f))
            drawOval(Color(0xFFE4BD86), Offset(center.x - r * .48f, center.y - r * .73f), Size(r * .3f, r * .72f))
            drawArc(Color(0xFFE4BD86), 205f, 135f, false, Offset(center.x - r * .5f, center.y - r * .72f),
                Size(r * 1.0f, r * 1.36f), style = Stroke(r * .06f))
            drawLine(Color(0xFF8B6146), Offset(center.x - r * .45f, center.y - r * .38f), Offset(center.x - r * .5f, center.y + r * .08f), r * .055f)
            drawLine(Color(0xFF8B6146), Offset(center.x + r * .42f, center.y - r * .06f), Offset(center.x + r * .32f, center.y + r * .53f), r * .055f)
            drawPlantEyes(Offset(center.x, center.y - r * .22f), r * .39f)
            drawArc(Color(0xFF704A39), 200f, 140f, false, Offset(center.x - r * .28f, center.y + r * .02f),
                Size(r * .56f, r * .36f), style = Stroke(r * .07f))
            drawRoundRect(Color(0xFFFFF0D0), Offset(center.x - r * .2f, center.y + r * .1f), Size(r * .17f, r * .25f),
                androidx.compose.ui.geometry.CornerRadius(r * .035f))
            drawRoundRect(Color(0xFFFFF0D0), Offset(center.x + r * .03f, center.y + r * .1f), Size(r * .17f, r * .25f),
                androidx.compose.ui.geometry.CornerRadius(r * .035f))
        }
        DefensePlant.MINE -> {
            drawOval(Color(0xFF856B4B), at(-1.02f, .40f), Size(r * 2.04f, r * .50f))
            drawOval(Color(0xFF8D5841), at(-.82f, -.32f), Size(r * 1.64f, r * 1.00f))
            drawOval(Color(0xFFD59B68), at(-.76f, -.38f), Size(r * 1.49f, r * .91f))
            drawRoundRect(Color(0xFF6C4840), at(-.30f, -.54f), Size(r * .60f, r * .36f), CornerRadius(r * .08f))
            drawLine(Color(0xFF5F4A42), at(-.03f, -.45f), at(.09f, -.83f), r * .10f, StrokeCap.Round)
            drawCircle(Color(0xFF8F3F3A), r * .22f, at(.10f, -.85f))
            drawCircle(Color(if (ready) 0xFFFF7461 else 0xFF806D65), r * .16f, at(.10f, -.87f))
            if (ready) drawCircle(Color(0xFFFFDB8C), r * .068f, at(.06f, -.92f))
            drawPlantEyes(at(-.03f, .13f), r * .43f)
        }
        DefensePlant.SNOW -> {
            drawPlantStem(center, r, Color(0xFF4B9E8A))
            drawOval(Color(0xFF3E86A7), at(-.88f, -.84f), Size(r * 1.39f, r * 1.28f))
            drawOval(Color(0xFF83D5E9), at(-.84f, -.86f), Size(r * 1.31f, r * 1.17f))
            drawPath(Path().apply {
                moveTo(at(-.53f, -.77f).x, at(0f, -.77f).y)
                lineTo(at(-.62f, -1.06f).x, at(0f, -1.06f).y)
                lineTo(at(-.27f, -.89f).x, at(0f, -.89f).y)
                lineTo(at(-.18f, -1.10f).x, at(0f, -1.10f).y)
                lineTo(at(.03f, -.80f).x, at(0f, -.80f).y)
                close()
            }, Color(0xFFACE7F2))
            drawRoundRect(Color(0xFF438FB0), at(.05f, -.46f), Size(r * 1.00f, r * .57f), CornerRadius(r * .21f))
            drawOval(Color(0xFFCAF4F7), at(.69f, -.49f), Size(r * .42f, r * .61f))
            drawOval(Color(0xFF256689), at(.77f, -.41f), Size(r * .27f, r * .45f))
            drawPlantEyes(at(-.30f, -.45f), r * .47f)
        }
        DefensePlant.CHOMPER -> {
            drawPlantStem(center, r, Color(0xFF418C59))
            val spread = sin(biteProgress.coerceIn(0f, 1f) * Math.PI.toFloat())
            val upperLip = -.20f - .28f * spread
            drawOval(Color(0xFF5B3E78), at(-.90f, -.93f), Size(r * 1.80f, r * 1.50f))
            drawOval(Color(0xFF946CB3), at(-.81f, -.96f), Size(r * 1.63f, r * 1.34f))
            val mouth = Path().apply {
                moveTo(center.x - r * .26f, center.y + r * .08f)
                quadraticTo(center.x + r * .15f, center.y + r * upperLip,
                    center.x + r * .89f, center.y + r * (upperLip + .02f))
                lineTo(center.x + r * .75f, center.y + r * (.32f + spread * .24f))
                quadraticTo(center.x + r * .21f, center.y + r * .48f,
                    center.x - r * .26f, center.y + r * .08f)
                close()
            }
            drawPath(mouth, Color(0xFF392544))
            repeat(4) { i ->
                val x = center.x + r * (.06f + i * .20f)
                val y = center.y + r * (upperLip + .14f - i * .04f)
                drawPath(Path().apply {
                    moveTo(x, y); lineTo(x + r * .15f, y); lineTo(x + r * .10f, y + r * .18f); close()
                }, Color(0xFFFFEBD2))
            }
            drawPlantEyes(at(-.34f, -.48f), r * .46f)
        }
        DefensePlant.DOUBLE -> {
            drawPlantStem(center, r)
            drawPeaHead(at(-.30f, -.57f), r * .62f)
            drawPeaHead(at(.12f, -.02f), r * .66f)
        }
        DefensePlant.PUFF -> {
            drawRoundRect(Color(0xFFF0D9BC), at(-.42f, -.02f), Size(r * .84f, r * .59f), CornerRadius(r * .25f))
            drawOval(Color(0xFF6D4680), at(-.89f, -.62f), Size(r * 1.61f, r * .65f))
            drawOval(Color(0xFFB17ECA), at(-.83f, -.68f), Size(r * 1.49f, r * .55f))
            drawCircle(Color(0xFFD9B7D9), r * .12f, at(-.38f, -.46f))
            drawCircle(Color(0xFFD9B7D9), r * .08f, at(.19f, -.50f))
            drawPlantEyes(at(-.16f, .08f), r * .48f)
            drawOval(Color(0xFFAF81C4), at(.25f, .08f), Size(r * .55f, r * .33f))
            drawOval(Color(0xFF62416F), at(.59f, .12f), Size(r * .22f, r * .25f))
        }
        DefensePlant.SUNSHROOM -> {
            drawRoundRect(Color(0xFFFFE5C2), Offset(center.x - r * .25f, center.y - r * .08f), Size(r * .5f, r * .95f),
                androidx.compose.ui.geometry.CornerRadius(r * .2f))
            drawOval(Color(0xFFB97A26), Offset(center.x - r * .82f, center.y - r * .62f), Size(r * 1.64f, r * .76f))
            drawOval(Color(0xFFFFC65A), Offset(center.x - r * .76f, center.y - r * .7f), Size(r * 1.52f, r * .7f))
            for ((x, y) in listOf(-.48f to -.5f, -.1f to -.58f, .3f to -.49f, .52f to -.36f))
                drawOval(Color(0xFFFFF4C2), Offset(center.x + r * x, center.y + r * y), Size(r * .15f, r * .09f))
            drawPlantEyes(Offset(center.x, center.y - r * .23f), r * .3f)
            drawArc(Color(0xFF9E6838), 205f, 130f, false, Offset(center.x - r * .24f, center.y + r * .04f),
                Size(r * .48f, r * .3f), style = Stroke(r * .055f))
        }
        DefensePlant.FUME -> {
            drawRoundRect(Color(0xFFDCCBE8), at(-.62f, -.04f), Size(r * 1.03f, r * .83f), CornerRadius(r * .23f))
            drawOval(Color(0xFF4A416C), at(-.99f, -.85f), Size(r * 1.88f, r * .94f))
            drawOval(Color(0xFF8D79AE), at(-.93f, -.90f), Size(r * 1.73f, r * .75f))
            drawLine(Color(0xFFC1B0DD), at(-.64f, -.41f), at(.59f, -.47f), r * .09f, StrokeCap.Round)
            drawRoundRect(Color(0xFF594570), at(.08f, -.03f), Size(r * .98f, r * .54f), CornerRadius(r * .20f))
            drawOval(Color(0xFFD4B6E3), at(.70f, -.11f), Size(r * .46f, r * .62f))
            drawOval(Color(0xFF34243F), at(.79f, -.02f), Size(r * .30f, r * .44f))
            drawPlantEyes(at(-.34f, .14f), r * .49f)
        }
        DefensePlant.GRAVE -> {
            drawRoundRect(Color(0xFF626C73), at(-.68f, -.59f), Size(r * .98f, r * 1.15f), CornerRadius(r * .22f))
            drawLine(Color(0xFFABB0A9), at(-.45f, -.35f), at(.01f, -.35f), r * .10f, StrokeCap.Round)
            drawLine(Color(0xFFABB0A9), at(-.51f, -.14f), at(-.11f, -.14f), r * .07f, StrokeCap.Round)
            drawOval(Color(0xFF41684D), at(-.40f, -.37f), Size(r * 1.41f, r * 1.16f))
            drawOval(Color(0xFF84AA65), at(-.27f, -.40f), Size(r * 1.18f, r * .94f))
            drawOval(Color(0xFF2A4438), at(-.49f, .02f), Size(r * 1.22f, r * .54f))
            repeat(3) { i ->
                drawRoundRect(Color(0xFFF2E7CB), at(-.31f + i * .27f, .03f),
                    Size(r * .15f, r * .22f), CornerRadius(r * .03f))
            }
            drawPlantEyes(at(.41f, -.19f), r * .39f)
            drawCircle(Color(0xFFA7ACA6), r * .105f, at(-.83f, .44f))
            drawCircle(Color(0xFF737D7E), r * .09f, at(-.48f, .71f))
        }
        DefensePlant.HYPNO -> {
            drawRoundRect(Color(0xFFC8A7D9), Offset(center.x - r * .2f, center.y - r * .02f), Size(r * .4f, r * .82f),
                androidx.compose.ui.geometry.CornerRadius(r * .14f))
            drawOval(Color(0xFF593E79), Offset(center.x - r * .78f, center.y - r * .78f), Size(r * 1.56f, r * .86f))
            drawOval(Color(0xFF9A68B8), Offset(center.x - r * .7f, center.y - r * .82f), Size(r * 1.4f, r * .76f))
            for ((x, y, size) in listOf(Triple(-.47f, -.58f, .09f), Triple(.4f, -.6f, .08f), Triple(.1f, -.75f, .06f)))
                drawCircle(Color(0xFFDDB7E8), r * size, Offset(center.x + r * x, center.y + r * y))
            drawArc(Color(0xFFFFDBF6), 20f, 320f, false, Offset(center.x - r * .52f, center.y - r * .76f),
                Size(r * 1.04f, r * .72f), style = Stroke(r * .18f))
            drawArc(Color(0xFF512E72), 20f, 300f, false, Offset(center.x - r * .32f, center.y - r * .63f),
                Size(r * .64f, r * .48f), style = Stroke(r * .11f))
            drawCircle(Color(0xFFECD9F3), r * .16f, Offset(center.x - r * .12f, center.y - r * .12f))
            drawCircle(Color(0xFF543B69), r * .08f, Offset(center.x - r * .12f, center.y - r * .12f))
            drawCircle(Color(0xFFECD9F3), r * .16f, Offset(center.x + r * .32f, center.y - r * .12f))
            drawCircle(Color(0xFF543B69), r * .08f, Offset(center.x + r * .32f, center.y - r * .12f))
        }
        DefensePlant.SCAREDY -> {
            drawRoundRect(Color(0xFFBAA7B0), at(-.25f, -.57f), Size(r * .55f, r * 1.50f), CornerRadius(r * .24f))
            drawRoundRect(Color(0xFFF0D8C3), at(-.16f, -.52f), Size(r * .37f, r * 1.37f), CornerRadius(r * .18f))
            drawOval(Color(0xFF4B385D), at(-.64f, -.98f), Size(r * 1.28f, r * .55f))
            drawOval(Color(0xFF9C78AC), at(-.60f, -1.06f), Size(r * 1.19f, r * .50f))
            drawCircle(Color(0xFFE9CFEF), r * .11f, at(-.28f, -.82f))
            drawCircle(Color(0xFFD7A9DA), r * .08f, at(.25f, -.82f))
            drawPlantEyes(at(.02f, -.23f), r * .49f)
            drawArc(Color(0xFF62486B), 195f, 150f, false, at(-.13f, .12f),
                Size(r * .26f, r * .22f), style = Stroke(r * .065f))
        }
        DefensePlant.ICE -> {
            drawRoundRect(Color(0xFFD8F5F7), Offset(center.x - r * .22f, center.y - r * .02f), Size(r * .44f, r * .85f),
                androidx.compose.ui.geometry.CornerRadius(r * .15f))
            val cap = Path().apply {
                moveTo(center.x - r * .76f, center.y - r * .1f)
                cubicTo(center.x - r * .83f, center.y - r * .72f, center.x - r * .42f, center.y - r * .96f, center.x, center.y - r * .7f)
                cubicTo(center.x + r * .4f, center.y - r * .97f, center.x + r * .8f, center.y - r * .66f, center.x + r * .76f, center.y - r * .1f)
                close()
            }
            drawPath(cap, Color(0xFF5DAEC4)); drawPath(cap, Color(0xFFB9F0F7).copy(alpha = .8f))
            for ((x, y, dot) in listOf(Triple(-.42f, -.57f, .1f), Triple(.02f, -.68f, .13f), Triple(.43f, -.52f, .09f)))
                drawCircle(Color.White, r * dot, Offset(center.x + r * x, center.y + r * y))
            drawPlantEyes(Offset(center.x, center.y - r * .12f), r * .25f)
            for (i in 0..2) {
                val x = center.x - r * .42f + i * r * .4f
                drawPath(Path().apply {
                    moveTo(x - r * .12f, center.y - r * .08f); lineTo(x + r * .12f, center.y - r * .08f)
                    lineTo(x, center.y + r * (.35f + (i % 2) * .14f)); close()
                }, Color(0xFFE6FFFF))
            }
        }
        DefensePlant.DOOM -> {
            drawRoundRect(Color(0xFF706186), at(-.44f, -.17f), Size(r * .87f, r * 1.02f), CornerRadius(r * .18f))
            drawOval(Color(0xFF2E253D), at(-1.02f, -.95f), Size(r * 2.04f, r * 1.25f))
            drawOval(Color(0xFF524260), at(-.94f, -1.00f), Size(r * 1.88f, r * 1.07f))
            drawPath(Path().apply {
                moveTo(center.x - r * .08f, center.y - r * .94f)
                lineTo(center.x + r * .21f, center.y - r * .71f)
                lineTo(center.x + r * .04f, center.y - r * .52f)
                lineTo(center.x + r * .38f, center.y - r * .36f)
            }, Color(0xFFF6BD71), style = Stroke(r * .13f))
            drawPlantEyes(at(0f, .11f), r * .52f)
        }
        DefensePlant.LILYPAD -> {
            drawOval(Color(0xFF3D9A70), Offset(center.x - r, center.y - r * .18f), Size(r * 2f, r * 1.1f))
            val notch = Path().apply { moveTo(center.x, center.y + r * .3f); lineTo(center.x + r * .38f, center.y - r * .16f); lineTo(center.x + r * .45f, center.y + r * .55f); close() }
            drawPath(notch, Color(0xFF17223F))
            drawLine(Color(0xFFB0E3A5), Offset(center.x - r * .75f, center.y + r * .2f), Offset(center.x, center.y + r * .4f), r * .08f)
        }
        DefensePlant.SQUASH -> {
            drawPath(Path().apply {
                moveTo(center.x - r * .92f, center.y + r * .59f)
                cubicTo(center.x - r * .95f, center.y, center.x - r * .43f, center.y - r * .83f, center.x - r * .08f, center.y - r * .78f)
                cubicTo(center.x + r * .36f, center.y - r * .85f, center.x + r * .83f, center.y - r * .05f, center.x + r * .91f, center.y + r * .60f)
                quadraticTo(center.x, center.y + r * .91f, center.x - r * .92f, center.y + r * .59f)
                close()
            }, Color(0xFF7BA748))
            drawOval(Color(0xFFABC460), at(-.41f, -.64f), Size(r * .44f, r * 1.13f))
            drawLine(Color(0xFF42624A), at(-.12f, -.71f), at(-.24f, -1.05f), r * .12f, StrokeCap.Round)
            drawPlantEyes(at(.02f, -.13f), r * .52f)
            drawLine(Color(0xFF314535), at(-.37f, .33f), at(.43f, .37f), r * .11f, StrokeCap.Round)
        }
        DefensePlant.THREEPEATER -> {
            drawPlantStem(center, r)
            for ((x, y) in listOf(-.42f to -.1f, 0f to -.42f, .42f to -.1f)) {
                val c = Offset(center.x + r * x, center.y + r * y)
                drawPeaHead(c, r * .36f)
            }
        }
        DefensePlant.TANGLE -> {
            drawOval(Color(0xFF75C8C3), at(-1.03f, .34f), Size(r * 2.06f, r * .50f), style = Stroke(r * .09f))
            drawOval(Color(0xFF368D82), at(-.65f, .39f), Size(r * 1.30f, r * .45f))
            val sweep = sin(phase * .09f) * r * .10f
            for (side in listOf(-1f, 1f)) {
                drawPath(Path().apply {
                    moveTo(center.x + side * r * .28f, center.y + r * .56f)
                    cubicTo(center.x + side * r * .96f, center.y + r * .23f,
                        center.x + side * r * .35f, center.y - r * .26f, center.x + side * r * .68f + sweep, center.y - r * .88f)
                    quadraticTo(center.x + side * r * 1.05f, center.y - r * .54f, center.x + side * r * .78f, center.y - r * .29f)
                }, Color(0xFF247F71), style = Stroke(r * .23f))
            }
            drawPlantLeaf(at(0f, .51f), at(.14f, -.63f), r * .43f, Color(0xFF5FB795))
            drawPlantEyes(at(.02f, .37f), r * .44f)
        }
        DefensePlant.JALAPENO -> {
            val pepper = Path().apply {
                moveTo(center.x - r * .2f, center.y - r * .72f); cubicTo(center.x + r * .58f, center.y - r * .64f, center.x + r * .58f, center.y + r * .55f, center.x, center.y + r * .86f)
                cubicTo(center.x - r * .55f, center.y + r * .42f, center.x - r * .52f, center.y - r * .35f, center.x - r * .2f, center.y - r * .72f); close()
            }
            drawPath(pepper, Color(0xFFE85A46))
            drawLine(leaf, Offset(center.x - r * .18f, center.y - r * .66f), Offset(center.x + r * .22f, center.y - r), r * .13f)
            drawLine(Color(0xFFFFC85A), Offset(center.x + r * .35f, center.y - r * .28f), Offset(center.x + r * .68f, center.y - r * .48f), r * .08f)
            drawPlantEyes(Offset(center.x - r * .04f, center.y - r * .08f), r * .27f, Color(0xFF4A342B))
            drawLine(Color(0xFF8D3029), Offset(center.x - r * .48f, center.y - r * .39f),
                Offset(center.x - r * .12f, center.y - r * .49f), r * .075f)
            drawLine(Color(0xFF8D3029), Offset(center.x + r * .08f, center.y - r * .49f),
                Offset(center.x + r * .44f, center.y - r * .39f), r * .075f)
        }
        DefensePlant.SPIKEWEED -> {
            drawOval(Color(0xFF556743), at(-1.04f, .28f), Size(r * 2.08f, r * .48f))
            for (i in 0..4) {
                val x = center.x + r * (-.86f + i * .41f)
                val tip = center.y - r * if (i % 2 == 0) .32f else .57f
                drawPath(Path().apply {
                    moveTo(x - r * .16f, center.y + r * .52f)
                    lineTo(x + r * .08f, tip)
                    lineTo(x + r * .23f, center.y + r * .49f)
                    close()
                }, Color(if (i % 2 == 0) 0xFF8BAA55 else 0xFFB7C76B))
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawPlantGlyphPartTwo(
    type: DefensePlant, center: Offset, r: Float, biteProgress: Float, phase: Int,
    actionProgress: Float, ready: Boolean
) {
    fun at(x: Float, y: Float) = Offset(center.x + x * r, center.y + y * r)
    val leaf = Color(0xFF3D9A70)
    when (type) {
        DefensePlant.TORCHWOOD -> {
            drawRoundRect(Color(0xFF88583C), Offset(center.x - r * .58f, center.y - r * .45f), Size(r * 1.16f, r * 1.38f), androidx.compose.ui.geometry.CornerRadius(r * .18f))
            drawRoundRect(Color(0xFFB47A4D), Offset(center.x - r * .47f, center.y - r * .48f), Size(r * .94f, r * .22f), androidx.compose.ui.geometry.CornerRadius(r * .1f))
            drawPlantEyes(Offset(center.x, center.y + r * .02f), r * .23f, Color(0xFF2B2829))
            drawArc(Color(0xFF57372F), 15f, 150f, false, Offset(center.x - r * .19f, center.y + r * .2f),
                Size(r * .38f, r * .2f), style = Stroke(r * .055f))
            drawLine(Color(0xFF68452F), Offset(center.x - r * .42f, center.y - r * .27f), Offset(center.x - r * .32f, center.y + r * .45f), r * .045f)
            drawLine(Color(0xFF68452F), Offset(center.x + r * .38f, center.y - r * .2f), Offset(center.x + r * .27f, center.y + r * .48f), r * .045f)
            drawCircle(Color(0xFF573A32), r * .34f, Offset(center.x, center.y + r * .55f))
            drawOval(Color(0xFFFF8A38), Offset(center.x - r * .34f, center.y - r * 1.12f), Size(r * .68f, r * .88f))
            drawOval(Color(0xFFFFD36C), Offset(center.x - r * .14f, center.y - r * .92f), Size(r * .28f, r * .56f))
        }
        DefensePlant.TALLNUT -> {
            drawRoundRect(Color(0xFF9B7554), Offset(center.x - r * .6f, center.y - r * .98f), Size(r * 1.2f, r * 2f), androidx.compose.ui.geometry.CornerRadius(r * .5f))
            drawRoundRect(Color(0xFFC49B68), Offset(center.x - r * .5f, center.y - r * .88f), Size(r * .9f, r * 1.72f), androidx.compose.ui.geometry.CornerRadius(r * .4f))
            drawArc(Color(0xFFE0BD86), 200f, 130f, false, Offset(center.x - r * .46f, center.y - r * .78f),
                Size(r * .92f, r * 1.3f), style = Stroke(r * .055f))
            drawCircle(Color(0xFFC7A778), r * .1f, Offset(center.x - r * .28f, center.y + r * .48f))
            drawCircle(Color(0xFFC7A778), r * .1f, Offset(center.x + r * .29f, center.y + r * .22f))
            drawPlantEyes(Offset(center.x, center.y - r * .5f), r * .4f)
            drawArc(Color(0xFF664C39), 15f, 150f, false, Offset(center.x - r * .22f, center.y - r * .22f),
                Size(r * .44f, r * .3f), style = Stroke(r * .07f))
            drawRoundRect(Color(0xFFFFF0D0), Offset(center.x - r * .13f, center.y - r * .12f), Size(r * .12f, r * .18f),
                androidx.compose.ui.geometry.CornerRadius(r * .03f))
            drawRoundRect(Color(0xFFFFF0D0), Offset(center.x + r * .02f, center.y - r * .12f), Size(r * .12f, r * .18f),
                androidx.compose.ui.geometry.CornerRadius(r * .03f))
        }
        DefensePlant.SEASHROOM -> {
            drawRoundRect(Color(0xFFBFEAE6), Offset(center.x - r * .2f, center.y - r * .05f), Size(r * .4f, r * .85f), androidx.compose.ui.geometry.CornerRadius(r * .15f))
            drawOval(Color(0xFF54BFC0), Offset(center.x - r * .68f, center.y - r * .68f), Size(r * 1.36f, r * .67f))
            drawCircle(Color(0xFFA5F5E8), r * .13f, Offset(center.x - r * .4f, center.y - r * .38f))
            drawCircle(Color(0xFFA5F5E8), r * .13f, Offset(center.x + r * .32f, center.y - r * .38f))
            drawArc(Color(0xFF278E9A), 15f, 150f, false, Offset(center.x - r * .34f, center.y - r * .08f), Size(r * .68f, r * .32f), style = Stroke(r * .07f))
        }
        DefensePlant.PLANTERN -> {
            drawLine(Color(0xFF815C3C), Offset(center.x, center.y - r), Offset(center.x, center.y - r * .63f), r * .12f)
            drawPlantLeaf(Offset(center.x, center.y - r * .82f), Offset(center.x - r * .42f, center.y - r * 1.12f), r * .2f, Color(0xFF4B9A5D))
            drawPlantLeaf(Offset(center.x, center.y - r * .82f), Offset(center.x + r * .42f, center.y - r * 1.12f), r * .2f, Color(0xFF4B9A5D))
            drawRoundRect(Color(0xFF594D4C), Offset(center.x - r * .64f, center.y - r * .48f), Size(r * 1.28f, r * 1.18f), androidx.compose.ui.geometry.CornerRadius(r * .32f))
            drawRoundRect(Color(0xFF9B7C5C), Offset(center.x - r * .54f, center.y - r * .45f), Size(r * 1.08f, r * 1.04f), androidx.compose.ui.geometry.CornerRadius(r * .3f))
            drawRoundRect(Color(0xFFFFE58A), Offset(center.x - r * .34f, center.y - r * .22f), Size(r * .68f, r * .62f), androidx.compose.ui.geometry.CornerRadius(r * .16f))
            drawPlantEyes(Offset(center.x, center.y - r * .1f), r * .24f, Color(0xFF675344))
            drawLine(Color(0xFFFFE58A), Offset(center.x - r, center.y - r * .55f), Offset(center.x - r * .75f, center.y - r * .55f), r * .07f)
            drawLine(Color(0xFFFFE58A), Offset(center.x + r * .75f, center.y - r * .55f), Offset(center.x + r, center.y - r * .55f), r * .07f)
        }
        DefensePlant.CACTUS -> {
            drawRoundRect(Color(0xFF2E7851), Offset(center.x - r * .36f, center.y - r * .73f), Size(r * .72f, r * 1.6f), androidx.compose.ui.geometry.CornerRadius(r * .3f))
            drawRoundRect(Color(0xFF48A777), Offset(center.x - r * .3f, center.y - r * .68f), Size(r * .6f, r * 1.5f), androidx.compose.ui.geometry.CornerRadius(r * .28f))
            drawRoundRect(Color(0xFF347F55), Offset(center.x - r * .82f, center.y - r * .22f), Size(r * .52f, r * .34f), androidx.compose.ui.geometry.CornerRadius(r * .17f))
            drawRoundRect(Color(0xFF48A777), Offset(center.x - r * .76f, center.y - r * .19f), Size(r * .46f, r * .28f), androidx.compose.ui.geometry.CornerRadius(r * .15f))
            drawRoundRect(Color(0xFF347F55), Offset(center.x + r * .3f, center.y - r * .48f), Size(r * .52f, r * .34f), androidx.compose.ui.geometry.CornerRadius(r * .17f))
            drawRoundRect(Color(0xFF48A777), Offset(center.x + r * .34f, center.y - r * .45f), Size(r * .46f, r * .28f), androidx.compose.ui.geometry.CornerRadius(r * .15f))
            for (y in listOf(-.52f, -.22f, .08f, .4f)) {
                drawLine(Color(0xFFFFE9B2), Offset(center.x - r * .1f, center.y + r * y), Offset(center.x - r * .22f, center.y + r * (y - .12f)), r * .065f)
                drawLine(Color(0xFFFFE9B2), Offset(center.x + r * .1f, center.y + r * y), Offset(center.x + r * .22f, center.y + r * (y - .12f)), r * .065f)
            }
            drawPlantEyes(Offset(center.x, center.y - r * .15f), r * .23f, Color(0xFF244C38))
            drawCircle(Color(0xFFFFDF67), r * .13f, Offset(center.x + r * .08f, center.y - r * .83f))
        }
        DefensePlant.BLOVER -> {
            val hub = at(0f, -.19f)
            drawLine(Color(0xFF3C885C), at(.16f, .90f), hub, r * .13f, StrokeCap.Round)
            drawPlantLeaf(hub, at(-.95f, -.48f), r * .65f, Color(0xFF70BB72))
            drawPlantLeaf(hub, at(.06f, -1.09f), r * .61f, Color(0xFF92CE7B))
            drawPlantLeaf(hub, at(.98f, -.19f), r * .58f, Color(0xFF4A9D68))
            drawCircle(Color(0xFFE6BB63), r * .24f, hub)
            drawPlantEyes(at(0f, -.20f), r * .42f)
        }
        DefensePlant.SPLITPEA -> {
            drawPlantStem(center, r)
            val leftHead = Offset(center.x - r * .35f, center.y - r * .22f)
            val rightHead = Offset(center.x + r * .35f, center.y - r * .22f)
            drawOval(Color(0xFF4E9A46), Offset(leftHead.x - r * .42f, leftHead.y - r * .45f), Size(r * .76f, r * .9f))
            drawOval(Color(0xFF73C95A), Offset(rightHead.x - r * .34f, rightHead.y - r * .45f), Size(r * .76f, r * .9f))
            drawCircle(Color(0xFF8BDC69), r * .19f, Offset(leftHead.x - r * .51f, leftHead.y - r * .08f))
            drawCircle(Color(0xFF8BDC69), r * .19f, Offset(rightHead.x + r * .51f, rightHead.y - r * .08f))
            drawCircle(Color(0xFF39773D), r * .06f, Offset(leftHead.x - r * .58f, leftHead.y - r * .08f))
            drawCircle(Color(0xFF39773D), r * .06f, Offset(rightHead.x + r * .58f, rightHead.y - r * .08f))
            drawPlantEyes(Offset(leftHead.x + r * .08f, leftHead.y - r * .2f), r * .2f)
            drawPlantEyes(Offset(rightHead.x - r * .08f, rightHead.y - r * .2f), r * .2f)
        }
        DefensePlant.STARFRUIT -> {
            val p = Path()
            for (i in 0 until 10) {
                val angle = -Math.PI / 2 + i * Math.PI / 5
                val radius = if (i % 2 == 0) r * .92f else r * .43f
                val x = center.x + cos(angle).toFloat() * radius
                val y = center.y + sin(angle).toFloat() * radius
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close(); drawPath(p, Color(0xFFFFC846))
            drawCircle(Color(0xFFFFF2B0), r * .2f, center)
            drawPlantEyes(Offset(center.x, center.y - r * .1f), r * .34f, Color(0xFF684525))
            drawArc(Color(0xFF9A602B), 15f, 150f, false, Offset(center.x - r * .16f, center.y + r * .14f),
                Size(r * .32f, r * .18f), style = Stroke(r * .045f))
        }
        DefensePlant.PUMPKIN -> {
            drawCircle(Color(0xFFE98235), r * .78f, center)
            drawOval(Color(0xFFFFA744), Offset(center.x - r * .72f, center.y - r * .62f), Size(r * .58f, r * 1.2f))
            drawOval(Color(0xFFDA6E2D), Offset(center.x + r * .17f, center.y - r * .62f), Size(r * .58f, r * 1.2f))
            drawLine(leaf, Offset(center.x, center.y - r * .72f), Offset(center.x + r * .1f, center.y - r), r * .16f)
            drawPlantEyes(Offset(center.x, center.y - r * .1f), r * .38f)
            drawArc(Color(0xFF7E3E2B), 15f, 150f, false, Offset(center.x - r * .3f, center.y + r * .08f),
                Size(r * .6f, r * .34f), style = Stroke(r * .08f))
            drawLine(Color(0xFFFFE6B5), Offset(center.x - r * .16f, center.y + r * .15f),
                Offset(center.x - r * .14f, center.y + r * .27f), r * .06f)
            drawLine(Color(0xFFFFE6B5), Offset(center.x + r * .14f, center.y + r * .15f),
                Offset(center.x + r * .16f, center.y + r * .27f), r * .06f)
        }
        DefensePlant.MAGNET -> {
            drawRoundRect(Color(0xFFD7B9D5), Offset(center.x - r * .22f, center.y - r * .02f), Size(r * .44f, r * .9f),
                androidx.compose.ui.geometry.CornerRadius(r * .18f))
            drawPath(Path().apply {
                moveTo(center.x - r * .78f, center.y - r * .18f)
                cubicTo(center.x - r * .84f, center.y - r * .77f, center.x - r * .42f, center.y - r * .98f, center.x, center.y - r * .72f)
                cubicTo(center.x + r * .42f, center.y - r * .98f, center.x + r * .84f, center.y - r * .77f, center.x + r * .78f, center.y - r * .18f)
                close()
            }, Color(0xFF77518D))
            drawOval(Color(0xFFC194C4), Offset(center.x - r * .72f, center.y - r * .58f), Size(r * 1.44f, r * .38f))
            drawPlantEyes(Offset(center.x, center.y - r * .18f), r * .28f)
            drawRoundRect(Color(0xFFB74755), Offset(center.x - r * .62f, center.y - r * .84f), Size(r * .24f, r * 1.22f),
                androidx.compose.ui.geometry.CornerRadius(r * .1f))
            drawRoundRect(Color(0xFFFF9E9A), Offset(center.x - r * .57f, center.y - r * .8f), Size(r * .14f, r * 1.12f),
                androidx.compose.ui.geometry.CornerRadius(r * .07f))
            drawRoundRect(Color(0xFFB74755), Offset(center.x + r * .38f, center.y - r * .84f), Size(r * .24f, r * 1.22f),
                androidx.compose.ui.geometry.CornerRadius(r * .1f))
            drawRoundRect(Color(0xFFFF9E9A), Offset(center.x + r * .43f, center.y - r * .8f), Size(r * .14f, r * 1.12f),
                androidx.compose.ui.geometry.CornerRadius(r * .07f))
            drawArc(Color(0xFFB74755), 180f, 180f, false, Offset(center.x - r * .62f, center.y - r * .93f),
                Size(r * 1.24f, r * 1.1f), style = Stroke(r * .24f))
            drawCircle(Color(0xFFF2B6C7), r * .08f, Offset(center.x - r * .58f, center.y + r * .3f))
            drawCircle(Color(0xFFF2B6C7), r * .08f, Offset(center.x + r * .56f, center.y + r * .3f))
        }
        DefensePlant.FLOWERPOT -> {
            drawOval(Color(0xFF5F8F54), Offset(center.x - r * .62f, center.y - r * .82f), Size(r * 1.24f, r * .55f))
            drawCircle(Color(0xFFB5D47A), r * .34f, Offset(center.x, center.y - r * .58f))
            val pot = Path().apply { moveTo(center.x - r * .72f, center.y - r * .32f); lineTo(center.x + r * .72f, center.y - r * .32f); lineTo(center.x + r * .5f, center.y + r * .82f); lineTo(center.x - r * .5f, center.y + r * .82f); close() }
            drawPath(pot, Color(0xFFB66D50))
            drawLine(Color(0xFFE5A078), Offset(center.x - r * .66f, center.y - r * .2f), Offset(center.x + r * .66f, center.y - r * .2f), r * .14f)
        }
        DefensePlant.COFFEE -> {
            drawOval(Color(0xFF6B3E2B), Offset(center.x - r * .77f, center.y - r * .54f), Size(r * 1.54f, r * 1.14f))
            drawOval(Color(0xFFB8794D), Offset(center.x - r * .7f, center.y - r * .62f), Size(r * 1.4f, r * 1.06f))
            drawArc(Color(0xFF70442D), 75f, 220f, false, Offset(center.x - r * .12f, center.y - r * .47f),
                Size(r * .34f, r * .76f), style = Stroke(r * .11f))
            drawPlantEyes(Offset(center.x - r * .1f, center.y - r * .08f), r * .27f, Color(0xFF49352F))
            drawArc(Color(0xFF70442D), 15f, 150f, false, Offset(center.x - r * .2f, center.y + r * .13f),
                Size(r * .4f, r * .22f), style = Stroke(r * .06f))
            drawArc(Color(0xFFFFE2A2), 200f, 140f, false, Offset(center.x - r * .28f, center.y - r * .9f),
                Size(r * .56f, r * .6f), style = Stroke(r * .09f))
        }
        DefensePlant.GARLIC -> {
            drawLine(Color(0xFF8D785B), at(-.10f, -.63f), at(.10f, -1.02f), r * .13f, StrokeCap.Round)
            drawOval(Color(0xFFAE8769), at(-.87f, -.47f), Size(r * 1.74f, r * 1.29f))
            drawOval(Color(0xFFF0DFC9), at(-.82f, -.50f), Size(r * .73f, r * 1.14f))
            drawOval(Color(0xFFE6CFB3), at(.06f, -.53f), Size(r * .75f, r * 1.17f))
            drawOval(Color(0xFFFFF0D9), at(-.41f, -.72f), Size(r * .82f, r * 1.48f))
            drawPlantEyes(at(0f, -.06f), r * .43f)
            drawArc(Color(0xFF72523F), 190f, 157f, false, at(-.19f, .22f),
                Size(r * .38f, r * .25f), style = Stroke(r * .085f))
        }
        DefensePlant.UMBRELLA -> {
            drawPlantStem(at(0f, .07f), r * .82f)
            val spread = .87f + actionProgress * .24f
            val canopy = Path().apply {
                moveTo(center.x - r * spread, center.y - r * .19f)
                quadraticTo(center.x - r * .73f, center.y - r * .94f, center.x, center.y - r * .93f)
                quadraticTo(center.x + r * .72f, center.y - r * .94f, center.x + r * spread, center.y - r * .19f)
                quadraticTo(center.x + r * .66f, center.y - r * .34f, center.x + r * .41f, center.y - r * .06f)
                quadraticTo(center.x, center.y - r * .32f, center.x - r * .41f, center.y - r * .06f)
                quadraticTo(center.x - r * .66f, center.y - r * .34f, center.x - r * spread, center.y - r * .19f)
                close()
            }
            drawPath(canopy, Color(0xFF36815C))
            drawPath(canopy, Color(0xFF7FC879).copy(alpha = .58f))
            for (side in listOf(-1f, 1f)) {
                drawLine(Color(0xFFC2DC8B), at(0f, -.86f), at(side * .46f, -.19f), r * .09f, StrokeCap.Round)
            }
            drawPlantEyes(at(0f, .28f), r * .43f)
        }
        DefensePlant.MARIGOLD -> {
            drawPlantStem(center, r)
            val head = Offset(center.x, center.y - r * .12f)
            drawPlantFlower(head, r * .88f, 16, Color(0xFFFF9A31), Color(0xFFFFD55A))
            drawCircle(Color(0xFF8B532B), r * .34f, head)
            drawPlantEyes(Offset(head.x, head.y - r * .02f), r * .3f, Color(0xFF513620))
            drawArc(Color(0xFF784A2D), 15f, 150f, false, Offset(head.x - r * .16f, head.y + r * .12f),
                Size(r * .32f, r * .17f), style = Stroke(r * .045f))
        }
        DefensePlant.GATLING -> {
            drawPlantStem(center, r)
            drawPeaHead(at(-.25f, -.20f), r * .65f)
            drawRoundRect(Color(0xFF4F7858), at(.03f, -.61f),
                Size(r * 1.02f, r * .91f), CornerRadius(r * .23f))
            drawRoundRect(Color(0xFF93BD78), at(.55f, -.62f),
                Size(r * .51f, r * .92f), CornerRadius(r * .14f))
            repeat(4) { i ->
                drawCircle(Color(0xFF283D39), r * .097f, at(.68f + (i % 2) * .24f, -.40f + (i / 2) * .31f))
            }
        }
        DefensePlant.TWINSUN -> {
            drawPlantStem(center, r)
            for ((head, petal, core) in listOf(
                Triple(Offset(center.x - r * .42f, center.y - r * .18f), Color(0xFFFFA834), Color(0xFFFFE77B)),
                Triple(Offset(center.x + r * .43f, center.y - r * .18f), Color(0xFFFFCE45), Color(0xFFFFF4B0)))) {
                drawPlantFlower(head, r * .6f, 10, petal, Color(0xFF8C4D2E))
                drawCircle(core, r * .25f, head)
                drawPlantEyes(Offset(head.x, head.y - r * .01f), r * .23f)
            }
        }
        DefensePlant.GLOOM -> {
            drawRoundRect(Color(0xFF655280), at(-.35f, -.02f), Size(r * .70f, r * .83f), CornerRadius(r * .22f))
            drawOval(Color(0xFF3E365B), at(-.96f, -.79f), Size(r * 1.92f, r * 1.18f))
            drawOval(Color(0xFF8770AA), at(-.89f, -.86f), Size(r * 1.78f, r * 1.09f))
            for (i in 0..4) {
                val x = -.78f + .39f * i
                val y = if (i % 2 == 0) -.14f else -.54f
                drawCircle(Color(0xFFAF91C6), r * .205f, at(x, y))
                drawCircle(Color(0xFF392B50), r * .135f, at(x, y))
            }
            drawPlantEyes(at(0f, .35f), r * .42f)
        }
        DefensePlant.CATTAIL -> {
            drawPlantGlyph(DefensePlant.LILYPAD, at(0f, .55f), r * .68f, phase = phase)
            drawLine(Color(0xFF24694B), Offset(center.x, center.y + r * .82f), Offset(center.x, center.y - r * .27f), r * .16f)
            drawLine(Color(0xFF65B872), Offset(center.x, center.y + r * .76f), Offset(center.x, center.y - r * .26f), r * .09f)
            drawPlantLeaf(Offset(center.x, center.y + r * .48f), Offset(center.x - r * .88f, center.y + r * .22f), r * .32f, Color(0xFF4E9E62))
            drawPlantLeaf(Offset(center.x, center.y + r * .56f), Offset(center.x + r * .84f, center.y + r * .29f), r * .3f, Color(0xFF4E9E62))
            val head = Offset(center.x, center.y - r * .57f)
            drawPath(Path().apply {
                moveTo(head.x - r * .5f, head.y + r * .23f)
                lineTo(head.x - r * .63f, head.y - r * .38f); lineTo(head.x - r * .25f, head.y - r * .22f)
                quadraticTo(head.x, head.y - r * .78f, head.x + r * .25f, head.y - r * .22f)
                lineTo(head.x + r * .63f, head.y - r * .38f); lineTo(head.x + r * .5f, head.y + r * .23f)
                quadraticTo(head.x, head.y + r * .52f, head.x - r * .5f, head.y + r * .23f); close()
            }, Color(0xFF7B4E42))
            drawPath(Path().apply {
                moveTo(head.x - r * .4f, head.y + r * .14f)
                quadraticTo(head.x - r * .3f, head.y - r * .4f, head.x, head.y - r * .27f)
                quadraticTo(head.x + r * .35f, head.y - r * .42f, head.x + r * .4f, head.y + r * .14f)
                quadraticTo(head.x, head.y + r * .42f, head.x - r * .4f, head.y + r * .14f); close()
            }, Color(0xFFD49382))
            drawPlantEyes(Offset(head.x, head.y - r * .02f), r * .24f, Color(0xFF553B36))
            drawCircle(Color(0xFF5B413B), r * .065f, Offset(head.x + r * .1f, head.y + r * .2f))
            drawLine(Color(0xFF6F4742), Offset(head.x - r * .1f, head.y + r * .21f), Offset(head.x - r * .42f, head.y + r * .1f), r * .035f)
            drawLine(Color(0xFF6F4742), Offset(head.x + r * .17f, head.y + r * .21f), Offset(head.x + r * .46f, head.y + r * .1f), r * .035f)
        }
        DefensePlant.GOLDMAGNET -> {
            drawRoundRect(Color(0xFFFFD45C), Offset(center.x - r * .72f, center.y - r * .76f), Size(r * .3f, r * 1.38f), androidx.compose.ui.geometry.CornerRadius(r * .1f))
            drawRoundRect(Color(0xFFFFD45C), Offset(center.x + r * .42f, center.y - r * .76f), Size(r * .3f, r * 1.38f), androidx.compose.ui.geometry.CornerRadius(r * .1f))
            drawArc(Color(0xFFFFD45C), 180f, 180f, false, Offset(center.x - r * .72f, center.y - r * .86f), Size(r * 1.44f, r * 1.24f), style = Stroke(r * .28f))
            drawCircle(Color.White, r * .12f, Offset(center.x - r * .5f, center.y - r * .5f))
            drawCircle(Color.White, r * .12f, Offset(center.x + r * .57f, center.y - r * .5f))
            drawCircle(Color(0xFFFFA640), r * .11f, Offset(center.x, center.y + r * .2f))
            drawCircle(Color(0xFFFFF0A1), r * .2f, Offset(center.x, center.y + r * .68f))
            drawCircle(Color(0xFFE3A82A), r * .15f, Offset(center.x, center.y + r * .68f), style = Stroke(r * .04f))
        }
        DefensePlant.SPIKEROCK -> {
            drawPath(Path().apply {
                moveTo(center.x - r, center.y + r * .53f)
                lineTo(center.x - r * .67f, center.y - r * .35f)
                lineTo(center.x - r * .40f, center.y - r * .04f)
                lineTo(center.x - r * .20f, center.y - r * .85f)
                lineTo(center.x + r * .14f, center.y - r * .21f)
                lineTo(center.x + r * .51f, center.y - r * .63f)
                lineTo(center.x + r * .94f, center.y + r * .54f)
                close()
            }, Color(0xFF525E65))
            drawPath(Path().apply {
                moveTo(center.x - r * .64f, center.y - r * .27f)
                lineTo(center.x - r * .29f, center.y + r * .40f)
                lineTo(center.x - r * .87f, center.y + r * .47f)
                close()
            }, Color(0xFF8A9B91))
            drawPath(Path().apply {
                moveTo(center.x - r * .18f, center.y - r * .68f)
                lineTo(center.x + r * .34f, center.y + r * .35f)
                lineTo(center.x - r * .49f, center.y + r * .42f)
                close()
            }, Color(0xFFA8B19B))
            drawLine(Color(0xFFD3BC7B), at(.57f, -.35f), at(.70f, .17f), r * .12f, StrokeCap.Round)
        }
        DefensePlant.COB -> {
            drawRoundRect(Color(0xFF455846), at(-1.03f, .35f), Size(r * 2.06f, r * .46f), CornerRadius(r * .18f))
            for (i in -1..1) drawCircle(Color(0xFF839176), r * .14f, at(i * .58f, .60f))
            drawLine(Color(0xFF855F47), at(-.52f, .43f), at(-.15f, -.27f), r * .25f, StrokeCap.Round)
            drawLine(Color(0xFF855F47), at(.48f, .43f), at(-.15f, -.27f), r * .25f, StrokeCap.Round)
            withTransform({ rotate(-35f, at(-.22f, -.23f)) }) {
                drawRoundRect(Color(0xFF526D51), at(-.80f, -.43f), Size(r * 1.73f, r * .53f), CornerRadius(r * .13f))
                drawLine(Color(0xFF9CB681), at(-.73f, -.36f), at(.87f, -.36f), r * .09f, StrokeCap.Round)
                if (ready) {
                    drawRoundRect(Color(0xFFB67836), at(-.61f, -.78f),
                        Size(r * 1.48f, r * .52f), CornerRadius(r * .23f))
                    drawRoundRect(Color(0xFFFFCE58), at(-.55f, -.77f),
                        Size(r * 1.34f, r * .44f), CornerRadius(r * .20f))
                    repeat(6) { i ->
                        drawCircle(Color(0xFFE3A335), r * .068f, at(-.36f + i * .18f, -.55f))
                    }
                }
            }
            drawCircle(Color(0xFFD9A25E), r * .13f, at(-.21f, -.17f))
        }
        DefensePlant.IMITATER -> {
            drawPath(Path().apply {
                moveTo(center.x - r * .92f, center.y + r * .73f)
                lineTo(center.x - r * .52f, center.y - r * .54f)
                quadraticTo(center.x, center.y - r * 1.22f, center.x + r * .56f, center.y - r * .50f)
                lineTo(center.x + r * .91f, center.y + r * .73f)
                quadraticTo(center.x, center.y + r * .91f, center.x - r * .92f, center.y + r * .73f)
                close()
            }, Color(0xFF746C7A))
            drawOval(Color(0xFFEADDB7), at(-.63f, -.56f), Size(r * 1.26f, r * .99f))
            for (side in listOf(-1f, 1f))
                drawOval(Color(0xFF493D58), at(side * .28f - .11f, -.25f), Size(r * .22f, r * .22f))
            drawArc(Color(0xFF76686E), 12f, 155f, false, at(-.26f, -.07f), Size(r * .52f, r * .30f), style = Stroke(r * .08f))
            drawCircle(Color(0xFFDEAE66), r * .13f, at(.12f, .61f))
        }
        else -> Unit
    }
}
