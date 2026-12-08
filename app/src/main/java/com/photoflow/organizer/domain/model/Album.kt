package com.photoflow.organizer.domain.model

enum class AlbumSourceType {
    /** App internal virtual album managed in Room; never moves/duplicates device files. */
    VIRTUAL,
    /** Read-only mirror of a MediaStore device folder (bucket). */
    DEVICE_BUCKET
}

data class Album(
    val id: Long,
    val name: String,
    val coverPhotoUri: String?,
    val photoCount: Int,
    val sourceType: AlbumSourceType,
    val createdAt: Long,
    val updatedAt: Long
)
