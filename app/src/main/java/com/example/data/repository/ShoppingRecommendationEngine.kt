package com.example.data.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingRecommendation
import com.example.domain.model.UserProfile

/** Local wardrobe-gap suggestions used when no shopping model service is configured. */
internal object ShoppingRecommendationEngine {
    private val wardrobeCategories = listOf("Tops", "Bottoms", "Outerwear", "Shoes", "Accessories")

    fun analyze(
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?,
        feedback: Map<String, List<Pair<String, Int>>>
    ): ShoppingAnalysis {
        val existingCategories = wardrobe.map { it.category.trim() }
            .filter(String::isNotEmpty)
        val requested = focusCategory?.trim()?.takeIf(String::isNotEmpty)
        val categories = if (requested != null) listOf(requested) else wardrobeCategories
        val missing = categories.filter { category ->
            existingCategories.none { it.equals(category, ignoreCase = true) }
        }
        val style = profile?.stylePreferences?.firstOrNull().orEmpty().ifBlank { "Versatile" }
        val color = profile?.favoriteColors?.firstOrNull().orEmpty().ifBlank { "Versatile neutral" }
        val perCategoryBudget = if (missing.isEmpty()) 0.0 else budget.coerceAtLeast(0.0) / missing.size
        val recommendations = missing.take(if (wardrobe.isEmpty()) 4 else 3).map { category ->
            ShoppingRecommendation(
                name = "$category wardrobe staple",
                category = category,
                priority = "HIGH",
                why = "Your wardrobe has no $category items recorded for $occasion.",
                suggestedColor = color,
                suggestedStyle = style,
                budgetTarget = perCategoryBudget,
                compatibleItems = wardrobe.take(5).map { it.name },
                outfitCombinationCount = wardrobe.size
            )
        }
        val context = listOfNotNull(weather?.takeIf(String::isNotBlank), occasion.takeIf(String::isNotBlank))
            .joinToString(" for ")
        val summary = when {
            recommendations.isEmpty() -> "No obvious category gaps were found in the saved wardrobe${if (context.isBlank()) "" else " for $context"}."
            else -> "Found ${recommendations.size} wardrobe ${if (recommendations.size == 1) "gap" else "gaps"}${if (context.isBlank()) "" else " for $context"}. These are category suggestions, not verified products or prices."
        }
        val duplicates = existingCategories.groupingBy { it.lowercase() }
            .eachCount().filterValues { it > 1 }.keys.map { "Several saved items are listed in the $it category." }
        return ShoppingAnalysis(summary, duplicates, recommendations)
    }
}
