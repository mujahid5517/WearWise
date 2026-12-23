package com.example.data.remote.tryon

import com.example.domain.model.SelectedTryOnGarment
import org.junit.Assert.assertTrue
import org.junit.Test

class TryOnPromptBuilderTest {
    @Test
    fun promptNamesEverySelectedWardrobeItemAndPreservesPersonalIdentity() {
        val prompt = TryOnPromptBuilder.buildPrompt(
            garments = listOf(
                SelectedTryOnGarment("top:t-shirt", "Blue Tee", "Tops"),
                SelectedTryOnGarment("bottom:jeans", "Dark Jeans", "Bottoms"),
                SelectedTryOnGarment("shoe:sneakers", "White Sneakers", "Shoes")
            ),
            fitType = "Relaxed",
            pose = "Natural Stance",
            lighting = "Warm Daylight",
            background = "Outdoor"
        )

        assertTrue(prompt.contains("Blue Tee"))
        assertTrue(prompt.contains("Dark Jeans"))
        assertTrue(prompt.contains("White Sneakers"))
        assertTrue(prompt.contains("preserve that person's identity"))
        assertTrue(prompt.contains("do not replace, omit, combine, or invent garments"))
        assertTrue(prompt.contains("Background: Outdoor"))
    }

    @Test
    fun promptAppliesPresentationAndBodyShapeToGenericModelOnly() {
        val prompt = TryOnPromptBuilder.buildPrompt(
            garments = listOf(SelectedTryOnGarment("top:shirt", "White Shirt", "Tops")),
            fitType = "Tailored",
            pose = "Confident Stance",
            lighting = "Studio Softbox",
            modelPresentation = "Male",
            bodyShape = "Athletic",
            background = "Street"
        )

        assertTrue(prompt.contains("generate a new Male-presenting human model with Athletic body shape"))
        assertTrue(prompt.contains("For personal-photo mode, preserve"))
        assertTrue(prompt.contains("Background: Street"))
    }
}
