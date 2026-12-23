package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class TryOnFileStore(private val context: Context) {
    private val currentDirectory = File(context.filesDir, CURRENT_DIRECTORY_NAME)
    private val legacyDirectory = File(context.filesDir, LEGACY_DIRECTORY_NAME)

    fun storageDirectory(): File = currentDirectory.apply { mkdirs() }

    fun saveImage(bytes: ByteArray): String {
        val file = File(storageDirectory(), "img_${UUID.randomUUID()}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    /** Retained for callers that already store content or file URIs directly. */
    fun saveUri(uri: Uri): String = uri.toString()

    fun createCameraOutputUri(): Pair<Uri, String> {
        val file = File(storageDirectory(), "camera_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file.absolutePath
    }

    fun deleteIfOwned(path: String): Boolean = runCatching {
        val file = File(path).canonicalFile
        val allowedDirectories = listOf(currentDirectory, legacyDirectory).map(File::getCanonicalFile)
        if (file.exists() && file.parentFile in allowedDirectories) file.delete() else false
    }.getOrDefault(false)

    fun persistPersonPhoto(uri: Uri): Result<String> = runCatching {
        copyUriToLocal(uri, "person_photo_${UUID.randomUUID()}.jpg")
    }

    fun persistGarmentPhoto(uri: Uri): Result<String> = runCatching {
        copyUriToLocal(uri, "garment_photo_${UUID.randomUUID()}.jpg")
    }

    fun persistBitmap(bitmap: Bitmap, prefix: String = "img"): Result<String> = runCatching {
        val file = File(storageDirectory(), "${prefix}_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                "Could not encode image."
            }
        }
        file.absolutePath
    }

    fun rotateAndCropToPortrait(path: String, rotationDegrees: Int): Result<String> = runCatching {
        rotatePhotoInternal(path, rotationDegrees)
    }

    fun rotatePhoto(path: String, rotationDegrees: Int): Result<String> = runCatching {
        rotatePhotoInternal(path, rotationDegrees)
    }

    private fun rotatePhotoInternal(path: String, degrees: Int): String {
        val source = BitmapFactory.decodeFile(path) ?: error("Could not decode image.")
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val file = File(path)
        FileOutputStream(file).use { output ->
            check(rotated.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                "Could not encode rotated image."
            }
        }
        return file.absolutePath
    }

    fun cropNormalized(
        path: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Result<String> = runCatching {
        require(left >= 0f && top >= 0f && right <= 1f && bottom <= 1f)
        require(right > left && bottom > top)
        val source = BitmapFactory.decodeFile(path) ?: error("Could not decode image.")
        val x = (left * source.width).toInt().coerceIn(0, source.width - 1)
        val y = (top * source.height).toInt().coerceIn(0, source.height - 1)
        val width = ((right - left) * source.width).toInt().coerceIn(1, source.width - x)
        val height = ((bottom - top) * source.height).toInt().coerceIn(1, source.height - y)
        val cropped = Bitmap.createBitmap(source, x, y, width, height)
        val file = File(storageDirectory(), "crop_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { output ->
            check(cropped.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                "Could not encode cropped image."
            }
        }
        file.absolutePath
    }

    fun saveToGallery(path: String): Result<Uri> = runCatching {
        val source = File(path)
        require(source.isFile) { "Image file does not exist." }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "WearWise_${System.currentTimeMillis()}.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/WearWise")
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create a gallery image.")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: error("Could not open the gallery image.")
            uri
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    fun shareUriForPath(path: String): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(path)
    )

    fun encodeForApi(pathOrUri: String): EncodedTryOnImage? {
        val bitmap = decodeBitmapForApi(pathOrUri) ?: return null
        val bytes = ByteArrayOutputStream().use { output ->
            val encoded = bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
            bitmap.recycle()
            if (!encoded) return null
            output.toByteArray()
        }
        if (bytes.isEmpty()) return null
        return EncodedTryOnImage(
            mimeType = "image/jpeg",
            base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        )
    }

    fun encodeDrawable(resId: Int): EncodedTryOnImage? = encodeDrawable(context, resId)

    fun encodeDrawable(context: Context, resId: Int): EncodedTryOnImage? {
        val drawable = ContextCompat.getDrawable(context, resId) ?: return null
        val bitmap = if (drawable is BitmapDrawable) {
            drawable.bitmap
        } else {
            val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 512
            val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 512
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { image ->
                val canvas = Canvas(image)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }
        }
        val bytes = ByteArrayOutputStream().use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) return null
            output.toByteArray()
        }
        return EncodedTryOnImage(
            mimeType = "image/jpeg",
            base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        )
    }

    fun persistGeneratedBytes(bytes: ByteArray): Result<String> = runCatching {
        saveImage(bytes)
    }

    private fun decodeBitmap(pathOrUri: String): Bitmap? {
        val uri = Uri.parse(pathOrUri)
        return if (uri.scheme == "content" || uri.scheme == "file") {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } else {
            BitmapFactory.decodeFile(pathOrUri)
        }
    }

    /** Decodes only a bounded preview for network calls, avoiding full-resolution batch allocations. */
    private fun decodeBitmapForApi(pathOrUri: String, maxDimension: Int = 1280): Bitmap? {
        val uri = Uri.parse(pathOrUri)
        fun bounds(): BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val options = bounds()
        if (uri.scheme == "content" || uri.scheme == "file") {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } else BitmapFactory.decodeFile(pathOrUri, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        var sample = 1
        while (options.outWidth / sample > maxDimension || options.outHeight / sample > maxDimension) sample *= 2
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
        val decoded = if (uri.scheme == "content" || uri.scheme == "file") {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
        } else BitmapFactory.decodeFile(pathOrUri, decodeOptions)
        if (decoded == null) return null
        val largest = maxOf(decoded.width, decoded.height)
        if (largest <= maxDimension) return decoded
        val scale = maxDimension.toFloat() / largest
        val resized = Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
        if (resized !== decoded) decoded.recycle()
        return resized
    }

    private fun copyUriToLocal(uri: Uri, fileName: String): String {
        val destination = File(storageDirectory(), fileName)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var totalBytes = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        require(totalBytes <= MAX_SOURCE_IMAGE_BYTES) {
                            "Selected image is too large. Choose an image under 30 MB."
                        }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: error("Could not read selected image.")
            return destination.absolutePath
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
    }

    private companion object {
        const val CURRENT_DIRECTORY_NAME = "tryon_images"
        const val LEGACY_DIRECTORY_NAME = "tryon_media"
        const val MAX_SOURCE_IMAGE_BYTES = 30L * 1024L * 1024L
    }
}
