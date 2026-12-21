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

        require(bytes.isNotEmpty()) { "The selected photo is empty." }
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
        const val MAX_UPLOAD_BYTES = 8 * 1024 * 1024
        val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}
