package com.example.khuraak

import com.example.khuraak.domain.LabelParser
import com.example.khuraak.domain.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelParserTest {

    /** Builds OCR lines for a table: each row is label + values, laid out in columns. */
    private fun table(vararg rows: List<String>, splitColumns: Boolean): List<OcrLine> {
        val out = mutableListOf<OcrLine>()
        rows.forEachIndexed { i, cells ->
            val top = 100 + i * 40
            if (splitColumns) {
                // OCR returned each column separately: separate lines at the same height
                cells.forEachIndexed { c, text -> out += OcrLine(text, 20 + c * 300, top + (c % 2) * 3, 260 + c * 300, top + 30) }
            } else {
                out += OcrLine(cells.joinToString(" "), 20, top, 900, top + 30)
            }
        }
        return out.shuffled(java.util.Random(7))   // block order from OCR isn't reliable
    }

    private val cornitosLike = arrayOf(
        listOf("Nutritional Information", "Per 100 g", "Per Serving (30 g)", "%RDA*"),
        listOf("Energy (kcal)", "512", "154", "8%"),
        listOf("Protein (g)", "6.8", "2.0"),
        listOf("Carbohydrate (g)", "60.5", "18.2"),
        listOf("of which Total Sugars (g)", "2.1", "0.6"),
        listOf("Total Fat (g)", "26.9", "8.1", "12%"),
        listOf("Saturated Fat (g)", "11.2", "3.4"),
        listOf("Net Wt. 150 g"),
    )

    @Test fun readsTableWhenColumnsComeBackSeparately() {
        val r = LabelParser.parse(table(*cornitosLike, splitColumns = true))
        assertEquals(512.0, r.kcal!!, 0.01)
        assertEquals(6.8, r.proteinG!!, 0.01)
        assertEquals(60.5, r.carbsG!!, 0.01)
        assertEquals(26.9, r.fatG!!, 0.01)       // total fat, not saturated
        assertEquals(2.1, r.sugarG!!, 0.01)
        assertEquals(150.0, r.packG!!, 0.01)
        assertEquals(4, r.foundCount)
    }

    @Test fun readsTableFromWholeLines() {
        val r = LabelParser.parse(table(*cornitosLike, splitColumns = false))
        assertEquals(512.0, r.kcal!!, 0.01)
        assertEquals(26.9, r.fatG!!, 0.01)
    }

    @Test fun picksPer100gColumnWhenServingComesFirst() {
        val rows = listOf(
            "Nutrition Facts  Per Serving (25 g)  Per 100 g",
            "Energy  120 kcal  480 kcal",
            "Protein  2.5 g  10 g",
            "Carbohydrate  15 g  60 g",
            "Total Fat  5.5 g  22 g",
        )
        val r = LabelParser.parseRows(rows)
        assertEquals(480.0, r.kcal!!, 0.01)
        assertEquals(10.0, r.proteinG!!, 0.01)
        assertEquals(22.0, r.fatG!!, 0.01)
    }

    @Test fun convertsKilojoulesWhenNoKcal() {
        val r = LabelParser.parseRows(listOf("Per 100 g", "Energy 2000 kJ", "Protein 10 g"))
        assertEquals(478.0, r.kcal!!, 1.0)
    }

    @Test fun prefersKcalOverKjOnSameRow() {
        val r = LabelParser.parseRows(listOf("Per 100 g", "Energy 2140 kJ / 512 kcal"))
        assertEquals(512.0, r.kcal!!, 0.01)
    }

    @Test fun fixesCommonOcrSlips() {
        val r = LabelParser.parseRows(listOf("Per 100g", "Energy (kca1) 5O2", "Protein 7,5 g"))
        assertEquals(502.0, r.kcal!!, 0.01)
        assertEquals(7.5, r.proteinG!!, 0.01)
    }

    @Test fun flagsServingOnlyTables() {
        val r = LabelParser.parseRows(listOf("Serving size 30 g", "Per serving", "Energy 150 kcal"))
        assertTrue(r.perServingOnly)
    }

    @Test fun nothingFoundOnNonLabelPhoto() {
        val r = LabelParser.parseRows(listOf("CORNITOS", "Nacho Crisps", "Cheese & Herbs"))
        assertEquals(0, r.foundCount)
        assertNull(r.kcal)
    }

    @Test fun netQuantityInKg() =
        assertEquals(1000.0, LabelParser.parseRows(listOf("Net Quantity: 1 kg")).packG!!, 0.01)
}
