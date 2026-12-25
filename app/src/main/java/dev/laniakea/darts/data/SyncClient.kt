package dev.laniakea.darts.data

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Done(val at: Long, val count: Int) : SyncState
    data class Error(val message: String) : SyncState
}
