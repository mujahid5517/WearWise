package com.example.data.remote.tryon

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TryOnImageValidatorTest {
    @Test
    fun acceptsSupportedImageWithinResolutionAndSizeLimits() {
        assertTrue(TryOnImageValidator.validate("image/jpeg", 500_000, 1024, 1365).isSuccess)
    }

    @Test
    fun rejectsUnsupportedFormatEmptyOversizedAndInvalidDimensions() {
        assertFalse(TryOnImageValidator.validate("image/gif", 500_000, 1024, 1024).isSuccess)
        assertFalse(TryOnImageValidator.validate("image/jpeg", 0, 1024, 1024).isSuccess)
        assertFalse(TryOnImageValidator.validate("image/jpeg", 21 * 1024 * 1024, 1024, 1024).isSuccess)
        assertFalse(TryOnImageValidator.validate("image/jpeg", 500_000, 100, 1024).isSuccess)
        assertFalse(TryOnImageValidator.validate("image/jpeg", 500_000, 8192, 8192).isSuccess)
    }
}
