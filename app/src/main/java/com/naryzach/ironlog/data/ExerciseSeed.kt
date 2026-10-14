package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.Equipment.BARBELL
import com.naryzach.ironlog.data.Equipment.BODYWEIGHT
import com.naryzach.ironlog.data.Equipment.CABLE
import com.naryzach.ironlog.data.Equipment.DUMBBELL
import com.naryzach.ironlog.data.Equipment.EZ_BAR
import com.naryzach.ironlog.data.Equipment.KETTLEBELL
import com.naryzach.ironlog.data.Equipment.MACHINE
import com.naryzach.ironlog.data.Equipment.SMITH
import com.naryzach.ironlog.data.Equipment.TRAP_BAR
import com.naryzach.ironlog.data.Muscle.ABDUCTORS
import com.naryzach.ironlog.data.Muscle.ABS
import com.naryzach.ironlog.data.Muscle.ADDUCTORS
import com.naryzach.ironlog.data.Muscle.BICEPS
import com.naryzach.ironlog.data.Muscle.CALVES
import com.naryzach.ironlog.data.Muscle.CHEST
import com.naryzach.ironlog.data.Muscle.FOREARMS
import com.naryzach.ironlog.data.Muscle.FRONT_DELTS
import com.naryzach.ironlog.data.Muscle.GLUTES
import com.naryzach.ironlog.data.Muscle.HAMSTRINGS
import com.naryzach.ironlog.data.Muscle.LATS
import com.naryzach.ironlog.data.Muscle.LOWER_BACK
import com.naryzach.ironlog.data.Muscle.OBLIQUES
import com.naryzach.ironlog.data.Muscle.QUADS
import com.naryzach.ironlog.data.Muscle.REAR_DELTS
import com.naryzach.ironlog.data.Muscle.SIDE_DELTS
import com.naryzach.ironlog.data.Muscle.TRAPS
import com.naryzach.ironlog.data.Muscle.TRICEPS
import com.naryzach.ironlog.data.Muscle.UPPER_BACK
import com.naryzach.ironlog.data.db.ExerciseEntity

/** The built-in exercise library. Bump [VERSION] whenever this list changes so installs re-sync. */
object ExerciseSeed {
    /** 2: added the asset library (ExerciseLibrary). Bump again when the library file or the demo-animation mapping changes. */
    const val VERSION = 2

    /** Imported exercises' auto-picked demos were recomputed with the better matcher when upgrading past this version. */
    const val DEMOS_REFRESHED_IN = 2

    private fun ex(
        id: String,
        name: String,
        equipment: Equipment,
        primary: List<Muscle>,
        secondary: List<Muscle>,
        anim: String?,
        steps: String,
        tips: String = "",
        track: TrackType = if (equipment == BODYWEIGHT) TrackType.BODYWEIGHT_REPS else TrackType.WEIGHT_REPS,
    ) = ExerciseEntity(
        id = id,
        name = name,
        equipment = equipment,
        trackType = track,
        primaryMuscles = primary,
        secondaryMuscles = secondary,
        instructions = steps.split("|").joinToString("\n") { it.trim() },
        tips = tips,
        animationKey = anim,
        isBuiltIn = true,
    )

    val all: List<ExerciseEntity> = listOf(
        // ---- Chest -----------------------------------------------------------------------------
        ex("barbell_bench_press", "Barbell Bench Press", BARBELL, listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), "bench_press",
            "Lie on the bench with eyes under the bar, feet flat, shoulder blades pinched together.|Grip just outside shoulder width and unrack the bar over your shoulders.|Lower the bar under control to your mid-chest.|Press up and slightly back until your arms are locked out.",
            "Keep your wrists stacked over your elbows and your glutes on the bench."),
        ex("incline_barbell_bench_press", "Incline Barbell Bench Press", BARBELL, listOf(CHEST, FRONT_DELTS), listOf(TRICEPS), "incline_press",
            "Set the bench to 30-45 degrees and lie back with your eyes under the bar.|Unrack with a shoulder-width-plus grip.|Lower the bar to your upper chest.|Press back up to lockout over your shoulders.",
            "A steeper incline shifts load from the chest onto the front delts."),
        ex("dumbbell_bench_press", "Dumbbell Bench Press", DUMBBELL, listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), "db_bench_press",
            "Sit with the dumbbells on your thighs, then lie back and kick them up to chest level.|Press them up until your arms are straight, palms facing forward.|Lower slowly until your upper arms are just below parallel to the floor.|Press back up.",
            "Log the weight of ONE dumbbell."),
        ex("incline_dumbbell_press", "Incline Dumbbell Press", DUMBBELL, listOf(CHEST, FRONT_DELTS), listOf(TRICEPS), "db_incline_press",
            "Set the bench to 30 degrees and bring the dumbbells to your shoulders.|Press them up and slightly together over your upper chest.|Lower under control until you feel a stretch across the chest.",
            "Log the weight of ONE dumbbell."),
        ex("machine_chest_press", "Machine Chest Press", MACHINE, listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), "bench_press",
            "Adjust the seat so the handles line up with your mid-chest.|Press the handles forward until your arms are almost straight.|Return slowly, keeping tension on the chest.",
            "Keep your back flat against the pad."),
        ex("dumbbell_fly", "Dumbbell Fly", DUMBBELL, listOf(CHEST), listOf(FRONT_DELTS), "fly_lying",
            "Lie on a flat bench holding the dumbbells above your chest, palms facing each other.|With a slight bend in your elbows, open your arms out wide in an arc.|Stop when you feel a deep chest stretch, then squeeze the dumbbells back together.",
            "Use lighter weight than a press - this is a stretch-and-squeeze movement."),
        ex("cable_crossover", "Cable Crossover", CABLE, listOf(CHEST), listOf(FRONT_DELTS), "fly_front",
            "Set both pulleys high and grab a handle in each hand. Step forward into a staggered stance.|With a slight elbow bend, sweep your hands down and together in front of your hips.|Squeeze your chest, then return slowly to the start.",
            "Move the pulleys lower to bias the upper chest."),
        ex("pec_deck", "Pec Deck (Machine Fly)", MACHINE, listOf(CHEST), listOf(FRONT_DELTS), "pec_deck",
            "Adjust the seat so the handles are at chest height.|Press the handles together in front of your chest.|Pause, then open slowly until you feel a stretch.",
            "Keep your shoulder blades pinned back against the pad."),
        ex("push_up", "Push-Up", BODYWEIGHT, listOf(CHEST), listOf(FRONT_DELTS, TRICEPS, ABS), "push_up",
            "Start in a high plank with hands slightly wider than your shoulders.|Brace your abs and glutes so your body forms a straight line.|Lower your chest to just above the floor.|Push back up to full lockout.",
            "Add weight with a plate or backpack - log it as added weight."),
        ex("chest_dip", "Chest Dip", BODYWEIGHT, listOf(CHEST, TRICEPS), listOf(FRONT_DELTS), "dip",
            "Support yourself on parallel bars with straight arms, leaning your torso forward.|Lower until your upper arms are about parallel to the floor.|Press back up to lockout.",
            "Lean forward to emphasise the chest; stay upright to emphasise triceps."),

        // ---- Back ------------------------------------------------------------------------------
        ex("conventional_deadlift", "Deadlift", BARBELL, listOf(GLUTES, HAMSTRINGS, LOWER_BACK), listOf(QUADS, TRAPS, LATS, FOREARMS, UPPER_BACK), "deadlift",
            "Stand with the bar over mid-foot, feet hip width apart.|Hinge down and grip the bar just outside your knees. Chest up, back flat, lats tight.|Push the floor away, keeping the bar against your legs.|Stand tall at the top, then lower with control by hinging at the hips first.",
            "Think 'push the floor away' rather than 'pull the bar up'."),
        ex("trap_bar_deadlift", "Trap Bar Deadlift", TRAP_BAR, listOf(QUADS, GLUTES), listOf(HAMSTRINGS, LOWER_BACK, TRAPS, FOREARMS), "deadlift",
            "Step inside the hex bar and grip the handles. Hips down, chest up.|Drive through your feet to stand tall.|Lower under control back to the floor.",
            "Easier on the lower back than a straight bar for many lifters."),
        ex("barbell_row", "Barbell Row", BARBELL, listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS, LOWER_BACK, FOREARMS), "bent_row",
            "Hinge forward at the hips until your torso is roughly 45 degrees to the floor, bar hanging below your shoulders.|Pull the bar to your lower ribs, driving your elbows back.|Lower slowly until your arms are straight.",
            "Keep your back flat; do not use body English to swing the weight."),
        ex("dumbbell_row", "One-Arm Dumbbell Row", DUMBBELL, listOf(LATS, UPPER_BACK), listOf(REAR_DELTS, BICEPS, FOREARMS), "one_arm_row",
            "Place one hand and knee on a bench, back flat.|Pull the dumbbell toward your hip, leading with the elbow.|Lower until your arm is fully extended and your lat is stretched.",
            "Log the weight of ONE dumbbell."),
        ex("t_bar_row", "T-Bar Row", BARBELL, listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS, LOWER_BACK), "bent_row",
            "Straddle the bar, hinge forward and grip the handle.|Pull the weight to your chest, squeezing the shoulder blades together.|Lower under control.",
            ""),
        ex("seated_cable_row", "Seated Cable Row", CABLE, listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS), "seated_row",
            "Sit tall with your feet braced and knees slightly bent.|Pull the handle to your lower stomach, squeezing your shoulder blades together.|Return slowly until your arms are straight, without rounding your back.",
            "Keep your torso still - the movement comes from the arms and shoulder blades."),
        ex("pull_up", "Pull-Up", BODYWEIGHT, listOf(LATS), listOf(BICEPS, UPPER_BACK, REAR_DELTS, FOREARMS), "pull_up",
            "Hang from the bar with an overhand grip a little wider than your shoulders.|Pull your chest up to the bar by driving your elbows down.|Lower yourself until your arms are fully straight.",
            "Log negative added weight for assisted pull-ups."),
        ex("chin_up", "Chin-Up", BODYWEIGHT, listOf(LATS, BICEPS), listOf(UPPER_BACK, FOREARMS), "pull_up",
            "Hang from the bar with an underhand, shoulder-width grip.|Pull until your chin clears the bar.|Lower under control to a full hang.",
            ""),
        ex("lat_pulldown", "Lat Pulldown", CABLE, listOf(LATS), listOf(BICEPS, UPPER_BACK, REAR_DELTS), "lat_pulldown",
            "Sit with your thighs secured under the pads and grip the bar wider than your shoulders.|Lean back slightly and pull the bar to your upper chest.|Control the bar back up until your arms are straight.",
            "Do not yank with your body - pull with your elbows."),
        ex("back_extension", "Back Extension", BODYWEIGHT, listOf(LOWER_BACK), listOf(GLUTES, HAMSTRINGS), "back_extension",
            "Set the pad just below your hips and cross your arms over your chest.|Lower your torso until you feel a hamstring stretch.|Raise back up until your body forms a straight line - do not hyperextend.",
            "Hold a plate to your chest to make it harder."),
        ex("barbell_shrug", "Barbell Shrug", BARBELL, listOf(TRAPS), listOf(FOREARMS), "shrug",
            "Stand holding the bar in front of your thighs, arms straight.|Shrug your shoulders straight up towards your ears.|Hold for a beat, then lower slowly.",
            "Do not roll your shoulders."),
        ex("dumbbell_shrug", "Dumbbell Shrug", DUMBBELL, listOf(TRAPS), listOf(FOREARMS), "shrug",
            "Stand holding a dumbbell in each hand at your sides.|Shrug your shoulders straight up, then lower slowly.",
            "Log the weight of ONE dumbbell."),
        ex("face_pull", "Face Pull", CABLE, listOf(REAR_DELTS, UPPER_BACK), listOf(TRAPS, SIDE_DELTS), "face_pull",
            "Set a rope at face height and step back so the cable is taut.|Pull the rope toward your face, flaring your elbows out and high.|Squeeze your rear delts, then return slowly.",
            "Great for shoulder health - keep the weight light."),

        // ---- Shoulders -------------------------------------------------------------------------
        ex("overhead_press", "Overhead Press", BARBELL, listOf(FRONT_DELTS, SIDE_DELTS), listOf(TRICEPS, TRAPS, UPPER_BACK), "overhead_press",
            "Stand with the bar resting on your front delts, grip just outside your shoulders.|Squeeze your glutes and brace your abs.|Press the bar straight up, moving your head through once the bar passes your forehead.|Lower back to your shoulders under control.",
            "Do not lean back excessively - keep your ribs down."),
        ex("dumbbell_shoulder_press", "Dumbbell Shoulder Press", DUMBBELL, listOf(FRONT_DELTS, SIDE_DELTS), listOf(TRICEPS, TRAPS), "db_shoulder_press",
            "Sit or stand with the dumbbells at shoulder height.|Press them overhead until your arms are straight.|Lower back to shoulder height.",
            "Log the weight of ONE dumbbell."),
        ex("arnold_press", "Arnold Press", DUMBBELL, listOf(FRONT_DELTS, SIDE_DELTS), listOf(TRICEPS), "arnold_press",
            "Start with the dumbbells in front of your chest, palms facing you.|Rotate your palms outward as you press overhead.|Reverse the rotation as you lower.",
            "Log the weight of ONE dumbbell."),
        ex("machine_shoulder_press", "Machine Shoulder Press", MACHINE, listOf(FRONT_DELTS, SIDE_DELTS), listOf(TRICEPS), "overhead_press",
            "Adjust the seat so the handles start at shoulder height.|Press up until your arms are almost straight.|Lower slowly.",
            ""),
        ex("lateral_raise", "Dumbbell Lateral Raise", DUMBBELL, listOf(SIDE_DELTS), listOf(FRONT_DELTS, TRAPS), "lateral_raise",
            "Stand holding dumbbells at your sides with a slight bend in the elbows.|Raise your arms out to the sides until they reach shoulder height.|Lower slowly - do not swing.",
            "Lead with your elbows, not your hands. Log the weight of ONE dumbbell."),
        ex("cable_lateral_raise", "Cable Lateral Raise", CABLE, listOf(SIDE_DELTS), listOf(FRONT_DELTS), "lateral_raise",
            "Stand side-on to a low pulley and grab the handle with your far hand.|Raise your arm out to the side to shoulder height.|Lower slowly, keeping constant tension.",
            ""),
        ex("front_raise", "Dumbbell Front Raise", DUMBBELL, listOf(FRONT_DELTS), listOf(SIDE_DELTS, CHEST), "front_raise",
            "Stand holding the dumbbells in front of your thighs.|Raise one or both arms straight in front of you to shoulder height.|Lower slowly.",
            "Log the weight of ONE dumbbell."),
        ex("rear_delt_fly", "Rear Delt Fly", DUMBBELL, listOf(REAR_DELTS), listOf(UPPER_BACK, TRAPS), "reverse_fly",
            "Hinge forward at the hips with a flat back, dumbbells hanging below your chest.|Raise your arms out and back with a soft elbow bend until level with your torso.|Lower slowly.",
            "Log the weight of ONE dumbbell."),
        ex("reverse_pec_deck", "Reverse Pec Deck", MACHINE, listOf(REAR_DELTS), listOf(UPPER_BACK, TRAPS), "reverse_fly",
            "Sit facing the pad with your chest supported and grab the handles.|Sweep your arms back and out until in line with your shoulders.|Return slowly.",
            ""),

        // ---- Arms ------------------------------------------------------------------------------
        ex("barbell_curl", "Barbell Curl", BARBELL, listOf(BICEPS), listOf(FOREARMS), "barbell_curl",
            "Stand holding the bar with an underhand, shoulder-width grip.|Curl the bar up to your shoulders, keeping your elbows pinned to your sides.|Lower slowly to full extension.",
            "Do not swing your torso."),
        ex("ez_bar_curl", "EZ-Bar Curl", EZ_BAR, listOf(BICEPS), listOf(FOREARMS), "barbell_curl",
            "Hold the EZ bar on the angled grips.|Curl up while keeping your upper arms still.|Lower under control.",
            "The angled grip is kinder on the wrists."),
        ex("dumbbell_curl", "Dumbbell Curl", DUMBBELL, listOf(BICEPS), listOf(FOREARMS), "biceps_curl",
            "Stand holding dumbbells at your sides, palms forward.|Curl the weights up to your shoulders.|Lower slowly.",
            "Log the weight of ONE dumbbell."),
        ex("hammer_curl", "Hammer Curl", DUMBBELL, listOf(BICEPS, FOREARMS), listOf(), "biceps_curl",
            "Hold the dumbbells with palms facing each other.|Curl up without rotating your wrists.|Lower under control.",
            "Log the weight of ONE dumbbell."),
        ex("preacher_curl", "Preacher Curl", EZ_BAR, listOf(BICEPS), listOf(FOREARMS), "preacher_curl",
            "Rest your upper arms on the preacher pad and grip the bar.|Curl up until your forearms are vertical.|Lower slowly until your arms are almost straight.",
            "Do not fully lock out at the bottom."),
        ex("cable_curl", "Cable Curl", CABLE, listOf(BICEPS), listOf(FOREARMS), "biceps_curl",
            "Face a low pulley and hold the bar or rope.|Curl toward your shoulders, elbows fixed.|Lower slowly under constant tension.",
            ""),
        ex("triceps_pushdown", "Triceps Pushdown", CABLE, listOf(TRICEPS), listOf(), "triceps_pushdown",
            "Stand facing a high pulley, elbows pinned to your sides.|Push the bar or rope down until your arms are straight.|Return slowly until your forearms are just past parallel.",
            "Keep your elbows still - only the forearms move."),
        ex("skull_crusher", "Skull Crusher", EZ_BAR, listOf(TRICEPS), listOf(FRONT_DELTS), "skull_crusher",
            "Lie on a bench holding the EZ bar over your chest, arms straight.|Bend only at the elbows to lower the bar toward your forehead.|Extend back to the start.",
            "Keep your upper arms vertical."),
        ex("overhead_triceps_extension", "Overhead Triceps Extension", DUMBBELL, listOf(TRICEPS), listOf(), "overhead_tri_ext",
            "Hold one dumbbell with both hands overhead.|Lower it behind your head by bending your elbows.|Extend back up to full lockout.",
            "Keep your elbows close to your ears."),
        ex("close_grip_bench_press", "Close-Grip Bench Press", BARBELL, listOf(TRICEPS), listOf(CHEST, FRONT_DELTS), "bench_press",
            "Lie on the bench and grip the bar slightly narrower than shoulder width.|Lower the bar to your lower chest, elbows tucked.|Press back up to lockout.",
            ""),
        ex("bench_dip", "Triceps Dip", BODYWEIGHT, listOf(TRICEPS), listOf(CHEST, FRONT_DELTS), "bench_dip",
            "Support yourself on parallel bars, torso upright.|Lower until your elbows reach about 90 degrees.|Press back up.",
            ""),
        ex("wrist_curl", "Wrist Curl", DUMBBELL, listOf(FOREARMS), listOf(), "wrist_curl",
            "Sit with your forearms resting on your thighs, palms up, hands hanging over your knees.|Let the weight roll to your fingertips, then curl your wrists up.|Lower slowly.",
            "Log the weight of ONE dumbbell."),

        // ---- Legs ------------------------------------------------------------------------------
        ex("barbell_back_squat", "Barbell Back Squat", BARBELL, listOf(QUADS, GLUTES), listOf(ADDUCTORS, HAMSTRINGS, LOWER_BACK, ABS), "squat",
            "Set the bar on your upper back, grip it firmly and unrack.|Stand with feet shoulder width apart, toes slightly out.|Brace, then sit down and back until your thighs are at least parallel.|Drive up through your whole foot to stand.",
            "Keep your knees tracking over your toes and your chest up."),
        ex("front_squat", "Front Squat", BARBELL, listOf(QUADS), listOf(GLUTES, ABS, UPPER_BACK), "front_squat",
            "Rest the bar on your front delts with elbows high.|Squat down keeping an upright torso.|Drive back up.",
            "If your wrists are tight, use a cross-arm grip."),
        ex("goblet_squat", "Goblet Squat", DUMBBELL, listOf(QUADS, GLUTES), listOf(ABS, ADDUCTORS), "goblet_squat",
            "Hold one dumbbell vertically against your chest.|Squat down between your knees, keeping your chest tall.|Stand back up.",
            "Log the weight of the single dumbbell."),
        ex("smith_machine_squat", "Smith Machine Squat", SMITH, listOf(QUADS, GLUTES), listOf(ADDUCTORS, HAMSTRINGS), "squat",
            "Set the bar on your upper back and unrack with feet slightly in front of the bar.|Squat down until thighs are parallel.|Drive back up and re-rack.",
            ""),
        ex("leg_press", "Leg Press", MACHINE, listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "leg_press",
            "Sit with your back flat against the pad and feet shoulder width on the platform.|Lower the platform until your knees are around 90 degrees.|Press back up without locking your knees.",
            "Do not let your lower back peel off the seat."),
        ex("walking_lunge", "Walking Lunge", DUMBBELL, listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "lunge",
            "Hold a dumbbell in each hand and step forward into a long stride.|Lower your back knee towards the floor.|Push through your front foot and step through into the next rep.",
            "Log the weight of ONE dumbbell."),
        ex("reverse_lunge", "Reverse Lunge", DUMBBELL, listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "lunge",
            "Stand tall holding dumbbells at your sides.|Step back and lower your rear knee toward the floor.|Push through your front heel to return.",
            "Log the weight of ONE dumbbell."),
        ex("bulgarian_split_squat", "Bulgarian Split Squat", DUMBBELL, listOf(QUADS, GLUTES), listOf(ADDUCTORS, HAMSTRINGS), "split_squat",
            "Place your rear foot on a bench behind you.|Lower straight down until your front thigh is about parallel.|Drive up through the front heel.",
            "Log the weight of ONE dumbbell."),
        ex("leg_extension", "Leg Extension", MACHINE, listOf(QUADS), listOf(), "leg_extension",
            "Sit with the pad on your lower shins and the knee joint lined up with the machine's pivot.|Extend your legs until they are straight.|Lower slowly.",
            ""),
        ex("lying_leg_curl", "Lying Leg Curl", MACHINE, listOf(HAMSTRINGS), listOf(CALVES), "leg_curl",
            "Lie face down with the pad just above your heels.|Curl your heels toward your glutes.|Lower slowly to full extension.",
            ""),
        ex("seated_leg_curl", "Seated Leg Curl", MACHINE, listOf(HAMSTRINGS), listOf(CALVES), "leg_curl",
            "Sit with the pad behind your lower calves and the thigh pad secured.|Curl your legs underneath you.|Return slowly.",
            ""),
        ex("romanian_deadlift", "Romanian Deadlift", BARBELL, listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, FOREARMS, TRAPS), "rdl",
            "Stand holding the bar at your thighs, knees soft.|Push your hips straight back, sliding the bar down your legs.|Lower until you feel a deep hamstring stretch, back flat.|Drive your hips forward to stand.",
            "The bar stays in contact with your legs the whole way."),
        ex("dumbbell_rdl", "Dumbbell Romanian Deadlift", DUMBBELL, listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, FOREARMS), "rdl",
            "Hold a dumbbell in each hand in front of your thighs.|Hinge at the hips, lowering the weights along your legs.|Return to standing by squeezing your glutes.",
            "Log the weight of ONE dumbbell."),
        ex("good_morning", "Good Morning", BARBELL, listOf(HAMSTRINGS, GLUTES, LOWER_BACK), listOf(), "good_morning",
            "Place the bar on your upper back as for a squat.|Push your hips back and lean forward with a flat back until your torso is near parallel.|Squeeze your glutes to return to upright.",
            "Start light - this is hard on the lower back."),
        ex("hip_thrust", "Barbell Hip Thrust", BARBELL, listOf(GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "hip_thrust",
            "Sit with your upper back against a bench and the bar over your hips (use a pad).|Drive through your heels, lifting your hips until your torso is parallel to the floor.|Squeeze your glutes at the top, then lower.",
            "Keep your chin tucked and ribs down."),
        ex("glute_bridge", "Glute Bridge", BODYWEIGHT, listOf(GLUTES), listOf(HAMSTRINGS), "glute_bridge",
            "Lie on your back with knees bent and feet flat.|Drive through your heels to lift your hips.|Squeeze at the top, then lower.",
            ""),
        ex("standing_calf_raise", "Standing Calf Raise", MACHINE, listOf(CALVES), listOf(), "calf_raise",
            "Stand with the balls of your feet on the platform and shoulders under the pads.|Lower your heels for a full stretch.|Rise as high as you can on your toes, pause, repeat.",
            ""),
        ex("seated_calf_raise", "Seated Calf Raise", MACHINE, listOf(CALVES), listOf(), "calf_raise",
            "Sit with the pads on your lower thighs and balls of your feet on the platform.|Lower your heels, then raise them as high as possible.",
            ""),
        ex("hip_abduction_machine", "Hip Abduction Machine", MACHINE, listOf(ABDUCTORS, GLUTES), listOf(), "hip_abduction",
            "Sit with the pads against the outside of your knees.|Push your legs apart against the resistance.|Return slowly.",
            ""),
        ex("hip_adduction_machine", "Hip Adduction Machine", MACHINE, listOf(ADDUCTORS), listOf(), "hip_adduction",
            "Sit with the pads against the inside of your knees.|Squeeze your legs together.|Return slowly.",
            ""),
        ex("kettlebell_swing", "Kettlebell Swing", KETTLEBELL, listOf(GLUTES, HAMSTRINGS), listOf(LOWER_BACK, FRONT_DELTS, ABS), "kb_swing",
            "Stand with feet a little wider than your shoulders, kettlebell on the floor in front of you.|Hike the bell back between your legs.|Snap your hips forward to swing the bell to chest height.|Let it fall back and hinge to absorb it.",
            "It is a hip hinge, not a squat or front raise."),

        // ---- Core ------------------------------------------------------------------------------
        ex("crunch", "Crunch", BODYWEIGHT, listOf(ABS), listOf(OBLIQUES), "crunch",
            "Lie on your back with knees bent and hands by your temples.|Curl your shoulders off the floor by contracting your abs.|Lower slowly.",
            "Do not pull on your neck."),
        ex("sit_up", "Sit-Up", BODYWEIGHT, listOf(ABS), listOf(OBLIQUES), "sit_up",
            "Lie on your back, knees bent and feet anchored.|Curl all the way up until your torso is upright.|Lower with control.",
            ""),
        ex("hanging_leg_raise", "Hanging Leg Raise", BODYWEIGHT, listOf(ABS), listOf(FOREARMS, OBLIQUES), "leg_raise",
            "Hang from a bar with an overhand grip.|Raise your legs, keeping them straight if you can, until they are parallel to the floor or higher.|Lower slowly without swinging.",
            "Bend your knees to make it easier."),
        ex("plank", "Plank", BODYWEIGHT, listOf(ABS), listOf(OBLIQUES, GLUTES, FRONT_DELTS), "plank",
            "Support yourself on your forearms and toes, elbows under your shoulders.|Keep your body in a straight line from head to heels.|Hold, breathing steadily.",
            "Squeeze your glutes and avoid letting your hips sag.", TrackType.DURATION),
        ex("side_plank", "Side Plank", BODYWEIGHT, listOf(OBLIQUES), listOf(ABS, GLUTES, ABDUCTORS), "side_plank",
            "Lie on your side and prop yourself up on one forearm.|Lift your hips so your body forms a straight line.|Hold, then switch sides.",
            "Log each side as its own set.", TrackType.DURATION),
    )
}
