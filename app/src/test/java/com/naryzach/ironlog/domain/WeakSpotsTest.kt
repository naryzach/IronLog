package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.ExerciseLibrary
import com.naryzach.ironlog.data.ExerciseSeed
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WeakSpotsTest {
    /** The real thing: the curated list plus the big library, as installed on a phone. */
    private val everything: List<ExerciseEntity> by lazy {
        ExerciseSeed.all + ExerciseLibrary.parse(File("src/main/assets/${ExerciseLibrary.ASSET}").readText())
    }

    private fun ex(
        id: String, name: String = id, equipment: Equipment = Equipment.BARBELL, muscles: List<Muscle> = listOf(Muscle.TRAPS),
        secondary: List<Muscle> = emptyList(), track: TrackType = TrackType.WEIGHT_REPS, favorite: Boolean = false, archived: Boolean = false,
    ) = ExerciseEntity(id, name, equipment, track, muscles, secondary, isFavorite = favorite, isArchived = archived)

    @Test fun `with no history at all the suggestion is made of ordinary gym exercises`() {
        val s = WeakSpots.suggest(emptyMap(), everything, emptyMap(), target = 10.0 * 30 / 7)
        println("no history -> " + s.exercises.joinToString { "${it.first.label}: ${it.second.name} (${it.second.equipment})" })
        assertEquals("one exercise per weak muscle", WeakSpots.MAX_MUSCLES, s.exercises.size)
        for ((muscle, e) in s.exercises) {
            assertTrue("${e.name} is not a common piece of equipment (${e.equipment}) for ${muscle.label}", e.equipment != Equipment.OTHER)
            assertTrue("${e.name} is a stretch", "stretch" !in e.name.lowercase())
            assertTrue("${e.name} does not train ${muscle.label}", muscle in e.primaryMuscles)
        }
    }

    @Test fun `the hand-picked exercises are preferred to library ones when they train the muscle`() {
        val s = WeakSpots.suggest(emptyMap(), everything, emptyMap(), target = 10.0 * 30 / 7)
        val curatedIds = ExerciseSeed.all.map { it.id }.toSet()
        val curatedMuscles = ExerciseSeed.all.flatMap { it.primaryMuscles }.toSet()
        for ((muscle, e) in s.exercises) {
            if (muscle in curatedMuscles) assertTrue("${e.name} (${e.id}) is a library exercise although a curated one exists for ${muscle.label}", e.id in curatedIds)
        }
    }

    /** Every muscle well trained (100 sets) except the ones named, which get the given number. */
    private fun onlyWeak(vararg weak: Pair<Muscle, Double>): Map<Muscle, Double> = Muscle.entries.associateWith { 100.0 } + weak

    @Test fun `the least worked muscles come first and the ones already trained are left alone`() {
        val sets = onlyWeak(Muscle.TRAPS to 0.0, Muscle.CALVES to 2.0, Muscle.BICEPS to 5.0)
        val s = WeakSpots.suggest(sets, everything, emptyMap(), target = 10.0 * 30 / 7)
        assertEquals(listOf(Muscle.TRAPS, Muscle.CALVES, Muscle.BICEPS), s.targetMuscles.map { it.first })
        assertEquals(listOf(Muscle.TRAPS, Muscle.CALVES, Muscle.BICEPS), s.exercises.map { it.first })
    }

    @Test fun `when everything is well trained it still suggests the five lowest rather than nothing`() {
        val sets = Muscle.entries.withIndex().associate { (i, m) -> m to 100.0 + i }
        val s = WeakSpots.suggest(sets, everything, emptyMap(), target = 10.0 * 30 / 7)
        assertEquals(Muscle.entries.take(WeakSpots.MAX_MUSCLES), s.targetMuscles.map { it.first })
    }

    @Test fun `an exercise the person really does beats one they never logged`() {
        val usual = ex("custom_usual", equipment = Equipment.CABLE)
        val stranger = ex("shrug", equipment = Equipment.BARBELL)   // curated id and the best equipment, but never logged
        val s = WeakSpots.suggest(onlyWeak(Muscle.TRAPS to 0.0), listOf(stranger, usual), mapOf("custom_usual" to 30), target = 10.0)
        assertEquals("custom_usual", s.exercises.first().second.id)
    }

    @Test fun `a favourite wins a tie`() {
        val plain = ex("a_plain", equipment = Equipment.DUMBBELL)
        val fav = ex("b_fav", equipment = Equipment.DUMBBELL, favorite = true)
        assertEquals("b_fav", WeakSpots.suggest(onlyWeak(Muscle.TRAPS to 0.0), listOf(plain, fav), emptyMap(), 10.0).exercises.single().second.id)
    }

    @Test fun `equal scores are broken alphabetically so the answer is stable`() {
        val a = ex("a", name = "Alpha Shrug", equipment = Equipment.DUMBBELL)
        val b = ex("b", name = "Bravo Shrug", equipment = Equipment.DUMBBELL)
        val weak = onlyWeak(Muscle.TRAPS to 0.0)
        val forward = WeakSpots.suggest(weak, listOf(a, b), emptyMap(), 10.0).exercises.first().second.id
        val backward = WeakSpots.suggest(weak, listOf(b, a), emptyMap(), 10.0).exercises.first().second.id
        assertEquals("a", forward)
        assertEquals(forward, backward)
    }

    @Test fun `unusual equipment and stretches lose to a plain lift`() {
        val stones = ex("x_stones", name = "Atlas Stones", equipment = Equipment.OTHER, secondary = listOf(Muscle.LATS, Muscle.CHEST))
        val stretch = ex("x_stretch", name = "Trap Stretch", equipment = Equipment.BODYWEIGHT, track = TrackType.DURATION)
        val shrug = ex("x_shrug", name = "Dumbbell Shrug", equipment = Equipment.DUMBBELL)
        val weak = onlyWeak(Muscle.TRAPS to 0.0, Muscle.LATS to 0.0, Muscle.CHEST to 0.0)
        assertEquals("x_shrug", WeakSpots.suggest(weak, listOf(stones, stretch, shrug), emptyMap(), 10.0).exercises.first().second.id)
    }

    @Test fun `archived exercises are never suggested and an exercise is not suggested twice`() {
        val gone = ex("gone", archived = true)
        val shared = ex("shared", muscles = listOf(Muscle.TRAPS, Muscle.LATS))
        val s = WeakSpots.suggest(onlyWeak(Muscle.TRAPS to 0.0, Muscle.LATS to 0.0), listOf(gone, shared), emptyMap(), 10.0)
        assertFalse(s.exercises.any { it.second.id == "gone" })
        assertEquals("the one shared exercise is used once", 1, s.exercises.size)
    }

    @Test fun `a muscle with no exercise at all is skipped instead of failing`() {
        val s = WeakSpots.suggest(onlyWeak(Muscle.CHEST to 0.0, Muscle.LATS to 1.0), listOf(ex("only", muscles = listOf(Muscle.CHEST))), emptyMap(), 10.0)
        assertEquals(listOf(Muscle.CHEST), s.exercises.map { it.first })
        assertEquals(listOf(Muscle.CHEST, Muscle.LATS), s.targetMuscles.map { it.first }.take(2))
    }
}
