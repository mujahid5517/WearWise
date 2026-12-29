package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ApiKeyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiKeyManagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `save retrieve recreate and persist custom api key sequence`() {
        val manager1 = ApiKeyManager(context)
        manager1.clearCustomApiKey()
        assertFalse(manager1.hasCustomKey())

        // 1. Save a custom API key
        val testKey = "AIzaSyTestKey1234567890"
        manager1.saveCustomApiKey(testKey)

        // 2 & 3. Retrieve immediately and confirm non-empty
        val retrieved1 = manager1.getEffectiveApiKey()
        assertNotNull(retrieved1)
        assertFalse(retrieved1.isBlank())
        assertEquals(testKey, retrieved1)

        // 4 & 5 & 6. Recreate ApiKeyManager instance and retrieve again
        val manager2 = ApiKeyManager(context)
        val retrieved2 = manager2.getEffectiveApiKey()
        assertTrue(manager2.hasCustomKey())
        assertEquals(testKey, retrieved2)

        // 7 & 8. Verify effective key is non-empty and ready for generation requests
        assertFalse(retrieved2.contains("MY_GEMINI_API_KEY"))
        manager2.clearCustomApiKey()
        assertFalse(manager2.hasCustomKey())
    }
}
