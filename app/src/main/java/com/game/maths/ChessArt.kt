package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

internal val ChessClan.tint: Color get() = when (this) {
    ChessClan.GROVE -> Color(0xFF9AE4A7)
    ChessClan.SUN -> Color(0xFFFFAB77)
    ChessClan.TIDE -> Color(0xFF7FE6FF)
    ChessClan.SKY -> Color(0xFFDCC0FF)
    ChessClan.ROYAL -> StarGold
}

@Composable
internal fun ChessEmblem(modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension
        drawOval(SpaceInk.copy(alpha = .17f), center - Offset(.4f * u, -.28f * u),
            androidx.compose.ui.geometry.Size(.8f * u, .17f * u))
        drawChessBeast(ChessBeast.FOX, center, u)
    }
}

/** A turned wooden base: the lower enamel ring indicates the team; the shop uses clan colours. */
internal fun DrawScope.drawChessStand(at: Offset, u: Float, band: Color, rank: Int = 1) {
    val oak = Color(0xFF512C20)
    fun tier(colour: Color, y: Float, half: Float, radius: Float) {
        drawOval(colour, at + Offset(-half, y - radius) * u, Size(2 * half * u, 2 * radius * u))
    }
    tier(oak.copy(.25f), .354f, .39f, .091f)
    tier(oak, .32f, .366f, .114f)
    tier(band, .305f, .341f, .104f)
    tier(oak, .267f, .36f, .108f)
    tier(Color(0xFFFFD882), .257f, .345f, .102f)
    tier(Color(0xFFBA6E35), .255f, .302f, .074f)
    if (rank > 1) {
        // Carved wing tips distinguish a promoted piece even while life bars
        // replace the stars. A three-star base has a second pair of feathers.
        for (i in -1..1 step 2) for (j in 0 until rank - 1) {
            val from = at + Offset(.265f * i, .29f) * u
            val tip = at + Offset((.414f - j * .057f) * i, .196f - j * .103f) * u
            drawLine(oak, from, tip, .086f * u, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(StarGold, from, tip, .051f * u, androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(Color(0xFFFFEEAE), .019f * u, tip)
        }
    }
}

/** Raised moulding around the shelf, with a lip below the price list. */
internal fun DrawScope.drawChessShelf(selected: Boolean, dark: Boolean = false) {
    val rail = (size.minDimension * .048f).coerceAtMost(6f * density)
    val wood = Color(0xFF6F391D)
    val bronze = Color(0xFFCD8340)
    val edge = if (selected) Color(0xFFFFDF75) else Color(0xFFEDB976)
    val (a, b) = when {
        dark -> Color(0xFF814830) to Color(0xFF512C1D)
        selected -> Color(0xFFFFE384) to Color(0xFFFFB741)
        else -> Color(0xFFFFF0CF) to Color(0xFFEEC383)
    }
    drawRect(Brush.verticalGradient(listOf(edge, bronze, wood)))
    val start = Offset(rail * .85f, rail * .9f)
    val inside = Size(size.width - rail * 1.7f, size.height - rail * 2.25f)
    drawRoundRect(wood, start - Offset(0f, rail * .28f), inside, CornerRadius(rail * 1.45f))
    drawRoundRect(Brush.verticalGradient(listOf(a, b)), start, inside, CornerRadius(rail * 1.45f))
    drawLine(edge, Offset(rail, size.height - rail), Offset(size.width - rail, size.height - rail), rail * .47f)
    for (x in listOf(rail * .54f, size.width - rail * .54f)) {
        val h = size.height * .46f
        drawCircle(wood, rail * .45f, Offset(x, h))
        drawCircle(edge, rail * .31f, Offset(x, h - rail * .05f))
    }
}

internal fun DrawScope.drawChessStock(
    beast: ChessBeast, active: Boolean, affordable: Boolean, reveal: Float = 1f
) {
    val unit = size.minDimension
    val brass = Color(0xFFB47233)
    val at = center - Offset(0f, unit * .025f)
    drawCircle(brass, .482f * unit, at)
    drawCircle(Color(0xFF663622), .454f * unit, at)
    drawCircle(beast.clan.tint, .418f * unit, at)
    drawCircle(Color.White.copy(.48f), .352f * unit, at)
    drawChessStand(at, unit, beast.clan.tint)
    val push = chessEase(reveal, .04f, .37f) * (1f - chessEase(reveal, .43f, .92f))
    val settle = chessEase(reveal, .48f, .69f) * (1f - chessEase(reveal, .69f, 1f))
    drawChessBeast(beast, at - Offset(0f, push * .06f * unit), unit * .94f,
        motion = ChessPose(.72f * settle, maxOf(if (active) .72f else 0f, push), wing = push))
    if (affordable && unit >= 34f * density) {
        val coin = at + Offset(.32f, .31f) * unit
        drawCircle(Color(0xFF673317), unit * .147f, coin)
        drawCircle(StarGold, unit * .124f, coin)
        drawCircle(brass, unit * .090f, coin)
        drawCircle(Color(0xFFFFE073), unit * .070f, coin)
        drawCircle(Color.White, unit * .023f, coin - Offset(.05f, .06f) * unit)
    }
}

internal fun DrawScope.drawChessBeast(
    kind: ChessBeast, anchor: Offset, diameter: Float,
    foe: Boolean = false, action: Float = 0f, flinch: Float = 0f, motion: ChessPose? = null
) {
    if (diameter <= 0f) return
    val k = diameter * .01f
    val pose = motion ?: ChessPose(action = action, recoil = flinch)
    withTransform({
        translate(anchor.x, anchor.y)
        scale(if (foe) -k else k, k, Offset.Zero)
        // Bend about the planted feet and yield at the hips on contact. At release
        // the transform is neutral so a missile can leave the actual hand.
        val squat = .17f * pose.load + .25f * pose.fall + .09f * pose.recoil
        if (squat > 0f) {
            scale(1f + .34f * squat, 1f - squat, Offset(0f, 36f))
            rotate(-8f * pose.load - 15f * pose.recoil - 40f * pose.fall, Offset(0f, 13f))
        }
    }) {
        ChessPainter(this, pose).render(kind)
    }
}

internal fun DrawScope.chessNut(at: Offset, radius: Float, rotation: Float = 0f) {
    withTransform({
        translate(at.x, at.y)
        rotate(rotation, Offset.Zero)
        scale(radius, radius, Offset.Zero)
    }) {
        drawCircle(SpaceInk, 1f, Offset.Zero)
        drawCircle(Color(0xFFDE8640), .74f, Offset.Zero)
        drawOval(SpaceInk, Offset(-1.10f, -.94f), Size(2.20f, .98f))
        drawOval(Color(0xFF844558), Offset(-.87f, -.76f), Size(1.74f, .57f))
        drawCircle(Color(0xFFFFF2C8), .19f, Offset(-.28f, .25f))
    }
}

internal fun DrawScope.chessMissile(kind: ChessBeast, at: Offset, u: Float, side: Float, t: Float) {
    withTransform({
        translate(at.x, at.y)
        scale(.01f * u * side, .01f * u, Offset.Zero)
    }) { ChessPainter(this, ChessPose()).missile(kind, t) }
}

internal fun DrawScope.drawChessCharm(charm: ChessCharm) {
    val k = size.minDimension / 100f
    val anchor = center
    withTransform({
        translate(anchor.x, anchor.y)
        scale(k, k, Offset.Zero)
    }) { ChessPainter(this, ChessPose()).charm(charm) }
}

/** 100-unit sprites. Outlines, eyes and casts have the same weights in the shop,
 * field and journal. Attack poses articulate individual ears, fins and paws. */
private class ChessPainter(
    scope: DrawScope, private val pose: ChessPose
) : GardenArt(scope) {
    private val load = pose.load
    private val action = pose.action
    private val fall = pose.fall
    private val flinch = maxOf(pose.recoil, fall)
    private val pink = Color(0xFFFF998E)
    private val amber = Color(0xFFFFA42E)
    private val mandarin = Color(0xFFFE7438)
    private val berry = Color(0xFFCB4263)
    private val maple = Color(0xFFB26032)
    private val bark = Color(0xFF754050)
    private val fern = Color(0xFF379D75)
    private val lime = Color(0xFFB5E962)
    private val mint = Color(0xFF77E0A3)
    private val pond = Color(0xFF298DAE)
    private val foam = Color(0xFF71E6F3)
    private val frost = Color(0xFFD9FCFF)
    private val lilac = Color(0xFFB596F8)
    private val plum = Color(0xFF7857BE)
    private val dusk = Color(0xFF53438F)

    /** Small skill silhouettes, in units of 1/100 of a cell. The same shapes
     * work at phone size without text or relying on clan colour. */
    fun missile(kind: ChessBeast, t: Float) {
        when (kind) {
            ChessBeast.BEAR -> {
                dot(mint, 0f, 0f, 6.4f, 2.3f)
                for (n in -1..1) dot(lime, if (n == 0) 8f else 6f, n * 6.2f, 2.9f, 1.8f)
            }
            ChessBeast.DEER -> {
                poly(lime, -9f,6f, -7f,-3f, 1f,-8f, 11f,-7f, 7f,3f, -1f,7f, edge = 2.6f)
                line(fern, -8f, 5f, 5f, -4f, 2.4f)
            }
            ChessBeast.BOAR -> {
                poly(mandarin, -12f,-7f, 3f,-6f, 12f,0f, 3f,6f, -12f,7f, -6f,0f, edge = 2.5f)
                poly(gold, -5f,-4f, 6f,0f, -5f,4f, -1f,0f)
            }
            ChessBeast.FOX -> {
                val flame = 2f * kotlin.math.sin(12f * t)
                poly(mandarin, -13f,-7f, -4f,-5f, -3f,-10f, 6f,-7f, 11f,0f,
                    6f,8f, -2f,10f, -14f,flame, -6f,flame, edge = 2.3f)
                oval(gold, 2f, 1f, 5f, 5.5f)
                dot(cream, 4f, 1f, 2.4f)
            }
            ChessBeast.KITE -> {
                poly(cream, -11f,6f, -8f,-5f, -3f,-3f, -2f,-7f, 10f,-9f, 8f,2f, 1f,7f, edge = 2.4f)
                line(berry, -11f, 7f, 6f, -5f, 3f)
            }
            ChessBeast.CRAB -> {
                val open = 7f * (1f - t)
                poly(foam, -9f,-3f, 2f,-7f, 11f,-4f - open, 5f,0f, 11f,4f + open,
                    2f,7f, -9f,3f, edge = 2.6f)
            }
            ChessBeast.SEAL -> {
                scope.withTransform({ rotate(180f * t, Offset.Zero) }) {
                    for (i in 0..2) scope.withTransform({ rotate(i * 60f, Offset.Zero) }) {
                        line(pond, -9f, 0f, 9f, 0f, 5.3f)
                        line(cream, -9f, 0f, 9f, 0f, 2.7f)
                    }
                }
            }
            ChessBeast.JELLY -> {
                dot(foam, 1f, -2f, 7.2f, 2.5f)
                dot(cream, 4f, -5f, 2.4f)
                dot(lilac, -6f, 5f, 4.1f, 2f)
            }
            ChessBeast.RAM -> {
                arc(ink, 0f, 0f, 7.5f, 7.5f, 174f + t * 160f, 311f, 7f)
                arc(amber, 0f, 0f, 7.5f, 7.5f, 174f + t * 160f, 311f, 3.6f)
                dot(cream, 0f, 0f, 2.9f, 1.7f)
            }
            ChessBeast.BAT -> {
                poly(lilac, -4f,-10f, 3f,-8f, 9f,0f, 4f,8f, -5f,10f, 0f,3f, 0f,-4f, edge = 2.5f)
            }
            ChessBeast.GOLEM -> {
                scope.withTransform({ rotate(t * 110f, Offset.Zero) }) {
                    box(amber, -9f, -9f, 18f, 18f, 4f, 3f)
                    gem(cream, 0f, 0f, 6f)
                }
            }
            ChessBeast.WHALE -> {
                poly(foam, -10f,5f, -3f,-6f, 5f,-9f, 11f,-4f, 4f,-3f, 5f,3f, 12f,7f,
                    -7f,9f, edge = 2.5f)
                line(cream, -3f, 0f, 4f, -6f, 2.5f)
            }
            ChessBeast.DRAGON -> {
                for (i in 0..2) {
                    val x = kotlin.math.sin(9f * t + i) * 2f
                    oval(if (i == 1) lilac else mint, x, i * 6f - 6f, 10f - i * 2.6f, 3.8f, 2.3f)
                }
            }
            ChessBeast.SQUIRREL, ChessBeast.CAT -> Unit // carried nut and brass star
        }
    }

    fun charm(item: ChessCharm) {
        dot(cream.copy(.18f), 0f, 0f, 45f)
        oval(ink.copy(.18f), 0f, 36f, 31f, 6f)
        when (item) {
            ChessCharm.BUCKLER -> {
                poly(gold, -35f,-23f, 0f,-37f, 35f,-23f, 29f,14f, 0f,38f, -29f,14f, edge = 4f)
                poly(fern, -26f,-17f, 0f,-28f, 26f,-17f, 21f,10f, 0f,28f, -21f,10f, edge = 3f)
                gem(mint, 0f, -1f, 19f)
            }
            ChessCharm.SABRE -> {
                line(ink, -29f, 30f, 5f, -6f, 14f)
                line(maple, -29f, 30f, 5f, -6f, 7f)
                poly(frost, -22f,4f, 16f,-34f, 36f,-37f, 34f,-15f, -3f,23f, edge = 4f)
                poly(foam, -12f,15f, 32f,-31f, 31f,-17f, -4f,20f)
                line(ink, -30f, -2f, 3f, 31f, 14f)
                line(gold, -30f, -2f, 3f, 31f, 7f)
                gem(berry, -14f, 14f, 9f)
            }
            ChessCharm.APRON -> {
                oval(fern, 11f, -28f, 16f, 8f, 3f)
                line(ink, -6f, -38f, 2f, -12f, 5f)
                poly(berry, -35f,-23f, -14f,-28f, 0f,-14f, 14f,-28f, 35f,-23f,
                    25f,1f, 30f,26f, 0f,36f, -30f,26f, -25f,1f, edge = 4f)
                poly(pink, -24f,-14f, 0f,-5f, 24f,-14f, 14f,14f, 0f,20f, -14f,14f)
                gem(gold, 0f, 7f, 13f)
            }
            ChessCharm.DEW -> {
                box(maple, -11f, -36f, 22f, 19f, 4f, 4f)
                oval(frost, 0f, 8f, 31f, 28f, 4f)
                oval(foam, 0f, 14f, 26f, 17f)
                box(gold, -18f, -25f, 36f, 10f, 4f, 3f)
                line(ink, 0f, 3f, 0f, 21f, 12f)
                line(ink, -9f, 12f, 9f, 12f, 12f)
                line(cream, 0f, 3f, 0f, 21f, 6f)
                line(cream, -9f, 12f, 9f, 12f, 6f)
                dot(Color.White, -17f, -2f, 5f)
            }
            ChessCharm.LANCE -> {
                line(ink, -30f, 33f, 11f, -8f, 13f)
                line(amber, -30f, 33f, 11f, -8f, 6f)
                poly(gold, -23f,3f, 2f,-30f, 37f,-36f, 13f,-10f, 29f,-10f,
                    -11f,23f, -1f,1f, edge = 4f)
                line(cream, 5f, -24f, 19f, -26f, 4f)
            }
            ChessCharm.ORB -> {
                dot(plum, 0f, 0f, 34f, 4f)
                dot(lilac, -4f, -5f, 26f)
                arc(gold, 0f, 0f, 43f, 14f, 190f, -205f, 6f)
                gem(gold, 0f, -2f, 19f)
                dot(cream, -17f, -16f, 4f)
            }
            ChessCharm.PURSE -> {
                poly(gold, -10f,-13f, -24f,-34f, 0f,-29f, 24f,-34f, 10f,-13f, edge = 4f)
                oval(amber, 0f, 10f, 33f, 27f, 4f)
                box(berry, -17f,-21f, 34f,10f, 5f, 3f)
                dot(gold, 0f, 10f, 18f, 3f)
                gem(cream, 0f, 10f, 11f)
            }
        }
    }

    private fun eyes(cx: Float = 6f, cy: Float = 0f, dx: Float = 12f, big: Float = 1f) {
        for (sign in listOf(-1, 1)) {
            val x = cx + sign * dx + 1.5f * action - 2f * load
            val y = cy + pose.aim * 3.5f
            if (flinch > .45f) {
                line(ink, x - 4f * sign, y - 3f, x + 3f * sign, y, 3.1f)
                line(ink, x - 4f * sign, y + 3f, x + 3f * sign, y, 3.1f)
            } else {
                oval(ink, x, y, 4.1f * big, (6.3f - 5f * flinch - 1.6f * load) * big)
                dot(Color.White, x + 1.2f, y - 2.5f, 1.85f * big)
            }
        }
    }

    private fun smile(x: Float = 6f, y: Float = 9f) {
        arc(ink, x, y, 5f, 4f, 8f, 164f, 2.7f)
    }

    private fun gem(c: Color, x: Float, y: Float, r: Float) {
        poly(c, x, y - r, x + .82f * r, y, x, y + r, x - .82f * r, y, edge = 2f)
        poly(Color.White.copy(.8f), x, y - .68f * r, x, y + .08f * r, x - .5f * r, y)
    }

    private fun leaves(x: Float, y: Float) {
        poly(fern, x, y, x - 14f, y - 2f, x - 22f, y - 13f, x - 9f, y - 12f, x, y - 4f, edge = 3f)
        poly(lime, x - 1f, y, x + 3f, y - 15f, x + 19f, y - 20f, x + 14f, y - 7f, edge = 3f)
        line(fern, x, y - 2f, x + 10f, y - 13f, 2.3f)
    }

    private fun paws(c: Color, tummy: Color = cream) {
        val push = action - .55f * flinch
        oval(c, -3f, 20f + load * 3f, 23f + load * 1.6f, 19f - load * 2f, 3.8f)
        oval(tummy, 3f, 23f + load * 2f, 14f, 13f - 3f * load)
        oval(c, -17f - 8f * push - load * 4f, 34f - 8f * action - 10f * fall, 10f, 7f, 3.7f)
        oval(c, 13f + 7f * push + load * 3f, 33f + 3f * action - 5f * flinch, 10f, 7f, 3.7f)
        // The far paw sweeps back as the near elbow opens.
        val far = -21f - 10f * push + load * 3f
        val back = 19f - 9f * flinch - load * 10f + 6f * push
        line(ink, -17f, 17f, far, back, 14f)
        line(c, -17f, 17f, far, back, 8f)
        oval(c, far, back, 7f, 10f, 3f)
        val elbowX = 17f + 13f * action + 5f * load
        val elbowY = 21f - 10f * action + pose.aim * 4f
        line(ink, 13f, 19f, elbowX, elbowY, 14f)
        line(ink, elbowX, elbowY, pose.handX, pose.handY, 14f)
        line(c, 13f, 19f, elbowX, elbowY, 8f)
        line(c, elbowX, elbowY, pose.handX, pose.handY, 8f)
        oval(c, pose.handX, pose.handY, 8f, 9f, 3f)
    }

    private fun bear() {
        paws(fern, lime)
        for (s in listOf(1, -1)) {
            val ear = -19f - 7f * action + 10f * flinch + 5f * load
            dot(fern, 24f * s, ear, 12f, 4f)
            dot(lime, 24f * s, ear, 6f)
        }
        oval(fern, 0f, -2f, 34f, 25f, 4f)
        oval(mint, 2f, -5f, 30f, 19.5f)
        leaves(-4f, -20f)
        oval(cream, 7f, 10f, 15f, 11f)
        eyes(cy = -1f, dx = 14f)
        oval(ink, 7f, 7f, 6.5f, 4.1f)
        smile(7f, 11f)
        dot(pink, -19f, 6f, 3f)
        dot(pink, 28f, 5f, 2.5f)
        // Moss armour shields the far shoulder. The paw on the opposite
        // side stays free to strike and the guard rises when hit.
        scope.withTransform({
            translate(-25f - 4f * action + 3f * load, 19f - 8f * flinch - 3f * load)
            rotate(-14f + 27f * flinch - action * 12f, Offset.Zero)
        }) {
            poly(gold, -15f,-10f, 0f,-16f, 15f,-10f, 12f,6f, 0f,17f, -12f,6f, edge = 3.3f)
            poly(fern, -10f,-7f, 0f,-11f, 10f,-7f, 8f,4f, 0f,12f, -8f,4f)
            poly(lime, -6f,1f, 1f,-6f, 6f,-6f, 5f,1f, -1f,6f, -5f,6f)
        }
        if (action > 0f || load > 0f) {
            val x = pose.handX
            val y = pose.handY
            oval(fern, x, y, 8f + 4f * action, 9f + 3f * action, 3f)
            for (i in -1..1) dot(lime, x + i * 4f, y - 4f, 1.9f * action)
            if (action > .35f) oval(lime, x, y + 2f, 6f * action, 4f * action)
        }
    }

    private fun squirrel() {
        scope.withTransform({ rotate(-26f * action + 17f * load + 12f * flinch, Offset(-21f, 22f)) }) {
            oval(maple, -28f, 0f, 20f, 37f, 4f)
            arc(cream, -28f, -10f, 13f, 18f, -5f, 254f, 7f)
            arc(ink, -27f, -9f, 9f, 11f, 12f, 147f, 2.9f)
            arc(amber, -24f, 5f, 19f, 23f, 93f, 78f, 5f)
        }
        paws(amber)
        for (s in -1..1 step 2) {
            val tip = -31f - 4f * action + 5f * flinch
            poly(maple, 5f + s * 14f, -14f, 5f + s * 23f, tip,
                5f + s * 28f, -13f, edge = 3f)
        }
        oval(amber, 6f, -2f, 28f, 24f, 3.8f)
        // The two dark stripes and curled brush remain readable without
        // sharing the bear's leaf crest.
        poly(amber, -3f,-21f, -9f,-36f, 2f,-32f, 3f,-40f, 16f,-30f, 17f,-21f, edge = 3f)
        oval(amber, 8f, -20f, 13f, 6f)
        for (s in -1..1 step 2) line(maple, 7f * s + 9f, -21f, 4f * s + 9f, -13f, 3.4f)
        oval(cream, -2f, 9f, 16f, 12f)
        oval(cream, 22f, 9f, 14f, 11f)
        eyes(11f, -2f)
        box(cream, 7f, 9f, 9f, 9f, 2f, 2.1f)
        dot(ink, 11f, 6f, 3.8f)
        if (pose.carry > 0f) scope.chessNut(pose.nut, 9f * pose.carry, -20f * load)
    }

    private fun deer() {
        paws(maple, frost)
        for (s in listOf(1f, -1f)) {
            val tip = (21f + 5f * action - 4f * load) * s
            val ear = -19f - action * 9f + flinch * 11f
            line(ink, 13f * s, -13f, tip, -43f, 9f)
            line(ink, (17f + 3f * action) * s, -30f, 31f * s, -35f - 5f * action, 8f)
            line(amber, 13f * s, -13f, tip, -43f, 4.5f)
            line(amber, (17f + 3f * action) * s, -30f, 31f * s, -35f - 5f * action, 4f)
            poly(mint, 20f * s, -8f, 41f * s, ear, 36f * s, -4f,
                25f * s, 2f, edge = 3f)
            poly(lime, s * 29f,-36f, s * 31f,-44f, s * 41f,-46f, s * 38f,-37f,
                s * 31f,-34f, edge = 2.6f)
            if (action > .3f) gem(lime, tip, -42f, action * 6f)
        }
        oval(Color(0xFFEA9B54), 0f, 1f, 24f, 24f, 4f)
        oval(cream, 6f, 12f, 14f, 12f)
        eyes(5f, 0f, 11f)
        dot(ink, 6f, 8f, 3f)
        smile(6f, 13f)
        for (i in -1..1) dot(cream, 6f + i * 7f, if (i == 0) -14f else -10f, 2f)
        gem(lime, 4f, 26f, 6f)
    }

    private fun boar() {
        paws(berry)
        scope.withTransform({ rotate(-20f * action + 13f * load, Offset(-10f, -12f)) }) {
            poly(mandarin, -32f, -11f, -39f, -32f, -17f, -26f, -14f, -44f, 0f, -31f,
                14f, -40f, 24f, -15f, edge = 4f)
            poly(gold, -20f, -11f, -26f, -26f, -10f, -19f, -9f, -34f, 11f, -16f)
        }
        oval(berry, -1f, 0f, 34f, 25f, 4.2f)
        oval(mandarin, 3f, 0f, 28f, 21f)
        eyes(8f, -4f)
        line(ink, -11f, -14f, 0f, -10f, 3.5f)
        line(ink, 16f, -11f, 24f, -15f, 3.5f)
        for (s in listOf(1f, -1f)) poly(cream, 7f + 15f * s, 17f, 7f + 26f * s, 13f,
            7f + 27f * s, -1f - action * 6f, 7f + 16f * s, 9f, edge = 3f)
        val snout = 9f + 7f * action - 4f * load
        oval(pink, snout, 11f + 4f * load, 15f, 10f, 3.3f)
        for (s in -1..1 step 2) oval(bark, snout + 5.5f * s, 11f + 4f * load, 2.7f + load, 4f)
    }

    private fun fox() {
        scope.withTransform({ rotate(37f * action - 18f * load - 7f * flinch, Offset(-13f, 24f)) }) {
            poly(mandarin, -7f, 34f, -30f, 35f, -46f, 25f, -48f, -4f, -34f, 6f,
                -21f, 6f, -9f, 14f, edge = 3.8f)
            poly(cream, -44f, 4f, -33f, 11f, -26f, 9f, -35f, 18f, -38f, 15f, -41f, 24f)
            poly(gold, -46f,-5f, -49f,-18f - 8f * action, -42f,-14f,
                -36f,-28f - 8f * action, -30f,-13f, -35f,-4f, edge = 3f)
        }
        paws(mandarin)
        for (s in listOf(-1f, 1f)) {
            val x = 3f + s * 29f
            poly(amber, 3f + s * 5f, -21f, x + s * 2f, -41f - action * 3f, x, -4f, edge = 4f)
            poly(berry, 3f + s * 14f, -19f, x - s * 2f, -31f, x - s * 4f, -11f)
        }
        poly(mandarin, -32f, 1f, -24f, -8f, -19f, -20f, 3f, -25f, 24f, -21f, 32f, -7f,
            42f, 1f, 35f, 12f, 8f, 25f, -21f, 16f, edge = 4f)
        poly(cream, -27f, 1f, -9f, 3f, 8f, 11f, 24f, 2f, 37f, 1f, 31f, 10f, 8f, 22f, -18f, 14f)
        eyes(8f, -1f, 13f)
        poly(ink, 3f, 8f, 13f, 8f, 8f, 14f)
        gem(gold, 6f, -16f, 8f)
        gem(gold, 5f, 28f, 5f)
    }

    private fun kite() {
        for (s in listOf(-1f, 1f)) {
            val wing = 14f * action + pose.wing * 15f - 9f * (load + flinch)
            poly(berry, s * 10f, 19f, s * 46f, -11f - wing, s * 43f, 8f - wing,
                s * 36f, 9f - wing * .6f, s * 40f, 18f - wing * .3f, s * 16f, 29f, edge = 4f)
            line(gold, s * 22f, 14f, s * 37f, 2f - wing, 4f)
            oval(amber, s * 10f - action * 5f, 35f - action * 8f, 8f, 5f, 3f)
        }
        oval(berry, -2f, 13f, 20f, 22f, 3.8f)
        oval(cream, 3f, 17f, 13f, 16f)
        poly(amber, -13f, -19f, -26f, -41f, -7f, -33f, -4f, -44f, 13f, -22f, edge = 3.8f)
        oval(mandarin, 2f, -5f, 26f, 22f, 4f)
        eyes(6f, -6f, 11f)
        poly(amber, 2f, 5f, 22f, 8f + 4f * action, 9f, 14f + 5f * action, edge = 3f)
        poly(gold, 1f, 4f, 11f, -1f, 25f, 6f - 3f * action, 9f, 9f, edge = 3f)
    }

    private fun crab() {
        for (s in listOf(-1f, 1f)) {
            val up = action * 8f - load * 10f
            for (j in 0..2) {
                val dx = (38f - j * 9f) * s - 6f * action * (if (j == 1) -1f else 1f)
                val dy = 23f + j * 6f - flinch * 6f + load * 4f
                line(ink, s * 16f, 16f + j, dx, dy, 8f)
                line(foam, s * 16f, 16f + j, dx, dy, 3f)
            }
            // Open the pincer on the draw-back and snap it shut on the thrust.
            scope.withTransform({ rotate(s * (29f * action - 14f * load), Offset(20f * s, 5f)) }) {
                val jaw = 23f + 7f * action - 4f * load
                poly(foam, s * 18f, 4f, s * jaw, -28f - up, s * 33f, -16f - up,
                    s * (45f - 8f * action), -26f - up, s * 45f, -8f, s * 36f, 3f, s * 23f, 8f, edge = 4f)
            }
        }
        oval(pond, 0f, 9f, 29f, 19f, 4f)
        oval(foam, 2f, 4f, 26f, 14f)
        for (x in listOf(-10f, 15f)) oval(cream, x, -10f, 10f, 13f, 3.7f)
        eyes(3f, -9f, 12.5f)
        smile(4f, 6f)
        gem(frost, 2f, 20f, 5f)
    }

    private fun seal() {
        poly(pond, -14f, 31f, -39f, 28f, -46f, 9f - 13f * action, -34f, 15f - 10f * action,
            -27f, 5f - 7f * action, -20f, 18f, edge = 4f)
        oval(foam, -5f, 20f, 26f, 19f, 3.8f)
        oval(frost, 1f, 20f, 17f, 16f)
        oval(pond, -19f, 26f, 9f, 13f, 3f)
        scope.withTransform({ rotate(43f * action - 21f * load, Offset(20f, 20f)) }) {
            oval(pond, 21f + action * 8f, 24f - 11f * action, 9f, 13f, 3f)
        }
        oval(frost, 4f, -2f, 29f, 23f, 4f)
        poly(foam, -23f, -15f, -19f, -36f, -7f, -30f, 3f, -43f, 13f, -30f, 23f, -36f,
            29f, -15f, edge = 3.7f)
        gem(frost, 4f, -26f, 7f)
        eyes(9f, -2f)
        oval(ink, 9f, 5f, 4f, 2.5f)
        smile(9f, 9f)
        for (s in listOf(-1f, 1f)) {
            line(ink, 8f + s * 12f, 8f, 8f + s * 31f, 6f, 2f)
            line(ink, 8f + s * 12f, 11f, 8f + s * 30f, 15f, 2f)
        }
    }

    private fun jelly() {
        for (i in -2..2) {
            val h = if (i % 2 == 0) 33f else 24f
            val x = i * 12f
            val bend = (if (i % 2 == 0) 7f else -5f) * (action - load)
            val a = x + bend - 9f * action
            for (edge in 0..1) {
                val color = if (edge == 0) ink else lilac
                val width = if (edge == 0) 9f else 4.5f
                line(color, x, 4f, x - bend, 19f, width)
                line(color, x - bend, 19f, a, h, width)
            }
            dot(frost, a, h, 4.5f, 2.5f)
        }
        oval(pond, 0f, -7f, 34f, 30f, 4f)
        oval(foam, 1f, -11f, 29f, 23f)
        arc(frost, 0f, -8f, 24f, 21f, 216f, 45f, 5f)
        for (i in -2..2) oval(lilac, i * 13f, 11f, 8f, 7f, 2.5f)
        eyes(4f, -9f)
        smile(5f, -1f)
        dot(cream, 32f, -27f, 4.5f, 2.5f)
    }

    private fun ram() {
        paws(plum, cream)
        oval(cream, -3f, 12f, 29f, 21f, 4f)
        for (s in listOf(-1f, 1f)) {
            val y = -7f + 11f * action - 5f * flinch - 7f * load
            dot(amber, 27f * s, y, 17f, 3.6f)
            arc(bark, 28f * s, y + 1f, 10f, 10f, 15f + s * action * 95f, 275f, 3.5f)
        }
        oval(lilac, 4f, 4f, 23f, 20f, 3.5f)
        for (i in -1..1) dot(cream, i * 16f, if (i == 0) -24f else -17f, 12f, 3f)
        line(cream, -10f, -20f, 10f, -21f, 10f)
        eyes(6f, 3f, 10f)
        smile(6f, 11f)
        gem(plum, 3f, -17f, 6f)
    }

    private fun cat() {
        scope.withTransform({ rotate(37f * action - 17f * load - 8f * flinch, Offset(-23f, 21f)) }) {
            arc(ink, -31f, 8f, 11f, 18f, 32f, 216f, 12f)
            arc(plum, -31f, 8f, 11f, 18f, 32f, 216f, 6f)
            gem(gold, -35f, -11f, 7f)
        }
        paws(plum, lilac)
        poly(plum, -24f, -7f, -26f, -36f, -5f, -24f, 11f, -25f, 32f, -37f, 32f, -3f,
            28f, 12f, 6f, 21f, -16f, 15f, edge = 4f)
        for (s in listOf(-1f, 1f)) {
            poly(pink, 3f + s * 13f, -19f, 3f + s * 25f, -29f, 3f + s * 23f, -12f)
            oval(cream, 7f + s * 12f, -1f, 7f, 9f)
            line(ink, 5f + s * 16f, 8f, 5f + s * 34f, 5f, 2f)
            line(ink, 5f + s * 17f, 12f, 5f + s * 34f, 15f, 2f)
        }
        eyes(8f, -1f)
        poly(gold, 5f,-23f, 8f,-18f, 15f,-17f, 10f,-13f, 11f,-7f,
            5f,-10f, 0f,-7f, 1f,-13f, -4f,-17f, 2f,-18f, edge = 2f)
        smile(8f, 7f)
        box(gold, -10f, 21f, 27f, 5f, 2f, 2.5f)
    }

    private fun bat() {
        for (s in listOf(-1f, 1f)) {
            val h = action * 10f + pose.wing * 14f - 11f * (load + flinch)
            poly(plum, s * 12f, 12f, s * 24f, -7f, s * 46f, -16f - h,
                s * 44f, 20f - h, s * 33f, 15f, s * 26f, 30f, s * 18f, 23f,
                s * 9f, 34f, edge = 3.7f)
            line(dusk, s * 18f, 10f, s * 34f, 11f, 3f)
            line(dusk, s * 16f, 12f, s * 22f, 23f, 3f)
            poly(lilac, s * 8f, -15f, s * 24f, -39f, s * 22f, -3f, edge = 3.5f)
        }
        oval(dusk, 0f, 15f, 17f, 22f, 3.5f)
        oval(lilac, 2f, -2f, 24f, 21f, 4f)
        eyes(5f, -5f, 10f)
        oval(ink, 5f, 8f, 11f, 6f)
        for (x in listOf(0f, 10f)) poly(cream, x - 3f, 5f, x + 3f, 5f, x, 12f)
        gem(pink, 3f, 24f, 7f)
    }

    private fun crown() {
        poly(gold, -20f, -22f, -24f, -39f, -10f, -34f, 0f, -46f, 10f, -34f,
            24f, -39f, 20f, -22f, edge = 3.3f)
        gem(berry, 0f, -33f, 6f)
    }

    private fun golem() {
        box(maple, -26f, 6f, 52f, 35f, 8f, 4f)
        box(amber, -31f, -24f, 62f, 42f, 10f, 4f)
        crown()
        box(bark, -23f, -13f, 51f, 22f, 6f, 3f)
        for (s in listOf(1f, -1f)) {
            line(gold, 5f + s * 8f, 0f, 5f + s * 17f, -4f, 6f)
            val up = if (s > 0f) action * 16f + 26f * load else -3f * action + load * 8f
            val x = 33f * s + (if (s > 0f) action * 12f else -load * 5f)
            line(ink, 24f * s, 19f, x, 18f - up, 16f)
            line(maple, 24f * s, 19f, x, 18f - up, 9f)
            box(gold, x - 12f, 8f - up, 24f, 28f, 7f, 4f)
            line(maple, x - 5f, 17f - up, x + 6f, 17f - up, 3f)
        }
        gem(cream, 0f, 27f, 9f)
    }

    private fun whale() {
        scope.withTransform({ rotate(28f * action - 29f * load, Offset(-22f, 17f)) }) {
            poly(pond, -24f, 26f, -46f, 12f, -46f, -17f, -34f, -9f, -24f, -20f,
                -16f, 2f, edge = 4f)
        }
        oval(pond, 7f, 4f, 36f, 32f, 4f)
        oval(foam, 10f, 1f, 31f, 26f)
        oval(frost, 11f, 21f, 24f, 12f)
        eyes(15f, 0f, 15f, 1.15f)
        smile(14f, 13f)
        for (s in listOf(-1f, 1f)) {
            poly(lilac, s * 19f, 7f, s * 41f, 27f - action * 7f, s * 23f, 27f, edge = 3f)
        }
        crown()
        gem(cream, 11f, -14f, 8f)
    }

    private fun dragon() {
        for (s in listOf(-1f, 1f)) {
            val tip = 11f * action - 12f * load + 9f * pose.wing
            poly(dusk, s * 11f, 17f, s * 29f, -10f, s * 45f, -20f - tip,
                s * 40f, 20f - tip * .72f, s * 28f, 15f - tip * .3f, s * 22f, 28f, edge = 4f)
            line(lilac, s * 20f, 12f, s * 38f, -tip * .52f, 4f)
            poly(mint, s * 15f, -10f, s * 32f, -39f, s * 26f, -3f, edge = 3f)
        }
        paws(fern, mint)
        oval(fern, 1f, -3f, 29f, 23f, 4f)
        crown()
        oval(mint, 11f, 10f, 23f, 12f, 3.1f)
        for (s in listOf(-1f, 1f)) {
            oval(gold, 5f + s * 13f, -6f, 7f, 9f)
            line(ink, 5f + s * 7f, -10f, 5f + s * 21f, -18f, 3.8f)
            dot(ink, 11f + s * 6f, 10f, 2.4f)
        }
        eyes(6f, -5f, 13f)
        gem(gold, 1f, 29f, 6f)
    }

    fun render(kind: ChessBeast) = when (kind) {
        ChessBeast.BEAR -> bear()
        ChessBeast.SQUIRREL -> squirrel()
        ChessBeast.DEER -> deer()
        ChessBeast.BOAR -> boar()
        ChessBeast.FOX -> fox()
        ChessBeast.KITE -> kite()
        ChessBeast.CRAB -> crab()
        ChessBeast.SEAL -> seal()
        ChessBeast.JELLY -> jelly()
        ChessBeast.RAM -> ram()
        ChessBeast.CAT -> cat()
        ChessBeast.BAT -> bat()
        ChessBeast.GOLEM -> golem()
        ChessBeast.WHALE -> whale()
        ChessBeast.DRAGON -> dragon()
    }
}
