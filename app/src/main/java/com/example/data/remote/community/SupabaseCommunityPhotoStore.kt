package com.example.data.remote.community

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Uploads community images to a public Supabase bucket.
 *
 * Supabase must trust this Firebase project as a third-party auth provider and
 * the bucket must have restrictive RLS policies before this can be used.
 */
data class CommunityPhotoUpload(val path: String, val publicUrl: String)

internal fun validateCommunityImage(bytes: ByteArray, mimeType: String) {
    require(bytes.size <= MAX_COMMUNITY_IMAGE_BYTES) { "Photo must be 8 MB or smaller." }
    val validSignature = when (mimeType) {
        "image/jpeg" -> bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        "image/png" -> {
            val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            bytes.size >= signature.size && signature.indices.all { bytes[it] == signature[it] }
        }
        "image/webp" -> bytes.size >= 12 &&
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        else -> false
    }
    require(validSignature) { "Choose a valid JPEG, PNG, or WebP image." }
}

class SupabaseCommunityPhotoStore(
    private val context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    suspend fun upload(uri: Uri): CommunityPhotoUpload = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
        val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        require(baseUrl.startsWith("https://") && publishableKey.isNotBlank()) {
            "Supabase is not configured. Add the project URL and publishable key to local.properties."
        }

        val user = firebaseAuth.currentUser ?: error("Sign in before sharing a photo.")
        val token = user.getIdToken(false).awaitToken()
        val mimeType = context.contentResolver.getType(uri)
            ?.takeIf { it in ALLOWED_MIME_TYPES }
            ?: error("Choose a JPEG, PNG, or WebP image.")

        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_UPLOAD_BYTES) { "Photo must be 8 MB or smaller." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Could not open the selected photo.")

        validateCommunityImage(bytes, mimeType)
        val extension = when (mimeType) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            else -> "webp"
        }
        val objectPath = "${user.uid}/${UUID.randomUUID()}.$extension"
        val encodedPath = objectPath.split('/').joinToString("/") { Uri.encode(it) }
        val request = Request.Builder()
            .url("$baseUrl/storage/v1/object/$BUCKET_ID/$encodedPath")
            .header("apikey", publishableKey)
            .header("Authorization", "Bearer $token")
            .header("x-upsert", "false")
            .post(bytes.toRequestBody(mimeType.toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string().orEmpty().take(300)
                throw IOException("Photo upload failed (${response.code}). ${detail.ifBlank { response.message }}")
            }
        }

        CommunityPhotoUpload(
            path = objectPath,
            publicUrl = "$baseUrl/storage/v1/object/public/$BUCKET_ID/$encodedPath"
        )
    }

    suspend fun delete(objectPath: String) = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
        val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        require(baseUrl.startsWith("https://") && publishableKey.isNotBlank()) {
            "Supabase is not configured. Add the project URL and publishable key to local.properties."
        }

        val user = firebaseAuth.currentUser ?: error("Sign in before deleting a community photo.")
        val validPath = Regex("""${Regex.escape(user.uid)}/[0-9a-fA-F-]{36}[.](jpg|png|webp)""")
        require(validPath.matches(objectPath)) { "You can only delete a photo from your own account folder." }

        val token = user.getIdToken(false).awaitToken()
        val encodedPath = objectPath.split('/').joinToString("/") { Uri.encode(it) }
        val request = Request.Builder()
            .url("$baseUrl/storage/v1/object/$BUCKET_ID/$encodedPath")
            .header("apikey", publishableKey)
            .header("Authorization", "Bearer $token")
            .delete()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string().orEmpty().take(300)
                throw IOException("Photo cleanup failed (${response.code}). ${detail.ifBlank { response.message }}")
            }
        }
    }

    private suspend fun com.google.android.gms.tasks.Task<com.google.firebase.auth.GetTokenResult>.awaitToken(): String =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                val token = result.token
                if (token.isNullOrBlank()) {
                    continuation.resumeWithException(IllegalStateException("Firebase returned an empty sign-in token."))
                } else if (continuation.isActive) {
                    continuation.resume(token)
                }
            }
            addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }

    private companion object {
        const val BUCKET_ID = "community-posts"
        const val MAX_UPLOAD_BYTES = MAX_COMMUNITY_IMAGE_BYTES
        val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}

private const val MAX_COMMUNITY_IMAGE_BYTES = 8 * 1024 * 1024
