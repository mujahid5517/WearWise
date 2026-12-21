package com.example.data.sync

import com.example.data.local.AppDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class SyncState {
    data object Idle : SyncState()
    data object Syncing : SyncState()
    data class Error(val message: String) : SyncState()
}

/**
 * Keeps the sync status API used by the app container and repositories.
 * Cloud writes are owned by the repositories that have concrete cloud stores. This
 * integration has no generic queued-record handlers, so enqueue intentionally does
 * not persist queue rows that could never be processed.
 */
class SyncManager(private val database: AppDatabase) {
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()
    val signedInUid = MutableStateFlow("")

    fun start() = Unit

    fun observeAuthState(listener: () -> Unit = {}) {
        listener()
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun enqueue(operation: String, entityType: String, entityId: Long) = Unit

    suspend fun clearQueueOnSignOut() {
        database.syncQueueDao().clearAll()
        _syncState.value = SyncState.Idle
    }
}
