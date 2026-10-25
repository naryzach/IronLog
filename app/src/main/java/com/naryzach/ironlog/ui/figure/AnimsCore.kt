package com.naryzach.ironlog.ui.figure

/*
 * Arms and core. Technique notes: curls keep the elbows pinned to the sides; leg raises swing the straight legs on an
 * arc around the hip (three poses, so the knees never buckle mid-lift); planks hold a straight line from head to heels.
 */
internal object CoreAnims {
    // a straight leg swung from the hip: foot position for an angle (degrees) from hanging straight down, hip at (50, 50)
    private fun arcFoot(deg: Double): Pt {
        val r = Math.toRadians(deg)
        return p(50 + 35.2 * Math.sin(r), 50 + 35.2 * Math.cos(r))
    }

    private val barHang = listOf(line(p(30, 3), p(70, 3), 2.6, Role.PROP))

    val all: List<FigureAnim> = listOf(
        // ------------------------------------------------------------------ arms
        FigureAnim(
            "biceps_curl", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), p(52.6, 53.8)),
                pose(p(50, 51), 0f, p(50, 86), p(62.1, 45.1)),
                pose(p(50, 51), 0f, p(50, 86), p(58.2, 32.8)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "biceps_curl", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                // elbows stay put at the sides while the forearms fold up to the shoulders
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(42.5, 33.5), p(57.5, 33.5), elbowL = p(40, 41.5), elbowR = p(60, 41.5)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "barbell_curl", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), p(52.6, 53.8)),
                pose(p(50, 51), 0f, p(50, 86), p(62.1, 45.1)),
                pose(p(50, 51), 0f, p(50, 86), p(58.2, 32.8)),
            ),
            props = listOf(Prop.PlateAtHands(4.6f)),
        ),
        FigureAnim(
            "barbell_curl", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(43, 54), p(57, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(44, 33.5), p(56, 33.5), elbowL = p(40, 41.5), elbowR = p(60, 41.5)),
            ),
            props = listOf(Prop.BarFront(ext = 11f)),
        ),
        FigureAnim(
            "preacher_curl", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                // upper arms resting on the angled pad; the weight comes up to the face and goes back to nearly straight arms
                pose(p(36, 71), 18f, p(56, 86), p(62.6, 64.7)),
                pose(p(36, 71), 18f, p(56, 86), p(58.4, 52.8)),
                pose(p(36, 71), 18f, p(56, 86), p(46.8, 47.4)),
            ),
            props = listOf(
                line(p(40, 54.3), p(60, 68.4), 4.5), line(p(56, 66), p(60, 89), 2.4),
                line(p(24, 76), p(46, 76), 4.2), line(p(30, 77), p(30, 89), 2.2), Prop.PlateAtHands(4.4f),
            ),
        ),
        FigureAnim(
            "wrist_curl", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.FOREARM),
            poses = listOf(
                pose(p(42, 71), 25f, p(60, 86), sh(p(42, 71), 25f, 13, 15)),
                pose(p(42, 71), 25f, p(60, 86), sh(p(42, 71), 25f, 13, 9)),
            ),
            props = listOf(line(p(30, 76), p(48, 76), 4.2), line(p(34, 77), p(34, 89), 2.4), Prop.Dumbbells()),
        ),

        // ------------------------------------------------------------------ abs, lying
        FigureAnim(
            "machine_crunch", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(42, 68), -5f, p(58, 86), p(48, 42)),
                pose(p(42, 68), 35f, p(58, 86), p(54, 54)),
            ),
            props = listOf(
                line(p(32, 72), p(52, 72), 4.2),
                line(p(36, 72), p(34, 42), 4.5),
                line(p(40, 72), p(40, 89), 2.2),
                line(p(26, 30), p(26, 89), 3.0, Role.PROP_SOFT),
                line(p(26, 36), p(46, 40), 2.4, Role.PROP),
            ),
        ),
        FigureAnim(
            "crunch", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(46, 80), -90f, p(62, 86), p(22, 76)),
                pose(p(46, 80), -62f, p(62, 86), sh(p(46, 80), -62f, -4, -6)),
            ),
        ),
        FigureAnim(
            "sit_up", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                // feet anchored, hands by the head, the whole torso comes up to upright
                pose(p(46, 83.5), -90f, p(62, 86), p(29, 78)),
                pose(p(46, 83.5), -12f, p(62, 86), p(40, 62)),
            ),
        ),
        FigureAnim(
            "bicycle_crunch", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                pose(p(46, 83), -68f, p(58, 70), p(21, 70), footR = p(81, 79)),
                pose(p(46, 83), -68f, p(81, 79), p(21, 70), footR = p(58, 70)),
            ),
        ),
        FigureAnim(
            "lying_leg_raise", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                // straight legs from the floor, swung on an arc up to vertical, lower back pressed down
                pose(p(46, 83.5), -90f, p(81, 86), p(50, 86)),
                pose(p(46, 83.5), -90f, p(71, 58.6), p(50, 86)),
                pose(p(46, 83.5), -90f, p(47, 48.3), p(50, 86)),
            ),
        ),
        FigureAnim(
            "flutter_kicks", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                pose(p(46, 83.5), -90f, p(80, 74), p(50, 86), footR = p(80, 82)),
                pose(p(46, 83.5), -90f, p(80, 82), p(50, 86), footR = p(80, 74)),
            ),
        ),
        FigureAnim(
            "v_up", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                // flat with the arms overhead, then fold into a V and reach for the toes
                pose(p(46, 83.5), -90f, p(81, 86), p(4, 82)),
                pose(p(46, 83.5), -45f, p(71, 58.6), p(54.6, 62.5)),
            ),
        ),
        FigureAnim(
            "dead_bug", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // arms up, knees over the hips; then one arm goes overhead while the opposite leg reaches out
                pose(p(46, 83.5), -90f, p(63.5, 65.5), p(24.5, 59.5)),
                pose(p(46, 83.5), -90f, p(63.5, 65.5), p(24.5, 59.5), footR = p(80, 82), handR = p(4, 80)),
            ),
        ),

        // ------------------------------------------------------------------ abs, upright and hanging
        FigureAnim(
            "leg_raise", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(50, 50), 0f, arcFoot(0.0), p(50, 4.5)),
                pose(p(50, 50), -4f, arcFoot(45.0), p(50, 4.5)),
                pose(p(50, 50), -9f, arcFoot(88.0), p(50, 4.5)),
            ),
            props = barHang,
        ),
        FigureAnim(
            "knee_raise", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(50, 50), 0f, p(49, 83), p(50, 4.5)),
                pose(p(50, 50), -5f, p(60, 72), p(50, 4.5)),
                pose(p(50, 50), -12f, p(68, 67.5), p(50, 4.5)),
            ),
            props = barHang,
        ),
        FigureAnim(
            "ab_rollout", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // kneeling, the wheel under the shoulders; roll out until the body is nearly flat, hips staying over the knees
                pose(p(38, 68), 66f, p(20, 87), p(60, 83.5)),
                pose(p(38, 70), 84f, p(20, 87), p(84, 83.5)),
            ),
            props = listOf(Prop.PlateAtHands(3.8f)),
        ),
        FigureAnim(
            "plank", FigureView.SIDE, kneeSide = -1, elbowSide = -1, accent = setOf(Part.TORSO_LOWER),
            poses = listOf(
                pose(p(51.2, 77.2), -76.2f, p(86, 84.5), p(43, 85.5), toe = p(88.5, 88.8)),
                pose(p(51.2, 76.4), -76.2f, p(86, 84.5), p(43, 85.5), toe = p(88.5, 88.8)),
            ),
        ),
        FigureAnim(
            "side_plank", FigureView.FRONT, accent = setOf(Part.TORSO_LOWER),
            poses = listOf(
                // on one forearm, feet stacked; the body is one straight line and the free hand rests on the hip
                fpose(p(52.7, 78.7), p(18, 86), p(18, 86), p(80, 86.5), p(56, 74), trunk = 78f, elbowL = p(74, 86)),
                fpose(p(52.7, 77.7), p(18, 86), p(18, 86), p(80, 86.5), p(56, 73), trunk = 78f, elbowL = p(74, 86)),
            ),
        ),
        FigureAnim(
            "mountain_climber", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                pose(p(50.5, 69.5), -65f, p(60, 84), p(31, 85.5), footR = p(84, 84.5), toe = p(63, 88.4), toeR = p(87, 88.6)),
                pose(p(50.5, 69.5), -65f, p(84, 84.5), p(31, 85.5), footR = p(60, 84), toe = p(87, 88.6), toeR = p(63, 88.4)),
            ),
        ),
        FigureAnim(
            "superman", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.45f,
            poses = listOf(
                // face down, arms reaching forward; lift arms, chest and legs together, then lower
                pose(p(50, 83.5), -90f, p(84, 86), p(6, 85)),
                pose(p(50, 83.5), -78f, p(84, 74), p(5.5, 74)),
            ),
        ),
        FigureAnim(
            "bird_dog", FigureView.SIDE, kneeSide = -1, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // on hands and knees; reach one arm forward and the opposite leg back, hold a flat back
                pose(p(58, 63.4), -85f, p(76, 85), p(37, 85.5), toe = p(79, 86.4)),
                pose(p(58, 63.4), -85f, p(76, 85), p(12.4, 59.5), footR = p(92.5, 62), handR = p(37, 85.5), toe = p(79, 86.4), toeR = p(95, 61)),
            ),
        ),

        // ------------------------------------------------------------------ rotation and anti-rotation
        FigureAnim(
            "russian_twist", FigureView.FRONT, seatedFront = true, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                fpose(p(50, 68), p(45, 80), p(55, 80), p(37, 53), p(43, 53), trunk = -8f),
                fpose(p(50, 68), p(45, 80), p(55, 80), p(57, 53), p(63, 53), trunk = 8f),
            ),
            props = listOf(Prop.Ball(4.4f)),
        ),
        FigureAnim(
            "woodchop", FigureView.FRONT, accent = setOf(Part.TORSO_LOWER, Part.UPPER_ARM), forwardShare = 0.5f,
            poses = listOf(
                // cable from high on one side, chopped diagonally across the body to the opposite hip
                fpose(p(50, 51), p(40, 86), p(60, 86), p(40, 14), p(42, 14), kneeL = p(43.2, 69), kneeR = p(56.8, 69)),
                fpose(p(52, 55), p(40, 86), p(60, 86), p(55.5, 56), p(55.5, 56), trunk = 8f, kneeL = p(40, 71), kneeR = p(60, 71)),
            ),
            props = listOf(Prop.Cable(p(14, 3))),
        ),
        FigureAnim(
            "pallof_press", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // hands at the chest, press straight out and hold: the cable tries to twist you, you resist
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 8, 10)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 24, 0)),
            ),
        ),
    )
}
