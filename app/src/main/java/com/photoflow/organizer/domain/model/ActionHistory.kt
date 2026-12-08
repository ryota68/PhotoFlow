package com.photoflow.organizer.domain.model

/**
 * Deterministic state snapshot for undoable photo organization actions.
 * Serialized in pure Kotlin so both Android runtime and JVM unit tests can parse it without extra libraries.
 */
data class PhotoStateSnapshot(
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val isOrganized: Boolean,
    val primaryAlbumId: Long?,
    val albumIds: List<Long> = emptyList()
) {
    fun encode(): String {
        val albumsPart = albumIds.joinToString(",")
        return listOf(
            "fav=$isFavorite",
            "trash=$isTrashed",
            "trashedAt=${trashedAt ?: "null"}",
            "org=$isOrganized",
            "album=${primaryAlbumId ?: "null"}",
            "albums=$albumsPart"
        ).joinToString(";")
    }

    companion object {
        fun decode(raw: String): PhotoStateSnapshot {
            val map = raw.split(";")
                .mapNotNull { entry ->
                    val idx = entry.indexOf('=')
                    if (idx <= 0) null else entry.substring(0, idx) to entry.substring(idx + 1)
                }
                .toMap()

            val albumIds = map["albums"]
                .orEmpty()
                .split(",")
                .mapNotNull { it.toLongOrNull() }

            return PhotoStateSnapshot(
                isFavorite = map["fav"]?.toBooleanStrictOrNull() ?: false,
                isTrashed = map["trash"]?.toBooleanStrictOrNull() ?: false,
                trashedAt = map["trashedAt"]?.takeIf { it != "null" }?.toLongOrNull(),
                isOrganized = map["org"]?.toBooleanStrictOrNull() ?: false,
                primaryAlbumId = map["album"]?.takeIf { it != "null" }?.toLongOrNull(),
                albumIds = albumIds
            )
        }
    }
}

data class ActionHistory(
    val id: Long,
    val photoUri: String,
    val previousState: PhotoStateSnapshot,
    val currentState: PhotoStateSnapshot,
    val actionType: ActionType,
    val createdAt: Long
)
