package com.naryzach.ironlog.ui.figure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Small helpers for writing animation templates. The canvas is 100 x 100; y grows downwards and the floor is at 89.6.
 * Side view: the figure faces right, x is forward. Front view: x is left/right across the body and the figure faces the viewer.
 */

internal fun p(x: Number, y: Number) = Pt(x.toFloat(), y.toFloat())

internal fun line(a: Pt, b: Pt, width: Number = 3, role: Role = Role.PROP_SOFT) = Prop.Line(a, b, width.toFloat(), role)

/** Where the shoulder ends up for a pelvis / trunk angle (mirrors Skeleton.solve), plus an offset. */
internal fun sh(pelvis: Pt, trunk: Float, dx: Number = 0, dy: Number = 0): Pt {
    val r = trunk * PI.toFloat() / 180f
    return Pt(
        pelvis.x + sin(r) * Body.SHOULDER_AT + dx.toFloat(),
        pelvis.y - cos(r) * Body.SHOULDER_AT + dy.toFloat(),
    )
}

/** Where the neck ends up for a pelvis / trunk angle. */
internal fun neckAt(pelvis: Pt, trunk: Float): Pt {
    val r = trunk * PI.toFloat() / 180f
    return Pt(pelvis.x + sin(r) * Body.TORSO, pelvis.y - cos(r) * Body.TORSO)
}

/** A side-view pose. Hands default to a single point (both arms together); feet likewise unless the far leg differs. */
internal fun pose(
    pelvis: Pt, trunk: Float = 0f, foot: Pt, hand: Pt,
    footR: Pt = foot, handR: Pt = hand, toe: Pt? = null, toeR: Pt? = toe, head: Float = 0f, lift: Float = 0f,
) = Pose(pelvis, trunk, head, foot, footR, hand, handR, toe, toeR, lift)

/** A front-view pose: left / right are the figure's left and right as drawn on screen. */
internal fun fpose(
    pelvis: Pt, footL: Pt, footR: Pt, handL: Pt, handR: Pt, trunk: Float = 0f, head: Float = 0f, lift: Float = 0f,
    kneeL: Pt? = null, kneeR: Pt? = null, lean: Float = 0f, toeL: Pt? = null, toeR: Pt? = null,
    elbowL: Pt? = null, elbowR: Pt? = null,
) = Pose(pelvis, trunk, head, footL, footR, handL, handR, toeL, toeR, lift, kneeL, kneeR, lean, elbowL, elbowR)

/** Hands hanging straight down at the sides (side view), relative to the shoulder. */
internal fun hang(pelvis: Pt, trunk: Float = 0f, dx: Number = 0, dy: Number = 24) = sh(pelvis, trunk, dx, dy)

internal const val GROUND_Y = 89.6f

/** Pelvis height when standing tall on straight legs, and where the feet are planted. */
internal val standingPelvis = p(50, 51)
internal val standFoot = p(50, 86)

/** A flat bench with two legs, lying figure's pelvis sits at about (46, 68). */
internal val bench = listOf(
    line(p(10, 73.5), p(66, 73.5), 4.2),
    line(p(16, 74), p(16, 89), 2.2),
    line(p(60, 74), p(60, 89), 2.2),
)
