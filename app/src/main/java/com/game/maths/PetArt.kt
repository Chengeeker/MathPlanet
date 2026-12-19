package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class PetPaint(val fur: Color, val shade: Color, val glow: Color)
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
    facingLeft: Boolean = false, hurt: Boolean = false, swing: Float = 0f
) {
    if (diameter <= 0) return
    val k = diameter * (if (form == 0) .0090f else .0095f)
    withTransform({
        translate(point.x, point.y)
        scale(if (facingLeft) -k else k, k, Offset.Zero)
    }) { PetPainter(this, species, form, hurt, swing).paint() }
}

/** Both the route portraits and the duels use the same articulated shapes.
 * The local origin is at the shoulders. Only the ears, fins, tail and head swing. */
private class PetPainter(
    scope: DrawScope,
    val pet: PetSpecies,
    val form: Int,
    val hurt: Boolean,
    val swing: Float
) : GardenArt(scope) {
    val fur = pet.type.paint.fur
    val shade = pet.type.paint.shade
    val glow = pet.type.paint.glow
    val shape = pet.shape
    val blush = Color(0xFFF8847F)
    val badge = listOf(
        Color(0xFFE55B49), Color(0xFF7BBD3B), Color(0xFF5C97FF),
        Color(0xFFFFA326), Color(0xFF9F7DFF), Color(0xFFF371B3)
    )[pet.gift.ordinal]
    val stroke = 2.6f

    private fun tuft(color: Color, x: Float, y: Float, dx: Float, dy: Float, width: Float) {
        val curve = Path().apply {
            moveTo(x, y)
            val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(.1f)
            val nx = -dy * width / length
            val ny = dx * width / length
            quadraticTo(x + dx * .28f + nx, y + dy * .28f + ny, x + dx, y + dy)
            quadraticTo(x + dx * .66f - nx, y + dy * .66f - ny, x, y)
            close()
        }
        scope.drawPath(curve, color)
        scope.drawPath(curve, ink, style = Stroke(2f))
    }

    fun paint() {
        oval(ink.copy(.21f), -1f, 40f, 32f, 5f)
        if (form == 2) {
            for (side in -1..1 step 2) {
                val x = side * 34f
                poly(glow, x, -31f, x + 2f, -25f, x + 6f, -23f, x + 2f, -21f,
                    x, -16f, x - 2f, -21f, x - 6f, -23f, x - 2f, -25f, edge = 1.3f)
            }
        }
        val little = form == 0
        scope.rotate(swing * 11f, Offset(-10f, 20f)) {
            when (shape) {
                PetFigure.PUP -> {
                    tuft(shade, -10f, 26f, -36f, -33f, 28f)
                    tuft(cream, -31f, 13f, -15f, -20f, 16f)
                }
                PetFigure.SEAL -> {
                    tuft(shade, -9f, 28f, -40f, -7f, 15f)
                    tuft(fur, -27f, 26f, -9f, -23f, 14f)
                }
                PetFigure.CAT -> {
                    arc(ink, -24f, 11f, 16f, 18f, 64f, 178f, 12f)
                    arc(shade, -24f, 11f, 16f, 18f, 64f, 178f, 7f)
                    dot(glow, -32f, -5f, 5f, 2f)
                }
                PetFigure.TURTLE -> {
                    oval(shade, -12f, 14f, 25f, 22f, stroke)
                    for (i in 0..2) {
                        poly(glow, -33f + i * 11, 12f, -29f + i * 11, 1f,
                            -23f + i * 11, 11f, -27f + i * 11, 20f, edge = 1.7f)
                    }
                }
                PetFigure.DRAGON, PetFigure.MOTH -> wingPair()
                else -> dot(glow, -21f, 21f, 9f, 2.3f)
            }
        }
        val round = shape == PetFigure.BEAR || shape == PetFigure.OWL
        if (shape == PetFigure.CRAB) {
            for (s in -1..1 step 2) {
                for (i in 0..2) {
                    line(ink, s * 12f, 20f, s * (27f + 4f * i), 39f - 6f * i, 6f)
                    line(shade, s * 12f, 20f, s * (27f + 4f * i), 39f - 6f * i, 2.5f)
                }
                scope.rotate(s * (swing * 22f - 9f), Offset(s * 22f, 14f)) {
                    line(ink, s * 16f, 18f, s * 36f, 8f, 9f)
                    line(shade, s * 16f, 18f, s * 36f, 8f, 4f)
                    poly(fur, s * 29f, 5f, s * 31f, -14f, s * 37f, -5f, s * 44f,
                        -15f, s * 47f, 0f, s * 42f, 11f, s * 34f, 11f, edge = stroke)
                    dot(glow, s * 38f, 2f, 3f)
                }
            }
        } else if (shape != PetFigure.SEAL) {
            for (s in -1..1 step 2) {
                oval(if (shape == PetFigure.FINCH || shape == PetFigure.OWL) gold else shade,
                    s * 12f + 1f, 34f - s * swing * 2f, 9f, 6.6f, stroke)
            }
        }
        oval(shade, -1f, 17f, if (round) 24f else 21f, if (little) 18f else 20f, stroke)
        oval(fur, 1f, 14f, 19f, 16f)
        oval(cream, 3f, 20f, 14.5f, 13f)
        if (shape != PetFigure.CRAB) {
            for (s in -1..1 step 2) {
                val wing = shape == PetFigure.FINCH || shape == PetFigure.OWL || shape == PetFigure.SEAL
                scope.rotate(-s * (32f + swing * 32), Offset(s * 15f, 9f)) {
                    oval(fur, s * 17f, 15f, 6.8f, if (wing) 16f else 10f, stroke)
                    oval(glow, s * 17f, if (wing) 24f else 21f, 4f, 3f)
                }
            }
        }
        if (!little) {
            arc(ink, 1f, 9f, 19f, 9f, 12f, 160f, 8f)
            arc(badge, 1f, 9f, 19f, 9f, 12f, 160f, 5f)
            poly(gold, 4f, 13f, 11f, 21f, 4f, 29f, -3f, 21f, edge = 2f)
            dot(cream, 4f, 20f, 2.5f)
        }
        scope.withTransform({
            translate(if (hurt) -2f else 3f, if (little) -5f else -7f)
            rotate(if (hurt) -13f else swing * 6f, Offset.Zero)
        }) {
            val width = when (shape) {
                PetFigure.CRAB -> 25f
                PetFigure.MOTH, PetFigure.DRAGON -> 21f
                PetFigure.TURTLE -> 23f
                else -> if (little) 27f else 24f
            }
            ears()
            oval(shade, 0f, 0f, width, 21f, stroke)
            oval(fur, 1.5f, -2f, width - 3f, 17.5f)
            oval(glow, -6f, -15f, 7f, 2.4f)
            if (shape == PetFigure.OWL) {
                oval(cream, -7f, 1f, 11f, 13f)
                oval(cream, 11f, 1f, 11f, 13f)
            } else {
                oval(cream, 3f, 9f, 15f, 9f)
            }
            for (s in -1..1 step 2) {
                val eyeX = s * 10f + 3f
                if (hurt) {
                    line(ink, eyeX - 4f * s, 1f, eyeX + 3f * s, -3f, 2.8f)
                    line(ink, eyeX - 4f * s, 1f, eyeX + 3f * s, 4f, 2.8f)
                } else {
                    val owl = shape == PetFigure.OWL
                    oval(ink, eyeX, 0f, if (owl) 6f else 4f, if (owl) 8f else 6f)
                    oval(shade, eyeX, 3f, if (owl) 4f else 2.5f, 1.7f)
                    dot(Color.White, eyeX + .9f, -2.2f, 1.65f)
                }
                oval(blush, s * 14f + 2f, 6f, 3f, 1.55f)
                if (shape == PetFigure.CAT || shape == PetFigure.SEAL) {
                    line(ink, s * 14f + 3f, 8f, s * 28f + 3f, 6f, 1.7f)
                    line(ink, s * 14f + 3f, 10f, s * 26f + 3f, 13f, 1.7f)
                }
            }
            if (shape == PetFigure.FINCH || shape == PetFigure.OWL) {
                poly(gold, -2f, 6f, 4f, 3f, 12f, 7f, 4f, 13f, edge = 1.8f)
            } else {
                oval(ink, 4f, 6f, 3f, 1.9f)
                arc(ink, 4f, 8f, 5f, 4f, 15f, 150f, 1.9f)
            }
            crest()
        }
    }

    private fun wingPair() {
        for (s in -1..1 step 2) {
            scope.rotate(s * swing * 16f, Offset(s * 15f, 5f)) {
                if (shape == PetFigure.MOTH) {
                    oval(shade, s * 31f, 18f, 14f, 13f, stroke)
                    dot(glow, s * 34f, 20f, 6.5f, 1.7f)
                    tuft(fur, s * 15f, 13f, s * 31f, -47f, 30f)
                    tuft(glow, s * 26f, 0f, s * 12f, -23f, 10f)
                } else {
                    poly(shade, s * 10f, 8f, s * 37f, -17f, s * 47f, -18f,
                        s * 41f, -2f, s * 47f, 10f, s * 35f, 11f, s * 32f,
                        23f, s * 14f, 18f, edge = stroke)
                    line(fur, s * 16f, 11f, s * 36f, -7f, 3.5f)
                    line(fur, s * 17f, 11f, s * 36f, 7f, 3.5f)
                }
            }
        }
    }

    private fun ears() {
        for (s in -1..1 step 2) {
            when (shape) {
                PetFigure.HARE -> scope.rotate(s * (13f + swing * 18f), Offset(11f * s, -17f)) {
                    oval(fur, 11f * s, -24f, 8f, 18f, stroke)
                    oval(blush, 11f * s, -26f, 4f, 12f)
                }
                PetFigure.BEAR -> {
                    dot(shade, s * 19f, -15f, 11f, stroke)
                    dot(glow, s * 19f, -15f, 6.5f)
                }
                PetFigure.DEER -> {
                    tuft(fur, s * 13f, -8f, s * 20f, -11f, 10f)
                    val branch = 27f + form * 4f
                    line(ink, s * 10f, -13f, s * 17f, -branch, 8f)
                    line(gold, s * 10f, -13f, s * 17f, -branch, 4f)
                    if (form > 0) {
                        line(ink, s * 14f, -23f, s * 26f, -31f, 7f)
                        line(gold, s * 14f, -23f, s * 26f, -31f, 3.5f)
                    }
                    dot(glow, s * 17f, -branch, 3.2f, 1.5f)
                }
                PetFigure.CAT, PetFigure.PUP -> {
                    val x = if (shape == PetFigure.PUP) 29f else 22f
                    poly(shade, s * 4f, -18f, s * x, -32f, s * 22f, -5f, edge = stroke)
                    poly(blush, s * 9f, -17f, s * (x - 3f), -26f, s * 20f, -10f)
                }
                PetFigure.OWL -> tuft(shade, s * 9f, -15f, s * 17f, -11f, 14f)
                PetFigure.DRAGON -> {
                    tuft(glow, s * 9f, -12f, s * 10f, -23f, 10f)
                    poly(fur, s * 20f, -8f, s * 30f, -14f, s * 27f, 3f,
                        s * 30f, 6f, s * 17f, 7f, edge = 2f)
                }
                PetFigure.MOTH, PetFigure.CRAB -> {
                    line(ink, s * 10f, -11f, s * 16f, -28f, 2.5f)
                    dot(gold, s * 16f, -28f, 4f, 2f)
                }
                PetFigure.SEAL, PetFigure.FINCH, PetFigure.TURTLE ->
                    tuft(glow, s * 3f, -16f, s * 11f, -12f, 8f)
            }
        }
    }

    private fun crest() {
        if (form == 2) {
            poly(gold, -12f, -16f, -14f, -27f, -6f, -23f, 0f, -33f,
                6f, -23f, 14f, -27f, 12f, -16f, 0f, -11f, edge = 2f)
            dot(badge, 0f, -20f, 4f, 1.5f)
        } else if (form == 1) {
            tuft(shade, -1f, -13f, -8f, -14f, 9f)
            tuft(glow, 1f, -13f, 5f, -18f, 10f)
        }
        when (pet.type) {
            PetType.STORM -> poly(glow, 2f, -13f, 7f, -13f, 3f, -8f, 7f, -8f, 0f, -2f, 2f, -7f, -1f, -7f)
            PetType.CINDER -> tuft(glow, 2f, -5f, 0f, -9f, 5f)
            PetType.GROVE -> tuft(glow, 0f, -6f, 7f, -6f, 5f)
            PetType.CLIFF -> poly(glow, 2f, -13f, 7f, -9f, 2f, -5f, -3f, -9f, edge = 1.4f)
            PetType.BREEZE -> arc(cream, 2f, -10f, 5f, 3f, 18f, 144f, 2.5f)
            PetType.TIDE -> dot(glow, 2f, -9f, 3.6f, 1.3f)
        }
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

internal fun DrawScope.petLandscape(biome: Int) {
    val (sky, haze, far, grass) = horizons[biome]
    val w = size.width
    val h = size.height
    val d = size.minDimension
    drawRect(Brush.verticalGradient(listOf(sky, haze), endY = h * .72f))
    val sun = Offset(w * .72f, h * .21f)
    drawCircle(haze.copy(.32f), d * .155f, sun)
    drawCircle(Color(0xFFFFF4BF), d * .116f, sun)
    if (biome >= 3) drawCircle(sky, d * .09f, sun - Offset(.041f * d, .036f * d))
    repeat(32) { i ->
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
    for (i in 0..8) {
        val x = i * w / 8
        val y = (.615f + .025f * ((5 * i) % 3)) * h
        if (biome == 0) {
            drawLine(far, Offset(x, y), Offset(x, y + h * .18f), .025f * d)
            drawCircle(grass, .085f * d, Offset(x, y - h * .04f))
            drawCircle(Color(0xFFAEDE71), .06f * d, Offset(x - .012f * d, y - h * .08f))
        }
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
