package com.naryzach.ironlog.data.io

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle

/**
 * Chooses which built-in cartoon demo (see FigureAnimations) suits an exercise, from its name plus whatever else is
 * known: equipment, primary muscles, and whether it is a stretch. Rules are tried in order and the first match wins,
 * so specific movements ("walking lunge", "tricep kickback") come before the general ones ("walking", "kickback").
 * A rule can also say "deliberately no demo" (foam rolling, grip squeezes) so nothing misleading is shown, and a rule
 * whose function returns null passes the exercise on to the next rule.
 *
 * Watch the substring traps when adding rules: "throw" contains "row", "sledgehammer" contains "sled", "high pulley"
 * contains "high pull", "twist" appears in "flyes with a twist". `\b` is there for a reason.
 */
object AnimationMatcher {
    private const val NONE = ""

    /** What the rules look at. */
    private class Ctx(val name: String, val equipment: Equipment?, val primary: Set<Muscle>, val stretch: Boolean) {
        private val words = name.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        fun has(vararg w: String) = w.any { it in words }
        fun contains(vararg s: String) = s.any { it in name }

        val kettlebell = equipment == Equipment.KETTLEBELL || has("kettlebell", "kettlebells", "kb")
        val dumbbell = kettlebell || equipment == Equipment.DUMBBELL || has("dumbbell", "dumbbells", "db", "dumbell")
        val barbell = equipment == Equipment.BARBELL || equipment == Equipment.EZ_BAR || equipment == Equipment.TRAP_BAR ||
            equipment == Equipment.SMITH || has("barbell", "bb", "ez", "smith")
        val cable = equipment == Equipment.CABLE || has("cable", "pulley")
        // a Smith "machine" is a barbell on rails, not a seated machine
        val machine = equipment == Equipment.MACHINE || (has("machine", "leverage") && !has("smith"))
        val bodyweight = equipment == Equipment.BODYWEIGHT || has("bodyweight")
    }

    private class Rule(pattern: String, val stretchOnly: Boolean = false, val pick: (Ctx) -> String?) {
        val regex = Regex(pattern)
    }

    private fun r(pattern: String, pick: (Ctx) -> String?) = Rule(pattern, false, pick)
    private fun s(pattern: String, pick: (Ctx) -> String?) = Rule(pattern, true, pick)
    private fun k(pattern: String, key: String) = Rule(pattern, false) { key }

    // First match wins.
    private val rules: List<Rule> = listOf(
        // ============================================================ nothing worth animating
        r("""\bsmr\b|foam|massage|lacrosse""") { NONE },
        r("""stomach vacuum|neck resistance|plate pinch|hand squeeze|wrist rotations?|balance board|downward facing balance|head harness|anti-gravity|conan|car drivers|spell caster|judo flip|claw series|arm drill|turkish|halo|row boats|hanging stationary|\bv raises?\b""") { NONE },
        r("""bicycling|stationary bike|recumbent|elliptical|stairmaster|step mill|rowing, stationary|skating|trail running|walking, treadmill|rope jumping|jump rope""") { NONE },

        // ============================================================ stretches and mobility (library stretches, or "stretch" in the name)
        s("""arm circles|elbow circles|shoulder circles""") { "arm_circles" },
        s("""ankle circles|knee circles|hip circles|wrist circles|windmills|iron cross|pyramid|dancer|stomach|locust|standing pelvic""") { NONE },
        s("""seated biceps|biceps stretch|one handed hang""") { NONE },
        s("""scissor kick""") { "flutter_kicks" },
        s("""lunge""") { "lunge" },
        s("""leg raises?""") { c -> if ("side" in c.name) "hip_abduction" else NONE },
        s("""toe touchers|torso rotation|lower back curl""") { c -> if ("rotation" in c.name) "russian_twist" else if ("toe" in c.name) "v_up" else "crunch" },
        s("""frog hops""") { "jump_squat" },
        s("""sit squats?""") { "bodyweight_squat" },
        s("""split squats?""") { "split_squat" },
        s("""superman""") { "superman" },
        s("""pelvic tilt into bridge""") { "glute_bridge" },
        s("""world's greatest|hip flexor|runner's""") { "hip_flexor_stretch" },
        // hamstring before calf: "Standing Hamstring and Calf Stretch" is mainly a hamstring stretch
        s("""seated.*hamstring|floor hamstring|chair leg extended|straddle|upper back-leg grab|lying hamstring|90/90|leg-up hamstring""") { "seated_hamstring_stretch" },
        s("""hamstring|toe touch|inchworm""") { "hamstring_stretch" },
        s("""calf|gastrocnemius|soleus|achilles|peroneal|tibialis""") { "calf_stretch" },
        s("""quad|all fours""") { "quad_stretch" },
        s("""triceps?""") { "triceps_stretch" },
        // knee-to-chest before chest: "One Knee To Chest" is a hip stretch; neck before chest: "Chin To Chest"
        s("""knees? to chest|hug knees|knee across|ankle on the knee|glute|crossover|it band""") { "knee_to_chest" },
        s("""neck|chin to chest|looking at ceiling""") { "neck_stretch" },
        s("""chest|elbows back""") { "chest_stretch" },
        s("""cat stretch|cat.?cow""") { "cat_cow" },
        s("""child|chair lower back|middle back|spinal|upper back stretch|dynamic back|hug a ball""") { "child_pose" },
        s("""adductor|groin|groiner""") { "butterfly_stretch" },
        s("""shoulder|deltoid|round the world|upper body|upward stretch|wrist pull""") { "shoulder_stretch" },
        s("""lat\b|lateral|against wall|overhead stretch|side-lying floor|overhead lat""") { "side_bend_stretch" },

        // ============================================================ conditioning and carries
        k("""jumping jacks?\b""", "jumping_jack"),
        k("""star jump""", "star_jump"),
        k("""burpee""", "burpee"),
        k("""battl(e|ing) ropes?""", "battle_ropes"),
        k("""sled push|prowler|sled drag|forward drag|backward drag|bear crawl sled|sled overhead backward""", "sled_push"),
        k("""mountain climber|bear crawl|spider crawl""", "mountain_climber"),
        k("""farmer|yoke|rickshaw carry|power stairs|suitcase""", "carry"),
        k("""atlas|keg|log lift|tire flip|sandbag load|circus bell|axle|car deadlift|rickshaw deadlift""", "deadlift"),
        r("""standing.*chest press""") { "chest_pass" },
        k("""medicine ball chest|chest push|chest pass|svend|heavy bag thrust""", "chest_pass"),
        k("""slam|sledgehammer""", "slam"),
        k("""crucifix""", "lateral_raise"),

        // push-ups before jumps so "push-up depth jump" is still a push-up
        k("""push.?ups?|pushups?|press.?ups?|body.?up|otis|clock push|handstand push|drop push""", "push_up"),

        // ============================================================ jumps and running
        k("""lateral (bound|hop|cone|box)|side hop|single.?leg lateral|side to side box|side standing long""", "lateral_hop"),
        k("""box jump|bench jump|box skip|depth jump|hurdle|cone hop|seated box jump|front box|lateral box""", "box_jump"),
        k("""long jump|bound|stride jump""", "broad_jump"),
        k("""tuck jump|jump squat|squat jump|rocket jump|quick leap|scissors? jump|split jump|\bjump\b|\bhop\b|\bhops\b|leap""", "jump_squat"),
        k("""sprint|running|jogging|\brun\b|skipping|high knee|butt kick|carioca|linear acceleration|3-part start|single.?cone|push-off|back.?pedal""", "high_knees"),

        // ============================================================ Olympic and kettlebell lifts
        k("""front squat|zercher""", "front_squat"),
        r("""snatch""") { c ->
            when {
                c.contains("pull", "shrug") -> "high_pull"
                c.kettlebell -> "kb_snatch"
                else -> "snatch"
            }
        },
        r("""clean pull|clean shrug|high pull(?!ey)|rack delivery""") { "high_pull" },
        r("""clean""") { c -> if (c.kettlebell) "kb_clean" else "clean" },
        k("""jerk|push press""", "push_press"),
        k("""thruster""", "thruster"),
        k("""windmill|bent press""", "windmill"),
        k("""swing|figure 8|pass between|pirate|vertical swing""", "kb_swing"),
        k("""floor press""", "floor_press"),

        // ============================================================ squat family
        k("""bulgarian|split squat|rear.?foot|lunge pass""", "split_squat"),
        k("""side lunge|lateral lunge|curtsy|cossack""", "side_lunge"),
        k("""lunge|crossover reverse""", "lunge"),
        k("""step.?ups?""", "step_up"),
        k("""goblet""", "goblet_squat"),
        k("""pistol|single.?leg squat|skater squat""", "split_squat"),
        k("""hack squat|lying machine squat|leg press|calf press|sled press""", "leg_press"),
        r("""squat""") { c ->
            when {
                c.contains("bodyweight", "freehand", "air squat", "wall", "chair", "sit squat") || (c.bodyweight && !c.dumbbell) -> "bodyweight_squat"
                c.dumbbell && !c.barbell -> "goblet_squat"
                else -> "squat"
            }
        },

        // ============================================================ hinges and posterior chain
        k("""good morning""", "good_morning"),
        k("""romanian|stiff.?leg|single.?leg deadlift|one.?legged deadlift|\brdl\b|pull through""", "rdl"),
        k("""sumo""", "sumo_deadlift"),
        k("""deadlift|rack pull|trap bar|hex bar""", "deadlift"),
        k("""shrug""", "shrug"),
        k("""calf|heel raise|toe raise""", "calf_raise"),
        k("""hip flexion""", "high_knees"),
        k("""knee/hip raise|hanging.*knee|knee raise|knee tuck""", "knee_raise"),
        k("""side plank|side bridge""", "side_plank"),
        r("""hip thrust|butt lift|bridge|hip lift|hip raise|hip extension""") { c ->
            if (c.contains("thrust") || c.barbell) "hip_thrust" else "glute_bridge"
        },
        r("""kickback|donkey|fire hydrant""") { c ->
            if (c.contains("tricep") || Muscle.TRICEPS in c.primary) "triceps_kickback" else "glute_kickback"
        },
        k("""glute.?ham|hamstring slide|nordic""", "back_extension"),
        k("""leg curl|hamstring curl""", "leg_curl"),
        k("""leg extension""", "leg_extension"),
        k("""adductor|adduction|inner thigh""", "hip_adduction"),
        k("""abductor|abduction|clamshell|monster walk""", "hip_abduction"),

        // ============================================================ core
        k("""ab roller|ab wheel|rollout|fallout""", "ab_rollout"),
        k("""hanging|toes to bar|captain|leg raise|leg lift""", "leg_raise"),
        k("""bicycle|air bike|cross.?body crunch|elbow to knee|heel touchers?""", "bicycle_crunch"),
        k("""v.?ups?|jackknife|jack knife|toe touch|pike""", "v_up"),
        k("""dead bug""", "dead_bug"),
        k("""bird dog""", "bird_dog"),
        k("""plank|bear plank""", "plank"),
        k("""flutter|scissor|kicks""", "flutter_kicks"),
        k("""leg pull.?in|leg tucks?|reverse crunch|exercise ball pull""", "lying_leg_raise"),
        k("""sit.?ups?|situp""", "sit_up"),
        k("""crunch|cocoon""", "crunch"),
        // "Incline Dumbbell Flyes - With A Twist" is a fly: pass on to the later rules
        r("""\btwists?\b|medicine ball full twist|torso rotation""") { c -> if (c.contains("fly", "flye")) null else "russian_twist" },
        k("""wood.?chop|cable lift|landmine 180|reverse chop""", "woodchop"),
        k("""pallof|anti.?rotation|linear jammer""", "pallof_press"),
        k("""side bend|oblique""", "side_bend_stretch"),
        k("""superman""", "superman"),
        k("""hyperextension|back extension|reverse hyper""", "back_extension"),

        // ============================================================ shoulders
        k("""arnold""", "arnold_press"),
        k("""rear.?delt row""", "bent_row"),
        k("""reverse (fly|flye|pec)|rear delt|rear lateral|bent.?over.*(lateral|raise|fly|flye)|back fl|reverse machine""", "reverse_fly"),
        k("""iron cross|around the world|scaption""", "lateral_raise"),
        k("""pull.?aparts?|external rotation|internal rotation|face pull""", "face_pull"),
        k("""upright.*row""", "upright_row"),
        k("""incline.*row|incline bench pull|incline.*pull""", "bent_row"),
        k("""front.*raise|plate raise|raise over head|raise above head|alternating deltoid|dumbbell raise|single dumbbell raise|barbell raise|incline.*raise|raises? on incline""", "front_raise"),
        k("""lateral|side raise|deltoid raise""", "lateral_raise"),
        r("""overhead press|military|shoulder press|cuban|seated.*press|standing.*press|press behind|bradford|seesaw|see-saw|para press|kettlebell.*press|alternating.*press|\bpress\b.*overhead""") { c ->
            if (c.dumbbell && !c.barbell) "db_shoulder_press" else "overhead_press"
        },

        // ============================================================ biceps and forearms (before the presses so "incline curl" is a curl)
        k("""wrist|forearm|finger|palms.?(down|up)|supination|pronation""", "wrist_curl"),
        r("""preacher|spider curl|machine.*curl""") { "preacher_curl" },
        r("""curl""") { c -> if (c.barbell && !c.dumbbell) "barbell_curl" else "biceps_curl" },

        // ============================================================ chest and triceps
        // Strong calls the straight-arm pulldown a "lat pushdown"; it must not fall into the triceps pushdown below
        k("""lat push""", "straight_arm_pulldown"),
        k("""pullover""", "pullover"),
        k("""pec deck|butterfly|machine fly|reverse pec""", "pec_deck"),
        k("""cross.?over|cable fl""", "fly_front"),
        k("""fly|flye""", "fly_lying"),
        k("""bench dip|dips? - triceps|body tricep press|triceps dip""", "bench_dip"),
        k("""\bdips?\b|dip machine""", "dip"),
        k("""jm press|tate|skull|lying triceps|french press|nose breaker|decline.*(triceps|extension)|incline.*triceps extension|triceps press to chin|reverse triceps bench|lying.*extension""", "skull_crusher"),
        k("""bent.?over.*triceps|bent.?over.*tricep""", "triceps_kickback"),
        r("""triceps? extension|overhead.*extension|behind the head|chain handle extension""") { c ->
            when {
                c.contains("overhead", "behind the head", "seated", "standing") && !c.cable -> "overhead_tri_ext"
                c.cable || c.machine -> if (c.contains("overhead")) "overhead_tri_ext" else "triceps_pushdown"
                else -> "overhead_tri_ext"
            }
        },
        r("""pushdown|push down|pressdown|press down|triceps?""") { c ->
            if (c.cable || c.contains("pushdown", "press down", "pressdown")) "triceps_pushdown" else "overhead_tri_ext"
        },
        r("""incline""") { c -> if (c.dumbbell && !c.barbell) "db_incline_press" else "incline_press" },
        r("""bench press|chest press|close.?grip.*(press|bench)|decline.*press|board press|pin press|chain press|machine bench|leverage.*press|\bpress\b""") { c ->
            if (c.dumbbell && !c.barbell) "db_bench_press" else "bench_press"
        },

        // ============================================================ back
        k("""pull.?ups?|chin.?ups?|chins?\b|muscle.?up|kipping|rope climb|gironda|sternum|pullups?""", "pull_up"),
        r("""pulldown|pull.?down|lat pull""") { c -> if (c.contains("straight")) "straight_arm_pulldown" else "lat_pulldown" },
        k("""inverted row|bodyweight (mid )?row|body row|australian|suspended row""", "inverted_row"),
        r("""\brows?\b""") { c ->
            when {
                c.cable || c.machine || c.contains("seated", "low row", "high row", "iso", "chest.?supported") -> "seated_row"
                c.contains("one-arm", "one arm", "single-arm", "single arm", "alternating", "renegade", "kneeling") && !c.barbell -> "one_arm_row"
                // two dumbbells, bent over, is a barbell-style row
                c.dumbbell && !c.barbell && !c.contains("two-", "two ", "bent over", "bent-over") -> "one_arm_row"
                else -> "bent_row"
            }
        },
    )

    /**
     * @param stretch the exercise is a stretch / mobility drill (the library says so; for imported names, "stretch" in the name).
     * @return an animation key, or null when no built-in demo fits.
     */
    fun animationFor(
        name: String,
        equipment: Equipment? = null,
        primary: Collection<Muscle> = emptyList(),
        stretch: Boolean = false,
    ): String? {
        val lower = name.lowercase()
        val ctx = Ctx(lower, equipment, primary.toSet(), stretch || "stretch" in lower)
        for (rule in rules) {
            if (rule.stretchOnly && !ctx.stretch) continue
            if (!rule.regex.containsMatchIn(lower)) continue
            val key = rule.pick(ctx) ?: continue
            return key.ifEmpty { null }
        }
        return null
    }
}
