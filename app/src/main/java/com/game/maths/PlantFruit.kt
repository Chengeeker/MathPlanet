package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.game.maths.DefensePlant.*
import kotlin.math.cos
import kotlin.math.sin

private val scarlet = Color(0xFFF54855)
private val orange = Color(0xFFFF9634)
private val rind = Color(0xFFD86220)

internal fun PlantArt.fruitPlant() {
    when (type) {
        PUMPKIN -> pumpkin()
        SQUASH -> squash()
        CHOMPER -> jaws()
        CACTUS -> cactus()
        STARFRUIT -> star()
        CHERRY -> cherries()
        else -> Unit
    }
}

private fun PlantArt.pumpkin() {
    // Only the front lip overlaps a protected plant.
    val cy = if (covered) .21f else 0f
    if (!covered) {
        line(deep,.21f,-.41f,.32f,-.72f,.15f)
        oval(leaf,.47f,-.66f,.18f,.088f,.047f)
        oval(orange,0f,cy-.23f,.91f,.33f,.081f)
        oval(Color(0xFF703927),0f,cy-.25f,.73f,.19f,.053f)
        arc(gold,0f,cy-.22f,.77f,.215f,190f,156f,.059f)
    }
    for (i in -1..1 step 2) {
        oval(rind,i*.77f,cy,.26f,.454f,.067f)
        oval(orange,i*.74f,cy-.054f,.169f,.352f)
    }
    val base = cy + .248f
    oval(rind,0f,base,.94f,.405f,.069f)
    for (i in -1..1) oval(orange,i*.46f,base-.035f,.344f,.329f)
    arc(gold,0f,cy-.135f,.79f,.146f,10f,160f,.073f)
    for (i in -1..1 step 2) {
        poly(ink,i*.52f,cy+.067f,i*.17f,cy+.17f,i*.42f,cy+.28f)
        dot(gold,i*.38f,cy+.184f,.04f)
    }
    poly(ink,-.51f,cy+.315f,-.19f,cy+.368f,-.15f,cy+.46f,.01f,cy+.46f,.04f,cy+.36f,
        .51f,cy+.3f,.27f,cy+.531f,-.26f,cy+.54f)
}

private fun PlantArt.squash() {
    val press = .08f*action
    line(deep,-.05f,-.58f,-.18f,-.90f,.187f)
    oval(leaf,-.32f,-.85f,.213f,.105f,.054f)
    oval(deep,0f,.41f,.807f,.52f,.082f)
    oval(lime,-.014f,.35f,.757f,.481f)
    oval(lime,-.018f,-.074f+press,.62f,.694f,.066f)
    oval(lime,0f,.353f,.686f,.406f)
    arc(cream,-.012f,-.078f,.494f,.53f,205f,51f,.068f)
    eyes(.069f,-.028f+press,1.33f)
    line(ink,-.36f,-.344f,.014f,-.187f+press,.098f)
    line(ink,.444f,-.324f,.107f,-.187f+press,.098f)
    arc(ink,.061f,.548f,.32f,.20f,198f,137f,.072f)
    for (side in -1..1 step 2) dot(leaf,.54f*side,.30f,.073f)
}

private fun PlantArt.jaws() {
    sprout()
    line(ink,-.17f,.62f,-.33f,-.12f,.267f)
    line(leaf,-.17f,.62f,-.33f,-.12f,.132f)
    val swing = if (bite>0f) 1f - kotlin.math.abs(bite*2f - 1f) else .033f*(1f+sin(phase))
    val plum = Color(0xFF8645B9)
    val pink = Color(0xFFE487E1)
    val hinge = Offset(-.39f,-.10f)
    for (i in 0..2) poly(pink,-.58f,-.53f+.28f*i,-.96f,-.68f+.338f*i,-.72f,-.23f+.28f*i,edge=.059f)
    oval(plum,-.34f,-.18f,.48f,.581f,.065f)
    scope.rotate(-16f*swing,hinge) {
        oval(plum,.062f,.224f,.707f,.29f,.075f)
        oval(ink,.14f,.124f,.609f,.133f)
        for (i in 0..3) {
            val x = -.24f+i*.24f
            poly(cream,x,.16f,x+.087f,-.012f,x+.171f,.16f,edge=.028f)
        }
        line(pink,-.28f,.232f,.67f,.217f,.093f)
    }
    scope.rotate(21f*swing,hinge) {
        oval(plum,.02f,-.52f,.76f,.458f,.077f)
        oval(ink,.17f,-.31f,.637f,.178f)
        for (i in 0..3) {
            val x = -.22f+i*.252f
            poly(cream,x,-.343f,x+.105f,-.114f,x+.198f,-.343f,edge=.026f)
        }
        line(pink,-.33f,-.38f,.81f,-.40f,.113f)
        eyes(-.15f,-.61f,1.02f)
        dot(Color(0xFFB68DF8),.34f,-.71f,.075f)
        dot(Color(0xFFB68DF8),.50f,-.61f,.044f)
    }
}

internal const val CACTUS_LIFT = .73f

private fun PlantArt.cactus() {
    val up = stretch * CACTUS_LIFT
    for (side in -1..1 step 2) {
        val x = .69f*side
        val elbow = .20f - up*.37f
        line(ink,.10f*side,.38f,x,elbow,.34f)
        line(ink,x,elbow,x,elbow-.34f,.34f)
        line(leaf,.12f*side,.38f,x,elbow,.225f)
        line(leaf,x,elbow,x,elbow-.34f,.225f)
        line(ink,x+.08f*side,elbow-.12f,x+.27f*side,elbow-.184f,.045f)
    }
    box(leaf,-.448f,-.716f-up,.90f,1.604f+up,.406f,.071f)
    for(i in -1..1) line(deep,i*.204f,.22f-up,i*.204f,.71f,.044f)
    for(i in -1..1) dot(scarlet,-.15f+i*.17f,-.797f+i*i*.086f-up,.155f,.041f)
    dot(gold,-.153f,-.681f-up,.102f)
    eyes(.012f,-.266f-up,1.05f)
    smile(.059f,-.066f-up,.119f)
    poly(cream,.39f,-.433f-up,.84f-.09f*action,-.33f-up,.39f,-.253f-up,edge=.05f)
    sprout(scale=.74f)
}

private fun PlantArt.star() {
    val points = FloatArray(20) { i ->
        val a = i/2 * .62831853f
        val r = if (i/2%2==0) 1.017f else .582f
        if (i%2==0) r*sin(a) else -r*cos(a)
    }
    poly(gold,*points,edge=.079f)
    oval(Color(0xFFFFE789),0f,-.021f,.462f,.47f)
    eyes(0f,-.117f,1.17f,0f)
    smile(.01f,.116f,.173f)
    for(side in -1..1 step 2) dot(orange,side*.32f,.103f,.064f)
}

private fun PlantArt.cherries() {
    for (side in -1..1 step 2) {
        val cx = side*.427f
        val cy = .204f + side*.103f
        line(ink,.052f,-.74f,cx,cy,.134f)
        line(leaf,.052f,-.74f,cx,cy,.068f)
        dot(Color(0xFFAB304F),cx,cy,.529f,.083f)
        dot(scarlet,cx,cy-.051f,.464f)
        arc(cream,cx,cy,.39f,.39f,202f,42f,.051f)
        eyes(cx,cy,.95f,-side.toFloat())
        line(ink,cx-.16f,cy-.25f,cx+.18f,cy-.179f,.054f)
        arc(ink,cx,cy+.307f,.153f,.112f,202f,126f,.056f)
    }
    oval(leaf,.31f,-.71f,.284f,.126f,.059f)
    line(ink,.053f,-.7f,-.171f,-.917f,.071f)
    dot(gold,-.19f,-.937f,.117f,.043f)
}
