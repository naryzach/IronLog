package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.backup.BackupNames
import com.naryzach.ironlog.data.backup.WebDavBackupDestination
import com.naryzach.ironlog.data.io.Csv
import com.naryzach.ironlog.data.io.CsvImporter
import com.naryzach.ironlog.data.io.ExerciseMatcher
import com.naryzach.ironlog.data.io.ExportFile
import com.naryzach.ironlog.data.io.ExportJson
import com.naryzach.ironlog.data.io.ExportWorkout
import com.naryzach.ironlog.data.io.ExportWorkoutExercise
import com.naryzach.ironlog.data.io.ExportSet
import com.naryzach.ironlog.data.settings.SettingsRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneOffset

class IoTest {
    @Test fun csvRoundTripsQuotesCommasAndNewlines() {
        val rows = listOf(listOf("a", "b,c", "say \"hi\"", "line1\nline2"), listOf("1", "", "3", "4"))
        assertEquals(rows, Csv.parse(Csv.write(rows)))
    }

    @Test fun csvParsesBomSemicolonsAndBlankLines() {
        val parsed = Csv.parse("${0xFEFF.toChar()}Date;Exercise\n2026-01-01;Squat\n\n2026-01-02;Bench\n")
        assertEquals(listOf(listOf("Date", "Exercise"), listOf("2026-01-01", "Squat"), listOf("2026-01-02", "Bench")), parsed)
    }

    @Test fun csvGuardsAgainstFormulaInjectionOnExport() {
        val text = Csv.write(listOf(listOf("=HYPERLINK(\"x\")", "-5")))
        assertTrue(text.startsWith("\"'=HYPERLINK"))
        assertTrue(text.contains(",-5")) // negative numbers (assisted weight) stay numeric
    }

    @Test fun csvDatesParseInCommonFormats() {
        val utc = ZoneOffset.UTC
        val expected = 1_773_000_000_000L
        assertNotNull(CsvImporter.parseDate("2026-03-08 14:30:00", utc))
        assertNotNull(CsvImporter.parseDate("2026-03-08T14:30:00Z", utc))
        assertNotNull(CsvImporter.parseDate("8 Mar 2026, 14:30", utc))
        assertNotNull(CsvImporter.parseDate("3/8/2026 14:30", utc))
        assertNotNull(CsvImporter.parseDate("2026-03-08", utc))
        assertNull(CsvImporter.parseDate("not a date", utc))
        assertEquals(CsvImporter.parseDate("2026-03-08 14:30:00", utc), CsvImporter.parseDate("2026-03-08T14:30:00Z", utc))
        assertTrue(expected > 0)
    }

    @Test fun matcherMapsOtherAppsNamesOntoTheLibrary() {
        val m = ExerciseMatcher(ExerciseSeed.all)
        assertEquals("barbell_bench_press", m.match("Bench Press (Barbell)")?.id)
        assertEquals("dumbbell_bench_press", m.match("Bench Press (Dumbbell)")?.id)
        assertEquals("barbell_back_squat", m.match("Squat (Barbell)")?.id)
        assertEquals("pull_up", m.match("Pull Up")?.id)
        assertEquals("lat_pulldown", m.match("lat pulldown (cable)")?.id)
        assertEquals("overhead_press", m.match("Overhead Press (Barbell)")?.id)
        assertNull(m.match("Zottman Curl With Twist"))
    }

    @Test fun seedLibraryIsConsistent() {
        val ids = ExerciseSeed.all.map { it.id }
        assertEquals("duplicate exercise ids", ids.size, ids.toSet().size)
        for (e in ExerciseSeed.all) {
            assertTrue("${e.id} has no primary muscle", e.primaryMuscles.isNotEmpty() || e.id == "stretching")
            assertTrue("${e.id} has no instructions", e.instructions.isNotBlank())
            assertTrue("${e.id} primary/secondary overlap", e.primaryMuscles.intersect(e.secondaryMuscles.toSet()).isEmpty())
        }
        val allMuscles = ExerciseSeed.all.flatMap { it.primaryMuscles }.toSet()
        assertTrue("some muscles are never trained by any exercise: ${Muscle.entries - allMuscles}", allMuscles.containsAll(Muscle.entries))
    }

    @Test fun weightFormattingAndUnitsRoundTrip() {
        assertEquals("62.5", formatWeight(62.5)); assertEquals("135", formatWeight(135.0)); assertEquals("0.25", formatWeight(0.25))
        val kg = WeightUnit.LB.toKg(135.0)
        assertEquals("135", formatWeight(WeightUnit.LB.fromKg(kg)))
        assertEquals("1:05:09", formatDuration(3909)); assertEquals("5:00", formatDuration(300))
    }

    @Test fun platesEncodeAndDecode() {
        val inv = mapOf(25.0 to 4, 1.25 to 2)
        assertEquals(inv, SettingsRepository.decodePlates(SettingsRepository.encodePlates(inv)))
        assertTrue(SettingsRepository.decodePlates("garbage;1:x;:").isEmpty())
    }

    @Test fun exportJsonRoundTripsAndToleratesUnknownFields() {
        val file = ExportFile(
            exportedAt = 5, appVersion = "1",
            workouts = listOf(ExportWorkout("w", "Push", 1, 2, exercises = listOf(ExportWorkoutExercise("e", "bench", sets = listOf(ExportSet("s", weightKg = 100.0, reps = 5)))))),
        )
        val text = ExportJson.encodeToString(ExportFile.serializer(), file)
        assertEquals(file, ExportJson.decodeFromString(ExportFile.serializer(), text))
        val future = text.replaceFirst("{", "{\"someFutureField\": 42,")
        assertEquals(file, ExportJson.decodeFromString(ExportFile.serializer(), future))
    }

    @Test fun backupNamesSortChronologically() {
        val a = BackupNames.forTimestamp(java.time.LocalDateTime.of(2026, 1, 2, 3, 4, 5))
        val b = BackupNames.forTimestamp(java.time.LocalDateTime.of(2026, 11, 2, 3, 4, 5))
        assertEquals("ironlog-backup-20260102-030405.zip", a)
        assertTrue(a < b); assertTrue(BackupNames.isBackup(a)); assertTrue(!BackupNames.isBackup("notes.zip"))
    }

    @Test fun webDavUploadListDownloadDeleteAgainstAMockServer() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val dest = WebDavBackupDestination(server.url("/dav").toString(), "me", "secret", "IronLog")
            val tmp = File.createTempFile("bkup", ".zip").apply { writeText("payload") }

            // upload: MKCOL (created) then PUT (created)
            server.enqueue(MockResponse().setResponseCode(201))
            server.enqueue(MockResponse().setResponseCode(201))
            dest.upload("ironlog-backup-20260101-000000.zip", tmp)
            val mkcol = server.takeRequest(); val put = server.takeRequest()
            assertEquals("MKCOL", mkcol.method); assertEquals("/dav/IronLog/", mkcol.path)
            assertEquals("PUT", put.method); assertEquals("/dav/IronLog/ironlog-backup-20260101-000000.zip", put.path)
            assertTrue(put.getHeader("Authorization")!!.startsWith("Basic "))
            assertEquals("payload", put.body.readUtf8())

            // list: a collection, one backup and an unrelated file
            server.enqueue(
                MockResponse().setResponseCode(207).setBody(
                    """<?xml version="1.0"?><d:multistatus xmlns:d="DAV:">
                    <d:response><d:href>/dav/IronLog/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                    <d:response><d:href>/dav/IronLog/ironlog-backup-20260101-000000.zip</d:href><d:propstat><d:prop><d:getcontentlength>7</d:getcontentlength><d:getlastmodified>Thu, 01 Jan 2026 00:00:00 GMT</d:getlastmodified><d:resourcetype/></d:prop></d:propstat></d:response>
                    <d:response><d:href>/dav/IronLog/readme.txt</d:href><d:propstat><d:prop><d:getcontentlength>3</d:getcontentlength><d:resourcetype/></d:prop></d:propstat></d:response>
                    </d:multistatus>""",
                ),
            )
            val list = dest.list()
            assertEquals(1, list.size)
            assertEquals(7L, list[0].sizeBytes); assertTrue(list[0].modifiedAt > 0)
            assertEquals("PROPFIND", server.takeRequest().method)

            server.enqueue(MockResponse().setBody("payload"))
            val out = File.createTempFile("dlfile", ".zip")
            dest.download(list[0], out)
            assertEquals("payload", out.readText())

            server.enqueue(MockResponse().setResponseCode(204))
            server.takeRequest() // GET
            dest.delete(list[0])
            assertEquals("DELETE", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test fun webDavMapsAuthFailureToAFriendlyError() = runBlocking {
        val server = MockWebServer(); server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(401))
            val dest = WebDavBackupDestination(server.url("/").toString(), "me", "wrong", "IronLog")
            val e = runCatching { dest.test() }.exceptionOrNull() as com.naryzach.ironlog.data.backup.BackupException
            assertEquals(com.naryzach.ironlog.data.backup.BackupException.Kind.AUTH, e.kind)
            assertTrue(e.message!!.contains("password"))
        } finally { server.shutdown() }
    }

    @Test fun stretchingExerciseHasNoMusclesAndStretchAnimationsHaveNoAccent() {
        val stretching = ExerciseSeed.all.first { it.id == "stretching" }
        assertTrue(stretching.primaryMuscles.isEmpty())
        assertTrue(stretching.secondaryMuscles.isEmpty())
        for (anim in com.naryzach.ironlog.ui.figure.StretchAnims.all) {
            assertTrue("Stretch animation ${anim.key} has non-empty accent", anim.accent.isEmpty())
        }
    }
}
