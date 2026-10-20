package com.example.khuraak.domain

import kotlin.math.max
import kotlin.math.min

/** One recognised line of text and where it sits on the photo (pixels). */
data class OcrLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY: Double get() = (top + bottom) / 2.0
    val height: Int get() = bottom - top
}

/** What could be read from a nutrition label. Values are per 100 g; null = not found. */
data class LabelReading(
    val kcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val sugarG: Double?,
    val packG: Double?,
    val perServingOnly: Boolean,     // table had no per-100 g column; values may be per serving
) {
    val foundCount: Int get() = listOf(kcal, proteinG, carbsG, fatG).count { it != null }
}

/**
 * Reads Indian / international nutrition tables from OCR output.
 *
 * Steps: rebuild table rows from line positions (OCR often returns the label
 * column and the number columns as separate blocks), find the per-100 g column,
 * then read energy, protein, carbohydrate, fat and sugar from their rows.
 */
object LabelParser {

    /** Groups lines whose vertical centres line up into rows, each sorted left to right. */
    fun rows(lines: List<OcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.filter { it.text.isNotBlank() }.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in sorted) {
            val row = rows.lastOrNull()
            val sameRow = row != null && row.any { other ->
                val tolerance = 0.5 * min(other.height, line.height).coerceAtLeast(1)
                kotlin.math.abs(other.centerY - line.centerY) <= tolerance
            }
            if (sameRow) row!!.add(line) else rows.add(mutableListOf(line))
        }
        return rows.map { r -> r.sortedBy { it.left }.joinToString("  ") { it.text } }
    }

    fun parse(lines: List<OcrLine>): LabelReading = parseRows(rows(lines))

    fun parseRows(rows: List<String>): LabelReading {
        val norm = rows.map { normalise(it) }
        // Which number column holds per-100 g? Look at the header row(s).
        val header = norm.firstOrNull { it.contains("100") && (it.contains("per") || it.contains("/")) }
        val per100Column = header?.let { per100ColumnIndex(it) } ?: 0
        val perServingOnly = header == null && norm.any { it.contains("per serving") || it.contains("serving size") }

        fun valueFor(vararg keys: String, exclude: List<String> = emptyList()): Double? {
            val row = norm.firstOrNull { r -> keys.any { k -> r.startsWithWord(k) || r.contains(" $k") } &&
                exclude.none { r.contains(it) } } ?: return null
            val nums = numbersAfterLabel(row)
            return nums.getOrNull(per100Column) ?: nums.firstOrNull()
        }

        val kcal = energyKcal(norm, per100Column)
        val protein = valueFor("protein")
        val carbs = valueFor("carbohydrate", "carbohydrates", "total carbohydrate", "carbs")
        val fat = valueFor("total fat", "fat", exclude = listOf("saturated", "trans", "mono", "poly"))
        val sugar = valueFor("total sugars", "sugars", "sugar", exclude = listOf("added"))
            ?: valueFor("sugar")
        return LabelReading(kcal, protein, carbs, fat, sugar, packGrams(norm), perServingOnly)
    }

    // ---------- helpers ----------

    private val number = Regex("""(\d+(?:\.\d+)?)""")

    /** Lowercase, fix common OCR slips (O->0 in numbers, commas as decimals). */
    private fun normalise(s: String): String = s.lowercase()
        .replace(Regex("""(?<=\d)[oO](?=\d|\b)"""), "0")
        .replace(Regex("""(?<=\d),(?=\d)"""), ".")
        .replace("kca1", "kcal").replace("kcai", "kcal")
        .replace(Regex("""\s+"""), " ").trim()

    private fun String.startsWithWord(k: String) = startsWith(k)

    /** Numbers that appear after the row's label text (skips digits inside the label like "per 100 g"). */
    private fun numbersAfterLabel(row: String): List<Double> {
        val firstDigit = row.indexOfFirst { it.isDigit() }
        if (firstDigit < 0) return emptyList()
        val tail = row.substring(firstDigit)
        return number.findAll(tail)
            .filterNot { m -> isPercent(tail, m.range.last) }                 // skip "%RDA" columns
            .map { it.value.toDouble() }.toList()
    }

    private fun isPercent(s: String, endIndex: Int): Boolean =
        s.substring(endIndex + 1).trimStart().startsWith("%")

    /** Header like "nutrients per 100 g per serving (30 g) %rda": per-100 g is the Nth amount column. */
    private fun per100ColumnIndex(header: String): Int {
        val columns = Regex("""per\s*\d+\s*(g|ml)|per serving|serving|/\s*100\s*(g|ml)|100\s*(g|ml)""")
            .findAll(header).map { it.value }.toList()
        val idx = columns.indexOfFirst { it.contains("100") }
        return max(0, idx)
    }

    private fun energyKcal(rows: List<String>, per100Column: Int): Double? {
        val energyRows = rows.filter { it.contains("energy") || it.contains("calorie") || it.contains("kcal") }
        for (row in energyRows) {
            // "energy 2140 kj / 512 kcal" or "energy (kcal) 512 154": take kcal values in order
            val kcalValues = Regex("""(\d+(?:\.\d+)?)\s*kcal""").findAll(row).map { it.groupValues[1].toDouble() }.toList()
            if (kcalValues.isNotEmpty()) return kcalValues.getOrNull(per100Column) ?: kcalValues.first()
            if (row.contains("kcal") || row.contains("calorie")) {
                val nums = numbersAfterLabel(row)
                (nums.getOrNull(per100Column) ?: nums.firstOrNull())?.let { return it }
            }
            val kj = Regex("""(\d+(?:\.\d+)?)\s*kj""").findAll(row).map { it.groupValues[1].toDouble() }.toList()
            if (kj.isNotEmpty()) return (kj.getOrNull(per100Column) ?: kj.first()) / 4.184
        }
        return null
    }

    /** "Net Wt. 150 g", "Net Quantity: 60g", "net weight 1 kg". */
    private fun packGrams(rows: List<String>): Double? {
        val r = Regex("""net\s*(wt|weight|quantity|qty)\.?\s*:?\s*(\d+(?:\.\d+)?)\s*(kg|g|ml|l)\b""")
        for (row in rows) {
            val m = r.find(row) ?: continue
            val v = m.groupValues[2].toDouble()
            return when (m.groupValues[3]) { "kg", "l" -> v * 1000; else -> v }
        }
        return null
    }
}
