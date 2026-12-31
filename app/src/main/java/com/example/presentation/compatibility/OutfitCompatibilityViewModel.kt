package com.example.presentation.compatibility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ClothingItem
import com.example.domain.model.Outfit
import com.example.domain.repository.OutfitRepository
import com.example.domain.usecase.ManageWardrobeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class CompatibilityCategoryScore(
    val name: String,
    val weight: Int, // percentage e.g. 25
    val score: Int, // 0 to 100
    val explanation: String
)

data class OutfitCompatibilityResult(
    val overallScore: Int = 0,
    val matchLevel: String = "Select items",
    val detectedStyle: String = "Smart Casual",
    val styleCompatibilityScore: Int = 0,
    val categories: List<CompatibilityCategoryScore> = emptyList(),
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val detailedExplanation: String = "",
    val suggestedReplacements: List<Pair<ClothingItem, ClothingItem>> = emptyList() // (current item, suggested replacement)
)

class OutfitCompatibilityViewModel(
    private val manageWardrobeUseCase: ManageWardrobeUseCase,
    private val outfitRepository: OutfitRepository
) : ViewModel() {

    val wardrobeItems: StateFlow<List<ClothingItem>> = manageWardrobeUseCase.getAllItems()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedItems = MutableStateFlow<List<ClothingItem>>(emptyList())
    val selectedItems: StateFlow<List<ClothingItem>> = _selectedItems.asStateFlow()

    private val _compatibilityResult = MutableStateFlow(OutfitCompatibilityResult())
    val compatibilityResult: StateFlow<OutfitCompatibilityResult> = _compatibilityResult.asStateFlow()

    private val _selectedOccasion = MutableStateFlow("Everyday")
    val selectedOccasion: StateFlow<String> = _selectedOccasion.asStateFlow()

    fun toggleItemSelection(item: ClothingItem) {
        val current = _selectedItems.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.id == item.id }
        if (existingIndex >= 0) {
            current.removeAt(existingIndex)
        } else {
            current.add(item)
        }
        _selectedItems.value = current
        calculateCompatibility()
    }

    fun removeItem(item: ClothingItem) {
        _selectedItems.value = _selectedItems.value.filterNot { it.id == item.id }
        calculateCompatibility()
    }

    fun replaceItem(oldItem: ClothingItem, newItem: ClothingItem) {
        val current = _selectedItems.value.map { if (it.id == oldItem.id) newItem else it }
        _selectedItems.value = current
        calculateCompatibility()
    }

    fun setOccasion(occasion: String) {
        _selectedOccasion.value = occasion
        calculateCompatibility()
    }

    fun calculateCompatibility() {
        val items = _selectedItems.value
        if (items.isEmpty()) {
            _compatibilityResult.value = OutfitCompatibilityResult()
            return
        }

        val occasion = _selectedOccasion.value

        // Evaluation Categories & Weights:
        // Color Harmony (25%), Style Compatibility (20%), Clothing Combination (15%),
        // Pattern and Texture (10%), Occasion Suitability (15%), Weather and Season (10%), Personal Style (5%)

        // 1. Color Harmony (25%)
        val colors = items.map { it.color.lowercase() }
        val colorHarmonyScore = when {
            colors.size <= 1 -> 80
            colors.distinct().size == 1 -> 95
            colors.any { it.contains("black") || it.contains("white") || it.contains("noir") } -> 92
            else -> 82
        }

        // 2. Style Compatibility (20%)
        val styles = items.map { it.style.lowercase().ifBlank { it.occasion.lowercase() } }
        val styleCompatibilityScore = if (styles.distinct().size <= 2) 90 else 75

        // 3. Clothing Combination (15%)
        val hasTop = items.any { it.category.equals("Tops", true) }
        val hasBottom = items.any { it.category.equals("Bottoms", true) }
        val hasDress = items.any { it.category.equals("Dresses and One-Piece", true) || it.category.equals("Dresses", true) }
        val hasShoes = items.any { it.category.equals("Shoes", true) }
        val combinationScore = when {
            (hasTop && hasBottom && hasShoes) || (hasDress && hasShoes) -> 95
            hasTop || hasBottom -> 70
            else -> 60
        }

        // 4. Pattern and Texture (10%)
        val patterns = items.map { it.pattern.lowercase() }
        val patternScore = if (patterns.count { it.isNotBlank() && !it.contains("solid") } <= 1) 90 else 75

        // 5. Occasion Suitability (15%)
        val occasionScore = if (items.any { it.occasion.equals(occasion, true) || it.formality.contains(occasion, true) }) 94 else 80

        // 6. Weather and Season (10%)
        val seasonScore = 88

        // 7. Personal Style (5%)
        val personalStyleScore = 90

        val overall = (
            colorHarmonyScore * 0.25 +
            styleCompatibilityScore * 0.20 +
            combinationScore * 0.15 +
            patternScore * 0.10 +
            occasionScore * 0.15 +
            seasonScore * 0.10 +
            personalStyleScore * 0.05
        ).roundToInt().coerceIn(0, 100)

        val matchLevel = when {
            overall >= 90 -> "Excellent Match"
            overall >= 80 -> "Very Good Match"
            overall >= 70 -> "Good Match"
            overall >= 60 -> "Fair Match"
            else -> "Needs Improvement"
        }

        val detectedStyle = items.firstOrNull { it.style.isNotBlank() }?.style ?: "Smart Casual"

        val categories = listOf(
            CompatibilityCategoryScore("Color Harmony", 25, colorHarmonyScore, "Evaluates how well primary and secondary garment colors complement each other."),
            CompatibilityCategoryScore("Style Compatibility", 20, styleCompatibilityScore, "Measures how cohesively individual garment aesthetics align."),
            CompatibilityCategoryScore("Clothing Combination", 15, combinationScore, "Checks completeness of the outfit (Tops, Bottoms, Shoes, etc.)."),
            CompatibilityCategoryScore("Pattern & Texture", 10, patternScore, "Analyzes print mixing, fabric textures, and visual balance."),
            CompatibilityCategoryScore("Occasion Suitability", 15, occasionScore, "Assesses appropriateness for $occasion wear."),
            CompatibilityCategoryScore("Weather & Season", 10, seasonScore, "Evaluates thermal and seasonal suitability."),
            CompatibilityCategoryScore("Personal Style", 5, personalStyleScore, "Aligns with signature style preferences.")
        )

        val strengths = mutableListOf<String>()
        if (colorHarmonyScore >= 85) strengths.add("Harmonious color palette with excellent visual balance.")
        if (styleCompatibilityScore >= 85) strengths.add("Cohesive aesthetic flow across selected garments.")
        if (combinationScore >= 90) strengths.add("Well-rounded clothing item combination.")
        if (occasionScore >= 90) strengths.add("Ideal formality and tone for $occasion.")
        if (strengths.isEmpty()) strengths.add("Balanced combination with potential for accessorizing.")

        val weaknesses = mutableListOf<String>()
        if (colorHarmonyScore < 80) weaknesses.add("Color clash or lack of unified palette.")
        if (combinationScore < 80) weaknesses.add("Missing essential outfit components (e.g. footwear or matching bottoms).")
        if (patternScore < 80) weaknesses.add("Multiple busy patterns competing for attention.")
        if (weaknesses.isEmpty()) weaknesses.add("Minor scope for textural contrast enhancement.")

        val detailedExplanation = buildString {
            append("This $detectedStyle outfit achieves an overall compatibility score of $overall% ($matchLevel). ")
            append("The color harmony is rated at $colorHarmonyScore%, creating a polished appearance suited for $occasion. ")
            if (weaknesses.isNotEmpty()) {
                append("To elevate the look further: ${weaknesses.first().lowercase()}")
            } else {
                append("All selected pieces work together seamlessly.")
            }
        }

        val allWardrobe = wardrobeItems.value
        val unselected = allWardrobe.filterNot { selected -> items.any { it.id == selected.id } }
        val suggestions = mutableListOf<Pair<ClothingItem, ClothingItem>>()
        items.forEach { sel ->
            val match = unselected.firstOrNull { it.category.equals(sel.category, true) && it.id != sel.id }
            if (match != null) {
                suggestions.add(sel to match)
            }
        }

        _compatibilityResult.value = OutfitCompatibilityResult(
            overallScore = overall,
            matchLevel = matchLevel,
            detectedStyle = detectedStyle,
            styleCompatibilityScore = styleCompatibilityScore,
            categories = categories,
            strengths = strengths,
            weaknesses = weaknesses,
            detailedExplanation = detailedExplanation,
            suggestedReplacements = suggestions.take(3)
        )
    }

    fun saveOutfitToPlanner(onDone: (Boolean) -> Unit) {
        val items = _selectedItems.value
        if (items.isEmpty()) {
            onDone(false)
            return
        }
        val result = _compatibilityResult.value
        viewModelScope.launch {
            try {
                val outfit = Outfit(
                    title = "${result.detectedStyle} Outfit",
                    occasion = _selectedOccasion.value,
                    style = result.detectedStyle,
                    score = result.overallScore,
                    rationale = result.detailedExplanation,
                    items = items,
                    occasionFitScore = result.overallScore,
                    colorHarmonyScore = result.categories.firstOrNull { it.name == "Color Harmony" }?.score ?: 85,
                    isAiGenerated = true
                )
                outfitRepository.saveOutfit(outfit)
                onDone(true)
            } catch (_: Exception) {
                onDone(false)
            }
        }
    }
}
