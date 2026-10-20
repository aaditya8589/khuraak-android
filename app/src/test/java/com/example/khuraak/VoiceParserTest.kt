package com.example.khuraak

import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.VoiceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceParserTest {
    private fun dish(id: String, name: String, unit: String, vararg aliases: String) =
        Dish(id, name, aliases.toList(), "x", "veg", unit, 100.0, 1.0, true, mapOf(OilLevel.NORMAL to Nutrients(100.0)))

    private val dishes = listOf(
        dish("NI001", "Roti", "piece", "chapati", "phulka"),
        dish("NI029", "Arhar dal tadka", "katori", "toor dal", "dal tadka", "peeli dal"),
        dish("NI034", "Dal makhani", "katori", "kali dal"),
        dish("NI021", "Plain rice", "katori", "chawal", "steamed rice"),
        dish("NI118", "Chaas", "glass", "buttermilk"),
        dish("NI008", "Aloo paratha", "piece", "alu paratha"),
        dish("NI007", "Plain paratha", "piece", "tawa paratha"),
        dish("NI085", "Raw paneer", "piece", "plain paneer"),
        dish("NI083", "Paneer bhurji", "katori"),
        dish("NI122", "Coffee with milk", "cup", "doodh coffee"),
        dish("NI098", "Boiled egg", "piece", "anda"),
    )

    private fun parse(s: String) = VoiceParser.parse(s, dishes)

    @Test fun hinglishCountsAndUnits() {
        val r = parse("do roti aur ek katori dal tadka aur ek glass chaas")
        assertEquals(listOf("Roti", "Arhar dal tadka", "Chaas"), r.items.map { it.dish.name })
        assertEquals(listOf(2.0, 1.0, 1.0), r.items.map { it.quantity })
        assertTrue(r.unmatched.isEmpty())
    }

    @Test fun digitsPluralsAndEnglish() {
        val r = parse("I had 3 rotis, 2 chapatis and 1 bowl of chawal")
        assertEquals(listOf("Roti", "Roti", "Plain rice"), r.items.map { it.dish.name })
        assertEquals(listOf(3.0, 2.0, 1.0), r.items.map { it.quantity })
    }

    @Test fun longestNameWins() {
        val r = parse("ek aloo paratha aur dal makhani")
        assertEquals(listOf("Aloo paratha", "Dal makhani"), r.items.map { it.dish.name })
        assertFalse(r.items.any { it.guessed })
    }

    @Test fun dishNameContainingWithIsNotSplit() =
        assertEquals("Coffee with milk", parse("one coffee with milk").items.single().dish.name)

    @Test fun gramsAndFractions() {
        val r = parse("200 gram paneer bhurji, dedh roti aur aadhi katori chawal")
        assertEquals(200.0, r.items[0].grams!!, 0.0)
        assertEquals(1.5, r.items[1].quantity, 0.0)
        assertEquals(0.5, r.items[2].quantity, 0.0)
        assertNull(r.items[1].grams)
    }

    @Test fun gluedDigits() = assertEquals(2.0, parse("2roti").items.single().quantity, 0.0)

    @Test fun rotiyan() = assertEquals("Roti", parse("teen rotiyan").items.single().dish.name)

    @Test fun looseWordsUseDefaultsMarkedAsGuess() {
        val r = parse("ek katori dal aur 2 ande")
        assertEquals("Arhar dal tadka", r.items[0].dish.name)
        assertTrue(r.items[0].guessed)
        assertEquals("Boiled egg", r.items[1].dish.name)
        assertEquals(2.0, r.items[1].quantity, 0.0)
    }

    @Test fun recentDishBeatsDefault() {
        val r = VoiceParser.parse("ek katori dal", dishes, recentIds = listOf("NI034"))
        assertEquals("Dal makhani", r.items.single().dish.name)
    }

    @Test fun unknownWordsReported() {
        val r = parse("do roti aur pizza")
        assertEquals(1, r.items.size)
        assertEquals(listOf("pizza"), r.unmatched)
    }

    @Test fun bestAlternative() {
        val best = VoiceParser.best(listOf("do rot ee", "do roti aur chaas"), dishes)!!
        assertEquals(2, best.items.size)
    }
}
