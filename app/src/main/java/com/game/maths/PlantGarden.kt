package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.DefensePlant.*
import kotlin.math.sin

private val honey = Color(0xFFFFA237)
private val ember = Color(0xFFF34E44)
private val citrus = Color(0xFFFFE670)
private val apricot = Color(0xFFFFC88B)
private val brown = Color(0xFF964F35)
private val walnut = Color(0xFFC88247)
private val biscuit = Color(0xFFE9AC60)
private val dew = Color(0xFFA0F0E2)
private val jade = Color(0xFF2AA383)
private val rim = Stroke(.069f, join = StrokeJoin.Round)

// Curves stay in local coordinates and can be reused across all board cells.
private fun PlantArt.fillShape(path: Path, color: Color) {
    scope.drawPath(path, color)
    scope.drawPath(path, ink, style = rim)
}

internal fun PlantArt.gardenPlant() {
    when (type) {
        SUN, TWINSUN, MARIGOLD -> flowers()
        WALL, TALLNUT -> shell()
        MINE -> potato()
        LILYPAD -> pad()
        TANGLE -> seaweed()
        JALAPENO -> pepper()
        SPIKEWEED, SPIKEROCK -> spikes()
        TORCHWOOD -> stump()
        PLANTERN -> lantern()
        BLOVER -> clover()
        GARLIC -> bulb()
        UMBRELLA -> umbrella()
        FLOWERPOT -> pot()
        else -> Unit
    }
}

private fun PlantArt.flowers() {
    val lift = .06f * action
    val twin = type == TWINSUN
    val white = type == MARIGOLD
    val radius = (if (twin) .55f else .88f) + lift
    sprout()
    for (i in 0..(if (twin) 1 else 0)) {
        val x = if (twin) (i - .5f) * 1.00f else 0f
        val y = if (twin) -.25f + (i - .5f) * .32f else -.14f
        line(ink, 0f, .79f, x, y, .21f)
        line(deep, 0f, .75f, x, y, .092f)
        scope.withTransform({
            translate(x, y - lift)
            scale(radius, radius, Offset.Zero)
        }) {
            if (white) {
                // Broad white scallops and an orange centre distinguish the coin flower.
                for (j in 0..7) rotate(j * 45f + 22.5f, Offset.Zero) {
                    oval(Color.White, 0f, -.64f, .26f, .345f, .063f)
                    oval(apricot, 0f, -.52f, .112f, .177f)
                }
                dot(Color(0xFFE46820), 0f, 0f, .59f, .075f)
                dot(honey, 0f, -.055f, .513f)
                for (j in 0..4) rotate(j * 72f, Offset.Zero) {
                    dot(citrus, 0f, -.424f, .048f)
                }
            } else {
                for (j in 0..9) rotate(j * 36f, Offset.Zero) {
                    poly(if (j % 2 == 0) citrus else gold, -.24f, -.54f,
                        -.216f, -.78f, 0f, -1.0f, .216f, -.78f, .24f, -.54f, edge = .065f)
                }
                dot(brown, 0f, 0f, .67f, .077f)
                dot(biscuit, 0f, -.04f, .543f)
                arc(apricot, 0f, -.04f, .445f, .445f, 211f, 80f, .071f)
                for (side in -1..1 step 2) oval(Color(0xFFE46B48), .347f * side, .095f, .101f, .067f)
            }
            eyes(0f, -.07f, if (white) 1.05f else 1.22f, .52f)
            smile(0f, .135f, if (white) .13f else .199f)
        }
    }
}

private fun PlantArt.shell() {
    val tall = type == TALLNUT
    val top = if (tall) -1.03f else -.72f
    val w = if (tall) .61f else .74f
    val cap = if (tall) .54f else .73f
    box(walnut, -w, top, w * 2f, .94f - top, cap, .079f)
    box(biscuit, -w + .045f, top + .04f, w * 1.81f, .745f - top, cap * .89f)
    arc(apricot, -.052f, top + cap, cap * .76f, cap * .74f, 202f, 85f, .097f)
    for (side in -1..1 step 2) {
        val x = (w - .18f) * side
        line(walnut, x, .13f, x + side * .046f, .32f, .06f)
        line(walnut, x + side * .046f, .32f, x - side * .032f, .51f, .06f)
        dot(brown, x * .78f, .61f, .038f)
    }
    val y = if (tall) -.375f else -.075f
    eyes(.035f, y, 1.34f)
    if (tall) {
        for (side in -1..1 step 2)
            line(brown, .045f + .029f * side, y - .11f, .045f + .33f * side, y - .254f, .099f)
        line(ink, -.17f, y + .30f, .22f, y + .30f, .07f)
        line(ink, -.17f, y + .30f, -.24f, y + .38f, .07f)
    } else {
        oval(ink, .03f, .27f, .221f, .135f)
        box(cream, -.084f, .153f, .15f, .105f, .024f)
    }
}

private fun PlantArt.potato() {
    oval(brown, 0f, .684f, .945f, .216f, .069f)
    val y = if (ready) .219f else .57f
    box(walnut, -.719f, y - .471f, 1.438f, .83f - y + .47f, .433f, .073f)
    oval(biscuit, -.031f, y - .076f, .624f, .341f)
    line(ink, 0f, y - .43f, .02f, y - .88f, .13f)
    box(brown, -.216f, y - .571f, .432f, .209f, .058f, .064f)
    if (ready) dot(ember.copy(alpha = .28f), .02f, y - .91f, .267f + .05f * sin(phase * 2f))
    dot(if (ready) ember else Color(0xFF8495A0), .02f, y - .91f, .193f, .075f)
    dot(cream, -.023f, y - .979f, .055f)
    eyes(.046f, y, 1.27f)
    if (ready) {
        box(cream, -.136f, .477f, .344f, .18f, .055f, .049f)
        line(ink, .031f, .49f, .031f, .634f, .033f)
    }
    for (side in -1..1 step 2) {
        dot(walnut, .68f * side, .72f, .137f, .052f)
        dot(brown, .472f * side, .781f, .108f, .051f)
    }
}

private val lily = Path().apply {
    moveTo(.385f, -.31f)
    cubicTo(-.385f, -.47f, -1f, -.243f, -1f, .018f)
    cubicTo(-1f, .48f, 1f, .48f, 1f, .018f)
    quadraticTo(1f, -.061f, .907f, -.119f)
    lineTo(.158f, .01f)
    close()
}

private fun PlantArt.pad() {
    fillShape(lily, leaf)
    arc(deep, .008f, .01f, .906f, .269f, 13f, 155f, .082f)
    line(lime, -.783f, -.11f, .042f, .025f, .064f)
    line(lime, -.379f, .175f, .042f, .025f, .048f)
    line(lime, .042f, .025f, .679f, .135f, .048f)
    dot(dew, -.513f, -.197f, .072f)
    dot(cream, -.537f, -.219f, .022f)
}

private val frond = Path().apply {
    moveTo(.23f, .67f)
    cubicTo(.68f, .21f, .11f, -.48f, .793f, -.90f)
    quadraticTo(.989f, -.782f, .768f, -.282f)
    cubicTo(.662f, .031f, 1.03f, .45f, .509f, .682f)
    close()
}

private fun PlantArt.seaweed() {
    oval(dew, 0f, .706f, 1.01f, .20f)
    oval(deep, 0f, .692f, .878f, .143f)
    for (side in -1..1 step 2) {
        scope.withTransform({
            scale(side.toFloat(), 1f, Offset.Zero)
            rotate(5f * sin(phase + side), Offset(.4f, .6f))
        }) {
            fillShape(frond, if (side == 1) jade else leaf)
            arc(lime, .931f, -.26f, .35f, .513f, 170f, 46f, .05f)
        }
    }
    oval(deep, 0f, .404f, .57f, .341f, .075f)
    poly(jade, -.307f, .20f, -.31f, -.267f, .029f, -.80f,
        .278f, -.369f, .23f, .19f, edge = .061f)
    oval(jade, -.01f, .296f, .503f, .207f)
    eyes(.04f, .31f, 1.20f)
    line(dew, -.386f, .728f, .244f, .712f, .067f)
}

private val pepperSkin = Path().apply {
    moveTo(.05f, -.679f)
    cubicTo(.90f, -.659f, .91f, .675f, -.257f, .848f)
    quadraticTo(-.77f, .926f, -.94f, .512f)
    cubicTo(-.11f, .804f, -1.02f, -.682f, .05f, -.679f)
    close()
}

private fun PlantArt.pepper() {
    fillShape(pepperSkin, ember)
    arc(Color(0xFFFFAD7D), -.031f, -.062f, .317f, .395f, 158f, 71f, .068f)
    line(ink, .009f, -.59f, -.16f, -.932f, .202f)
    line(leaf, .009f, -.59f, -.16f, -.932f, .092f)
    poly(lime, -.415f, -.591f, -.138f, -.784f, .235f, -.781f,
        .442f, -.563f, .173f, -.577f, .03f, -.416f, -.13f, -.582f, edge = .067f)
    eyes(.19f, -.097f, 1.315f)
    for (side in -1..1 step 2)
        line(ink, .19f + side * .03f, -.19f, .19f + side * .344f, -.335f, .084f)
    box(cream, -.047f, .15f, .51f, .208f, .088f, .067f)
    line(ink, .196f, .162f, .196f, .336f, .042f)
    poly(honey, .706f, -.35f, .852f, -.61f, .825f, -.46f,
        1.02f, -.51f, .80f, -.225f, edge = .04f)
}

private fun PlantArt.spikes() {
    val rock = type == SPIKEROCK
    val base = if (rock) Color(0xFF5D7084) else deep
    val tip = if (rock) Color(0xFFC5DCDF) else lime
    val ridge = if (rock) Color(0xFF88A2B9) else leaf
    oval(base, 0f, .588f, 1.016f, .289f, .077f)
    for (i in -2..2) {
        val x = .387f * i
        val y = (if (rock) -.51f else -.28f) + .10f * i * i - .14f * action
        poly(ridge, x - .205f, .536f, x + .062f * i, y, x + .203f, .552f, edge = .062f)
        poly(tip, x - .14f, .443f, x + .056f * i, y + .172f, x + .029f, .497f)
    }
    box(base, -.498f, .15f, .996f, .539f, .201f, .058f)
    eyes(.043f, .412f, 1.16f)
    if (rock) for (side in -1..1 step 2)
        poly(tip, .053f * side, .25f, .419f * side, .09f, .35f * side, .253f, edge = .044f)
}

private val fire = Path().apply {
    moveTo(-.574f, -.147f)
    quadraticTo(-.792f, -.485f, -.491f, -.82f)
    quadraticTo(-.54f, -.494f, -.303f, -.453f)
    quadraticTo(-.271f, -.975f, .138f, -1.052f)
    quadraticTo(.009f, -.807f, .313f, -.65f)
    quadraticTo(.475f, -.571f, .511f, -.836f)
    quadraticTo(.767f, -.486f, .541f, -.171f)
    quadraticTo(-.037f, .135f, -.574f, -.147f)
    close()
}

private fun PlantArt.stump() {
    for (side in -1..1 step 2) {
        val x = side.toFloat()
        poly(brown, x * .27f, .708f, x * .526f, .522f, x * .951f, .82f,
            x * .814f, .955f, x * .299f, .892f, edge = .067f)
    }
    box(brown, -.622f, -.308f, 1.244f, 1.22f, .188f, .086f)
    box(walnut, -.521f, -.236f, .937f, 1.10f, .172f)
    oval(biscuit, 0f, -.231f, .692f, .178f, .076f)
    oval(brown, 0f, -.235f, .493f, .087f)
    val flicker = sin(phase * 2f)
    scope.withTransform({
        rotate(5f * flicker, Offset(0f, -.19f))
        scale(1f, .921f + .058f * sin(phase * 3f), Offset(0f, -.19f))
    }) {
        fillShape(fire, Color(0xFFFF6C2D))
        poly(gold, -.38f, -.198f, -.377f, -.43f, -.223f, -.342f,
            -.067f, -.742f, .156f, -.372f, .36f, -.497f, .293f, -.158f, -.111f, -.088f)
        oval(cream, -.027f, -.246f, .132f, .155f)
    }
    for (side in -1..1 step 2) {
        line(brown, side * .431f, .057f, side * .397f, .556f, .058f)
        line(brown, side * .397f, .556f, side * .45f, .731f, .058f)
    }
    eyes(.032f, .223f, 1.26f)
    oval(ink, .026f, .606f, .244f, .167f)
    oval(honey, .02f, .636f, .143f, .082f)
}

private val hangingStem = Path().apply {
    moveTo(-.439f, .839f)
    cubicTo(-.977f, -.126f, -.646f, -.762f, -.227f, -.791f)
    quadraticTo(.228f, -.844f, .272f, -.393f)
}

private fun PlantArt.lantern() {
    val glow = .5f + .5f * sin(phase)
    for (i in 0..1) dot(gold.copy(alpha = .14f + .131f * glow), .174f,
        .131f, .842f + .143f * i + .048f * glow)
    scope.drawPath(hangingStem, ink, style = Stroke(.208f))
    scope.drawPath(hangingStem, deep, style = Stroke(.088f))
    sprout(-.306f, .823f, .84f)
    scope.rotate(-29f, Offset(-.508f, -.697f)) {
        oval(leaf, -.647f, -.794f, .32f, .15f, .059f)
        line(lime, -.761f, -.79f, -.494f, -.694f, .047f)
    }
    scope.rotate(5f * sin(phase), Offset(.222f, -.613f)) {
        line(ink, .211f, .443f, .211f, .847f, .098f)
        dot(gold, .211f, .821f, .109f, .054f)
        oval(honey, .209f, .062f, .626f, .594f, .071f)
        oval(citrus, .209f, .058f, .501f, .537f)
        oval(cream, .209f, .052f, .381f, .504f)
        box(deep, -.081f, .519f, .579f, .155f, .074f, .064f)
        poly(leaf, -.35f, -.318f, -.043f, -.604f, .442f, -.604f, .751f, -.318f,
            .457f, -.342f, .207f, -.197f, -.034f, -.346f, edge = .071f)
        line(lime, .004f, -.488f, .346f, -.488f, .065f)
        eyes(.234f, .021f, 1.096f)
        smile(.234f, .245f)
    }
    line(citrus, .851f, -.442f, .985f, -.598f, .068f)
    line(citrus, .924f, -.224f, 1.032f, -.256f, .064f)
}

private val heartLeaf = Path().apply {
    moveTo(0f, -.142f)
    cubicTo(-.137f, -.243f, -.648f, -.66f, -.441f, -.926f)
    quadraticTo(-.268f, -1.112f, .014f, -.851f)
    quadraticTo(.333f, -1.131f, .475f, -.845f)
    cubicTo(.597f, -.589f, .179f, -.246f, 0f, -.142f)
    close()
}

private fun PlantArt.clover() {
    line(ink, -.072f, .11f, .086f, .788f, .221f)
    line(leaf, -.072f, .11f, .086f, .788f, .099f)
    sprout(.065f, .807f, .78f)
    scope.withTransform({
        translate(-.025f, -.042f)
        rotate(-10f + 8f * sin(phase) + 120f * action, Offset.Zero)
    }) {
        for (i in 0..2) rotate(i * 120f, Offset.Zero) {
            fillShape(heartLeaf, when (i) {
                0 -> lime
                1 -> leaf
                else -> jade
            })
            line(deep, 0f, -.735f, 0f, -.299f, .073f)
            line(deep, 0f, -.511f, .189f, -.672f, .046f)
        }
    }
    dot(dew, -.023f, -.042f, .413f, .076f)
    eyes(-.011f, -.105f, 1.04f)
    oval(deep, .159f, .139f, .161f, .097f, .044f)
    oval(ink, .245f, .132f, .055f, .08f)
    line(cream, .412f, .105f, .785f, .082f, .068f)
    line(dew, .493f, .233f, .87f, .258f, .056f)
}

private fun PlantArt.bulb() {
    for (side in -1..1 step 2) {
        val x = side.toFloat()
        line(ink, x * .036f, -.506f, x * .174f, -.935f, .164f)
        line(lime, x * .036f, -.506f, x * .174f, -.935f, .076f)
        line(brown, x * .086f, .724f, x * .257f, .925f, .068f)
        scope.rotate(-x * 19f, Offset(x * .384f, .236f)) {
            oval(Color(0xFFDEBFCA), x * .384f, .236f, .414f, .581f, .075f)
            oval(cream, x * .379f, .128f, .358f, .423f)
        }
    }
    oval(cream, 0f, .085f, .498f, .70f, .072f)
    oval(Color.White, -.035f, -.088f, .397f, .468f)
    eyes(.032f, .081f, 1.297f)
    for (side in -1..1 step 2)
        line(ink, .032f + side * .057f, -.198f, .032f + side * .251f, -.105f, .052f)
    oval(ink, .034f, .443f, .152f, .102f)
}

private val canopy = Path().apply {
    moveTo(-1.046f, .013f)
    quadraticTo(-.95f, -.746f, 0f, -.85f)
    quadraticTo(.92f, -.788f, 1.046f, .013f)
    quadraticTo(.779f, -.155f, .483f, .019f)
    quadraticTo(0f, -.185f, -.483f, .019f)
    quadraticTo(-.779f, -.155f, -1.046f, .013f)
    close()
}

private val centralLeaf = Path().apply {
    moveTo(0f, -.85f)
    quadraticTo(.501f, -.632f, .506f, .013f)
    quadraticTo(0f, -.172f, -.506f, .013f)
    quadraticTo(-.501f, -.632f, 0f, -.85f)
    close()
}

private fun PlantArt.umbrella() {
    sprout()
    val y = -.14f * action
    box(leaf, -.354f, -.191f + y, .708f, .968f - y, .33f, .078f)
    oval(lime, -.039f, .317f + .5f * y, .246f, .375f)
    eyes(.019f, .222f + .5f * y, 1.039f)
    smile(.022f, .432f + .5f * y, .115f)
    scope.withTransform({
        translate(0f, y)
        scale(.95f + .19f * action, 1f - .27f * action, Offset.Zero)
    }) {
        dot(gold, 0f, -.863f, .139f, .063f)
        fillShape(canopy, jade)
        fillShape(centralLeaf, lime)
        line(deep, 0f, -.709f, 0f, -.156f, .066f)
        for (side in -1..1 step 2) {
            val x = side.toFloat()
            line(leaf, 0f, -.293f, x * .282f, -.446f, .062f)
            line(leaf, 0f, -.49f, x * .155f, -.588f, .05f)
            line(dew, x * .476f, -.543f, x * .78f, -.269f, .051f)
            dot(dew, x * 1.013f, .076f, .082f, .043f)
        }
    }
}

private fun PlantArt.pot() {
    // A low rim leaves room for whatever is planted in this pot.
    poly(brown, -.818f, -.054f, .818f, -.054f, .659f, .48f, -.659f, .48f, edge = .071f)
    poly(Color(0xFFE18454), -.75f, -.009f, .542f, -.009f, .43f, .431f, -.608f, .431f)
    box(Color(0xFFE98951), -.936f, -.159f, 1.872f, .268f, .104f, .071f)
    oval(apricot, 0f, -.132f, .926f, .163f, .063f)
    oval(Color(0xFF6E3B36), 0f, -.12f, .753f, .083f)
    line(apricot, -.547f, .199f, -.506f, .335f, .077f)
    poly(cream, 0f, .161f, .158f, .294f, 0f, .412f, -.158f, .294f)
}
