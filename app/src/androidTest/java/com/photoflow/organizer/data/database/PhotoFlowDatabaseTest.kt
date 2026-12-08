package com.photoflow.organizer.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.photoflow.organizer.data.dao.ActionHistoryDao
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.dao.SimilarGroupDao
import com.photoflow.organizer.data.entity.ActionHistoryEntity
import com.photoflow.organizer.data.entity.AlbumEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.entity.SimilarGroupEntity
import com.photoflow.organizer.domain.model.ActionType
import com.photoflow.organizer.domain.model.PhotoStateSnapshot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoFlowDatabaseTest {

    private lateinit var db: PhotoFlowDatabase
    private lateinit var photoDao: PhotoDao
    private lateinit var albumDao: AlbumDao
    private lateinit var actionHistoryDao: ActionHistoryDao
    private lateinit var similarGroupDao: SimilarGroupDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PhotoFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        photoDao = db.photoDao()
        albumDao = db.albumDao()
        actionHistoryDao = db.actionHistoryDao()
        similarGroupDao = db.similarGroupDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun syncFromMediaStore_preservesExistingOrganizationState() = runBlocking {
        val initial = samplePhoto(id = 101L, fileName = "IMG_001.jpg")
        photoDao.syncFromMediaStore(listOf(initial))
        photoDao.updatePhotoState(
            photoId = 101L,
            isFavorite = true,
            isTrashed = false,
            trashedAt = null,
            isOrganized = true,
            albumId = null
        )

        val updatedMetadata = samplePhoto(id = 101L, fileName = "IMG_001_RENAMED.jpg")
        photoDao.syncFromMediaStore(listOf(updatedMetadata))

        val loaded = photoDao.getById(101L)!!
        assertEquals("IMG_001_RENAMED.jpg", loaded.fileName)
        assertTrue(loaded.isFavorite)
        assertTrue(loaded.isOrganized)
    }

    @Test
    fun albumCrossRef_andForeignKeys_cascadeCleanly() = runBlocking {
        val photo = samplePhoto(id = 201L, fileName = "IMG_002.jpg")
        photoDao.syncFromMediaStore(listOf(photo))

        val albumId = albumDao.insertAlbum(
            AlbumEntity(name = "日本旅遊", createdAt = 1000L, updatedAt = 1000L)
        )
        albumDao.insertPhotoAlbumCrossRefs(
            listOf(PhotoAlbumCrossRef(photoId = 201L, albumId = albumId, addedAt = 1001L))
        )

        val albums = albumDao.observeVirtualAlbumsWithCount().first()
        assertEquals(1, albums.size)
        assertEquals(1, albums.first().photoCount)
        assertEquals(photo.uri, albums.first().coverPhotoUri)

        albumDao.deleteAlbumById(albumId)
        assertTrue(albumDao.getAlbumIdsForPhoto(201L).isEmpty())
    }

    @Test
    fun deletingPhoto_cascadesActionHistoryAndSimilarMembers() = runBlocking {
        val p1 = samplePhoto(id = 301L, fileName = "A.jpg")
        val p2 = samplePhoto(id = 302L, fileName = "B.jpg")
        photoDao.syncFromMediaStore(listOf(p1, p2))

        val snapshot = PhotoStateSnapshot(
            isFavorite = false,
            isTrashed = false,
            trashedAt = null,
            isOrganized = false,
            primaryAlbumId = null
        )
        actionHistoryDao.insert(
            ActionHistoryEntity(
                photoUri = p1.uri,
                previousState = snapshot.encode(),
                currentState = snapshot.copy(isFavorite = true, isOrganized = true).encode(),
                actionType = ActionType.FAVORITE.name,
                createdAt = 5000L
            )
        )

        similarGroupDao.replaceAllGroups(
            listOf(
                SimilarGroupEntity(matchType = "EXACT_HASH", createdAt = 6000L) to listOf(
                    301L to 1.0f,
                    302L to 1.0f
                )
            )
        )

        photoDao.deleteByIds(listOf(301L))

        assertNull(actionHistoryDao.getLatestAction())
        val groups = similarGroupDao.observeGroupsWithMembers().first()
        assertEquals(1, groups.size)
        assertEquals(1, groups.first().members.size)
        assertEquals(302L, groups.first().members.first().photo.id)
    }

    private fun samplePhoto(id: Long, fileName: String): PhotoEntity = PhotoEntity(
        id = id,
        uri = "content://media/external/images/media/$id",
        fileName = fileName,
        dateTaken = 1700000000000L + id,
        dateModified = 1700000000000L + id,
        fileSize = 204800L,
        width = 4032,
        height = 3024,
        mimeType = "image/jpeg",
        bucketId = 999L,
        bucketName = "Camera",
        createdAt = 1700000000000L
    )
}
