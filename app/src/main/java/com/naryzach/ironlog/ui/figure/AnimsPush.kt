package com.naryzach.ironlog.ui.figure

/*
 * Chest, shoulders and triceps. Technique notes:
 *  - bench press: the bar travels from over the shoulders down to the lower chest, forearms vertical, then back up.
 *  - overhead press: the bar passes in front of the face, the head moves back, and finishes over the ears with the arms locked.
 *  - the first pose of each movement is the "top" (arms locked out), so lowering takes longer than lifting (forwardShare > 0.5).
 */
internal object PushAnims {
    private val dbBench = bench + Prop.Dumbbells()

    // incline bench for a torso leaning back 52 degrees (pelvis at 44,70): pad parallel to the back, seat and leg post
    private val inclinePad = listOf(
        line(p(40, 75.1), p(8.6, 50.5), 4.5),
        line(p(40, 75.8), p(58, 75.8), 4.2),
        line(p(52, 76), p(52, 89), 2.2),
    )

    val all: List<FigureAnim> = listOf(
        // ------------------------------------------------------------------ chest presses
        FigureAnim(
            "smith_bench_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.6f,
            poses = listOf(
                pose(p(46, 68), -90f, p(62, 86), p(28, 43.6)),
                pose(p(46, 68), -90f, p(62, 86), p(28, 60.5)),
            ),
            props = bench + listOf(
                line(p(28, 20), p(28, 89), 2.6, Role.PROP_SOFT),
                line(p(24, 20), p(32, 20), 3.0, Role.PROP_SOFT),
                line(p(22, 89), p(34, 89), 3.0, Role.PROP_SOFT),
                Prop.PlateAtHands(5.0f),
            ),
        ),
        FigureAnim(
            "machine_chest_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.55f,
            poses = listOf(
                pose(p(42, 68), -15f, p(62, 86), p(66, 48)),
                pose(p(42, 68), -15f, p(62, 86), p(49, 52)),
            ),
            props = listOf(
                line(p(32, 72), p(52, 72), 4.2),
                line(p(38, 72), p(33, 40), 4.5),
                line(p(42, 72), p(42, 89), 2.4),
                line(p(24, 30), p(24, 89), 3.2, Role.PROP_SOFT),
                line(p(24, 34), p(42, 38), 2.2, Role.PROP_SOFT),
                line(p(20, 48), p(28, 48), 2.6, Role.PROP_SOFT),
            ),
        ),
        FigureAnim(
            "bench_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.6f,
            poses = listOf(
                pose(p(46, 68), -90f, p(62, 86), p(24.5, 43.6)),
                pose(p(46, 68), -90f, p(62, 86), p(32.4, 59.9)),
            ),
            props = bench + Prop.PlateAtHands(),
        ),
        FigureAnim(
            "db_bench_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.6f,
            poses = listOf(
                pose(p(46, 68), -90f, p(62, 86), p(24.5, 43.6)),
                pose(p(46, 68), -90f, p(62, 86), p(32.4, 59.9)),
            ),
            props = dbBench,
        ),
        FigureAnim(
            "incline_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.6f,
            poses = listOf(
                pose(p(44, 70), -52f, p(62, 86), p(27.5, 32.5)),
                pose(p(44, 70), -52f, p(62, 86), p(34.5, 54.8)),
            ),
            props = inclinePad + Prop.PlateAtHands(),
        ),
        FigureAnim(
            "db_incline_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.6f,
            poses = listOf(
                pose(p(44, 70), -52f, p(62, 86), p(27.5, 32.5)),
                pose(p(44, 70), -52f, p(62, 86), p(34.5, 54.8)),
            ),
            props = inclinePad + Prop.Dumbbells(),
        ),
        FigureAnim(
            "floor_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.6f,
            poses = listOf(
                // on the floor: the upper arms stop when the elbows touch it, forearms vertical
                pose(p(44, 83.5), -90f, p(62, 86), p(22.5, 59.1)),
                pose(p(44, 83.5), -90f, p(62, 86), p(34.5, 71.5)),
            ),
            props = listOf(Prop.PlateAtHands()),
        ),
        FigureAnim(
            "fly_lying", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.55f,
            poses = listOf(
                pose(p(46, 68), -90f, p(62, 86), p(24.5, 44)),
                pose(p(46, 68), -90f, p(62, 86), p(30, 63)),
            ),
            props = dbBench,
        ),
        FigureAnim(
            "pullover", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.55f,
            poses = listOf(
                // arms nearly straight, sweeping in an arc from over the chest to behind the head
                pose(p(46, 68), -90f, p(62, 86), p(26, 44)),
                pose(p(46, 68), -90f, p(62, 86), p(11, 50)),
                pose(p(46, 68), -90f, p(62, 86), p(7, 66)),
            ),
            props = bench + Prop.PlateAtHands(4.8f),
        ),
        FigureAnim(
            "fly_front", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(50, 51), 0f, p(42, 86), p(14, 38), footR = p(58, 86), handR = p(86, 38)),
                pose(p(50, 51), 0f, p(42, 86), p(46, 60), footR = p(58, 86), handR = p(54, 60)),
            ),
            props = listOf(Prop.Cable(p(8, 6), p(92, 6))),
        ),
        FigureAnim(
            "pec_deck", FigureView.FRONT, seatedFront = true, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                // forearms point at the viewer, so the elbows are placed by hand
                fpose(p(50, 64), p(43, 86), p(57, 86), p(22, 45), p(78, 45), elbowL = p(30, 45), elbowR = p(70, 45)),
                fpose(p(50, 64), p(43, 86), p(57, 86), p(46.5, 46), p(53.5, 46), elbowL = p(33, 46), elbowR = p(67, 46)),
            ),
            props = listOf(line(p(36, 70), p(64, 70), 3.6)),
        ),
        FigureAnim(
            "push_up", FigureView.SIDE, kneeSide = -1, elbowSide = 1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.55f,
            poses = listOf(
                pose(p(49.2, 69.2), -65f, p(81.5, 83.5), p(30, 85.5), toe = p(84.5, 88.6)),
                pose(p(48.2, 77.5), -77.5f, p(82.5, 84), p(30, 85.5), toe = p(85.5, 88.6)),
            ),
        ),
        FigureAnim(
            "push_up", FigureView.FRONT, elbowSide = 1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.55f,
            poses = listOf(
                // facing you, body running away from the camera: you see the head, shoulders and arms; legs are hidden behind the torso
                fpose(p(50, 65.2), p(46.5, 68.5), p(53.5, 68.5), p(36.5, 85.5), p(63.5, 85.5), kneeL = p(46, 67), kneeR = p(54, 67), lean = 80f),
                fpose(p(50, 79.7), p(46.5, 83), p(53.5, 83), p(36.5, 85.5), p(63.5, 85.5), kneeL = p(46, 81.5), kneeR = p(54, 81.5), lean = 80f),
            ),
        ),
        FigureAnim(
            "dip", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.55f,
            poses = listOf(
                pose(p(42, 47.5), 0f, p(37, 80), p(42, 50.5)),
                pose(p(38, 59.5), 10f, p(33, 79), p(42, 50.5)),
            ),
            props = listOf(line(p(35, 50.5), p(54, 50.5), 2.6, Role.PROP), line(p(50, 51), p(50, 89), 2.2)),
        ),
        FigureAnim(
            "dip", FigureView.FRONT, elbowSide = 1, accent = setOf(Part.UPPER_ARM, Part.TORSO_UPPER), forwardShare = 0.55f,
            poses = listOf(
                // hands on the bars at the shoulders' width; legs hang, then fold behind as the body drops
                fpose(p(50, 50), p(46, 83), p(54, 83), p(41.5, 53), p(58.5, 53), kneeL = p(46.4, 67), kneeR = p(53.6, 67)),
                fpose(p(50, 61.5), p(47, 84), p(53, 84), p(41.5, 53), p(58.5, 53), kneeL = p(46.3, 79), kneeR = p(53.7, 79)),
            ),
            props = listOf(
                line(p(32, 53), p(46, 53), 2.6, Role.PROP), line(p(54, 53), p(68, 53), 2.6, Role.PROP),
                line(p(34, 53), p(34, 89), 2.2), line(p(66, 53), p(66, 89), 2.2),
            ),
        ),
        FigureAnim(
            "bench_dip", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.55f,
            poses = listOf(
                // hands on the bench behind you, legs out in front, lower until the elbows are about 90 degrees
                pose(p(33, 60.4), 0f, p(58, 84), p(30, 63.4)),
                pose(p(34, 72.5), 0f, p(58, 84), p(30, 63.4)),
            ),
            props = listOf(line(p(12, 68), p(34, 68), 4.2), line(p(14, 69), p(14, 89), 2.2), line(p(32, 69), p(32, 89), 2.2)),
        ),

        // ------------------------------------------------------------------ overhead pressing
        FigureAnim(
            "machine_shoulder_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.55f,
            poses = listOf(
                pose(p(44, 68), -5f, p(62, 86), p(46, 22)),
                pose(p(44, 68), -5f, p(62, 86), p(48, 48)),
            ),
            props = listOf(
                line(p(34, 72), p(54, 72), 4.2),
                line(p(40, 72), p(38, 38), 4.5),
                line(p(44, 72), p(44, 89), 2.4),
                line(p(28, 22), p(28, 89), 3.2, Role.PROP_SOFT),
                line(p(28, 26), p(44, 32), 2.2, Role.PROP_SOFT),
            ),
        ),
        FigureAnim(
            "seated_dip_machine", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM, Part.TORSO_UPPER), forwardShare = 0.5f,
            poses = listOf(
                pose(p(38, 66), -5f, p(58, 86), p(44, 52)),
                pose(p(38, 66), -5f, p(58, 86), p(44, 72)),
            ),
            props = listOf(
                line(p(28, 71), p(48, 71), 4.2),
                line(p(32, 71), p(30, 38), 4.5),
                line(p(38, 71), p(38, 89), 2.2),
                line(p(44, 50), p(44, 74), 2.8, Role.PROP),
                line(p(24, 40), p(24, 89), 3.0, Role.PROP_SOFT),
            ),
        ),
        FigureAnim(
            "overhead_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                // lockout over the ears -> the bar passes the face (head back) -> racked on the collarbones
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
                pose(p(50, 51), 0f, p(50, 86), p(54.5, 19), head = -16f),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 2.5, 2)),
            ),
            props = listOf(Prop.PlateAtHands()),
        ),
        FigureAnim(
            "overhead_press", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(36, 6), p(64, 6)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(33, 30), p(67, 30)),
            ),
            props = listOf(Prop.BarFront()),
        ),
        FigureAnim(
            "db_shoulder_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 3, 0)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "db_shoulder_press", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40, 6), p(60, 6)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(35, 30), p(65, 30)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "arnold_press", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                // finish overhead -> palms turning out, elbows wide -> start with the dumbbells in front of the face
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40, 6), p(60, 6), elbowL = p(40.7, 17.5), elbowR = p(59.3, 17.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(30, 25), p(70, 25), elbowL = p(33, 38), elbowR = p(67, 38)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(43.5, 35), p(56.5, 35), elbowL = p(38, 42), elbowR = p(62, 42)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "push_press", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM, Part.THIGH), forwardShare = 0.45f,
            poses = listOf(
                // rack -> dip with the knees -> drive the legs and finish the press overhead
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 2.5, 2)),
                pose(p(50, 57), 0f, p(50, 86), sh(p(50, 57), 0f, 2.5, 2)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
            ),
            props = listOf(Prop.PlateAtHands()),
        ),
        FigureAnim(
            "lateral_raise", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(50, 51), 0f, p(43, 86), p(34, 52), footR = p(57, 86), handR = p(66, 52)),
                pose(p(50, 51), 0f, p(43, 86), p(18.5, 31), footR = p(57, 86), handR = p(81.5, 31)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "front_raise", FigureView.SIDE, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51), dx = 2)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 23, -2)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "front_raise", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                // the arms rise toward the camera, so they shorten to stubs at shoulder height
                fpose(p(50, 51), p(42, 86), p(58, 86), p(41, 54.2), p(59, 54.2), elbowL = p(41, 42), elbowR = p(59, 42)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(43, 31), p(57, 31), elbowL = p(42, 32), elbowR = p(58, 32)),
            ),
            props = listOf(Prop.Dumbbells(front = true)),
        ),
        FigureAnim(
            "upright_row", FigureView.FRONT, elbowSide = 1, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                // the elbows lead and stay above the hands, bar close to the body up to the chest
                fpose(p(50, 51), p(42, 86), p(58, 86), p(43.5, 35), p(56.5, 35)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(43, 53.5), p(57, 53.5)),
            ),
            props = listOf(Prop.BarFront(ext = 11f)),
        ),
        FigureAnim(
            "reverse_fly", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.TORSO_UPPER), forwardShare = 0.45f,
            poses = listOf(
                pose(p(38, 55), 68f, p(50, 86), hang(p(38, 55), 68f)),
                pose(p(38, 55), 68f, p(50, 86), sh(p(38, 55), 68f, -5, 13)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),

        // ------------------------------------------------------------------ triceps
        FigureAnim(
            "skull_crusher", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                pose(p(46, 68), -90f, p(62, 86), p(23, 43.6)),
                pose(p(46, 68), -90f, p(62, 86), p(14.5, 47.1)),
                pose(p(46, 68), -90f, p(62, 86), p(11.1, 54.6)),
            ),
            props = bench + Prop.PlateAtHands(4.4f),
        ),
        FigureAnim(
            "overhead_tri_ext", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, 1, -24)),
                pose(p(50, 51), 0f, p(50, 86), sh(p(50, 51), 0f, -8, -6)),
            ),
            props = listOf(Prop.Dumbbells()),
        ),
        FigureAnim(
            "overhead_tri_ext", FigureView.FRONT, accent = setOf(Part.UPPER_ARM), forwardShare = 0.58f,
            poses = listOf(
                // elbows stay up by the ears; only the forearms fold down behind the head
                fpose(p(50, 51), p(42, 86), p(58, 86), p(46.5, 7), p(53.5, 7), elbowL = p(44, 17.5), elbowR = p(56, 17.5)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(47, 28), p(53, 28), elbowL = p(43.5, 17.5), elbowR = p(56.5, 17.5)),
            ),
        ),
        FigureAnim(
            "triceps_pushdown", FigureView.SIDE, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.45f,
            poses = listOf(
                pose(p(48, 51), 8f, p(48, 86), p(63.1, 39.1)),
                pose(p(48, 51), 8f, p(48, 86), p(61.3, 49.1)),
                pose(p(48, 51), 8f, p(48, 86), p(54, 53.9)),
            ),
            props = listOf(Prop.Cable(p(64, 4))),
        ),
        FigureAnim(
            "triceps_pushdown", FigureView.FRONT, elbowSide = -1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.45f,
            poses = listOf(
                // elbows stay pinned at the sides; only the forearms swing down
                fpose(p(50, 51), p(42, 86), p(58, 86), p(44, 41), p(56, 41), elbowL = p(37.5, 43), elbowR = p(62.5, 43)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(42.5, 53.5), p(57.5, 53.5), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
            ),
            props = listOf(Prop.HandBar(ext = 2f, cableTo = p(50, 3))),
        ),
        FigureAnim(
            "triceps_kickback", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.UPPER_ARM), forwardShare = 0.45f,
            poses = listOf(
                // hinged forward, upper arm held against the torso: only the forearm swings back
                pose(p(38, 55), 68f, p(50, 86), p(46.5, 63)),
                pose(p(38, 55), 68f, p(50, 86), p(35.5, 56)),
            ),
            props = listOf(Prop.Dumbbell()),
        ),
    )
}
