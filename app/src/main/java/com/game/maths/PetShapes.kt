package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.sqrt

/** Every figure owns its silhouette, stance and expressive features. The
 * animal in the book, on the trail and in a fight is drawn from this rig.
 * Features develop from their attachment points during each promotion. */
internal class PetPainter(scope: DrawScope, private val rig: PetRig) : GardenArt(scope) {
    private val pet = rig.species
    private val pose = rig.pose
    private val fur = pet.type.paint.fur
    private val shade = pet.type.paint.shade
    private val glow = pet.type.paint.glow
    private val rose = Color(0xFFFF8381)
    private val moss = Color(0xFF26795B)
    private val edge = 2.65f
    private val first = rig.first
    private val last = rig.last
    private val age = rig.age
    private val dx = pose.shift
    private val dy = pose.dip
    private val front = rig.foreleg
    private val wave = 21f * pose.reach - 14f * pose.load - 19f * pose.rebound +
        15f * pose.recoil + 12f * pose.cheer
    private val outline = Path()

    fun paint() {
        val radius = when (pet.shape) {
            PetFigure.MOTH -> 19f
            PetFigure.HARE, PetFigure.FINCH -> 24f
            PetFigure.CRAB, PetFigure.TURTLE, PetFigure.SEAL -> 39f
            else -> 32f
        }
        oval(ink.copy(.23f), 0f, 40f, radius - rig.lift * .8f, 4.6f)
        scope.withTransform({ translate(0f, -rig.lift) }) {
            when (pet.shape) {
                PetFigure.DEER -> fawn()
                PetFigure.PUP -> fox()
                PetFigure.SEAL -> otter()
                PetFigure.FINCH -> finch()
                PetFigure.TURTLE -> turtle()
                PetFigure.MOTH -> moth()
                PetFigure.CRAB -> crab()
                PetFigure.BEAR -> bear()
                PetFigure.HARE -> hare()
                PetFigure.OWL -> owl()
                PetFigure.CAT -> cat()
                PetFigure.DRAGON -> dragon()
            }
        }
    }

    private inline fun head(block: () -> Unit) {
        scope.withTransform({
            translate(rig.head.x, rig.head.y)
            rotate(rig.angle, Offset.Zero)
        }) { block() }
    }

    private inline fun fill(color: Color, width: Float = edge, build: Path.() -> Unit) {
        outline.reset()
        outline.build()
        outline.close()
        scope.drawPath(outline, color)
        if (width > 0f) scope.drawPath(outline, ink, style = Stroke(width))
    }

    private fun leaf(color: Color, x: Float, y: Float, tipX: Float, tipY: Float, span: Float, width: Float = 2f) {
        val vx = tipX - x
        val vy = tipY - y
        val k = span / sqrt(vx * vx + vy * vy).coerceAtLeast(.1f)
        fill(color, width) {
            moveTo(x, y)
            quadraticTo(x + vx * .26f - vy * k, y + vy * .26f + vx * k, tipX, tipY)
            quadraticTo(x + vx * .58f + vy * k, y + vy * .58f - vx * k, x, y)
        }
    }

    private fun limb(from: Offset, elbow: Offset, to: Offset, color: Color, thick: Float) {
        line(ink, from.x, from.y, elbow.x, elbow.y, thick + 4.4f)
        line(ink, elbow.x, elbow.y, to.x, to.y, thick + 4.4f)
        line(color, from.x, from.y, elbow.x, elbow.y, thick)
        line(color, elbow.x, elbow.y, to.x, to.y, thick)
    }

    private fun eye(x: Float, y: Float, rx: Float, ry: Float, direction: Float = 1f) {
        if (pose.hurt) {
            line(ink, x - rx * direction, y - ry * .67f, x + rx * direction, y, 2.8f)
            line(ink, x + rx * direction, y, x - rx * direction, y + ry * .67f, 2.8f)
        } else if (pose.blink || pose.cheer > .58f) {
            arc(ink, x, y + 1f, rx, ry * .58f, 191f, 157f, 2.7f)
        } else {
            oval(ink, x, y, rx, ry)
            oval(shade, x, y + ry * .55f, rx * .61f, ry * .23f)
            dot(Color.White, x + rx * .24f, y - ry * .37f, rx * .39f)
        }
    }

    private fun crystal(x: Float, y: Float, r: Float, color: Color = glow) {
        if (r < .18f) return
        poly(color, x, y - r, x + r * .73f, y, x, y + r, x - r * .73f, y, edge = minOf(2f, r * .42f))
        dot(Color.White, x + .13f * r, y - .23f * r, .18f * r)
    }

    // Slender deer. The near foreleg paws the ground and the cast leaves
    // the living tip of the right antler as the neck bows.
    private fun fawn() {
        val back = Offset(-15f + .61f * dx, 15f + .58f * dy)
        val chest = Offset(7f + .71f * dx, 13f + dy)
        leaf(cream, back.x - 8f, back.y, -42f, 5f - wave * .42f, 13f)
        for (i in 0..3) {
            val fore = i % 2 == 1
            val near = i >= 2
            val root = if (fore) chest else back
            val lifted = if (near && fore) maxOf(pose.reach, pose.cheer) else 0f
            val hoof = Offset((if (fore) 10f else -20f) + (if (near) 5f else -5f) + 9f * lifted,
                (if (near) 37f else 34f) - lifted * 11f)
            val knee = Offset(hoof.x + (if (fore) -4f else 5f) + lifted * 4f, 27f - lifted * 7f)
            limb(root, knee, hoof, if (near) fur else shade, 4.2f)
            oval(ink, hoof.x + 1f, hoof.y, 4.4f, 3.2f)
        }
        oval(shade, -6f + .6f * dx, 15f + dy * .69f, 23f, 12f, edge)
        oval(fur, -7f + .6f * dx, 13f + dy * .69f, 20.5f, 9.4f)
        for (i in 0..2) dot(cream, back.x + 6f * i, back.y - 1f - 4f * (i % 2), 2.5f)
        limb(chest, Offset(chest.x + 1f, 7f + dy), rig.head, fur, 12f)
        if (first > 0f) {
            leaf(glow, chest.x, chest.y, chest.x - first * 15f, chest.y + first * 10f, 9f * first)
            crystal(chest.x + 4f, chest.y + 4f, 6f * first, gold)
        }
        head {
            for (s in -1..1 step 2) {
                val ear = s * (27f + age)
                leaf(fur, 8f * s, -5f, ear, -12f + .21f * wave, 13f)
                leaf(cream, 10f * s, -6f, ear * .83f, -11f + .16f * wave, 6f, 0f)
                val tip = rig.horn
                val x = tip.x * s
                val y = tip.y
                limb(Offset(s * 7f, -10f), Offset(s * 9f, -20f), Offset(x, y), gold, 4.1f)
                val fork = s * (17f + age * 4f)
                if (first > .01f) {
                    line(ink, s * 8f, -17f, s * 8f + first * (fork - s * 8f), -17f - 10f * first, 6f)
                    line(gold, s * 8f, -17f, s * 8f + first * (fork - s * 8f), -17f - 10f * first, 3.2f)
                }
                when (pet.type) {
                    PetType.CLIFF -> crystal(x, y, 6f + age)
                    PetType.CINDER -> {
                        leaf(rose, x, y + 5f, x + 7f * s, y - 7f, 11f)
                        dot(glow, x, y + 1f, 3.3f)
                    }
                    else -> {
                        leaf(glow, x, y + 3f, x + s * 9f, y - 4f, 9f)
                        leaf(fur, x, y + 2f, x - s * 4f, y - 6f, 6f)
                    }
                }
                if (last > .02f) {
                    leaf(glow, fork, -27f, fork + s * last * 9f, -27f - 7f * last, 9.5f * last)
                    leaf(fur, fork, -27f, fork - s * last * 5f, -27f - 8f * last, 7f * last)
                }
            }
            fill(fur) {
                moveTo(-18f, -3f)
                cubicTo(-18f, -24f, 14f, -25f, 17f, -7f)
                quadraticTo(20f, -2f, 21f, 7f)
                cubicTo(20f, 21f, -9f, 18f, -16f, 6f)
                close()
            }
            oval(cream, 10f, 8f, 10.5f, 6.6f)
            eye(-5f, -1f, 4.1f, 6.3f)
            eye(12f, -2f, 2.9f, 5.3f, -1f)
            oval(ink, 14f, 6f, 4.2f, 2.7f)
            arc(ink, 11f, 8f, 4f, 3.8f, 23f, 133f, 1.9f)
            oval(rose, -8f, 6f, 3.5f, 1.8f)
            leaf(glow, 3f, -7f, 2f, -16f, 5f, 1.6f)
        }
    }

    // Fox kits spring from the back legs. Tails separate into a fan as they
    // grow. The first line has a striped lantern tail, the others clouds or surf.
    private fun fox() {
        val body = Offset(-6f + dx * .68f, 17f + dy * .6f)
        scope.rotate(wave * .78f, body) {
            if (last > .02f) leaf(glow, body.x - 7f, body.y, -46f, 13f - 37f * last, 17f * last)
            if (first > .02f) leaf(cream, body.x - 7f, body.y, -44f, 23f - 10f * first, 20f * first)
            fill(shade) {
                moveTo(body.x - 2f, body.y + 1f)
                cubicTo(-30f, 31f, -49f, 13f, -43f, -23f - age * 6f)
                cubicTo(-34f, -10f - age * 6f, -16f, -12f, body.x - 2f, body.y + 1f)
            }
            when (pet.type) {
                PetType.BREEZE -> {
                    dot(cream, -39f, -17f, 9f, 1.9f)
                    dot(cream, -30f, -12f, 7f)
                    arc(shade, -37f, -16f, 5f, 5f, 169f, 240f, 2f)
                }
                PetType.TIDE -> {
                    leaf(glow, -32f, 3f, -42f, -22f - age * 6f, 15f)
                    leaf(cream, -33f, 3f, -24f, -14f, 9f)
                }
                else -> {
                    poly(glow, -43f, -21f - age * 5f, -29f, -8f, -40f, -2f)
                    line(ink, -40f, 1f, -28f, -4f, 4.3f)
                    line(ink, -36f, 10f, -23f, 4f, 4.3f)
                }
            }
        }
        limb(body, Offset(-13f, 27f), Offset(-24f, 36f), shade, 8f)
        limb(body, Offset(-3f, 27f), Offset(3f, 34f), shade, 7f)
        oval(fur, body.x, body.y, 22f, 13f, edge)
        oval(shade, body.x - 11f, body.y + 4f, 10f, 11f)
        limb(Offset(9f + dx, 16f + dy), Offset(front.x - 8f, 24f + dy - 8f * pose.reach), front, fur, 7f)
        oval(cream, front.x, front.y, 6.7f, 5.2f, 2f)
        poly(cream, 1f + dx, 4f + dy, 17f + dx, 9f + dy, 12f + dx, 23f + first * 4f,
            5f + dx, 19f + dy, -3f + dx - 6f * first, 21f, edge = 2f)
        head {
            for (s in -1..1 step 2) {
                val top = -28f - 3f * age + s * wave * .17f
                poly(shade, 3f * s, -13f, 21f * s, top, 20f * s, -2f, edge = edge)
                poly(rose, 10f * s, -12f, 18f * s, top + 7f, 17f * s, -5f)
            }
            fill(fur) {
                moveTo(-19f, -2f)
                cubicTo(-17f, -24f, 16f, -25f, 19f, -4f)
                lineTo(23f, 5f)
                lineTo(7f, 16f)
                lineTo(-3f, 14f)
                lineTo(-23f - 3f * first, 7f)
                lineTo(-18f, 4f)
                lineTo(-25f, 1f)
            }
            poly(cream, -20f, 4f, -5f, 3f, 5f, 6f, 18f, 2f, 20f, 5f, 7f, 14f, -3f, 12f)
            if (pet.type == PetType.CINDER) {
                poly(ink, -16f, -9f, -1f, -3f, -9f, 3f, -16f, 0f)
                poly(ink, 17f, -10f, 9f, -4f, 14f, 2f, 18f, -1f)
            }
            eye(-5f, -2f, 3.9f, 4.6f)
            eye(12f, -3f, 3.1f, 4.3f, -1f)
            poly(ink, 4f, 5f, 13f, 4f, 9f, 9f)
            arc(ink, 6f, 8f, 4f, 3f, 8f, 135f, 1.6f)
            if (first > .01f) crystal(4f, -10f, 5f * first)
        }
    }

    // Otters sit on a paddle tail. Whisker pads and a shell held against
    // the chest stay visible while the free flipper sweeps forward.
    private fun otter() {
        val body = Offset(-5f + dx * .48f, 24f + dy * .58f)
        scope.rotate(wave * .8f, body) {
            fill(shade) {
                moveTo(body.x, 30f)
                cubicTo(-26f, 40f, -53f, 24f, -42f, -5f - 5f * age)
                quadraticTo(-32f, 11f, body.x, 17f)
            }
            when (pet.type) {
                PetType.STORM -> for (i in 0..1) oval(glow, -37f, 6f + 7f * i, 9f, 3.5f, 1.9f)
                PetType.GROVE -> leaf(glow, -36f, 14f, -29f, -15f - age * 5f, 13f)
                else -> leaf(glow, -39f, 11f, -46f, -8f - age * 5f, 9f)
            }
        }
        oval(shade, body.x, body.y, 24f, 15f, edge)
        oval(cream, body.x + 5f, body.y, 18f, 12f)
        oval(fur, -18f, 35f, 10f, 5f, 2.3f)
        oval(fur, 11f, 36f, 9f, 4f, 2.3f)
        val shell = Offset(-4f + dx, 24f + dy * .45f)
        val radius = 7f + 1.7f * age
        dot(glow, shell.x, shell.y, radius, 2.8f)
        dot(cream, shell.x - 1f, shell.y - 2f, 3f)
        if (first > .01f) {
            arc(gold, shell.x, shell.y, radius + 2f, radius + 2f, 18f, 140f * first, 3f)
        }
        if (last > .01f) {
            for (s in -1..1 step 2) leaf(glow, shell.x + 4f * s, shell.y + 4f,
                shell.x + 17f * s * last, shell.y - 12f * last, 8f * last)
        }
        limb(body - Offset(12f, 5f), body - Offset(16f, -1f), shell - Offset(radius, 0f), fur, 9f)
        head {
            for (s in -1..1 step 2) {
                dot(shade, s * 19f, -13f, 7.7f, edge)
                dot(rose, s * 19f, -13f, 4f)
            }
            oval(fur, 0f, 0f, 25f, 18f, edge)
            if (pet.type == PetType.GROVE) leaf(glow, -2f, -14f, -12f, -27f, 12f)
            else if (pet.type == PetType.STORM) crystal(3f, -12f, 6f, gold)
            else oval(glow, -4f, -12f, 9f, 2.3f)
            for (s in -1..1 step 2) {
                val x = 5f + 7.2f * s
                eye(5f + s * 12f, -4f, 3.7f, 4.1f, -s.toFloat())
                oval(cream, x, 7f, 9.4f, 7.6f)
                for (i in -1..1) line(ink, x + 4f * s, 7f + 3f * i,
                    x + 16f * s, 7f + 6f * i + wave * .09f, 1.6f)
            }
            oval(ink, 5f, 2f, 5.6f, 3.5f)
            dot(Color.White, 7f, 1f, 1.3f)
            if (pose.reach > .65f) oval(ink, 5f, 10f, 4f, 3f)
            else arc(ink, 5f, 5f, 5f, 4f, 24f, 132f, 1.9f)
        }
        limb(body + Offset(17f, -3f), front - Offset(7f, -1f), front, fur, 9f)
        oval(fur, front.x, front.y, 7f, 5f, 2f)
        line(glow, front.x - 3f, front.y, front.x + 3f, front.y - 2f, 2.1f)
    }

    // A side-on songbird with a swept crest, fan tail and a yellow beak.
    // The opening bill, not the eye, emits the breeze and the sleep song.
    private fun finch() {
        val body = Offset(-3f + dx * .74f, 10f + dy)
        scope.rotate(-12f + wave * .9f, body) {
            for (i in -1..1) {
                val y = 11f + i * (8f + age * 4f)
                leaf(if (i == 0) glow else shade, body.x - 4f, body.y + 7f,
                    -43f - 2f * age + 3f * i, y, 11f + 1.7f * age)
            }
        }
        for (s in -1..1 step 2) {
            val x = s * 8f - 1f
            val y = 37f - pose.reach * (3f + s * 2f)
            line(ink, x, 20f + dy, x, y, 5f)
            line(gold, x, 20f + dy, x, y, 2.3f)
            line(ink, x - 4f, y + 1f, x + 7f, y, 5.5f)
            line(gold, x - 4f, y + 1f, x + 7f, y, 2.7f)
        }
        scope.withTransform({ translate(body.x, body.y) }) {
            fill(fur) {
                moveTo(-25f, 4f)
                quadraticTo(-20f, -19f, 11f, -20f)
                cubicTo(37f, -9f, 27f, 18f, 5f, 20f)
                quadraticTo(-11f, 20f, -25f, 4f)
            }
            poly(glow, 4f, -8f, 25f, -4f, 22f, 5f, 19f, 3f, 14f, 13f, 10f, 8f, 4f, 9f)
        }
        head {
            val crest = -24f - age * 4f - pose.load * 4f
            when (pet.type) {
                PetType.BREEZE -> {
                    leaf(shade, -3f, -11f, -29f, crest - 1f, 13f)
                    leaf(cream, 3f, -10f, -16f - wave * .19f, crest - 4f, 11f)
                    if (last > .01f) leaf(gold, 8f, -11f, 4f, -12f - 21f * last, 8f * last)
                }
                PetType.CINDER -> poly(glow, -13f, -9f, -24f, crest, -8f, -19f,
                    -9f, crest - 6f, 1f, -16f, 9f, crest, 12f, -10f, edge = 2.1f)
                else -> {
                    line(ink, 0f, -13f, -9f, crest, 4f)
                    dot(gold, -9f, crest, 7f, edge)
                    line(ink, -13f, crest + 2f, -5f, crest + 2f, 1.8f)
                }
            }
            fill(fur) {
                moveTo(-22f, 3f)
                cubicTo(-20f, -23f, 8f, -26f, 16f, -9f)
                quadraticTo(22f, 1f, 13f, 13f)
                quadraticTo(-3f, 20f, -22f, 3f)
            }
            poly(shade, -21f, -4f, 2f, -10f, 14f, -3f, 4f, 8f, -7f, 7f)
            eye(4f, -3f, 6f, 7.4f)
            oval(cream, -7f, 5f, 6.5f, 3.5f)
            val beak = rig.beak
            poly(gold, 13f, 1f, beak.x - 1f, beak.y + 6f * pose.reach, 14f, 10f, edge = 2f)
            poly(gold, 13f, 2f, 15f, -4f, beak.x, beak.y, 13f, 4f, edge = 2f)
        }
        val pin = body + Offset(4f, -3f)
        scope.withTransform({
            translate(pin.x, pin.y)
            rotate(77f * pose.reach - 23f * pose.load - 35f * pose.rebound + 34f * pose.cheer, Offset.Zero)
        }) {
            fill(shade) {
                moveTo(6f, -1f)
                cubicTo(2f, -11f, -10f, -12f, -21f, -3f)
                lineTo(-36f - first * 5f, 5f)
                lineTo(-23f, 6f)
                lineTo(-28f, 13f)
                quadraticTo(3f, 19f, 6f, -1f)
            }
            leaf(fur, 2f, -2f, -25f, 4f, 11f, 0f)
            leaf(glow, -3f, 5f, -20f, 9f, 4f + 3f * first, 0f)
            if (last > .02f) crystal(-5f, 0f, 5f * last, gold)
        }
    }

    private fun turtle() {
        val shell = Offset(-8f + dx * .51f, 12f + dy * .53f)
        for (s in -1..1 step 2) {
            val x = s * 18f - 5f
            val spread = if (s > 0) pose.reach * 8f else -pose.load * 3f
            box(shade, x - 10f + spread, 19f, 21f, 20f, 7f, edge)
            for (i in 0..2) dot(cream, x + spread + 5f * i - 4f, 36f, 2.3f, 1.4f)
        }
        limb(shell, Offset(12f + dx, 18f + dy), rig.head, fur, 11f)
        scope.withTransform({
            translate(shell.x, shell.y)
            rotate(7f * pose.reach - 7f * pose.recoil, Offset.Zero)
        }) {
            val top = -24f - 4f * age
            when (pet.type) {
                PetType.GROVE -> {
                    for (i in -1..1) leaf(glow, i * 8f, -15f, 16f * i, top - 12f + i * i * 8f, 16f)
                }
                PetType.BREEZE -> {
                    for (i in 0..2) leaf(cream, -7f, -3f, -39f, top + i * 10f, 13f)
                }
                else -> {
                    poly(shade, -28f, -8f, -21f, top - 1f, -12f, top + 5f, -5f, top - 11f,
                        6f, top - 8f, 17f, -10f, edge = edge)
                    poly(glow, -12f, top + 5f, -4f, top - 8f, 4f, top - 6f, -2f, top + 3f)
                }
            }
            fill(shade) {
                moveTo(-32f, 12f)
                cubicTo(-31f, top - 13f, 23f, top - 13f, 26f, 12f)
                quadraticTo(0f, 21f, -32f, 12f)
            }
            poly(fur, -15f, -9f, -5f, top + 1f, 7f, -17f, 11f, -4f, -2f, 5f, -14f, 1f, edge = 2.2f)
            line(ink, -28f, -5f, -14f, -9f, 2f)
            line(ink, 11f, -4f, 19f, -10f, 2f)
            line(ink, -2f, 4f, -3f, 12f, 2f)
            box(cream, -35f, 8f, 64f, 9f, 4.4f, edge)
            if (first > .01f) crystal(-3f, -10f, 7f * first)
            if (last > .01f) for (i in -1..1) crystal(i * 18f - 3f, 12f, 5.3f * last, gold)
        }
        head {
            box(fur, -14f, -14f, 31f, 27f, 11f, edge)
            poly(cream, -9f, 7f, 15f, 4f, 12f, 11f, -4f, 11f)
            eye(4f, -2f, 4.6f, 5f)
            line(ink, -3f, -9f, 10f, -7f + 2.6f * pose.load, 3f)
            dot(ink, 13f, 0f, 1.5f)
            line(ink, 3f, 6f, 16f, 5f, 2.2f)
        }
    }

    private fun moth() {
        val joint = Offset(.53f * dx, 4f + dy)
        for (s in -1..1 step 2) {
            scope.withTransform({
                translate(joint.x, joint.y)
                scale(s * (1f - .32f * pose.load - .21f * pose.recoil), 1f, Offset.Zero)
                rotate(.74f * wave - 12f * pose.cheer, Offset.Zero)
            }) {
                val span = 39f + 4f * age
                val tip = -32f - age * 3f
                fill(shade) {
                    moveTo(1f, -1f)
                    cubicTo(34f, -5f, span, 21f, 24f + 8f * first, 31f)
                    quadraticTo(6f, 27f, 1f, -1f)
                }
                if (pet.type == PetType.BREEZE || last > .02f) {
                    val cloth = if (pet.type == PetType.BREEZE) 1f else last
                    leaf(glow, 20f, 22f, 30f + 12f * cloth, 24f + 13f * cloth, 7f * cloth)
                }
                fill(fur) {
                    moveTo(3f, 10f)
                    cubicTo(1f, -9f, 15f, tip, span, tip)
                    quadraticTo(span + 1f, 10f, 3f, 10f)
                }
                when (pet.type) {
                    PetType.STORM -> {
                        dot(shade, 23f, -10f, 9.8f, 2.3f)
                        dot(glow, 23f, -10f, 6f)
                        dot(cream, 25f, -12f, 2.3f)
                        crystal(22f, 15f, 6.5f)
                    }
                    PetType.GROVE -> {
                        leaf(rose, 13f, 0f, span - 4f, tip + 6f, 14f)
                        leaf(glow, 10f, 7f, 28f, -9f, 8f)
                        leaf(fur, 12f, 11f, 26f, 21f, 10f)
                    }
                    else -> {
                        for (i in 0..2) dot(cream, 15f + 6f * i, -2f - 8f * i, 4.7f - i)
                        arc(glow, 16f, 20f, 10f, 9f, -119f, 154f, 4f)
                    }
                }
                if (first > .01f) {
                    for (i in 0..2) dot(gold, 29f + i * 3.6f, -1f - 7f * i, 2.6f * first)
                }
                if (last > .01f) leaf(cream, 8f, 2f, span * last, tip - 2f, 7f * last)
            }
        }
        for (i in 2 downTo 0) {
            oval(if (i == 2) glow else if (i == 1) shade else fur,
                joint.x + .14f * wave * i, joint.y + 7f + 6.7f * i, 11.5f - 2f * i, 8f, 2f)
        }
        head {
            val tip = rig.feeler
            for (s in -1..1 step 2) {
                limb(Offset(s * 5f, -8f), Offset(s * 7f, tip.y + 2f), Offset(s * tip.x, tip.y), ink, 1f)
                dot(glow, tip.x * s, tip.y, 4.3f, 2.1f)
            }
            for (i in -2..2) dot(cream, 7f * i, 14f - i * i, 6.2f, 1.9f)
            oval(shade, 0f, 0f, 17f, 15f, edge)
            for (s in -1..1 step 2) {
                oval(glow, s * 8f, 0f, 7.1f, 10f)
                eye(8f * s + 1f, .5f, 5f, 7.4f, -s.toFloat())
            }
            crystal(0f, -10f, 4f + first, gold)
            arc(cream, .5f, 6f, 3.5f, 3f, 12f, 155f, 2.1f)
        }
    }

    private fun crab() {
        val center = rig.head
        for (s in -1..1 step 2) {
            for (i in 0..2) {
                val foot = Offset(s * (36f - i * 8f), 26f + i * 6f - (2 - i) * pose.load)
                val bend = Offset(foot.x + 3f * s + dx * .42f, 14f + i * 5f - 7f * pose.recoil)
                limb(center + Offset(s * 11f, 9f), bend, foot, shade, 4.2f)
            }
        }
        head {
            val spikes = 8f * first
            poly(shade, -28f, 4f, -21f, -10f - spikes, -12f, -5f, 0f, -10f - spikes,
                12f, -5f, 21f, -10f - spikes, 28f, 4f, 16f, 19f, -13f, 19f, edge = edge)
            box(fur, -25f, -4f, 50f, 20f, 10f)
            for (s in -1..1 step 2) {
                val x = 11f * s
                val y = -12f - 4f * age + s * .15f * wave
                line(ink, x, -4f, x, y, 6.4f)
                dot(cream, x, y, 8.5f, edge)
                eye(x + 1f, y, 4.8f, 5.6f, -s.toFloat())
            }
            if (pet.type == PetType.CLIFF) crystal(0f, -10f, 6f)
            else if (pet.type == PetType.CINDER) leaf(glow, 0f, -5f, .2f * wave, -23f, 10f)
            else arc(glow, 0f, -5f, 6f, 6f, 179f, 265f, 3.5f)
            arc(ink, 1f, 4f, 8f, 5f, 10f, 155f, 2.5f)
        }
        for (s in -1..1 step 2) {
            val hand = if (s > 0) front else Offset(-32f + 6f * pose.load, 6f - pose.cheer * 11f + dy)
            limb(center, Offset(hand.x * .78f, hand.y + 11f), hand, shade, 6f)
            scope.withTransform({
                translate(hand.x, hand.y)
                rotate(s * (17f - wave * .86f), Offset.Zero)
            }) {
                val gap = 4f + 5f * pose.load - 4f * pose.reach
                val tip = -22f - age * 3f
                fill(fur) {
                    moveTo(-12f, -4f)
                    lineTo(-6f - gap, tip)
                    lineTo(0f, -9f)
                    lineTo(6f + gap, tip)
                    cubicTo(24f, 3f, 6f, 12f, 0f, 10f)
                    quadraticTo(-12f, 9f, -12f, -4f)
                }
                if (last > .01f) crystal(0f, 0f, last * 6f, gold)
                else oval(glow, -3f, 0f, 4.2f, 2.3f)
            }
        }
    }

    private fun bear() {
        val body = Offset(dx * .68f, 15f + dy * .72f)
        for (s in -1..1 step 2) oval(shade, s * 16f, 35f, 13f, 7f, edge)
        box(shade, body.x - 26f, body.y - 17f, 52f, 37f - dy * .61f, 14f, edge)
        box(fur, body.x - 20f, body.y - 11f, 40f, 25f, 10f)
        poly(glow, body.x - 14f, body.y, body.x, body.y + 4f, body.x + 16f, body.y - 1f,
            body.x, body.y + 12f)
        for (s in -1..1 step 2) {
            val fist = if (s > 0) front + Offset(1f - 2f * pose.reach, 0f)
                else Offset(-27f + dx, 20f - 16f * pose.cheer - 7f * pose.load)
            val shoulder = Offset(body.x + 21f * s, body.y - 5f)
            limb(shoulder, Offset(s * 30f + dx, body.y + 4f), fist, fur, 14f)
            if (first > .01f) {
                val x = shoulder.x
                poly(glow, x - 8f, shoulder.y, x + 2f * s, shoulder.y - 13f * first,
                    x + 14f * s, shoulder.y - 8f * first, x + 15f * s,
                    shoulder.y + first * 6f, x, shoulder.y + 5f, edge = 2.2f)
            }
            dot(fur, fist.x, fist.y, 11f, edge)
            dot(shade, fist.x, fist.y + 2f, 5f)
            for (i in -1..1) dot(cream, fist.x + i * 4.7f, fist.y - 4.5f + i * i, 2.2f)
        }
        head {
            for (s in -1..1 step 2) {
                val x = s * (19f + age)
                dot(shade, x, -14f, 10f, edge)
                dot(glow, x, -14f, 5.4f)
                when (pet.type) {
                    PetType.STORM -> {
                        box(ink, x - 8f, -23f, 16f, 15f, 3f)
                        box(glow, x - 5f, -21f, 10f, 9f, 2f)
                    }
                    PetType.GROVE -> leaf(moss, x, -16f, x + 8f * s, -28f, 12f)
                    else -> for (j in 0..1) dot(cream, x + 5f * j * s, -19f - 3f * j, 2.4f)
                }
            }
            box(fur, -23f, -18f, 46f, 35f, 14f, edge)
            for (s in -1..1 step 2) {
                eye(2f + 12f * s, -3f, 3.6f, 4.2f, -s.toFloat())
                line(ink, 2f + 7f * s, -8f, 2f + 16f * s, -9f - 4f * pose.load, 3.1f)
            }
            oval(cream, 3f, 7f, 13f, 9f)
            oval(ink, 3f, 4f, 6.5f, 4f)
            line(ink, 3f, 6f, 3f, 11f, 2f)
            line(ink, -1f, 11f, 8f, 11f, 2f)
            if (last > .01f) {
                for (s in -1..1 step 2) poly(gold, s * 14f, -19f, s * 13f,
                    -18f - 12f * last, s * 6f, -22f, 0f, -19f - 14f * last, 0f, -15f, edge = 2f)
                crystal(0f, -15f, 5f * last)
            }
        }
    }

    private fun hare() {
        val body = Offset(-5f + dx * .7f, 17f + dy)
        dot(cream, body.x - 22f, body.y + 4f, 9f, edge)
        oval(shade, body.x - 4f, body.y + 4f, 16f, 17f, edge)
        oval(fur, body.x + 6f, body.y, 14f, 17f, edge)
        oval(cream, body.x + 11f, body.y + 4f, 6f, 10f)
        oval(fur, -10f - pose.reach * 7f, 35f - pose.reach * 2f, 15f, 5.8f, edge)
        val knee = body + Offset(8f + pose.reach * 15f, 2f - 4f * pose.load)
        limb(body, knee, front, fur, 9.7f)
        scope.rotate(-20f * pose.reach, front) {
            oval(fur, front.x, front.y, 12f, 6f, edge)
            oval(rose, front.x + 3f, front.y, 6f, 2.2f)
        }
        head {
            for (s in -1..1 step 2) {
                val root = Offset(s * 8f, -11f)
                val angle = s * (10f + 3f * first) - wave * 1.4f - if (s < 0 && pet.type == PetType.BREEZE) 36f else 0f
                scope.rotate(angle, root) {
                    val tip = -39f - 3f * age
                    oval(fur, root.x, (root.y + tip) / 2f, 7.6f, (root.y - tip) * .5f + 2f, edge)
                    oval(rose, root.x, (root.y + tip) / 2f, 3.7f, (root.y - tip) * .37f)
                    when (pet.type) {
                        PetType.STORM -> poly(glow, root.x - 6f, tip + 5f, root.x + 6f, tip + 1f,
                            root.x, tip + 9f, root.x + 5f, tip + 8f, root.x - 5f, tip + 16f, edge = 1.4f)
                        PetType.BREEZE -> arc(cream, root.x, tip + 4f, 8f, 5f, -54f, 270f, 3.5f)
                        else -> dot(glow, root.x, tip + 3f, 4f, 1.8f)
                    }
                    if (last > .01f) leaf(glow, root.x, tip + 19f, root.x + 15f * s * last,
                        tip + 9f, 8f * last)
                }
            }
            oval(fur, 0f, 0f, 20f, 17f, edge)
            for (s in -1..1 step 2) {
                eye(4f + 9f * s, -2f, 3.7f, 6.3f, -s.toFloat())
                oval(rose, 3f + 13f * s, 5f, 3.8f, 1.9f)
            }
            box(cream, 4f, 8f, 6f, 6f, 1.7f, 1.3f)
            poly(ink, 2f, 4f, 11f, 4f, 7f, 8f)
            for (s in -1..1 step 2) arc(ink, 7f + 3f * s, 7f, 3f, 2.5f, 0f, 180f, 1.5f)
        }
        oval(fur, body.x, body.y + 3f - 9f * pose.cheer, 6f, 8f, 2.4f)
        if (first > .01f) crystal(body.x + 12f, body.y + 1f, 6f * first, gold)
    }

    private fun owl() {
        for (s in -1..1 step 2) {
            for (i in -1..1) oval(gold, 11f * s + 4f * i, 36f, 3.3f, 4.8f, 1.7f)
        }
        val chest = Offset(dx * .67f, 14f + dy)
        oval(shade, chest.x, chest.y, 23f, 21f, edge)
        oval(cream, chest.x + 1f, chest.y + 3f, 17f, 17f)
        for (i in 0..2) for (j in -1..1) {
            val x = chest.x + 8f * j + i % 2
            val y = chest.y + i * 5f + 1f - 2f * j * j
            poly(fur, x - 4f, y, x + 4f, y, x, y + 4f)
        }
        for (s in -1..1 step 2) {
            val tip = if (s == 1) front else Offset(-24f + dx - 10f * pose.reach,
                29f + dy - 17f * pose.load - 29f * pose.cheer)
            val start = chest + Offset(14f * s, -6f)
            leaf(fur, start.x, start.y, tip.x, tip.y, 18f, edge)
            for (i in 0..2) {
                val reach = .46f + i * .21f
                val x = start.x + (tip.x - start.x) * reach
                val y = start.y + (tip.y - start.y) * reach
                leaf(if (i == 0) glow else shade, x - s * 3f, y - 4f,
                    x + s * (6f + 3f * first), y + 5f, 7f)
            }
        }
        head {
            for (s in -1..1 step 2) {
                val x = (23f + 5f * first) * s
                val y = -23f - age * 3f - pose.load * 4f
                when (pet.type) {
                    PetType.STORM -> poly(shade, 6f * s, -12f, x, y, 20f * s, -11f, 30f * s,
                        -15f, 22f * s, 1f, edge = 2.4f)
                    PetType.TIDE -> {
                        leaf(fur, s * 12f, -10f, x, y + 6f, 18f)
                        crystal(x, y + 4f, 5.1f)
                    }
                    else -> {
                        leaf(cream, 8f * s, -8f, x + s * 5f, y, 15f)
                        leaf(fur, 12f * s, -3f, x + 9f * s, y + 12f, 12f)
                    }
                }
            }
            oval(shade, 0f, 0f, 27f, 20f, edge)
            for (s in -1..1 step 2) {
                val x = 11f * s
                oval(cream, x, 1f, 13f, 15f)
                dot(gold, x, 1f, 9.4f, 2f)
                eye(x + 1f, 1f, 6.5f, 7.2f, -s.toFloat())
                leaf(glow, 0f, -6f, s * 23f, -13f - age * 3f, 7f)
            }
            poly(gold, -4f, 6f, 1f, 3f, 6f, 7f, 1f, 15f, edge = 1.8f)
            if (last > .02f) crystal(0f, -15f, last * 7f)
        }
    }

    private fun cat() {
        val rump = Offset(-15f + dx * .6f, 18f + dy)
        val end = Offset(-30f + wave * .43f, -17f - 6f * age)
        fun tail(color: Color, width: Float) {
            outline.reset()
            outline.moveTo(rump.x, rump.y)
            outline.cubicTo(-45f, 26f, -47f, end.y - 12f, end.x, end.y)
            scope.drawPath(outline, color, style = Stroke(width))
        }
        tail(ink, 12.4f)
        tail(shade, 8f)
        when (pet.type) {
            PetType.GROVE -> for (i in -1..1) leaf(if (i == 0) rose else glow, end.x, end.y + 4f,
                end.x + 13f * i, end.y - 12f + i * i * 4f, 10f)
            PetType.CINDER -> {
                leaf(rose, end.x, end.y + 6f, end.x - 7f, end.y - 15f, 17f)
                leaf(glow, end.x, end.y + 5f, end.x + 5f, end.y - 7f, 10f)
            }
            else -> poly(glow, end.x - 1f, end.y + 4f, end.x + 11f, end.y - 7f,
                end.x + 4f, end.y - 6f, end.x + 7f, end.y - 16f, end.x - 8f, end.y, edge = 2f)
        }
        oval(shade, rump.x, rump.y, 14f, 13f, edge)
        oval(fur, dx, 21f + dy * .65f, 22f, 10f, edge)
        limb(rump, Offset(-11f, 27f), Offset(-24f, 35f), shade, 8f)
        oval(fur, -22f, 36f, 8f, 4.3f, 2f)
        val shoulder = Offset(13f + dx, 21f + dy)
        limb(shoulder, Offset(4f + dx, 28f), Offset(6f, 35f), shade, 7f)
        limb(shoulder, (shoulder + front) * .5f + Offset(-3f, 5f), front, fur, 7.6f)
        oval(cream, front.x, front.y, 6.5f, 5f, 2f)
        if (pose.reach > .2f || last > .2f) {
            for (i in -1..1) line(ink, front.x + 3f, front.y + 2f * i,
                front.x + 9f, front.y + 4f * i, 1.9f)
        }
        head {
            val top = -24f - age * 3f
            fill(fur) {
                moveTo(-20f, -4f)
                lineTo(-17f, top)
                lineTo(-5f, -14f)
                quadraticTo(0f, -15f, 7f, -13f)
                lineTo(20f, top + 1f)
                lineTo(21f, 1f)
                cubicTo(21f, 21f, -26f, 21f, -20f, -4f)
            }
            for (s in -1..1 step 2) {
                poly(rose, 10f * s, -10f, 16f * s, top + 7f, 16f * s, -7f)
                val x = 3f + 9f * s
                oval(glow, x, 0f, 6.3f, 6f)
                eye(x, 0f, 2.7f, 5.6f, -s.toFloat())
                line(ink, 3f + 14f * s, 6f, 3f + 25f * s, 3f, 1.8f)
                line(ink, 3f + 14f * s, 8f, 3f + 25f * s, 10f, 1.8f)
                if (last > .01f) leaf(glow, s * 16f, -10f, s * 27f, -12f - 10f * last, 9f * last)
            }
            poly(ink, 1f, 5f, 8f, 5f, 4f, 8f)
            for (s in -1..1 step 2) arc(ink, 4f + 3f * s, 8f, 3f, 2.4f, 0f, 180f, 1.7f)
            if (first > .01f) crystal(3f, -9f, 4.7f * first)
        }
    }

    private fun dragon() {
        val hip = Offset(-7f + dx * .65f, 21f + dy * .71f)
        val wing = Offset(hip.x, hip.y - 10f)
        scope.rotate(wave * .9f, hip) {
            fill(shade) {
                moveTo(hip.x + 4f, hip.y - 6f)
                quadraticTo(-34f, 33f, -42f, 5f)
                cubicTo(-50f, 40f, -13f, 38f, hip.x + 5f, hip.y + 8f)
            }
            leaf(glow, -41f, 13f, -46f, -4f - first * 7f, 11f)
        }
        scope.withTransform({
            translate(wing.x, wing.y)
            rotate(-wave * 1.37f, Offset.Zero)
        }) {
            val x = -33f - age * 2.6f
            val y = -33f - age * 5f
            fill(shade) {
                moveTo(1f, 8f)
                lineTo(-11f, y - 1f)
                lineTo(x, y + 4f)
                quadraticTo(x + 8f, y + 11f, x, -8f)
                quadraticTo(-21f, -12f, -21f, 1f)
                quadraticTo(-8f, -6f, 1f, 8f)
            }
            poly(fur, -4f, 1f, -13f, y + 4f, x + 5f, y + 7f, edge = 1.9f)
            line(glow, -12f, y + 3f, -21f, -3f, 2.6f)
            if (last > .01f) crystal(-12f, y + 3f, 6f * last, gold)
        }
        oval(fur, hip.x, hip.y, 19f, 13f, edge)
        limb(hip, Offset(-15f, 30f), Offset(-12f, 36f), shade, 8.5f)
        limb(hip, Offset(5f, 28f), Offset(12f, 36f), fur, 8.5f)
        val neck = Offset(12f + dx, 14f + dy)
        limb(hip, neck, rig.head, fur, 16f)
        limb(hip + Offset(5f, 3f), neck + Offset(3f, 2f), rig.head + Offset(3f, 0f), cream, 6.5f)
        head {
            when (pet.type) {
                PetType.BREEZE -> for (i in 0..2) dot(cream, -14f + 8f * i, -10f - i * 6f, 9f, 2.3f)
                PetType.CLIFF -> for (i in 0..2) crystal(-16f + i * 9f, -17f - i * 3f, 7f + first * 2f)
                else -> {
                    leaf(glow, -6f, -7f, -23f, -24f - 4f * first, 11f)
                    leaf(cream, 2f, -9f, -3f, -27f, 8f)
                }
            }
            fill(fur) {
                moveTo(-17f, 0f)
                cubicTo(-17f, -20f, 10f, -22f, 15f, -3f)
                quadraticTo(28f, -3f, 22f, 8f)
                cubicTo(18f, 19f, -20f, 17f, -17f, 0f)
            }
            poly(shade, -12f, -4f, -24f, -10f, -22f, 0f, -27f, 3f, -13f, 8f, edge = 2f)
            eye(3f, -3f, 5.2f, 6f)
            line(ink, -4f, -12f, 9f, -9f, 2.8f)
            dot(ink, 19f, 1f, 1.8f)
            line(ink, 7f, 7f, 22f, 5f, 2.2f)
            poly(cream, 11f, 6f, 16f, 6f, 14f, 11f)
            if (last > .01f) leaf(glow, 7f, 9f, -14f, 10f + 16f * last, 5f * last)
        }
    }
}
