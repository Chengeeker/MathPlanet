package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.DefensePlant.*
import kotlin.math.cos
import kotlin.math.sin

private val lavender = Color(0xFFC3A4FA)
private val grape = Color(0xFF7651B9)
private val violet = Color(0xFF473573)
private val rose = Color(0xFFFF7697)
private val aqua = Color(0xFF64E3E1)
private val amber = Color(0xFFEE8A35)
private val stone = Color(0xFF94A7B7)
private val silver = Color(0xFFDBECF2)

// Reuse the curved silhouettes across the card, guide and battlefield.
private object CapPaths {
    val bonnet = Path().apply {
        moveTo(-1f, .02f)
        cubicTo(-.98f, -.54f, -.54f, -1f, 0f, -1f)
        cubicTo(.55f, -1f, .96f, -.54f, 1f, .02f)
        cubicTo(1f, .53f, -1f, .53f, -1f, .02f)
        close()
    }
    val bell = Path().apply {
        moveTo(.82f, -.93f)
        cubicTo(.33f, -.75f, .19f, -.975f, -.227f, -.975f)
        cubicTo(-.658f, -.975f, -.92f, -.741f, -.92f, -.405f)
        cubicTo(-.92f, -.03f, -.665f, .062f, -.25f, .062f)
        cubicTo(.27f, .062f, .366f, -.176f, .82f, -.11f)
        close()
    }
    val spiral = Path().apply {
        moveTo(.54f, .07f)
        cubicTo(.56f, -.32f, .21f, -.56f, -.18f, -.46f)
        cubicTo(-.7f, -.32f, -.6f, .31f, -.19f, .39f)
        cubicTo(.24f, .49f, .47f, .07f, .20f, -.11f)
        cubicTo(.03f, -.24f, -.24f, -.13f, -.13f, .07f)
    }
    val bean = Path().apply {
        moveTo(-.78f, -.07f)
        cubicTo(-.56f, -.97f, .47f, -1.13f, .77f, -.3f)
        cubicTo(1.09f, .5f, .43f, .98f, -.15f, .91f)
        cubicTo(-.67f, .86f, -.98f, .46f, -.78f, -.07f)
        close()
    }
    val crease = Path().apply {
        moveTo(.21f, -.81f)
        cubicTo(-.39f, -.43f, .44f, .25f, -.24f, .89f)
    }
}

private fun PlantArt.bonnet(x: Float, y: Float, w: Float, h: Float, top: Color, rim: Color) {
    scope.withTransform({
        translate(x, y)
        scale(w, h, Offset.Zero)
    }) {
        drawPath(CapPaths.bonnet, top)
        drawPath(CapPaths.bonnet, ink, style = Stroke(.075f / w, join = StrokeJoin.Round))
    }
    oval(rim, x, y + h * .17f, .94f * w, h * .175f)
    arc(Color.White.copy(alpha = .69f), x, y, w * .77f, h * .80f, 207f, 33f, w * .082f)
}

private fun PlantArt.sporePort(x: Float, y: Float, r: Float, shade: Color) {
    oval(shade, x, y, r * .69f, r, .062f)
    oval(ink, x + r * .10f, y, r * .39f, r * .65f)
    if (action > 0f) dot(cream.copy(alpha = action), x, y, .32f * r)
}

private fun PlantArt.buttonCap(sea: Boolean) {
    val h = if (sea) -.10f else 0f
    val top = if (sea) aqua else lavender
    val under = if (sea) Color(0xFF2189A2) else grape
    box(cream, -.49f, .02f + h, .82f, .86f, .32f, .074f)
    bonnet(-.08f, .10f + h, .69f, .57f, top, under)
    if (sea) {
        for (i in -1..1) {
            val x = -.08f + i * .24f
            line(under, x, -.37f, x + .13f * i, -.10f, .057f)
        }
        oval(Color(0xFF68BDEA), 0f, .81f, .87f, .14f, .05f)
        arc(cream, -.04f, .78f, .67f, .09f, 20f, 142f, .06f)
        dot(aqua, -.73f, .42f, .085f, .042f)
        dot(aqua, -.86f, .18f, .054f)
    } else {
        oval(grape, -.11f, -.26f, .134f, .10f)
        dot(grape, .26f, -.12f, .079f)
    }
    eyes(-.095f, h + .45f, .91f)
    val x = if (sea) .58f else .51f
    line(ink, .31f, .47f + h, x, .47f + h, .287f)
    line(top, .31f, .47f + h, x, .47f + h, .158f)
    sporePort(x, .47f + h, .173f, top)
}

private fun PlantArt.sunCap() {
    // Both stages sit on the same baseline, even when inside a pumpkin.
    val w = if (mature) .865f else .57f
    val y = if (mature) -.15f else .28f
    val h = w * .88f
    box(cream, -w * .54f, y, w * 1.08f, .92f - y, w * .38f, .078f)
    bonnet(0f, y, w, h, Color(0xFFFFD84C), amber)
    oval(amber, .05f * w, y - h * .60f, w * .19f, h * .16f)
    for (i in -1..1 step 2) {
        oval(amber, i * w * .60f, y - h * .23f, .13f * w, .12f * h)
    }
    eyes(.045f, y + h * .68f, w * 1.25f)
    smile(.06f, y + h * .91f, w * .15f)
    if (mature) {
        for (i in -1..1 step 2) {
            line(gold, .78f * i, -.72f, .93f * i, -.87f, .08f)
            line(gold, .91f * i, -.50f, 1.02f * i, -.53f, .07f)
        }
    }
}

private fun PlantArt.fumeCap() {
    box(Color(0xFFE0CDEC), -.65f, -.24f, 1.08f, 1.12f, .38f, .081f)
    eyes(-.03f, .36f, 1.19f)
    line(ink, -.24f, .14f, -.065f, .23f, .065f)
    line(ink, .23f, .14f, .082f, .23f, .065f)
    // One continuous cap flares into a bell above the eyes.
    scope.drawPath(CapPaths.bell, grape)
    scope.drawPath(CapPaths.bell, ink, style = Stroke(.081f))
    arc(lavender, -.19f, -.45f, .54f, .365f, 198f, 64f, .106f)
    oval(violet, -.273f, -.141f, .465f, .122f)
    line(lavender, .066f, -.713f, .41f, -.735f, .09f)
    sporePort(.82f, -.52f, .412f + .028f * action, lavender)
}

private fun PlantArt.shyCap() {
    val x = if (scared) .055f * sin(phase * 7f) else 0f
    val y = if (scared) .354f else -.408f
    box(cream, x - .295f, y, .56f, .93f - y, .223f, .076f)
    bonnet(x - .055f, y, .614f, .615f, Color(0xFFA58ED6), violet)
    dot(cream, x - .033f, y - .36f, .104f)
    dot(cream, x + .267f, y - .21f, .067f)
    if (scared) {
        for (i in -1..1 step 2) {
            arc(ink, x + .119f * i, .735f, .066f, .078f, 205f, 130f, .052f)
            dot(cream, x + .36f * i, .56f, .12f, .05f)
        }
    } else {
        for (i in -1..1 step 2) {
            val eye = .12f * i
            oval(Color.White, eye, -.025f, .113f, .165f, .045f)
            dot(ink, eye + .037f, -.025f, .043f)
        }
        line(ink, .28f, .04f, .42f, .01f, .218f)
        line(lavender, .28f, .04f, .42f, .01f, .12f)
        sporePort(.43f, .01f, .125f, lavender)
    }
    val drop = y + .12f * sin(phase)
    poly(aqua, x - .72f, drop - .13f, x - .80f, drop + .075f, x - .64f, drop + .075f)
    dot(aqua, x - .72f, drop + .07f, .090f)
}

private fun PlantArt.tranceCap() {
    box(Color(0xFFFFD3EC), -.404f, -.10f, .808f, 1.007f, .32f, .08f)
    oval(grape, 0f, -.319f, .928f, .657f, .086f)
    oval(rose, 0f, -.347f, .784f, .54f)
    oval(violet, 0f, -.347f, .65f, .48f)
    scope.withTransform({
        translate(0f, -.336f)
        rotate(phase * 2f * 57.29578f, Offset.Zero)
        scale(.85f, .85f, Offset.Zero)
    }) {
        drawPath(CapPaths.spiral, aqua, style = Stroke(.128f, cap = StrokeCap.Round))
    }
    for (i in -1..1 step 2) {
        val x = i * .166f
        dot(violet, x, .518f, .127f)
        dot(rose, x, .518f, .076f)
        dot(cream, x, .518f, .032f)
    }
    smile(.015f, .69f, .103f)
}

private fun PlantArt.crystalCap() {
    box(silver, -.43f, -.12f, .86f, 1.02f, .303f, .075f)
    bonnet(0f, -.20f, .83f, .715f, aqua, Color(0xFF2799C6))
    for (i in -2..2) {
        val x = i * .314f
        val y = when (i * i) { 4 -> .32f; 1 -> .18f; else -> .23f }
        poly(Color(0xFFD5FBFF), x - .127f, -.12f, x, y, x + .127f, -.12f, edge = .051f)
    }
    for (i in -1..1) line(cream, -.24f, -.48f - i * .19f, .24f, -.48f + i * .19f, .067f)
    line(cream, 0f, -.75f, 0f, -.22f, .068f)
    eyes(.04f, .45f)
    for (i in 0..2) line(ink, -.14f + i * .09f, .68f, -.05f + i * .09f, .63f, .04f)
}

private fun PlantArt.volcanoCap() {
    box(violet, -.50f, -.16f, 1f, 1.08f, .34f, .083f)
    bonnet(0f, -.27f, .97f, .72f, Color(0xFF485071), ink)
    oval(ink, 0f, -.87f, .413f, .12f, .064f)
    oval(amber, 0f, -.86f, .31f, .075f)
    poly(gold, -.16f, -.86f, .055f, -.86f, -.013f, -.66f, .219f, -.62f,
        -.138f, -.28f, -.049f, -.53f, -.258f, -.565f)
    for (i in -1..1 step 2) {
        poly(amber, .075f*i, .37f, .38f*i, .16f, .362f*i, .435f, .1f*i, .48f, edge=.055f)
        line(ink, .29f*i, .733f, .01f*i, .637f, .053f)
    }
}

private fun PlantArt.gloomCap() {
    box(lavender, -.427f, -.04f, .854f, .95f, .29f, .077f)
    oval(violet, 0f, -.295f, .905f + action * .052f, .652f, .08f)
    oval(grape, 0f, -.38f, .835f, .511f)
    for (i in 0..7) {
        val a = i * .7853982f
        val x = (.83f + action * .061f) * cos(a)
        val y = -.29f + .513f * sin(a)
        oval(lavender, x, y, .19f, .167f, .053f)
        oval(ink, x + x * .04f, y, .102f, .092f)
    }
    oval(violet, 0f, -.31f, .422f, .228f)
    oval(ink, 0f, -.31f, .347f, .171f)
    for (i in -1..1 step 2) {
        val x = .156f * i
        oval(cream, x, .54f, .114f, .09f, .038f)
        dot(ink, x, .567f, .054f)
        line(ink, .047f * i, .416f, .30f * i, .532f, .065f)
    }
    arc(ink, 0f, .804f, .134f, .094f, 204f, 132f, .044f)
}

private fun PlantArt.horseshoe(gilded: Boolean) {
    val paint = if (gilded) gold else Color(0xFFED5F55)
    val shade = if (gilded) amber else Color(0xFF973A56)
    val tip = if (gilded) Color(0xFFFFEDA0) else silver
    box(cream, -.411f, -.12f, .82f, 1.03f, .29f, .08f)
    oval(shade, 0f, .168f, .631f, .163f, .07f)
    eyes(.034f, .540f, 1.06f)
    // Draw from the right pole through the bottom of the U to the left pole.
    for (pass in 0..1) {
        val c = if (pass == 0) ink else paint
        val width = if (pass == 0) .495f else .33f
        arc(c, 0f, -.493f, .532f, .532f, 0f, 180f, width)
        for (i in -1..1 step 2) {
            line(c, .532f * i, -.493f, .532f * i, -.736f, width)
        }
    }
    for (i in -1..1 step 2) {
        val x = .532f * i
        box(tip, x - .211f, -.963f, .422f, .27f, .05f, .073f)
        line(Color.White, x - .10f, -.87f, x + .09f, -.87f, .052f)
        if (action > .1f) {
            arc(gold, x, -.81f, .428f, .329f, if (i < 0) 142f else -38f, 76f, .063f)
        }
    }
    arc(tip, 0f, -.493f, .609f, .607f, 94f, 46f, .064f)
    if (gilded) {
        val y = -.622f + .068f * sin(phase)
        dot(amber, 0f, y, .235f, .062f)
        dot(gold, 0f, y, .173f)
        poly(cream, 0f, y - .132f, .092f, y, 0f, y + .132f, -.092f, y)
        smile(.054f, .717f, .104f)
    } else {
        line(ink, -.221f, .356f, -.054f, .436f, .057f)
        line(ink, .072f, .438f, .268f, .366f, .057f)
    }
}

private fun PlantArt.stoneChomper() {
    val lift = .082f * sin(phase * 3f) + .10f * action
    val slate = Color(0xFF586775)
    val shadow = Color(0xFF3D4859)
    // A darker headstone remains visible between the two granite jaws.
    poly(stone, -.83f, .20f, -.49f, -.064f, .60f, -.064f, .89f, .62f,
        .65f, .894f, -.49f, .929f, -.809f, .73f, edge = .081f)
    oval(ink, .021f, .206f, .862f, .519f, .081f)
    box(slate, -.364f, .04f, .755f, .845f, .101f, .073f)
    line(silver, -.138f, .485f, .164f, .485f, .076f)
    line(silver, .015f, .351f, .015f, .712f, .083f)
    for (i in -1..1 step 2) {
        poly(cream, .44f*i, .62f, .58f*i, .275f, .724f*i, .54f, edge=.045f)
        dot(slate, .93f*i, .756f, .082f, .058f)
    }
    for (i in -2..2) {
        val x = .292f*i
        val y = -.07f - lift
        poly(cream, x - .164f, y, x + .156f, y, x + .015f, y + .363f, edge=.05f)
    }
    poly(stone, -.90f, -.022f-lift, -.822f, -.518f-lift, -.556f, -.803f-lift,
        -.055f, -.86f-lift, .067f, -.695f-lift, .216f, -.772f-lift,
        .598f, -.718f-lift, .85f, -.443f-lift, .915f, -.032f-lift, edge=.088f)
    poly(silver, -.739f, -.497f-lift, -.499f, -.746f-lift, -.077f, -.797f-lift,
        -.228f, -.618f-lift, -.47f, -.601f-lift)
    for (i in -1..1 step 2) {
        val x = .295f * i
        val y = -.322f - lift
        oval(shadow, x, y, .22f, .174f)
        dot(gold, x - i*.037f, y + .018f, .117f)
        dot(ink, x - i*.037f, y + .034f, .054f)
        line(ink, x - .178f * i, y - .061f, x + .208f * i, y - .21f, .078f)
    }
}

private fun PlantArt.roastBean() {
    val brown = Color(0xFF935034)
    val highlight = Color(0xFFC97A49)
    scope.drawPath(CapPaths.bean, brown)
    scope.drawPath(CapPaths.bean, ink, style = Stroke(.082f))
    arc(highlight, .00f, .06f, .673f, .791f, 181f, 73f, .137f)
    scope.drawPath(CapPaths.crease, Color(0xFF54332E), style = Stroke(.112f))
    for (i in -1..1 step 2) {
        val x = i * .33f + .066f
        val y = -.074f - .088f * i
        oval(cream, x, y, .152f, .222f, .057f)
        oval(ink, x + .043f, y, .076f, .139f)
        dot(Color.White, x + .029f, y - .057f, .032f)
        line(ink, x - .127f, y - .301f, x + .097f, y - .34f, .066f)
    }
    oval(ink, .046f, .318f, .238f, .164f)
    oval(rose, .09f, .382f, .135f, .062f)
    line(cream, -.070f, .24f, .172f, .23f, .081f)
    for (i in 0..1) {
        val x = -.827f + .244f * i
        val y = -.746f + .077f * sin(phase + i)
        arc(silver, x, y, .056f, .105f, 35f, 112f, .075f)
        arc(silver, x + .096f, y - .112f, .064f, .116f, 165f, 103f, .075f)
    }
}

private fun PlantArt.mimic() {
    val ivory = Color(0xFFF7F6EE)
    val slate = Color(0xFF4C5770)
    val wave = .060f * sin(phase)
    box(slate, -.416f, .115f, .832f, .772f, .211f, .083f)
    for (row in 0..1) {
        line(ivory, -.305f, .551f + .19f * row, .305f, .551f + .19f * row, .072f)
    }
    for (i in -1..1 step 2) {
        line(ink, .302f*i, .448f, .68f*i, .35f + wave*i, .185f)
        oval(ivory, .745f*i, .271f + wave*i, .166f, .222f, .064f)
        dot(ivory, .604f*i, .292f + wave*i, .091f, .046f)
    }
    box(ivory, -.599f, -.56f, 1.198f, .992f, .382f, .078f)
    for (i in -1..1 step 2) {
        val x = .215f*i + .031f
        oval(ink, x, -.048f, .067f, .139f)
        dot(ivory, x + .024f, -.118f, .030f)
        arc(ink, x, -.22f + i*.031f, .115f, .064f, 210f, 126f, .046f)
        dot(stone, .416f*i, .117f, .079f)
    }
    oval(ink, .042f, .237f, .078f, .09f)
    // Tilted artist's cap with a tiny silver leaf.
    oval(slate, -.137f, -.663f, .669f, .258f, .083f)
    line(ink, -.528f, -.442f, .508f, -.543f, .116f)
    line(ink, -.235f, -.802f, -.282f, -1f, .109f)
    poly(cream, .25f, -.611f, .36f, -.802f, .565f, -.862f, .493f, -.667f, edge=.046f)
}

private fun PlantArt.reedCat() {
    val ginger = Color(0xFFED9A5B)
    val wheat = Color(0xFFFFD19B)
    val reed = Color(0xFF955242)
    oval(deep, -.015f, .712f, .971f, .243f, .076f)
    oval(leaf, -.02f, .653f, .905f, .184f)
    line(lime, -.616f, .724f, -.083f, .627f, .062f)
    line(lime, .696f, .715f, .374f, .618f, .051f)
    // Seed spikes leave the top of the tall reed, clear of both ears.
    line(ink, -.4f, .681f, -.70f, -.61f, .188f)
    line(leaf, -.4f, .681f, -.70f, -.61f, .092f)
    box(reed, -.868f, -.953f, .335f, .77f, .167f, .074f)
    line(wheat, -.769f, -.782f, -.769f, -.572f, .058f)
    if (action > 0f) dot(gold.copy(alpha = action), -.70f, -.95f, .14f)
    oval(ginger, .145f, .315f, .415f, .431f, .073f)
    for (i in -1..1 step 2) {
        oval(wheat, .159f + .231f*i, .604f, .142f, .104f, .049f)
        poly(ginger, .15f + .085f * i, -.506f, .15f + .582f*i, -.919f,
            .15f + .609f*i, -.119f, edge=.076f)
        poly(rose, .15f + .282f*i, -.522f, .15f + .483f*i, -.706f, .15f + .512f*i, -.332f)
    }
    oval(ginger, .148f, -.132f, .686f, .526f, .073f)
    for (i in -1..1 step 2) {
        val x = .19f + .26f * i
        oval(wheat, .195f + .144f * i, .073f, .237f, .152f)
        oval(cream, x, -.167f, .129f, .161f, .043f)
        oval(ink, x + .032f, -.165f, .068f, .119f)
        dot(Color.White, x + .048f, -.223f, .035f)
        line(ink, .187f + .426f*i, .012f, .177f + .818f*i, -.073f, .045f)
        line(ink, .187f + .402f*i, .106f, .173f + .738f*i, .21f, .044f)
        arc(ink, .188f + .095f*i, .063f, .092f, .079f, 10f, 160f, .037f)
    }
    poly(reed, .083f, -.005f, .294f, -.005f, .184f, .083f, edge = .033f)
    dot(gold, .151f, .428f, .093f, .043f)
}

internal fun PlantArt.capPlant() {
    when (type) {
        PUFF, SEASHROOM -> buttonCap(type == SEASHROOM)
        SUNSHROOM -> sunCap()
        FUME -> fumeCap()
        HYPNO -> tranceCap()
        SCAREDY -> shyCap()
        ICE -> crystalCap()
        DOOM -> volcanoCap()
        GLOOM -> gloomCap()
        MAGNET, GOLDMAGNET -> horseshoe(type == GOLDMAGNET)
        GRAVE -> stoneChomper()
        COFFEE -> roastBean()
        IMITATER -> mimic()
        CATTAIL -> reedCat()
        else -> Unit
    }
}
