package com.photoflow.organizer.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.photoflow.organizer.domain.model.Photo

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["uri"], unique = true),
        Index(value = ["dateTaken"]),
        Index(value = ["bucketId"]),
        Index(value = ["albumId"]),
        Index(value = ["isFavorite"]),
        Index(value = ["isTrashed"]),
        Index(value = ["isOrganized"]),
        Index(value = ["fileHash"])
    ]
)
data class PhotoEntity(
    @PrimaryKey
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
    val albumId: Long? = null,
    val isFavorite: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val isOrganized: Boolean = false,
    val fileHash: String? = null,
    val dHash: Long? = null,
    val pHash: Long? = null,
    val createdAt: Long
) {
    fun toDomain(): Photo = Photo(
        id = id,
        uri = uri,
        fileName = fileName,
        dateTaken = dateTaken,
        dateModified = dateModified,
        fileSize = fileSize,
        width = width,
        height = height,
        mimeType = mimeType,
        bucketId = bucketId,
        bucketName = bucketName,
        albumId = albumId,
        isFavorite = isFavorite,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        isOrganized = isOrganized,
        fileHash = fileHash,
        dHash = dHash,
        pHash = pHash,
        createdAt = createdAt
    )
}

fun Photo.toEntity(): PhotoEntity = PhotoEntity(
    id = id,
    uri = uri,
    fileName = fileName,
    dateTaken = dateTaken,
    dateModified = dateModified,
    fileSize = fileSize,
    width = width,
    height = height,
    mimeType = mimeType,
    bucketId = bucketId,
    bucketName = bucketName,
    albumId = albumId,
    isFavorite = isFavorite,
    isTrashed = isTrashed,
    trashedAt = trashedAt,
    isOrganized = isOrganized,
    fileHash = fileHash,
    dHash = dHash,
    pHash = pHash,
    createdAt = createdAt
)
