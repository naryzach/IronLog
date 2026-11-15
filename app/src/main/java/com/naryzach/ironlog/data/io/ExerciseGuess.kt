package com.naryzach.ironlog.data.io

import com.naryzach.ironlog.data.Muscle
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

/**
 * Best-effort muscles + demo animation for an exercise that arrives from an import and isn't in the library
 * ("Flutter Kicks", "Zottman Curls"...). It only reads the name, so it is a starting point the user can edit.
 */
data class ExerciseGuess(
    val primary: List<Muscle> = emptyList(),
    val secondary: List<Muscle> = emptyList(),
    val animationKey: String? = null,
    /** Cardio / timed movements with no useful muscle map. */
    val timed: Boolean = false,
)

object ExerciseGuesser {
    private class Rule(pattern: String, val guess: (String) -> ExerciseGuess) {
        val regex = Regex(pattern)
    }

    private fun g(primary: List<Muscle>, secondary: List<Muscle> = emptyList(), anim: String? = null) =
        { _: String -> ExerciseGuess(primary, secondary, anim) }

    // First match wins, so more specific rules come before general ones.
    private val rules = listOf(
        Rule("""cycling|bike|bicycling""") { ExerciseGuess(animationKey = "stationary_bike", timed = true) },
        Rule("""rowing(?!.*boat)|rower""") { ExerciseGuess(animationKey = "rowing_machine", timed = true) },
        Rule("""jump rope|rope jumping""") { ExerciseGuess(animationKey = "jump_rope", timed = true) },
        Rule("""running|jog|treadmill|walking(?! lunge)""") { ExerciseGuess(animationKey = "high_knees", timed = true) },
        Rule("""stair|step.?mill""") { ExerciseGuess(animationKey = "step_up", timed = true) },
        Rule("""stretch|mobility|yoga|flexibility""") { ExerciseGuess(animationKey = "hamstring_stretch", timed = true) },
        Rule("""row boats""") { ExerciseGuess(listOf(ABS), listOf(OBLIQUES), animationKey = "lying_leg_raise") },
        Rule("""hanging stationary""") { ExerciseGuess(listOf(FOREARMS, LATS), listOf(UPPER_BACK), animationKey = "pull_up", timed = true) },
        Rule("""swim|elliptical""") { ExerciseGuess(timed = true) },
        Rule("""good morning""", g(listOf(HAMSTRINGS, GLUTES, LOWER_BACK), anim = "good_morning")),
        Rule("""romanian|stiff.?leg""", g(listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, FOREARMS), "rdl")),
        Rule("""deadlift""", g(listOf(GLUTES, HAMSTRINGS, LOWER_BACK), listOf(QUADS, TRAPS, FOREARMS), "deadlift")),
        Rule("""clean.*jerk""") { ExerciseGuess(listOf(GLUTES, QUADS, FRONT_DELTS, TRAPS), listOf(HAMSTRINGS, TRICEPS, LOWER_BACK, ABS), animationKey = "clean_and_jerk") },
        Rule("""clean|snatch|jerk""", g(listOf(GLUTES, QUADS, TRAPS), listOf(HAMSTRINGS, FRONT_DELTS))),
        Rule("""hip thrust|glute bridge|bridge""", g(listOf(GLUTES), listOf(HAMSTRINGS), "hip_thrust")),
        Rule("""kickback|glute""", g(listOf(GLUTES), listOf(HAMSTRINGS))),
        Rule("""abductor|abduction""", g(listOf(ABDUCTORS, GLUTES), anim = "hip_abduction")),
        Rule("""adductor|adduction""", g(listOf(ADDUCTORS), anim = "hip_abduction")),
        Rule("""calf press""") { ExerciseGuess(listOf(CALVES), emptyList(), animationKey = "calf_press") },
        Rule("""calf""", g(listOf(CALVES), anim = "calf_raise")),
        Rule("""leg press""", g(listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "leg_press")),
        Rule("""leg extension""", g(listOf(QUADS), anim = "leg_extension")),
        Rule("""leg curl|hamstring curl""", g(listOf(HAMSTRINGS), listOf(CALVES), "leg_curl")),
        Rule("""lunge|split squat|step.?up|bulgarian""", g(listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS), "lunge")),
        Rule("""goblet""", g(listOf(QUADS, GLUTES), listOf(ABS), "goblet_squat")),
        Rule("""front squat""", g(listOf(QUADS), listOf(GLUTES, ABS), "front_squat")),
        Rule("""squat""", g(listOf(QUADS, GLUTES), listOf(HAMSTRINGS, ADDUCTORS, LOWER_BACK), "squat")),
        Rule("""jump""", g(listOf(QUADS, GLUTES), listOf(CALVES))),
        Rule("""curl""", g(listOf(BICEPS), listOf(FOREARMS), "biceps_curl")),
        Rule("""lat pu(sh|ll)down|pulldown|straight arm""", g(listOf(LATS), listOf(BICEPS, UPPER_BACK), "lat_pulldown")),
        Rule("""skull.?crusher""", g(listOf(TRICEPS), listOf(FRONT_DELTS), "skull_crusher")) ,
        Rule("""dip""") { name ->
            if (name.contains("triceps") || name.contains("bench dip") || name.contains("seated")) ExerciseGuess(listOf(TRICEPS), listOf(CHEST, FRONT_DELTS), "dip")
            else ExerciseGuess(listOf(CHEST, TRICEPS), listOf(FRONT_DELTS), "dip")
        },
        Rule("""tricep""") { name ->
            val anim = when {
                name.contains("pushdown") || name.contains("push down") -> "triceps_pushdown"
                name.contains("bent over") || name.contains("overhead") -> "overhead_tri_ext"
                else -> "triceps_pushdown"
            }
            ExerciseGuess(listOf(TRICEPS), emptyList(), anim)
        },
        Rule("""push.?up""", g(listOf(CHEST), listOf(FRONT_DELTS, TRICEPS, ABS), "push_up")),
        Rule("""reverse fly|rear delt""", g(listOf(REAR_DELTS), listOf(UPPER_BACK, TRAPS), "reverse_fly")),
        Rule("""fly|flye|crossover""") { name ->
            ExerciseGuess(listOf(CHEST), listOf(FRONT_DELTS), if (name.contains("dumbbell") || name.contains("incline")) "fly_lying" else "fly_front")
        },
        Rule("""close grip""", g(listOf(TRICEPS), listOf(CHEST, FRONT_DELTS), "bench_press")),
        Rule("""bench press|chest press|incline""") { name ->
            ExerciseGuess(listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), if (name.contains("incline")) "incline_press" else "bench_press")
        },
        Rule("""face pull""", g(listOf(REAR_DELTS, UPPER_BACK), listOf(TRAPS, SIDE_DELTS), "face_pull")),
        Rule("""lateral raise""", g(listOf(SIDE_DELTS), listOf(FRONT_DELTS, TRAPS), "lateral_raise")),
        Rule("""front raise""", g(listOf(FRONT_DELTS), listOf(SIDE_DELTS, CHEST), "front_raise")),
        Rule("""shoulder press|overhead press|arnold|military""", g(listOf(FRONT_DELTS, SIDE_DELTS), listOf(TRICEPS), "overhead_press")),
        Rule("""shrug""", g(listOf(TRAPS), listOf(FOREARMS), "shrug")),
        Rule("""pull.?up|chin.?up|muscle up""", g(listOf(LATS), listOf(BICEPS, UPPER_BACK, FOREARMS), "pull_up")),
        Rule("""row""") { name ->
            val seated = name.contains("seated") || name.contains("low row") || name.contains("cable") || name.contains("machine")
            ExerciseGuess(listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS), if (seated) "seated_row" else "bent_row")
        },
        Rule("""back extension|superman|hyperextension""", g(listOf(LOWER_BACK), listOf(GLUTES, HAMSTRINGS), "back_extension")),
        Rule("""side plank""", g(listOf(OBLIQUES), listOf(ABS, GLUTES, ABDUCTORS), "plank")),
        Rule("""plank|dead bug|bird dog""", g(listOf(ABS), listOf(OBLIQUES, GLUTES), "plank")),
        Rule("""oblique|side bend|russian twist|torso rotation""", g(listOf(OBLIQUES), listOf(ABS), "crunch")),
        Rule("""leg raise|knee raise|flutter|v up|v-up|toe touch|jackknife""", g(listOf(ABS), listOf(OBLIQUES), "leg_raise")),
        Rule("""crunch|sit.?up|ab wheel|bicycle""", g(listOf(ABS), listOf(OBLIQUES), "crunch")),
    )

    fun guess(name: String): ExerciseGuess {
        val lower = name.lowercase()
        val base = rules.firstOrNull { it.regex.containsMatchIn(lower) }?.guess?.invoke(lower) ?: ExerciseGuess()
        // the demo comes from the dedicated matcher (equipment-aware, with front/side templates); the older
        // per-muscle rule above is only the fallback
        val demo = AnimationMatcher.animationFor(name, ExerciseMatcher.equipmentIn(name), base.primary, stretch = "stretch" in lower) ?: base.animationKey
        return base.copy(animationKey = demo)
    }
}
