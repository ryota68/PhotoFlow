package com.photoflow.organizer.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.photoflow.organizer.data.dao.ActionHistoryDao
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.dao.SimilarGroupDao
import com.photoflow.organizer.data.entity.ActionHistoryEntity
import com.photoflow.organizer.data.entity.AlbumEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.entity.SimilarGroupEntity
import com.photoflow.organizer.data.entity.SimilarGroupMemberEntity

@Database(
    entities = [
        PhotoEntity::class,
        AlbumEntity::class,
        PhotoAlbumCrossRef::class,
        ActionHistoryEntity::class,
        SimilarGroupEntity::class,
        SimilarGroupMemberEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class PhotoFlowDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao
    abstract fun albumDao(): AlbumDao
    abstract fun actionHistoryDao(): ActionHistoryDao
    abstract fun similarGroupDao(): SimilarGroupDao

    companion object {
        const val DATABASE_NAME = "photoflow.db"
    }
}
