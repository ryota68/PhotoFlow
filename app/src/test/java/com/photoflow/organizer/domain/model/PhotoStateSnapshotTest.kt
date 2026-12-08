package com.photoflow.organizer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoStateSnapshotTest {

    @Test
    fun encodeAndDecode_preservesAllFieldsAndAlbumIds() {
        val original = PhotoStateSnapshot(
            isFavorite = true,
            isTrashed = false,
            trashedAt = null,
            isOrganized = true,
            primaryAlbumId = 7L,
            albumIds = listOf(7L, 12L, 99L)
        )

        val encoded = original.encode()
        val decoded = PhotoStateSnapshot.decode(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun encodeAndDecode_handlesTrashedStateWithEmptyAlbums() {
        val original = PhotoStateSnapshot(
            isFavorite = false,
            isTrashed = true,
            trashedAt = 1733460000000L,
            isOrganized = true,
            primaryAlbumId = null,
            albumIds = emptyList()
        )

        val decoded = PhotoStateSnapshot.decode(original.encode())

        assertEquals(original, decoded)
    }
}
