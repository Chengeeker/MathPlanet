package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.DefensePlant.*
import kotlin.math.sin

internal const val PULT_AMMO_X = -.66f
internal const val PULT_AMMO_Y = -.73f
private val melonDark = Color(0xFF157654)
private val mintIce = Color(0xFF70DCF8)
private val iceStroke = Color(0xFF3269AB)
private val honey = Color(0xFFFF972F)
private val husk = Color(0xFFFFFFAC)

private fun GardenArt.rind(x: Float, y: Float, r: Float, winter: Boolean) {
    val stripe = if (winter) iceStroke else melonDark
    val fruit = if (winter) mintIce else Color(0xFF9ADA4F)
    oval(fruit,x,y,r,r*.90f,.11f*r)
    for (side in -1..1 step 2) {
        val d = side * r
        arc(stripe,x+d*.05f,y,.56f*r,.86f*r,if (side>0) -76f else 104f,152f,.14f*r)
    }
    line(stripe,x,y-.80f*r,x,y+.80f*r,r*.125f)
    arc(cream,x,y,r*.76f,r*.66f,210f,35f,.112f*r)
}

private fun GardenArt.ammunition(type: DefensePlant, x: Float, y: Float, r: Float, butter: Boolean) {
    when (type) {
        KERNEL -> if (butter) {
            box(honey,x-.98f*r,y-.62f*r,1.96f*r,1.24f*r,.2f*r,.16f*r)
            box(husk,x-.88f*r,y-.61f*r,1.76f*r,.80f*r,.19f*r)
        } else {
            oval(gold,x,y,r*.80f,r,r*.15f)
            oval(husk,x-.18f*r,y-.41f*r,.39f*r,.29f*r)
            arc(honey,x,y,.53f*r,.73f*r,12f,104f,r*.20f)
        }
        CABBAGE -> {
            dot(Color(0xFFAAE572),x,y,r,r*.11f)
            for (i in -1..1 step 2) {
                arc(melonDark,x+.39f*r*i,y+.02f*r,.48f*r,.65f*r,if(i<0) -92f else 88f,152f,r*.15f)
            }
            arc(cream,x,y,.70f*r,.76f*r,200f,54f,.12f*r)
        }
        else -> rind(x,y,r,type==WINTERMELON)
    }
}

internal fun DrawScope.drawLobFruit(type: DefensePlant, point: Offset, r: Float, angle: Float, butter: Boolean) {
    rotate(angle,point) {
        FruitInk(this).ammunition(type,point.x,point.y,r,butter)
    }
}

private class FruitInk(scope: DrawScope) : GardenArt(scope)

internal fun DefensePlant.ammoRadius() = when (this) {
    KERNEL -> .20f
    CABBAGE -> .27f
    else -> .345f
}

private fun PlantArt.corn(x: Float, y: Float, size: Float) {
    scope.withTransform({
        translate(x,y)
        scale(size,size, Offset.Zero)
    }) {
        oval(honey,0f,0f,.48f,.62f,.077f)
        for (j in -2..2) for (i in -1..1) {
            val dx = if (j*j==4) .193f else .255f
            box(gold,dx*i-.109f,.21f*j-.094f,.217f,.177f,.052f)
        }
        arc(husk,0f,0f,.35f,.48f,205f,58f,.055f)
    }
}

internal fun PlantArt.lobPlant() {
    if (type == COB) {
        box(deep,-.96f,.12f,1.92f,.56f,.19f,.065f)
        for (x in listOf(-.55f,.55f)) {
            dot(ink,x,.66f,.26f)
            dot(gold,x,.66f,.12f)
        }
        if (ready) scope.rotate(63f,Offset(0f,-.10f)) { corn(0f,-.10f,1.36f) }
        poly(leaf,-.93f,-.47f,-.22f,.06f,.8f,.10f,1f,-.24f,.73f,.45f,-.62f,.43f,edge=.072f)
        eyes(-.24f,.23f,.91f)
        return
    }
    val ice = type == WINTERMELON
    val stalk = if (ice) iceStroke else deep
    // At release the scoop swings clear of the fruit. The game draws the fruit in flight.
    val swing = sin(action*Math.PI.toFloat())
    val x = PULT_AMMO_X + .90f*swing
    val y = PULT_AMMO_Y - .14f*swing + type.ammoRadius()*.51f
    line(ink,.05f,.40f,x,y+.09f,.18f)
    line(stalk,.05f,.40f,x,y+.09f,.08f)
    arc(ink,x,y-.12f,.36f,.26f,2f,176f,.152f)
    arc(leaf,x,y-.12f,.36f,.26f,2f,176f,.074f)
    if (action == 0f) ammunition(type,x,PULT_AMMO_Y,type.ammoRadius(),false)
    val cx = .21f
    when (type) {
        KERNEL -> corn(cx,-.05f,1.03f)
        CABBAGE -> {
            for (i in -1..1) oval(if (i==0) lime else leaf,cx+i*.35f,-.2f,.32f,.46f,.057f)
            oval(lime,cx,.057f,.57f,.51f,.059f)
        }
        else -> {
            rind(cx,.04f,.635f,ice)
            oval(if (ice) Color(0xFFBAFAFF) else Color(0xFFD6F17A),cx+.05f,.06f,.433f,.39f)
        }
    }
    eyes(cx+.05f,.01f,1.06f)
    smile(cx+.11f,.21f,.128f)
    poly(if(ice) mintIce else leaf,-.59f,.04f,-.16f,.34f,.16f,.59f,.48f,.38f,
        .95f,.16f,.73f,.69f,.14f,.90f,-.37f,.64f,edge=.065f)
    line(stalk,-.29f,.39f,.11f,.73f,.049f)
    line(stalk,.11f,.73f,.63f,.46f,.049f)
}
