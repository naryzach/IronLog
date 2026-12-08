package com.naryzach.ironlog.data.io

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Decides whether a JSON file may be imported as IronLog data, before anything on the phone is touched. */
object ImportGuard {

    /**
     * True only when the file says so itself. [ExportFile.format] has a default, so after decoding, any JSON
     * object at all looks like an export; every export IronLog has written carries the key.
     */
    fun isIronLogExport(text: String): Boolean = runCatching {
        val format = (ExportJson.parseToJsonElement(text) as? JsonObject)?.get("format")
        (format as? JsonPrimitive)?.contentOrNull == ExportFile.FORMAT
    }.getOrDefault(false)

    /**
     * Why [file] must not be imported, or null when it may be.
     *
     * @param declared the result of [isIronLogExport] for the file's text.
     * @param workoutsHere workouts on this phone, all of which "replace everything" would delete.
     */
    fun refusal(file: ExportFile, declared: Boolean, mode: ImportMode, workoutsHere: Int): String? {
        val hasContent = file.workouts.isNotEmpty() || file.routines.isNotEmpty() || file.programs.isNotEmpty()
        return when {
            !declared && (mode == ImportMode.REPLACE || !hasContent) ->
                "That file isn't an IronLog export, so nothing was changed."
            mode == ImportMode.REPLACE && file.workouts.isEmpty() && workoutsHere > 0 ->
                "That file has no workouts in it, so \"Replace everything\" would delete yours ($workoutsHere) " +
                    "and put none back. Nothing was changed. Choose \"Merge\" to add what it does contain."
            else -> null
        }
    }
}
