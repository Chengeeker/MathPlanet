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
        15f * pose.recoil + 12f * pose.cheer + 8f * pose.flick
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
        val rock = pet.type == PetType.CLIFF
        val fire = pet.type == PetType.CINDER
        val tail = back + Offset(-8f, -1f)
        scope.rotate(wave * .74f, tail) {
            when {
                rock -> {
                    poly(shade, tail.x, tail.y + 6f, -37f, 13f, -43f, 4f, -36f, -4f,
                        -30f, 2f, tail.x + 4f, tail.y - 4f)
                    crystal(-36f, 4f, 6.2f)
                }
                fire -> {
                    fill(rose) {
                        moveTo(tail.x + 3f, tail.y + 6f)
                        quadraticTo(-47f, 18f, -46f, 1f)
                        lineTo(-39f, 5f)
                        lineTo(-42f - 3f * first, -13f - 10f * first)
                        quadraticTo(-23f, -1f, tail.x + 3f, tail.y + 6f)
                    }
                    leaf(gold, tail.x, tail.y + 4f, -38f, -1f - 8f * first, 9f, 0f)
                }
                else -> {
                    leaf(cream, tail.x, tail.y, -42f - first * 3f, 5f - age * 7f, 13f)
                    if (first > .01f) leaf(glow, tail.x, tail.y, tail.x - first * 19f,
                        tail.y + 9f * first, 10f * first)
                }
            }
        }
        for (i in 0..3) {
            val fore = i % 2 == 1
            val near = i >= 2
            val root = if (fore) chest else back
            val lifted = if (near && fore) maxOf(pose.reach, pose.cheer) else 0f
            val hoof = Offset((if (fore) 10f else -20f) + (if (near) 5f else -5f) + 9f * lifted,
                (if (near) 37f else 34f) - lifted * 11f)
            val knee = Offset(hoof.x + (if (fore) -4f else 5f) + lifted * 4f, 27f - lifted * 7f)
            limb(root, knee, hoof, if (near) fur else shade, if (rock) 7.3f else 4.2f)
            oval(ink, hoof.x + 1f, hoof.y, 4.4f, 3.2f)
        }
        val spine = back + Offset(3f, -6f)
        scope.withTransform({
            translate(spine.x, spine.y)
            rotate(wave * .46f, Offset.Zero)
        }) {
            when {
                rock -> {
                    // A ridge of green quartz broadens into a geode on the armour.
                    val depth = 6f + 12f * first + 6f * last
                    poly(shade, -16f, 8f, -15f, -depth * .60f, -4f, -depth, 8f, -depth * .44f,
                        13f, 6f, edge = 2.5f)
                    poly(glow, -15f, -depth * .60f, -4f, -depth, -4f, 1f, -12f, 2f)
                    if (last > .01f) {
                        crystal(-14f, -24f * last, last * 14f, moss)
                        crystal(5f, -18f * last, last * 9f)
                    }
                }
                fire && last > .01f -> {
                    // The last form has feathered wings that lift with the launch.
                    for (i in 0..2) {
                        val x = -last * (32f - 4f * i)
                        val y = last * (-38f + 13f * i)
                        leaf(if (i == 1) gold else glow, 7f, 4f, x, y, last * 15f)
                    }
                }
                !fire && first > .01f -> {
                    leaf(moss, 0f, 2f, -14f * first, -24f * first, 16f * first)
                    leaf(glow, 0f, 3f, 5f * first, -14f * first, 13f * first)
                    if (last > .01f) {
                        val bud = Offset(-14f - last * 5f, -19f - last * 7f)
                        line(moss, -9f, -7f, bud.x, bud.y, 4.2f)
                        for (i in -1..1 step 2) {
                            oval(cream, bud.x + 6f * i * last, bud.y, 6.5f * last, 5f * last, 2f * last)
                            oval(cream, bud.x, bud.y + 6f * i * last, 5f * last, 6.5f * last, 2f * last)
                        }
                        dot(gold, bud.x, bud.y, 5f * last, 2f * last)
                    }
                }
            }
        }
        oval(shade, -6f + .6f * dx, 15f + dy * .69f, 23f, if (rock) 15f else 12f, edge)
        oval(fur, -7f + .6f * dx, 13f + dy * .69f, 20.5f, 9.4f)
        when {
            rock -> crystal(back.x + 5f, back.y - 2f, 6f + age, moss)
            fire -> leaf(gold, back.x - 8f, back.y + 1f, back.x + 12f, back.y - 5f, 7f)
            else -> for (i in 0..2) dot(cream, back.x + 6f * i, back.y - 1f - 4f * (i % 2), 2.5f)
        }
        limb(chest, Offset(chest.x + 1f, 7f + dy), rig.head, fur, 12f)
        if (first > 0f) {
            leaf(glow, chest.x, chest.y, chest.x - first * 15f, chest.y + first * 10f, 9f * first)
            crystal(chest.x + 4f, chest.y + 4f, 6f * first, gold)
        }
        head {
            for (s in -1..1 step 2) {
                val ear = s * (if (rock) 25f else 27f + age)
                val tilt = (if (rock) 6f else if (fire) -18f else -12f) + .21f * wave + s * 4f * pose.flick
                leaf(fur, 8f * s, -5f, ear, tilt, 13f)
                leaf(cream, 10f * s, -6f, ear * .83f, tilt * .84f, 6f, 0f)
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
                if (last > .02f) when {
                    rock -> crystal(fork, -27f, last * 9f, moss)
                    fire -> crystal(fork, -27f, last * 9f, rose)
                    else -> {
                        leaf(glow, fork, -27f, fork + s * last * 9f, -27f - 7f * last, 9.5f * last)
                        leaf(fur, fork, -27f, fork - s * last * 5f, -27f - 8f * last, 7f * last)
                    }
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
        val fire = pet.type == PetType.CINDER
        val surf = pet.type == PetType.TIDE
        val body = Offset(-6f + dx * .68f - age, 17f + dy * .6f)
        val a = first.coerceAtMost(1f)
        val b = last.coerceAtMost(1f)
        val coat = if (surf) cream else fur
        scope.rotate(wave * .37f, Offset(-21f, 8f)) {
            when {
                fire -> {
                    // The raccoon's ringed plume carries a single growing lantern.
                    val x = -35f + 5f * a
                    val y = -8f - 17f * a - 2f * b
                    fill(shade) {
                        moveTo(body.x, body.y + 3f)
                        cubicTo(-31f, 33f, -49f, 13f, x - 6f, y)
                        quadraticTo(x, y - 8f, x + 6f, y)
                        quadraticTo(-24f, 8f, body.x, body.y - 4f)
                    }
                    line(ink, -40f + 3f * a, 1f - 10f * a, -29f + 3f * a, -2f - 10f * a, 4.7f)
                    line(ink, -37f, 13f - 8f * a, -26f, 7f - 9f * a, 4.8f)
                    dot(glow, x, y, 9f + 2f * a, edge)
                    line(cream, x - 4f, y - 3f, x - 2f, y - 5f, 3.2f)
                    if (a > .02f) poly(gold, x - 7f * a, y + 4f, x - 14f * a, y - 9f * a,
                        x - 5f * a, y - 6f * a, x, y - 14f * a, x + 7f * a, y - 5f * a,
                        x, y - 9f * a, edge = 2f * a)
                }
                surf -> {
                    // A breaking wave develops a tall faceted frost fan.
                    if (b > .02f) {
                        leaf(fur, -17f, 16f, -18f, 10f - 49f * b, 16f * b)
                        leaf(glow, -13f, 18f, -19f - 28f * b, 23f, 15f * b)
                    }
                    val tip = -9f - a * 20f - b * 5f
                    fill(shade) {
                        moveTo(body.x, body.y)
                        cubicTo(-30f, 30f, -48f, 12f, -43f, tip)
                        lineTo(-30f, tip + 9f)
                        lineTo(-26f, tip + 4f)
                        quadraticTo(-26f, 4f, body.x, body.y)
                    }
                    poly(glow, -42f, tip + 3f, -31f, tip + 12f, -27f, tip + 8f,
                        -22f, 6f, -33f, 1f, -37f, 6f)
                    line(cream, -38f, tip + 9f, -30f, 0f, 3f)
                    if (a < .99f) arc(cream, -35f, -1f, 8f, 7f, 110f, 282f, 4.3f * (1f - a))
                }
                else -> {
                    // Cloud puff, pair of scimitar feathers, then a long windswept cape.
                    if (a > .02f) {
                        leaf(glow, body.x, body.y, -14f - 31f * a, 13f, 17f * a)
                        leaf(fur, -16f, 12f, -14f - 11f * a, 10f - 44f * a, 14f * a)
                    }
                    fill(shade) {
                        moveTo(body.x, body.y)
                        quadraticTo(-39f, 19f, -41f, -8f - 13f * a)
                        quadraticTo(-25f, -1f, body.x, body.y)
                    }
                    val r = 10f - 6f * a
                    dot(cream, -35f, -10f - 7f * a, r + 2f, 2.1f)
                    dot(cream, -26f, -7f, r * .82f)
                    arc(shade, -35f, -10f - 7f * a, r * .58f, r * .58f, 180f, 212f, 2.3f)
                }
            }
        }
        limb(body, Offset(-15f - age, 27f), Offset(-22f - age * 3f, 36f), shade, if (fire) 10f else 7f)
        limb(body, Offset(-3f, 27f), Offset(3f, 34f), shade, 7f)
        oval(coat, body.x, body.y, 19f + 2f * age, if (fire) 16f else 12f, edge)
        oval(if (surf) fur else shade, body.x - 10f, body.y + 4f, 10f, 10f)
        limb(Offset(9f + dx, 16f + dy), Offset(front.x - 8f, 24f + dy - 8f * pose.reach), front, fur, 7f)
        oval(cream, front.x, front.y, 6.7f, 5.2f, 2f)
        val collar = Offset(3f + dx, 12f + dy)
        if (!fire && !surf && b > .01f) {
            val length = 42f * b
            poly(rose, collar.x, collar.y, collar.x - length, collar.y - 16f * b + wave * .16f,
                collar.x - length + 6f * b, collar.y - 7f * b,
                collar.x - length + 1f, collar.y - b, collar.x, collar.y + 7f, edge = 2f * b)
        }
        poly(if (surf) fur else cream, 1f + dx, 4f + dy, 17f + dx, 9f + dy, 12f + dx, 22f + 7f * a,
            5f + dx, 19f + dy, -3f + dx - 6f * a, 21f, edge = 2f)
        head {
            for (s in -1..1 step 2) {
                when {
                    fire -> {
                        if (b > .01f) {
                            poly(gold, 4f * s, -11f, 12f * s, -14f - 20f * b,
                                18f * s, -18f, (14f + 14f * b) * s, -22f, (17f + 5f * b) * s, -7f,
                                (16f + 14f * b) * s, 2f, 16f * s, 10f + 8f * b, 10f * s, 5f, edge = edge * b)
                        }
                        dot(shade, 15f * s, -14f - 4f * a, 8.7f, edge)
                        dot(cream, 15f * s, -14f - 4f * a, 5.2f)
                    }
                    surf -> {
                        val top = -20f - 14f * a + s * wave * .11f
                        poly(shade, 3f * s, -12f, 15f * s, top, 18f * s, -16f,
                            25f * s, top + 5f, 18f * s, 0f, edge = edge)
                        poly(glow, 11f * s, -13f, 15f * s, top + 6f, 17f * s, -7f)
                    }
                    else -> {
                        val top = -29f - 6f * a + s * wave * .11f
                        poly(shade, 1f * s, -12f, 20f * s, top, 18f * s, -2f, edge = edge)
                        poly(cream, 9f * s, -12f, 17f * s, top + 9f, 16f * s, -4f)
                    }
                }
            }
            if (fire) oval(fur, 0f, -1f, 22f, 18f, edge) else fill(coat) {
                moveTo(-19f, -2f)
                cubicTo(-17f, -24f, 16f, -25f, 19f, -4f)
                lineTo(23f, 5f)
                lineTo(7f, 16f)
                lineTo(-3f, 14f)
                lineTo(-23f - 3f * a, 7f)
                lineTo(-18f, 4f)
                lineTo(-25f, 1f)
            }
            if (fire) {
                poly(ink, -19f, -8f, -2f, -5f, 5f, -1f, 20f, -9f, 18f, 4f,
                    11f, 8f, 4f, 4f, -9f, 9f, -17f, 5f)
                oval(cream, -5f, -2f, 6f, 6.8f)
                oval(cream, 12f, -3f, 5f, 6f)
            } else if (surf) {
                for (s in -1..1 step 2) poly(fur, 17f * s, -7f, 10f * s, -10f,
                    17f * s, 1f, 21f * s, 0f)
            }
            poly(if (surf) glow else cream, -19f, 5f, -4f, 4f, 5f, 6f, 18f, 3f, 20f, 5f, 7f, 14f, -3f, 12f)
            eye(-5f, -2f, 3.9f, 4.6f)
            eye(12f, -3f, 3.1f, 4.3f, -1f)
            poly(ink, 4f, 5f, 13f, 4f, 9f, 9f)
            arc(ink, 6f, 8f, 4f, 3f, 8f, 135f, 1.6f)
            if (fire) {
                if (a > .02f) dot(glow, 3f, -12f, 4.9f * a, 1.8f * a)
            } else if (surf) {
                if (b > .02f) crystal(2f, -13f - b * 6f, 11f * b, fur)
            } else if (b > .02f) {
                poly(shade, -16f, -10f, -10f, -12f - 13f * b, -16f, -11f - 19f * b,
                    9f, -11f - 10f * b, 19f, -10f, 6f, -13f, edge = 2.2f * b)
                crystal(4f, -15f, 5.8f * b, gold)
            }
        }
    }

    // Otters sit on a paddle tail. Whisker pads and a shell held against
    // the chest stay visible while the free flipper sweeps forward.
    private fun otter() {
        val a = first.coerceAtMost(1f)
        val b = last.coerceAtMost(1f)
        val leafy = pet.type == PetType.GROVE
        val spark = pet.type == PetType.STORM
        val body = Offset(-5f + dx * .48f - 2f * a, 24f + dy * .58f)
        val cargo = Offset(-5f + dx * .64f - 5f * a, 25f + dy * .45f)
        scope.rotate(wave * .44f, Offset(-19f, 15f)) {
            if (spark) {
                // A ring-shaped magnetic tail unfolds into a single zigzag bolt.
                val x = -32f + 3f * a
                val y = -5f - 10f * a - 9f * b
                poly(shade, body.x, 30f, -33f, 28f, -44f, 12f - 6f * a, -34f, 10f - 8f * a,
                    x - 5f, y, x + 4f, y, -21f, 12f, -31f, 14f, body.x, 19f, edge = edge)
                if (a > .02f) poly(glow, -38f, 8f, -34f, 7f - 19f * a, -23f, 10f,
                    -33f, 12f, -26f, 21f, -39f, 9f, edge = 1.8f * a)
                if (b > .02f) poly(gold, x, y + 6f, x - 13f * b, y - 10f * b, x, y - 4f,
                    x + 5f * b, y - 16f * b, x + 9f, y + 4f, edge = 2f * b)
                val ring = 12f - 3f * a - 3f * b
                arc(ink, x, y, ring, ring, 34f, 292f, 8.5f)
                arc(glow, x, y, ring, ring, 34f, 292f, 4f)
            } else {
                val end = if (leafy) -6f else 11f - a * 13f
                fill(shade) {
                    moveTo(body.x, 31f)
                    cubicTo(-27f, 42f, -49f, 31f, -43f, end)
                    quadraticTo(-33f, 11f, body.x, 17f)
                }
                if (leafy) {
                    leaf(glow, -33f, 17f, -42f, end - 6f, 10f)
                    leaf(fur, -36f, 15f, -27f, end - 1f, 11f)
                } else {
                    leaf(glow, -36f, 19f, -45f, 7f - 14f * a, 12f)
                    if (a > .01f) leaf(fur, -35f, 15f, -32f, 8f - 24f * a, 13f * a)
                }
            }
        }
        oval(shade, body.x, body.y, 22f + a * 3f, 15f, edge)
        oval(cream, body.x + 5f, body.y, 17f, 12f)
        oval(fur, -18f - a * 4f, 35f, 10f, 5f, 2.3f)
        oval(fur, 11f, 36f, 9f, 4f, 2.3f)
        val grip = cargo - Offset(if (leafy) 8f else 11f, 0f)
        limb(body - Offset(8f, 6f), body - Offset(16f, -1f), grip, fur, 9f)
        when {
            leafy -> {
                // A little reed sprouts a bamboo paddle. The hand and shaft pivot together.
                scope.withTransform({
                    translate(grip.x, grip.y)
                    rotate(-17f + .14f * wave, Offset.Zero)
                }) {
                    val y = -15f - 29f * a - 6f * b
                    line(ink, 0f, 9f, 0f, y, 8f)
                    line(gold, 0f, 9f, 0f, y, 3.8f)
                    if (a > .02f) {
                        line(ink, -3f, y + 9f, 3f, y + 9f, 2.5f * a)
                        line(ink, -3f, y + 19f, 3f, y + 19f, 2.5f * a)
                    }
                    leaf(fur, 0f, y + 4f, -8f, y - 9f, 9f)
                    leaf(glow, 0f, y + 5f, 11f, y - 5f, 10f)
                }
                oval(fur, grip.x, grip.y, 6f, 5f, 2.1f)
            }
            spark -> {
                val r = 6f + 3f * a
                val x = cargo.x
                val y = cargo.y - 2f
                arc(ink, x, y, r, r, -11f, 202f, 10f)
                arc(gold, x, y, r, r, -11f, 202f, 5f)
                for (s in -1..1 step 2) {
                    box(if (s == 1) rose else glow, x + r * s - 3.8f, y - 5f, 7.6f, 8f, 1.5f, 2f)
                }
            }
            else -> {
                // A pearl becomes a scallop, then a broad guard's shield.
                val x = cargo.x - b * 3f
                val y = cargo.y
                if (a > .02f) {
                    val r = 13f * a + b * 3f
                    fill(shade, edge * a) {
                        moveTo(x - r, y - 4f)
                        quadraticTo(x - r, y - r, x - .43f * r, y - .71f * r)
                        quadraticTo(x, y - 1.42f * r, x + .43f * r, y - .71f * r)
                        quadraticTo(x + r, y - r, x + r, y - 4f)
                        quadraticTo(x + r, y + .56f * r, x, y + .85f * r)
                        quadraticTo(x - r, y + .56f * r, x - r, y - 4f)
                    }
                    for (s in -1..1 step 2) line(glow, x + r * s * .74f, y - r * .33f,
                        x, y + .63f * r, 2.7f * a)
                }
                dot(glow, x, y, 8f - a + b, edge)
                dot(cream, x - 2f, y - 2f, 3.4f)
            }
        }
        head {
            for (s in -1..1 step 2) {
                val x = s * 18f
                if (spark) {
                    val y = -11f - 2f * a
                    val tip = y - 19f * a - 5f * b + .09f * s * wave
                    if (a > .02f) poly(glow, x, y, 25f * s, y - 10f * a,
                        22f * s, y - 11f * a, 20f * s, tip, 11f * s, y, edge = 2.3f * a)
                    dot(shade, x, y, 9f, edge)
                    dot(glow, x, y, 5.3f)
                    dot(ink, x, y, 2.9f)
                } else {
                    dot(shade, x, -12f, 6.7f, edge)
                    dot(rose, x, -12f, 3.7f)
                }
            }
            oval(fur, 0f, 0f, 22f + a * 2f, if (leafy) 17f else 19f, edge)
            when {
                leafy -> {
                    val tip = -22f - 7f * a
                    leaf(moss, -2f, -14f, -15f, tip - 5f, 12f)
                    leaf(glow, -4f, -14f, 9f, tip, 11f)
                    if (a > .02f) {
                        val w = 14f + 14f * a
                        fill(moss, 2.4f * a) {
                            moveTo(-w, -10f)
                            lineTo(-w, -10f - 14f * b)
                            lineTo(-13f, -13f - 4f * b)
                            quadraticTo(1f, -12f - a * 20f - b * 13f, 14f, -13f - 4f * b)
                            lineTo(w, -10f - 14f * b)
                            lineTo(w, -10f)
                        }
                        if (b > .03f) poly(ink, -w, -10f, -w, -10f - 13f * b,
                            0f, -10f - b * 4f, w, -10f - 13f * b, w, -10f)
                        line(gold, -w + 2f, -10f, w - 2f, -10f, 3f * a)
                        crystal(1f, -18f, 6.4f * b, gold)
                    }
                }
                spark -> {
                    poly(shade, -21f, -9f, -5f, -10f, 6f, -6f, 21f, -10f,
                        19f, 2f, -13f, 3f, edge = 1.9f)
                    if (b > .01f) poly(gold, -8f, -12f, 1f, -14f - 23f * b, 7f, -13f - 11f * b,
                        6f + 9f * b, -14f - 12f * b, 5f, -10f, edge = 2.2f * b)
                    crystal(3f, -13f, 5f * (1f - b), gold)
                }
                else -> {
                    if (a > .01f) {
                        val y = -16f - 18f * a - 5f * b
                        fill(shade, edge * a) {
                            moveTo(-12f, -13f)
                            quadraticTo(-11f, y, 11f, y)
                            quadraticTo(2f, y + 9f, 11f, -14f)
                        }
                        if (b > .01f) {
                            for (s in -1..1 step 2) leaf(gold, s * 9f, -13f, s * 23f,
                                -14f - 16f * b, 11f * b)
                            arc(ink, 0f, -9f, 21f, 14f, 183f, 174f, 7f * b)
                            arc(glow, 0f, -9f, 21f, 14f, 183f, 174f, 3.2f * b)
                        }
                    }
                    crystal(3f, -13f, 4.9f + 2f * a)
                }
            }
            for (s in -1..1 step 2) {
                val x = 5f + 7.2f * s
                val pupil = 5f + s * 11f
                if (spark) oval(cream, pupil, -4f, 5.4f, 5.1f)
                eye(pupil, -4f, 3.7f, 4.1f, -s.toFloat())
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
        oval(fur, front.x, front.y, 6f - .9f * pose.reach, 5f, 2f)
        line(glow, front.x - 3f, front.y, front.x + 3f, front.y - 2f, 2.1f)
    }

    // A side-on songbird with a swept crest, fan tail and a yellow beak.
    // The opening bill, not the eye, emits the breeze and the sleep song.
    private fun finch() {
        val body = Offset(-3f + dx * .74f, 10f + dy)
        val fire = pet.type == PetType.CINDER
        val chime = pet.type == PetType.STORM
        // Distinct tail profiles still read at field-guide size. The attachment
        // follows the pelvis as the feet push off and the wings brake the jump.
        scope.withTransform({
            translate(body.x - 9f, body.y + 6f)
            rotate(wave * .69f, Offset.Zero)
        }) {
            when {
                fire -> {
                    val span = 28f + 5f * first
                    val flame = 19f + 17f * first + 10f * last
                    fill(rose) {
                        moveTo(0f, 7f)
                        quadraticTo(-span, 11f, -span, -7f)
                        lineTo(-span + 6f, -4f)
                        quadraticTo(-span - 2f, -flame * .57f, -span + 4f, -flame)
                        quadraticTo(-span + 10f, -flame * .65f, -10f, -flame * .56f)
                        lineTo(-12f, -flame * .8f)
                        quadraticTo(7f, -flame * .3f, 0f, 7f)
                    }
                    leaf(gold, -3f, 4f, -span + 8f, -flame * .59f, 14f)
                }
                chime -> {
                    val x = -32f - 4f * first
                    val h = 11f + 4f * age
                    poly(gold, 5f, 0f, -14f, -h, -12f, -4f, x, -h - 2f,
                        -24f, 1f, x + 3f, 5f, -3f, 12f)
                    if (first > .01f) leaf(glow, -6f, 6f, -6f - 28f * first,
                        6f + 11f * first, first * 10f)
                }
                else -> {
                    leaf(shade, 3f, 5f, -26f - 8f * first, -5f - 20f * first, 12f)
                    leaf(fur, 2f, 6f, -34f - 4f * first, 3f - 10f * first, 12f)
                    leaf(cream, 7f, 4f, -28f - 6f * last, 14f + last * 6f, 12f)
                }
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
                    leaf(shade, -3f, -11f, -29f - 10f * first, crest + 6f * first, 13f)
                    leaf(cream, 3f, -10f, -16f - wave * .19f - 9f * first, crest - 4f, 11f)
                    if (first > .01f) leaf(gold, 8f, -11f, 6f, -12f - 21f * first, 9f * first)
                }
                PetType.CINDER -> {
                    if (last > .01f) dot(gold, -2f, -16f, 20f * last, edge * last)
                    poly(glow, -13f, -9f, -24f, crest, -8f, -19f,
                        -9f, crest - 5f, 1f, -16f, 9f, crest, 12f, -10f, edge = 2.1f)
                }
                else -> {
                    if (first > .01f) {
                        leaf(fur, -9f, -9f, -9f - 27f * first, -9f - 14f * first, 14f * first)
                        leaf(glow, 6f, -8f, 6f + 19f * first, -8f - 16f * first, 13f * first)
                    }
                    val ping = -9f + .27f * wave
                    line(ink, 0f, -13f, ping, crest, 4f)
                    dot(gold, ping, crest, 8.6f, edge)
                    line(ink, ping - 5f, crest + 2f, ping + 5f, crest + 2f, 2.3f)
                    dot(cream, ping + 2f, crest - 3f, 2f)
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
        if (last > .01f && !fire) {
            scope.withTransform({
                translate(body.x + 18f, body.y + 5f)
                scale(last, last, Offset.Zero)
                rotate(wave * .52f, Offset.Zero)
            }) {
                if (chime) {
                    poly(gold, 0f, -10f, 3.6f, -3.6f, 11f, 0f, 3.6f, 3.6f,
                        0f, 11f, -3.6f, 3.6f, -11f, 0f, -3.6f, -3.6f, edge = 2f)
                    dot(cream, 0f, 0f, 3f)
                } else {
                    // The grown wind courier wears a sealed letter on its chest.
                    poly(cream, -12f, -8f, 12f, -8f, 12f, 8f, -12f, 8f, edge = 2.2f)
                    line(ink, -11f, -7f, 0f, 2f, 1.8f)
                    line(ink, 11f, -7f, 0f, 2f, 1.8f)
                    dot(rose, 0f, 2f, 3.6f, 1.5f)
                }
            }
        }
        val pin = body + Offset(4f, -3f)
        val open = if (chime) 26f * first + 16f * last else if (fire) -18f * first else 9f * first
        val raised = open + (64f - open * .72f) * pose.reach - 20f * pose.load -
            33f * pose.rebound + 27f * pose.cheer + 9f * pose.flick
        scope.withTransform({
            translate(pin.x, pin.y)
            rotate(raised, Offset.Zero)
        }) {
            if (last > .01f) {
                val length = 43f * last
                leaf(if (fire) gold else glow, -3f, 1f, -3f - length * .85f, 1f - length * .58f, 15f * last)
                leaf(fur, -3f, 4f, -3f - length, 4f - length * .18f, 14f * last)
            }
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
        val green = pet.type == PetType.GROVE
        val flying = pet.type == PetType.BREEZE
        val shell = Offset(-8f + dx * .51f, 12f + dy * .53f)
        for (s in -1..1 step 2) {
            val x = s * 18f - 5f
            val spread = if (s > 0) pose.reach * 8f else -pose.load * 3f
            if (flying) {
                val tip = Offset(x + spread - 7f, 37f - 7f * first - .18f * wave)
                leaf(fur, x, 19f, tip.x, tip.y, 16f, edge)
            } else {
                box(shade, x - 10f + spread, 19f, 21f, 20f, 7f, edge)
                for (i in 0..2) dot(cream, x + spread + 5f * i - 4f, 36f, 2.3f, 1.4f)
            }
        }
        limb(shell, Offset(12f + dx, 18f + dy), rig.head, fur, 11f)
        scope.withTransform({
            translate(shell.x, shell.y)
            rotate(7f * pose.reach - 7f * pose.recoil, Offset.Zero)
        }) {
            when {
                flying -> skyShell()
                green -> forestShell()
                else -> islandShell()
            }
        }
        head {
            if (green) leaf(fur, -7f, -7f, -17f, -22f - 3f * age, 13f)
            if (flying) oval(fur, 0f, 0f, 17f, 14f, edge)
            else box(fur, -14f, -14f, 31f, 27f, if (green) 7f else 11f, edge)
            poly(cream, -9f, 7f, 15f, 4f, 12f, 11f, -4f, 11f)
            eye(4f, -2f, 4.6f, 5f)
            if (!flying) line(ink, -3f, -9f, 10f, -7f + 2.6f * pose.load, 3f)
            dot(ink, 13f, 0f, 1.5f)
            line(ink, 3f, 6f, 16f, 5f, 2.2f)
        }
    }

    private fun islandShell() {
        // A nut with a single sprout becomes a ridge, then an island carrying
        // its own windswept pine. The trees rise from the upper contour.
        val peak = -24f - first * 9f
        if (first < .96f) {
            line(ink, -7f, -20f, -11f, -31f, 5.3f)
            leaf(moss, -10f, -28f, 5f, -34f, 10f)
        }
        fill(shade) {
            moveTo(-34f, 10f)
            quadraticTo(-32f, peak + 8f, -15f - 8f * first, peak + 6f * first)
            lineTo(-9f, peak)
            lineTo(4f + first * 6f, peak + 2f * first)
            quadraticTo(21f, peak + 11f, 25f, 9f)
            quadraticTo(-1f, 18f, -34f, 10f)
        }
        poly(fur, -25f, 0f, -14f, peak + 5f, -5f, peak + 2f, 5f, -5f,
            -4f, 7f, edge = 2f)
        poly(glow, -12f, peak + 6f, -6f, peak + 5f, -2f, peak + 17f, -14f, peak + 11f)
        if (first > .02f) scope.withTransform({ scale(first, first, Offset(-4f, -6f)) }) {
            poly(fur, -32f, -1f, -25f, -28f, -15f, -34f, -9f, -11f, -20f, -4f, edge = edge)
            poly(cream, -24f, -26f, -16f, -31f, -14f, -21f, -19f, -24f, -23f, -19f)
            poly(shade, -10f, 1f, 2f, -39f, 14f, -25f, 22f, -5f, edge = edge)
            poly(glow, -1f, -25f, 2f, -36f, 11f, -24f, 5f, -26f, 3f, -21f)
        }
        if (last > .02f) scope.withTransform({ scale(last, last, Offset(-8f, -22f)) }) {
            line(ink, -13f, -22f, -17f, -42f, 6f)
            poly(moss, -33f, -34f, -23f, -44f, -27f, -44f, -15f, -56f,
                -3f, -45f, -8f, -45f, -1f, -34f, edge = 2.4f)
            fill(moss) {
                moveTo(-31f, -9f)
                cubicTo(-29f, -27f, -19f, -28f, -13f, -21f)
                cubicTo(-1f, -31f, 16f, -30f, 18f, -13f)
                lineTo(5f, -16f)
                quadraticTo(0f, 1f, -9f, -13f)
            }
        }
        box(cream, -35f, 8f, 64f, 9f, 4.4f, edge)
    }

    private fun forestShell() {
        val peak = -32f - 7f * first - 8f * last
        poly(moss, -35f, 7f, -28f, -24f, -17f, -18f, -8f, peak, 2f, -17f,
            13f, -27f, 24f, 8f, edge = edge)
        if (last > .02f) scope.withTransform({ scale(last, last, Offset(-5f, -8f)) }) {
            box(Color(0xFF96533E), -27f, -35f, 43f, 40f, 4f, edge)
            line(ink, -14f, -31f, -14f, -13f, 2f)
            line(ink, 2f, -31f, 2f, -13f, 2f)
            for (i in -1..1) dot(fur, -6f + i * 14f, -42f + i * i * 7f, 12f, edge)
        }
        fill(fur) {
            moveTo(-32f, 8f)
            quadraticTo(-29f, -26f, -6f, -18f)
            quadraticTo(16f, -25f, 21f, 8f)
            quadraticTo(-4f, 27f, -32f, 8f)
        }
        poly(glow, -16f, -9f, -5f, -16f, 6f, -8f, 2f, 6f, -10f, 7f, edge = 2f)
        if (first > .02f) scope.withTransform({ scale(first, first, Offset(-6f, 4f)) }) {
            leaf(moss, -19f, 8f, -37f, -27f, 22f)
            leaf(fur, 6f, 5f, 23f, -30f, 23f)
            arc(ink, -8f, -6f, 26f, 11f, 12f, 162f, 9f)
            arc(glow, -8f, -6f, 26f, 11f, 12f, 162f, 4.5f)
        }
        box(moss, -34f, 8f, 62f, 9f, 4.4f, edge)
    }

    private fun skyShell() {
        // A light leaf, a pair of cloud wings and finally a full sailing rig.
        if (last > .02f) scope.withTransform({ scale(last, last, Offset(-2f, -4f)) }) {
            line(ink, -5f, -4f, -5f, -53f, 4f)
            poly(cream, -9f, -46f, -9f, -12f, -31f, -12f, edge = 2.4f)
            poly(fur, -3f, -44f, 19f + .1f * wave, -13f, -2f, -14f, edge = 2.4f)
            poly(gold, -5f, -53f, 12f, -49f, -5f, -44f, edge = 1.9f)
        }
        oval(shade, -5f, 3f, 30f, 13f, edge)
        leaf(fur, 15f, 5f, -31f, -18f - .2f * wave, 24f, edge)
        line(glow, -21f, -10f, 8f, 4f, 3f)
        if (first > .02f) scope.withTransform({ scale(first, first, Offset(-11f, 3f)) }) {
            for (i in 0..2) leaf(cream, -6f, 4f + i * 3f, -40f, -34f + i * 14f, 15f, 2.4f)
            for (i in 0..2) dot(cream, i * 15f - 23f, 14f, 8f, 1.7f)
        }
        box(glow, -34f, 6f, 62f, 7f, 3.5f, edge)
    }

    private fun moth() {
        val joint = Offset(.53f * dx, 4f + dy)
        val a = first.coerceAtMost(1f)
        val b = last.coerceAtMost(1f)
        val firefly = pet.type == PetType.STORM
        val blossom = pet.type == PetType.GROVE
        for (s in -1..1 step 2) {
            scope.withTransform({
                translate(joint.x, joint.y)
                scale(s * (1f - .35f * pose.load - .21f * pose.recoil - .115f * pose.reach -
                    .13f * kotlin.math.abs(pose.flick)), 1f, Offset.Zero)
                rotate(.46f * wave - 8f * pose.cheer, Offset.Zero)
            }) {
                when {
                    firefly -> lampWing(a, b)
                    blossom -> flowerWing(a, b)
                    else -> silkWing(a, b)
                }
            }
        }
        val tail = joint + Offset(.24f * wave, 18f + 4f * a)
        if (firefly) {
            val r = 9f + 3f * a + 1.6f * b
            oval(glow, tail.x, tail.y, r, r + 1f, edge)
            arc(gold, tail.x, tail.y, r * .70f, r * .67f, 0f, 180f, 2.7f)
            dot(cream, tail.x - 2f, tail.y - 3f, 3.8f)
            if (b > .02f) {
                line(ink, tail.x - 7f * b, tail.y + 1f, tail.x + 7f * b, tail.y + 1f, 2.3f * b)
                crystal(tail.x, tail.y + 10f, 4.2f * b, gold)
            }
        } else if (blossom) {
            for (s in -1..1) leaf(if (s == 0) rose else glow, joint.x, joint.y + 5f,
                tail.x + s * (9f + 10f * b), tail.y + 10f - s * s * 4f, 11f)
        } else {
            leaf(shade, joint.x, joint.y + 2f, tail.x, tail.y + 7f, 17f)
            crystal(tail.x, tail.y - 1f, 5f + 2f * b, cream)
        }
        oval(fur, joint.x, joint.y + 7f, 10f, 9f, edge)
        head {
            val tip = rig.feeler
            for (s in -1..1 step 2) {
                val bend = Offset(s * (7f + b * 3f), tip.y + if (firefly) 1f else 5f)
                val root = Offset(s * 4f, -8f)
                val end = Offset(s * tip.x, tip.y)
                line(ink, root.x, root.y, bend.x, bend.y, 3.5f)
                line(ink, bend.x, bend.y, end.x, end.y, 3.5f)
                if (blossom) leaf(rose, bend.x, bend.y, end.x, end.y - 2f + pose.reach * 2f, 7.5f)
                else if (firefly) dot(glow, end.x, end.y, 4.3f - 2.1f * pose.reach, 2f)
                else crystal(end.x, end.y, 4.8f - 2.4f * pose.reach, cream)
                dot(cream, end.x, end.y, 1.75f)
            }
            if (blossom) {
                if (b > .02f) leaf(rose, 0f, -8f, 0f, -12f - 16f * b, 13f * b)
                for (s in -1..1 step 2) leaf(glow, 0f, 11f, s * 18f, 16f, 10f)
            } else {
                for (i in -2..2) dot(cream, 6.1f * i, 14f - i * i, 5.5f, 1.9f)
            }
            oval(if (blossom) cream else shade, 0f, 0f, if (firefly) 16f else 17f, 14f, edge)
            for (s in -1..1 step 2) {
                if (!blossom) oval(glow, s * 7.7f, 0f, 6.8f, 9.3f)
                eye(7.7f * s + 1f, .5f, if (firefly) 5.2f else 4.4f, 6.9f, -s.toFloat())
            }
            crystal(0f, -10f, 3.6f + a, if (blossom) rose else gold)
            arc(if (blossom) ink else cream, .5f, 6f, 3.5f, 3f, 12f, 155f, 2f)
        }
    }

    // From round glass panes to a broad chevron and finally a tall fork of lightning.
    private fun lampWing(a: Float, b: Float) {
        val x = 32f + 13f * a - 6f * b
        val y = -9f - 13f * a - 18f * b
        val low = 19f + 12f * b
        fill(shade) {
            moveTo(5f, 1f)
            quadraticTo(26f + 8f * a, 0f, 19f + 12f * a, low - 9f * b)
            lineTo(14f + 9f * a, low)
            quadraticTo(6f, low - 3f, 5f, 1f)
        }
        fill(fur) {
            moveTo(6f, 6f)
            cubicTo(-2f, -25f, x - 6f - 20f * a, y - 26f * (1f - a), x, y)
            quadraticTo(x + 3f * (1f - a), y + 9f, x - 6f * a, -2f - 15f * b)
            lineTo(x - 3f * a + 6f * b, -1f - 8f * b)
            quadraticTo(x - 7f, 13f, 6f, 6f)
        }
        val lampX = 22f + 5f * a
        val lampY = -5f - 6f * b
        dot(shade, lampX, lampY, 8.6f, 2.1f)
        dot(glow, lampX, lampY, 5.6f)
        dot(cream, lampX + 1f, lampY - 2f, 2.3f)
        if (a > .02f) {
            poly(cream, 14f, -10f, 14f + (x - 20f) * a, -10f + (y + 15f) * a,
                14f + (lampX - 14f) * a, -10f + (lampY + 2f) * a,
                14f + 4f * a, -10f + 5f * a, edge = 1.7f * a)
            crystal(20f + b * 3f, 13f + b * 5f, 6f * a)
        }
        if (b > .01f) {
            poly(glow, 20f, -14f, 20f + 9f * b, -14f - 20f * b,
                20f + 8f * b, -14f - 4f * b, 20f + 15f * b, -14f - 8f * b,
                20f + 5f * b, -14f + 4f * b, edge = 1.8f * b)
            crystal(24f, low, 5f * b, gold)
        }
    }

    // Tulip petals, a side blossom, and a second tier of bright flame-shaped petals.
    private fun flowerWing(a: Float, b: Float) {
        val x = 23f + 4f * a - 8f * b
        val y = -32f - 7f * a
        val side = 28f + 11f * a + 6f * b
        fill(shade) {
            moveTo(4f, 1f)
            cubicTo(side + 9f, -1f, side, 33f - b * 5f, 19f, 27f + 3f * b)
            quadraticTo(6f, 24f, 4f, 1f)
        }
        leaf(fur, 9f, 8f, 23f + 9f * a, 19f, 12f)
        if (a > .01f) {
            leaf(rose, 9f, 5f, 12f + 25f * a, -1f - 21f * a - b * 11f, 17f * a)
            if (b > .01f) leaf(gold, 14f, 2f, 18f + 27f * b, -17f, 16f * b)
        }
        fill(fur) {
            moveTo(6f, 6f)
            cubicTo(-2f, -16f, x - 8f, y + 11f, x, y)
            quadraticTo(x + 9f, y + 12f, x + 4f, -10f)
            lineTo(side, -11f - a * 2f)
            quadraticTo(side - 1f, 14f, 6f, 6f)
        }
        leaf(rose, 11f, 2f, x, y + 8f, 10f + 4f * a)
        leaf(glow, 12f, 6f, side - 5f, -6f, 7f + 3f * b)
    }

    // Low scalloped cloud banks become long silk tails and two swept feather fans.
    private fun silkWing(a: Float, b: Float) {
        val ribbon = 10f + a * 22f + 3f * b
        val curl = wave * .14f
        fill(shade) {
            moveTo(3f, 1f)
            cubicTo(28f, -1f, 22f + 11f * a, 10f, 19f + 7f * a, ribbon - 6f)
            quadraticTo(25f + 4f * a, ribbon + curl, 33f + 5f * a, ribbon - 6f)
            cubicTo(29f, ribbon + 10f, 8f, ribbon, 3f, 1f)
        }
        if (a > .02f) {
            leaf(rose, 12f, 4f, 14f + 22f * a, 6f + 12f * a + curl, 10f * a)
            if (b > .02f) leaf(glow, 16f, 4f, 16f + b * 29f, 13f + curl, 11f * b)
        }
        val top = -11f - 11f * a - 13f * b
        fill(fur) {
            moveTo(5f, 4f)
            quadraticTo(6f, top - 14f, 20f, top - 7f)
            quadraticTo(33f, top - 16f + 14f * b, 34f + b * 9f, top)
            cubicTo(51f, top - 3f, 48f, 6f - b * 23f, 35f, 4f - b * 16f)
            quadraticTo(35f + b * 14f, 12f, 22f, 8f)
            quadraticTo(8f, 11f, 5f, 4f)
        }
        for (i in 0..2) dot(cream, 19f + 8f * i, top * .53f + (i - 1) * (i - 1) * 4f,
            4.4f - .66f * i)
        if (b > .01f) leaf(cream, 13f, 6f, 14f + 26f * b, 1f - 32f * b, 9f * b)
    }

    private fun crab() {
        val center = rig.head
        val stone = pet.type == PetType.CLIFF
        val flame = pet.type == PetType.CINDER
        // Keep the arm roots behind the shell, below the moving eye stalks.
        for (s in -1..1 step 2) {
            for (i in 0..2) {
                val foot = Offset(s * (38f - i * 8f), 26f + i * 6f - (2 - i) * pose.load)
                val bend = Offset(foot.x + 3f * s + dx * .42f, 14f + i * 5f - 7f * pose.recoil)
                limb(center + Offset(s * 11f, 9f), bend, foot, shade, if (stone) 5.4f else 4.2f)
            }
            val hand = if (s > 0) front else Offset(-33f + 3f * pose.load,
                (if (stone) -2f else 5f) - pose.cheer * 10f + dy - first * 5f)
            limb(center + Offset(s * 15f, 9f), Offset(s * 27f, 20f - pose.load * 3f), hand, shade,
                if (stone && s < 0) 11f else 7f)
            scope.withTransform({
                translate(hand.x, hand.y)
                scale(s.toFloat(), 1f, Offset.Zero)
                rotate(if (stone && s < 0) -5f - wave * .36f else 7f - wave * .73f, Offset.Zero)
            }) {
                val gap = 4f + 4f * pose.load - 4f * pose.reach
                when {
                    stone -> stoneClaw(s < 0, gap)
                    flame -> fireClaw(gap)
                    else -> shellClaw(gap)
                }
            }
        }
        head {
            when {
                flame -> {
                    val tip = -25f - first * 11f
                    if (first > .01f) {
                        arc(ink, 0f, -3f, 25f, 27f, 160f, 220f * first, 11f)
                        arc(glow, 0f, -3f, 25f, 27f, 160f, 220f * first, 6f)
                    }
                    poly(shade, -8f, -8f, -10f, tip + 7f, -3f, tip + 11f, 0f, tip,
                        11f, tip + 14f, 6f, 0f, edge = 2.3f)
                    leaf(glow, 0f, -10f, 0f, tip + 9f, 9f)
                    box(fur, -22f, -6f, 44f, 24f, 9f, edge)
                }
                stone -> {
                    val tip = -16f - 16f * first
                    poly(shade, -24f, -4f, -18f, -14f, -10f, -14f, 1f, tip,
                        16f, -18f, 24f, 3f, 17f, 19f, -18f, 19f, edge = edge)
                    poly(fur, -22f, 5f, -15f, -4f, 14f, -4f, 20f, 5f, 15f, 16f, -16f, 16f)
                    if (first > .01f) crystal(1f, -16f, 12f * first, gold)
                }
                else -> {
                    if (first > .01f) scope.withTransform({ scale(first, first, Offset(0f, -5f)) }) {
                        fill(fur) {
                            moveTo(-20f, -4f)
                            quadraticTo(-27f, -32f, 9f, -35f)
                            quadraticTo(-2f, -23f, 20f, -12f)
                            lineTo(19f, -3f)
                        }
                        arc(cream, -4f, -18f, 10f, 8f, 143f, 210f, 4f)
                    }
                    oval(fur, 0f, 6f, 24f, 14f, edge)
                    arc(cream, 0f, 8f, 18f, 8f, 10f, 160f, 4f)
                }
            }
            if (last > .02f) scope.withTransform({ scale(last, last, Offset(0f, -13f)) }) {
                if (flame) {
                    box(rose, -14f, 8f, 28f, 17f, 5f, edge)
                    oval(cream, 0f, 9f, 15f, 5f, 2f)
                    line(gold, -10f, 20f, 10f, 20f, 3f)
                } else {
                    val h = if (stone) -36f else -39f
                    poly(if (stone) gold else cream, -22f, -18f, -25f, h + 5f, -11f, h + 13f,
                        0f, h - 3f, 11f, h + 13f, 25f, h + 5f, 21f, -17f, edge = edge)
                    crystal(0f, h + 10f, 6.5f, if (stone) fur else shade)
                }
            }
            for (s in -1..1 step 2) {
                val x = 10f * s
                val y = -8f - 2.5f * age + s * .13f * wave
                line(ink, x, -1f, x, y, 6.2f)
                dot(cream, x, y, 8.4f, edge)
                eye(x + 1f, y, if (stone) 4.1f else 4.8f, 5.6f, -s.toFloat())
            }
            arc(ink, 1f, 2f, 7f, 4f, 10f, 155f, 2.4f)
        }
    }

    private fun shellClaw(gap: Float) {
        // Round shells, a spiral and finally a long wave crest.
        val h = -15f - 7f * first - 8f * last
        fill(fur) {
            moveTo(-10f, 5f)
            quadraticTo(-19f, -8f, -gap, h)
            lineTo(0f, -6f)
            quadraticTo(5f, h - 4f, gap + 7f, h + 5f)
            cubicTo(21f, 4f, 4f, 19f, -10f, 5f)
        }
        arc(glow, 1f, 0f, 8f, 6f, 30f, 133f + 143f * first, 3.5f)
        if (last > .02f) crystal(1f, 0f, 6f * last, gold)
    }

    private fun stoneClaw(large: Boolean, gap: Float) {
        val h = if (large) -21f - 3f * first - 8f * last else -13f - 3f * last
        val w = if (large) 14f + 2f * age else 9f
        poly(fur, -w, 1f, -w + 2f, h + 5f, -gap, h, 0f, h + 13f,
            gap + 5f, h - 1f, w, h + 5f, w, 4f, w - 7f, 11f, -w + 6f, 11f, edge = edge)
        poly(glow, -w + 4f, -2f, -w + 5f, h + 8f, -2f, -4f, edge = 1.5f)
        if (first > .01f) crystal(2f, 0f, (if (large) 8f else 5f) * first, gold)
    }

    private fun fireClaw(gap: Float) {
        val h = -19f - 6f * first
        fill(shade) {
            moveTo(-9f, 5f)
            quadraticTo(-17f, -8f, -2f - gap, h)
            lineTo(0f, -9f)
            lineTo(3f + gap, h - 4f)
            cubicTo(22f, 3f, 7f, 19f, -9f, 5f)
        }
        dot(gold, 1f, 0f, 8.5f, edge)
        leaf(cream, 0f, 4f, 2f, -8f, 8f, 0f)
        if (last > .01f) {
            line(ink, -3f, 3f, -2f, -29f * last, 6f)
            line(glow, -3f, 3f, -2f, -29f * last, 3f)
            dot(rose, -2f, -29f * last, 6f * last, edge * last)
        }
    }

    private fun bear() {
        val rocky = pet.type == PetType.CLIFF
        val electric = pet.type == PetType.STORM
        val body = Offset(dx * .65f, 15f + dy * .59f)
        // A low four-legged sand bear, an upright armoured bear and a
        // pear-shaped forest singer retain the same striking front paw.
        when {
            rocky -> {
                for (i in 0..2) {
                    val x = -31f + 17f * i
                    box(shade, x - 7f, 17f, 15f, 22f, 6f, edge)
                    oval(ink, x + 3f, 37f, 8f, 3f)
                }
                dot(cream, -39f + dx * .52f, 7f, 7.4f, edge)
                oval(shade, body.x - 13f, body.y - 2f, 29f, 22f, edge)
                oval(fur, body.x - 10f, body.y - 4f, 28f, 18f)
                if (first > .01f) {
                    // Branched coral grows from the shoulder, never the face.
                    val x = body.x - 27f
                    val y = -2f - 26f * first
                    for (pass in 0..1) {
                        val c = if (pass == 0) ink else rose
                        val thick = if (pass == 0) 10f else 5.8f
                        line(c, x + 1f, 6f, x, y, thick)
                        line(c, x, -8f, x - 11f, -11f - 5f * first, thick)
                        line(c, x - 11f, -11f - 5f * first, x - 10f, y + 4f, thick)
                    }
                }
                if (last > .02f) scope.withTransform({ scale(last, last, body) }) {
                    val x = body.x - 29f
                    poly(shade, x - 11f, 20f, x - 16f, -2f, x + 2f, -12f,
                        x + 18f, 7f, x + 8f, 23f, edge = edge)
                    poly(glow, x - 10f, 1f, x + 1f, -9f, x + 8f, -1f, x - 3f, 8f)
                }
            }
            electric -> {
                for (s in -1..1 step 2) {
                    box(ink, s * 15f - 11f, 26f, 21f, 14f, 4f)
                    box(shade, s * 15f - 9f, 28f, 17f, 8f, 3f)
                }
                box(shade, body.x - 21f, body.y - 14f, 42f, 31f, 5f, edge)
                poly(fur, body.x - 22f, 7f, body.x + 22f, 7f, body.x + 15f, 23f,
                    body.x, 31f, body.x - 15f, 23f, edge = 2f)
                poly(glow, body.x, 9f, body.x + 8f, 9f, body.x + 3f, 16f, body.x + 9f,
                    16f, body.x - 5f, 29f, body.x - 1f, 20f, body.x - 9f, 20f)
            }
            else -> {
                oval(shade, body.x, body.y, 30f, 22f, edge)
                oval(fur, body.x, body.y, 23f, 19f)
                for (s in -1..1 step 2) oval(shade, s * 16f, 33f, 13f, 8f, edge)
                if (first > .01f) {
                    scope.withTransform({ scale(first, first, body) }) {
                        oval(Color(0xFFB6764D), body.x, 19f, 15f, 14f, edge)
                        oval(ink, body.x, 20f, 9f, 10f)
                        leaf(glow, body.x - 1f, 25f, body.x + 7f, 16f, 7f, 0f)
                    }
                }
            }
        }
        for (s in -1..1 step 2) {
            if (rocky && s < 0) continue
            val fist = if (s > 0) front else Offset(-27f + dx, 21f - 17f * pose.cheer - 7f * pose.load)
            val shoulder = Offset(body.x + 20f * s, body.y - 6f)
            val elbow = Offset(s * (if (electric) 30f else 23f) + dx, body.y + 4f)
            limb(shoulder, elbow, fist, if (electric) shade else fur, 15f)
            if (electric && first > .01f) {
                val x = shoulder.x
                scope.withTransform({ scale(first, first, shoulder) }) {
                    poly(fur, x, shoulder.y, x + 9f * s, shoulder.y - 20f,
                        x + 22f * s, shoulder.y - 14f, x + 25f * s, shoulder.y + 3f,
                        x + 10f * s, shoulder.y + 8f, edge = edge)
                    line(glow, x + 10f * s, shoulder.y - 13f, x + 19f * s, shoulder.y - 9f, 4f)
                }
            }
            if (rocky) {
                val bottom = (40f - fist.y).coerceIn(12f, 19f) - maxOf(pose.reach, pose.cheer, pose.brace) * 11f
                box(fur, fist.x - 10f, fist.y - 8f, 20f, bottom + 8f, 8f, edge)
                for (i in -1..1) dot(cream, fist.x + i * 5f, fist.y + bottom - 4f, 2.2f, 1f)
            } else {
                if (electric) box(fur, fist.x - 11f, fist.y - 10f, 22f, 22f, 4f, edge)
                else dot(fur, fist.x, fist.y, 10f, edge)
                dot(shade, fist.x, fist.y + 2f, 5f)
                for (i in -1..1) dot(cream, fist.x + i * 4.7f, fist.y - 4.5f + i * i, 2.2f)
            }
        }
        head {
            for (s in -1..1 step 2) {
                val x = s * (19f + age)
                when {
                    electric -> {
                        val h = -24f - 7f * last
                        // Magnetic U-shaped ears turn into tall paired towers.
                        box(ink, x - 8f, h, 16f, -7f - h, 3f)
                        box(glow, x - 5f, h + 1f, 10f, -11f - h, 1f)
                        box(shade, x - 2f, h, 4f, -15f - h, 1f)
                        if (last > .01f) crystal(x, h, 6f * last, gold)
                    }
                    rocky -> {
                        dot(shade, x, -12f, 8.7f, edge)
                        dot(cream, x, -12f, 5.2f)
                    }
                    else -> {
                        dot(shade, x, -15f, 10.5f, edge)
                        leaf(glow, x - s * 4f, -12f, x + s * 7f, -25f, 12f)
                        if (first > .01f) leaf(moss, x, -14f, x + 17f * s * first, -9f, 15f * first)
                        if (last > .01f) leaf(fur, x - 3f * s, -16f, x - 10f * s,
                            -15f - 18f * last, 17f * last)
                    }
                }
            }
            if (electric) box(fur, -23f, -18f, 46f, 35f, 9f, edge)
            else oval(fur, 0f, 0f, if (rocky) 21f else 25f, if (rocky) 17f else 19f, edge)
            for (s in -1..1 step 2) {
                val x = (if (rocky) 6f else 2f) + 11f * s
                if (!rocky && !electric) oval(shade, x, -3f, 7f, 7f)
                eye(x, -3f, 3.6f, 4.4f, -s.toFloat())
                if (electric) line(ink, x - 5f * s, -8f, x + 4f * s, -11f - 4f * pose.load, 3.1f)
            }
            val nose = if (rocky) 11f else 2f
            oval(cream, nose, 8f, 13f, 9.5f, if (rocky) 2f else 0f)
            oval(ink, nose, 4f, 6.5f, 4f)
            line(ink, nose, 6f, nose, 11f, 2f)
            if (pose.cheer > .25f || pose.reach > .4f) oval(ink, nose, 12f, 4.5f, 3f)
            else arc(ink, nose, 9f, 5f, 3.5f, 15f, 150f, 2.1f)
            if (electric && last > .01f) scope.withTransform({ scale(last, last, Offset(0f, -21f)) }) {
                poly(glow, -15f, -24f, -8f, -33f, -3f, -26f,
                    7f, -32f, 15f, -24f, 6f, -26f, -4f, -20f, edge = 2f)
            } else if (rocky && last > .01f) scope.withTransform({ scale(last, last, Offset(0f, -11f)) }) {
                poly(shade, -21f, -9f, -15f, -25f, 3f, -31f, 20f, -22f, 21f, -11f,
                    7f, -14f, -4f, -10f, edge = edge)
                crystal(4f, -19f, 6f)
            } else if (!rocky && !electric && last > .01f) {
                for (i in -1..1) leaf(if (i == 0) gold else glow, 0f, -13f, i * 14f,
                    -14f - last * (19f - 6f * i * i), 13f * last)
            }
        }
    }

    private fun hare() {
        val body = Offset(-5f + dx * .7f, 17f + dy)
        val wind = pet.type == PetType.BREEZE
        val rain = pet.type == PetType.TIDE
        when {
            wind -> {
                // As the ears sweep back the tail opens like a pinwheel.
                val joint = Offset(body.x - 18f, body.y)
                val radius = 10f + 8f * first + 6f * last
                scope.rotate(wave + age * 39f, joint) {
                    if (last > .02f) {
                        for (i in 0..3) scope.rotate(i * 90f, joint) {
                            leaf(cream, joint.x, joint.y, joint.x - 3f, joint.y - radius, 16f * last)
                        }
                    }
                    if (first > .02f) {
                        arc(ink, joint.x, joint.y, radius * .76f, radius * .76f, -38f, 315f * first, 7f)
                        arc(glow, joint.x, joint.y, radius * .76f, radius * .76f, -38f, 315f * first, 3.5f)
                    }
                    dot(cream, joint.x, joint.y, 8f, edge)
                    arc(shade, joint.x, joint.y, 4f, 4f, 33f, 245f, 2.6f)
                }
            }
            rain -> {
                if (first > .01f) {
                    // Rainbow rises from the hind foot. Older forms carry
                    // a bank of rain clouds around the bottom of the arc.
                    val x = body.x - 1f
                    val y = body.y + 5f
                    val sweep = (106f + last * 42f) * first
                    arc(ink, x, y, 33f, 46f, 171f, sweep, 14f)
                    arc(rose, x, y, 34f, 47f, 171f, sweep, 7f)
                    arc(gold, x, y, 29f, 42f, 171f, sweep, 4.2f)
                    if (last > .01f) {
                        leaf(glow, x - 5f, y - 8f, x - 35f, y - 29f, last * 23f)
                        leaf(fur, x - 8f, y - 4f, x - 39f, y - 11f, last * 19f)
                    }
                }
                for (i in -1..1) dot(if (i == 0) cream else glow, body.x - 21f + 8f * i,
                    body.y + 4f + 3f * i * i, 8f + last * 2f, 2f)
            }
            else -> {
                if (last > .02f) scope.withTransform({ scale(last, last, body) }) {
                    poly(glow, -9f, 16f, -22f, -17f, -45f, -25f, -35f, -6f,
                        -47f, -8f, -28f, 15f, edge = edge)
                    line(shade, -32f, -10f, -15f, 9f, 3.4f)
                }
                if (first > .01f) {
                    val end = body.x - 9f - 29f * first
                    poly(rose, body.x, 11f, end, 1f + .26f * wave, end + 7f, 13f,
                        end - 2f, 17f, body.x, 21f, edge = edge)
                }
                dot(cream, body.x - 22f, body.y + 4f, 9f, edge)
            }
        }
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
                when {
                    wind -> scope.rotate(-wave * .53f, root) {
                        val x = if (s < 0) -45f else 26f
                        val y = if (s < 0) -18f + age * 4f else -37f + age * 4f
                        val turn = if (s < 0) -12f else 9f
                        fill(fur) {
                            moveTo(root.x - 6f, -8f)
                            cubicTo(root.x - 2f, -37f, x + turn, y - 13f, x, y)
                            quadraticTo(x - turn, y + 13f, root.x + 5f, -7f)
                        }
                        leaf(cream, root.x, root.y, x, y - 4f, 6f, 0f)
                        if (first > .02f) arc(glow, x, y - 1f, 8f, 6f, -41f, 306f * first, 3.5f)
                    }
                    rain && s < 0 -> scope.rotate(wave * .54f, root) {
                        // A hanging drop balances the upright ear. As the rainbow
                        // grows it lifts this ear into a second, smaller arch.
                        val drop = 1f - first
                        val brim = -18f - 9f * first
                        fill(fur) {
                            moveTo(-4f, -11f)
                            cubicTo(-13f, brim - 13f, -36f, brim - 8f, -38f, -7f - 10f * first)
                            cubicTo(-41f, 12f * drop, -23f, 14f * drop, -23f, -5f - 5f * first)
                            quadraticTo(-24f, brim, -12f, -5f)
                        }
                        leaf(glow, -32f, -2f - 10f * first, -27f, brim + 1f, 8f, 0f)
                        if (last > .01f) {
                            line(ink, -31f, -10f, -31f, -10f + 11f * last, 2.5f)
                            crystal(-31f, -10f + 12f * last, 7f * last, gold)
                        }
                    }
                    rain -> scope.rotate(-wave * .84f + s * (4f + first * 9f), root) {
                        val x = root.x
                        fill(fur) {
                            moveTo(x, -8f)
                            cubicTo(x - 9f, -14f, x - 10f, -31f, x, -41f)
                            cubicTo(x + 10f, -31f, x + 9f, -14f, x, -8f)
                        }
                        leaf(glow, x, -12f, x, -35f, 8f, 0f)
                        if (last > .02f) {
                            arc(ink, x, -24f, 11f, 5f, -17f, 224f * last, 6f)
                            arc(gold, x, -24f, 11f, 5f, -17f, 224f * last, 3f)
                        }
                    }
                    else -> scope.rotate(12f * s - wave, root) {
                        val x = root.x
                        val tip = -37f - 2f * age
                        oval(fur, x, (-11f + tip) * .5f, 7.6f, (-11f - tip) * .5f + 2f, edge)
                        val flare = (5f + 9f * first) * s
                        poly(glow, x + flare, tip, x - flare * .6f, tip + 5f, x, tip + 9f,
                            x - flare * .5f, tip + 18f, x + flare, tip + 9f, x + flare * .4f, tip + 8f,
                            edge = 1.7f)
                    }
                }
            }
            oval(fur, 0f, 0f, 20f, 17f, edge)
            for (s in -1..1 step 2) {
                eye(4f + 9f * s, -2f, 3.7f, 6.3f, -s.toFloat())
                oval(rose, 3f + 13f * s, 5f, 3.8f, 1.9f)
            }
            box(cream, 4f, 8f, 6f, 6f, 1.7f, 1.3f)
            poly(ink, 2f, 4f, 11f, 4f, 7f, 8f)
            for (s in -1..1 step 2) arc(ink, 4f + 3f * s, 7f, 3f, 2.4f, 0f, 180f, 1.5f)
        }
        oval(fur, body.x, body.y + 3f - 9f * pose.cheer, 6f, 8f, 2.4f)
        if (first > .01f) crystal(body.x + 12f, body.y + 1f, 6f * first, gold)
    }

    private fun owl() {
        val wind = pet.type == PetType.BREEZE
        val tide = pet.type == PetType.TIDE
        val body = Offset(dx * .67f, 14f + dy)
        if (tide && last > .02f) {
            // The moon sits behind the singer and appears outside both cheeks.
            arc(ink, 0f, -5f, 38f, 36f, 144f, 255f * last, 12f)
            arc(glow, 0f, -5f, 38f, 36f, 144f, 255f * last, 7f)
        }
        for (s in -1..1 step 2) {
            val x = (9f + age) * s
            for (i in -1..1) oval(gold, x + 4f * i, 36f, 3.3f, 4.8f, 1.7f)
        }
        val width = if (tide) 19f else if (wind) 22f else 25f
        oval(shade, body.x, body.y, width + age * 1.6f, 21f, edge)
        val y = body.y + 4f
        if (wind) {
            poly(cream, body.x - 19f, y - 8f, body.x, y + 14f, body.x + 19f, y - 8f,
                body.x, y - 1f)
            if (first > .01f) crystal(body.x, y, 7f * first, gold)
        } else if (tide) {
            dot(cream, body.x, y, 12f, 2.1f)
            line(shade, body.x, y, body.x + 6f, y - 5f, 3f)
            line(shade, body.x, y, body.x, y + 8f, 3f)
        } else {
            poly(glow, body.x - 2f, y - 9f, body.x + 10f, y - 9f, body.x + 3f, y,
                body.x + 10f, y, body.x - 6f, y + 15f, body.x - 2f, y + 4f,
                body.x - 10f, y + 4f)
        }
        for (s in -1..1 step 2) {
            val tip = if (s == 1) front else Offset(-24f + dx - 10f * pose.reach,
                29f + dy - 17f * pose.load - 29f * pose.cheer)
            val start = body + Offset(14f * s, -6f)
            val fan = (if (wind) 10f else 5f) + age * 7f
            val outer = 21f + fan
            val top = start.y + .19f * wave
            if (wind) {
                // Triangular sails unfurl laterally rather than adding more badges.
                poly(fur, start.x, start.y, outer * s, top - 7f * first, s * (outer - 5f),
                    24f + 6f * first, tip.x, tip.y, edge = edge)
                poly(cream, start.x + 3f * s, start.y + 4f, s * (outer - 4f),
                    top + 3f, s * (outer - 7f), 21f + 2f * first)
            } else if (tide) {
                leaf(glow, start.x, start.y, outer * s, 32f - 6f * age + wave * .14f, 12f + age * 2f)
            } else {
                poly(shade, start.x, start.y, s * outer, top - 9f * first, s * (outer - 7f),
                    top + 7f, s * (outer + 3f), top + 6f, tip.x, tip.y + 3f, edge = edge)
            }
            leaf(fur, start.x, start.y, tip.x, tip.y, 17f, 2.4f)
            line(glow, start.x, start.y + 2f, tip.x, tip.y, 3.4f)
        }
        head {
            val radius = if (wind) 26f else if (tide) 23f else 27f
            for (s in -1..1 step 2) {
                if (wind) {
                    leaf(cream, s * 11f, -6f, s * (27f + age * 4f), -24f + wave * .17f, 14f)
                } else if (tide) {
                    // Two hanging water beads develop into long blue crystals.
                    val drop = 7f + first * 13f
                    crystal((22f + first * 4f) * s, 8f, drop * .72f)
                } else {
                    val out = s * (32f + age * 3f)
                    poly(glow, s * 12f, -8f, out, -25f, s * 25f, -11f,
                        out + 4f * s, -14f, s * 16f, 6f, edge = edge)
                }
            }
            oval(shade, 0f, 0f, radius, if (tide) 22f else 19f, edge)
            for (s in -1..1 step 2) {
                val x = 10.8f * s
                oval(cream, x, 1f, 12.6f, 14.6f)
                dot(if (tide) glow else gold, x, 1f, 9.4f, 2f)
                eye(x + 1f, 1f, 6.5f, 7.2f, -s.toFloat())
                if (!tide) leaf(glow, 0f, -6f, s * 23f, -13f - age * 2f, 7f)
            }
            poly(gold, -4f, 6f, 1f, 3f, 6f, 7f, 1f, 15f, edge = 1.8f)
            when {
                tide -> {
                    val height = 20f + 8f * first
                    fill(glow) {
                        moveTo(0f, -height - 5f)
                        cubicTo(15f, -10f, -15f, -10f, 0f, -height - 5f)
                    }
                    if (first > .02f) for (s in -1..1 step 2) crystal(11f * s, -17f, 10f * first)
                }
                wind -> {
                    if (first > .02f) for (i in -1..1) {
                        dot(cream, i * 10f, -16f - first * (5f - 3f * i * i), 8f * first, first * 2f)
                    }
                    if (last > .02f) scope.withTransform({ scale(last, last, Offset(0f, -13f)) }) {
                        fill(TrailInk) {
                            moveTo(-32f, -22f)
                            lineTo(-17f, -21f)
                            quadraticTo(0f, -46f, 17f, -21f)
                            lineTo(32f, -22f)
                            lineTo(23f, -11f)
                            lineTo(-23f, -11f)
                        }
                        line(gold, -21f, -14f, 21f, -14f, 3.4f)
                        crystal(0f, -22f, 6f, gold)
                    }
                }
                else -> {
                    if (first > .01f) {
                        arc(ink, 0f, -2f, 28f, 25f, 179f, 182f * first, 8f)
                        arc(glow, 0f, -2f, 28f, 25f, 179f, 182f * first, 4f)
                        for (s in -1..1 step 2) oval(fur, s * 28f, 1f, 6f * first, 11f * first, edge)
                    }
                    if (last > .02f) for (s in -1..1 step 2) {
                        leaf(glow, 26f * s, 0f, s * (28f + 16f * last), -10f, 14f * last)
                        leaf(fur, 27f * s, 5f, s * (28f + 16f * last), 12f, 12f * last)
                    }
                }
            }
        }
    }

    private fun cat() {
        val grove = pet.type == PetType.GROVE
        val fire = pet.type == PetType.CINDER
        val a = first.coerceAtMost(1f)
        val b = last.coerceAtMost(1f)
        val rump = Offset((if (grove) -9f else -15f) + dx * .6f - 2f * a, 17f + dy)
        if (grove && b > .01f) {
            // The island's two lily pads unfold from under the paws.
            oval(moss, -2f, 35f, 40f * b, 8f * b, edge * b)
            leaf(fur, -1f, 37f, -39f * b, 34f - 7f * b, 10f * b)
            leaf(glow, 0f, 36f, 35f * b, 34f - 3f * b, 9f * b)
        }
        when {
            grove -> {
                val x = -35f + 6f * a + wave * .15f
                val y = 1f - 14f * a + 4f * b
                for (pass in 0..1) {
                    outline.reset()
                    outline.moveTo(rump.x, rump.y + 6f)
                    outline.cubicTo(-33f, 30f, -39f, 18f, x, y)
                    scope.drawPath(outline, if (pass == 0) ink else moss,
                        style = Stroke(if (pass == 0) 11f else 6.5f))
                }
                catBloom(x, y, .72f + a * .63f, b)
            }
            fire -> {
                // The curved kitten tail becomes a broad, swept flame.
                val tip = -15f - 14f * a + .18f * wave
                fill(shade) {
                    moveTo(rump.x, rump.y + 5f)
                    cubicTo(-42f, 32f, -50f, -5f, -35f, tip)
                    lineTo(-36f - 4f * a, tip + 12f)
                    lineTo(-26f + 2f * a, tip + 4f)
                    quadraticTo(-35f + 7f * a, 14f, rump.x, rump.y - 3f)
                }
                leaf(glow, -34f, 4f, -37f, tip + 9f, 6f + 3f * a)
                line(ink, -38f, 9f, -31f, 6f, 4f)
            }
            else -> {
                val tip = -19f - 10f * a + wave * .15f
                poly(shade, rump.x, rump.y + 4f, -42f, 17f, -34f, 5f, -46f, 2f,
                    -33f, tip, -27f, tip + 6f, -34f, -4f, -22f, -2f, -29f, 12f, rump.x, rump.y - 4f,
                    edge = edge)
                poly(glow, -45f, -4f, -33f, tip - 4f, -27f, tip + 4f, -33f, -9f,
                    -27f, -11f, -40f, 2f, edge = 2.1f)
                if (b > .01f) {
                    val end = -6f - 38f * b
                    fill(shade, edge * b) {
                        moveTo(4f, 10f)
                        quadraticTo(-7f, 10f - 19f * b, end, 6f - 24f * b + wave * .24f)
                        lineTo(end + 8f, 3f)
                        lineTo(end, 12f)
                        quadraticTo(-14f, 11f, -3f, 23f)
                    }
                    line(gold, end + 6f, 5f - 13f * b, 0f, 15f, 4f * b)
                }
            }
        }
        oval(shade, rump.x, rump.y, if (grove) 16f else 13f,
            if (grove) 17f else 12f, edge)
        oval(fur, dx, 21f + dy * .65f, if (grove) 16f else 22f + a, if (grove) 13f else 10f, edge)
        limb(rump, Offset(-11f, 27f), Offset(-22f - 3f * a, 35f), shade, 8f)
        oval(fur, -22f - 3f * a, 36f, 8f, 4.3f, 2f)
        val shoulder = Offset(13f + dx, 21f + dy)
        limb(shoulder, Offset(4f + dx, 28f), Offset(6f, 35f), shade, 7f)
        if (fire) {
            for (i in 0..2) oval(ink, rump.x + i * 6f, rump.y + (i % 2) * 6f, 2.8f, 2.7f + a * 2.2f)
        } else if (grove) {
            oval(cream, 6f + dx, 23f + dy, 10f, 7f)
        } else if (a > .02f) {
            scope.withTransform({
                translate(rump.x + 7f, rump.y + 3f)
                scale(a, a, Offset.Zero)
            }) {
                poly(glow, -5f, -8f, 4f, -7f, 1f, -1f, 11f, 1f, -6f, 8f, -1f, 2f,
                    -9f, 0f, edge = 2f)
            }
        }
        limb(shoulder, (shoulder + front) * .5f + Offset(-3f, 5f), front, fur, 7.6f)
        if (!fire && !grove) {
            oval(shade, front.x - 3f, front.y - 4f, 7.5f + a, 6f + a, 2.1f)
            crystal(front.x - 5f, front.y - 5f, 4.5f, glow)
        }
        oval(cream, front.x, front.y, 6.1f, 5f, 2f)
        if (!grove && (pose.reach > .2f || a > .2f)) {
            for (i in -1..1) line(ink, front.x + 3f, front.y + 2f * i,
                front.x + 6.2f, front.y + 4f * i, 1.7f)
        }
        head {
            val top = when {
                grove -> -21f - a * 4f
                fire -> -24f - a * 3f
                else -> -29f - a * 7f
            }
            for (s in -1..1 step 2) {
                if (fire && a > .02f) {
                    // A pair of flame tufts opens into the hunter's sunset mane.
                    fill(shade, edge * a) {
                        moveTo(8f * s, -7f)
                        lineTo((16f + 10f * a) * s, -9f - 14f * a)
                        lineTo(22f * s, -3f)
                        lineTo((18f + 10f * b) * s, -1f - 13f * b)
                        quadraticTo((24f + 9f * b) * s, 15f, 5f * s, 16f + b * 10f)
                        lineTo(7f * s, 10f)
                    }
                    if (b > .01f) leaf(glow, 11f * s, 14f, 26f * s, -2f, b * 9f)
                }
                if (!grove && !fire && a > .02f) {
                    poly(glow, 10f * s, -14f, (17f + a * 8f) * s, -10f - 16f * a,
                        21f * s, -8f, 26f * s, -12f, 18f * s, 3f, edge = 2f * a)
                }
            }
            fill(fur) {
                moveTo(-20f, -4f)
                lineTo(-17f, top)
                lineTo(-5f, -14f)
                quadraticTo(0f, -15f, 7f, -13f)
                lineTo(20f, top + 1f)
                lineTo(21f, 1f)
                if (grove) cubicTo(22f, 24f, -27f, 24f, -20f, -4f)
                else {
                    quadraticTo(19f, 13f, 4f, 16f)
                    quadraticTo(-15f, 15f, -20f, -4f)
                }
            }
            if (grove) {
                for (s in -1..1 step 2) {
                    if (a > .01f) leaf(moss, 14f * s, -8f, s * (17f + 10f * a), -10f - 10f * a,
                        10f * a)
                }
                if (b > .02f) catBloom(1f, -12f, 1.16f * b, b)
            } else if (fire) {
                for (i in -1..1) {
                    val x = 2f + i * 6f
                    poly(ink, x - 2.5f, -13f, x + 2.5f, -13f, x, -6f - 2f * i * i)
                }
                if (b > .01f) {
                    leaf(shade, -4f, -14f, -10f, -14f - 22f * b, 18f * b)
                    leaf(glow, 0f, -13f, 8f, -13f - 16f * b, 12f * b)
                }
            } else {
                poly(shade, -21f, -9f, 3f, -5f, 22f, -10f, 18f, 5f,
                    3f, 9f, -13f, 5f, edge = 1.8f)
                if (b > .01f) poly(gold, -5f, -10f, 5f, -10f - b * 22f, 4f, -19f,
                    12f, -20f, 1f, -4f, 3f, -11f, edge = 2.2f * b)
            }
            for (s in -1..1 step 2) {
                poly(if (fire || grove) rose else shade, 10f * s, -10f, 16f * s, top + 7f, 16f * s, -7f)
                val x = 3f + 9f * s
                oval(if (grove) cream else glow, x, 0f, 6.3f, 6.5f)
                eye(x, 0f, if (grove) 4.2f else 2.9f, 5.5f, -s.toFloat())
                line(ink, 3f + 14f * s, 6f, 3f + 25f * s, 3f, 1.8f)
                line(ink, 3f + 14f * s, 8f, 3f + 25f * s, 10f, 1.8f)
            }
            poly(ink, 1f, 5f, 8f, 5f, 4f, 8f)
            for (s in -1..1 step 2) arc(ink, 4f + 3f * s, 8f, 3f, 2.4f, 0f, 180f, 1.7f)
        }
    }

    private fun catBloom(x: Float, y: Float, factor: Float, open: Float) {
        scope.withTransform({
            translate(x, y)
            scale(factor, factor, Offset.Zero)
            rotate(wave * .34f, Offset.Zero)
        }) {
            for (i in -1..1 step 2) leaf(glow, 0f, 2f, (10f + 3f * open) * i, -10f + 4f * open, 10f)
            leaf(rose, 0f, 3f, 0f, -16f, 12f)
            dot(gold, 0f, 1f, 3.5f, 1.9f)
        }
    }

    private fun dragon() {
        val sky = pet.type == PetType.BREEZE
        val rock = pet.type == PetType.CLIFF
        val hip = Offset(-7f + dx * .65f, (if (sky) 15f else 21f) + dy * .71f)
        when (pet.type) {
            PetType.BREEZE -> cloudDragon(hip)
            PetType.CLIFF -> stoneDragon(hip)
            else -> seaDragon(hip)
        }
        // The cloud serpent floats, the swimmer flexes paired fins and the
        // stone dragon plants two heavy feet. Keep the jaw on its shot anchor.
        if (rock) {
            oval(shade, hip.x, hip.y, 21f + age, 14f, edge)
            for (s in -1..1 step 2) {
                val x = s * 14f + 4f * pose.reach
                limb(hip, Offset(x, 25f + dy), Offset(x - 3f, 34f), fur, 10f)
                box(shade, x - 9f, 30f, 18f, 10f, 3f, edge)
                poly(cream, x + 2f, 32f, x + 10f, 37f, x + 1f, 37f)
            }
        } else if (sky) {
            oval(fur, hip.x, hip.y + 2f, 17f, 12f, edge)
            leaf(fur, hip.x - 3f, hip.y, -13f - pose.reach * 9f, 32f - pose.cheer * 4f, 12f)
        } else {
            oval(fur, hip.x, hip.y, 20f, 12f, edge)
            leaf(glow, hip.x - 1f, hip.y, -23f, 36f - wave * .24f, 16f)
            leaf(fur, 2f + dx, hip.y, 6f + pose.reach * 8f, 37f, 13f)
        }
        val neck = Offset(12f + dx, 11f + dy)
        limb(hip, neck, rig.head, fur, if (rock) 21f else 16f)
        limb(hip + Offset(5f, 3f), neck + Offset(3f, 2f), rig.head + Offset(3f, 0f), cream, 6.5f)
        if (sky && last > .02f) {
            // The far half of this orbit is behind the body, the near half
            // curls under the chin to carry the leading star.
            arc(ink, 0f, 6f, 42f, 28f, 23f, 122f * last, 8f)
            arc(glow, 0f, 6f, 42f, 28f, 23f, 122f * last, 4f)
            crystal(37f, 18f, 9f * last, gold)
        }
        head {
            when {
                sky -> {
                    if (first > .02f) leaf(gold, -3f, -8f, -8f, -10f - 21f * first, 9f * first)
                    if (last > .02f) leaf(cream, -12f, -6f, -12f - 22f * last, -15f, 13f * last)
                    // A continuous soft mane, with a long swept-back end.
                    val spread = 3.5f * age
                    fill(cream) {
                        moveTo(-9f, 10f)
                        cubicTo(-34f - spread, 14f, -30f - spread, -5f, -23f, -6f)
                        cubicTo(-34f, -17f, -21f, -27f, -12f, -20f)
                        cubicTo(-5f, -34f, 12f, -24f, 7f, -11f)
                        lineTo(-7f, -3f)
                    }
                    arc(shade, -19f, -12f, 5.8f, 5.8f, 135f, 228f, 2.5f)
                }
                rock -> {
                    val height = 16f + age * 7f
                    poly(shade, -22f, 1f, -23f, -18f, -10f, -11f, -7f, -height,
                        3f, -height + 1f, 12f, -11f, 8f, -3f, edge = edge)
                    poly(glow, -5f, -height + 2f, 2f, -height + 3f, 5f, -13f, -6f, -9f)
                }
                else -> {
                    val height = 20f + 5f * age
                    leaf(glow, -4f, -7f, -21f - age * 3f, -height, 13f + age * 2f)
                    if (first > .02f) leaf(cream, 3f, -8f, -4f, -11f - 18f * first, 10f * first)
                }
            }
            if (rock) {
                poly(fur, -16f, -3f, -10f, -16f, 7f, -17f, 15f, -4f, 23f, -1f,
                    23f, 8f, 16f, 14f, -10f, 12f, edge = edge)
            } else {
                fill(fur) {
                    moveTo(-17f, 0f)
                    cubicTo(-17f, -20f, 10f, -22f, 15f, -3f)
                    quadraticTo(28f, -3f, 22f, 8f)
                    cubicTo(18f, 19f, -20f, 17f, -17f, 0f)
                }
            }
            if (!sky) {
                val fin = 24f + 5f * age
                poly(if (rock) shade else glow, -11f, -5f, -fin, -12f, -fin + 4f, 0f,
                    -fin, 7f, -12f, 9f, edge = 2f)
            }
            eye(3f, -3f, 5.2f, 6f)
            if (rock) line(ink, -4f, -12f, 9f, -9f, 2.8f)
            dot(ink, 19f, 1f, 1.8f)
            line(ink, 7f, 7f, 22f, 5f, 2.2f)
            if (!sky) poly(cream, 11f, 6f, 16f, 6f, 14f, 11f)
            if (last > .01f && !rock) {
                leaf(glow, -5f, 8f, -11f - 14f * last, 9f + 13f * last, last * 8f)
            }
        }
    }

    private fun cloudDragon(hip: Offset) {
        // A cloud curl, then a crescent, then a complete orbit. No bat wing.
        if (first > .02f) {
            val sweep = 122f * first + 123f * last
            arc(ink, -8f, 1f, 34f, 35f, 148f, sweep, 9f)
            arc(if (last > .45f) glow else gold, -8f, 1f, 34f, 35f, 148f, sweep, 5f)
            crystal(-24f, -30f, 8f * first, gold)
            if (last > .01f) crystal(18f, -32f, 6f * last, glow)
        }
        scope.rotate(wave * .36f, hip) {
            fill(fur) {
                moveTo(hip.x + 4f, hip.y - 9f)
                cubicTo(-28f, 17f, -28f, -10f, -41f, 1f)
                cubicTo(-37f, 28f, -14f, 34f, hip.x + 6f, hip.y + 8f)
            }
            fill(cream) {
                moveTo(-34f, 10f)
                cubicTo(-54f, 11f, -51f, -12f, -41f, -10f)
                cubicTo(-36f, -24f, -16f, -12f, -24f, 2f)
                quadraticTo(-19f, 15f, -34f, 10f)
            }
            arc(shade, -35f, -2f, 6f, 6f, 162f, 264f, 2.4f)
        }
    }

    private fun seaDragon(hip: Offset) {
        scope.rotate(wave * .41f, hip) {
            fill(shade) {
                moveTo(hip.x + 2f, hip.y - 6f)
                quadraticTo(-29f, 25f, -36f, 9f)
                cubicTo(-42f, 34f, -16f, 37f, hip.x, hip.y + 8f)
            }
            // Split whale flukes and a folding dorsal sail.
            leaf(fur, -34f, 17f, -48f, -3f - 7f * first, 14f)
            leaf(glow, -34f, 17f, -24f, -7f - 10f * first, 13f)
        }
        if (first <= .01f) return
        val peak = 3f - 25f * first - 13f * last
        val pin = Offset(hip.x, hip.y - 7f)
        scope.withTransform({
            rotate(-wave * .56f, pin)
            scale(first, first, pin)
        }) {
            fill(fur) {
                moveTo(pin.x - 12f, pin.y + 3f)
                quadraticTo(-18f, peak + 9f, -37f, peak + 6f)
                cubicTo(-23f, peak - 2f, -6f, peak, pin.x + 7f, pin.y + 2f)
            }
            leaf(glow, pin.x, pin.y, -24f, peak + 6f, 10f * first)
            if (last > .01f) leaf(cream, pin.x + 3f, pin.y, -9f, peak + 4f, 11f * last)
        }
    }

    private fun stoneDragon(hip: Offset) {
        scope.rotate(wave * .75f, hip) {
            limb(hip, Offset(-25f, 27f), Offset(-38f, 16f), shade, 8f)
            poly(fur, -47f, 17f, -42f, 5f, -31f, 8f, -29f, 19f, -40f, 24f, edge = edge)
        }
        val pin = Offset(hip.x, hip.y - 8f)
        scope.rotate(-wave * .42f, pin) {
            if (last > .01f) scope.withTransform({ scale(last, last, pin) }) {
                val wing = -45f
                poly(shade, pin.x, pin.y, -22f, -12f, wing, -30f, wing + 3f,
                    -10f, wing - 1f, -7f, wing + 3f, 2f, -20f, 6f, edge = edge)
                poly(glow, -20f, -3f, wing + 4f, -21f, wing + 7f, -8f)
            }
            val high = -8f - 19f * first - 9f * last
            poly(shade, -29f, 15f, -33f, -5f, -23f, -3f, -21f, high + 6f, -13f, high,
                -6f, -5f, -3f, high + 7f, 4f, 11f, edge = edge)
            poly(glow, -19f, high + 7f, -13f, high + 4f, -10f, 1f, -19f, 5f)
        }
    }
}
