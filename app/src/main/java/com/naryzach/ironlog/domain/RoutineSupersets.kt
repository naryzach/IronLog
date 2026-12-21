package com.naryzach.ironlog.domain

import java.util.UUID

/**
 * Supersets in a routine, on the list of superset ids of its exercises in order (null = a normal exercise).
 * Same rule as a workout: exercises that share an id and sit next to each other are one superset; an id on a lone
 * exercise, or on exercises that have been separated, is not a superset any more and is cleared on save.
 */
object RoutineSupersets {
    /** The supersets: index ranges of two or more neighbors that share an id. */
    fun runs(ids: List<String?>): List<IntRange> {
        val out = ArrayList<IntRange>()
        var i = 0
        while (i < ids.size) {
            val id = ids[i]
            var j = i + 1
            if (id != null) while (j < ids.size && ids[j] == id) j++
            if (id != null && j - i >= 2) out.add(i until j)
            i = j
        }
        return out
    }

    /** (position, size) of the superset the exercise at [index] is in, or null. */
    fun partOf(ids: List<String?>, index: Int): Pair<Int, Int>? =
        runs(ids).firstOrNull { index in it }?.let { (index - it.first + 1) to (it.last - it.first + 1) }

    /** The ids with every one that is not a real superset cleared. */
    fun normalize(ids: List<String?>): List<String?> {
        val keep = runs(ids).flatMap { it.toList() }.toHashSet()
        return ids.mapIndexed { i, id -> if (i in keep) id else null }
    }

    /**
     * Joins the exercise at [index] with the one below it: into the superset the upper one is already in, else the
     * lower one's, else a new one. Both supersets merge when they are different.
     */
    fun joinWithNext(ids: List<String?>, index: Int, newId: () -> String = { UUID.randomUUID().toString() }): List<String?> {
        if (index !in 0 until ids.lastIndex) return ids
        val upper = ids[index]
        val lower = ids[index + 1]
        val group = upper ?: lower ?: newId()
        return ids.mapIndexed { i, id ->
            when {
                i == index || i == index + 1 -> group
                id != null && (id == upper || id == lower) -> group
                else -> id
            }
        }
    }

    /** Takes the exercise at [index] out of its superset. */
    fun leave(ids: List<String?>, index: Int): List<String?> =
        if (index in ids.indices) ids.toMutableList().also { it[index] = null } else ids

    /** A fresh id for exercises that are added to a routine together as one superset. */
    fun newId(): String = UUID.randomUUID().toString()
}
