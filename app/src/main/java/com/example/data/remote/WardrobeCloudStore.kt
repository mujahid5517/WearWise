package com.example.data.remote

import android.net.Uri
import com.example.domain.model.ClothingItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID

data class CloudWardrobeRecord(
    val remoteId: String? = null,
    val ownerUid: String = "",
    val name: String = "",
    val category: String = "",
    val subcategory: String = "",
    val color: String = "",
    val pattern: String = "",
    val brand: String = "",
    val size: String = "",
    val season: String = "",
    val occasion: String = "",
    val description: String = "",
    val style: String = "",
    val formality: String = "",
    val formalityScore: Int = 5,
    val fabric: String = "",
    val isFavorite: Boolean = false,
    val imageUrl: String? = null,
    val imageStoragePath: String? = null,
    val catalogAssetName: String? = null,
    val collection: String = "Men",
    val wearCount: Int = 0,
    val lastWornDate: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    /** Compatibility name used by the earlier cloud record model. */
    val storagePath: String get() = imageStoragePath.orEmpty()
}

data class CloudImageResult(val storagePath: String, val downloadUrl: String)

class WardrobeCloudStore(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage
) {
    val signedInUid = MutableStateFlow(auth.currentUser?.uid.orEmpty())
    val uploadProgress = MutableStateFlow<Float?>(null)

    fun observeAuthState(listener: () -> Unit) {
        auth.addAuthStateListener { firebaseAuth ->
            signedInUid.value = firebaseAuth.currentUser?.uid.orEmpty()
            listener()
        }
    }

    suspend fun sync() {
        getAll()
    }

    suspend fun getAll(): List<CloudWardrobeRecord> {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return emptyList()
        val document = firestore.collection(COLLECTION_NAME).document(uid).get().await()
        return document.data?.get(ITEMS_FIELD).asRecordList().mapNotNull { row ->
            val remoteId = row["remoteId"]?.toString()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            CloudWardrobeRecord(
                remoteId = remoteId,
                ownerUid = uid,
                name = row["name"]?.toString().orEmpty(),
                category = row["category"]?.toString().orEmpty(),
                subcategory = row["subcategory"]?.toString().orEmpty(),
                color = row["color"]?.toString().orEmpty(),
                pattern = row["pattern"]?.toString().orEmpty(),
                brand = row["brand"]?.toString().orEmpty(),
                size = row["size"]?.toString().orEmpty(),
                season = row["season"]?.toString().orEmpty(),
                occasion = row["occasion"]?.toString().orEmpty(),
                description = row["description"]?.toString().orEmpty(),
                style = row["style"]?.toString().orEmpty(),
                formality = row["formality"]?.toString().orEmpty(),
                formalityScore = (row["formalityScore"] as? Number)?.toInt() ?: 5,
                fabric = row["fabric"]?.toString().orEmpty(),
                isFavorite = row["isFavorite"] as? Boolean ?: false,
                imageUrl = row["imageUrl"] as? String,
                imageStoragePath = row["imageStoragePath"] as? String,
                catalogAssetName = row["catalogAssetName"] as? String,
                collection = row["collection"]?.toString() ?: "Men",
                wearCount = (row["wearCount"] as? Number)?.toInt() ?: 0,
                lastWornDate = row["lastWornDate"] as? String,
                createdAt = (row["createdAt"] as? Number)?.toLong() ?: 0L,
                updatedAt = (row["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        }
    }

    suspend fun upsert(item: ClothingItem): CloudImageResult {
        val uid = auth.currentUser?.uid.orEmpty()
        require(uid.isNotBlank()) { "Sign in before syncing wardrobe items." }
        require(item.ownerUid == uid) { "Cannot sync a wardrobe item owned by another account." }
        val remoteId = item.remoteId.orEmpty().ifBlank { UUID.randomUUID().toString() }

        var storagePath = item.imageStoragePath.orEmpty()
        var downloadUrl = item.imageUrl.orEmpty()
        val imageUri = item.imageUri.orEmpty()
        if (imageUri.isNotBlank()) {
            val storageRef = storage.reference.child("wardrobe/$uid/$remoteId.jpg")
            val uri = if (imageUri.startsWith("content://") || imageUri.startsWith("file://")) {
                Uri.parse(imageUri)
            } else {
                val file = File(imageUri)
                require(file.isFile) { "The local wardrobe image could not be found." }
                Uri.fromFile(file)
            }
            uploadProgress.value = 0f
            try {
                val upload = storageRef.putFile(uri)
                upload.addOnProgressListener { snapshot ->
                    uploadProgress.value = if (snapshot.totalByteCount > 0L) {
                        snapshot.bytesTransferred.toFloat() / snapshot.totalByteCount.toFloat()
                    } else {
                        0f
                    }
                }
                upload.await()
                storagePath = storageRef.path
                downloadUrl = storageRef.downloadUrl.await().toString()
            } finally {
                uploadProgress.value = null
            }
        }

        val row = mapOf(
            "remoteId" to remoteId,
            "ownerUid" to uid,
            "name" to item.name,
            "category" to item.category,
            "subcategory" to item.subcategory,
            "color" to item.color,
            "pattern" to item.pattern,
            "brand" to item.brand,
            "size" to item.size,
            "season" to item.season,
            "occasion" to item.occasion,
            "description" to item.description,
            "style" to item.style,
            "formality" to item.formality,
            "formalityScore" to item.formalityScore,
            "fabric" to item.fabric,
            "isFavorite" to item.isFavorite,
            "imageUrl" to downloadUrl,
            "imageStoragePath" to storagePath,
            "catalogAssetName" to item.catalogAssetName,
            "collection" to item.collection,
            "wearCount" to item.wearCount,
            "lastWornDate" to item.lastWornDate,
            "createdAt" to item.createdAt,
            "updatedAt" to item.updatedAt
        )
        val document = firestore.collection(COLLECTION_NAME).document(uid)
        firestore.runTransaction { transaction ->
            val data = transaction.get(document).data.orEmpty()
            val rows = data[ITEMS_FIELD].asRecordList().toMutableList()
            rows.removeAll { it["remoteId"]?.toString() == remoteId }
            rows.add(row)
            transaction.set(document, data + (ITEMS_FIELD to rows))
        }.await()

        return CloudImageResult(storagePath = storagePath, downloadUrl = downloadUrl)
    }

    suspend fun delete(item: ClothingItem) {
        val uid = auth.currentUser?.uid.orEmpty()
        val remoteId = item.remoteId.orEmpty()
        if (uid.isBlank() || item.ownerUid != uid || remoteId.isBlank()) return

        val storagePath = item.imageStoragePath.orEmpty()
        if (storagePath.isNotBlank()) {
            runCatching { storage.reference.child(storagePath).delete().await() }
        }

        val document = firestore.collection(COLLECTION_NAME).document(uid)
        firestore.runTransaction { transaction ->
            val data = transaction.get(document).data.orEmpty()
            val rows = data[ITEMS_FIELD].asRecordList()
                .filterNot { it["remoteId"]?.toString() == remoteId }
            transaction.set(document, data + (ITEMS_FIELD to rows))
        }.await()
    }

    suspend fun downloadImage(storagePath: String, destination: File) {
        require(storagePath.isNotBlank()) { "Image storage path is empty." }
        storage.reference.child(storagePath).getFile(destination).await()
    }

    private fun Any?.asRecordList(): List<Map<String, Any?>> =
        (this as? List<*>).orEmpty().mapNotNull { value ->
            (value as? Map<*, *>)?.entries?.mapNotNull { entry ->
                val key = entry.key as? String ?: return@mapNotNull null
                key to entry.value
            }?.toMap()
        }

    private companion object {
        const val COLLECTION_NAME = "wardrobe_items"
        const val ITEMS_FIELD = "items"
    }
}
