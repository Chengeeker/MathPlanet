package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

private val denim = Color(0xFF38516A)
private val denimLight = Color(0xFF577DA0)
private val strap = Color(0xFF9B5640)
private val scarf = Color(0xFFF05D46)
private val giantSkin = Color(0xFF75C6A1)
private val giantShade = Color(0xFF428B80)
private val giantLight = Color(0xFFA3E1B3)
private val steel = Color(0xFFD3F1F3)

internal fun ZombieArt.heavy() {
    when (type) {
        ZombieKind.GIANT -> giant()
        ZombieKind.IMP -> imp()
        ZombieKind.BOSS -> walkingMech()
        else -> return
    }
}

// The passenger and the running imp share the swept ears, flame-coloured crest and grin.
private fun ZombieArt.impHead(x: Float, y: Float, r: Float) {
    poly(shade, x - .74f * r, y - .21f * r, x - 1.29f * r, y - .44f * r,
        x - .88f * r, y + .42f * r, edge = .09f * r)
    poly(scarf, x - .33f * r, y - .76f * r, x - .20f * r, y - 1.4f * r,
        x + .14f * r, y - 1.16f * r, x + .82f * r, y - 1.36f * r,
        x + .53f * r, y - .68f * r, edge = .1f * r)
    face(x, y, r, grin = true)
    poly(skin, x + .72f * r, y - .22f * r, x + 1.44f * r, y - .62f * r,
        x + 1.10f * r, y + .21f * r, x + .81f * r, y + .36f * r, edge = .09f * r)
    dot(gold, x + .93f * r, y + .29f * r, .135f * r, .048f * r)
}

private fun ZombieArt.imp(carried: Boolean = false) {
    val airborne = carried || jumpingMs > 0L
    val flight = if (airborne) lift.coerceIn(0f, 1f) else 0f
    val run = if (biting || airborne) 0f else sin(phase * 2f)
    val bob = -.12f * abs(run)
    val bite = if (biting && !carried) (actionMs / 260f).coerceIn(0f, 1f) else 0f
    for (side in -1..1 step 2) {
        val x = side * (.19f + .32f * run + .33f * flight)
        val y = 1f - .26f * (max(0f, side * run) + flight)
        line(ink, side * .12f, .50f + bob, x, y, .23f)
        line(denimLight, side * .12f, .50f + bob, x, y, .12f)
        box(scarf, x - .23f, y - .09f, .36f, .21f, .09f, .07f)
    }
    val flap = if (carried) 0f else .10f * sin(phase * 2f)
    poly(scarf, .16f, .12f + bob, .90f, .02f + flap, .73f, .21f + flap, .93f, .35f + flap,
        .29f, .38f + bob, edge = .07f)
    val reach = .35f + bob - .19f * run - .15f * bite - .59f * flight
    line(ink, -.22f, .27f + bob, -.72f, reach, .20f)
    dot(skin, -.74f, reach, .12f, .065f)
    oval(denim, 0f, .32f + bob, .32f, .40f, .08f)
    line(gold, -.14f, .56f + bob, .24f, .19f + bob, .13f)
    val fistY = .46f + bob + .17f * run - .49f * flight
    line(ink, .20f, .22f + bob, .54f, fistY, .20f)
    dot(skin, .56f, fistY, .13f, .065f)
    oval(scarf, -.07f, .17f + bob, .43f, .13f, .06f)
    impHead(-.12f - .09f * bite, -.31f + bob - .07f * bite, .51f)
}

private fun ZombieArt.giant() {
    val stride = if (biting || throwMs > 0L) 0f else sin(phase)
    val bob = .045f * abs(stride)
    val swing = when {
        actionMs in 1L..260L -> sin(actionMs / 260f * Math.PI.toFloat())
        biting -> -.44f
        else -> 0f
    }
    // First reach into the sling, then lift the actual passenger to the release point.
    val winding = throwMs > 0L && grip != null
    val progress = if (winding) 1f - throwMs / GIANT_WINDUP_MS.toFloat() else 0f
    val recover = if (summoned && grip != null) ((actionMs - 260L) / 300f).coerceIn(0f, 1f) else 0f
    val toss = if (winding) (progress * 3f).coerceAtMost(1f) else recover
    val raised = if (winding) ((progress * 3f - 1f) * .5f).coerceAtLeast(0f) else recover
    val reach = sin(raised * Math.PI.toFloat())
    val riderX = .83f + ((grip?.center?.x ?: .83f) - .83f) * raised + .26f * reach
    val riderY = -.67f + ((grip?.center?.y ?: -.67f) + .67f) * raised - .16f * reach
    val riderR = .44f + ((grip?.radius ?: .44f) - .44f) * raised
    // Heavy soles alternate while the shoulder on the same side swings back.
    for (side in -1..1 step 2) {
        val x = side * (.38f + .13f * stride)
        val y = .99f - .14f * max(0f, side * stride)
        line(ink, side * .28f, .38f, x, y, .47f)
        line(denim, side * .28f, .38f, x, y, .35f)
        box(strap, x - .34f, y - .14f, .59f, .30f, .11f, .075f)
        line(ink, x - .30f, y + .13f, x + .21f, y + .13f, .105f)
    }
    // Sling remains attached to the back after the real imp joins the walkers.
    line(ink, .64f, .17f, .85f, -.62f - bob, .56f)
    line(strap, .64f, .17f, .85f, -.62f - bob, .43f)
    oval(ink, .85f, -.61f - bob, .27f, .10f)
    if (!summoned && raised == 0f) {
        impHead(.78f, -.81f - bob, .224f)
        dot(skin, 1.02f, -.56f - bob, .084f, .046f)
    }
    line(gold, .68f, -.44f - bob, 1.03f, -.35f - bob, .11f)
    val left = -1.01f - .06f * stride - .085f * swing
    val impactY = .29f + .09f * stride + .43f * swing - bob
    line(ink, -.49f, -.08f - bob, left, impactY, .51f)
    line(giantShade, -.49f, -.08f - bob, left, impactY, .38f)
    dot(giantShade, -.70f, -.11f - bob, .33f, .075f)
    fist(left, impactY, giantShade)
    oval(if (friendly) shade else denim, .02f, .08f - bob, .78f, .64f, .085f)
    poly(denimLight, -.59f, -.15f - bob, .40f, -.17f - bob, .47f, .39f - bob,
        -.45f, .39f - bob, edge = .062f)
    line(ink, .56f, -.37f - bob, -.40f, .46f - bob, .23f)
    line(strap, .56f, -.37f - bob, -.40f, .46f - bob, .14f)
    box(gold, -.15f, .06f - bob, .24f, .23f, .045f, .05f)
    box(ink, -.55f, .46f - bob, 1.10f, .16f, .06f)
    box(gold, -.25f, .445f - bob, .31f, .19f, .045f, .04f)

    // A broad, projecting jaw and two square teeth make the giant readable at board scale.
    val hx = -.31f - .09f * swing
    val hy = -.54f - bob + .08f * swing
    dot(giantShade, hx + .48f, hy + .01f, .14f, .065f)
    box(giantSkin, hx - .53f, hy - .49f, 1.02f, .97f, .36f, .077f)
    line(giantLight, hx - .25f, hy - .38f, hx + .12f, hy - .38f, .073f)
    for (side in -1..1 step 2) {
        val eye = hx - .10f + side * .19f
        oval(cream, eye, hy - .048f, .16f, .185f, .047f)
        dot(ink, eye - .052f, hy - .026f, .075f)
        line(ink, eye - side * .135f, hy - .14f, eye + side * .15f, hy - .25f, .098f)
    }
    box(giantShade, hx - .58f, hy + .115f, 1.02f, .45f, .19f, .063f)
    box(ink, hx - .48f, hy + .19f, .74f, .15f + .13f * swing, .073f)
    for (side in -1..1 step 2) {
        box(cream, hx - .17f + side * .24f, hy + .155f, .132f, .175f, .04f)
    }
    line(giantSkin, hx - .28f, hy + .455f, hx + .04f, hy + .455f, .061f)

    val restX = .74f - .16f * stride - .27f * swing
    val restY = .47f - .14f * stride + .21f * swing - bob
    val fistX = restX + (riderX - restX) * toss - (if (summoned) .55f * reach else 0f)
    val fistY = restY + (riderY + .55f * riderR - restY) * toss
    val elbowX = .87f + (fistX - .74f) * .5f
    val elbowY = .19f - .35f * toss - bob
    line(ink, .57f, -.10f - bob, elbowX, elbowY, .50f)
    line(giantShade, .57f, -.10f - bob, elbowX, elbowY, .38f)
    dot(giantSkin, .55f, -.076f - bob, .36f, .076f)
    arc(giantLight, .55f, -.076f - bob, .255f, .255f, 202f, 86f, .071f)
    line(ink, elbowX, elbowY, fistX, fistY, .43f)
    line(gold, elbowX, elbowY, fistX, fistY, .30f)
    if (winding && raised > 0f) {
        scope.withTransform({
            translate(riderX, riderY)
            scale(riderR, riderR, Offset.Zero)
        }) { imp(carried = true) }
    }
    fist(fistX, fistY, giantSkin)
}

private fun ZombieArt.fist(x: Float, y: Float, color: Color) {
    box(color, x - .27f, y - .20f, .55f, .49f, .15f, .078f)
    for (side in -1..1 step 2) line(giantShade, x + .084f * side, y + .12f, x + .084f * side, y + .26f, .046f)
    oval(color, x - .16f, y - .09f, .15f, .11f, .05f)
}

private fun ZombieArt.walkingMech() {
    val stage = when {
        healthFraction <= .25f -> 4
        healthFraction <= .50f -> 3
        healthFraction <= .75f -> 2
        else -> 1
    }
    val shell = mechShell(stage)
    val walk = if (biting) 0f else sin(phase)
    // The projectile takes over at the held ball's centre. The claw follows through
    // after release instead of snapping to the top of its arc on the first frame.
    val throwing = actionMs in 1L..550L && specialMs < 550L
    val cast = if (throwing) sin(specialMs / 550f * Math.PI.toFloat()) else 0f
    val bob = .055f * abs(walk)
    for (side in -1..1 step 2) {
        val x = side * (.49f + .12f * walk)
        val y = .94f - .16f * max(0f, side * walk)
        line(ink, side * .27f, .39f, x, y, .39f)
        line(steel, side * .27f, .39f, x, y, .18f)
        dot(if (side > 0 && stage >= 3) scarf else shell, x, y - .21f, .17f, .08f)
        box(shell, x - .32f, y - .06f, .57f, .25f, .08f, .076f)
        line(ink, x - .27f, y + .17f, x + .21f, y + .17f, .085f)
    }
    box(denim, -.56f, .03f - bob, 1.10f, .63f, .20f, .09f)
    line(if (stage >= 3) scarf else gold, -.20f, .49f - bob, .22f, .49f - bob, .087f)
    for (side in -1..1 step 2) {
        val x = .85f * side
        val handX = if (side < 0) -1.06f - .13f * cast else .95f - .11f * walk
        val handY = if (side < 0) .25f - .57f * cast else .49f - .12f * walk
        line(ink, .44f * side, .19f - bob, x, .08f, .39f)
        line(steel, .44f * side, .19f - bob, x, .08f, .20f)
        line(ink, x, .08f, handX, handY, .32f)
        line(steel, x, .08f, handX, handY, .18f)
        dot(shell, x, .08f, .23f, .075f)
        dot(gold, x, .08f, .104f)
        val tip = if (side < 0) -.22f else .22f
        for (pincer in -1..1 step 2) {
            line(ink, handX, handY, handX + .15f * pincer, handY + tip, .15f)
            line(gold, handX, handY, handX + .15f * pincer, handY + tip, .08f)
        }
        dot(shell, handX, handY, .135f, .072f)
        if (side < 0 && !throwing) {
            val cy = handY - .32f
            dot(Color(0xFFFA8C43), handX, cy, .23f, .068f)
            line(ink, handX - .19f, cy, handX + .19f, cy, .044f)
            arc(ink, handX - .14f, cy, .15f, .22f, -86f, 172f, .044f)
        }
    }
    // Same driver and armour as the stationary finale. No target ring on a walking unit.
    scope.withTransform({
        translate(-.035f + .055f * cast, -.37f - bob)
        rotate(5f * cast, Offset.Zero)
        scale(.84f, .84f, Offset.Zero)
    }) {
        drawMechCabin(stage, pulse = sin(phase))
    }
}
