package com.example.data.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingRecommendation
import com.example.domain.model.UserProfile

/** Local wardrobe-gap suggestions used when no shopping model service is configured. */
internal object ShoppingRecommendationEngine {
    private val wardrobeCategories = listOf("Tops", "Bottoms", "Outerwear", "Shoes", "Accessories")
object ShoppingRecommendationEngine {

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
        val recommendations = missing.take(3).map { category ->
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
        val categoryCounts = wardrobe.groupingBy { normalizeCategory(it.category) }.eachCount()
        val wardrobeSummary = categoryCounts.entries
            .sortedByDescending { it.value }
            .joinToString { "${it.value} ${it.key}" }
            .ifBlank { "0 items" }

        val duplicateNotes = mutableListOf<String>()
        val groupedDuplicates = wardrobe.groupBy {
            "${it.category.trim().lowercase()}_${it.color.trim().lowercase()}_${it.style.trim().lowercase()}"
        }
        groupedDuplicates.forEach { (_, items) ->
            if (items.size > 1) {
                val first = items.first()
                duplicateNotes.add("Multiple (${items.size}) similar ${first.color} ${first.category} (${first.style}) items found.")
            }
        }

        val preferredColors = (profile?.recommendedColors.orEmpty() + profile?.favoriteColors.orEmpty())
            .filter { it.isNotBlank() }
            .distinct()
        val avoidedColors = (profile?.colorsToAvoid.orEmpty() + profile?.avoidedColors.orEmpty())
            .map { it.lowercase() }
            .toSet()

        fun pickColor(defaultColor: String): String {
            val candidate = preferredColors.firstOrNull { it.lowercase() !in avoidedColors }
            return candidate ?: defaultColor
        }

        val preferredStyle = profile?.stylePreferences?.firstOrNull { it.isNotBlank() } ?: "Smart Casual"

        val recommendations = mutableListOf<ShoppingRecommendation>()
        val targetCategories = listOf("Tops", "Bottoms", "Outerwear", "Shoes", "Accessories")
        val availableBudget = budget.coerceAtLeast(0.0)

        for (cat in targetCategories) {
            val count = categoryCounts[cat] ?: 0
            val isFocus = focusCategory != null && (focusCategory.equals("All", true) || focusCategory.equals(cat, true))

            if (count == 0 || isFocus) {
                val (recName, whyText, defaultColor, priority) = getCategoryGapDetails(cat, count, occasion, weather)
                val color = pickColor(defaultColor)
                val compatibleNames = wardrobe
                    .filter { normalizeCategory(it.category) != cat }
                    .take(3)
                    .map { "${it.color} ${it.name.ifBlank { it.category }}" }
                val combinations = wardrobe.count { normalizeCategory(it.category) != cat }

                val targetAllocation = if (availableBudget > 0) {
                    when (priority) {
                        "High" -> availableBudget * 0.4
                        "Medium" -> availableBudget * 0.25
                        else -> availableBudget * 0.15
                    }
                } else 0.0

                recommendations.add(
                    ShoppingRecommendation(
                        name = recName,
                        category = cat,
                        priority = priority,
                        why = whyText,
                        suggestedColor = color,
                        suggestedStyle = preferredStyle,
                        budgetTarget = targetAllocation,
                        compatibleItems = compatibleNames,
                        outfitCombinationCount = combinations,
                        affordableAlternatives = listOf("Versatile staple option", "Budget-friendly alternative")
                    )
                )
            }
        }

        val filteredRecommendations = if (!focusCategory.isNullOrBlank() && !focusCategory.equals("All", true)) {
            recommendations.filter { it.category.equals(focusCategory, true) }
        } else {
            recommendations
        }

        val sortedRecs = filteredRecommendations.sortedBy {
            when (it.priority) {
                "High" -> 1
                "Medium" -> 2
                else -> 3
            }
        }

        val summary = if (wardrobe.isEmpty()) {
            "Your closet is empty. Here are essential category gap recommendations to build a versatile wardrobe for $occasion."
        } else {
            "Wardrobe contains ${wardrobe.size} items ($wardrobeSummary). Identified ${sortedRecs.size} category gap recommendations for $occasion."
        }

        return ShoppingAnalysis(
            summary = summary,
            duplicateNotes = duplicateNotes,
            recommendations = sortedRecs
        )
    }

    private fun normalizeCategory(category: String): String {
        val cat = category.trim().lowercase()
        return when {
            cat.contains("top") || cat.contains("shirt") || cat.contains("sweater") || cat.contains("hoodie") || cat.contains("blouse") -> "Tops"
            cat.contains("bottom") || cat.contains("pant") || cat.contains("jean") || cat.contains("trouser") || cat.contains("short") || cat.contains("skirt") -> "Bottoms"
            cat.contains("outerwear") || cat.contains("jacket") || cat.contains("coat") || cat.contains("blazer") -> "Outerwear"
            cat.contains("shoe") || cat.contains("boot") || cat.contains("sneaker") || cat.contains("sandal") -> "Shoes"
            cat.contains("accessory") || cat.contains("accessories") || cat.contains("watch") || cat.contains("bag") || cat.contains("belt") -> "Accessories"
            else -> category.ifBlank { "Other" }
        }
    }

    private fun getCategoryGapDetails(
        category: String,
        currentCount: Int,
        occasion: String,
        weather: String?
    ): CategoryGapInfo {
        val isCold = weather?.lowercase()?.let { it.contains("cold") || it.contains("rain") || it.contains("snow") || it.contains("winter") } == true
        return when (category) {
            "Outerwear" -> CategoryGapInfo(
                name = if (isCold) "Insulated Winter Coat" else if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Structured Tailored Blazer" else "Versatile Casual Jacket",
                why = "You have no outerwear items saved. Adding one will complete layered outfits for $occasion.",
                defaultColor = "Navy",
                priority = "High"
            )
            "Shoes" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Classic Leather Shoes" else if (occasion.equals("Sport", true)) "Performance Running Shoes" else "Clean Minimalist Sneakers",
                why = "No footwear items found in your closet. Essential for completing any outfit.",
                defaultColor = "White",
                priority = "High"
            )
            "Bottoms" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Tailored Trousers" else "Versatile Dark Denim Jeans",
                why = "No bottoms recorded in your closet. A foundational piece for pairing with tops.",
                defaultColor = "Dark Blue",
                priority = "High"
            )
            "Tops" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Crisp Oxford Shirt" else "Classic Crewneck Top",
                why = "No tops saved in your wardrobe. Adding tops creates multiple outfit combinations.",
                defaultColor = "White",
                priority = "High"
            )
            else -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true)) "Leather Belt & Watch" else "Everyday Canvas Bag",
                why = "Adding accessories elevates your basic $occasion looks.",
                defaultColor = "Black",
                priority = "Medium"
            )
        }
    }

    private data class CategoryGapInfo(
        val name: String,
        val why: String,
        val defaultColor: String,
        val priority: String
    )
}
