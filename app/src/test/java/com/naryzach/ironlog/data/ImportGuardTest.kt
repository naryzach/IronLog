package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.io.ExportFile
import com.naryzach.ironlog.data.io.ExportJson
import com.naryzach.ironlog.data.io.ExportRoutine
import com.naryzach.ironlog.data.io.ExportWorkout
import com.naryzach.ironlog.data.io.ImportGuard
import com.naryzach.ironlog.data.io.ImportMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportGuardTest {
    private val foreign = """{"app":"SomeOtherTracker","sessions":[{"day":1}]}"""
    private val workout = ExportWorkout("w1", "Push", 1_000L, 2_000L)
    private val routine = ExportRoutine("r1", "Push")

    private fun refusal(text: String, mode: ImportMode, here: Int) = ImportGuard.refusal(
        ExportJson.decodeFromString(ExportFile.serializer(), text), ImportGuard.isIronLogExport(text), mode, here,
    )

    private fun export(file: ExportFile) = ExportJson.encodeToString(ExportFile.serializer(), file)

    @Test fun onlyAFileThatNamesItselfIsAnIronLogExport() {
        // decoding alone can't tell: the format property has a default, so these all "decode as IronLog"
        assertFalse(ImportGuard.isIronLogExport(foreign))
        assertFalse(ImportGuard.isIronLogExport("{}"))
        assertFalse(ImportGuard.isIronLogExport("""{"format":"something-else"}"""))
        assertFalse(ImportGuard.isIronLogExport("[1,2]"))
        assertFalse(ImportGuard.isIronLogExport("not json"))
        assertTrue(ImportGuard.isIronLogExport(export(ExportFile())))
    }

    @Test fun anUnrelatedFileIsRefusedInBothModes() {
        assertNotNull(refusal(foreign, ImportMode.REPLACE, 180))
        assertNotNull(refusal(foreign, ImportMode.REPLACE, 0))
        assertNotNull(refusal(foreign, ImportMode.MERGE, 180))
        assertNotNull(refusal("{}", ImportMode.REPLACE, 180))
    }

    @Test fun aRealBackupStillRestores() {
        val text = export(ExportFile(workouts = listOf(workout), routines = listOf(routine)))
        assertNull(refusal(text, ImportMode.REPLACE, 180))
        assertNull(refusal(text, ImportMode.REPLACE, 0))
        assertNull(refusal(text, ImportMode.MERGE, 180))
    }

    @Test fun replaceNeverTradesWorkoutsForAFileWithNone() {
        val templates = export(ExportFile(routines = listOf(routine)))
        assertNotNull(refusal(templates, ImportMode.REPLACE, 180))
        assertNull(refusal(templates, ImportMode.MERGE, 180))
        assertNull(refusal(templates, ImportMode.REPLACE, 0))
    }

    @Test fun handWrittenContentWithoutTheMarkerCanOnlyBeMerged() {
        val text = """{"workouts":[{"id":"w1","name":"Push","startedAt":1000}]}"""
        assertNull(refusal(text, ImportMode.MERGE, 180))
        assertNotNull(refusal(text, ImportMode.REPLACE, 180))
    }
}
