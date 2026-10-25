package com.naryzach.ironlog.ui.figure

/*
 * Back, rear delts and traps. Technique notes: pull with the elbows rather than the hands, keep the back flat on
 * rows, and finish with the shoulder blades squeezed together; the first pose is the stretched position.
 */
internal object PullAnims {
    private val pullUpBar = listOf(
        line(p(18, 11), p(82, 11), 2.6, Role.PROP), line(p(20, 11), p(20, 89), 2.2), line(p(80, 11), p(80, 89), 2.2),
    )

    val all: List<FigureAnim> = listOf(
        // ------------------------------------------------------------------ rows
        FigureAnim(
            "bent_row", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(36, 56), 65f, p(48, 86), hang(p(36, 56), 65f)),
                pose(p(36, 56), 65f, p(48, 86), p(47, 50)),
            ),
            props = listOf(Prop.PlateAtHands()),
        ),
        FigureAnim(
            "bent_row", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                // hinged toward the camera (torso foreshortened); the bar travels from the shins up to the lower ribs, elbows flaring
                fpose(p(50, 56), p(42, 86), p(58, 86), p(41, 70.4), p(59, 70.4), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(41.4, 58.4), elbowR = p(58.6, 58.4)),
                fpose(p(50, 56), p(42, 86), p(58, 86), p(40, 57), p(60, 57), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(33, 52), elbowR = p(67, 52)),
            ),
            props = listOf(Prop.BarFront(ext = 12f)),
        ),
        FigureAnim(
            "db_bent_row", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(36, 56), 65f, p(48, 86), hang(p(36, 56), 65f)),
                pose(p(36, 56), 65f, p(48, 86), p(47, 50)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "db_bent_row", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 56), p(42, 86), p(58, 86), p(41, 70.4), p(59, 70.4), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(41.4, 58.4), elbowR = p(58.6, 58.4)),
                fpose(p(50, 56), p(42, 86), p(58, 86), p(40, 57), p(60, 57), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(33, 52), elbowR = p(67, 52)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "reverse_fly", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                // hinged forward, arms hanging; raise them out to the sides to shoulder height with a soft bend
                fpose(p(50, 56), p(42, 86), p(58, 86), p(41, 70), p(59, 70), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(41.4, 58), elbowR = p(58.6, 58)),
                fpose(p(50, 56), p(42, 86), p(58, 86), p(20, 49), p(80, 49), kneeL = p(43.5, 70), kneeR = p(56.5, 70), lean = 62f,
                    elbowL = p(29, 46), elbowR = p(71, 46)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "one_arm_row", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                // free hand and knee on the bench, back flat; the dumbbell hangs, then is driven to the hip
                pose(p(36, 56), 65f, p(38, 86), p(57.5, 71.4), footR = p(26.5, 71.5), handR = p(56, 71.4)),
                pose(p(36, 56), 65f, p(38, 86), p(46, 54), footR = p(26.5, 71.5), handR = p(56, 71.4)),
            ),
            props = listOf(
                line(p(42, 76), p(78, 76), 4.2), line(p(46, 77), p(46, 89), 2.2), line(p(74, 77), p(74, 89), 2.2),
                Prop.Dumbbell(),
            ),
        ),
        FigureAnim(
            "seated_row", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(34, 70), 12f, p(62, 86), sh(p(34, 70), 12f, 23, 3), footR = p(62, 86)),
                pose(p(34, 70), -6f, p(62, 86), p(44, 62)),
            ),
            props = listOf(
                line(p(24, 75), p(44, 75), 4.2), line(p(68, 74), p(68, 89), 3.4),
                Prop.Cable(p(96, 66)),
            ),
        ),

        FigureAnim(
            "inverted_row", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                // hanging under a bar with the body in one straight line from heels to shoulders, then pull the chest to the bar
                pose(p(49.1, 80.1), -80.4f, p(84, 86), p(27.9, 52), toe = p(87, 82.5)),
                pose(p(52.5, 69.8), -62.8f, p(84, 86), p(27.9, 52), toe = p(87, 82.5)),
            ),
            props = listOf(Prop.Circle(p(27.9, 52f), 2.4f, Role.PROP), line(p(27.9, 52), p(27.9, 89), 2.2)),
        ),

        FigureAnim(
            "machine_row", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(36, 68), 5f, p(58, 86), p(62, 54)),
                pose(p(36, 68), 5f, p(58, 86), p(42, 56)),
            ),
            props = listOf(
                line(p(26, 72), p(46, 72), 4.2),
                line(p(36, 72), p(36, 89), 2.2),
                line(p(48, 72), p(52, 48), 4.5, Role.PROP),
                line(p(64, 36), p(64, 89), 3.2, Role.PROP_SOFT),
                line(p(54, 86), p(64, 86), 3.0, Role.PROP_SOFT),
            ),
        ),
        // ------------------------------------------------------------------ vertical pulls
        FigureAnim(
            "pull_up", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.42f,
            poses = listOf(
                pose(p(49, 55), 0f, p(45, 84), p(50, 13.5)),
                pose(p(49, 44), -10f, p(44, 73), p(50, 13.5)),
            ),
            props = listOf(line(p(30, 11), p(70, 11), 2.6, Role.PROP), line(p(30, 11), p(30, 89), 2.2), line(p(70, 11), p(70, 89), 2.2)),
        ),
        FigureAnim(
            "pull_up", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.42f,
            poses = listOf(
                // dead hang with a wide grip -> chin over the bar, elbows driving down and out
                fpose(p(50, 55.8), p(47.5, 80), p(52.5, 80), p(34, 11), p(66, 11), kneeL = p(46.5, 70), kneeR = p(53.5, 70)),
                fpose(p(50, 38.2), p(47.5, 62), p(52.5, 62), p(34, 11), p(66, 11), kneeL = p(46.5, 52), kneeR = p(53.5, 52)),
            ),
            props = pullUpBar,
        ),
        FigureAnim(
            "lat_pulldown", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.42f,
            poses = listOf(
                pose(p(42, 70), -8f, p(62, 86), sh(p(42, 70), -8f, 2, -24)),
                pose(p(42, 70), -8f, p(62, 86), sh(p(42, 70), -8f, 8, 4)),
            ),
            props = listOf(line(p(30, 75), p(52, 75), 4.2), line(p(40, 75), p(40, 89), 2.2), line(p(48, 68), p(56, 68), 4.0, Role.PROP), line(p(24, 3), p(24, 89), 3.0, Role.PROP_SOFT), line(p(24, 3), p(52, 3), 3.2, Role.PROP), Prop.Cable(p(52, 3))),
        ),
        FigureAnim(
            "lat_pulldown", FigureView.FRONT, seatedFront = true, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 64), p(43, 86), p(57, 86), p(35, 20), p(65, 20), elbowL = p(38, 30.5), elbowR = p(62, 30.5)),
                fpose(p(50, 64), p(43, 86), p(57, 86), p(36, 46), p(64, 46), elbowL = p(34, 52.5), elbowR = p(66, 52.5)),
            ),
            props = listOf(line(p(36, 70), p(64, 70), 3.6), Prop.HandBar(ext = 6f, cableTo = p(50, 3))),
        ),
        FigureAnim(
            "straight_arm_pulldown", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                // arms nearly straight the whole way: sweep from overhead down to the thighs
                pose(p(50, 51), 15f, p(50, 86), p(72.6, 12.7)),
                pose(p(50, 51), 15f, p(50, 86), p(60.6, 54.2)),
            ),
            props = listOf(Prop.Cable(p(86, 4))),
        ),

        // ------------------------------------------------------------------ rear delts, traps, lower back
        FigureAnim(
            "face_pull", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.UPPER_ARM, Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(48, 51), 0f, p(48, 86), sh(p(48, 51), 0f, 23, -3)),
                pose(p(48, 51), -4f, p(48, 86), sh(p(48, 51), -4f, 9, -5)),
            ),
            props = listOf(Prop.Cable(p(96, 24))),
        ),
        FigureAnim(
            "face_pull", FigureView.FRONT, accent = setOf(Part.UPPER_ARM, Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                // arms reaching toward you -> hands to the ears with the elbows high and wide
                fpose(p(50, 51), p(42, 86), p(58, 86), p(46.5, 34), p(53.5, 34), elbowL = p(38.5, 37), elbowR = p(61.5, 37)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(38, 22), p(62, 22), elbowL = p(28, 30), elbowR = p(72, 30)),
            ),
            props = listOf(Prop.BandBetweenHands),
        ),
        FigureAnim(
            "shrug", FigureView.SIDE, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51), dx = 1), lift = 0f),
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51), dx = 1, dy = 20.5), lift = 4f),
            ),
            props = listOf(Prop.PlateAtHands(5f)),
        ),
        FigureAnim(
            "shrug", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 50), p(59.5, 50), lift = 4f),
            ),
            props = listOf(Prop.BarFront(ext = 11f)),
        ),
        FigureAnim(
            "db_shrug", FigureView.SIDE, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51), dx = 1), lift = 0f),
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51), dx = 1, dy = 20.5), lift = 4f),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "db_shrug", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.42f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 50), p(59.5, 50), lift = 4f),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "back_extension", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER, Part.THIGH), forwardShare = 0.42f,
            poses = listOf(
                // folded forward over the pad with the head clear of the floor, then raise to a straight line
                pose(p(48, 60), -125f, p(78, 83), p(40, 66)),
                pose(p(48, 60), -55f, p(78, 83), p(34, 46)),
            ),
            props = listOf(line(p(36, 72), p(56, 56), 5.5), line(p(40, 72), p(40, 89), 2.2), line(p(76, 85), p(88, 85), 3.4)),
        ),
    )
}
