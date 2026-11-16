package com.naryzach.ironlog.ui.figure

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.io.AnimationMatcher
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

enum class DemoOrientation(val label: String) {
    STANDING("Standing"),
    SEATED("Seated"),
    LYING_SUPINE("Lying (on back)"),
    INCLINE("Incline"),
    BENT_OVER("Hinged / Bent-over"),
    LYING_PRONE("Prone / Push-up"),
    KNEELING("Kneeling / All fours"),
    HANGING_SUPPORT("Hanging / Support"),
    SIDE_LYING("Side / Lateral"),
}

enum class DemoMovement(val label: String) {
    PRESS("Press / Push"),
    ROW_PULL("Row / Pull"),
    FLY_RAISE("Fly / Raise / Abduction"),
    CURL("Curl"),
    EXTENSION("Extension / Kickback"),
    SQUAT("Squat / Lunge / Step"),
    HINGE_DEADLIFT("Hinge / Deadlift / Thrust"),
    CALF("Calf / Ankle Raise"),
    CORE("Core / Crunch / Hold"),
    TWIST_CHOP("Rotation / Chop / Carry"),
    OLYMPIC_POWER("Olympic / Kettlebell"),
    CARDIO("Cardio / Jumps / Conditioning"),
    STRETCH("Stretch / Mobility"),
}

enum class DemoWeight(val label: String) {
    BARBELL("Barbell / EZ / Smith"),
    DUMBBELL("Dumbbell(s)"),
    KETTLEBELL("Kettlebell"),
    CABLE("Cable / Pulley"),
    MACHINE_LOAD("Machine / Sled"),
    BODYWEIGHT("Bodyweight"),
    BAND_BALL_OTHER("Band / Ball / Roller"),
}

enum class DemoSetup(val label: String) {
    FLOOR_FREE("Free / Floor"),
    FLAT_BENCH("Flat Bench"),
    INCLINE_BENCH("Incline Bench"),
    PREACHER_PAD("Preacher / Hyper Pad"),
    BOX_STEP("Box / Step"),
    PULL_DIP_BAR("Pull-up / Dip Bar"),
    CABLE_HIGH("High Pulley"),
    CABLE_LOW("Low / Mid Pulley"),
    RACK_SMITH("Smith Rails / Rack"),
    MACHINE_FRAME("Machine Frame / Seat"),
    CARDIO_UNIT("Cardio Unit / Wall"),
}

@Serializable
data class DemoBuildSpec(
    val orientation: DemoOrientation = DemoOrientation.STANDING,
    val movement: DemoMovement = DemoMovement.PRESS,
    val weight: DemoWeight = DemoWeight.BARBELL,
    val setup: DemoSetup = DemoSetup.FLOOR_FREE,
    val unilateral: Boolean = false,
    val preferredView: FigureView = FigureView.SIDE,
    /** Selected built-in base key, or "custom_dynamic" to synthesize directly from options. */
    val variationKey: String? = null,
) {
    fun encode(): String = DemoBuilder.json.encodeToString(serializer(), this)

    companion object {
        fun decode(raw: String?): DemoBuildSpec? =
            raw?.takeIf { it.isNotBlank() }?.let { runCatching { DemoBuilder.json.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

data class DemoCatalogEntry(
    val key: String,
    val title: String,
    val spec: DemoBuildSpec,
)

data class DemoVariationOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val keyForCompat: String?,
    val isCustomDynamic: Boolean = false,
)

/**
 * Analyzed catalog of every built-in movement demo plus dynamic synthesis so users can configure
 * orientation, movement, implement/weight, bench/machine setup, and unilateral/view instead of
 * picking from one flat list.
 */
object DemoBuilder {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    const val DYNAMIC_VARIATION_ID = "__dynamic__"

    private fun entry(
        key: String,
        title: String,
        orientation: DemoOrientation,
        movement: DemoMovement,
        weight: DemoWeight,
        setup: DemoSetup,
        unilateral: Boolean = false,
        view: FigureView = FigureAnimations.get(key)?.view ?: FigureView.SIDE,
    ) = DemoCatalogEntry(
        key = key,
        title = title,
        spec = DemoBuildSpec(orientation, movement, weight, setup, unilateral, view, key),
    )

    val catalog: List<DemoCatalogEntry> = listOf(
        // Arms & forearms
        entry("biceps_curl", "Dumbbell Biceps Curl", DemoOrientation.STANDING, DemoMovement.CURL, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("barbell_curl", "Barbell / EZ-Bar Curl", DemoOrientation.STANDING, DemoMovement.CURL, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("preacher_curl", "Preacher Curl", DemoOrientation.SEATED, DemoMovement.CURL, DemoWeight.BARBELL, DemoSetup.PREACHER_PAD),
        entry("wrist_curl", "Seated Wrist Curl", DemoOrientation.SEATED, DemoMovement.CURL, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH),

        // Core
        entry("machine_crunch", "Machine Crunch", DemoOrientation.SEATED, DemoMovement.CORE, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("crunch", "Floor Crunch", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("sit_up", "Sit-Up", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("bicycle_crunch", "Bicycle Crunch", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("lying_leg_raise", "Lying Leg Raise", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("flutter_kicks", "Flutter / Scissor Kicks", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("v_up", "V-Up / Jackknife", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("dead_bug", "Dead Bug", DemoOrientation.LYING_SUPINE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("leg_raise", "Hanging Straight-Leg Raise", DemoOrientation.HANGING_SUPPORT, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.PULL_DIP_BAR),
        entry("knee_raise", "Hanging Knee Raise", DemoOrientation.HANGING_SUPPORT, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.PULL_DIP_BAR),
        entry("ab_rollout", "Ab Wheel Rollout", DemoOrientation.KNEELING, DemoMovement.CORE, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE),
        entry("plank", "Front Plank", DemoOrientation.LYING_PRONE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("side_plank", "Side Plank", DemoOrientation.SIDE_LYING, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true, view = FigureView.FRONT),
        entry("mountain_climber", "Mountain Climber", DemoOrientation.LYING_PRONE, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("superman", "Superman Hold / Raise", DemoOrientation.LYING_PRONE, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("bird_dog", "Bird Dog", DemoOrientation.KNEELING, DemoMovement.CORE, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("russian_twist", "Russian Twist", DemoOrientation.SEATED, DemoMovement.TWIST_CHOP, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("woodchop", "Cable Woodchop", DemoOrientation.STANDING, DemoMovement.TWIST_CHOP, DemoWeight.CABLE, DemoSetup.CABLE_HIGH, unilateral = true, view = FigureView.FRONT),
        entry("pallof_press", "Pallof Press", DemoOrientation.STANDING, DemoMovement.TWIST_CHOP, DemoWeight.CABLE, DemoSetup.CABLE_LOW),

        // Legs: squats, lunges, machines
        entry("squat", "Barbell Back Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BARBELL, DemoSetup.RACK_SMITH),
        entry("front_squat", "Barbell Front Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BARBELL, DemoSetup.RACK_SMITH),
        entry("smith_squat", "Smith Machine Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BARBELL, DemoSetup.RACK_SMITH),
        entry("goblet_squat", "Goblet / Dumbbell Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("bodyweight_squat", "Bodyweight Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("lunge", "Dumbbell Lunge", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("barbell_lunge", "Barbell Lunge", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("side_lunge", "Side / Cossack Lunge", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true, view = FigureView.FRONT),
        entry("split_squat", "Bulgarian Split Squat", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH, unilateral = true),
        entry("step_up", "Box Step-Up", DemoOrientation.STANDING, DemoMovement.SQUAT, DemoWeight.DUMBBELL, DemoSetup.BOX_STEP, unilateral = true),
        entry("leg_press", "45° Leg Press", DemoOrientation.INCLINE, DemoMovement.SQUAT, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("seated_leg_press", "Seated Leg Press", DemoOrientation.SEATED, DemoMovement.SQUAT, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("hack_squat", "Hack Squat", DemoOrientation.INCLINE, DemoMovement.SQUAT, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("leg_extension", "Leg Extension", DemoOrientation.SEATED, DemoMovement.EXTENSION, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("leg_curl", "Lying Leg Curl", DemoOrientation.LYING_PRONE, DemoMovement.CURL, DemoWeight.MACHINE_LOAD, DemoSetup.FLAT_BENCH),
        entry("seated_leg_curl", "Seated Leg Curl", DemoOrientation.SEATED, DemoMovement.CURL, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),

        // Legs: hinges, glutes, calves
        entry("deadlift", "Barbell Deadlift", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("sumo_deadlift", "Sumo Deadlift", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("rdl", "Barbell Romanian Deadlift", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("db_rdl", "Dumbbell Romanian Deadlift", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("good_morning", "Good Morning", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("hip_thrust", "Barbell Hip Thrust", DemoOrientation.LYING_SUPINE, DemoMovement.HINGE_DEADLIFT, DemoWeight.BARBELL, DemoSetup.FLAT_BENCH),
        entry("glute_bridge", "Floor Glute Bridge", DemoOrientation.LYING_SUPINE, DemoMovement.HINGE_DEADLIFT, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("glute_kickback", "All-Fours Glute Kickback", DemoOrientation.KNEELING, DemoMovement.EXTENSION, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("hip_abduction", "Seated Hip Abduction", DemoOrientation.SEATED, DemoMovement.FLY_RAISE, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME, view = FigureView.FRONT),
        entry("hip_adduction", "Seated Hip Adduction", DemoOrientation.SEATED, DemoMovement.FLY_RAISE, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME, view = FigureView.FRONT),
        entry("seated_calf_raise", "Seated Calf Raise", DemoOrientation.SEATED, DemoMovement.CALF, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("calf_raise", "Standing Calf Raise", DemoOrientation.STANDING, DemoMovement.CALF, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("barbell_calf_raise", "Barbell Calf Raise", DemoOrientation.STANDING, DemoMovement.CALF, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("calf_press", "Leg Press Calf Raise", DemoOrientation.INCLINE, DemoMovement.CALF, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),

        // Pull / back
        entry("bent_row", "Barbell Bent-Over Row", DemoOrientation.BENT_OVER, DemoMovement.ROW_PULL, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("db_bent_row", "Dumbbell Bent-Over Row", DemoOrientation.BENT_OVER, DemoMovement.ROW_PULL, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("one_arm_row", "One-Arm Dumbbell Bench Row", DemoOrientation.BENT_OVER, DemoMovement.ROW_PULL, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH, unilateral = true),
        entry("seated_row", "Seated Cable Row", DemoOrientation.SEATED, DemoMovement.ROW_PULL, DemoWeight.CABLE, DemoSetup.CABLE_LOW),
        entry("inverted_row", "Inverted Body Row", DemoOrientation.HANGING_SUPPORT, DemoMovement.ROW_PULL, DemoWeight.BODYWEIGHT, DemoSetup.PULL_DIP_BAR),
        entry("machine_row", "Machine / Chest-Supported Row", DemoOrientation.SEATED, DemoMovement.ROW_PULL, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("pull_up", "Pull-Up / Chin-Up", DemoOrientation.HANGING_SUPPORT, DemoMovement.ROW_PULL, DemoWeight.BODYWEIGHT, DemoSetup.PULL_DIP_BAR),
        entry("lat_pulldown", "Lat Pulldown", DemoOrientation.SEATED, DemoMovement.ROW_PULL, DemoWeight.CABLE, DemoSetup.CABLE_HIGH),
        entry("straight_arm_pulldown", "Straight-Arm Pulldown", DemoOrientation.STANDING, DemoMovement.ROW_PULL, DemoWeight.CABLE, DemoSetup.CABLE_HIGH),
        entry("face_pull", "Cable Face Pull", DemoOrientation.STANDING, DemoMovement.ROW_PULL, DemoWeight.CABLE, DemoSetup.CABLE_HIGH),
        entry("shrug", "Barbell Shrug", DemoOrientation.STANDING, DemoMovement.ROW_PULL, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("db_shrug", "Dumbbell Shrug", DemoOrientation.STANDING, DemoMovement.ROW_PULL, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("upright_row", "Upright Row", DemoOrientation.STANDING, DemoMovement.ROW_PULL, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("back_extension", "Back Extension / Hyperextension", DemoOrientation.BENT_OVER, DemoMovement.HINGE_DEADLIFT, DemoWeight.BODYWEIGHT, DemoSetup.PREACHER_PAD),
        entry("reverse_fly", "Bent-Over Reverse Fly", DemoOrientation.BENT_OVER, DemoMovement.FLY_RAISE, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),

        // Push: chest, shoulders, triceps
        entry("bench_press", "Barbell Bench Press", DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.FLAT_BENCH),
        entry("db_bench_press", "Dumbbell Bench Press", DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH),
        entry("smith_bench_press", "Smith Bench Press", DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.RACK_SMITH),
        entry("floor_press", "Barbell Floor Press", DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("incline_press", "Incline Barbell Press", DemoOrientation.INCLINE, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.INCLINE_BENCH),
        entry("db_incline_press", "Incline Dumbbell Press", DemoOrientation.INCLINE, DemoMovement.PRESS, DemoWeight.DUMBBELL, DemoSetup.INCLINE_BENCH),
        entry("machine_chest_press", "Machine Chest Press", DemoOrientation.SEATED, DemoMovement.PRESS, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("fly_lying", "Lying Dumbbell Fly", DemoOrientation.LYING_SUPINE, DemoMovement.FLY_RAISE, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH),
        entry("pullover", "Dumbbell / Barbell Pullover", DemoOrientation.LYING_SUPINE, DemoMovement.ROW_PULL, DemoWeight.BARBELL, DemoSetup.FLAT_BENCH),
        entry("fly_front", "Cable Crossover / Standing Fly", DemoOrientation.STANDING, DemoMovement.FLY_RAISE, DemoWeight.CABLE, DemoSetup.CABLE_HIGH, view = FigureView.FRONT),
        entry("pec_deck", "Pec Deck / Machine Fly", DemoOrientation.SEATED, DemoMovement.FLY_RAISE, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME, view = FigureView.FRONT),
        entry("push_up", "Push-Up", DemoOrientation.LYING_PRONE, DemoMovement.PRESS, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("dip", "Parallel Bar Dip", DemoOrientation.HANGING_SUPPORT, DemoMovement.PRESS, DemoWeight.BODYWEIGHT, DemoSetup.PULL_DIP_BAR),
        entry("bench_dip", "Bench Dip", DemoOrientation.HANGING_SUPPORT, DemoMovement.PRESS, DemoWeight.BODYWEIGHT, DemoSetup.FLAT_BENCH),
        entry("seated_dip_machine", "Seated Dip Machine", DemoOrientation.SEATED, DemoMovement.PRESS, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("overhead_press", "Barbell Overhead Press", DemoOrientation.STANDING, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("db_shoulder_press", "Dumbbell Shoulder Press", DemoOrientation.STANDING, DemoMovement.PRESS, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("arnold_press", "Arnold Press", DemoOrientation.STANDING, DemoMovement.PRESS, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("push_press", "Push Press", DemoOrientation.STANDING, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("machine_shoulder_press", "Machine Shoulder Press", DemoOrientation.SEATED, DemoMovement.PRESS, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("lateral_raise", "Lateral Raise", DemoOrientation.STANDING, DemoMovement.FLY_RAISE, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("front_raise", "Front Raise", DemoOrientation.STANDING, DemoMovement.FLY_RAISE, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("skull_crusher", "Lying Triceps Extension / Skull Crusher", DemoOrientation.LYING_SUPINE, DemoMovement.EXTENSION, DemoWeight.BARBELL, DemoSetup.FLAT_BENCH),
        entry("overhead_tri_ext", "Overhead Triceps Extension", DemoOrientation.STANDING, DemoMovement.EXTENSION, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE),
        entry("triceps_pushdown", "Cable Triceps Pushdown", DemoOrientation.STANDING, DemoMovement.EXTENSION, DemoWeight.CABLE, DemoSetup.CABLE_HIGH),
        entry("triceps_kickback", "Triceps Kickback", DemoOrientation.BENT_OVER, DemoMovement.EXTENSION, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, unilateral = true),

        // Olympic, KB, carries & conditioning
        entry("clean", "Barbell Clean", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("clean_and_jerk", "Clean & Jerk", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("snatch", "Barbell Snatch", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("high_pull", "High Pull", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("thruster", "Barbell Thruster", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BARBELL, DemoSetup.FLOOR_FREE),
        entry("kb_swing", "Kettlebell Swing", DemoOrientation.BENT_OVER, DemoMovement.OLYMPIC_POWER, DemoWeight.KETTLEBELL, DemoSetup.FLOOR_FREE),
        entry("kb_clean", "Kettlebell Clean", DemoOrientation.BENT_OVER, DemoMovement.OLYMPIC_POWER, DemoWeight.KETTLEBELL, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("kb_snatch", "Kettlebell Snatch", DemoOrientation.BENT_OVER, DemoMovement.OLYMPIC_POWER, DemoWeight.KETTLEBELL, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("carry", "Farmer / Suitcase Carry", DemoOrientation.STANDING, DemoMovement.TWIST_CHOP, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("windmill", "Kettlebell / Dumbbell Windmill", DemoOrientation.STANDING, DemoMovement.TWIST_CHOP, DemoWeight.DUMBBELL, DemoSetup.FLOOR_FREE, unilateral = true, view = FigureView.FRONT),
        entry("jump_squat", "Jump Squat", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("high_knees", "Running / High Knees", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("box_jump", "Box Jump", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.BOX_STEP),
        entry("broad_jump", "Broad Jump", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("jumping_jack", "Jumping Jack", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("star_jump", "Star Jump", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("lateral_hop", "Lateral Hop", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("burpee", "Burpee", DemoOrientation.LYING_PRONE, DemoMovement.CARDIO, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("sled_push", "Sled / Prowler Push", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.MACHINE_LOAD, DemoSetup.MACHINE_FRAME),
        entry("battle_ropes", "Battle Ropes", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BAND_BALL_OTHER, DemoSetup.CABLE_LOW),
        entry("slam", "Med Ball Slam", DemoOrientation.STANDING, DemoMovement.OLYMPIC_POWER, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE),
        entry("chest_pass", "Med Ball Chest Pass", DemoOrientation.STANDING, DemoMovement.PRESS, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE),
        entry("treadmill", "Treadmill Run", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.MACHINE_LOAD, DemoSetup.CARDIO_UNIT),
        entry("stationary_bike", "Stationary Bike", DemoOrientation.SEATED, DemoMovement.CARDIO, DemoWeight.MACHINE_LOAD, DemoSetup.CARDIO_UNIT),
        entry("rowing_machine", "Rowing Machine", DemoOrientation.SEATED, DemoMovement.CARDIO, DemoWeight.MACHINE_LOAD, DemoSetup.CARDIO_UNIT),
        entry("jump_rope", "Jump Rope", DemoOrientation.STANDING, DemoMovement.CARDIO, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),

        // Stretches & mobility
        entry("hamstring_stretch", "Standing Hamstring Stretch", DemoOrientation.BENT_OVER, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("seated_hamstring_stretch", "Seated Hamstring Stretch", DemoOrientation.SEATED, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("quad_stretch", "Standing Quad Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("hip_flexor_stretch", "Kneeling Hip Flexor Stretch", DemoOrientation.KNEELING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("calf_stretch", "Wall Calf Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.CARDIO_UNIT),
        entry("chest_stretch", "Doorway Chest Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.CARDIO_UNIT, view = FigureView.FRONT),
        entry("shoulder_stretch", "Cross-Body Shoulder Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("triceps_stretch", "Overhead Triceps Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("neck_stretch", "Neck Tilt Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("side_bend_stretch", "Side Bend Stretch", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("butterfly_stretch", "Seated Butterfly Stretch", DemoOrientation.SEATED, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("child_pose", "Child's Pose", DemoOrientation.KNEELING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("cat_cow", "Cat-Cow Mobility", DemoOrientation.KNEELING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE),
        entry("knee_to_chest", "Supine Knee-to-Chest", DemoOrientation.LYING_SUPINE, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, unilateral = true),
        entry("arm_circles", "Arm Circles", DemoOrientation.STANDING, DemoMovement.STRETCH, DemoWeight.BODYWEIGHT, DemoSetup.FLOOR_FREE, view = FigureView.FRONT),
        entry("foam_roll", "Foam Roll", DemoOrientation.LYING_SUPINE, DemoMovement.STRETCH, DemoWeight.BAND_BALL_OTHER, DemoSetup.FLOOR_FREE),
    )

    val byKey: Map<String, DemoCatalogEntry> = catalog.associateBy { it.key }

    fun specForKey(key: String?): DemoBuildSpec? = key?.let { byKey[it]?.spec }

    /**
     * Analyzes an existing exercise (saved [demoSpec], [animationKey], or name + equipment + muscles) to
     * pre-populate the Demo Builder with its structured settings.
     */
    fun specForExercise(ex: ExerciseEntity): DemoBuildSpec {
        DemoBuildSpec.decode(ex.demoSpec)?.let { return it }
        byKey[ex.animationKey]?.spec?.let { return it }
        val guessedKey = AnimationMatcher.animationFor(
            ex.name,
            ex.equipment,
            ex.primaryMuscles,
            stretch = "stretch" in ex.name.lowercase(),
        )
        byKey[guessedKey]?.spec?.let { return it }
        val inferredWeight = when (ex.equipment) {
            Equipment.BARBELL, Equipment.EZ_BAR, Equipment.TRAP_BAR, Equipment.SMITH -> DemoWeight.BARBELL
            Equipment.DUMBBELL -> DemoWeight.DUMBBELL
            Equipment.KETTLEBELL -> DemoWeight.KETTLEBELL
            Equipment.CABLE -> DemoWeight.CABLE
            Equipment.MACHINE, Equipment.PLATE_LOADED -> DemoWeight.MACHINE_LOAD
            Equipment.BODYWEIGHT -> DemoWeight.BODYWEIGHT
            Equipment.BAND, Equipment.OTHER -> DemoWeight.BAND_BALL_OTHER
        }
        val inferredSetup = when (ex.equipment) {
            Equipment.SMITH -> DemoSetup.RACK_SMITH
            Equipment.MACHINE, Equipment.PLATE_LOADED -> DemoSetup.MACHINE_FRAME
            Equipment.CABLE -> DemoSetup.CABLE_HIGH
            else -> DemoSetup.FLOOR_FREE
        }
        return DemoBuildSpec(weight = inferredWeight, setup = inferredSetup)
    }

    /** Ranks catalog matches for [spec] and includes the synthesized dynamic option first when options differ. */
    fun variationOptions(spec: DemoBuildSpec): List<DemoVariationOption> {
        val ranked = catalog
            .map { entry -> entry to scoreMatch(entry.spec, spec) }
            .sortedByDescending { it.second }
        val exact = ranked.firstOrNull { (e, _) ->
            e.spec.orientation == spec.orientation &&
                e.spec.movement == spec.movement &&
                e.spec.weight == spec.weight &&
                e.spec.setup == spec.setup &&
                e.spec.unilateral == spec.unilateral
        }?.first
        val topMatches = ranked.take(4).map { (e, _) ->
            DemoVariationOption(
                id = e.key,
                title = e.title,
                subtitle = "${e.spec.orientation.label} · ${e.spec.weight.label}",
                keyForCompat = e.key,
                isCustomDynamic = false,
            )
        }
        if (exact != null) return topMatches
        val baseEntry = findClosestBase(spec)
        val dynamicOpt = DemoVariationOption(
            id = DYNAMIC_VARIATION_ID,
            title = buildDynamicTitle(spec, baseEntry),
            subtitle = "Built from your selected options",
            keyForCompat = baseEntry?.key,
            isCustomDynamic = true,
        )
        return (listOf(dynamicOpt) + topMatches).distinctBy { it.id }.take(5)
    }

    /** Resolves one or both views (Side / Front) for an exercise, applying dynamic builder tweaks when set. */
    fun resolveAnims(exercise: ExerciseEntity): List<FigureAnim> {
        val spec = DemoBuildSpec.decode(exercise.demoSpec)
        if (spec == null) {
            return FigureAnimations.variants.filter { it.key == exercise.animationKey }
        }
        return buildAnimsForSpec(spec, fallbackKey = exercise.animationKey)
    }

    fun buildAnimsForSpec(spec: DemoBuildSpec, fallbackKey: String? = null): List<FigureAnim> {
        val targetKey = spec.variationKey?.takeIf { it != DYNAMIC_VARIATION_ID }
        if (targetKey != null) {
            val catalogSpec = byKey[targetKey]?.spec
            val baseVariants = FigureAnimations.variants.filter { it.key == targetKey }
            if (baseVariants.isNotEmpty() && catalogSpec != null &&
                catalogSpec.orientation == spec.orientation &&
                catalogSpec.weight == spec.weight &&
                catalogSpec.setup == spec.setup &&
                catalogSpec.unilateral == spec.unilateral
            ) {
                return baseVariants.sortedBy { if (it.view == spec.preferredView) 0 else 1 }
            }
            if (baseVariants.isNotEmpty()) {
                return baseVariants.map { adaptVariant(it, spec) }
                    .sortedBy { if (it.view == spec.preferredView) 0 else 1 }
            }
        }
        val base = findClosestBase(spec)
            ?: fallbackKey?.let { byKey[it] }
            ?: catalog.first()
        val variants = FigureAnimations.variants.filter { it.key == base.key }
        return variants.map { adaptVariant(it, spec) }
            .sortedBy { if (it.view == spec.preferredView) 0 else 1 }
    }

    /** Best `animationKey` to store alongside [spec] so thumbnails & fallback lookups still recognize the move. */
    fun compatKey(spec: DemoBuildSpec): String? {
        val v = spec.variationKey
        if (v != null && v != DYNAMIC_VARIATION_ID && FigureAnimations.get(v) != null) return v
        return findClosestBase(spec)?.key
    }

    private fun buildDynamicTitle(spec: DemoBuildSpec, base: DemoCatalogEntry?): String {
        val prefix = listOfNotNull(
            if (spec.unilateral) "Single-Arm" else null,
            spec.orientation.label.substringBefore(" ("),
            spec.weight.label.substringBefore(" /"),
        ).joinToString(" ")
        val move = base?.title ?: spec.movement.label.substringBefore(" /")
        return "$prefix · $move"
    }

    private fun scoreMatch(candidate: DemoBuildSpec, target: DemoBuildSpec): Int {
        var s = 0
        if (candidate.movement == target.movement) s += 40
        if (candidate.orientation == target.orientation) s += 24
        if (candidate.weight == target.weight) s += 16
        if (candidate.setup == target.setup) s += 10
        if (candidate.unilateral == target.unilateral) s += 4
        return s
    }

    private fun findClosestBase(spec: DemoBuildSpec): DemoCatalogEntry? =
        catalog.maxByOrNull { scoreMatch(it.spec, spec) }

    private fun adaptVariant(base: FigureAnim, spec: DemoBuildSpec): FigureAnim {
        var poses = base.poses
        var props = base.props
        var seatedFront = base.seatedFront
        val front = base.view == FigureView.FRONT
        var forwardShare = base.forwardShare

        // 1. Adapt standing upper-body moves to seated posture while keeping arm geometry intact.
        val firstPose = poses.firstOrNull()
        val isStandingUpper = firstPose != null &&
            abs(firstPose.pelvis.y - standingPelvis.y) < 3f &&
            abs(firstPose.trunk) < 12f &&
            abs(firstPose.footL.y - 86f) < 2f &&
            abs(firstPose.handL.y - firstPose.pelvis.y) < 32f
        if (spec.orientation == DemoOrientation.SEATED && isStandingUpper && !base.seatedFront) {
            if (front) {
                val targetPelvis = p(50, 64)
                val dy = targetPelvis.y - firstPose!!.pelvis.y
                poses = poses.map { pose ->
                    val d = targetPelvis - pose.pelvis
                    pose.copy(
                        pelvis = targetPelvis,
                        footL = p(43, 86),
                        footR = p(57, 86),
                        kneeL = null,
                        kneeR = null,
                        handL = pose.handL + d,
                        handR = pose.handR + d,
                        elbowL = pose.elbowL?.let { it + d },
                        elbowR = pose.elbowR?.let { it + d },
                    )
                }
                seatedFront = true
                props = stripSeatBenchProps(props) + line(p(36, 70), p(64, 70), 3.6)
                if (abs(dy) > 1000f) forwardShare = base.forwardShare // no-op keep compiler happy
            } else {
                val targetPelvis = p(42, 68)
                poses = poses.map { pose ->
                    val d = targetPelvis - pose.pelvis
                    pose.copy(
                        pelvis = targetPelvis,
                        footL = p(60, 86),
                        footR = p(60, 86),
                        toeL = null,
                        toeR = null,
                        handL = pose.handL + d,
                        handR = pose.handR + d,
                        elbowL = pose.elbowL?.let { it + d },
                        elbowR = pose.elbowR?.let { it + d },
                    )
                }
                props = stripSeatBenchProps(props) + listOf(
                    line(p(30, 73.5), p(52, 73.5), 4.2),
                    line(p(40, 74), p(40, 89), 2.2),
                )
            }
        }

        // 2. Adapt bench/rails scenery cleanly.
        props = adaptSetupProps(props, spec, front)

        // 3. Adapt implement/weight props without invalidating pose reach.
        props = adaptWeightProps(props, spec, front, isShoulderBarMove(base.key))

        // 4. Adapt unilateral resting hand when supported cleanly in front view or upper-body dumbbell/cable moves.
        if (spec.unilateral && poses.size >= 2 && canMakeUnilateral(spec)) {
            if (front) {
                val restHand = p(59.5f, poses[0].pelvis.y + 3f)
                val restElbow = p(59f, poses[0].pelvis.y - 9.5f)
                poses = poses.map { pose ->
                    pose.copy(
                        handR = restHand,
                        elbowR = if (pose.elbowR != null) restElbow else null,
                    )
                }
            }
        }

        return base.copy(
            poses = poses,
            props = props,
            seatedFront = seatedFront,
            forwardShare = forwardShare,
        )
    }

    private fun isShoulderBarMove(key: String): Boolean =
        key in setOf("squat", "front_squat", "smith_squat", "barbell_lunge", "good_morning", "barbell_calf_raise")

    private fun canMakeUnilateral(spec: DemoBuildSpec): Boolean =
        spec.weight in setOf(DemoWeight.DUMBBELL, DemoWeight.KETTLEBELL, DemoWeight.CABLE, DemoWeight.BODYWEIGHT) &&
            spec.movement in setOf(DemoMovement.PRESS, DemoMovement.ROW_PULL, DemoMovement.FLY_RAISE, DemoMovement.CURL, DemoMovement.EXTENSION)

    private fun stripSeatBenchProps(props: List<Prop>): List<Prop> =
        props.filterNot { it is Prop.Line || it is Prop.Circle }

    private fun stripImplementProps(props: List<Prop>): List<Prop> =
        props.filterNot {
            it is Prop.PlateAtHands || it is Prop.PlateAt || it is Prop.Dumbbells || it is Prop.Dumbbell ||
                it is Prop.Kettlebell || it is Prop.KettlebellHeld || it is Prop.GobletBell ||
                it is Prop.BarFront || it is Prop.HandBar || it is Prop.Ball ||
                it is Prop.Cable || it is Prop.Band || it is Prop.BandBetweenHands
        }

    private fun adaptSetupProps(props: List<Prop>, spec: DemoBuildSpec, front: Boolean): List<Prop> {
        var result = props
        when (spec.setup) {
            DemoSetup.FLAT_BENCH -> {
                val hasHorizontalBench = result.any { it is Prop.Line && abs(it.a.y - it.b.y) < 1f && it.a.y in 68f..78f }
                if (!hasHorizontalBench && spec.orientation == DemoOrientation.LYING_SUPINE) {
                    result = bench + result
                }
            }
            DemoSetup.FLOOR_FREE -> {
                if (spec.orientation == DemoOrientation.LYING_SUPINE) {
                    result = result.filterNot { it in bench }
                }
            }
            DemoSetup.RACK_SMITH -> {
                if (!front && result.none { it is Prop.Line && abs(it.a.x - it.b.x) < 1f && (it.b.y - it.a.y) > 55f }) {
                    val x = if (spec.orientation == DemoOrientation.LYING_SUPINE) 28f else 50f
                    result = result + listOf(
                        line(p(x, 18), p(x, 89), 2.4, Role.PROP_SOFT),
                        line(p(x - 5, 18), p(x + 5, 18), 2.8, Role.PROP_SOFT),
                    )
                }
            }
            else -> {}
        }
        return result
    }

    private fun adaptWeightProps(
        props: List<Prop>,
        spec: DemoBuildSpec,
        front: Boolean,
        shoulderLoaded: Boolean,
    ): List<Prop> {
        val baseNonWeight = stripImplementProps(props)
        val anchorHigh = if (front) p(50, 3) else p(82, 8)
        val anchorLow = if (front) p(50, 86) else p(86, 82)
        val pulley = when (spec.setup) {
            DemoSetup.CABLE_HIGH -> anchorHigh
            DemoSetup.CABLE_LOW -> anchorLow
            else -> if (spec.movement == DemoMovement.EXTENSION && spec.orientation == DemoOrientation.STANDING) anchorHigh else anchorLow
        }
        val weightProps: List<Prop> = when (spec.weight) {
            DemoWeight.BARBELL -> when {
                shoulderLoaded && front -> listOf(Prop.BarFront(anchor = Prop.BarAnchor.SHOULDERS))
                shoulderLoaded -> listOf(Prop.PlateAt(Prop.Anchor.SHOULDER, -1.5f, -1f))
                front -> listOf(Prop.BarFront())
                else -> listOf(Prop.PlateAtHands())
            }
            DemoWeight.DUMBBELL -> when {
                spec.unilateral -> listOf(Prop.Dumbbell(front = front))
                else -> listOf(Prop.Dumbbells(front = front))
            }
            DemoWeight.KETTLEBELL -> listOf(if (front) Prop.KettlebellHeld() else Prop.Kettlebell)
            DemoWeight.CABLE -> listOf(Prop.Cable(pulley, if (front && !spec.unilateral) pulley else null))
            DemoWeight.BODYWEIGHT -> emptyList()
            DemoWeight.MACHINE_LOAD -> props.filterNot { it in baseNonWeight }.ifEmpty {
                if (front) listOf(Prop.BarFront()) else listOf(Prop.PlateAtHands(4.5f))
            }
            DemoWeight.BAND_BALL_OTHER -> listOf(if (front) Prop.BandBetweenHands else Prop.Ball())
        }
        return baseNonWeight + weightProps
    }
}
