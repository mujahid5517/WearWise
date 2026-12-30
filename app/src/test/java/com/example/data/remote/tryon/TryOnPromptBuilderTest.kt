package com.example.data.remote.tryon

import com.example.domain.model.SelectedTryOnGarment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TryOnPromptBuilderTest {
    @Test
    fun outfitEditingPromptPreservesIdentityAndDescribesEveryGarmentZone() {
        val garments = listOf(
            SelectedTryOnGarment("top:t-shirt", "Blue Tee", "Tops"),
            SelectedTryOnGarment("bottom:jeans", "Dark Jeans", "Bottoms"),
            SelectedTryOnGarment("outerwear:coat", "Wool Coat", "Outerwear"),
            SelectedTryOnGarment("shoe:sneakers", "White Sneakers", "Shoes"),
            SelectedTryOnGarment("accessory:bag", "Leather Bag", "Accessories")
        )
        val prompt = TryOnPromptBuilder.buildCompleteOutfitPrompt(garments, "Relaxed")

        assertTrue(prompt.contains("upper body"))
        assertTrue(prompt.contains("lower body"))
        assertTrue(prompt.contains("outer layer"))
        assertTrue(prompt.contains("feet"))
        assertTrue(prompt.contains("the item's natural placement"))
        assertTrue(prompt.contains("identity, face, skin tone"))
        assertTrue(prompt.length <= 500)
    }

    @Test
    fun singleGarmentUsesDocumentedPhotoCategoryAndCompositionLayersInOrder() {
        val shoes = SelectedTryOnGarment("shoe:sneakers", "Sneakers", "Shoes")
        val jacket = SelectedTryOnGarment("outerwear:jacket", "Jacket", "Outerwear")
        val bottom = SelectedTryOnGarment("bottom:jeans", "Jeans", "Bottoms")
        val top = SelectedTryOnGarment("top:shirt", "Shirt", "Tops")

        assertEquals("footwear", TryOnPromptBuilder.photoCategory(shoes))
        assertEquals(
            listOf(bottom, top, jacket, shoes),
            listOf(shoes, jacket, top, bottom).sortedBy(TryOnPromptBuilder::compositionOrder)
        )
        assertTrue(TryOnPromptBuilder.buildSingleGarmentPrompt(shoes, "Relaxed").contains("person's feet"))
    }
}
