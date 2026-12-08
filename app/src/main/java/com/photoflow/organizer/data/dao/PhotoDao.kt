package com.photoflow.organizer.data.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.photoflow.organizer.data.entity.PhotoEntity
import kotlinx.coroutines.flow.Flow

data class DashboardCountsTuple(
    val totalPhotos: Int,
    val organizedPhotos: Int,
    val unorganizedPhotos: Int,
    val favoritePhotos: Int,
    val trashedPhotos: Int
)

data class DeviceBucketTuple(
    val bucketId: Long,
    val bucketName: String,
    val photoCount: Int,
    val coverPhotoUri: String?,
    val latestDateTaken: Long
)

@Dao
interface PhotoDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(photos: List<PhotoEntity>): List<Long>

    @Query(
        """
        UPDATE photos SET
            uri = :uri,
            fileName = :fileName,
            dateTaken = :dateTaken,
            dateModified = :dateModified,
            fileSize = :fileSize,
            width = :width,
            height = :height,
            mimeType = :mimeType,
            bucketId = :bucketId,
            bucketName = :bucketName
        WHERE id = :id
        """
    )
    suspend fun updateMediaMetadata(
        id: Long,
        uri: String,
        fileName: String,
        dateTaken: Long,
        dateModified: Long,
        fileSize: Long,
        width: Int,
        height: Int,
        mimeType: String,
        bucketId: Long,
        bucketName: String
    )

    @Transaction
    suspend fun syncFromMediaStore(photos: List<PhotoEntity>) {
        val insertResults = insertIgnore(photos)
        photos.forEachIndexed { index, photo ->
            if (insertResults[index] == -1L) {
                updateMediaMetadata(
                    id = photo.id,
                    uri = photo.uri,
                    fileName = photo.fileName,
                    dateTaken = photo.dateTaken,
                    dateModified = photo.dateModified,
                    fileSize = photo.fileSize,
                    width = photo.width,
                    height = photo.height,
                    mimeType = photo.mimeType,
                    bucketId = photo.bucketId,
                    bucketName = photo.bucketName
                )
            }
        }
    }

    @Query(
        """
        SELECT
            COUNT(*) AS totalPhotos,
            COALESCE(SUM(CASE WHEN isTrashed = 0 AND isOrganized = 1 THEN 1 ELSE 0 END), 0) AS organizedPhotos,
            COALESCE(SUM(CASE WHEN isTrashed = 0 AND isOrganized = 0 THEN 1 ELSE 0 END), 0) AS unorganizedPhotos,
            COALESCE(SUM(CASE WHEN isTrashed = 0 AND isFavorite = 1 THEN 1 ELSE 0 END), 0) AS favoritePhotos,
            COALESCE(SUM(CASE WHEN isTrashed = 1 THEN 1 ELSE 0 END), 0) AS trashedPhotos
        FROM photos
        """
    )
    fun observeDashboardCounts(): Flow<DashboardCountsTuple>

    @Query("SELECT * FROM photos WHERE isTrashed = 0 ORDER BY dateTaken DESC, id DESC")
    fun pagingSourceAllActivePhotos(): PagingSource<Int, PhotoEntity>

    @Query("SELECT * FROM photos WHERE isTrashed = 0 ORDER BY dateTaken DESC, id DESC")
    fun observeActivePhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE isFavorite = 1 AND isTrashed = 0 ORDER BY dateTaken DESC, id DESC")
    fun observeFavorites(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE isTrashed = 1 ORDER BY trashedAt DESC, dateTaken DESC")
    fun observeTrashed(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE bucketId = :bucketId AND isTrashed = 0 ORDER BY dateTaken DESC, id DESC")
    fun observePhotosByBucket(bucketId: Long): Flow<List<PhotoEntity>>

    @Query(
        """
        SELECT
            bucketId,
            MAX(bucketName) AS bucketName,
            COUNT(*) AS photoCount,
            (
                SELECT p2.uri FROM photos p2
                WHERE p2.bucketId = p1.bucketId AND p2.isTrashed = 0
                ORDER BY p2.dateTaken DESC, p2.id DESC
                LIMIT 1
            ) AS coverPhotoUri,
            MAX(dateTaken) AS latestDateTaken
        FROM photos p1
        WHERE isTrashed = 0
        GROUP BY bucketId
        ORDER BY latestDateTaken DESC
        """
    )
    fun observeDeviceBuckets(): Flow<List<DeviceBucketTuple>>

    @Query("SELECT * FROM photos WHERE isTrashed = 0 ORDER BY dateTaken DESC, id DESC")
    suspend fun getActivePhotos(): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): PhotoEntity?

    @Query("SELECT * FROM photos WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<PhotoEntity>

    @Query("SELECT id FROM photos")
    suspend fun getAllPhotoIds(): List<Long>

    @Query(
        """
        UPDATE photos SET
            isFavorite = :isFavorite,
            isTrashed = :isTrashed,
            trashedAt = :trashedAt,
            isOrganized = :isOrganized,
            albumId = :albumId
        WHERE id = :photoId
        """
    )
    suspend fun updatePhotoState(
        photoId: Long,
        isFavorite: Boolean,
        isTrashed: Boolean,
        trashedAt: Long?,
        isOrganized: Boolean,
        albumId: Long?
    )

    @Query("UPDATE photos SET isFavorite = :isFavorite, isOrganized = 1 WHERE id IN (:photoIds)")
    suspend fun updateFavoriteBatch(photoIds: List<Long>, isFavorite: Boolean)

    @Query("UPDATE photos SET isTrashed = 1, trashedAt = :trashedAt, isOrganized = 1 WHERE id IN (:photoIds)")
    suspend fun markTrashedBatch(photoIds: List<Long>, trashedAt: Long)

    @Query("UPDATE photos SET isTrashed = 0, trashedAt = NULL WHERE id IN (:photoIds)")
    suspend fun restoreFromTrashBatch(photoIds: List<Long>)

    @Query("UPDATE photos SET isTrashed = 0, trashedAt = NULL WHERE isTrashed = 1")
    suspend fun restoreAllTrashed()

    @Query("UPDATE photos SET fileHash = :fileHash, dHash = :dHash, pHash = :pHash WHERE id = :photoId")
    suspend fun updateHashes(photoId: Long, fileHash: String?, dHash: Long?, pHash: Long?)

    @Query("DELETE FROM photos WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM photos WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)
}
