package com.naryzach.ironlog.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The plates to hang on each end of a bar (or dumbbell handle) for a requested total weight.
 *
 * All weights are in the user's display unit (kg or lb) - plate inventories are unit specific.
 */
data class PlateLoad(
    val target: Double,
    val bar: Double,
    /** Plates for ONE side, heaviest first (i.e. the order they go on, starting next to the bar's shoulder). */
    val perSide: List<Double>,
    /** What the bar actually weighs with these plates on it. */
    val total: Double,
    /** True when [total] equals the requested [target]. */
    val exact: Boolean,
    /** True when the request was lighter than the empty bar. */
    val belowBar: Boolean,
) {
    val difference: Double get() = total - target

    /** (plate weight, count) pairs for one side, heaviest first. */
    val grouped: List<Pair<Double, Int>>
        get() = perSide.groupingBy { it }.eachCount().toList().sortedByDescending { it.first }
}

/**
 * Works out plate loads from the plates you actually own.
 *
 * Uses the fewest plates possible; when several combinations need the same number of plates it picks the one
 * with the heaviest plates closest to the center (25+5+1.25, not 15+15+1.25) - the way people load a bar.
 */
object PlateCalculator {
    private const val SCALE = 100 // work in 1/100ths so 1.25 / 2.5 / 0.5 plates are exact integers
    private const val INF = Int.MAX_VALUE / 2
    private const val MAX_CELLS = 4_000_000L

    /**
     * @param inventory total number of plates owned per plate weight (pairs = count / 2)
     */
    fun compute(target: Double, bar: Double, inventory: Map<Double, Int>): PlateLoad {
        if (target <= bar + 1e-9) {
            return PlateLoad(target, bar, emptyList(), bar, exact = abs(target - bar) < 1e-9, belowBar = target < bar - 1e-9)
        }
        val solver = Solver(inventory)
        val wantUnits = ((target - bar) / 2 * SCALE).roundToInt()
        val reached = solver.nearest(wantUnits)
        return PlateLoad(
            target = target,
            bar = bar,
            perSide = solver.platesFor(reached),
            total = bar + 2 * reached.toDouble() / SCALE,
            exact = reached == wantUnits,
            belowBar = false,
        )
    }

    /**
     * The next loadable total strictly above (direction > 0) or below (direction < 0) [current],
     * or null when nothing further can be built from the inventory.
     */
    fun step(current: Double, bar: Double, inventory: Map<Double, Int>, direction: Int): Double? {
        val solver = Solver(inventory)
        val curUnits = (((current - bar) / 2) * SCALE).roundToInt()
        return if (direction > 0) {
            solver.nextAbove(curUnits)?.let { bar + 2 * it.toDouble() / SCALE }
        } else {
            if (current <= bar + 1e-9) null else bar + 2 * solver.nextBelow(curUnits).toDouble() / SCALE
        }
    }

    private class Solver(inventory: Map<Double, Int>) {
        /** Each owned pair as an individual 0/1 item (its per-side weight), heaviest first. */
        private val items: IntArray
        private val maxUnits: Int

        init {
            val list = ArrayList<Int>()
            inventory.entries.sortedByDescending { it.key }.forEach { (w, count) ->
                val units = (w * SCALE).roundToInt()
                if (units > 0) repeat(count / 2) { list.add(units) }
            }
            items = list.toIntArray()
            maxUnits = items.sum()
        }

        /** best[i][s] = fewest plates from items i.. that sum to exactly s (INF if impossible). */
        private var best: Array<IntArray>? = null
        private var builtLimit = -1

        private fun build(limitWanted: Int) {
            val limit = limitWanted.coerceIn(0, maxUnits)
            if (limit <= builtLimit && best != null) return
            if (items.size.toLong() * (limit + 1) > MAX_CELLS) {
                // Absurd request: only consider "everything you own" and each prefix of it (coarse but safe).
                val coarse = Array(items.size + 1) { IntArray(0) }
                best = coarse; builtLimit = -2
                return
            }
            val table = Array(items.size + 1) { IntArray(limit + 1) { INF } }
            table[items.size][0] = 0
            for (i in items.indices.reversed()) {
                val w = items[i]
                val next = table[i + 1]
                val cur = table[i]
                for (s in 0..limit) {
                    var v = next[s]
                    if (s >= w && next[s - w] + 1 < v) v = next[s - w] + 1
                    cur[s] = v
                }
            }
            best = table; builtLimit = limit
        }

        private fun reachable(s: Int): Boolean = best!![0].let { s in it.indices && it[s] < INF }

        private fun coarseSums(): List<Int> {
            val sums = ArrayList<Int>(); var acc = 0
            sums.add(0)
            for (w in items) { acc += w; sums.add(acc) }
            return sums
        }

        fun nearest(wantUnits: Int): Int {
            build(wantUnits + (items.firstOrNull() ?: 0) * 2)
            if (builtLimit == -2) return coarseSums().filter { it <= wantUnits }.maxOrNull() ?: 0
            val limit = builtLimit
            if (wantUnits > limit) return limit.let { l -> (l downTo 0).first { reachable(it) } }
            if (reachable(wantUnits)) return wantUnits
            var lower = wantUnits
            while (lower > 0 && !reachable(lower)) lower--
            var upper = wantUnits + 1
            while (upper <= limit && !reachable(upper)) upper++
            val upperOk = upper <= limit
            return if (!upperOk || (wantUnits - lower) <= (upper - wantUnits)) lower else upper
        }

        fun nextAbove(units: Int): Int? {
            build(units + (items.firstOrNull() ?: 0) * 2)
            if (builtLimit == -2) return coarseSums().firstOrNull { it > units }
            var s = units + 1
            while (s <= builtLimit) { if (reachable(s)) return s; s++ }
            return null
        }

        fun nextBelow(units: Int): Int {
            build(units)
            if (builtLimit == -2) return coarseSums().filter { it < units }.maxOrNull() ?: 0
            var s = (units - 1).coerceAtMost(builtLimit)
            while (s > 0) { if (reachable(s)) return s; s-- }
            return 0
        }

        fun platesFor(units: Int): List<Double> {
            if (units <= 0) return emptyList()
            if (builtLimit == -2) { // coarse: the heaviest prefix of your plates that fits
                var acc = 0
                return items.takeWhile { w -> (acc + w <= units).also { if (it) acc += w } }.map { it.toDouble() / SCALE }
            }
            val table = best!!
            val result = ArrayList<Double>()
            var s = units
            for (i in items.indices) {
                if (s <= 0) break
                val w = items[i]
                // take this plate when doing so still reaches the optimal plate count (heaviest first wins ties)
                if (s >= w && table[i + 1][s - w] + 1 == table[i][s]) { result.add(w.toDouble() / SCALE); s -= w }
            }
            return result
        }
    }
}
