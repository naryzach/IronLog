package com.naryzach.ironlog.ui.workout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * A number you change with +/- should move the moment you tap, not after the database has written it and told the
 * screen. This follows what was just set straight away, and gives way to [fromDb] once it shows the same value (or
 * after a moment, so a change from somewhere else, say the watch, still comes through). Returns the value to show
 * and a function to call, alongside saving, when the user changes it. [key] says what the value belongs to (a set's
 * id): a different key starts clean.
 */
@Composable
fun <T : Any> rememberOptimistic(fromDb: T, key: Any? = null): Pair<T, (T) -> Unit> {
    var pending by remember(key) { mutableStateOf<T?>(null) }
    LaunchedEffect(fromDb, pending) { if (pending != null && pending == fromDb) pending = null }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(1_500)
            pending = null
        }
    }
    return (pending ?: fromDb) to { value -> pending = value }
}
