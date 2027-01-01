package com.example.data.repository

import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.data.media.TryOnFileStore
import com.example.data.sync.SyncManager
import com.example.domain.model.ClothingItem
import com.example.domain.repository.WardrobeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class WardrobeRepositoryImpl(
    private val database: AppDatabase,
    private val syncManager: SyncManager,
    private val fileStore: TryOnFileStore? = null
) : WardrobeRepository {
    private val _syncMessage = MutableStateFlow<String?>(null)
    override val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()
    override val uploadProgress: StateFlow<Float?> = MutableStateFlow(null)

    override fun getAllClothingItems(): Flow<List<ClothingItem>> {
        val localItems = database.clothingItemDao().getAllClothingItems().map { list -> list.map { it.toDomain() } }
        return localItems
    }

    override fun getClothingItemsByCategory(category: String): Flow<List<ClothingItem>> =
        if (category == "All Items" || category.isEmpty()) getAllClothingItems()
        else database.clothingItemDao().getClothingItemsByCategory(category).map { list -> list.map { it.toDomain() } }

    override suspend fun addClothingItem(item: ClothingItem): Long {
        val now = System.currentTimeMillis()
        val prepared = item.copy(
            ownerUid = "",
            remoteId = item.remoteId ?: UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now
        )
        val id = database.clothingItemDao().insertClothingItem(prepared.toEntity())
        syncManager.enqueue("CREATE", "wardrobe", id)
        return id
    }

    override suspend fun updateClothingItem(item: ClothingItem) {
        val previous = database.clothingItemDao().getClothingItemById(item.id)?.toDomain()
        val updated = item.copy(updatedAt = System.currentTimeMillis())
        database.clothingItemDao().updateClothingItem(updated.toEntity())
        if (previous?.imageUri != updated.imageUri) previous?.imageUri?.let { fileStore?.deleteIfOwned(it) }
        syncManager.enqueue("UPDATE", "wardrobe", updated.id)
    }

    override suspend fun deleteClothingItem(id: Long) {
        val item = database.clothingItemDao().getClothingItemById(id)?.toDomain()
        database.clothingItemDao().deleteClothingItemById(id)
        item?.imageUri?.let { fileStore?.deleteIfOwned(it) }
        syncManager.enqueue("DELETE", "wardrobe", id)
    }

    override suspend fun toggleFavorite(id: Long, isFavorite: Boolean) {
        database.clothingItemDao().toggleFavorite(id, isFavorite)
        syncManager.enqueue("UPDATE", "wardrobe", id)
    }

    override suspend fun persistClothingImage(uri: String): String = withContext(Dispatchers.IO) {
        val store = fileStore ?: error("Image storage is unavailable.")
        store.persistGarmentPhoto(Uri.parse(uri)).getOrElse { throw it }
    }

}
