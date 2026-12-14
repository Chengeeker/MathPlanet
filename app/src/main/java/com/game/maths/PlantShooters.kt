package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.DefensePlant.*
import kotlin.math.sin

// Relative to the shared stem. Transform these same mouths into shot coordinates.
private fun threeHead(lane: Int) = when (lane) {
    -1 -> Offset(-.15f, -.71f)
    1 -> Offset(.22f, .43f)
    else -> Offset(.29f, -.17f)
}

internal fun DefenseShot.plantMuzzle(): Offset = when (sourceType) {
    PEA, SNOW, DOUBLE -> Offset(.88f, -.21f)
    SPLITPEA -> if (direction < 0) Offset(1.04f, -.48f) else Offset(1.04f, -.13f)
    GATLING -> Offset(.87f + .12f*(burstIndex % 2), -.36f + .25f*(burstIndex / 2))
    THREEPEATER -> threeHead(row-sourceRow) + Offset(.57f, 0f)
    PUFF -> Offset(.51f, .47f)
    SEASHROOM -> Offset(.58f, .37f)
    SCAREDY -> Offset(.43f, .01f)
    FUME -> Offset(.82f, -.52f)
    CATTAIL -> Offset(-.70f, -.95f)
    CACTUS -> Offset(.84f, -.33f - if (highSpike) CACTUS_LIFT else 0f)
    else -> Offset.Unspecified
}

private val frost = Color(0xFF73DDF6)
private val snowLight = Color(0xFFE2FAFF)
private val teal = Color(0xFF147F88)
private val forest = Color(0xFF358554)

private fun PlantArt.branch(x: Float, y: Float) {
    line(ink, -.05f, .71f, x, y, .19f)
    line(leaf, -.05f, .71f, x, y, .083f)
}

internal fun PlantArt.peaPlant() {
    when (type) {
        THREEPEATER -> {
            for (i in -1..1) {
                val point = threeHead(i)
                branch(point.x - .18f, point.y)
            }
            sprout()
            for (i in -1..1) {
                val point = threeHead(i)
                peaBud(point.x, point.y, .57f)
            }
        }
        SPLITPEA -> {
            branch(-.42f,-.45f)
            branch(.39f,-.12f)
            sprout()
            peaBud(-.43f,-.48f,.61f, back = true)
            peaBud(.37f,-.13f,.67f)
        }
        else -> {
            branch(-.19f, -.16f)
            sprout()
            peaBud(-.12f, -.21f, 1f)
        }
    }
}

private fun PlantArt.peaBud(x: Float, y: Float, s: Float, back: Boolean = false) {
    val ice = type == SNOW
    val rapid = type == DOUBLE || back
    val gun = type == GATLING
    val shell = when {
        ice -> frost
        rapid -> Color(0xFF74D968)
        gun -> Color(0xFF66C995)
        else -> lime
    }
    val rim = if (ice) teal else deep
    val sway = .019f * sin(phase)
    scope.withTransform({
        translate(x, y)
        scale(if (back) -s else s, s, Offset.Zero)
    }) {
        if (ice) {
            for (i in 0..4) scope.withTransform({
                rotate(-108f + i*34f, Offset.Zero)
            }) {
                poly(snowLight, -.14f,-.42f, -.04f,-.82f, .12f,-.51f, .06f,-.35f, edge=.047f)
                line(frost, -.032f,-.68f, .012f,-.48f, .047f)
            }
        } else if (rapid) {
            for (i in 0..2) {
                val yy = -.60f + .32f * i
                poly(if (i==1) forest else leaf, -.31f,yy+.28f, -.90f,yy+sway, -.69f,yy+.36f,
                    -.39f,yy+.46f, edge=.06f)
            }
        } else {
            oval(leaf,-.60f,-.11f+sway,.22f,.15f,.06f)
            oval(leaf,-.50f,-.46f+sway,.12f,.24f,.06f)
        }
        oval(rim,0f,.025f,.60f,.58f,.078f)
        oval(shell,.004f,-.035f,.557f,.505f)
        arc(if (ice) snowLight else cream, -.04f, -.051f, .415f, .37f,202f,56f,.052f)
        if (gun) {
            arc(ink, -.018f,-.27f,.555f,.41f,180f,180f,.156f)
            box(forest,-.58f,-.58f,1.12f,.33f,.14f)
            line(gold,-.37f,-.55f,-.30f,-.35f,.093f)
            box(deep,-.68f,-.37f,1.33f,.16f,.066f,.055f)
        }
        eyes(-.056f,if (gun) .012f else -.066f, if (gun) .88f else 1.10f)
        if (rapid) {
            line(ink,-.33f,-.30f,-.105f,-.214f,.071f)
            line(ink,.02f,-.21f,.24f,-.31f,.07f)
        }
        dot(if (ice) snowLight else Color(0xFFFD9E67),-.28f,.16f,.067f)
        if (gun) {
            for (i in 0..3) {
                val u = .99f + .12f*(i%2)
                val v = -.15f + .25f*(i/2)
                line(ink,.43f,v,u,v,.237f)
                line(if (i%2==0) deep else leaf,.43f,v,u,v,.145f)
                oval(gold,u,v,.081f,.12f,.04f)
                oval(ink,u+.015f,v,.04f,.074f)
            }
        } else {
            val lip = 1f-.05f*action
            poly(shell,.34f,-.166f,lip,-.262f,lip,.253f,.34f,.16f, edge=.062f)
            line(shell,.34f,-.13f,.34f,.124f,.084f)
            oval(shell,lip-.055f,0f,.168f,.30f,.064f)
            oval(rim,lip,0f,.088f,.198f)
            oval(ink,lip+.014f,-.02f,.061f,.13f)
            if (action>0f) dot(cream.copy(alpha=action),lip+.066f,0f,.09f)
        }
    }
}
