package com.naryzach.ironlog.ui.body

import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.ui.body.PathGeometry.TP
import com.naryzach.ironlog.ui.body.PathGeometry.ellipse
import com.naryzach.ironlog.ui.body.PathGeometry.roundRect
import com.naryzach.ironlog.ui.body.PathGeometry.tube

/** A filled shape; when [mirror] is true it is drawn a second time flipped about the body's center line (x = 100). */
internal data class BodyPiece(val d: String, val mirror: Boolean = true)

internal data class MuscleRegion(val muscle: Muscle, val d: String, val mirror: Boolean = true)

internal data class BodyView(
    val silhouette: List<BodyPiece>,
    val muscles: List<MuscleRegion>,
    /** Thin decorative strokes (spine, mouth...). */
    val strokes: List<BodyPiece>,
    /** Small solid dots (eyes, navel). */
    val dots: List<BodyPiece>,
)

/** Cartoon body in a 200 x 400 box, shared by the front and back charts. */
internal object BodyShapes {
    const val WIDTH = 200f
    const val HEIGHT = 400f

    private val silhouette: List<BodyPiece> = listOf(
        BodyPiece(ellipse(100f, 27f, 15.5f, 18f), mirror = false),
        BodyPiece(tube(TP(100f, 40f, 7f), TP(100f, 58f, 9f)), mirror = false),
        BodyPiece(
            "M 92 52 C 80 55 66 58 57 66 C 54 74 56 90 60 104 C 64 122 72 136 72 150 C 70 164 66 178 67 194 " +
                "L 133 194 C 134 178 130 164 128 150 C 128 136 136 122 140 104 C 144 90 146 74 143 66 C 134 58 120 55 108 52 Z",
            mirror = false,
        ),
        BodyPiece(tube(TP(52f, 70f, 10f), TP(46f, 98f, 9f), TP(40f, 128f, 7.5f))),
        BodyPiece(tube(TP(40f, 130f, 7.5f), TP(35f, 160f, 6.5f), TP(30f, 190f, 4.5f))),
        BodyPiece(ellipse(29f, 200f, 5f, 7f, 10f)),
        BodyPiece(tube(TP(84f, 192f, 17.5f), TP(84f, 232f, 15.5f), TP(85f, 272f, 10.5f))),
        BodyPiece(tube(TP(85f, 274f, 10.5f), TP(85f, 310f, 11.5f), TP(86f, 350f, 8f), TP(86f, 378f, 5.5f))),
        BodyPiece(ellipse(84f, 391f, 7.5f, 6f)),
    )

    private val armMuscleFront = listOf(
        MuscleRegion(Muscle.BICEPS, tube(TP(51f, 80f, 6.2f), TP(47f, 100f, 6.8f), TP(43f, 120f, 5f))),
        MuscleRegion(Muscle.FOREARMS, tube(TP(39f, 134f, 6f), TP(35f, 160f, 5.4f), TP(31f, 184f, 3.4f))),
    )

    val front = BodyView(
        silhouette = silhouette,
        muscles = listOf(
            MuscleRegion(Muscle.TRAPS, "M 94 48 C 84 54 72 58 60 64 C 66 69 78 67 90 60 Z"),
            MuscleRegion(Muscle.SIDE_DELTS, ellipse(47.5f, 78f, 5.5f, 11f, 8f)),
            MuscleRegion(Muscle.FRONT_DELTS, ellipse(57f, 74f, 7.5f, 11f, 12f)),
            MuscleRegion(Muscle.CHEST, "M 98 67 C 88 64 74 66 64 73 C 60 84 63 97 73 104 C 83 108 94 106 98 101 Z"),
            MuscleRegion(
                Muscle.ABS,
                listOf(109f, 123f, 137f, 151f).joinToString(" ") { y ->
                    roundRect(91f, y, 8f, 12f, 2.5f) + " " + roundRect(101f, y, 8f, 12f, 2.5f)
                },
                mirror = false,
            ),
            MuscleRegion(
                Muscle.OBLIQUES,
                "M 89 108 C 81 108 73 111 69 119 C 69 134 72 150 76 166 C 81 168 86 166 89 161 C 87 146 87 126 89 108 Z",
            ),
            armMuscleFront[0],
            armMuscleFront[1],
            MuscleRegion(Muscle.QUADS, tube(TP(80f, 198f, 12.5f), TP(82f, 234f, 12f), TP(85f, 264f, 7.5f))),
            MuscleRegion(Muscle.ADDUCTORS, tube(TP(94.5f, 200f, 5f), TP(92.5f, 236f, 4.5f), TP(89.5f, 262f, 3.2f))),
            MuscleRegion(Muscle.ABDUCTORS, ellipse(70.5f, 200f, 3.8f, 8f)),
            MuscleRegion(Muscle.CALVES, tube(TP(84f, 288f, 6.5f), TP(85f, 320f, 7.8f), TP(86f, 352f, 5f))),
        ),
        strokes = listOf(BodyPiece("M 95 33 Q 100 37 105 33", mirror = false)),
        dots = listOf(BodyPiece(ellipse(94f, 26f, 1.7f, 1.9f), mirror = true), BodyPiece(ellipse(100f, 158f, 1.4f, 1.4f), mirror = false)),
    )

    val back = BodyView(
        silhouette = silhouette,
        muscles = listOf(
            MuscleRegion(
                Muscle.TRAPS,
                "M 100 46 C 88 52 74 58 62 64 C 72 74 88 84 100 102 C 112 84 128 74 138 64 C 126 58 112 52 100 46 Z",
                mirror = false,
            ),
            MuscleRegion(Muscle.SIDE_DELTS, ellipse(47.5f, 78f, 5.5f, 11f, 8f)),
            MuscleRegion(Muscle.REAR_DELTS, ellipse(57f, 74f, 7.5f, 11f, 12f)),
            MuscleRegion(Muscle.LATS, "M 68 108 C 64 120 70 136 85 154 C 92 152 97 144 97 132 L 97 118 C 86 116 76 112 68 108 Z"),
            MuscleRegion(Muscle.UPPER_BACK, "M 98 104 C 90 96 78 88 69 90 C 67 97 70 104 77 109 C 85 113 92 114 98 114 Z"),
            MuscleRegion(Muscle.LOWER_BACK, "M 98.5 124 C 93 124 89 131 89 141 C 89 156 91 172 96 186 L 98.5 186 Z"),
            MuscleRegion(Muscle.GLUTES, "M 98.5 190 C 86 184 72 187 68 199 C 66 213 74 229 90 231 C 96 227 98.5 214 98.5 200 Z"),
            MuscleRegion(Muscle.ABDUCTORS, ellipse(71f, 184f, 6f, 7f, -15f)),
            MuscleRegion(Muscle.TRICEPS, tube(TP(51f, 80f, 6.8f), TP(47f, 100f, 7.2f), TP(43f, 120f, 5.4f))),
            armMuscleFront[1],
            MuscleRegion(Muscle.HAMSTRINGS, tube(TP(83f, 236f, 13.5f), TP(84f, 262f, 11.8f), TP(86f, 282f, 7.5f))),
            MuscleRegion(Muscle.CALVES, tube(TP(84f, 290f, 8f), TP(85f, 312f, 9.8f), TP(86f, 336f, 6.5f), TP(86f, 358f, 3.8f))),
        ),
        strokes = listOf(BodyPiece("M 100 56 L 100 188", mirror = false)),
        dots = emptyList(),
    )
}
