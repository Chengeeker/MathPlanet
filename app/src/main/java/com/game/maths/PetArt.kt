package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal data class PetPaint(val fur: Color, val shade: Color, val glow: Color)
internal val TrailInk = Color(0xFF194C50)
internal val TrailLeaf = Color(0xFF107467)
internal val TrailBerry = Color(0xFFC42E57)
internal val TrailPaper = Color(0xFFFFFDF2)
internal val TrailMist = Color(0xFFDEF6EA)
internal val TrailCoral = Color(0xFFFF7583)
internal val PetType.paint: PetPaint get() = petPalette[ordinal]
private val petPalette = listOf(
    PetPaint(Color(0xFF4FCBFA), Color(0xFF3277D8), Color(0xFFABF9FF)),
    PetPaint(Color(0xFFFF9355), Color(0xFFE04D43), Color(0xFFFFE56C)),
    PetPaint(Color(0xFF83DD76), Color(0xFF279C80), Color(0xFFEEFB90)),
    PetPaint(Color(0xFFE9B075), Color(0xFFAC5D52), Color(0xFFFFEAC3)),
    PetPaint(Color(0xFFAC96FF), Color(0xFF6345A8), Color(0xFFFFE363)),
    PetPaint(Color(0xFF63DFCB), Color(0xFF3878AC), Color(0xFFD1FFFB))
)

@Composable
internal fun PetEmblem(modifier: Modifier) {
    Canvas(modifier) {
        drawPet(PetRoster.all[35], 2, center, size.minDimension)
    }
}

internal fun DrawScope.drawPet(
    species: PetSpecies, form: Int, point: Offset, diameter: Float,
    facingLeft: Boolean = false, swing: Float = 0f, blink: Boolean = false,
    pose: PetPose = PetPose(reach = swing, blink = blink)
) {
    if (diameter <= 0) return
    val rig = PetRig(species, form, pose)
    val k = diameter * rig.scale
    withTransform({
        translate(point.x, point.y)
        scale(if (facingLeft) -k else k, k, Offset.Zero)
    }) { PetPainter(this, rig).paint() }
}

/** The journey is a bird's-eye field guide. Battle uses the same habitat at eye level. */
private data class PetTerrain(val turf: Color, val shade: Color, val canopy: Color, val glint: Color)
private val petTerrain = listOf(
    PetTerrain(Color(0xFFC4E983), Color(0xFF64BE88), Color(0xFF278964), Color(0xFFE4F696)),
    PetTerrain(Color(0xFFFFE4A1), Color(0xFF7BD4BD), Color(0xFF268C89), Color(0xFFFDFABC)),
    PetTerrain(Color(0xFFFFBA80), Color(0xFFBA6060), Color(0xFF834C57), Color(0xFFFFDF71)),
    PetTerrain(Color(0xFFD7CBFF), Color(0xFF8C86C7), Color(0xFF5D65A3), Color(0xFFBFFAFF)),
    PetTerrain(Color(0xFF88A9DC), Color(0xFF385B95), Color(0xFF244E83), Color(0xFFADF1FF)),
    PetTerrain(Color(0xFFEFCDDF), Color(0xFF9190D6), Color(0xFF6865B4), Color(0xFFFFEEB9))
)

internal fun DrawScope.petPaw(p: Offset, r: Float, color: Color) {
    drawOval(color, p + Offset(-.63f * r, -.1f * r), Size(1.26f * r, .93f * r))
    for (i in -1..1) drawCircle(color, .27f * r, p + Offset(i * .58f * r, if (i == 0) -.68f * r else -.39f * r))
}

internal fun DrawScope.petTrailMap(
    biome: Int, stops: List<Pair<Float, Float>>, cleared: List<PetStop>, rare: Boolean, small: Boolean
) {
    if (size.minDimension <= 0f) return
    val terrain = petTerrain[biome]
    val u = size.minDimension
    val w = size.width
    val h = size.height
    fun point(x: Float, y: Float) = Offset(x * w, y * h)
    drawRect(Brush.linearGradient(listOf(terrain.turf, terrain.shade), Offset.Zero, point(.38f, 1f)))
    val grove = TrailPainter(this, terrain)
    // Broad patches and small clustered flowers break up the ground without
    // competing with the five touch targets. No random state is consumed.
    repeat(20) { i ->
        val p = point((i * 41 % 103) * .01f, (i * 67 % 101) * .01f)
        drawOval(terrain.glint.copy(.19f), p - Offset(.09f * u, .035f * u), Size(.18f * u, .075f * u))
    }
    repeat(56) { i ->
        val p = point((i * 43 % 101) * .01f, (i * 31 % 103) * .01f)
        val r = u * (.003f + (i % 3) * .001f)
        if (i % 3 == 0) {
            drawCircle(if (i % 2 == 0) TrailPaper else Color(0xFFFF9183), r * 1.6f, p)
            drawCircle(StarGold, r * .78f, p)
            drawCircle(TrailPaper, r, p + Offset(-r * 2.5f, r * 1.35f))
        } else {
            drawLine(terrain.canopy.copy(.40f), p, p - Offset(r, r * 1.3f), r, StrokeCap.Round)
            drawLine(terrain.canopy.copy(.40f), p, p + Offset(r, -r * 2f), r, StrokeCap.Round)
        }
    }
    val river = Path().apply {
        moveTo(w * .62f, -u * .15f)
        cubicTo(w * .89f, h * .07f, w * .67f, h * .18f, w * .707f, h * .45f)
        cubicTo(w * .76f, h * .73f, w * .62f, h * .80f, w * .79f, h * 1.15f)
    }
    val lava = biome == 2
    val span = u * .080f
    drawPath(river, terrain.canopy.copy(.66f), style = Stroke(span * 1.48f))
    drawPath(river, Color(0xFFFFE8B4), style = Stroke(span * 1.32f))
    drawPath(river, if (lava) Color(0xFFFF8147) else Color(0xFF4EB8C3), style = Stroke(span))
    drawPath(river, if (lava) StarGold else Color(0xFF67DADB), style = Stroke(span * .76f))
    for (p in listOf(point(.747f, .10f), point(.712f, .47f), point(.713f, .533f), point(.702f, .69f))) {
        drawLine(TrailPaper.copy(.9f), p - Offset(.018f * u, 0f), p + Offset(.007f * u, 0f), .005f * u, StrokeCap.Round)
        drawCircle(TrailPaper.copy(.76f), .004f * u, p + Offset(.01f * u, .016f * u))
    }
    // Paired trees along the edges frame the paths. In other habitats the
    // same silhouettes turn into coral, magma cones, crystals and thunderheads.
    for ((x, y) in listOf(.04f to .093f, .35f to .16f, .53f to .053f, .87f to .14f,
        .96f to .25f, .057f to .56f, .33f to .92f, .61f to .97f, .92f to .88f, .81f to .95f)) {
        val p = point(x, y)
        grove.plant(biome, p.x + .051f * u, p.y + .015f * u, u * .038f)
        grove.plant(biome, p.x, p.y, u * .060f)
    }
    if (small) return
    val camp = point(.342f, .5f)
    val nodes = stops.map { point(it.first, it.second) }
    fun trail(a: Offset, b: Offset, bend: Offset, visited: Boolean, bridge: Boolean = false) {
        val mid = (a + b) * .5f + bend
        val path = Path().apply {
            moveTo(a.x, a.y)
            quadraticTo(mid.x, mid.y, b.x, b.y)
        }
        val width = .054f * u
        drawPath(path, Color(0x996B7546), style = Stroke(width * 1.22f, cap = StrokeCap.Round))
        drawPath(path, if (visited) Color(0xFFFFC980) else Color(0xFFFEEDB7),
            style = Stroke(width, cap = StrokeCap.Round))
        val angle = atan2(b.y - a.y, b.x - a.x) * 180f / PI.toFloat()
        if (bridge) {
            val pivot = (a + b) * .5f + bend * .5f
            rotate(angle, pivot) { grove.bridge(pivot, u * .158f, width * 1.65f) }
        }
        for (i in 2..6) {
            if (bridge && i in 3..5) continue
            val t = i / 8f
            val p = a * ((1f - t) * (1f - t)) + mid * (2f * (1f - t) * t) + b * (t * t)
            rotate(angle + 90f, p) {
                petPaw(p + Offset(width * (if (i % 2 == 0) -.12f else .12f), 0f),
                    width * .21f, if (visited) TrailBerry else Color(0xFFB78956))
            }
        }
    }
    for (i in 0..3) {
        val bend = Offset(u * (if (i < 2) -.06f else .065f), u * (if (i % 2 == 0) .055f else -.06f))
        trail(camp, nodes[i], bend, PetStop.entries[i] in cleared)
    }
    trail(nodes[2], nodes[4], Offset(u * .025f, -u * .061f), PetStop.GATE in cleared, true)
    if (rare) trail(nodes[3], nodes[4], Offset(u * .03f, u * .055f), PetStop.DEN in cleared, true)
    grove.camp(camp, u * .055f)
}

private class TrailPainter(scope: DrawScope, val terrain: PetTerrain) : GardenArt(scope) {
    fun plant(biome: Int, x: Float, y: Float, r: Float) {
        oval(terrain.canopy.copy(.32f), x, y + .03f * r, r, .33f * r)
        when (biome) {
            0 -> {
                line(Color(0xFF81593F), x, y - .06f * r, x, y - r, r * .31f)
                for (i in -1..1) {
                    val xx = x + r * i * .36f
                    val yy = y - r * (if (i == 0) 1.12f else .73f)
                    dot(terrain.canopy, xx, yy, r * .53f)
                    dot(if (i == 1) Color(0xFF69BC56) else Color(0xFF90D463), xx, yy - .14f * r, r * .49f)
                    oval(terrain.glint, xx - .16f * r, yy - .44f * r, .14f * r, .075f * r)
                }
                dot(Color(0xFFFC7365), x - .37f * r, y - .95f * r, r * .105f)
            }
            1 -> for (i in -1..1) {
                val p = x + i * r * .49f
                val top = y - (if (i == 0) 1.4f else 1f) * r
                line(Color(0xFFE06A66), x, y, p, top, .31f * r)
                line(Color(0xFFE06A66), p - r * .23f, top, p, top + .3f * r, .16f * r)
                dot(Color(0xFFFFB182), p, top, r * .16f)
            }
            2, 3 -> {
                poly(terrain.canopy, x - r, y, x - r * .36f, y - 1.2f * r, x, y - 1.6f * r,
                    x + .38f * r, y - r * 1.17f, x + r, y)
                poly(terrain.glint, x - .36f * r, y - 1.2f * r, x, y - 1.6f * r,
                    x + .38f * r, y - r * 1.17f, x + r * .21f, y - .62f * r)
                poly(terrain.shade, x, y, x + .38f * r, y - r * 1.17f, x + r, y)
            }
            else -> {
                for (i in -1..1) {
                    val xx = x + i * r * .55f
                    val yy = y - (if (i == 0) r else r * .54f)
                    dot(terrain.canopy, xx, yy, .61f * r)
                    dot(terrain.glint, xx, yy - .19f * r, .56f * r)
                }
                if (biome == 4) poly(gold, x - r * .1f, y - .6f * r, x - r * .35f, y + .09f * r,
                    x, y - r * .05f, x - .11f * r, y + .37f * r, x + .38f * r, y - .39f * r, x, y - .3f * r)
            }
        }
    }

    fun camp(p: Offset, r: Float) {
        val x = p.x
        val y = p.y
        oval(Color(0xFFAC8750), x, y + r * .47f, r, .43f * r)
        oval(cream, x, y + r * .32f, r, .41f * r)
        line(TrailInk, x - .08f * r, y - .49f * r, x - .08f * r, y - 1.43f * r, .09f * r)
        poly(TrailBerry, x, y - 1.4f * r, x + .7f * r, y - 1.23f * r, x, y - 1.02f * r)
        poly(TrailCoral, x - .94f * r, y + .4f * r, x - .08f * r, y - .79f * r, x + .4f * r,
            y - .68f * r, x + .91f * r, y + .32f * r, x + .55f * r, y + .54f * r, edge = .08f * r)
        poly(cream, x - .9f * r, y + .39f * r, x - .08f * r, y - .73f * r, x + .53f * r, y + .5f * r)
        poly(TrailInk, x - .58f * r, y + .4f * r, x - .1f * r, y - .35f * r, x + .17f * r, y + .49f * r)
    }

    fun bridge(p: Offset, w: Float, h: Float) {
        val x = p.x - w / 2
        val y = p.y - h / 2
        box(Color(0xFF805245), x, y, w, h, .09f * h)
        repeat(6) { i ->
            box(if (i % 2 == 0) Color(0xFFF4AD65) else Color(0xFFFFCD83),
                x + (i + .1f) * w / 6, y + .05f * h, w * .14f, h * .9f, h * .06f)
        }
        for (d in 0..1) {
            val yy = y + h * d
            line(Color(0xFF8E5C3C), x, yy, x + w, yy, h * .11f)
            dot(cream, x, yy, h * .10f, h * .05f)
            dot(cream, x + w, yy, h * .10f, h * .05f)
        }
    }
}

/** The earth lip and flower tufts ground each creature on its own grass platform. */
internal fun DrawScope.petPlatform(p: Offset, d: Float, biome: Int, chosen: Boolean = false, locked: Boolean = false) {
    if (d <= 0f) return
    val grass = petTerrain[biome]
    val x = p.x
    val y = p.y + d * .344f
    fun pad(offset: Float, width: Float, height: Float, color: Color) {
        drawOval(color, Offset(x - width * d, y + d * (offset - height)), Size(2 * width * d, 2 * height * d))
    }
    pad(.035f, .525f, .105f, TrailInk.copy(.32f))
    pad(.012f, .50f, .119f, if (chosen) TrailBerry else Color(0xFF885B44))
    pad(-.005f, .49f, .123f, Color(0xFFC48656))
    pad(-.031f, .496f, .126f, if (chosen) TrailBerry else grass.canopy)
    pad(-.047f, .477f, .118f, if (locked) Color(0xFF91BCB0) else grass.turf)
    pad(-.041f, .407f, .098f, if (locked) Color(0xFFBCD3CE) else grass.glint)
    for (side in -1..1 step 2) {
        val from = Offset(x + side * d * .416f, y - d * .05f)
        for (i in -1..1) drawLine(grass.canopy, from, from + Offset(i * d * .039f, -d * (if (i == 0) .091f else .053f)),
            .014f * d, StrokeCap.Round)
        drawCircle(if (chosen) TrailBerry else TrailPaper, .023f * d, from + Offset(0f, -.085f * d))
        drawCircle(StarGold, .011f * d, from + Offset(0f, -.085f * d))
    }
}

private data class PetHorizon(val sky: Color, val haze: Color, val far: Color, val grass: Color)
private val horizons = listOf(
    PetHorizon(Color(0xFF6FD2F6), Color(0xFFF7F3BB), Color(0xFF69B798), Color(0xFF6EBE72)),
    PetHorizon(Color(0xFF72CEFF), Color(0xFFD2FCFF), Color(0xFF51B6BE), Color(0xFF219AAE)),
    PetHorizon(Color(0xFFE96977), Color(0xFFFFE1A2), Color(0xFFAC6371), Color(0xFF854F59)),
    PetHorizon(Color(0xFF675DB7), Color(0xFFF4CBFF), Color(0xFF9182C8), Color(0xFF65599D)),
    PetHorizon(Color(0xFF373674), Color(0xFF9BCBFF), Color(0xFF6183C3), Color(0xFF345281)),
    PetHorizon(Color(0xFF444694), Color(0xFFFFC9C0), Color(0xFFA485C9), Color(0xFF8680CA))
)

// The rolling meadow extends past the horizon panel. Keep it off the type labels below.
internal fun DrawScope.petLandscape(biome: Int) = clipRect {
    val (sky, haze, far, grass) = horizons[biome]
    val w = size.width
    val h = size.height
    val d = size.minDimension
    drawRect(Brush.verticalGradient(listOf(sky, haze), endY = h * .72f))
    val sun = Offset(w * .72f, h * .21f)
    drawCircle(haze.copy(.32f), d * .155f, sun)
    drawCircle(Color(0xFFFFF4BF), d * .116f, sun)
    if (biome >= 3) drawCircle(sky, d * .09f, sun - Offset(.041f * d, .036f * d))
    repeat(if (biome >= 3) 32 else 11) { i ->
        val p = Offset(((i * 71 + 7) % 101) * .01f * w, ((i * 23 + 6) % 48) * .009f * h)
        drawCircle(Color.White.copy(.7f), (.003f + .001f * (i % 4)) * d, p)
    }
    for (i in 0..5) {
        val x = i * w * .22f
        val rise = (if (i % 2 == 0) .49f else .34f) * h
        val path = Path().apply {
            moveTo(x - w * .21f, h * .75f)
            if (biome == 2 || biome == 3) {
                lineTo(x - d * .05f, rise)
                lineTo(x + d * .055f, rise)
            } else quadraticTo(x, rise * .55f, x + w * .21f, h * .78f)
            lineTo(x + w * .21f, h * .78f)
            close()
        }
        drawPath(path, if (i % 2 == 0) far else far.copy(.68f))
        if (biome == 2) {
            drawLine(StarGold, Offset(x - d * .05f, rise), Offset(x + d * .05f, rise), d * .02f)
            drawLine(StarGold, Offset(x, rise), Offset(x + d * .025f, rise + .1f * h), d * .018f)
        }
    }
    if (biome == 0) {
        val forest = TrailPainter(this, petTerrain[0])
        for ((x, y) in listOf(.12f to .18f, .44f to .27f, .9f to .19f)) {
            val cloud = Offset(x * w, y * h)
            drawOval(TrailPaper.copy(.8f), cloud - Offset(.12f * d, .025f * d), Size(.24f * d, .05f * d))
            drawCircle(TrailPaper.copy(.8f), .043f * d, cloud - Offset(.04f * d, .025f * d))
            drawCircle(TrailPaper.copy(.8f), .060f * d, cloud + Offset(.024f * d, -.036f * d))
        }
        repeat(12) { i ->
            val r = d * (.055f + i * 7 % 5 * .009f)
            forest.plant(0, i * w / 11f, h * (.694f + .015f * (i % 3)), r)
        }
        for (i in 0..1) forest.plant(0, w * i, h * .78f, d * .222f)
    }
    for (i in 0..8) {
        val x = i * w / 8
        val y = (.615f + .025f * ((5 * i) % 3)) * h
        if (biome == 3) {
            val crystal = Path().apply {
                moveTo(x - d * .04f, y + h * .18f)
                lineTo(x - d * .06f, y)
                lineTo(x - d * .018f, y - h * .14f)
                lineTo(x + d * .06f, y + h * .015f)
                lineTo(x + d * .04f, y + h * .18f)
                close()
            }
            drawPath(crystal, Color(0xCC73EDFF))
            drawPath(crystal, Color(0xCCCFFFFF), style = Stroke(.009f * d))
        }
        if (biome == 1 || biome > 3) {
            val r = d * .115f
            val tint = Color.White.copy(if (biome == 4) .38f else .64f)
            drawCircle(tint, r, Offset(x, y))
            drawCircle(tint, r * .7f, Offset(x + r * .84f, y + .05f * d))
        }
    }
    drawRect(Brush.verticalGradient(listOf(grass, far), startY = h * .72f),
        Offset(0f, h * .72f), Size(w, h * .28f))
    if (biome == 0) {
        drawOval(Color(0xFF95D669), Offset(-.14f * w, .676f * h), Size(1.28f * w, .42f * h))
        repeat(16) { i ->
            val x = i * w / 15
            val y = h * (.76f + i * 13 % 9 * .02f)
            val p = Offset(x, y)
            val length = d * (if (i % 3 == 0) .035f else .022f)
            for (j in -1..1) {
                drawLine(grass, p, p + Offset(j * length * .62f, -length), .009f * d, StrokeCap.Round)
            }
            drawCircle(if (i % 3 == 0) TrailCoral else TrailPaper, length * .4f, p - Offset(0f, length))
            drawCircle(StarGold, length * .2f, p - Offset(0f, length))
        }
    }
    for (i in 0..22) {
        val x = ((i * 73) % 101) * .01f * w
        val y = (.74f + ((i * 7) % 26) * .01f) * h
        val r = d * .009f
        drawOval(haze.copy(.5f), Offset(x, y), Size(r * (3 + i % 8), r))
    }
}

internal fun DrawScope.petSpark(pos: Offset, radius: Float, color: Color) {
    val p = Path()
    repeat(10) { i ->
        val a = i * PI / 5 - PI / 2
        val r = if (i % 2 == 0) radius else radius * .46f
        val x = pos.x + cos(a).toFloat() * r
        val y = pos.y + sin(a).toFloat() * r
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
    drawPath(p, SpaceInk, style = Stroke(radius * .12f))
}
