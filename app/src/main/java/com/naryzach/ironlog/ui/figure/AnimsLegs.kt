package com.naryzach.ironlog.ui.figure

/*
 * Legs and hips. Technique notes for the poses:
 *  - squat: bar high on the back, knees track over the toes, hips travel back, thighs reach parallel, heels stay down.
 *  - hinge (deadlift / RDL / good morning): the back stays flat, the hips move back, the bar stays against the legs.
 *  - front views use explicit knees (kneeL / kneeR) because a squatting thigh points at the viewer and is drawn short.
 */
internal object LegAnims {
    // standing front view: feet a little wider than the hips, knees on the line from hip to foot
    private val sL = p(41, 86)
    private val sR = p(59, 86)
    private val sKneeL = p(43.2, 68.9)
    private val sKneeR = p(56.8, 68.9)

    val all: List<FigureAnim> = listOf(
        // ------------------------------------------------------------------ squats
        FigureAnim(
            "squat", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(47, 51), 4f, p(47, 86), sh(p(47, 51), 4f, -1.5, -0.5)),
                pose(p(35.5, 66), 36f, p(47, 86), sh(p(35.5, 66), 36f, -1.5, -0.5)),
            ),
            props = listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, -1.5f, -1f)),
        ),
        FigureAnim(
            "squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                fpose(p(50, 51), sL, sR, p(34, 30), p(66, 30), kneeL = sKneeL, kneeR = sKneeR),
                fpose(p(50, 69), sL, sR, p(34, 52.6), p(66, 52.6), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 38f),
            ),
            props = listOf(Prop.BarFront()),
        ),
        FigureAnim(
            "front_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(47, 51), 2f, p(47, 86), sh(p(47, 51), 2f, 2, -3)),
                pose(p(38, 66), 24f, p(47, 86), sh(p(38, 66), 24f, 2, -3)),
            ),
            props = listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, 4f, -2.5f)),
        ),
        FigureAnim(
            "front_squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                // elbows drawn out to the sides stand in for "elbows forward and high", which points at the viewer
                fpose(p(50, 51), sL, sR, p(38, 33), p(62, 33), kneeL = sKneeL, kneeR = sKneeR, elbowL = p(31, 31), elbowR = p(69, 31)),
                fpose(p(50, 69), sL, sR, p(38, 52), p(62, 52), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 25f,
                    elbowL = p(31, 50.5), elbowR = p(69, 50.5)),
            ),
            props = listOf(Prop.BarFront(ext = 11f)),
        ),
        FigureAnim(
            "goblet_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(47, 51), 2f, p(47, 86), sh(p(47, 51), 2f, 7, 6)),
                pose(p(38, 66), 24f, p(47, 86), sh(p(38, 66), 24f, 7, 6)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "goblet_squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                fpose(p(50, 51), sL, sR, p(46.5, 37.5), p(53.5, 37.5), kneeL = sKneeL, kneeR = sKneeR),
                fpose(p(50, 69), sL, sR, p(46.5, 57.5), p(53.5, 57.5), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 25f),
            ),
            props = listOf(Prop.GobletBell()),
        ),
        FigureAnim(
            "bodyweight_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                // arms hang, then reach forward as a counterweight
                pose(p(47, 51), 3f, p(47, 86), sh(p(47, 51), 3f, 2, 22)),
                pose(p(37, 66), 36f, p(47, 86), sh(p(37, 66), 36f, 22, -2)),
            ),
        ),
        FigureAnim(
            "bodyweight_squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                fpose(p(50, 51), sL, sR, p(40, 54), p(60, 54), kneeL = sKneeL, kneeR = sKneeR),
                fpose(p(50, 69), sL, sR, p(44, 49), p(56, 49), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 35f),
            ),
        ),

        // ------------------------------------------------------------------ lunges and single-leg work
        FigureAnim(
            "lunge", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.55f,
            poses = listOf(
                pose(p(48, 50), 0f, p(60, 86), hang(p(48, 50)), footR = p(32, 83), toeR = p(38, 88.5)),
                pose(p(48, 66), 3f, p(60, 86), hang(p(48, 66), 3f), footR = p(23.5, 79.5), toeR = p(29, 88.5)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "side_lunge", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.55f,
            poses = listOf(
                fpose(p(50, 51), p(45, 86), p(55, 86), p(46, 40), p(54, 40), kneeL = p(45.3, 68.9), kneeR = p(54.7, 68.9)),
                fpose(p(36, 65), p(24, 86), p(68.5, 86), p(33, 50), p(39, 50), kneeL = p(25.5, 70.5), kneeR = p(54.9, 75.8), lean = 15f),
            ),
        ),
        FigureAnim(
            "lunge", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.55f,
            poses = listOf(
                fpose(p(50, 51), p(44, 86), p(56, 86), p(40.5, 54.2), p(59.5, 54.2), kneeL = p(44.6, 68.9), kneeR = p(55.4, 68.9),
                    elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // one leg stepped toward the camera (so its thigh is short and its foot sits lower), the back knee dropping behind it
                fpose(p(50, 69), p(43, 86), p(57, 85), p(40.5, 72), p(59.5, 72), kneeL = p(41, 67), kneeR = p(55.5, 80), lean = 8f,
                    elbowL = p(41, 60), elbowR = p(59, 60)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "barbell_lunge", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.THIGH), forwardShare = 0.55f,
            poses = listOf(
                pose(p(48, 50), 0f, p(60, 86), sh(p(48, 50), 0f, -1.5, -0.5), footR = p(32, 83), toeR = p(38, 88.5)),
                pose(p(48, 66), 3f, p(60, 86), sh(p(48, 66), 3f, -1.5, -0.5), footR = p(23.5, 79.5), toeR = p(29, 88.5)),
            ),
            props = listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, -1.5f, -1f)),
        ),
        FigureAnim(
            "barbell_lunge", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.55f,
            poses = listOf(
                fpose(p(50, 51), p(44, 86), p(56, 86), p(34, 30), p(66, 30), kneeL = p(44.6, 68.9), kneeR = p(55.4, 68.9)),
                fpose(p(50, 69), p(43, 86), p(57, 85), p(34, 48), p(66, 48), kneeL = p(41, 67), kneeR = p(55.5, 80), lean = 8f),
            ),
            props = listOf(Prop.BarFront(anchor = Prop.BarAnchor.SHOULDERS)),
        ),
        FigureAnim(
            "split_squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                fpose(p(50, 51), p(44, 86), p(56, 86), p(40.5, 54.2), p(59.5, 54.2), kneeL = p(44.6, 68.9), kneeR = p(55.4, 68.9),
                    elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                fpose(p(50, 69), p(43, 86), p(57, 85), p(40.5, 72), p(59.5, 72), kneeL = p(41, 67), kneeR = p(55.5, 80), lean = 8f,
                    elbowL = p(41, 60), elbowR = p(59, 60)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "split_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                // rear foot resting on a bench behind: the front shin stays vertical, the torso upright
                pose(p(46, 50), 0f, p(58, 86), hang(p(46, 50)), footR = p(24, 70), toeR = p(19, 71)),
                pose(p(46, 66), 4f, p(58, 86), hang(p(46, 66), 4f), footR = p(24, 70), toeR = p(19, 71)),
            ),
            props = listOf(Prop.Dumbbells(), line(p(8, 74), p(22, 74), 4.2), line(p(12, 75), p(12, 89), 2.2)),
        ),
        FigureAnim(
            "step_up", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                // foot on the box, the other leg hanging behind, then standing tall on the box
                pose(p(46, 54), 4f, p(54, 77), hang(p(46, 54), 4f), footR = p(40, 86)),
                pose(p(54, 42), 0f, p(54, 77), hang(p(54, 42)), footR = p(52, 62), toeR = p(58, 63)),
            ),
            props = listOf(Prop.Dumbbells(), Prop.Box(44f, 79.5f, 68f, 89.4f)),
        ),
        FigureAnim(
            "leg_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(36, 74), -55f, p(63, 51.5), p(43, 68)),
                pose(p(36, 74), -55f, p(52, 60.5), p(43, 68)),
            ),
            props = listOf(
                line(p(40, 79), p(13, 53), 4.5),
                line(p(40, 79), p(48, 84), 3.2),
                line(p(50, 86), p(84, 56), 2.2),
                Prop.SledPlate(angleDeg = -41.4f, length = 22f, width = 3.8f),
            ),
        ),
        FigureAnim(
            "seated_leg_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(39, 70), -10f, p(73, 76), p(44, 74)),
                pose(p(47, 70), -10f, p(73, 76), p(52, 74)),
            ),
            props = listOf(
                line(p(75, 58), p(75, 85), 4.8, Role.PROP),
                line(p(75, 85), p(82, 85), 3.2, Role.PROP_SOFT),
                line(p(12, 85), p(75, 85), 2.8, Role.PROP_SOFT),
                Prop.SeatedCarriage(),
            ),
        ),
        FigureAnim(
            "hack_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.6f,
            poses = listOf(
                pose(p(37, 55), -45f, p(48, 80), p(27, 43)),
                pose(p(27, 65), -45f, p(48, 80), p(17, 53)),
            ),
            props = listOf(
                line(p(40, 72), p(56, 88), 4.5, Role.PROP),
                line(p(15, 77), p(63, 29), 2.4, Role.PROP_SOFT),
                line(p(25, 87), p(73, 39), 2.4, Role.PROP_SOFT),
                Prop.HackSquatCarriage(),
            ),
        ),
        FigureAnim(
            "leg_extension", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                pose(p(36, 66), -6f, p(56.4, 83.3), p(45, 70)),
                pose(p(36, 66), -6f, p(67, 77.7), p(45, 70)),
                pose(p(36, 66), -6f, p(71.5, 66.6), p(45, 70)),
            ),
            props = listOf(
                line(p(26, 71), p(48, 71), 4.2),
                line(p(30, 71), p(24, 36), 4.2),
                Prop.PadAtAnkle(length = 8f, along = -2f),
            ),
        ),
        FigureAnim(
            "leg_curl", FigureView.SIDE, kneeSide = -1, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                pose(p(50, 70), -90f, p(85.5, 70), p(22, 78), toe = p(89.5, 72)),
                pose(p(50, 70), -90f, p(80.4, 57.6), p(22, 78), toe = p(83.5, 55.5)),
                pose(p(50, 70), -90f, p(68, 52.5), p(22, 78), toe = p(68, 48.5)),
            ),
            props = listOf(line(p(12, 77), p(90, 77), 4.2), line(p(18, 78), p(18, 89), 2.2), line(p(84, 78), p(84, 89), 2.2), Prop.PadAtAnkle(length = 8f, along = -2f)),
        ),

        // ------------------------------------------------------------------ hinges
        FigureAnim(
            "deadlift", FigureView.SIDE, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(30, 66), 62f, p(50, 86), p(50, 79.5)),
                pose(p(38, 57), 38f, p(50, 86), p(50.5, 66.5)),
                pose(p(50, 51), 0f, p(50, 86), p(51, 54)),
            ),
            props = listOf(Prop.PlateAtHands(6.2f)),
        ),
        FigureAnim(
            "deadlift", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 66), p(42, 86), p(58, 86), p(40.5, 77.3), p(59.5, 77.3), kneeL = p(39, 70), kneeR = p(61, 70), lean = 52f),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54.2), p(59.5, 54.2), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9)),
            ),
            props = listOf(Prop.BarFront(ext = 12f)),
        ),
        FigureAnim(
            "sumo_deadlift", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 66), p(36, 86), p(64, 86), p(45, 74), p(55, 74), kneeL = p(30, 69), kneeR = p(70, 69), lean = 40f),
                fpose(p(50, 52), p(36, 86), p(64, 86), p(45, 55), p(55, 55), kneeL = p(40.7, 69.3), kneeR = p(59.3, 69.3)),
            ),
            props = listOf(Prop.BarFront(ext = 15f)),
        ),
        FigureAnim(
            "rdl", FigureView.SIDE, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), p(51, 54)),
                pose(p(39, 54), 62f, p(50, 86), p(58, 69)),
            ),
            props = listOf(Prop.PlateAtHands(5.4f)),
        ),
        FigureAnim(
            "rdl", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54.2), p(59.5, 54.2), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9)),
                // hips travel back (hidden), the torso tips toward the camera, the bar slides down the legs to the shins
                fpose(p(50, 54), p(42, 86), p(58, 86), p(40.5, 68.4), p(59.5, 68.4), kneeL = p(44.3, 71), kneeR = p(55.7, 71), lean = 62f),
            ),
            props = listOf(Prop.BarFront(ext = 12f)),
        ),
        FigureAnim(
            "db_rdl", FigureView.SIDE, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), p(51, 54)),
                pose(p(39, 54), 62f, p(50, 86), p(58, 69)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "db_rdl", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54.2), p(59.5, 54.2), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9)),
                fpose(p(50, 54), p(42, 86), p(58, 86), p(40.5, 68.4), p(59.5, 68.4), kneeL = p(44.3, 71), kneeR = p(55.7, 71), lean = 62f),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "good_morning", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(34, 30), p(66, 30), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9)),
                fpose(p(50, 54), p(42, 86), p(58, 86), p(34, 44.4), p(66, 44.4), kneeL = p(44.3, 71), kneeR = p(55.7, 71), lean = 62f),
            ),
            props = listOf(Prop.BarFront()),
        ),
        FigureAnim(
            "good_morning", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 2f, p(50, 86), sh(p(50, 51), 2f, -1, -3)),
                pose(p(39, 55), 62f, p(50, 86), sh(p(39, 55), 62f, -1, -3)),
            ),
            props = listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, -1f, -3.5f)),
        ),
        FigureAnim(
            "kb_swing", FigureView.SIDE, accent = setOf(Part.THIGH, Part.TORSO_LOWER),
            poses = listOf(
                pose(p(38, 56), 55f, p(50, 86), p(43, 70)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 24, 0)),
            ),
            props = listOf(Prop.Kettlebell),
        ),

        // ------------------------------------------------------------------ glutes and hips
        FigureAnim(
            "hip_thrust", FigureView.SIDE, accent = setOf(Part.THIGH), forwardShare = 0.42f,
            poses = listOf(
                pose(p(44, 80), -62f, p(62, 86), p(48, 78)),
                pose(p(46, 63), -103f, p(62, 86), p(48, 60)),
            ),
            props = listOf(
                line(p(10, 73), p(30, 73), 4.5), line(p(16, 74), p(16, 89), 2.2),
                Prop.PlateAt(Prop.Anchor.PELVIS, 1f, -4f, 4.6f),
            ),
        ),
        FigureAnim(
            "glute_bridge", FigureView.SIDE, accent = setOf(Part.THIGH), forwardShare = 0.42f,
            poses = listOf(
                // lying on the floor, knees up, feet flat; then drive the hips up until knee-hip-shoulder is a line
                pose(p(44, 83), -90f, p(64, 86), p(47, 86)),
                pose(p(45, 70), -120f, p(64, 86), p(50.4, 85.5), head = 30f),
            ),
        ),
        FigureAnim(
            "glute_kickback", FigureView.SIDE, kneeSide = -1, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                // on hands and knees, the working leg folded under the hip, then extended back and up
                pose(p(48, 63.4), -85f, p(66, 85), p(27, 85.5), footR = p(66, 85), toe = p(69, 86.4), toeR = p(69, 86.4)),
                pose(p(48, 63.4), -85f, p(81, 51), p(27, 85.5), footR = p(66, 85), toe = p(84, 49.5), toeR = p(69, 86.4)),
            ),
        ),
        FigureAnim(
            "hip_abduction", FigureView.FRONT, seatedFront = true, accent = setOf(Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                fpose(p(50, 64), p(43, 86), p(57, 86), p(38, 64), p(62, 64)),
                fpose(p(50, 64), p(30, 86), p(70, 86), p(38, 64), p(62, 64)),
            ),
            props = listOf(line(p(36, 70), p(64, 70), 3.6), Prop.KneePads(outside = true)),
        ),
        FigureAnim(
            "hip_adduction", FigureView.FRONT, seatedFront = true, accent = setOf(Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                fpose(p(50, 64), p(30, 86), p(70, 86), p(38, 64), p(62, 64)),
                fpose(p(50, 64), p(43, 86), p(57, 86), p(38, 64), p(62, 64)),
            ),
            props = listOf(line(p(36, 70), p(64, 70), 3.6), Prop.KneePads(outside = false)),
        ),

        // ------------------------------------------------------------------ calves
        FigureAnim(
            "smith_squat", FigureView.SIDE, accent = setOf(Part.THIGH), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 0, -1)),
                pose(p(32, 68), 58f, p(50, 86), sh(p(32, 68), 58f, 0, -1)),
            ),
            props = listOf(
                line(p(50, 16), p(50, 89), 2.6, Role.PROP_SOFT),
                line(p(44, 16), p(56, 16), 3.0, Role.PROP_SOFT),
                line(p(42, 89), p(58, 89), 3.0, Role.PROP_SOFT),
                Prop.PlateAt(Prop.Anchor.SHOULDER, 0f, -1f, 5.2f),
            ),
        ),
        FigureAnim(
            "seated_leg_curl", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.42f,
            poses = listOf(
                pose(p(36, 66), -5f, p(71.5, 68), p(45, 70)),
                pose(p(36, 66), -5f, p(54, 83.5), p(45, 70)),
            ),
            props = listOf(
                line(p(26, 71), p(48, 71), 4.2),
                line(p(30, 71), p(24, 36), 4.2),
                line(p(40, 71), p(40, 89), 2.2),
                line(p(44, 63), p(52, 63), 3.8, Role.PROP),
                Prop.PadAtAnkle(length = 8f, along = -2f),
            ),
        ),
        FigureAnim(
            "seated_calf_raise", FigureView.SIDE, accent = setOf(Part.SHIN), forwardShare = 0.5f,
            poses = listOf(
                pose(p(36, 66), -5f, p(58, 86), p(54, 62), toe = p(64, 86.5)),
                pose(p(36, 66), -5f, p(58, 80), p(54, 58), toe = p(64, 86.5)),
            ),
            props = listOf(
                line(p(26, 71), p(44, 71), 4.2),
                line(p(32, 71), p(32, 89), 2.2),
                line(p(58, 88.5), p(70, 88.5), 4.5, Role.PROP),
                line(p(64, 88.5), p(64, 89), 2.5, Role.PROP_SOFT),
                line(p(52, 60), p(64, 60), 4.5, Role.PROP),
                line(p(42, 66), p(64, 60), 2.4, Role.PROP_SOFT),
                Prop.Circle(p(64, 55), 4.2f, Role.PROP),
            ),
        ),
        FigureAnim(
            "calf_raise", FigureView.SIDE, accent = setOf(Part.SHIN),
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51)), toe = p(56.5, 87.6)),
                pose(p(50, 46), 0f, p(50, 81.5), hang(p(50, 46)), toe = p(56.5, 87.6)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "calf_raise", FigureView.FRONT, accent = setOf(Part.SHIN),
            poses = listOf(
                fpose(p(50, 51), p(43, 86), p(57, 86), p(40.5, 54), p(59.5, 54), toeL = p(41, 87.8), toeR = p(59, 87.8)),
                fpose(p(50, 46.5), p(43, 81.5), p(57, 81.5), p(40.5, 49.5), p(59.5, 49.5), toeL = p(41, 87.8), toeR = p(59, 87.8)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "barbell_calf_raise", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.SHIN),
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, -1.5, -0.5), toe = p(56.5, 87.6)),
                pose(p(50, 46), 0f, p(50, 81.5), sh(p(50, 46), 0f, -1.5, -0.5), toe = p(56.5, 87.6)),
            ),
            props = listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, -1.5f, -1f)),
        ),
        FigureAnim(
            "barbell_calf_raise", FigureView.FRONT, accent = setOf(Part.SHIN),
            poses = listOf(
                fpose(p(50, 51), p(43, 86), p(57, 86), p(34, 30), p(66, 30), toeL = p(41, 87.8), toeR = p(59, 87.8)),
                fpose(p(50, 46.5), p(43, 81.5), p(57, 81.5), p(34, 25.5), p(66, 25.5), toeL = p(41, 87.8), toeR = p(59, 87.8)),
            ),
            props = listOf(Prop.BarFront(anchor = Prop.BarAnchor.SHOULDERS)),
        ),
        FigureAnim(
            "calf_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.SHIN), forwardShare = 0.5f,
            poses = listOf(
                // dorsiflexion: ankles flexed back, sled plate moves back with toes
                pose(p(36, 74), -55f, p(60, 54), p(43, 68), toe = p(63, 50.5)),
                // plantarflexion: calves contract, pressing the sled plate forward with the balls of the feet
                pose(p(36, 74), -55f, p(62.6, 51.7), p(43, 68), toe = p(68, 47)),
            ),
            props = listOf(
                line(p(40, 79), p(13, 53), 4.5),
                line(p(40, 79), p(48, 84), 3.2),
                line(p(50, 86), p(84, 56), 2.2),
                Prop.SledPlate(angleDeg = -41.4f, length = 22f, width = 3.8f),
            ),
        ),
    )
}
