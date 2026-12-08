package com.photoflow.organizer.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "similar_groups",
    indices = [
        Index(value = ["createdAt"])
    ]
)
data class SimilarGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val matchType: String,
    val createdAt: Long
)
