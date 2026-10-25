package com.naryzach.ironlog.ui.figure

/*
 * Olympic lifts, kettlebell lifts, jumps, carries and conditioning. These are explosive: the first pose is the start and
 * going out is the fast part (forwardShare below 0.5), the way back is the controlled lowering.
 */
internal object PowerAnims {
    private val box = Prop.Box(60f, 68f, 84f, 89.4f)

    val all: List<FigureAnim> = listOf(
        // ------------------------------------------------------------------ Olympic lifts
        FigureAnim(
            "clean", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                // bar on the floor, shoulders over it -> triple extension and shrug, elbows high -> caught on the shoulders in a quarter squat
                pose(p(30, 66), 62f, p(50, 86), p(50, 79.5)),
                pose(p(50, 49), 0f, p(50, 84), p(54, 38), toe = p(56.5, 87.6), lift = 3f),
                pose(p(44, 62), 3f, p(50, 86), sh(p(44, 62), 3f, 4, 2)),
            ),
            props = listOf(Prop.PlateAtHands(6.2f)),
        ),
        FigureAnim(
            "clean", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                // bar at the shins -> explosive extension, shrug, elbows high and wide -> caught on the shoulders in a quarter squat
                fpose(p(50, 66), p(42, 86), p(58, 86), p(40.5, 77.3), p(59.5, 77.3), kneeL = p(39, 70), kneeR = p(61, 70), lean = 52f,
                    elbowL = p(41, 65.3), elbowR = p(59, 65.3), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
                fpose(p(50, 51), p(42, 84.5), p(58, 84.5), p(44, 37), p(56, 37), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(34, 32), elbowR = p(66, 32), toeL = p(40, 88.3), toeR = p(60, 88.3)),
                fpose(p(50, 62), p(42, 86), p(58, 86), p(38, 47), p(62, 47), kneeL = p(37, 66), kneeR = p(63, 66), lean = 12f,
                    elbowL = p(31, 44), elbowR = p(69, 44), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
            ),
            props = listOf(Prop.BarFront(ext = 12f)),
        ),
        FigureAnim(
            "clean_and_jerk", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.5f,
            loopSeconds = 4.8f,
            poses = listOf(
                // 1. floor setup
                pose(p(30, 66), 62f, p(50, 86), p(50, 79.5)),
                // 2. clean catch in front rack
                pose(p(44, 62), 3f, p(50, 86), sh(p(44, 62), 3f, 4, 2)),
                // 3. stand tall racked
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 3, 2)),
                // 4. vertical knee dip for jerk
                pose(p(50, 56), 0f, p(50, 86), sh(p(50, 56), 0f, 3, 2)),
                // 5. split jerk: bar locked out overhead, front and back foot split
                pose(p(48, 56), 0f, p(60, 86), sh(p(48, 56), 0f, 1, -24), footR = p(34, 83), toeR = p(39, 88.5)),
                // 6. recovery: feet together with bar held overhead
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
            ),
            props = listOf(Prop.PlateAtHands(6.2f)),
        ),
        FigureAnim(
            "clean_and_jerk", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.5f,
            loopSeconds = 4.8f,
            poses = listOf(
                // 1. bar at the shins
                fpose(p(50, 66), p(42, 86), p(58, 86), p(40.5, 77.3), p(59.5, 77.3), kneeL = p(39, 70), kneeR = p(61, 70), lean = 52f,
                    elbowL = p(41, 65.3), elbowR = p(59, 65.3), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
                // 2. caught in front rack
                fpose(p(50, 62), p(42, 86), p(58, 86), p(36, 42), p(64, 42), kneeL = p(37, 66), kneeR = p(63, 66), lean = 12f,
                    elbowL = p(31, 38), elbowR = p(69, 38), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
                // 3. stand tall racked
                fpose(p(50, 51), p(42, 86), p(58, 86), p(36, 32), p(64, 32), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(31, 31), elbowR = p(69, 31)),
                // 4. dip
                fpose(p(50, 57), p(42, 86), p(58, 86), p(36, 38), p(64, 38), kneeL = p(39, 70), kneeR = p(61, 70),
                    elbowL = p(31, 37), elbowR = p(69, 37)),
                // 5. split jerk lockout overhead
                fpose(p(50, 56), p(42, 86), p(58, 84), p(36, 6), p(64, 6), kneeL = p(41, 67), kneeR = p(56.5, 78),
                    elbowL = p(38.6, 17.3), elbowR = p(61.4, 17.3)),
                // 6. recovery overhead
                fpose(p(50, 51), p(42, 86), p(58, 86), p(36, 6), p(64, 6), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(38.6, 17.3), elbowR = p(61.4, 17.3)),
            ),
            props = listOf(Prop.BarFront(ext = 14f)),
        ),
        FigureAnim(
            "snatch", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                // wide grip from the floor -> extension -> catch overhead in a deep squat -> stand
                fpose(p(50, 66), p(42, 86), p(58, 86), p(28, 74), p(72, 74), kneeL = p(39, 70), kneeR = p(61, 70), lean = 52f,
                    elbowL = p(34.8, 63.4), elbowR = p(65.2, 63.4), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
                fpose(p(50, 51), p(42, 84.5), p(58, 84.5), p(30, 50), p(70, 50), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(35.4, 40.4), elbowR = p(64.6, 40.4), toeL = p(40, 88.3), toeR = p(60, 88.3)),
                fpose(p(50, 67), p(38, 86), p(62, 86), p(30, 24), p(70, 24), kneeL = p(34, 68), kneeR = p(66, 68), lean = 20f,
                    elbowL = p(36, 35), elbowR = p(64, 35), toeL = p(35.5, 87.5), toeR = p(64.5, 87.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(31, 6), p(69, 6), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(36.4, 18.1), elbowR = p(63.6, 18.1), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
            ),
            props = listOf(Prop.BarFront(ext = 10f)),
        ),
        FigureAnim(
            "high_pull", FigureView.FRONT, accent = setOf(Part.THIGH, Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                fpose(p(50, 66), p(42, 86), p(58, 86), p(40.5, 77.3), p(59.5, 77.3), kneeL = p(39, 70), kneeR = p(61, 70), lean = 52f,
                    elbowL = p(41, 65.3), elbowR = p(59, 65.3), toeL = p(39.5, 87.5), toeR = p(60.5, 87.5)),
                fpose(p(50, 51), p(42, 84.5), p(58, 84.5), p(44, 37), p(56, 37), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(34, 32), elbowR = p(66, 32), toeL = p(40, 88.3), toeR = p(60, 88.3)),
            ),
            props = listOf(Prop.BarFront(ext = 12f)),
        ),
        FigureAnim(
            "push_press", FigureView.FRONT, accent = setOf(Part.UPPER_ARM, Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(33, 31), p(67, 31), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(35, 41), elbowR = p(65, 41)),
                fpose(p(50, 57), p(42, 86), p(58, 86), p(33, 37), p(67, 37), kneeL = p(39, 70), kneeR = p(61, 70),
                    elbowL = p(35, 47), elbowR = p(65, 47)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(36, 6), p(64, 6), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(38.6, 17.3), elbowR = p(61.4, 17.3)),
            ),
            props = listOf(Prop.BarFront()),
        ),
        FigureAnim(
            "snatch", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                // wide grip from the floor -> extension -> pull under and catch overhead in a deep squat -> stand
                pose(p(28, 66), 62f, p(50, 86), p(51, 79.5)),
                pose(p(50, 49), 0f, p(50, 84), p(53, 40), toe = p(56.5, 87.6), lift = 3f),
                pose(p(38, 66), 12f, p(50, 86), sh(p(38, 66), 12f, -3, -24)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, -1, -24)),
            ),
            props = listOf(Prop.PlateAtHands(6f)),
        ),
        FigureAnim(
            "high_pull", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(30, 66), 62f, p(50, 86), p(50, 79.5)),
                pose(p(50, 49), 0f, p(50, 84), p(54, 36), toe = p(56.5, 87.6), lift = 3f),
            ),
            props = listOf(Prop.PlateAtHands(6f)),
        ),
        FigureAnim(
            "thruster", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                // bottom of a front squat -> drive up and keep going -> press overhead
                pose(p(38, 66), 24f, p(48, 86), sh(p(38, 66), 24f, 2, -3)),
                pose(p(47, 51), 2f, p(48, 86), sh(p(47, 51), 2f, 2, -3)),
                pose(p(48, 51), 0f, p(48, 86), sh(p(48, 51), 0f, 1, -24)),
            ),
            props = listOf(Prop.PlateAtHands(5.4f)),
        ),

        // ------------------------------------------------------------------ kettlebell
        FigureAnim(
            "kb_clean", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                pose(p(38, 56), 55f, p(50, 86), p(43, 70)),
                pose(p(48, 51), 0f, p(50, 86), sh(p(48, 51), 0f, 6, 4)),
            ),
            props = listOf(Prop.Kettlebell),
        ),
        FigureAnim(
            "kb_snatch", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH, Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(38, 56), 55f, p(50, 86), p(43, 70)),
                pose(p(48, 51), 0f, p(50, 86), sh(p(48, 51), 0f, 10, -12)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, -1, -24)),
            ),
            props = listOf(Prop.Kettlebell),
        ),
        FigureAnim(
            "kb_swing", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // hinged toward the camera with the bell between the legs, then the hips snap through and the bell floats to chest height
                fpose(p(50, 56), p(42, 86), p(58, 86), p(47.5, 66), p(52.5, 66), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 55f,
                    elbowL = p(44.5, 55.5), elbowR = p(55.5, 55.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(46.5, 38), p(53.5, 38), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(43.5, 35), elbowR = p(56.5, 35)),
            ),
            props = listOf(Prop.KettlebellHeld()),
        ),
        FigureAnim(
            "kb_clean", FigureView.FRONT, accent = setOf(Part.THIGH, Part.TORSO_LOWER), forwardShare = 0.4f,
            poses = listOf(
                fpose(p(50, 56), p(42, 86), p(58, 86), p(47.5, 66), p(52.5, 66), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 55f,
                    elbowL = p(44.5, 55.5), elbowR = p(55.5, 55.5)),
                // racked against the chest, elbows tucked in
                fpose(p(50, 51), p(42, 86), p(58, 86), p(45.5, 36), p(54.5, 36), kneeL = p(43.7, 68.9), kneeR = p(56.3, 68.9),
                    elbowL = p(40, 42), elbowR = p(60, 42)),
            ),
            props = listOf(Prop.KettlebellHeld(3.6f)),
        ),
        FigureAnim(
            "carry", FigureView.FRONT, accent = setOf(Part.FOREARM), forwardShare = 0.5f, loopSeconds = 2.4f,
            poses = listOf(
                fpose(p(50, 52), p(44, 86), p(56, 81), p(40.5, 55), p(59.5, 55), kneeL = p(44.6, 69.5), kneeR = p(55.5, 66),
                    elbowL = p(41, 42.5), elbowR = p(59, 42.5)),
                fpose(p(50, 52), p(44, 81), p(56, 86), p(40.5, 55), p(59.5, 55), kneeL = p(44.5, 66), kneeR = p(55.4, 69.5),
                    elbowL = p(41, 42.5), elbowR = p(59, 42.5)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "windmill", FigureView.FRONT, accent = setOf(Part.TORSO_LOWER), forwardShare = 0.5f,
            poses = listOf(
                // weight locked out overhead, eyes on it, push the hip out and slide the free hand down the leg
                fpose(p(50, 52), p(39, 86), p(61, 86), p(42, 55), p(59, 6)),
                fpose(p(55, 54), p(39, 86), p(61, 86), p(36, 66), p(47.7, 7.5), trunk = -40f),
            ),
            props = listOf(Prop.Dumbbell(right = true, front = true)),
        ),

        // ------------------------------------------------------------------ jumps
        FigureAnim(
            "jump_squat", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                pose(p(37, 66), 40f, p(47, 86), sh(p(37, 66), 40f, -12, 8)),
                pose(p(50, 42), 0f, p(50, 76), sh(p(50, 42), 0f, 12, -16), toe = p(55.5, 80.5)),
            ),
        ),
        FigureAnim(
            "jump_squat", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                fpose(p(50, 69), p(41, 86), p(59, 86), p(44, 49), p(56, 49), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 35f,
                    toeL = p(38.5, 87.5), toeR = p(61.5, 87.5)),
                fpose(p(50, 40), p(44, 72), p(56, 72), p(38, 5), p(62, 5), kneeL = p(45, 56.5), kneeR = p(55, 56.5),
                    toeL = p(42, 76), toeR = p(58, 76)),
            ),
        ),
        FigureAnim(
            "high_knees", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.5f, loopSeconds = 1.6f,
            poses = listOf(
                // left knee driven up toward the camera (foreshortened), right leg planted, arms swinging
                fpose(p(50, 51), p(45, 68), p(55, 86), p(42.5, 46), p(60, 52), kneeL = p(45, 53.5), kneeR = p(55, 68.9),
                    elbowL = p(37, 40), elbowR = p(60, 41.5)),
                fpose(p(50, 51), p(45, 86), p(55, 68), p(40, 52), p(57.5, 46), kneeL = p(45, 68.9), kneeR = p(55, 53.5),
                    elbowL = p(40, 41.5), elbowR = p(63, 40)),
            ),
        ),
        FigureAnim(
            "box_jump", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                // swing the arms back and load the hips -> jump -> land softly on the box in a quarter squat
                pose(p(38, 66), 42f, p(46, 86), sh(p(38, 66), 42f, -12, 8)),
                pose(p(52, 36), 8f, p(54, 62), sh(p(52, 36), 8f, 14, -10)),
                pose(p(64, 46), 25f, p(68, 65.5), sh(p(64, 46), 25f, 14, 2)),
            ),
            props = listOf(box),
        ),
        FigureAnim(
            "broad_jump", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                pose(p(36, 66), 45f, p(48, 86), sh(p(36, 66), 45f, -14, 8)),
                pose(p(62, 38), 25f, p(80, 66), sh(p(62, 38), 25f, 16, -8)),
            ),
        ),
        FigureAnim(
            "jumping_jack", FigureView.FRONT, accent = setOf(Part.UPPER_ARM, Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 1.8f,
            poses = listOf(
                // arms sweep out to the sides on the way up, so they never cross in front of the chest
                fpose(p(50, 51), p(46, 86), p(54, 86), p(40.5, 54), p(59.5, 54)),
                fpose(p(50, 50.5), p(41, 85), p(59, 85), p(17, 30), p(83, 30)),
                fpose(p(50, 50), p(36, 84), p(64, 84), p(31, 8), p(69, 8)),
            ),
        ),
        FigureAnim(
            "star_jump", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.4f,
            poses = listOf(
                fpose(p(50, 69), p(42, 86), p(58, 86), p(40, 62), p(60, 62), kneeL = p(36, 68.5), kneeR = p(64, 68.5), lean = 30f),
                fpose(p(50, 56), p(40, 80), p(60, 80), p(24, 40), p(76, 40), kneeL = p(39, 68), kneeR = p(61, 68), lean = 12f),
                fpose(p(50, 42), p(31, 72), p(69, 72), p(22, 16), p(78, 16), kneeL = p(37.7, 58.2), kneeR = p(62.3, 58.2)),
            ),
        ),
        FigureAnim(
            "lateral_hop", FigureView.FRONT, accent = setOf(Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 2.2f,
            poses = listOf(
                fpose(p(40, 53), p(36, 86), p(62, 80), p(50, 52), p(44, 48)),
                fpose(p(60, 53), p(38, 80), p(64, 86), p(56, 48), p(50, 52)),
            ),
        ),
        FigureAnim(
            "burpee", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.THIGH, Part.TORSO_UPPER), forwardShare = 0.5f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51))),
                pose(p(36, 70), 70f, p(46, 86), p(62, 86)),
                pose(p(49.5, 69.5), 65f, p(18, 84), p(69, 85.5), toe = p(15, 88.6)),
            ),
        ),
        FigureAnim(
            "high_knees", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 1.6f,
            poses = listOf(
                pose(p(50, 51), 6f, p(58, 68), p(43.2, 35.6), footR = p(46, 86), handR = p(63.2, 26.6)),
                pose(p(50, 51), 6f, p(46, 86), p(63.2, 26.6), footR = p(58, 68), handR = p(43.2, 35.6)),
            ),
        ),

        // ------------------------------------------------------------------ carries, pushes, throws, ropes
        FigureAnim(
            "carry", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.FOREARM), forwardShare = 0.5f,
            loopSeconds = 2.4f,
            poses = listOf(
                pose(p(50, 52), 0f, p(60, 86), hang(p(50, 52)), footR = p(40, 86)),
                pose(p(50, 52), 0f, p(40, 86), hang(p(50, 52)), footR = p(60, 86)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "sled_push", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 2.4f,
            poses = listOf(
                pose(p(38, 56), 45f, p(22, 84), p(72, 57), footR = p(46, 86), toe = p(27, 88.4)),
                pose(p(38, 56), 45f, p(46, 86), p(72, 57), footR = p(22, 84), toeR = p(27, 88.4)),
            ),
            props = listOf(Prop.Box(72f, 50f, 88f, 80f), line(p(66, 84), p(94, 84), 3f)),
        ),
        FigureAnim(
            "battle_ropes", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.5f,
            loopSeconds = 1.2f,
            poses = listOf(
                pose(p(46, 58), 20f, p(46, 86), p(66, 31), handR = p(66, 46)),
                pose(p(46, 58), 20f, p(46, 86), p(66, 46), handR = p(66, 31)),
            ),
            props = listOf(Prop.Cable(p(94, 66), p(94, 66))),
        ),
        FigureAnim(
            "slam", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_LOWER, Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
                pose(p(38, 68), 58f, p(48, 86), p(62, 80.8)),
            ),
            props = listOf(Prop.Ball()),
        ),
        FigureAnim(
            "chest_pass", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.4f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 8, 10)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 24, 0)),
            ),
            props = listOf(Prop.Ball()),
        ),
        FigureAnim(
            "treadmill", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 0.9f,
            poses = listOf(
                pose(p(50, 48), 12f, p(38, 84), p(63, 44), footR = p(65, 84), toe = p(35, 85), toeR = p(68, 85)),
                pose(p(50, 48), 12f, p(65, 84), p(40, 50), footR = p(38, 84), toe = p(68, 85), toeR = p(35, 85)),
            ),
            props = listOf(
                line(p(16, 86), p(84, 86), 4.2, Role.PROP),
                line(p(22, 87), p(22, 89), 2.4), line(p(78, 87), p(78, 89), 2.4),
                line(p(78, 86), p(72, 48), 2.8, Role.PROP_SOFT),
                line(p(60, 48), p(74, 48), 3.2, Role.PROP),
            ),
        ),
        FigureAnim(
            "stationary_bike", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 1.4f,
            poses = listOf(
                pose(p(40, 52), 30f, p(49, 72), p(64, 40), footR = p(41, 80), toe = p(54, 73), toeR = p(46, 81)),
                pose(p(40, 52), 30f, p(41, 80), p(64, 40), footR = p(49, 72), toe = p(46, 81), toeR = p(54, 73)),
            ),
            props = listOf(
                line(p(35, 54), p(43, 54), 3.5, Role.PROP),
                line(p(39, 54), p(45, 76), 3.0, Role.PROP_SOFT),
                line(p(45, 76), p(64, 44), 3.2, Role.PROP_SOFT),
                line(p(64, 44), p(64, 38), 2.8, Role.PROP),
                line(p(61, 38), p(67, 40), 2.6, Role.PROP),
                Prop.Circle(p(62, 70), 9.0f, Role.PROP_SOFT, filled = false),
                line(p(25, 86), p(75, 86), 3.4, Role.PROP_SOFT),
                line(p(25, 86), p(25, 89), 2.2), line(p(75, 86), p(75, 89), 2.2),
            ),
        ),
        FigureAnim(
            "rowing_machine", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.THIGH), forwardShare = 0.45f,
            loopSeconds = 2.2f,
            poses = listOf(
                // catch: knees flexed, torso leaned forward, arms reaching for the flywheel
                pose(p(42, 74), 22f, p(64, 76), p(68, 64)),
                // finish: leg drive complete, layback, handle pulled to lower chest
                pose(p(31, 74), -18f, p(64, 76), p(34, 62)),
            ),
            props = listOf(
                line(p(18, 80), p(78, 80), 3.0, Role.PROP_SOFT),
                line(p(18, 80), p(18, 88), 2.2), line(p(78, 80), p(78, 88), 2.2),
                line(p(63, 70), p(65, 79), 3.5, Role.PROP),
                Prop.Circle(p(82, 68), 8.5f, Role.PROP_SOFT, filled = false),
                Prop.Cable(p(82, 68)),
            ),
        ),
        FigureAnim(
            "jump_rope", FigureView.FRONT, accent = setOf(Part.SHIN, Part.THIGH), forwardShare = 0.5f,
            loopSeconds = 1.0f,
            poses = listOf(
                fpose(p(50, 46), p(46, 78), p(54, 78), p(36, 56), p(64, 56), toeL = p(46, 84), toeR = p(54, 84)),
                fpose(p(50, 52), p(46, 85), p(54, 85), p(36, 56), p(64, 56), toeL = p(46, 88), toeR = p(54, 88)),
            ),
            props = listOf(Prop.JumpRope),
        ),
    )
}
