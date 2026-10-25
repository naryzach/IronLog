package com.naryzach.ironlog.ui.figure

/*
 * Static stretches and mobility. They ease into the stretched position and hold it (a longer loop than lifts).
 * Each is a generic version of a family of stretches; the name matcher assigns the closest one to a library stretch.
 */
internal object StretchAnims {
    private const val SLOW = 5.5f

    val all: List<FigureAnim> = listOf(
        FigureAnim(
            "hamstring_stretch", FigureView.SIDE, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51))),
                // legs straight, fold forward from the hips, let the head and arms hang toward the toes
                pose(p(44, 52), 85f, p(50, 86), p(66, 74.6), head = 45f),
            ),
        ),
        FigureAnim(
            "seated_hamstring_stretch", FigureView.SIDE, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                pose(p(36, 83.5), 0f, p(71, 86), p(50, 80)),
                pose(p(36, 83.5), 70f, p(71, 86), p(70, 84), head = 40f),
            ),
        ),
        FigureAnim(
            "quad_stretch", FigureView.SIDE, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                pose(p(50, 51), 0f, p(50, 86), hang(p(50, 51)), handR = p(54, 56)),
                // heel pulled to the glute, knees together, standing tall on the other leg
                pose(p(50, 51), 0f, p(44, 50), p(44, 50), footR = p(50, 86), handR = p(60, 40), toe = p(40, 44)),
            ),
        ),
        FigureAnim(
            "hip_flexor_stretch", FigureView.SIDE, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                // half-kneeling lunge, torso tall; then tuck the pelvis, push the hips forward and reach up
                pose(p(40, 68), 0f, p(60, 86), p(50, 64), footR = p(18.5, 86), handR = p(50, 64), toeR = p(15.5, 88.4)),
                pose(p(43.5, 69.5), -6f, p(60, 86), sh(p(43.5, 69.5), -6f, 2, -24), footR = p(18.5, 86), handR = sh(p(43.5, 69.5), -6f, 2, -24), toeR = p(15.5, 88.4)),
            ),
        ),
        FigureAnim(
            "calf_stretch", FigureView.SIDE, accent = setOf(Part.SHIN), loopSeconds = SLOW,
            poses = listOf(
                // hands on the wall, back leg straight with the heel down, lean in
                pose(p(46, 54), 14f, p(56, 86), p(70, 34), footR = p(31, 86)),
                pose(p(46, 54), 24f, p(56, 86), p(70, 34), footR = p(31, 86)),
            ),
            props = listOf(line(p(73, 8), p(73, 89), 3f)),
        ),
        FigureAnim(
            "chest_stretch", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), loopSeconds = SLOW,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // forearms on a doorframe at shoulder height, then lean through the door
                fpose(p(50, 51), p(42, 86), p(58, 86), p(30, 17), p(70, 17), elbowL = p(30, 29), elbowR = p(70, 29), lean = 10f),
            ),
            props = listOf(line(p(29, 6), p(29, 89), 3f), line(p(71, 6), p(71, 89), 3f)),
        ),
        FigureAnim(
            "shoulder_stretch", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), loopSeconds = SLOW,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // one arm straight across the chest, the other hand pulling it in at the elbow
                fpose(p(50, 51), p(42, 86), p(58, 86), p(46.7, 31), p(35, 31), elbowL = p(40, 40), elbowR = p(46.7, 30.6)),
            ),
        ),
        FigureAnim(
            "triceps_stretch", FigureView.FRONT, accent = setOf(Part.UPPER_ARM), loopSeconds = SLOW,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // elbow up by the ear, hand down the back, the other hand presses the elbow back
                fpose(p(50, 51), p(42, 86), p(58, 86), p(60, 17), p(51, 20), elbowL = p(51, 32), elbowR = p(59.5, 17)),
            ),
        ),
        FigureAnim(
            "neck_stretch", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER), loopSeconds = SLOW,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // ear toward the shoulder, a light hand on the head
                fpose(p(50, 51), p(42, 86), p(58, 86), p(42, 17), p(59.5, 54), head = -35f, elbowL = p(31, 22), elbowR = p(59, 41.5)),
            ),
        ),
        FigureAnim(
            "side_bend_stretch", FigureView.FRONT, accent = setOf(Part.TORSO_LOWER), loopSeconds = SLOW,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40.5, 54), p(59.5, 54), elbowL = p(41, 41.5), elbowR = p(59, 41.5)),
                // one arm overhead, reaching over; the other hand on the hip
                fpose(p(50, 51), p(42, 86), p(58, 86), p(40, 50), p(38.3, 5.7), trunk = -25f, elbowL = p(32, 47), elbowR = p(43.5, 16.5)),
            ),
        ),
        FigureAnim(
            "butterfly_stretch", FigureView.FRONT, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                // seated, soles together, knees dropping out to the sides
                fpose(p(50, 80), p(45, 86), p(55, 86), p(44, 82), p(56, 82), kneeL = p(30, 81), kneeR = p(70, 81)),
                fpose(p(50, 80), p(45, 86), p(55, 86), p(44, 84.5), p(56, 84.5), kneeL = p(30, 85), kneeR = p(70, 85), lean = 30f),
            ),
        ),
        FigureAnim(
            "child_pose", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), loopSeconds = SLOW,
            poses = listOf(
                // all fours -> sit the hips back onto the heels and stretch the arms forward along the floor
                pose(p(48, 63.4), 85f, p(30, 85), p(69, 85.5), toe = p(27, 86.4)),
                pose(p(36, 72), 80f, p(30, 86.5), p(74, 86), head = 25f, toe = p(27, 87.5)),
            ),
        ),
        FigureAnim(
            "cat_cow", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), loopSeconds = SLOW,
            poses = listOf(
                // cow: belly down, chest and head lifted -> cat: back rounded, chin tucked
                pose(p(48, 64.4), 88f, p(30, 85), p(69, 85.5), head = -22f, toe = p(27, 86.4)),
                pose(p(48, 62), 78f, p(30, 85), p(69, 85.5), head = 40f, toe = p(27, 86.4)),
            ),
        ),
        FigureAnim(
            "knee_to_chest", FigureView.SIDE, elbowSide = 1, accent = setOf(Part.THIGH), loopSeconds = SLOW,
            poses = listOf(
                pose(p(46, 83.5), -90f, p(62, 86), p(48.5, 85.5), footR = p(81, 86)),
                pose(p(46, 83.5), -90f, p(49, 70), p(36, 71), footR = p(81, 86), handR = p(48.5, 85.5)),
            ),
        ),
        FigureAnim(
            "arm_circles", FigureView.FRONT, accent = setOf(Part.TORSO_UPPER, Part.UPPER_ARM), loopSeconds = 2.4f,
            poses = listOf(
                fpose(p(50, 51), p(42, 86), p(58, 86), p(24, 25), p(76, 25)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(19, 30), p(81, 30)),
                fpose(p(50, 51), p(42, 86), p(58, 86), p(24, 35), p(76, 35)),
            ),
        ),
        FigureAnim(
            "foam_roll", FigureView.SIDE, accent = setOf(Part.TORSO_LOWER), loopSeconds = 3.6f,
            poses = listOf(
                // supine with knees bent and feet flat on the floor, hips lifted, rolling upper back over the roller
                pose(p(46, 75), -78f, p(68, 86), p(18, 69)),
                pose(p(36, 75), -78f, p(68, 86), p(8, 69)),
            ),
            props = listOf(Prop.Circle(p(32, 85.4f), 4.2f, Role.PROP)),
        ),
    )
}
