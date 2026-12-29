package com.photoflow.organizer.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.photoflow.organizer.data.entity.AlbumEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.data.entity.PhotoEntity
import kotlinx.coroutines.flow.Flow

data class VirtualAlbumWithCountTuple(
    val id: Long,
    val name: String,
    val coverPhotoUri: String?,
    val photoCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface AlbumDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE albums SET name = :newName, updatedAt = :updatedAt WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, newName: String, updatedAt: Long)

    @Query("UPDATE albums SET coverPhotoUri = :coverPhotoUri, updatedAt = :updatedAt WHERE id = :albumId")
    suspend fun updateAlbumCover(albumId: Long, coverPhotoUri: String?, updatedAt: Long)

    @Query("DELETE FROM albums WHERE id = :albumId")
    suspend fun deleteAlbumById(albumId: Long)

    @Query("SELECT COUNT(*) FROM albums")
    fun observeVirtualAlbumCount(): Flow<Int>

    @Query(
        """
        SELECT
            a.id,
            a.name,
            COALESCE(
                a.coverPhotoUri,
                (
                    SELECT p.uri
                    FROM photo_album_cross_ref r
                    INNER JOIN photos p ON p.id = r.photoId
                    WHERE r.albumId = a.id AND p.isTrashed = 0
                    ORDER BY r.addedAt DESC
                    LIMIT 1
                )
            ) AS coverPhotoUri,
            (
                SELECT COUNT(*)
                FROM photo_album_cross_ref r
                INNER JOIN photos p ON p.id = r.photoId
                WHERE r.albumId = a.id AND p.isTrashed = 0
            ) AS photoCount,
            a.createdAt,
            a.updatedAt
        FROM albums a
        ORDER BY a.updatedAt DESC, a.id DESC
        """
    )
    fun observeVirtualAlbumsWithCount(): Flow<List<VirtualAlbumWithCountTuple>>

    @Query(
        """
        SELECT p.*
        FROM photos p
        INNER JOIN photo_album_cross_ref r ON p.id = r.photoId
        WHERE r.albumId = :albumId AND p.isTrashed = 0
        ORDER BY p.dateTaken DESC, p.id DESC
        """
    )
    fun observePhotosInAlbum(albumId: Long): Flow<List<PhotoEntity>>

    @Query(
        """
        SELECT p.*
        FROM photos p
        INNER JOIN photo_album_cross_ref r ON p.id = r.photoId
        WHERE r.albumId = :albumId AND p.isTrashed = 0
        ORDER BY p.dateTaken DESC, p.id DESC
        """
    )
    suspend fun getPhotosInAlbumOnce(albumId: Long): List<PhotoEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhotoAlbumCrossRefs(refs: List<PhotoAlbumCrossRef>)

    @Query("DELETE FROM photo_album_cross_ref WHERE albumId = :albumId AND photoId IN (:photoIds)")
    suspend fun removePhotosFromAlbum(albumId: Long, photoIds: List<Long>)

    @Query("DELETE FROM photo_album_cross_ref WHERE photoId = :photoId")
    suspend fun clearAlbumsForPhoto(photoId: Long)

    @Query("SELECT albumId FROM photo_album_cross_ref WHERE photoId = :photoId")
    suspend fun getAlbumIdsForPhoto(photoId: Long): List<Long>

    @Query("SELECT albumId FROM photo_album_cross_ref WHERE photoId = :photoId")
    fun observeAlbumIdsForPhoto(photoId: Long): Flow<List<Long>>

    @Query(
        """
        SELECT a.name
        FROM albums a
        INNER JOIN photo_album_cross_ref r ON a.id = r.albumId
        WHERE r.photoId = :photoId
        ORDER BY a.name ASC
        """
    )
    fun observeAlbumNamesForPhoto(photoId: Long): Flow<List<String>>

    @Transaction
    suspend fun replacePhotoAlbums(photoId: Long, albumIds: List<Long>, timestamp: Long) {
        clearAlbumsForPhoto(photoId)
        if (albumIds.isNotEmpty()) {
            insertPhotoAlbumCrossRefs(
                albumIds.distinct().map { albumId ->
                    PhotoAlbumCrossRef(
                        photoId = photoId,
                        albumId = albumId,
                        addedAt = timestamp
                    )
                }
            )
        }
    }
}
