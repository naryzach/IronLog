package com.naryzach.ironlog.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseNamingTest {
    private fun title(name: String, eq: Equipment) = ExerciseNaming.title(name, eq).let { it.name to it.equipment }

    @Test fun `equipment in parentheses moves to the info line`() {
        assertEquals("Leg Press" to "Machine", title("Leg Press (Machine)", Equipment.MACHINE))
        assertEquals("Incline Bench Press" to "Dumbbell", title("Incline Bench Press (Dumbbell)", Equipment.DUMBBELL))
        assertEquals("Bench Press - Close Grip" to "Dumbbell", title("Bench Press - Close Grip (Dumbbell)", Equipment.DUMBBELL))
        assertEquals("Lat Pushdown" to "Cable", title("Lat Pushdown (Cable)", Equipment.CABLE))
        assertEquals("Chest Fly" to "Band", title("Chest Fly (Band)", Equipment.BAND))
    }

    @Test fun `the parenthesised equipment wins over a vaguer stored type`() {
        assertEquals("Seated Calf Raise" to "Plate loaded", title("Seated Calf Raise (Plate Loaded)", Equipment.OTHER))
        assertEquals("Squat" to "Bodyweight", title("Squat (Bodyweight)", Equipment.BODYWEIGHT))
        assertEquals("Press" to "Smith machine", title("Press (Smith Machine)", Equipment.SMITH))
    }

    @Test fun `other parentheses stay in the name`() {
        assertEquals("Knee Raise (Captain's Chair)" to "Other", title("Knee Raise (Captain's Chair)", Equipment.OTHER))
        assertEquals("Turkish Get-Up (Squat style)" to "Kettlebell", title("Turkish Get-Up (Squat style)", Equipment.KETTLEBELL))
        assertEquals("Running (Treadmill)" to "Bodyweight", title("Running (Treadmill)", Equipment.BODYWEIGHT))
    }

    @Test fun `built in names that start with the equipment are shown the same way`() {
        assertEquals("Bench Press" to "Barbell", title("Barbell Bench Press", Equipment.BARBELL))
        assertEquals("Incline Bench Press" to "Dumbbell", title("Dumbbell Incline Bench Press", Equipment.DUMBBELL))
        assertEquals("Chest Press" to "Machine", title("Machine Chest Press", Equipment.MACHINE))
        assertEquals("Leg Press" to "Smith machine", title("Smith Machine Leg Press", Equipment.SMITH))
        assertEquals("Squat" to "Dumbbell", title("Dumbbell Squat", Equipment.DUMBBELL))
        assertEquals("Deadlift" to "Barbell", title("Barbell Deadlift", Equipment.BARBELL))
        // a bare "Curl" or "Row" would say too little, so those keep their equipment word
        assertEquals("EZ-Bar Curl" to "EZ bar", title("EZ-Bar Curl", Equipment.EZ_BAR))
        assertEquals("Dumbbell Curl" to "Dumbbell", title("Dumbbell Curl", Equipment.DUMBBELL))
        assertEquals("Barbell Row" to "Barbell", title("Barbell Row", Equipment.BARBELL))
    }

    @Test fun `names where the equipment is part of the movement are left alone`() {
        assertEquals("Kettlebell Swing" to "Kettlebell", title("Kettlebell Swing", Equipment.KETTLEBELL))
        assertEquals("Trap Bar Deadlift" to "Trap bar", title("Trap Bar Deadlift", Equipment.TRAP_BAR))
        assertEquals("Band Pull Apart" to "Band", title("Band Pull Apart", Equipment.BAND))
        // a lone vague word would say nothing ("Raise"), so it keeps the equipment
        assertEquals("Dumbbell Raise" to "Dumbbell", title("Dumbbell Raise", Equipment.DUMBBELL))
        // the leading word only counts when it matches the stored equipment
        assertEquals("Cable Crossover" to "Machine", title("Cable Crossover", Equipment.MACHINE))
    }

    @Test fun `plain names and odd input are safe`() {
        assertEquals("Pull-Up" to "Bodyweight", title("Pull-Up", Equipment.BODYWEIGHT))
        assertEquals("(Machine)" to "Machine", title("(Machine)", Equipment.MACHINE))
        assertEquals("  Plank " .trim() to "Bodyweight", title("  Plank ", Equipment.BODYWEIGHT))
    }

    @Test fun `different equipment gives the same title with a different info line`() {
        val barbell = title("Bench Press (Barbell)", Equipment.BARBELL)
        val dumbbell = title("Dumbbell Bench Press", Equipment.DUMBBELL)
        assertEquals(barbell.first, dumbbell.first)
        assertEquals("Barbell", barbell.second)
        assertEquals("Dumbbell", dumbbell.second)
    }
}
