package com.photoflow.organizer.domain.similarity

import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.SimilarMatchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ImageSimilarityAnalyzerTest {

    @Test
    fun sha256_producesIdenticalHashForIdenticalContent() {
        val bytes = "photoflow-sample-image-bytes".toByteArray()
        val h1 = FileHashCalculator.sha256(ByteArrayInputStream(bytes))
        val h2 = FileHashCalculator.sha256(ByteArrayInputStream(bytes.copyOf()))
        val h3 = FileHashCalculator.sha256(ByteArrayInputStream("different".toByteArray()))

        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    @Test
    fun dHash_andPHash_detectSimilarGradientsAndRejectOppositeGradients() {
        val leftToRightBright = IntArray(9 * 8) { idx -> (idx % 9) * 28 }
        val leftToRightSlightlyNoisy = IntArray(9 * 8) { idx -> ((idx % 9) * 28 + 3).coerceAtMost(255) }
        val rightToLeftBright = IntArray(9 * 8) { idx -> (8 - (idx % 9)) * 28 }

        val d1 = PerceptualHashCalculator.computeDHash(leftToRightBright)
        val d2 = PerceptualHashCalculator.computeDHash(leftToRightSlightlyNoisy)
        val d3 = PerceptualHashCalculator.computeDHash(rightToLeftBright)

        assertTrue(PerceptualHashCalculator.similarityRatio(d1, d2) >= 0.95f)
        assertTrue(PerceptualHashCalculator.similarityRatio(d1, d3) < 0.25f)

        val pPixels1 = IntArray(32 * 32) { idx -> ((idx % 32) + (idx / 32)) * 4 }
        val pPixels2 = IntArray(32 * 32) { idx -> (((idx % 32) + (idx / 32)) * 4 + 2).coerceAtMost(255) }
        val p1 = PerceptualHashCalculator.computePHash(pPixels1)
        val p2 = PerceptualHashCalculator.computePHash(pPixels2)
        assertTrue(PerceptualHashCalculator.similarityRatio(p1, p2) >= 0.90f)
    }

    @Test
    fun analyzer_groupsExactAndVisualMatchesSeparatelyWithoutAutoDelete() {
        val exact1 = samplePhoto(1L, fileSize = 5000L, fileHash = "abc123", dHash = 0L, pHash = 0L)
        val exact2 = samplePhoto(2L, fileSize = 5000L, fileHash = "abc123", dHash = 0L, pHash = 0L)
        val sim1 = samplePhoto(3L, fileSize = 4200L, fileHash = "hash3", dHash = 0x0F0F0F0F0F0F0F0FL, pHash = 0x1111111111111111L)
        val sim2 = samplePhoto(4L, fileSize = 4100L, fileHash = "hash4", dHash = 0x0F0F0F0F0F0F0F0EL, pHash = 0x1111111111111113L)
        val unique = samplePhoto(5L, fileSize = 9000L, fileHash = "hash5", dHash = -1L, pHash = -1L)

        val groups = ImageSimilarityAnalyzer().groupSimilarPhotos(
            listOf(exact1, exact2, sim1, sim2, unique)
        )

        assertEquals(2, groups.size)
        val exactGroup = groups.first { it.matchType == SimilarMatchType.EXACT_HASH }
        assertEquals(setOf(1L, 2L), exactGroup.members.map { it.first.id }.toSet())

        val visualGroup = groups.first { it.matchType == SimilarMatchType.PERCEPTUAL_PHASH }
        assertEquals(setOf(3L, 4L), visualGroup.members.map { it.first.id }.toSet())
    }

    private fun samplePhoto(
        id: Long,
        fileSize: Long,
        fileHash: String,
        dHash: Long,
        pHash: Long
    ) = Photo(
        id = id,
        uri = "content://media/external/images/media/$id",
        fileName = "IMG_$id.jpg",
        dateTaken = 1700000000000L + id,
        dateModified = 1700000000000L + id,
        fileSize = fileSize,
        width = 4000,
        height = 3000,
        mimeType = "image/jpeg",
        bucketId = 1L,
        bucketName = "Camera",
        albumId = null,
        isFavorite = false,
        isTrashed = false,
        trashedAt = null,
        isOrganized = false,
        fileHash = fileHash,
        dHash = dHash,
        pHash = pHash,
        createdAt = 1700000000000L
    )
}
