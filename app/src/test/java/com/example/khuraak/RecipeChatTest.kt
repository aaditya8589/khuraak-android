package com.example.khuraak

import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.RecipeChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeChatTest {
    private val lib = RecipeFixture.all
    private fun ask(t: String, diet: DietType = DietType.VEG, goal: Goal = Goal.CUT, left: Int? = 1200, protein: Int? = 60) =
        RecipeChat.reply(t, lib, diet, goal, left, protein)

    @Test fun readsHinglishCravings() {
        val c = RecipeChat.read("kuch chatpata aur teekha khana hai")
        assertEquals(setOf("chatpata", "spicy"), c.tags)
        assertTrue(c.unknown.isEmpty())
        assertEquals(setOf("sweet", "chocolate"), RecipeChat.read("chocolate wala kuch meetha").tags)
        assertEquals("breakfast", RecipeChat.read("nashta mein kya banau").meal)
    }

    @Test fun chatpataOnACutGivesLightChaats() {
        val r = ask("kuch chatpata chahiye")
        assertFalse(r.needsAi)
        assertEquals(3, r.suggestions.size)
        assertTrue(r.suggestions.all { "chatpata" in it.recipe.tags })
        assertTrue(r.suggestions.all { it.nutrients.kcal < 350 })
        assertTrue(r.suggestions.first().recipe.proteinPer100Kcal >= 5)
    }

    @Test fun bulkGetsBiggerPortions() {
        val r = ask("chatpata", goal = Goal.BULK, left = 2500)
        assertTrue(r.suggestions.any { it.servings > 1.0 || it.nutrients.kcal >= 400 })
        assertTrue(r.suggestions.first().why.isNotEmpty())
    }

    @Test fun dietIsAHardFilter() {
        assertTrue(ask("spicy dinner", diet = DietType.VEG).suggestions.all { it.recipe.diet == "veg" })
        assertTrue(ask("spicy dinner", diet = DietType.EGG).suggestions.none { it.recipe.diet == "nonveg" })
        val jain = ask("chatpata", diet = DietType.JAIN).suggestions
        assertTrue(jain.all { it.recipe.jain })
        // non-veg users can get chicken when they ask for it
        assertTrue(ask("chicken spicy", diet = DietType.NON_VEG).suggestions.all { it.recipe.diet == "nonveg" })
    }

    @Test fun namedIngredientIsRespected() {
        val r = ask("paneer kuch spicy")
        assertTrue(r.suggestions.isNotEmpty())
        assertTrue(r.suggestions.all { s -> s.recipe.ingredients.any { it.name.lowercase().contains("paneer") } })
    }

    @Test fun sweetChocolateCraving() {
        val r = ask("chocolate craving ho rahi hai")
        assertTrue(r.suggestions.all { "chocolate" in it.recipe.tags })
    }

    @Test fun unknownDishGoesToAi() {
        val r = ask("healthy pizza recipe")
        assertTrue(r.needsAi)
        assertEquals("healthy pizza recipe", r.aiQuery)
        // vegetarian asking for chicken: nothing allowed in the library has it, so the AI is asked
        assertTrue(ask("chicken tikka", diet = DietType.VEG).needsAi)
    }

    @Test fun vagueQuestionStillAnswersFromLibrary() {
        val r = ask("kuch suggest karo")
        assertFalse(r.needsAi)
        assertEquals(3, r.suggestions.size)
    }

    @Test fun warnsWhenOverTodaysBudget() {
        val r = ask("comfort dinner", left = 200)
        assertTrue(r.suggestions.isNotEmpty())
        assertTrue(r.suggestions.any { it.nutrients.kcal <= 300 } || r.suggestions.any { it.why.contains("left today") })
    }

    @Test fun askingAgainGivesNewIdeas() {
        val first = ask("kuch chatpata chahiye").suggestions.map { it.recipe.id }.toSet()
        val again = RecipeChat.reply("kuch chatpata chahiye", lib, DietType.VEG, Goal.CUT, 1200, 60, shown = first)
        assertTrue(again.suggestions.none { it.recipe.id in first })
    }
}
