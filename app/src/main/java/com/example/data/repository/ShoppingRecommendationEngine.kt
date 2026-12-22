package com.example.data.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingRecommendation
import com.example.domain.model.UserProfile

/** Local, data-backed wardrobe-gap suggestions used alongside optional Gemini summaries. */
internal object ShoppingRecommendationEngine {
    private val targetCategories = listOf("Tops", "Bottoms", "Outerwear", "Shoes", "Accessories")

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
        val counts = wardrobe.groupingBy { normalizeCategory(it.category) }.eachCount()
        val focus = focusCategory?.takeUnless { it.isBlank() || it.equals("All", true) }?.let(::normalizeCategory)
        val missingCategories = targetCategories.filter { (counts[it] ?: 0) == 0 }
        val recommendationCategories = targetCategories.filter { category ->
            category in missingCategories || category == focus
        }.take(5)

        val preferredColors = (
            profile?.recommendedColors.orEmpty() +
                profile?.favoriteColors.orEmpty() +
                feedback["likedColors"].orEmpty().sortedByDescending { it.second }.map { it.first }
            )
            .filter(String::isNotBlank)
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
        val avoidedColors = (
            profile?.colorsToAvoid.orEmpty() +
                profile?.avoidedColors.orEmpty() +
                feedback["dislikedColors"].orEmpty().map { it.first }
            )
            .map(String::lowercase)
            .toSet()
        val feedbackStyle = feedback["likedStyles"].orEmpty()
            .maxByOrNull { it.second }?.first
            .orEmpty()
        val preferredStyle = feedbackStyle.takeIf(String::isNotBlank)
            ?: profile?.stylePreferences?.firstOrNull(String::isNotBlank)
            ?: "Smart Casual"
        val defaultColor = preferredColors.firstOrNull { it.lowercase() !in avoidedColors } ?: "Versatile neutral"
        val availableBudget = budget.coerceAtLeast(0.0)
        val categoryBudget = if (recommendationCategories.isEmpty()) 0.0 else availableBudget / recommendationCategories.size

        val recommendations = recommendationCategories.map { category ->
            val count = counts[category] ?: 0
            val info = categoryGapDetails(category, occasion, weather, count == 0)
            val color = preferredColors.firstOrNull {
                it.lowercase() !in avoidedColors && (it.lowercase() in info.defaultColor.lowercase() ||
                    info.defaultColor.equals("Versatile neutral", true))
            } ?: defaultColor.takeIf { it != "Versatile neutral" } ?: info.defaultColor
            val compatibleItems = wardrobe
                .filter { normalizeCategory(it.category) != category }
                .take(5)
                .map { item -> "${item.color} ${item.name.ifBlank { item.category }}" }
            val combinations = wardrobe.count { normalizeCategory(it.category) != category }
            ShoppingRecommendation(
                name = info.name,
                category = category,
                priority = info.priority,
                why = info.why,
                suggestedColor = color,
                suggestedStyle = preferredStyle,
                budgetTarget = categoryBudget,
                compatibleItems = compatibleItems,
                outfitCombinationCount = combinations,
                affordableAlternatives = listOf("Versatile staple option", "Budget-friendly alternative")
            )
        }.sortedBy { recommendation ->
            when (recommendation.priority.uppercase()) {
                "HIGH" -> 1
                "MEDIUM" -> 2
                else -> 3
            }
        }

        val duplicateNotes = wardrobe.groupBy {
            "${normalizeCategory(it.category)}_${it.color.trim().lowercase()}_${it.style.trim().lowercase()}"
        }.values
            .filter { it.size > 1 }
            .map { items ->
                val item = items.first()
                "Multiple (${items.size}) similar ${item.color} ${item.category} (${item.style}) items found."
            }
        val categorySummary = counts.entries
            .sortedByDescending { it.value }
            .joinToString { "${it.value} ${it.key}" }
            .ifBlank { "0 items" }
        val context = listOfNotNull(occasion.takeIf(String::isNotBlank), weather?.takeIf(String::isNotBlank))
            .joinToString(" · ")
        val summary = when {
            wardrobe.isEmpty() ->
                "Your closet is empty. Here are essential category gap recommendations to build a versatile wardrobe${if (context.isBlank()) "" else " for $context"}."
            recommendations.isEmpty() ->
                "No obvious category gaps were found in your saved wardrobe${if (context.isBlank()) "" else " for $context"}."
            else ->
                "Wardrobe contains ${wardrobe.size} items ($categorySummary). Identified ${recommendations.size} category gap recommendations${if (context.isBlank()) "" else " for $context"}."
        }
        return ShoppingAnalysis(summary, duplicateNotes, recommendations)
    }

    private fun normalizeCategory(category: String): String {
        val value = category.trim().lowercase()
        return when {
            value.contains("top") || value.contains("shirt") || value.contains("sweater") ||
                value.contains("hoodie") || value.contains("blouse") || value.contains("knitwear") -> "Tops"
            value.contains("bottom") || value.contains("pant") || value.contains("jean") ||
                value.contains("trouser") || value.contains("short") || value.contains("skirt") -> "Bottoms"
            value.contains("outerwear") || value.contains("jacket") || value.contains("coat") ||
                value.contains("blazer") -> "Outerwear"
            value.contains("shoe") || value.contains("boot") || value.contains("sneaker") ||
                value.contains("sandal") || value.contains("heel") -> "Shoes"
            value.contains("accessor") || value.contains("watch") || value.contains("bag") ||
                value.contains("belt") || value.contains("hat") || value.contains("jewelry") -> "Accessories"
            else -> category.trim().ifBlank { "Other" }
        }
    }

    private fun categoryGapDetails(
        category: String,
        occasion: String,
        weather: String?,
        isMissing: Boolean
    ): CategoryGapInfo {
        val cold = weather?.lowercase()?.let {
            listOf("cold", "rain", "snow", "winter").any(it::contains)
        } == true
        val reasonPrefix = if (isMissing) "You have no" else "You are exploring"
        return when (category) {
            "Outerwear" -> CategoryGapInfo(
                name = if (cold) "Insulated Winter Coat"
                else if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Structured Tailored Blazer"
                else "Versatile Casual Jacket",
                why = "$reasonPrefix outerwear items saved. Adding one can complete layered outfits for $occasion.",
                defaultColor = "Navy",
                priority = if (cold) "HIGH" else "MEDIUM"
            )
            "Shoes" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Classic Formal Shoes"
                else if (occasion.equals("Sport", true)) "Performance Running Shoes"
                else "Clean Minimalist Sneakers",
                why = "$reasonPrefix footwear items found for $occasion.",
                defaultColor = "White",
                priority = "HIGH"
            )
            "Bottoms" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Tailored Trousers"
                else "Versatile Dark Denim Jeans",
                why = "$reasonPrefix bottoms recorded. A versatile pair can work with saved tops.",
                defaultColor = "Dark Blue",
                priority = "HIGH"
            )
            "Tops" -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true) || occasion.equals("Work", true)) "Crisp Oxford Shirt"
                else "Classic Crewneck Top",
                why = "$reasonPrefix tops saved for $occasion.",
                defaultColor = "White",
                priority = "HIGH"
            )
            else -> CategoryGapInfo(
                name = if (occasion.equals("Formal", true)) "Leather Belt or Watch" else "Everyday Canvas Bag",
                why = "$reasonPrefix accessories saved to complement $occasion outfits.",
                defaultColor = "Black",
                priority = "MEDIUM"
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
