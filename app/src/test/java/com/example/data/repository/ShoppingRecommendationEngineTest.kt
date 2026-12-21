package com.example.data.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.UserProfile
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingRecommendationEngineTest {

    @Test
    fun analyze_emptyWardrobe_returnsDefaultGapRecommendations() {
        val analysis = ShoppingRecommendationEngine.analyze(
            wardrobe = emptyList(),
            profile = null,
            budget = 100.0,
            currency = "USD",
            occasion = "Everyday",
            weather = null,
            focusCategory = null,
            feedback = emptyMap()
        )

        assertNotNull(analysis)
        assertTrue(analysis.summary.contains("empty"))
        assertTrue(analysis.recommendations.isNotEmpty())
    }

    @Test
    fun analyze_populatedWardrobe_identifiesMissingCategories() {
        val wardrobe = listOf(
            ClothingItem(name = "Blue Shirt", category = "Tops", color = "Blue", style = "Casual"),
            ClothingItem(name = "Black Jeans", category = "Bottoms", color = "Black", style = "Casual")
        )

        val analysis = ShoppingRecommendationEngine.analyze(
            wardrobe = wardrobe,
            profile = UserProfile(recommendedColors = listOf("Navy", "White")),
            budget = 200.0,
            currency = "USD",
            occasion = "Work",
            weather = "Cold 10°C",
            focusCategory = null,
            feedback = emptyMap()
        )

        assertNotNull(analysis)
        val recommendedCategories = analysis.recommendations.map { it.category }
        assertTrue(recommendedCategories.contains("Outerwear"))
        assertTrue(recommendedCategories.contains("Shoes"))
    }
}
