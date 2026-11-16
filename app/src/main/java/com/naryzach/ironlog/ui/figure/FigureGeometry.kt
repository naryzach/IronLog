package com.naryzach.ironlog.ui.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A little 2-D "mannequin" used to animate exercises. Poses are expressed as a few targets (pelvis, feet, hands, trunk
 * angle) and the limbs are solved with two-bone inverse kinematics, so bone lengths never stretch and feet stay planted.
 * Everything here is pure Kotlin and produces plain drawing primitives, so Compose and the JVM preview share it.
 */

data class Pt(val x: Float, val y: Float) {
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
    operator fun times(k: Float) = Pt(x * k, y * k)
    fun dist(o: Pt) = sqrt((x - o.x) * (x - o.x) + (y - o.y) * (y - o.y))
}

enum class FigureView { SIDE, FRONT }

enum class Part { TORSO_UPPER, TORSO_LOWER, SHOULDER, PELVIS, UPPER_ARM, FOREARM, THIGH, SHIN }

enum class Role { BODY, BODY_FAR, ACCENT, ACCENT_FAR, SECONDARY, SECONDARY_FAR, PROP, PROP_SOFT, GROUND }

/** Drawing primitives in a 100 x 100 box. */
sealed interface Prim {
    data class Seg(val a: Pt, val b: Pt, val width: Float, val role: Role) : Prim
    data class Dot(val c: Pt, val r: Float, val role: Role, val filled: Boolean = true, val stroke: Float = 1.2f) : Prim
    data class Poly(val points: List<Pt>, val role: Role, val filled: Boolean = true, val stroke: Float = 1.2f) : Prim
}

/** Where the figure's limbs should be. Sides: +1 bends the joint toward the figure's facing direction (right). */
data class Pose(
    val pelvis: Pt,
    /** 0 = upright, positive leans toward the facing direction (right), -90 = lying with head to the left. */
    val trunk: Float = 0f,
    val head: Float = 0f,
    val footL: Pt,
    val footR: Pt = footL,
    val handL: Pt,
    val handR: Pt = handL,
    val toeL: Pt? = null,
    val toeR: Pt? = toeL,
    val shoulderLift: Float = 0f,
    /**
     * Front view only. Explicit knee positions: from the front a squatting thigh points at the viewer and is drawn
     * short, with the knee flaring out, which two full-length bones cannot show. When set, the knee is drawn there
     * instead of being solved (so the thigh / shin are no longer full length).
     */
    val kneeL: Pt? = null,
    val kneeR: Pt? = null,
    /** Front view only: degrees the torso leans toward the viewer; it is drawn foreshortened by cos(lean). */
    val lean: Float = 0f,
    /** Explicit elbow positions (either view), for arms pointing at the viewer that two full-length bones cannot show. */
    val elbowL: Pt? = null,
    val elbowR: Pt? = null,
)

internal object Body {
    const val THIGH = 18f
    const val SHIN = 17.5f
    const val TORSO = 24f
    const val SHOULDER_AT = 21.5f
    const val UPPER_ARM = 12.5f
    const val FOREARM = 12f
    const val HEAD_R = 5.6f
    const val FOOT = 6.5f
    const val FRONT_SHOULDER_HALF = 8.5f
    const val FRONT_HIP_HALF = 4.5f
}

data class Joints(
    val head: Pt, val neck: Pt, val mid: Pt, val pelvis: Pt,
    val shoulderL: Pt, val shoulderR: Pt, val elbowL: Pt, val elbowR: Pt, val wristL: Pt, val wristR: Pt,
    val hipL: Pt, val hipR: Pt, val kneeL: Pt, val kneeR: Pt, val ankleL: Pt, val ankleR: Pt, val toeL: Pt, val toeR: Pt,
)

object Skeleton {
    /** Two-bone IK. Returns (joint, reachedEnd). */
    fun ik(root: Pt, target: Pt, l1: Float, l2: Float, side: Int): Pair<Pt, Pt> {
        var dx = target.x - root.x
        var dy = target.y - root.y
        var d = sqrt(dx * dx + dy * dy)
        if (d < 1e-4f) { dx = 0f; dy = 1f; d = 1f }
        val reach = d.coerceIn(abs(l1 - l2) + 0.05f, l1 + l2 - 0.05f)
        val ux = dx / d; val uy = dy / d
        val a = (l1 * l1 - l2 * l2 + reach * reach) / (2f * reach)
        val h = sqrt(max(0f, l1 * l1 - a * a))
        val joint = Pt(root.x + ux * a + uy * h * side, root.y + uy * a - ux * h * side)
        return joint to Pt(root.x + ux * reach, root.y + uy * reach)
    }

    /**
     * @param seatedFront front-view figures sitting on a machine: the thighs point at the viewer, so they are drawn
     *   foreshortened (hip to a knee straight above the foot) instead of being solved as full-length bones.
     */
    fun solve(p: Pose, view: FigureView, kneeSide: Int, elbowSide: Int, seatedFront: Boolean = false): Joints {
        val rad = p.trunk * PI.toFloat() / 180f
        val ux = sin(rad); val uy = -cos(rad)
        val perpX = cos(rad); val perpY = sin(rad)

        val front = view == FigureView.FRONT
        val k = if (front) cos(p.lean * PI.toFloat() / 180f) else 1f
        val torso = Body.TORSO * k
        val shoulderAt = Body.SHOULDER_AT * k
        val neck = Pt(p.pelvis.x + ux * torso, p.pelvis.y + uy * torso)
        val mid = Pt(p.pelvis.x + ux * torso * 0.5f, p.pelvis.y + uy * torso * 0.5f)
        val shoulderC = Pt(p.pelvis.x + ux * shoulderAt, p.pelvis.y + uy * shoulderAt - p.shoulderLift)
        val headRad = (p.trunk + p.head) * PI.toFloat() / 180f
        val headDist = Body.HEAD_R + 2.6f
        val head = Pt(neck.x + sin(headRad) * headDist, neck.y - cos(headRad) * headDist)

        val shoulderL = if (front) Pt(shoulderC.x - perpX * Body.FRONT_SHOULDER_HALF, shoulderC.y - perpY * Body.FRONT_SHOULDER_HALF) else shoulderC
        val shoulderR = if (front) Pt(shoulderC.x + perpX * Body.FRONT_SHOULDER_HALF, shoulderC.y + perpY * Body.FRONT_SHOULDER_HALF) else shoulderC
        // The hips only turn with the torso when the whole body is tilted (a side plank); in a side bend or windmill
        // the pelvis stays level, otherwise the standing legs would be dragged sideways.
        val hipRad = if (abs(p.trunk) > 45f) rad else 0f
        val hipPerpX = cos(hipRad); val hipPerpY = sin(hipRad)
        val hipL = if (front) Pt(p.pelvis.x - hipPerpX * Body.FRONT_HIP_HALF, p.pelvis.y - hipPerpY * Body.FRONT_HIP_HALF) else p.pelvis
        val hipR = if (front) Pt(p.pelvis.x + hipPerpX * Body.FRONT_HIP_HALF, p.pelvis.y + hipPerpY * Body.FRONT_HIP_HALF) else p.pelvis

        val sideL = if (front) -1 else 1
        val sideR = 1
        val (kneeL, ankleL) = when {
            front && p.kneeL != null -> p.kneeL to p.footL
            seatedFront && front -> Pt(p.footL.x, p.footL.y - Body.SHIN) to p.footL
            else -> ik(hipL, p.footL, Body.THIGH, Body.SHIN, kneeSide * sideL)
        }
        val (kneeR, ankleR) = when {
            front && p.kneeR != null -> p.kneeR to p.footR
            seatedFront && front -> Pt(p.footR.x, p.footR.y - Body.SHIN) to p.footR
            else -> ik(hipR, p.footR, Body.THIGH, Body.SHIN, kneeSide * sideR)
        }
        val (elbowL, wristL) =
            if (p.elbowL != null) p.elbowL to p.handL else ik(shoulderL, p.handL, Body.UPPER_ARM, Body.FOREARM, elbowSide * sideL)
        val (elbowR, wristR) =
            if (p.elbowR != null) p.elbowR to p.handR else ik(shoulderR, p.handR, Body.UPPER_ARM, Body.FOREARM, elbowSide * sideR)

        fun toe(ankle: Pt, explicit: Pt?): Pt =
            explicit ?: if (front) Pt(ankle.x + if (ankle === ankleL) -2.5f else 2.5f, ankle.y + 1.5f)
            else Pt(ankle.x + Body.FOOT, ankle.y + 1.2f)
        return Joints(
            head, neck, mid, p.pelvis, shoulderL, shoulderR, elbowL, elbowR, wristL, wristR,
            hipL, hipR, kneeL, kneeR, ankleL, ankleR, toe(ankleL, p.toeL), toe(ankleR, p.toeR),
        )
    }

    fun lerp(a: Pose, b: Pose, t: Float): Pose {
        fun l(x: Float, y: Float) = x + (y - x) * t
        fun lp(x: Pt, y: Pt) = Pt(l(x.x, y.x), l(x.y, y.y))
        fun lpn(x: Pt?, y: Pt?): Pt? = if (x != null && y != null) lp(x, y) else x ?: y
        return Pose(
            pelvis = lp(a.pelvis, b.pelvis), trunk = l(a.trunk, b.trunk), head = l(a.head, b.head),
            footL = lp(a.footL, b.footL), footR = lp(a.footR, b.footR),
            handL = lp(a.handL, b.handL), handR = lp(a.handR, b.handR),
            toeL = lpn(a.toeL, b.toeL), toeR = lpn(a.toeR, b.toeR),
            shoulderLift = l(a.shoulderLift, b.shoulderLift),
            kneeL = lpn(a.kneeL, b.kneeL), kneeR = lpn(a.kneeR, b.kneeR),
            lean = l(a.lean, b.lean),
            elbowL = lpn(a.elbowL, b.elbowL), elbowR = lpn(a.elbowR, b.elbowR),
        )
    }
}
