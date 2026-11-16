package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.repo.RoutineDraftItem
import com.naryzach.ironlog.data.repo.toDetailed
import com.naryzach.ironlog.data.repo.toSimple
import com.naryzach.ironlog.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetPlanTest {
    private val plan = listOf(
        PlannedSet(SetType.WARMUP, 20.0, 10),
        PlannedSet(SetType.WARMUP, 60.5, 5),
        PlannedSet(SetType.NORMAL, 100.0, 5),
        PlannedSet(SetType.NORMAL, null, 8),
        PlannedSet(SetType.DROP, 80.0, null),
        PlannedSet(SetType.FAILURE),
    )

    @Test fun `a plan survives being saved and read back`() {
        val text = SetPlan.encode(plan)
        assertEquals("W:20:10;W:60.5:5;N:100:5;N::8;D:80:;F::", text)
        assertEquals(plan, SetPlan.decode(text))
    }

    @Test fun `blank or unreadable text is no plan`() {
        assertNull(SetPlan.decode(null))
        assertNull(SetPlan.decode(""))
        assertNull(SetPlan.decode("  ;  "))
    }

    @Test fun `odd input is read as far as it makes sense`() {
        val sets = SetPlan.decode("x:abc:-3;W:0:0")!!
        assertEquals(PlannedSet(SetType.NORMAL, null, null), sets[0]) // unknown type is a working set, junk numbers are "not set"
        assertEquals(PlannedSet(SetType.WARMUP, null, null), sets[1]) // zero means not set too
    }

    @Test fun `working sets leave out the warm-ups and the rep range comes from them`() {
        assertEquals(4, SetPlan.workingSets(plan))
        assertEquals(5..8, SetPlan.repsRange(plan))
        assertNull(SetPlan.repsRange(listOf(PlannedSet(SetType.WARMUP, 20.0, 10), PlannedSet())))
    }

    // ---- what a new workout starts with ----------------------------------------------------

    private fun done(i: Int, type: SetType) = SetEntity("s$i", "e", i, 50.0, 8, type = type, completed = true)

    @Test fun `an exercise added on its own takes last time's shape, types included`() {
        val last = listOf(done(0, SetType.WARMUP), done(1, SetType.WARMUP), done(2, SetType.NORMAL), done(3, SetType.NORMAL), done(4, SetType.FAILURE))
        assertEquals(
            listOf(SetType.WARMUP, SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.FAILURE),
            SetStructure.fromPrevious(last).map { it.type },
        )
        assertEquals(listOf(SetType.NORMAL), SetStructure.fromPrevious(emptyList()).map { it.type })
    }

    @Test fun `a simple routine copies last time's warm-ups and the kind of each working set`() {
        val last = listOf(done(0, SetType.WARMUP), done(1, SetType.NORMAL), done(2, SetType.NORMAL), done(3, SetType.DROP))
        val seeds = SetStructure.forRoutine(plan = null, targetSets = 4, previous = last)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.DROP, SetType.NORMAL), seeds.map { it.type })
        assertTrue(seeds.all { it.weightKg == 0.0 && it.reps == 0 }) // numbers stay empty: last time's show as suggestions
    }

    @Test fun `a simple routine with no history is just its working sets`() {
        assertEquals(List(3) { SetType.NORMAL }, SetStructure.forRoutine(null, 3, emptyList()).map { it.type })
    }

    @Test fun `a detailed routine gives exactly its plan`() {
        val seeds = SetStructure.forRoutine(plan, targetSets = 99, previous = listOf(done(0, SetType.DROP)))
        assertEquals(6, seeds.size)
        assertEquals(SetSeed(SetType.WARMUP, 20.0, 10), seeds[0])
        assertEquals(SetSeed(SetType.NORMAL, 0.0, 8), seeds[3]) // no weight planned -> empty, so last time's shows
        assertEquals(SetType.FAILURE, seeds[5].type)
    }

    // ---- switching an exercise between simple and detailed -----------------------------------

    @Test fun `switching to detailed makes one working set per simple set`() {
        val d = RoutineDraftItem("ex", targetSets = 3, repsMin = 8, repsMax = 10).toDetailed()
        assertEquals(List(3) { PlannedSet(SetType.NORMAL, null, 10) }, d.plan)
    }

    @Test fun `switching back to simple keeps the working sets and remembers the detail`() {
        val detailed = RoutineDraftItem("ex", plan = plan)
        val simple = detailed.toSimple()
        assertNull(simple.plan)
        assertEquals(4, simple.targetSets)
        assertEquals(5, simple.repsMin)
        assertEquals(8, simple.repsMax)
        // going back and forth does not lose the warm-ups and weights
        assertEquals(plan, simple.toDetailed().plan)
    }

    @Test fun `already simple or already detailed stays as it is`() {
        val simple = RoutineDraftItem("ex")
        assertEquals(simple, simple.toSimple())
        val detailed = RoutineDraftItem("ex", plan = plan)
        assertEquals(detailed, detailed.toDetailed())
    }

    // ---- tapping last time's numbers ------------------------------------------------------------

    @Test fun `tapping last time copies its weight and reps over what was there`() {
        val mine = SetEntity("m", "e", 0, 40.0, 3, type = SetType.DROP)
        val taken = SetFill.take(mine, SetEntity("p", "e", 0, 60.0, 8), TrackType.WEIGHT_REPS)
        assertEquals(60.0, taken.weightKg, 0.0)
        assertEquals(8, taken.reps)
        assertEquals(SetType.DROP, taken.type) // the kind of set is not touched
        val timed = SetFill.take(mine, SetEntity("p", "e", 0, 0.0, 0, durationSec = 45), TrackType.DURATION)
        assertEquals(45, timed.durationSec)
        assertEquals(40.0, timed.weightKg, 0.0)
    }

    // ---- percentage of 1RM sets -----------------------------------------------------------------

    @Test fun `percent of 1rm plans encode decode and resolve with equipment rounding`() {
        val exactPlan = listOf(
            PlannedSet(SetType.WARMUP, reps = 5, oneRmPercent = 50.0),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 77.0),
            PlannedSet(SetType.FAILURE, reps = 3, oneRmPercent = 85.0, referenceOneRmKg = 113.5),
        )
        val encoded = SetPlan.encode(exactPlan)
        assertEquals("W:50%:5;N:77%:5;F:85%@113.5:3", encoded)
        assertEquals(exactPlan, SetPlan.decode(encoded))

        val percentPlan = listOf(
            PlannedSet(SetType.WARMUP, reps = 5, oneRmPercent = 50.0),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 77.0),
            PlannedSet(SetType.FAILURE, reps = 3, oneRmPercent = 85.0, referenceOneRmKg = WeightUnit.LB.toKg(250.0)),
        )
        val decodedLb = SetPlan.decode(SetPlan.encode(percentPlan))!!
        assertEquals(250.0, WeightUnit.LB.fromKg(decodedLb[2].referenceOneRmKg!!), 0.01)

        val invalid = SetPlan.decode("N:0%:5;N:abc%:3")!!
        assertNull(invalid[0].oneRmPercent)
        assertNull(invalid[1].oneRmPercent)

        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            dumbbellPlates = mapOf(10.0 to 4, 5.0 to 4, 2.5 to 4, 1.25 to 2),
        )
        // Barbell with auto 200 lb 1RM -> 50% = 100 lb, 77% = 154 -> 155 lb, 85% @ custom 250 lb = 212.5 -> 215 lb
        val seeds = SetStructure.forRoutine(
            plan = percentPlan,
            targetSets = 3,
            previous = emptyList(),
            autoOneRmKg = WeightUnit.LB.toKg(200.0),
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        assertEquals(100.0, WeightUnit.LB.fromKg(seeds[0].weightKg), 0.1)
        assertEquals(155.0, WeightUnit.LB.fromKg(seeds[1].weightKg), 0.1)
        assertEquals(215.0, WeightUnit.LB.fromKg(seeds[2].weightKg), 0.1)

        // Dumbbell avoids clamping to 45 lb bar floor (60 lb 1RM @ 50% = 30 lb)
        val dbWeightKg = SetStructure.resolvePercentWeightKg(
            oneRmKg = WeightUnit.LB.toKg(60.0),
            percent = 50.0,
            equipment = Equipment.DUMBBELL,
            settings = settings,
        )
        assertEquals(30.0, WeightUnit.LB.fromKg(dbWeightKg), 0.1)

        // Unresolved auto 1RM falls back gracefully to 0.0 (custom override still resolves)
        val noAutoSeeds = SetStructure.forRoutine(
            plan = percentPlan,
            targetSets = 3,
            previous = emptyList(),
            autoOneRmKg = 0.0,
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        assertEquals(0.0, noAutoSeeds[0].weightKg, 0.0)
        assertEquals(215.0, WeightUnit.LB.fromKg(noAutoSeeds[2].weightKg), 0.1)

        // Toggling simple -> detailed preserves % 1RM plan and custom 1RM
        val roundTripped = RoutineDraftItem("barbell_bench_press", plan = percentPlan).toSimple().toDetailed()
        assertEquals(percentPlan, roundTripped.plan)
    }

    @Test fun `percent of training max and working weight encode decode and resolve`() {
        val mixedPlan = listOf(
            PlannedSet(SetType.WARMUP, reps = 5, oneRmPercent = 50.0, percentBase = PercentBase.WORKING_WEIGHT),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 100.0, percentBase = PercentBase.WORKING_WEIGHT),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 85.0, percentBase = PercentBase.TRAINING_MAX),
            PlannedSet(SetType.NORMAL, reps = 3, oneRmPercent = 90.0, referenceOneRmKg = 100.0, percentBase = PercentBase.TRAINING_MAX),
        )
        val encoded = SetPlan.encode(mixedPlan)
        assertEquals("W:50%TW:5;N:100%TW:5;N:85%TM:5;N:90%TM@100:3", encoded)
        assertEquals(mixedPlan, SetPlan.decode(encoded))

        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val seeds = SetStructure.forRoutine(
            plan = mixedPlan,
            targetSets = 4,
            previous = emptyList(),
            autoOneRmKg = WeightUnit.LB.toKg(300.0),
            autoTrainingMaxKg = WeightUnit.LB.toKg(270.0),
            autoWorkingWeightKg = WeightUnit.LB.toKg(225.0),
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        // 50% of 225 = 112.5 -> 115 lb; 100% of 225 = 225 lb; 85% of 270 TM = 229.5 -> 230 lb; 90% of 100 kg custom TM = 90 kg (~198.4 -> 200 lb)
        assertEquals(115.0, WeightUnit.LB.fromKg(seeds[0].weightKg), 0.1)
        assertEquals(225.0, WeightUnit.LB.fromKg(seeds[1].weightKg), 0.1)
        assertEquals(230.0, WeightUnit.LB.fromKg(seeds[2].weightKg), 0.1)
        assertEquals(200.0, WeightUnit.LB.fromKg(seeds[3].weightKg), 0.1)
    }

    @Test fun `training max and working weight auto-derive from 1RM`() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val oneRmKg = WeightUnit.LB.toKg(225.0)

        // 90% of 225 lb = 202.5 lb -> rounds to 205 lb on 5 lb barbell increments
        val tmKg = SetStructure.deriveTrainingMaxKg(oneRmKg, Equipment.BARBELL, settings)
        assertEquals(205.0, WeightUnit.LB.fromKg(tmKg), 0.1)

        // Working weight derives from first working set's reps (ignoring warmup reps): 225 / (1 + 8/30) = 177.6 -> 180 lb
        val plan8 = listOf(
            PlannedSet(SetType.WARMUP, reps = 12, oneRmPercent = 50.0, percentBase = PercentBase.WORKING_WEIGHT),
            PlannedSet(SetType.NORMAL, reps = 8, oneRmPercent = 100.0, percentBase = PercentBase.WORKING_WEIGHT),
        )
        val ww8Kg = SetStructure.deriveWorkingWeightKg(oneRmKg, plan8, Equipment.BARBELL, settings)
        assertEquals(180.0, WeightUnit.LB.fromKg(ww8Kg), 0.1)

        // When no working reps are specified, falls back to 5 reps: 225 / (1 + 5/30) = 192.85 -> 195 lb
        val planNoReps = listOf(
            PlannedSet(SetType.NORMAL, oneRmPercent = 100.0, percentBase = PercentBase.WORKING_WEIGHT),
        )
        val wwDefaultKg = SetStructure.deriveWorkingWeightKg(oneRmKg, planNoReps, Equipment.BARBELL, settings)
        assertEquals(195.0, WeightUnit.LB.fromKg(wwDefaultKg), 0.1)
        assertEquals(0.0, SetStructure.deriveWorkingWeightKg(0.0, plan8, Equipment.BARBELL, settings), 0.0)
    }

    @Test fun `training weight anchor encodes decodes seeds and syncs uncompleted sets including warmups`() {
        val plan = listOf(
            PlannedSet(SetType.WARMUP, reps = 5, oneRmPercent = 50.0, percentBase = PercentBase.WORKING_WEIGHT),
            PlannedSet(SetType.WARMUP, reps = 3, oneRmPercent = 75.0, percentBase = PercentBase.WORKING_WEIGHT),
            PlannedSet(SetType.NORMAL, reps = 5, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = true),
            PlannedSet(SetType.NORMAL, reps = 8, oneRmPercent = 85.0, percentBase = PercentBase.WORKING_WEIGHT),
        )
        val encoded = SetPlan.encode(plan)
        assertEquals("W:50%TW:5;W:75%TW:3;N:TW:5;N:85%TW:8", encoded)
        assertEquals(plan, SetPlan.decode(encoded))

        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val seeds = SetStructure.forRoutine(
            plan = plan,
            targetSets = 2,
            previous = emptyList(),
            autoWorkingWeightKg = WeightUnit.LB.toKg(200.0),
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        // With an unseeded TW anchor set, all sets start at 0 kg in workout while keeping their %TW percentages
        assertEquals(0.0, seeds[0].weightKg, 0.0)
        assertEquals(50.0, seeds[0].trainingWeightPercent ?: 0.0, 0.0)
        assertEquals(true, seeds[2].isTrainingWeight)
        assertEquals(85.0, seeds[3].trainingWeightPercent ?: 0.0, 0.0)

        // When user enters 200 lb into the TW set during workout, warmups + backoffs fill in (already-completed warmups stay untouched)
        val liveSets = seeds.mapIndexed { idx, s ->
            com.naryzach.ironlog.data.db.SetEntity(
                id = "s$idx",
                workoutExerciseId = "e1",
                position = idx,
                weightKg = if (idx == 0) WeightUnit.LB.toKg(95.0) else s.weightKg,
                reps = s.reps,
                type = s.type,
                completed = idx == 0,
                isTrainingWeight = s.isTrainingWeight,
                trainingWeightPercent = s.trainingWeightPercent,
            )
        }
        val synced = SetStructure.syncFromTrainingWeight(liveSets, WeightUnit.LB.toKg(200.0), Equipment.BARBELL, settings)
        assertEquals(listOf("s1", "s3"), synced.map { it.id })
        assertEquals(150.0, WeightUnit.LB.fromKg(synced[0].weightKg), 0.1) // 75% of 200
        assertEquals(170.0, WeightUnit.LB.fromKg(synced[1].weightKg), 0.1) // 85% of 200
    }

    @Test fun `training max sets keep default weights and sync uncompleted sets when changed`() {
        val plan = listOf(
            PlannedSet(SetType.WARMUP, reps = 5, oneRmPercent = 40.0, percentBase = PercentBase.TRAINING_MAX),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 65.0, percentBase = PercentBase.TRAINING_MAX),
            PlannedSet(SetType.NORMAL, reps = 5, oneRmPercent = 75.0, percentBase = PercentBase.TRAINING_MAX),
            PlannedSet(SetType.NORMAL, weightKg = WeightUnit.LB.toKg(90.0), reps = 10),
        )
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val defaultTmKg = WeightUnit.LB.toKg(200.0)
        val seeds = SetStructure.forRoutine(
            plan = plan,
            targetSets = 3,
            previous = emptyList(),
            autoTrainingMaxKg = defaultTmKg,
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        assertEquals(40.0, seeds[0].trainingMaxPercent ?: 0.0, 0.0)
        assertEquals(80.0, WeightUnit.LB.fromKg(seeds[0].weightKg), 0.1)
        assertEquals(130.0, WeightUnit.LB.fromKg(seeds[1].weightKg), 0.1)
        assertEquals(150.0, WeightUnit.LB.fromKg(seeds[2].weightKg), 0.1)
        assertNull(seeds[3].trainingMaxPercent)

        val liveSets = seeds.mapIndexed { idx, s ->
            SetEntity(
                id = "tm$idx",
                workoutExerciseId = "e1",
                position = idx,
                weightKg = s.weightKg,
                reps = s.reps,
                type = s.type,
                completed = idx == 0,
                trainingMaxPercent = s.trainingMaxPercent,
            )
        }
        val updated = SetStructure.syncFromTrainingMax(liveSets, WeightUnit.LB.toKg(220.0), Equipment.BARBELL, settings)
        // Only uncompleted sets with trainingMaxPercent update (tm0 is completed, tm3 has null trainingMaxPercent)
        assertEquals(listOf("tm1", "tm2"), updated.map { it.id })
        assertEquals(145.0, WeightUnit.LB.fromKg(updated[0].weightKg), 0.1) // 65% of 220 = 143 -> 145
        assertEquals(165.0, WeightUnit.LB.fromKg(updated[1].weightKg), 0.1) // 75% of 220 = 165

        val reverted = SetStructure.syncFromTrainingMax(
            sets = liveSets.map { u -> updated.firstOrNull { it.id == u.id } ?: u },
            trainingMaxKg = defaultTmKg,
            equipment = Equipment.BARBELL,
            settings = settings,
        )
        assertEquals(130.0, WeightUnit.LB.fromKg(reverted[0].weightKg), 0.1)
        assertEquals(150.0, WeightUnit.LB.fromKg(reverted[1].weightKg), 0.1)
    }
}
