package com.example.data.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingRecommendation
import com.example.domain.model.UserProfile

/** Local wardrobe-gap suggestions used when no shopping model service is configured. */
internal object ShoppingRecommendationEngine {
    private val wardrobeCategories = listOf("Tops", "Bottoms", "Outerwear", "Shoes", "Accessories")

    @Suppress("UNUSED_PARAMETER")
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
        val categoryCounts = wardrobe.groupingBy { normalizeCategory(it.category) }.eachCount()
        val requestedCategory = focusCategory
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
            ?.let(::normalizeCategory)
        val missingCategories = wardrobeCategories
            .filter { (categoryCounts[it] ?: 0) == 0 }
            .filter { requestedCategory == null || it.equals(requestedCategory, ignoreCase = true) }

        val preferredColors = (profile?.recommendedColors.orEmpty() + profile?.favoriteColors.orEmpty())
            .filter(String::isNotBlank)
            .distinct()
        val avoidedColors = (profile?.colorsToAvoid.orEmpty() + profile?.avoidedColors.orEmpty())
            .map { it.lowercase() }
            .toSet()
        val preferredColor = preferredColors.firstOrNull { it.lowercase() !in avoidedColors }
        val preferredStyle = profile?.stylePreferences
            ?.firstOrNull(String::isNotBlank)
            ?: "Smart Casual"
        val availableBudget = budget.coerceAtLeast(0.0)
        val perCategoryBudget = if (missingCategories.isEmpty()) {
            0.0
        } else {
            availableBudget / missingCategories.size
        }

        val recommendations = missingCategories.map { category ->
            val details = categoryGapDetails(category, occasion, weather)
            val compatibleItems = wardrobe
                .filter { normalizeCategory(it.category) != category }
                .take(3)
                .map { item -> "${item.color} ${item.name.ifBlank { item.category }}" }
            ShoppingRecommendation(
                name = details.name,
                category = category,
                priority = details.priority,
                why = details.why,
                suggestedColor = preferredColor ?: details.defaultColor,
                suggestedStyle = preferredStyle,
                budgetTarget = perCategoryBudget,
                compatibleItems = compatibleItems,
                outfitCombinationCount = wardrobe.count { normalizeCategory(it.category) != category },
                affordableAlternatives = listOf(
                    "Versatile staple option",
                    "Budget-friendly alternative"
                )
            )
        }

        val duplicateNotes = wardrobe
            .groupBy {
                "${normalizeCategory(it.category)}_${it.color.trim().lowercase()}_${it.style.trim().lowercase()}"
            }
            .values
            .filter { it.size > 1 }
            .map { items ->
                val first = items.first()
                "Multiple (${items.size}) similar ${first.color} ${first.category} (${first.style}) items found."
            }

        val context = listOfNotNull(
            weather?.takeIf(String::isNotBlank),
            occasion.takeIf(String::isNotBlank)
        ).joinToString(" for ")
        val summary = when {
            wardrobe.isEmpty() ->
                "Your closet is empty. Here are essential category gap recommendations to build a versatile wardrobe for $occasion."
            recommendations.isEmpty() ->
                "No obvious category gaps were found in the saved wardrobe${if (context.isBlank()) "" else " for $context"}."
            else ->
                "Wardrobe contains ${wardrobe.size} items. Found ${recommendations.size} category gap recommendations${if (context.isBlank()) "" else " for $context"}. These are category suggestions, not verified products or prices."
        }

        return ShoppingAnalysis(
            summary = summary,
            duplicateNotes = duplicateNotes,
            recommendations = recommendations
        )
    }

    private fun normalizeCategory(category: String): String {
        val value = category.trim().lowercase()
        return when {
            value.contains("top") || value.contains("shirt") || value.contains("sweater") ||
                value.contains("hoodie") || value.contains("blouse") -> "Tops"
            value.contains("bottom") || value.contains("pant") || value.contains("jean") ||
                value.contains("trouser") || value.contains("short") || value.contains("skirt") -> "Bottoms"
            value.contains("outerwear") || value.contains("jacket") || value.contains("coat") ||
                value.contains("blazer") -> "Outerwear"
            value.contains("shoe") || value.contains("boot") || value.contains("sneaker") ||
                value.contains("sandal") -> "Shoes"
            value.contains("accessory") || value.contains("watch") || value.contains("bag") ||
                value.contains("belt") || value.contains("hat") -> "Accessories"
            else -> category.ifBlank { "Other" }
        }
    }

    private fun categoryGapDetails(
        category: String,
        occasion: String,
        weather: String?
    ): CategoryGapDetails {
        val isCold = weather?.lowercase()?.let {
            it.contains("cold") || it.contains("rain") || it.contains("snow") || it.contains("winter")
        } == true
        val isFormal = occasion.equals("Formal", ignoreCase = true) ||
            occasion.equals("Work", ignoreCase = true)

        return when (category) {
            "Outerwear" -> CategoryGapDetails(
                name = if (isCold) "Insulated Winter Coat"
                    else if (isFormal) "Structured Tailored Blazer"
                    else "Versatile Casual Jacket",
                why = "You have no outerwear items saved. Adding one completes layered outfits for $occasion.",
                defaultColor = "Navy",
                priority = "High"
            )
            "Shoes" -> CategoryGapDetails(
                name = if (isFormal) "Classic Leather Shoes"
                    else if (occasion.equals("Sport", ignoreCase = true)) "Performance Running Shoes"
                    else "Clean Minimalist Sneakers",
                why = "No footwear items were found in your closet. Shoes complete an outfit for $occasion.",
                defaultColor = "White",
                priority = "High"
            )
            "Bottoms" -> CategoryGapDetails(
                name = if (isFormal) "Tailored Trousers" else "Versatile Dark Denim Jeans",
                why = "No bottoms are recorded in your closet. They pair with your saved tops.",
                defaultColor = "Dark Blue",
                priority = "High"
            )
            "Tops" -> CategoryGapDetails(
                name = if (isFormal) "Crisp Oxford Shirt" else "Classic Crewneck Top",
                why = "No tops are saved in your wardrobe for $occasion.",
                defaultColor = "White",
                priority = "High"
            )
            else -> CategoryGapDetails(
                name = if (isFormal) "Leather Belt & Watch" else "Everyday Canvas Bag",
                why = "An accessory can complete your $occasion looks.",
                defaultColor = "Black",
                priority = "Medium"
            )
        }
    }

    private data class CategoryGapDetails(
        val name: String,
        val why: String,
        val defaultColor: String,
        val priority: String
    )
}
