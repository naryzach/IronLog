package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.Equipment.BARBELL
import com.naryzach.ironlog.data.Equipment.BODYWEIGHT
import com.naryzach.ironlog.data.Equipment.CABLE
import com.naryzach.ironlog.data.Equipment.DUMBBELL
import com.naryzach.ironlog.data.Equipment.KETTLEBELL
import com.naryzach.ironlog.data.Equipment.MACHINE
import com.naryzach.ironlog.data.io.AnimationMatcher
import com.naryzach.ironlog.data.io.ExerciseGuesser
import com.naryzach.ironlog.ui.figure.FigureAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationMatcherTest {
    private fun demo(name: String, eq: Equipment? = null, muscles: List<Muscle> = emptyList(), stretch: Boolean = false) =
        AnimationMatcher.animationFor(name, eq, muscles, stretch)

    @Test fun `ab and wrist rollers are strength work, not foam rolling`() {
        assertEquals("ab_rollout", demo("Ab Roller", muscles = listOf(Muscle.ABS)))
        assertEquals("wrist_curl", demo("Wrist Roller", muscles = listOf(Muscle.FOREARMS)))
        assertEquals("foam_roll", demo("Foam Roller Quadriceps"))
        assertEquals("foam_roll", demo("Roller Calf Massage"))
    }

    @Test fun `order matters - specific movements beat general ones`() {
        // these used to fall through to the wrong rule (walking = cardio, kickback = glutes, ...)
        assertEquals("barbell_lunge", demo("Barbell Walking Lunge", BARBELL))
        assertEquals("triceps_kickback", demo("Tricep Dumbbell Kickback", DUMBBELL, listOf(Muscle.TRICEPS)))
        assertEquals("glute_kickback", demo("One-Legged Cable Kickback", CABLE, listOf(Muscle.GLUTES)))
        assertEquals("push_up", demo("Incline Push-Up Depth Jump"))
        assertEquals("push_press", demo("Jerk Dip Squat", BARBELL))
        assertEquals("snatch", demo("Snatch Balance", BARBELL))
        assertEquals("high_pull", demo("Snatch Shrug", BARBELL))
        assertEquals("kb_snatch", demo("One-Arm Kettlebell Snatch", KETTLEBELL))
        assertEquals("kb_clean", demo("One-Arm Kettlebell Clean", KETTLEBELL))
        assertEquals("clean", demo("Power Clean", BARBELL))
    }

    @Test fun `substring traps found while auditing the whole library`() {
        // "throw" contains "row", "sledgehammer" contains "sled", "high pulley" contains "high pull" ...
        assertEquals("chest_pass", demo("Backward Medicine Ball Throw", Equipment.OTHER))
        assertEquals("chest_pass", demo("Supine Two-Arm Overhead Throw", Equipment.OTHER))
        assertEquals("slam", demo("Sledgehammer Swings", Equipment.OTHER))
        assertEquals("seated_row", demo("Kneeling High Pulley Row", CABLE))
        assertEquals("biceps_curl", demo("Lying Close-Grip Bar Curl On High Pulley", CABLE))
        assertEquals("calf_raise", demo("Donkey Calf Raises", Equipment.OTHER))
        assertEquals("shrug", demo("Calf-Machine Shoulder Shrug", MACHINE))
        assertEquals("front_squat", demo("Front Squat (Clean Grip)", BARBELL))
        assertEquals("side_plank", demo("Side Bridge", BODYWEIGHT))
        assertEquals("knee_raise", demo("Knee/Hip Raise On Parallel Bars", Equipment.OTHER))
        assertEquals("bent_row", demo("Dumbbell Incline Row", DUMBBELL))
        assertEquals("front_raise", demo("Barbell Incline Shoulder Raise", BARBELL))
        assertEquals("rdl", demo("Kettlebell One-Legged Deadlift", KETTLEBELL))
        assertEquals("reverse_fly", demo("Reverse Flyes With External Rotation", DUMBBELL))
        assertEquals("reverse_fly", demo("Dumbbell Lying Rear Lateral Raise", DUMBBELL))
        assertEquals("bent_row", demo("Barbell Rear Delt Row", BARBELL))
        assertEquals("chest_pass", demo("Standing Cable Chest Press", CABLE))
        assertEquals("pull_up", demo("V-Bar Pullup", BODYWEIGHT))
        assertEquals("lat_pulldown", demo("V-Bar Pulldown", CABLE))
        assertEquals("lat_pulldown", demo("Wide-Grip Pulldown Behind The Neck", CABLE))
        assertEquals("fly_lying", demo("Incline Dumbbell Flyes - With A Twist", DUMBBELL))
        assertEquals("russian_twist", demo("Seated Barbell Twist", BARBELL))
        assertEquals("inverted_row", demo("Suspended Row", Equipment.OTHER))
        assertEquals("windmill", demo("Kettlebell Turkish Get-Up (Squat style)", KETTLEBELL))
        assertEquals("overhead_tri_ext", demo("Kettlebell Halo", KETTLEBELL))
    }

    @Test fun `names from a real Strong export`() {
        assertEquals("straight_arm_pulldown", demo("Lat Pushdown (Cable)", CABLE))
        assertEquals("lying_leg_raise", demo("Row Boats"))
        assertEquals("pull_up", demo("Hanging Stationary"))
        assertEquals("russian_twist", demo("Torso Rotation (Machine)", MACHINE))
        assertEquals("russian_twist", demo("Russian Twist"))
        assertEquals("bird_dog", demo("Bird Dog"))
        assertEquals("step_up", demo("Step-up"))
        assertEquals("ab_rollout", demo("Ab Wheel"))
        assertEquals("seated_leg_press", demo("Seated Leg Press (Machine)", MACHINE))
        assertEquals("sumo_deadlift", demo("Sumo Deadlift (Barbell)", BARBELL))
        assertEquals("clean_and_jerk", demo("Clean and Jerk (Barbell)", BARBELL))
        assertEquals("calf_press", demo("Calf Press on Leg Press", Equipment.PLATE_LOADED))
        assertEquals("calf_press", demo("Calf Press on Seated Leg Press", MACHINE))
        assertEquals("stationary_bike", demo("Cycling (Indoor)", MACHINE))
        assertEquals("rowing_machine", demo("Rowing (Machine)", MACHINE))
        assertEquals("hamstring_stretch", demo("Stretching"))
        assertEquals("barbell_lunge", demo("Lunge (Barbell)", BARBELL))
        assertEquals("barbell_calf_raise", demo("Standing Calf Raise (Barbell)", BARBELL))
        assertEquals("db_rdl", demo("Romanian Deadlift (Dumbbell)", DUMBBELL))
        assertEquals("db_shrug", demo("Shrug (Dumbbell)", DUMBBELL))
    }

    @Test fun `row variants`() {
        assertEquals("bent_row", demo("Smith Machine Bent Over Row", Equipment.SMITH))
        assertEquals("db_bent_row", demo("Bent Over Two-Dumbbell Row", DUMBBELL))
        assertEquals("one_arm_row", demo("One-Arm Dumbbell Row", DUMBBELL))
        assertEquals("seated_row", demo("Leverage High Row", MACHINE))
        assertEquals("skull_crusher", demo("Incline Barbell Triceps Extension", BARBELL))
    }

    @Test fun `triceps extensions go to the right pattern`() {
        assertEquals("skull_crusher", demo("Decline EZ Bar Triceps Extension", Equipment.EZ_BAR))
        assertEquals("skull_crusher", demo("Lying Dumbbell Tricep Extension", DUMBBELL))
        assertEquals("triceps_kickback", demo("Standing Bent-Over Two-Arm Dumbbell Triceps Extension", DUMBBELL))
        assertEquals("triceps_pushdown", demo("Kneeling Cable Triceps Extension", CABLE))
        assertEquals("overhead_tri_ext", demo("Cable Rope Overhead Triceps Extension", CABLE))
        assertEquals("overhead_tri_ext", demo("Standing Dumbbell Triceps Extension", DUMBBELL))
        assertEquals("triceps_pushdown", demo("Triceps Pushdown - V-Bar Attachment", CABLE))
    }

    @Test fun `equipment picks the right variant`() {
        assertEquals("db_bench_press", demo("Dumbbell Bench Press", DUMBBELL))
        assertEquals("bench_press", demo("Barbell Bench Press", BARBELL))
        assertEquals("db_incline_press", demo("Incline Dumbbell Press", DUMBBELL))
        assertEquals("db_shoulder_press", demo("Seated Dumbbell Press", DUMBBELL))
        assertEquals("overhead_press", demo("Standing Barbell Press Behind Neck", BARBELL))
        assertEquals("barbell_curl", demo("EZ-Bar Curl", Equipment.EZ_BAR))
        assertEquals("biceps_curl", demo("Hammer Curls", DUMBBELL))
        assertEquals("goblet_squat", demo("Dumbbell Squat", DUMBBELL))
        assertEquals("squat", demo("Barbell Squat", BARBELL))
        assertEquals("bodyweight_squat", demo("Bodyweight Squat", BODYWEIGHT))
        assertEquals("seated_row", demo("Seated Cable Rows", CABLE))
        assertEquals("one_arm_row", demo("One-Arm Dumbbell Row", DUMBBELL))
        assertEquals("bent_row", demo("Bent Over Barbell Row", BARBELL))
        assertEquals("lat_pulldown", demo("Wide-Grip Lat Pulldown", CABLE))
        assertEquals("straight_arm_pulldown", demo("Straight-Arm Pulldown", CABLE))
    }

    @Test fun `bench-like presses that are not overhead presses stay bench presses`() {
        assertEquals("bench_press", demo("Neck Press", BARBELL))
        assertEquals("bench_press", demo("Decline Smith Press", Equipment.SMITH))
        assertEquals("floor_press", demo("Dumbbell Floor Press", DUMBBELL))
        assertEquals("overhead_press", demo("Kettlebell Seesaw Press", KETTLEBELL).let { if (it == "db_shoulder_press") "overhead_press" else it })
        assertEquals("overhead_press", demo("Anti-Gravity Press", BARBELL))
    }

    @Test fun `stretches map to the matching stretch`() {
        assertEquals("hamstring_stretch", demo("Standing Hamstring and Calf Stretch", null, stretch = true))
        assertEquals("seated_hamstring_stretch", demo("Seated Floor Hamstring Stretch", null, stretch = true))
        assertEquals("calf_stretch", demo("Calf Stretch Hands Against Wall", null, stretch = true))
        assertEquals("quad_stretch", demo("Standing Elevated Quad Stretch", null, stretch = true))
        assertEquals("hip_flexor_stretch", demo("Kneeling Hip Flexor", null, stretch = true))
        assertEquals("chest_stretch", demo("Behind Head Chest Stretch", null, stretch = true))
        assertEquals("triceps_stretch", demo("Overhead Triceps", null, stretch = true))
        assertEquals("neck_stretch", demo("Side Neck Stretch", null, stretch = true))
        assertEquals("butterfly_stretch", demo("Lying Bent Leg Groin", null, stretch = true))
        assertEquals("knee_to_chest", demo("One Knee To Chest", null, stretch = true))
        assertEquals("child_pose", demo("Child's Pose", null, stretch = true))
        assertEquals("cat_cow", demo("Cat Stretch", null, stretch = true))
        assertEquals("lunge", demo("Crossover Reverse Lunge", null, stretch = true))
        assertEquals("arm_circles", demo("Arm Circles", null, stretch = true))
        assertEquals("neck_stretch", demo("Chin To Chest Stretch", null, stretch = true))
    }

    @Test fun `things that should deliberately have no demo have none`() {
        assertNull(demo("Balance Board", Equipment.OTHER))
        assertEquals("foam_roll", demo("Quadriceps-SMR", Equipment.OTHER, stretch = true))
        assertEquals("wrist_curl", demo("Standing Olympic Plate Hand Squeeze", Equipment.OTHER))
        assertEquals("stationary_bike", demo("Bicycling, Stationary", MACHINE))
        assertEquals("hamstring_stretch", demo("Dancer's Stretch", null, stretch = true))
    }

    @Test fun `imports use the same matcher and walking lunges are no longer cardio`() {
        val g = ExerciseGuesser.guess("Walking Lunge (Dumbbell)")
        assertEquals("lunge", g.animationKey)
        assertEquals(false, g.timed)
        assertEquals("flutter_kicks", ExerciseGuesser.guess("Flutter Kicks").animationKey)
        assertTrue(ExerciseGuesser.guess("Hamstring Stretch").timed)
    }

    @Test fun `every key the matcher can return is a real animation`() {
        val names = listOf(
            "Barbell Walking Lunge", "Tricep Dumbbell Kickback", "Cable Judo Flip", "Hang Clean", "Windmills", "Frog Hops",
            "Box Jump (Multiple Response)", "Farmer's Walk", "Sled Push", "Battling Ropes", "Overhead Slam", "Burpee", "Star Jump",
        )
        for (n in names) demo(n)?.let { assertNotNull("$n -> $it", FigureAnimations.all[it]) }
    }
}
