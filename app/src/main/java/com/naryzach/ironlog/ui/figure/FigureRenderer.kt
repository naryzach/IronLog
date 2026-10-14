package com.naryzach.ironlog.ui.figure

/**
 * One looping movement as a list of key poses. The loop holds the first pose, moves through the poses to the last,
 * holds, and comes back. [view] says whether it is drawn from the side or from the front.
 */
data class FigureAnim(
    val key: String,
    val view: FigureView,
    val poses: List<Pose>,
    val kneeSide: Int = 1,
    val elbowSide: Int = -1,
    val props: List<Prop> = emptyList(),
    val accent: Set<Part> = emptySet(),
    val ground: Boolean = true,
    /** Seconds the whole loop takes; slow holds (stretches) use a longer loop. */
    val loopSeconds: Float = 3.6f,
    /**
     * Share of the moving time spent going from the first pose to the last. Lowering a weight should take longer than
     * lifting it, so a movement whose first pose is the top uses a value above 0.5.
     */
    val forwardShare: Float = 0.5f,
    /** Front view of a figure sitting on a machine: see [Skeleton.solve]. */
    val seatedFront: Boolean = false,
)

object FigureRenderer {
    private fun ease(x: Float) = x * x * (3f - 2f * x)

    private const val HOLD = 0.12f

    /** Walks a chain of key poses with one smooth ease over the whole move, so a multi-pose path has no stop at each key. */
    private fun along(poses: List<Pose>, u: Float): Pose {
        val s = ease(u.coerceIn(0f, 1f)) * (poses.size - 1)
        val k = s.toInt().coerceAtMost(poses.size - 2)
        return Skeleton.lerp(poses[k], poses[k + 1], s - k)
    }

    /**
     * Position in the movement for loop time [t] in 0..1: hold the first pose, move through the poses to the last,
     * hold, and come back. Going out takes [FigureAnim.forwardShare] of the moving time.
     */
    fun poseAt(anim: FigureAnim, t: Float): Pose {
        val poses = anim.poses
        val n = poses.size
        if (n == 1) return poses[0]
        val moving = 1f - 2 * HOLD
        val forward = moving * anim.forwardShare
        val back = moving - forward
        var x = ((t % 1f) + 1f) % 1f
        if (x < HOLD) return poses[0]
        x -= HOLD
        if (x < forward) return along(poses, x / forward)
        x -= forward
        if (x < HOLD) return poses[n - 1]
        x -= HOLD
        return along(poses.asReversed(), (x / back).coerceAtMost(1f))
    }

    /** Loop times at which each key pose is reached on the way out (used by the preview tools). */
    fun keyTimes(anim: FigureAnim): List<Float> {
        val n = anim.poses.size
        if (n == 1) return listOf(0f)
        val forward = (1f - 2 * HOLD) * anim.forwardShare
        return (0 until n).map { k -> if (k == 0) 0f else HOLD + forward * k / (n - 1) }
    }

    fun frame(anim: FigureAnim, t: Float): List<Prim> {
        val pose = poseAt(anim, t)
        val j = Skeleton.solve(pose, anim.view, anim.kneeSide, anim.elbowSide, anim.seatedFront)
        val front = anim.view == FigureView.FRONT
        val out = ArrayList<Prim>()

        if (anim.ground) out.add(Prim.Seg(Pt(4f, 89.6f), Pt(96f, 89.6f), 1.4f, Role.GROUND))
        val scenery = anim.props.filter { it is Prop.Line || it is Prop.Circle || it is Prop.Box }
        val dynamic = anim.props - scenery.toSet()
        scenery.forEach { it.draw(j, out) }

        fun role(part: Part, far: Boolean): Role {
            val accent = part in anim.accent
            return when {
                accent && far -> Role.ACCENT_FAR
                accent -> Role.ACCENT
                far -> Role.BODY_FAR
                else -> Role.BODY
            }
        }
        val torsoW = if (front) 13f else 10.5f
        fun leg(hip: Pt, knee: Pt, ankle: Pt, toe: Pt, far: Boolean) {
            out.add(Prim.Seg(hip, knee, 7.6f, role(Part.THIGH, far)))
            out.add(Prim.Seg(knee, ankle, 6.2f, role(Part.SHIN, far)))
            out.add(Prim.Seg(ankle, toe, 3.8f, if (far) Role.BODY_FAR else Role.BODY))
        }
        fun arm(sh: Pt, elbow: Pt, wrist: Pt, far: Boolean) {
            out.add(Prim.Seg(sh, elbow, 5.4f, role(Part.UPPER_ARM, far)))
            out.add(Prim.Seg(elbow, wrist, 4.8f, role(Part.FOREARM, far)))
            out.add(Prim.Dot(wrist, 2.5f, if (far) Role.BODY_FAR else Role.BODY))
        }

        if (!front) { leg(j.hipR, j.kneeR, j.ankleR, j.toeR, true); arm(j.shoulderR, j.elbowR, j.wristR, true) }
        else { leg(j.hipR, j.kneeR, j.ankleR, j.toeR, false); arm(j.shoulderR, j.elbowR, j.wristR, false) }

        out.add(Prim.Seg(j.pelvis, j.mid, torsoW + 1f, role(Part.TORSO_LOWER, false)))
        out.add(Prim.Seg(j.mid, j.neck, torsoW, role(Part.TORSO_UPPER, false)))
        out.add(Prim.Seg(j.neck, j.head, 3.6f, Role.BODY))
        out.add(Prim.Dot(j.head, Body.HEAD_R, Role.BODY))
        if (front) {
            out.add(Prim.Dot(Pt(j.head.x - 1.9f, j.head.y - 0.4f), 0.8f, Role.PROP_SOFT))
            out.add(Prim.Dot(Pt(j.head.x + 1.9f, j.head.y - 0.4f), 0.8f, Role.PROP_SOFT))
        }

        leg(j.hipL, j.kneeL, j.ankleL, j.toeL, false)
        arm(j.shoulderL, j.elbowL, j.wristL, false)

        dynamic.forEach { it.draw(j, out) }
        return out
    }
}
