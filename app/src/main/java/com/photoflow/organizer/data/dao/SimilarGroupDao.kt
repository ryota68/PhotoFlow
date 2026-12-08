package com.photoflow.organizer.data.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.entity.SimilarGroupEntity
import com.photoflow.organizer.data.entity.SimilarGroupMemberEntity
import kotlinx.coroutines.flow.Flow

data class SimilarMemberWithPhoto(
    @Embedded val member: SimilarGroupMemberEntity,
    @Relation(
        parentColumn = "photoId",
        entityColumn = "id"
    )
    val photo: PhotoEntity
)

data class SimilarGroupWithMembers(
    @Embedded val group: SimilarGroupEntity,
    @Relation(
        entity = SimilarGroupMemberEntity::class,
        parentColumn = "id",
        entityColumn = "groupId"
    )
    val members: List<SimilarMemberWithPhoto>
)

@Dao
interface SimilarGroupDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: SimilarGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<SimilarGroupMemberEntity>)

    @Query("DELETE FROM similar_groups")
    suspend fun clearAllGroups()

    @Transaction
    suspend fun replaceAllGroups(
        groupsWithMembers: List<Pair<SimilarGroupEntity, List<Pair<Long, Float>>>>
    ) {
        clearAllGroups()
        for ((group, memberScores) in groupsWithMembers) {
            val groupId = insertGroup(group)
            val members = memberScores.map { (photoId, score) ->
                SimilarGroupMemberEntity(
                    groupId = groupId,
                    photoId = photoId,
                    similarityScore = score
                )
            }
            if (members.isNotEmpty()) {
                insertMembers(members)
            }
        }
    }

    @Transaction
    @Query("SELECT * FROM similar_groups ORDER BY createdAt DESC, id ASC")
    fun observeGroupsWithMembers(): Flow<List<SimilarGroupWithMembers>>
}
