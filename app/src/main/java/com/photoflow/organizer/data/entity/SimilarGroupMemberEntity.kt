package com.photoflow.organizer.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "similar_group_members",
    primaryKeys = ["groupId", "photoId"],
    foreignKeys = [
        ForeignKey(
            entity = SimilarGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PhotoEntity::class,
            parentColumns = ["id"],
            childColumns = ["photoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["photoId"])
    ]
)
data class SimilarGroupMemberEntity(
    val groupId: Long,
    val photoId: Long,
    val similarityScore: Float
)
