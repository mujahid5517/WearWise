package com.example.data.remote.tryon

object TryOnPromptBuilder {
    fun build(garmentsText: String, fitType: String, pose: String, lighting: String, count: Int): String {
        return "Realistic virtual try-on featuring $garmentsText. Fit: $fitType, Pose: $pose, Lighting: $lighting."
    }

    fun buildPrompt(
        garments: List<com.example.domain.model.SelectedTryOnGarment>,
        fitType: String,
        pose: String,
        lighting: String,
        modelPresentation: String = "Female",
        bodyShape: String = "Balanced",
        background: String = "Studio"
    ): String {
        val list = garments.joinToString("; ") { "${it.category}: ${it.name}" }
        return "Create one photorealistic fashion photograph using the first image as a non-personal pose, " +
            "framing, and scene guide, and the remaining images as the exact selected garment references. " +
            "Dress the person in these " +
            "WearWise items only: $list. Keep each referenced garment's color, pattern, logo, cut, material, " +
            "and distinctive details; do not replace, omit, combine, or invent garments. Fit garments naturally " +
            "to the person's proportions with realistic fabric folds, seams, contact shadows, and lighting. " +
            "For AI model mode, generate a new $modelPresentation-presenting human model with $bodyShape body " +
            "shape; the guide image is not the person's identity and its gender presentation must not constrain " +
            "the generated model. For personal-photo mode, preserve that person's identity, face, skin tone, body shape, and recognizable " +
            "appearance. Preserve all visible features not covered by the outfit. Pose: $pose. Fit preference: " +
            "$fitType. Background: $background. Lighting: $lighting. Render a single coherent full-body fashion image."
    }
}