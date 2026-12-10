package com.naryzach.ironlog.data.io

/** Minimal RFC-4180 CSV reader/writer (quoted fields, embedded commas / quotes / newlines, BOM, ; or tab delimiters). */
object Csv {
    fun write(rows: List<List<String>>): String = buildString {
        for (row in rows) {
            row.forEachIndexed { i, cell ->
                if (i > 0) append(',')
                append(escape(cell))
            }
            append("\r\n")
        }
    }

    private fun escape(cell: String): String {
        val needsQuotes = cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
            cell.startsWith(" ") || cell.endsWith(" ")
        // Neutralize spreadsheet formula injection for text cells that start with a formula character.
        val safe = if (cell.isNotEmpty() && cell[0] in "=+@" ) "'$cell" else cell
        return if (needsQuotes || safe != cell) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun parse(input: String): List<List<String>> {
        val text = input.removePrefix(0xFEFF.toChar().toString())
        val delimiter = detectDelimiter(text)
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        var cellStarted = false
        fun endCell() { row.add(cell.toString()); cell.clear(); cellStarted = false }
        fun endRow() {
            endCell()
            if (!(row.size == 1 && row[0].isEmpty())) rows.add(row)
            row = ArrayList()
        }
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else inQuotes = false
                } else cell.append(c)
            } else when {
                c == '"' && !cellStarted -> { inQuotes = true; cellStarted = true }
                c == delimiter -> endCell()
                c == '\r' -> { if (i + 1 < text.length && text[i + 1] == '\n') i++; endRow() }
                c == '\n' -> endRow()
                else -> { cell.append(c); cellStarted = true }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty() || cellStarted) endRow()
        return rows
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { d -> firstLine.count { it == d } }?.takeIf { d -> firstLine.contains(d) } ?: ','
    }
}
