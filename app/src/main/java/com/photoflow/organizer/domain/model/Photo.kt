package com.photoflow.organizer.domain.model

data class Photo(
    val id: Long,
    val uri: String,
    val fileName: String,
    val dateTaken: Long,
    val dateModified: Long,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val bucketId: Long,
    val bucketName: String,
    val albumId: Long?,
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val isOrganized: Boolean,
    val fileHash: String?,
    val dHash: Long?,
    val pHash: Long?,
    val createdAt: Long
) {
    fun resolveStatus(hasCustomAlbums: Boolean = albumId != null): PhotoStatus {
        return when {
            isTrashed -> PhotoStatus.TRASHED
            isFavorite -> PhotoStatus.FAVORITE
            hasCustomAlbums -> PhotoStatus.ALBUM
            else -> PhotoStatus.NORMAL
        }
    }
}
