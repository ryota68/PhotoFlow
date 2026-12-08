package com.photoflow.organizer.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "photo_album_cross_ref",
    primaryKeys = ["photoId", "albumId"],
    foreignKeys = [
        ForeignKey(
            entity = PhotoEntity::class,
            parentColumns = ["id"],
            childColumns = ["photoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["photoId"]),
        Index(value = ["albumId"])
    ]
)
data class PhotoAlbumCrossRef(
    val photoId: Long,
    val albumId: Long,
    val addedAt: Long
)
