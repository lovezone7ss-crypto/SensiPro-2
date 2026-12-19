package com.example.cloud

/**
 * Deterministic monotonic version + timestamp conflict resolution for offline-first sync.
 */
object SyncConflictResolver {
    enum class Winner { LOCAL, REMOTE, EQUAL }

    fun resolve(
        localVersion: Long,
        localUpdatedAtMs: Long,
        remoteVersion: Long,
        remoteUpdatedAtMs: Long
    ): Winner = when {
        remoteVersion > localVersion -> Winner.REMOTE
        localVersion > remoteVersion -> Winner.LOCAL
        remoteUpdatedAtMs > localUpdatedAtMs -> Winner.REMOTE
        localUpdatedAtMs > remoteUpdatedAtMs -> Winner.LOCAL
        else -> Winner.EQUAL
    }
}
