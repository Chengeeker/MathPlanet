package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.game.maths.SiegeCard.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val fieldWidth = SIEGE_ROAD_WIDTH

private data class RoadPalette(val stone: Color, val water: Color, val trim: Color)

private fun SiegeField.palette() = when (this) {
    SiegeField.LAWN -> RoadPalette(Color(0xFFD6D9D8), Color(0xFF2CAAC8), Color(0xFFFFD17C))
    SiegeField.BREEZE -> RoadPalette(Color(0xFFE0E2C9), Color(0xFF37BCC2), Color(0xFFB4F6DA))
    SiegeField.SLOW -> RoadPalette(Color(0xFFD5E5ED), Color(0xFF3F9CD7), Color(0xFFACF5FF))
    SiegeField.RUSH -> RoadPalette(Color(0xFFEDD2AC), Color(0xFF439ABA), Color(0xFFFFAE56))
    SiegeField.ARMOUR -> RoadPalette(Color(0xFFBDD0E0), Color(0xFF387AAA), Color(0xFF80FFFF))
    SiegeField.BOUNTY -> RoadPalette(Color(0xFFDED4E9), Color(0xFF7967BC), Color(0xFFFFCE7B))
}

private val basalt = Color(0xFF273450)
private val limestone = Color(0xFF94A3B9)
private val parapet = Color(0xFF596D8D)

private fun DrawScope.gateBanner(g: RoadLayout, foe: Boolean, sky: Color, cloth: Color) {
    val x = if (foe) g.w - g.margin * .37f else g.margin * .37f
    val half = minOf(g.margin * .27f, g.h * .097f)
    val y = g.h * .036f
    val bottom = g.h * .274f
    val path = Path().apply {
        moveTo(x - half, y)
        lineTo(x + half, y)
        lineTo(x + half, bottom - .65f * half)
        lineTo(x, bottom)
        lineTo(x - half, bottom - .65f * half)
        close()
    }
    drawPath(path, cloth)
    drawPath(path, basalt, style = Stroke(half * .13f))
    drawLine(StarGold, Offset(x - 1.2f * half, y), Offset(x + 1.2f * half, y), .16f * half, StrokeCap.Round)
    val pin = Offset(x, y + half * .88f)
    for (s in listOf(-1f, 1f)) {
        val side = Offset(half * s * .42f, 0f)
        val top = Offset(0f, half * .50f)
        drawLine(sky, pin - top, pin + side, .18f * half, StrokeCap.Round)
        drawLine(sky, pin + side, pin + top, .18f * half, StrokeCap.Round)
        val stripeX = x + s * half * .75f
        drawLine(sky.copy(.49f), Offset(stripeX, y + .23f * half),
            Offset(stripeX, bottom - .85f * half), .10f * half)
    }
}

/** Each keep owns half the arena. The walls sit behind the two roads and their hit targets. */
private fun DrawScope.drawKeep(g: RoadLayout, foe: Boolean) {
    val team = if (foe) Color(0xFFE75755) else Color(0xFF2779D0)
    val flag = if (foe) Color(0xFFAA2F46) else Color(0xFF284EAC)
    val bright = if (foe) Color(0xFFFFB78C) else Color(0xFFA2E6FF)
    val x = if (foe) center.x else 0f
    val u = g.diameter
    drawRect(Brush.verticalGradient(listOf(flag, team, flag)), Offset(x, 0f), Size(center.x, g.h))
    for (row in 0..5) {
        val y = row * g.h / 6f
        drawLine(basalt.copy(.27f), Offset(x, y), Offset(x + center.x, y), .024f * u)
        for (i in 0..5) {
            val left = x + (i + .5f * (row % 2)) * center.x / 6f
            drawLine(basalt.copy(.24f), Offset(left, y), Offset(left, y + g.h / 6f), .028f * u)
        }
    }
    val step = center.x / 11f
    val cap = minOf(g.h * .057f, step * .45f)
    for (y in listOf(0f, g.h - cap)) {
        drawRect(basalt, Offset(x, y), Size(center.x, cap))
        for (j in 0..10) {
            val left = x + step * j
            val top = if (y == 0f) y else y + .16f * cap
            drawRoundRect(parapet, Offset(left, top), Size(.96f * step, .84f * cap), CornerRadius(.07f * cap))
            drawRect(limestone, Offset(left, top), Size(.96f * step, .25f * cap))
            if (j % 2 == 0) {
                val stepY = if (y == 0f) y + .68f * cap else y - .37f * cap
                drawRect(basalt, Offset(left + .17f * step, stepY), Size(.6f * step, .66f * cap))
                drawRect(team, Offset(left + .22f * step, stepY), Size(.50f * step, .44f * cap))
            }
        }
    }
    gateBanner(g, foe, bright, flag)
    for (lane in 0..1) {
        val gate = g.gate(foe)
        val end = Offset(if (foe) g.w - g.margin else g.margin, g.roadY(lane))
        drawLine(basalt, gate, end, g.road * .56f, StrokeCap.Round)
        drawLine(limestone, gate, end, g.road * .49f, StrokeCap.Round)
        drawLine(flag, gate, end, g.road * .35f, StrokeCap.Round)
        drawLine(team, gate, end, g.road * .24f, StrokeCap.Round)
    }
}

private fun DrawScope.drawMoat(g: RoadLayout, palette: RoadPalette, left: Float, right: Float) {
    val width = right - left
    val u = g.diameter
    for (bank in listOf(left, right)) {
        val side = if (bank == left) -1f else 1f
        val x = bank + side * .074f * u
        drawLine(basalt, Offset(x, 0f), Offset(x, g.h), .21f * u)
        for (row in 0..8) {
            val y = row * g.h / 9f
            drawRect(limestone, Offset(x - .066f * u, y), Size(.132f * u, g.h / 9.7f))
        }
    }
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF154673), palette.water, Color(0xFF184A7B)), left, right),
        Offset(left, 0f), Size(width, g.h))
    for (j in 0..33) {
        val start = Offset(left + (.07f + (j * 17 % 37) * .020f) * width, (j + .5f) * g.h / 34f)
        drawLine(Color.White.copy(.56f), start, start + Offset(width * .103f, 0f), .022f * u, StrokeCap.Round)
    }
}

/** A raised two-arch stone span. Its endpoints are the engine's actual bonus limits. */
private fun DrawScope.drawStoneBridge(
    g: RoadLayout, y: Float, left: Float, right: Float, field: SiegeField, lane: Int, palette: RoadPalette
) {
    val u = g.diameter
    val span = right - left
    val shallow = field == SiegeField.SLOW && lane == 1
    val shadow = y + g.road + .033f * u
    val ledge = .145f * u
    drawRect(basalt, Offset(left, shadow), Size(span, ledge))
    for (i in 0..1) {
        val mid = left + (.25f + .5f * i) * span
        drawOval(palette.water, Offset(mid - span * .183f, shadow + ledge * .32f),
            Size(span * .366f, ledge * 1.38f))
    }
    val floor = if (shallow) Color(0xFF8FDADF) else Color(0xFFEEC58A)
    drawRect(Brush.horizontalGradient(listOf(parapet, floor, floor, parapet), left, right),
        Offset(left, y), Size(span, g.road))
    for (j in 0..6) {
        val x = left + j * span / 7f
        drawRoundRect(floor, Offset(x + .015f * u, y + .013f * u),
            Size(span / 7f - .03f * u, g.road - .026f * u), CornerRadius(.052f * u))
        drawLine(basalt.copy(.23f), Offset(x, y), Offset(x, y + g.road), .018f * u)
        drawLine(Color.White.copy(.48f), Offset(x + .022f * u, y), Offset(x + .022f * u, y + g.road), .019f * u)
        if (shallow) {
            val mark = Offset(x + span / 18f, y + g.road * (.28f + (j % 3) * .20f))
            drawLine(Color.White, mark, mark + Offset(span / 12f, 0f), u * .032f, StrokeCap.Round)
        }
    }
    for (rail in listOf(y, y + g.road)) {
        drawLine(basalt, Offset(left, rail), Offset(right, rail), .142f * u)
        drawLine(palette.trim, Offset(left, rail), Offset(right, rail), .070f * u)
        for (j in 0..6) {
            val p = Offset(left + span * j / 6f, rail)
            val key = j % 3 == 0
            val r = (if (key) .114f else .075f) * u
            drawRoundRect(basalt, p - Offset(r, r), Size(2 * r, 2 * r), CornerRadius(.3f * r))
            drawRoundRect(if (key) palette.trim else limestone,
                p - Offset(.76f, .84f) * r, Size(1.52f * r, 1.4f * r), CornerRadius(.2f * r))
            if (key) drawCircle(if (field == SiegeField.ARMOUR) Color(0xFF246FB2) else basalt,
                r * .36f, p)
        }
    }
}

/** The visible road uses precisely the same six columns as the semantics/tap layer. */
private fun DrawScope.drawRoad(field: SiegeField) {
    val g = RoadLayout(size)
    val p = field.palette()
    val u = g.diameter
    val left = g.x(SiegeBattle.BRIDGE.first)
    val right = g.x(SiegeBattle.BRIDGE.last)
    drawKeep(g, false)
    drawKeep(g, true)
    drawMoat(g, p, left, right)
    for (lane in 0..1) {
        val y = g.roadY(lane) - g.road / 2f
        val start = Offset(g.margin, y)
        val curve = CornerRadius(.14f * u)
        drawRoundRect(basalt, start - Offset(.04f, .062f) * u,
            Size(6f * g.tile + .08f * u, g.road + .165f * u), curve)
        drawRoundRect(parapet, start, Size(g.tile * 6, g.road), curve)
        for (column in 0..5) {
            val x = g.margin + g.tile * column
            val team = if (column < 3) Color(0xFF2768BB) else Color(0xFFD3474A)
            val gap = u * .013f
            for (i in 0..2) {
                val top = y + g.road * i / 3f
                val count = if (i == 1) 3 else 2
                val width = g.tile / count
                val h = g.road / 3f
                for (j in 0 until count) {
                    val block = Offset(x + j * width + gap, top + gap)
                    val dimensions = Size(width - gap * 2, h - gap * 2)
                    val radius = CornerRadius(.046f * u)
                    drawRoundRect(p.stone, block, dimensions, radius)
                    drawRoundRect(team.copy(.045f + (i + column + j) % 3 * .042f), block, dimensions, radius)
                    drawLine(Color.White.copy(.52f), block + Offset(.044f, .026f) * u,
                        block + Offset(dimensions.width - .05f * u, .026f * u), .023f * u, StrokeCap.Round)
                }
            }
            for (rail in listOf(y, y + g.road)) {
                val a = Offset(x + .065f * u, rail)
                val b = Offset(x + g.tile - .065f * u, rail)
                drawLine(basalt, a, b, .106f * u, StrokeCap.Round)
                drawLine(if (column < 3) SiegeAzure else SiegeCoral, a, b, .054f * u, StrokeCap.Round)
            }
        }
        drawStoneBridge(g, y, left, right, field, lane, p)
        // The centre seam continues the waterline, including across both spans.
        for (j in 0..3) {
            val a = Offset(center.x, y + g.road * (.174f + .20f * j))
            drawLine(basalt.copy(.56f), a, a + Offset(0f, .076f * g.road), .026f * u, StrokeCap.Round)
        }
        if ((field == SiegeField.BREEZE && lane == 0) || (field == SiegeField.RUSH && lane == 1)) {
            for (j in 0..3) {
                val sign = if (j < 2) 1f else -1f
                val base = Offset(center.x - sign * (1.45f + j % 2) * g.tile, g.roadY(lane))
                for (v in listOf(-1f, 1f)) {
                    val end = base + Offset(-sign * .15f, .17f * v) * u
                    drawLine(basalt.copy(.59f), base, end, u * .094f, StrokeCap.Round)
                    drawLine(p.trim, base, end, u * .051f, StrokeCap.Round)
                }
            }
        }
    }
}

private fun DrawScope.drawRoadBars(scene: SiegeScene, clock: Float) {
    val g = scene.g
    val u = g.diameter
    val height = scene.barHeight
    val corner = CornerRadius(height / 2)
    for (lane in 0..1) {
        val y = g.roadY(lane)
        val bars = scene.bars[lane]
        for (bar in bars) {
            val actor = bar.figure.actor
            val left = bar.x - bar.half
            val mid = bar.y
            val pad = .017f * u
            val fill = (bar.half - pad) * 2 / actor.card.hp
            val tint = if (actor.foe) SiegeCoral else OrbitAqua
            val foot = bar.figure.foot
            if (abs(foot.x - left - bar.half) > .12f * u) {
                val tip = foot + Offset(0f, (if (mid < y) -.37f else .37f) * bar.figure.diameter)
                drawLine(basalt.copy(.72f), tip, Offset(left + bar.half, mid), .032f * u)
                drawCircle(tint, .04f * u, tip)
            }
            drawRoundRect(SpaceInk, Offset(left, mid - height / 2), Size(bar.half * 2, height), corner)
            val at = Offset(left + pad, mid - height / 2 + pad)
            val lost = actor.motion.wound * (1f - siegeEase((clock - actor.hurt - 1f) / 5f))
            if (lost > 0f) {
                val trailing = minOf(actor.card.hp.toFloat(), actor.hp + lost)
                drawRoundRect(Color.White, at, Size(fill * trailing, height - 2 * pad), corner)
            }
            drawRoundRect(tint, at, Size(fill * actor.hp.coerceAtLeast(0), height - 2 * pad), corner)
        }
    }
}

/** A melee weapon normally makes contact itself. A detached strike only
 * needs its short wave until the existing impact flash takes over. */
private fun DrawScope.drawVolley(scene: SiegeScene, shot: SiegeShot, progress: Float) {
    val u = scene.g.diameter
    if (shot.card != null && !shot.card.antiair) {
        val wave = scene.meleeWave(shot, progress) ?: return
        val d = wave.tangent
        val v = if (d.getDistance() < .5f) Offset(if (shot.foe) -1f else 1f, 0f)
            else d / d.getDistance()
        val tint = if (shot.foe) SiegeCoral else SiegeAzure
        // The crest touches the same point as drawHit.
        val r = .25f * u
        val corner = wave.point - v * r - Offset(r, r)
        val size = Size(2f * r, 2f * r)
        val angle = atan2(v.y, v.x) * 180f / PI.toFloat() - 54f
        drawLine(tint, wave.point - v * (.27f * u), wave.point, .075f * u, StrokeCap.Round)
        drawArc(tint, angle, 108f, false, corner, size, style = Stroke(.115f * u, cap = StrokeCap.Round))
        drawArc(Color.White, angle, 108f, false, corner, size, style = Stroke(.051f * u, cap = StrokeCap.Round))
        return
    }
    val f = (scene.frame.tick - shot.born + progress) / (shot.due - shot.born)
    val path = scene.flight(shot, progress)
    val point = path.point
    val core = when (shot.card) {
        FROST -> Color(0xFFB8F7FF)
        MORTAR -> StarGold
        MEDIC -> Color(0xFF7CFFC3)
        BARGE -> Color(0xFF92E1FF)
        FLAGSHIP -> Color(0xFFCBB0FF)
        else -> if (shot.foe) SiegeCoral else SiegeAzure
    }
    val tangent = path.tangent
    val v = tangent / tangent.getDistance().coerceAtLeast(.01f)
    val normal = Offset(-v.y, v.x)
    if (shot.card == BOW) {
        val tail = point - v * (.35f * u)
        drawLine(basalt, tail, point, u * .074f, StrokeCap.Round)
        drawLine(StarGold, tail, point, u * .032f, StrokeCap.Round)
        for (s in -1..1 step 2) {
            val feather = normal * (.077f * s * u)
            val blade = point - v * (.13f * u) + feather
            drawLine(basalt, point, blade, .069f * u, StrokeCap.Round)
            drawLine(Color.White, point, blade, .030f * u, StrokeCap.Round)
            drawLine(core, tail + v * (.065f * u), tail + feather, .06f * u, StrokeCap.Round)
        }
    } else if (shot.card == FLAGSHIP) {
        val a = point - v * (.19f * u) - normal * (.099f * u)
        val b = point - v * (.23f * u) + normal * (.072f * u)
        val tail = point - v * (.43f * u)
        for (i in 0..1) {
            val col = if (i == 0) basalt else StarGold
            val w = (if (i == 0) .13f else .066f) * u
            drawLine(col, point, a, w, StrokeCap.Round)
            drawLine(col, a, b, w, StrokeCap.Round)
            drawLine(col, b, tail, w, StrokeCap.Round)
        }
        drawCircle(core, .068f * u, point)
    } else if (shot.card == MEDIC) {
        drawCircle(basalt, .137f * u, point)
        drawCircle(core, .106f * u, point)
        val a = Offset(.07f * u, 0f)
        val b = Offset(0f, .07f * u)
        drawLine(basalt, point - a, point + a, .051f * u)
        drawLine(basalt, point - b, point + b, .051f * u)
    } else if (shot.card == BARGE) {
        drawCircle(basalt, .097f * u, point)
        drawCircle(core, .056f * u, point)
        val head = point - Offset(-.044f, .19f) * u
        val end = head + Offset(.083f, .052f) * u
        drawLine(basalt, point, head, .06f * u, StrokeCap.Round)
        drawLine(basalt, head, end, .06f * u, StrokeCap.Round)
        drawLine(core, head, end, .03f * u, StrokeCap.Round)
    } else if (shot.card == GLIDER) {
        val tip = point + v * (.083f * u)
        val tail = point - v * (.22f * u)
        drawLine(basalt, tail, tip, .128f * u, StrokeCap.Round)
        drawLine(core, tail, tip, .071f * u, StrokeCap.Round)
        val fin = normal * ((.086f + .067f * sin(f * 9f)) * u)
        drawLine(Color.White, tail - fin, tail + fin, .046f * u, StrokeCap.Round)
    } else {
        val tail = point - v * minOf(.34f * u, tangent.getDistance() * .32f)
        drawLine(basalt.copy(.5f), tail, point, u * .119f, StrokeCap.Round)
        drawLine(core, tail, point, u * .072f, StrokeCap.Round)
        val r = if (shot.card == MORTAR || shot.card == FLAGSHIP) .139f else .102f
        drawCircle(basalt, u * r, point)
        drawCircle(core, u * (r - .03f), point)
        drawCircle(Color.White, .033f * u, point - Offset(.018f, .022f) * u)
        if (shot.card == FROST) for (i in 0..2) {
            val a = (i + f) * PI / 3f
            val ray = Offset(cos(a).toFloat(), sin(a).toFloat()) * (.146f * u)
            drawLine(Color.White, point - ray, point + ray, .027f * u, StrokeCap.Round)
        }
        if (shot.card == MORTAR) {
            drawLine(basalt, point - v * (.11f * u), tail, .056f * u, StrokeCap.Round)
            drawCircle(StarGold, u * .062f, tail)
            drawCircle(Color.White, u * .033f, tail)
        }
    }
}

private fun DrawScope.drawCastle(scene: SiegeScene, gun: SiegeGun, clock: Float) {
    val g = scene.g
    val u = g.diameter
    val team = if (gun.foe) SiegeCoral else SiegeAzure
    val direction = if (gun.foe) -1 else 1
    val center = gun.center
    drawOval(SpaceInk.copy(.35f), center + Offset(-.42f, .32f) * g.tower,
        Size(.86f * g.tower, .17f * g.tower))
    // The end of each road is a reinforced ramp of the same castle. Show the
    // impact there, then send the shock into the shared tower.
    for (lane in 0..1) {
        val end = g.point(gun.gateX, lane)
        val hit = scene.frame.sparks.lastOrNull { it.x == gun.gateX && it.lane == lane && it.targetId <= 0 }
        val age = hit?.let { clock - it.at } ?: 11f
        val shock = 1f - siegeEase(age / 6f)
        val rim = end - Offset(direction * .066f * shock, 0f) * u
        val edge = Offset(0f, .175f * u)
        drawLine(basalt, rim - edge, rim + edge, .185f * u, StrokeCap.Round)
        drawLine(if (shock > .6f) StarGold else limestone, rim - edge, rim + edge,
            .116f * u, StrokeCap.Round)
        drawCircle(team, .10f * u, rim)
        drawCircle(basalt, .055f * u, rim)
        if (shock > 0f) {
            val tip = end + (center - end) * siegeEase(age / 5f)
            drawLine(StarGold.copy(shock), end, tip, .144f * u, StrokeCap.Round)
            drawCircle(Color.White.copy(shock), .118f * u, tip)
            for (j in -1..1) {
                val p = rim + Offset(direction * .10f * age * (1f + j * .21f),
                    -.15f * age + .028f * age * age + .17f * j) * u
                drawCircle(basalt.copy(shock), .083f * u, p)
                drawCircle(limestone.copy(shock), .045f * u, p)
            }
        }
    }
    val flutter = sin(clock * .25f) * direction
    drawSiegeTower(center, g.tower, gun.foe, gun.damage, gun.recoil, flutter, gun.pitch, gun.impact, gun.breach)
    if (gun.breach > 0f) {
        val t = gun.breach
        for (j in -2..2) {
            val p = center + Offset(.21f * j * t, -.08f - .83f * t + 1.03f * t * t + .046f * j) * g.tower
            val r = (.037f + .022f * (j and 1)) * g.tower
            drawCircle(basalt, r, p)
            drawCircle(if (j == 0) StarGold else limestone, .64f * r, p)
            val dust = center + Offset(.18f * j, .23f - t * .12f) * g.tower
            drawCircle(Color(0xB7F0D4AB), g.tower * .12f * t, dust)
        }
    }
}

private fun DrawScope.drawCombatant(f: RoadFigure, tick: Int, clock: Float) {
    val a = f.actor
    val pose = f.pose
    val u = f.diameter
    val root = f.foot
    val side = if (a.foe) SiegeCoral else SiegeAzure
    val down = f.downAt >= 0
    val sink = if (down) siegeEase((clock - f.downAt - 3.2f) / 3.5f) else 0f
    if (sink >= 1f) return
    if (a.charged && !down) {
        for (j in 0..1) {
            val p = root - Offset(f.facing * .28f, .065f - .124f * j) * u
            val d = Offset(f.facing * (.45f - j * .13f), 0f) * u
            drawLine(StarGold, p, p - d, u * .055f, StrokeCap.Round)
        }
    }
    // The first part of the fall is a buckle at the knees. Only the final
    // dust puff covers and removes the body. Removed units have no bar.
    drawSiegeCard(a.card, root + Offset(0f, .28f * sink * u), u * (1f - sink),
        foe = a.foe, pose = pose, facesLeft = f.facing < 0)
    if (down) return
    if (!a.card.antiair && pose.strike > .08f) {
        val delta = f.goal - root
        val v = delta / delta.getDistance().coerceAtLeast(1f)
        val n = Offset(-v.y, v.x)
        val end = root + delta * (.54f + .46f * pose.strike)
        if (a.card == BLADE) {
            val sweep = 114f * pose.strike
            val start = if (f.facing > 0) -84f else 96f
            drawArc(Color.White.copy(.86f), start, sweep, false, root - Offset(.53f, .50f) * u,
                Size(1.06f * u, u), style = Stroke(.064f * u, cap = StrokeCap.Round))
        } else if (a.card == ROLLER) {
            val ground = root + Offset(0f, .38f) * u
            drawOval(StarGold.copy(pose.strike), ground - Offset(.68f, .12f) * u,
                Size(1.36f * u, .24f * u), style = Stroke(.048f * u))
        } else if (a.motion.swingX >= 0) {
            // Resumed arms have no saved aim. Only the wave knows their original target.
            for (s in -1..1 step 2) {
                val p = end + n * (.13f * s * u)
                drawLine(Color.White.copy(pose.strike * .84f), p - v * (.18f * u), p,
                    .036f * u, StrokeCap.Round)
            }
        }
    }
    if (a.ward > tick || a.chill > tick) {
        val tint = if (a.ward > tick) Color(0xFFE5CBFF) else Color(0xFFADF9FF)
        drawCircle(tint.copy(.17f), u * .51f, root)
        drawCircle(tint, u * .51f, root, style = Stroke(.043f * u))
    }
    if (a.stun > tick) {
        for (i in -1..1) {
            val phase = clock * .56f + i * 2.0944f
            val p = root + Offset(.26f * cos(phase), -.36f + .076f * sin(phase)) * u
            drawCircle(basalt, u * .068f, p)
            drawCircle(StarGold, u * .043f, p)
        }
    } else if (clock - a.born < 4f) {
        val t = (clock - a.born) * .25f
        val ground = root + Offset(0f, .41f) * u
        for (s in -1..1 step 2) {
            val p = ground + Offset(s * (.24f + .21f * t), -.12f * t) * u
            drawCircle(side.copy(1f - t), .073f * u, p)
        }
    }
}

private fun DrawScope.drawHit(
    point: Offset, source: Offset, u: Float, age: Float, tint: Color
) {
    val t = (age / 6f).coerceIn(0f, 1f)
    if (t >= 1f) return
    val delta = point - source
    val v = if (delta.getDistance() < .5f) Offset(1f, 0f) else delta / delta.getDistance()
    val n = Offset(-v.y, v.x)
    val spread = .085f + .32f * t
    val glow = 1f - siegeEase(t * 1.75f)
    if (glow > 0f) {
        drawCircle(tint.copy(.6f * glow), .19f * u, point)
        drawCircle(Color.White.copy(glow), .104f * u, point)
    }
    for (i in -2..2) {
        val d = n * (i * .57f) + v * (.87f - .36f * i * i)
        val end = point + d * (u * spread) + Offset(0f, .119f * t * t * u)
        val from = end - d * (u * .135f * (1f - t))
        drawLine(tint.copy(1f - t), from, end, .073f * u * (1f - t), StrokeCap.Round)
        drawLine(Color.White.copy(1f - t), from, end, .032f * u * (1f - t), StrokeCap.Round)
    }
}

private fun DrawScope.drawDeparture(scene: SiegeScene, event: SiegeSpark, age: Float) {
    val actor = event.defeated
    val root = actor?.let { scene.figure(it.id)?.foot } ?: scene.g.point(event.x, event.lane)
    val side = if (actor?.foe == true) SiegeCoral else SiegeAzure
    val u = scene.g.diameter
    val t = age / 11f
    val dust = siegeEase((age - 2.5f) / 3.2f)
    val alpha = (1f - t).coerceIn(0f, 1f)
    for (j in -1..1) {
        val p = root + Offset(j * (.13f + .24f * t), .32f - .32f * t + abs(j) * .064f) * u
        drawCircle(Color.White.copy(alpha * .94f), u * .25f * dust, p)
        val chip = root + Offset(.45f * t * j, -.14f - t * (1.45f + .18f * j) + 2f * t * t) * u
        drawCircle(basalt.copy(alpha), u * .078f, chip)
        drawCircle((if (j == 0) StarGold else side).copy(alpha), u * .051f, chip)
    }
}

private fun DrawScope.drawSiegeLayer(frame: SiegeFrame, progress: Float) {
    if (size.minDimension < 1f) return
    val scene = frame.scene(size)
    scene.prepare(progress)
    val g = scene.g
    val tick = frame.tick
    val clock = tick + progress
    val u = g.diameter
    if (frame.active != null) {
        for (lane in 0..1) for (col in 0..5) {
            val valid = lane * 6 + col in frame.valid
            val origin = Offset(g.margin + col * g.tile, g.h / 2 * lane)
            val start = origin + Offset(.035f, .04f) * u
            val tile = Size(g.tile - .07f * u, g.h / 2 - .08f * u)
            val r = CornerRadius(u * .12f)
            if (!valid) {
                drawRoundRect(SpaceInk.copy(.20f), start, tile, r)
                continue
            }
            drawRoundRect(StarGold.copy(.32f), start, tile, r)
            drawRoundRect(SpaceInk, start, tile, r, style = Stroke(.073f * u))
            drawRoundRect(StarGold, start, tile, r, style = Stroke(.037f * u))
            val spot = g.point(siegeSpot(col), lane)
            drawCircle(SpaceInk.copy(.63f), u * .22f, spot)
            if (frame.active.spell) {
                drawCircle(StarGold, u * .15f, spot, style = Stroke(u * .04f))
                drawCircle(StarGold, u * .045f, spot)
            } else {
                for (d in listOf(Offset(.12f, 0f), Offset(0f, .12f))) {
                    drawLine(StarGold, spot - d * u, spot + d * u, u * .05f, StrokeCap.Round)
                }
            }
        }
    }
    // Keep an area attack anchored to the road. The core flash can follow the
    // point of contact; the affected span must not drift with a moving victim.
    for (event in frame.sparks) {
        val fade = 1f - (clock - event.at) / 8f
        if (fade <= 0f) continue
        val area = g.area(event) ?: continue
        val tint = when (event.effect) {
            SiegeEffect.GUST -> Color(0xFFB4FFFF)
            SiegeEffect.WARD -> Color(0xFFDCC2FF)
            else -> Color(0xFFFF793F)
        }
        val curve = CornerRadius(.17f * u)
        drawRoundRect(tint.copy(.22f * fade), area.topLeft, area.size, curve)
        drawRoundRect(tint.copy(.93f * fade), area.topLeft, area.size, curve, style = Stroke(.05f * u))
    }
    for (gun in scene.guns) drawCastle(scene, gun, clock)
    val preview = frame.preview?.takeIf { !frame.finished && it.at - tick in 0..50 }
    if (preview != null) {
        // The footprint stays on the road. Do not cover a selected spell's crosshair.
        val p = g.point(preview.x, preview.lane)
        drawCircle(SiegeCoral.copy(.24f), u * .42f, p)
        drawCircle(SpaceInk.copy(.8f), u * .42f, p, style = Stroke(.081f * u))
        drawCircle(SiegeCoral, u * .42f, p, style = Stroke(.047f * u))
    }

    for (f in scene.figures) {
        val ground = f.foot + Offset(0f, if (f.actor.card.flying) .54f else .43f) * f.diameter
        val r = f.diameter
        drawOval(SpaceInk.copy(.36f), ground - Offset(.325f, .07f) * r, Size(.65f * r, .14f * r))
        val left = ground + Offset(-.22f, .05f) * r
        val right = ground + Offset(.22f, .05f) * r
        if (f.actor.foe) {
            val point = ground + Offset(0f, .116f) * r
            drawLine(SiegeCoral, left, point, .052f * r, StrokeCap.Round)
            drawLine(SiegeCoral, point, right, .052f * r, StrokeCap.Round)
        } else {
            drawLine(SiegeAzure, left, right, .052f * r, StrokeCap.Round)
        }
    }
    for (f in scene.fallen) drawCombatant(f, tick, clock)
    for (f in scene.figures) drawCombatant(f, tick, clock)
    if (!frame.finished) for (shot in frame.shots) drawVolley(scene, shot, progress)
    for (event in frame.sparks) {
        val age = clock - event.at
        if (age >= 11f) continue
        if (event.effect == SiegeEffect.VANISH) {
            drawDeparture(scene, event, age)
            continue
        }
        val f = (age / 11f).coerceIn(0f, 1f)
        val origin = event.sourceX?.let { x ->
            if (event.card == null) g.gate(x > 0) else g.point(x, event.lane)
        }
        val target = scene.figure(event.targetId)
        val spot = when {
            target == null -> g.point(event.x, event.lane)
            origin == null -> target.foot
            else -> target.contactFrom(origin)
        }
        val col = when (event.effect) {
            SiegeEffect.HEAL -> Color(0xFF85FFC2)
            SiegeEffect.BLAST -> Color(0xFFFF793F)
            SiegeEffect.ICE, SiegeEffect.GUST -> Color(0xFFB4FFFF)
            SiegeEffect.WARD -> Color(0xFFDCC2FF)
            SiegeEffect.DUST, SiegeEffect.IMPACT -> StarGold
            else -> Color.White
        }.copy(1f - f)
        if (event.effect == SiegeEffect.CAST) {
            val feet = spot + Offset(0f, .37f) * u
            val r = (.17f + .36f * f) * u
            drawOval(col, feet - Offset(r, r * .28f), Size(2f * r, .56f * r), style = Stroke((1f - f) * u * .049f))
            continue
        }
        if (event.effect == SiegeEffect.IMPACT || event.effect == SiegeEffect.ICE) {
            drawHit(spot, origin ?: spot, u, age, col)
            continue
        }
        val spread = (if (event.effect == SiegeEffect.BLAST || event.effect == SiegeEffect.GUST) .82f else .38f)
        if (event.effect == SiegeEffect.HEAL) {
            val p = spot - Offset(0f, (.22f + f * .42f) * u)
            drawLine(col, p + Offset(-.15f, 0f) * u, p + Offset(.15f, 0f) * u, .08f * u)
            drawLine(col, p + Offset(0f, -.15f) * u, p + Offset(0f, .15f) * u, .08f * u)
        } else if (event.effect == SiegeEffect.GUST) {
            for (i in -1..1) {
                val p = spot + Offset((f - .45f) * 1.15f - abs(i) * .16f, i * .22f) * u
                drawLine(col, p - Offset(.39f, 0f) * u, p, .055f * u * (1f - f), StrokeCap.Round)
                drawArc(col, 90f, -270f, false, p - Offset(.085f, .17f) * u,
                    Size(.17f * u, .17f * u), style = Stroke(.048f * u * (1f - f), cap = StrokeCap.Round))
            }
        } else if (event.effect == SiegeEffect.BLAST || event.effect == SiegeEffect.DUST) {
            for (j in 0..7) {
                val angle = (j + f * .30f) * PI / 4f
                val radial = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                val p = spot + radial * ((.085f + f * spread) * u) + Offset(0f, .19f * f * f * u)
                drawCircle(if (j % 2 == 0) col else StarGold.copy(1f - f), u * (.14f - .105f * f), p)
            }
            drawCircle(Color.White.copy(.8f * (1f - f)), u * (.28f - .22f * f), spot)
        } else {
            val r = u * (.10f + f * spread)
            drawCircle(col, r, spot, style = Stroke(u * .06f * (1f - f)))
            drawCircle(col.copy(alpha = .34f * (1f - f)), r * .7f, spot)
        }
    }
    if (preview != null) {
        // A fighter can cover the entire footprint for several seconds. Put the
        // warning on the inner curb pointing at the lane, under the health bars.
        val toward = if (preview.lane == 0) -1f else 1f
        val center = Offset(g.x(preview.x), g.roadY(preview.lane) - toward * minOf(.24f * g.h, .97f * u))
        val tip = center + Offset(0f, toward * .35f * u)
        for (s in -1..1 step 2) {
            val start = center + Offset(s * .09f * u, toward * .12f * u)
            drawLine(SpaceInk, start, tip, u * .105f, StrokeCap.Round)
            drawLine(SiegeCoral, start, tip, u * .05f, StrokeCap.Round)
        }
        drawCircle(SpaceInk, u * .208f, center)
        drawCircle(SiegeCoral, u * .174f, center)
        drawLine(Color.White, center - Offset(0f, .094f * u), center + Offset(0f, .018f * u),
            u * .058f, StrokeCap.Round)
        drawCircle(Color.White, u * .031f, center + Offset(0f, .102f * u))
    }
    drawRoadBars(scene, clock)
}

@Composable
internal fun SiegeRoad(game: SiegeGame, controls: OrbitControls, modifier: Modifier) {
    val battle = game.battle
    val order = game.next.takeIf { it.at < game.route.seconds * 20 }
    val card = game.active
    val landings = if (card == null) emptySet()
        else (0..11).filter { game.highlight(it / 6, it % 6) }.toSet()
    val frame = SiegeFrame(battle.ticks, battle.home, battle.rival, game.route.integrity, card, landings,
        battle.units.toList(), battle.shots.toList(), battle.sparks.toList(), order,
        finished = game.result != OrbitResult.PLAYING)
    val field = game.route.field
    Box(modifier.clip(RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) { drawRoad(field) }
        Canvas(Modifier.matchParentSize()) {
            drawSiegeLayer(frame, if (frame.finished) controls.finishTicks() else controls.frameFraction())
        }
        Column(Modifier.fillMaxWidth(fieldWidth).fillMaxHeight()) {
            repeat(2) { lane ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    repeat(6) { column ->
                        val names = frame.fighters.filter {
                            it.lane == lane && it.x / 200 == column
                        }.joinToString("、") { (if (it.foe) "对方" else "我方") + it.card.title }
                        val place = buildString {
                            append(siegeRoad(lane))
                            append(if (column < 3) "我方" else "对方")
                            append(when (column) { 0, 5 -> "后方"; 1, 4 -> "中段"; else -> "前沿" })
                            if (names.isNotEmpty()) append("，$names")
                            if (!frame.finished && order != null && lane == order.lane &&
                                column == order.x / 200 && order.at - frame.tick in 0..50) {
                                append("，即将出现${order.card.title}")
                            }
                            if (lane * 6 + column in frame.valid) append("，可用${card?.title}")
                        }
                        // Cancel a held press if the selected spell changes or its tile ceases
                        // to be valid. Ordinary animation frames leave the gesture intact.
                        key(column, card, lane * 6 + column in frame.valid) {
                            Box(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = place }
                                .clickable(enabled = !controls.paused, role = Role.Button,
                                    onClickLabel = if (card?.spell == true) "施法" else "出兵") {
                                    controls.change { game.play(lane, column, card) }
                                })
                        }
                    }
                }
            }
        }
    }
}
