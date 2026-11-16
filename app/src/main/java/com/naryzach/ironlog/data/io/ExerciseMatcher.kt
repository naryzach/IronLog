package com.naryzach.ironlog.data.io

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.db.ExerciseEntity
import kotlin.math.abs

/**
 * Fuzzy-matches exercise names from other apps / CSV files onto the library, so that
 * "Bench Press (Barbell)" lands on "Barbell Bench Press" instead of creating a duplicate
 * or picking a banded / chained variation like "Squat with Bands".
 */
class ExerciseMatcher(private val exercises: List<ExerciseEntity>) {

    private val byExactName = exercises.groupBy { it.name.trim().lowercase() }
    private val byCore: Map<Set<String>, List<ExerciseEntity>> =
        exercises.groupBy { core(it.name) }.filterKeys { it.isNotEmpty() }

    fun match(name: String): ExerciseEntity? {
        byExactName[name.trim().lowercase()]?.let { exact ->
            return exact.sortedWith(candidateComparator(name, wantedEq = equipmentIn(name))).first()
        }
        val wanted = core(name)
        if (wanted.isEmpty()) return null
        val wantedTokens = tokens(name).toSet()
        val rawCandidates = byCore[wanted] ?: return null
        // Disqualify specialized resistance/stance modifiers (with bands, reverse band, chains, pause, weighted, etc.)
        // unless the imported name explicitly asks for that modifier.
        val filtered = rawCandidates.filter { candidate ->
            val candTokens = tokens(candidate.name).toSet()
            guardedModifiers.all { mod -> mod !in candTokens || mod in wantedTokens }
        }
        if (filtered.isEmpty()) return null
        val equipment = equipmentIn(name)
        val pool = if (equipment != null) {
            val exactEq = filtered.filter { it.equipment == equipment }
            val familyEq = if (exactEq.isEmpty()) filtered.filter { sameFamily(it.equipment, equipment) } else emptyList()
            (exactEq.ifEmpty { familyEq }).ifEmpty { return null }
        } else {
            filtered
        }
        return pool.sortedWith(candidateComparator(name, wantedEq = equipment)).first()
    }

    private fun candidateComparator(queryName: String, wantedEq: Equipment?): Comparator<ExerciseEntity> {
        val queryTokens = tokens(queryName)
        val querySet = queryTokens.toSet()
        return compareBy<ExerciseEntity>(
            // 1. Exact equipment match when specified; otherwise prefer standard free-weight / bodyweight lifts over Smith/machine/band.
            { c ->
                if (wantedEq != null) {
                    if (c.equipment == wantedEq) 0 else 1
                } else {
                    unqualifiedEquipmentRank(c.equipment)
                }
            },
            // 2. Built-in curated exercises before extended library (x_*) and CSV placeholders (csv_*).
            { c ->
                when {
                    c.isBuiltIn && !c.id.startsWith("x_") && !c.id.startsWith("csv_") -> 0
                    c.isBuiltIn -> 1
                    else -> 2
                }
            },
            // 3. Avoid extra modifier words in the candidate name that weren't in the query (e.g. "with", "assisted").
            { c ->
                val candSet = tokens(c.name).toSet()
                val canonicalAlias = if ("squat" in querySet) setOf("back") else emptySet()
                candSet.count { it !in querySet && it !in equipmentWords && it !in canonicalAlias }
            },
            // 4. Closest overall word count to the query name.
            { c -> abs(tokens(c.name).size - queryTokens.size) },
            // 5. Deterministic tie-break independent of SQLite query iteration order.
            { c -> c.name.lowercase() },
            { c -> c.id },
        )
    }

    private fun unqualifiedEquipmentRank(e: Equipment): Int = when (e) {
        Equipment.BARBELL, Equipment.BODYWEIGHT -> 0
        Equipment.DUMBBELL, Equipment.EZ_BAR, Equipment.TRAP_BAR, Equipment.KETTLEBELL -> 1
        Equipment.CABLE -> 2
        Equipment.MACHINE, Equipment.PLATE_LOADED, Equipment.SMITH -> 3
        Equipment.OTHER -> 4
        Equipment.BAND -> 5
    }

    private fun isBarFamily(e: Equipment) =
        e == Equipment.BARBELL || e == Equipment.SMITH || e == Equipment.EZ_BAR || e == Equipment.TRAP_BAR

    private fun sameFamily(a: Equipment, b: Equipment) =
        (isBarFamily(a) && isBarFamily(b)) || (a == Equipment.CABLE && b == Equipment.MACHINE) || (a == Equipment.MACHINE && b == Equipment.CABLE)

    companion object {
        private val equipmentWords = mapOf(
            "barbell" to Equipment.BARBELL, "bb" to Equipment.BARBELL,
            "dumbbell" to Equipment.DUMBBELL, "dumbell" to Equipment.DUMBBELL, "db" to Equipment.DUMBBELL,
            "cable" to Equipment.CABLE, "machine" to Equipment.MACHINE, "smith" to Equipment.SMITH,
            "ez" to Equipment.EZ_BAR, "kettlebell" to Equipment.KETTLEBELL, "kb" to Equipment.KETTLEBELL,
            "bodyweight" to Equipment.BODYWEIGHT,
            "band" to Equipment.BAND, "trap" to Equipment.TRAP_BAR, "hex" to Equipment.TRAP_BAR,
        )
        private val noise = setOf(
            "the", "a", "an", "with", "bar", "weighted", "assisted", "on", "of", "and",
            "straight", "rope", "bent", "over",
        )

        /** Modifiers that define a meaningfully different exercise and must not match an unmodified query. */
        private val guardedModifiers = setOf(
            "band", "chain", "reverse", "pause", "box", "deficit", "weighted", "assisted",
            "one", "single", "alternating", "floor", "pin", "board", "speed",
            "wide", "close", "narrow", "decline", "incline",
        )

        fun tokens(name: String): List<String> =
            name.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }.map { singular(it) }

        private fun singular(word: String): String = when {
            word == "flies" -> "fly"
            word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
            else -> word
        }

        /** Equipment-free, order-free set of the words that identify the movement. */
        fun core(name: String): Set<String> {
            val t = tokens(name).toMutableList()
            if ("plate" in t && "loaded" in t) {
                t.remove("plate")
                t.remove("loaded")
            }
            for (i in t.indices) {
                when (t[i]) {
                    "abductor" -> t[i] = "abduction"
                    "adductor" -> t[i] = "adduction"
                    "flye" -> t[i] = "fly"
                }
            }
            // Keep "with band" / "with bands" distinct so barbell-plus-band variations don't flatten to plain lifts.
            val hasWithBand = t.zipWithNext().any { (a, b) -> a == "with" && b == "band" }
            if (hasWithBand) {
                t.removeAll { it == "band" }
                t.add("banded")
            }
            if ("skullcrusher" in t) {
                t.remove("skullcrusher")
                t.add("skull")
                t.add("crusher")
            }
            if ("squat" in t) t.remove("back")
            if ("curl" in t) {
                t.remove("bicep")
                t.remove("biceps")
                if ("cross" in t && "body" in t) t.remove("hammer")
            }
            if ("incline" in t && "press" in t) {
                t.remove("bench")
                t.remove("chest")
            }
            if ("press" in t && "shoulder" in t) {
                t.remove("shoulder")
                t.add("overhead")
            }
            if ("fly" in t) {
                t.remove("chest")
                if ("rear" in t && "delt" in t) {
                    t.remove("rear")
                    t.remove("delt")
                    t.add("reverse")
                }
            }
            if ("leg" in t && "raise" in t && "flat" in t) {
                t.remove("flat")
                t.add("lying")
            }
            return t.filter { it !in equipmentWords && it !in noise }.toSet()
        }

        fun equipmentIn(name: String): Equipment? {
            // Check parenthesized equipment suffix first (e.g. "Bench Press (Smith Machine)", "Squat (Barbell)").
            val paren = Regex("""\(([^)]+)\)""").findAll(name).lastOrNull()?.groupValues?.get(1)
            if (paren != null) {
                equipmentFromTokens(tokens(paren))?.let { return it }
            }
            // Do not classify "... with Band(s)" as BAND equipment if another equipment (like Barbell) isn't listed?
            // Still detect explicit equipment words outside "with band" first.
            val t = tokens(name)
            return equipmentFromTokens(t)
        }

        private fun equipmentFromTokens(t: List<String>): Equipment? {
            if (t.zipWithNext().any { (a, b) -> a == "plate" && b == "loaded" }) return Equipment.PLATE_LOADED
            return t.firstNotNullOfOrNull { equipmentWords[it] }
        }
    }
}
