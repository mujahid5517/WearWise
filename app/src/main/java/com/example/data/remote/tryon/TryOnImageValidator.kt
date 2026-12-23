package com.example.data.remote.tryon

import android.graphics.Bitmap

object TryOnImageValidator {
    fun validate(mimeType: String, sizeBytes: Int, width: Int, height: Int): Result<Unit> {
        if (mimeType !in SUPPORTED_MIME_TYPES) {
            return Result.failure(IllegalArgumentException("The generated image format is not supported."))
        }
        if (sizeBytes !in 1..MAX_IMAGE_BYTES) {
            return Result.failure(IllegalArgumentException("The generated image is empty or too large to process."))
        }
        if (width !in MIN_DIMENSION..MAX_DIMENSION || height !in MIN_DIMENSION..MAX_DIMENSION) {
            return Result.failure(IllegalArgumentException("The generated image has invalid dimensions."))
        }
        if (width.toLong() * height > MAX_IMAGE_PIXELS) {
            return Result.failure(IllegalArgumentException("The generated image resolution is too large to process."))
        }
        return Result.success(Unit)
    }

    fun validate(bitmap: Bitmap): Boolean =
        validate("image/jpeg", 1, bitmap.width, bitmap.height).isSuccess

    private const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
    private const val MAX_IMAGE_PIXELS = 40_000_000L
    private const val MIN_DIMENSION = 256
    private const val MAX_DIMENSION = 8192
    private val SUPPORTED_MIME_TYPES = setOf("image/jpeg", "image/png")
}