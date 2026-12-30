package com.example.data.remote.tryon

import com.example.domain.model.SelectedTryOnGarment

object TryOnPromptBuilder {
    fun buildGarmentCompositionPrompt(garment: SelectedTryOnGarment): String {
        val zone = garmentZone(garment)
        val itemName = garment.name.trim().take(60).ifBlank { garment.category }
        return "Apply only the $itemName to the source model's $zone, using the product reference. " +
            "Preserve the model, pose, lighting, background, and all previously applied garments. " +
            "Match the reference item's color, pattern, shape, material, and visible details. " +
            "Do not remove, replace, or alter other clothing."
    }

    fun buildSingleGarmentPrompt(garment: SelectedTryOnGarment, fitType: String): String {
        val zone = garmentZone(garment)
        return "Replace only the person's $zone with the selected item in the product reference. " +
            "Preserve the person's identity, face, skin tone, body shape, pose, lighting, and " +
            "background. Match the item's colors, pattern, material, and details; fit preference: " +
            "${fitType.take(40)}."
    }

    fun buildCompleteOutfitPrompt(garments: List<SelectedTryOnGarment>, fitType: String): String {
        val selectedPieces = garments.map(::garmentZone).distinct().joinToString(", ")
        return "Use the product reference as the complete outfit guide. Dress the person in every " +
            "visible selected piece ($selectedPieces), including footwear and accessories. Preserve " +
            "the person's identity, face, skin tone, body shape, pose, lighting, and background. " +
            "Keep garment colors, patterns, layers, and details; show the full outfit without " +
            "adding or omitting selected pieces. Fit preference: ${fitType.take(40)}."
    }

    fun photoCategory(garment: SelectedTryOnGarment): String {
        val value = "${garment.category} ${garment.slot}".lowercase()
        return when {
            value.contains("shoe") || value.contains("footwear") -> "footwear"
            value.contains("accessor") || value.contains("bag") -> "accessories"
            value.contains("jewel") -> "jewellery"
            value.contains("eyewear") || value.contains("glasses") -> "eyewear"
            value.contains("wig") -> "wigs"
            value.contains("headwear") || value.contains("hat") || value.contains("cap") -> "headwear"
            else -> "clothing"
        }
    }

    fun compositionOrder(garment: SelectedTryOnGarment): Int {
        val value = "${garment.category} ${garment.slot}".lowercase()
        return when {
            value.contains("bottom") || value.contains("trouser") || value.contains("skirt") -> 0
            value.contains("top") || value.contains("shirt") || value.contains("dress") -> 1
            value.contains("outerwear") || value.contains("jacket") || value.contains("coat") -> 2
            value.contains("shoe") || value.contains("footwear") -> 3
            value.contains("accessor") || value.contains("jewel") || value.contains("bag") -> 4
            else -> 2
        }
    }

    private fun garmentZone(garment: SelectedTryOnGarment): String {
        val value = "${garment.category} ${garment.slot}".lowercase()
        return when {
            value.contains("shoe") || value.contains("footwear") -> "feet"
            value.contains("accessor") || value.contains("jewel") || value.contains("bag") ->
                "the item's natural placement"
            value.contains("bottom") || value.contains("trouser") || value.contains("skirt") ->
                "lower body"
            value.contains("outerwear") || value.contains("jacket") || value.contains("coat") ->
                "outer layer"
            value.contains("dress") || value.contains("one-piece") || value.contains("jumpsuit") ->
                "full-body clothing"
            else -> "upper body"
        }
    }
}
