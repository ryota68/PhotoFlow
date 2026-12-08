package com.photoflow.organizer.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.photoflow.organizer.domain.model.ActionHistory
import com.photoflow.organizer.domain.model.ActionType
import com.photoflow.organizer.domain.model.PhotoStateSnapshot

@Entity(
    tableName = "action_history",
    foreignKeys = [
        ForeignKey(
            entity = PhotoEntity::class,
            parentColumns = ["uri"],
            childColumns = ["photoUri"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["photoUri"]),
        Index(value = ["createdAt"])
    ]
)
data class ActionHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val photoUri: String,
    val previousState: String,
    val currentState: String,
    val actionType: String,
    val createdAt: Long
) {
    fun toDomain(): ActionHistory = ActionHistory(
        id = id,
        photoUri = photoUri,
        previousState = PhotoStateSnapshot.decode(previousState),
        currentState = PhotoStateSnapshot.decode(currentState),
        actionType = runCatching { ActionType.valueOf(actionType) }.getOrDefault(ActionType.SKIP),
        createdAt = createdAt
    )
}
