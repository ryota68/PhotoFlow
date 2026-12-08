package com.photoflow.organizer.domain.similarity

import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.SimilarMatchType
import kotlin.math.abs
import kotlin.math.max

class ExactFileHashDetector : SimilarityDetector {
    override val matchType: SimilarMatchType = SimilarMatchType.EXACT_HASH

    override fun computeSimilarity(first: Photo, second: Photo): Float? {
        if (first.fileSize <= 0L || first.fileSize != second.fileSize) return null
        val hashA = first.fileHash ?: return null
        val hashB = second.fileHash ?: return null
        return if (hashA == hashB) 1.0f else null
    }
}

class PerceptualHashDetector(
    private val minSimilarityThreshold: Float = 0.875f // <= 8 bits difference out of 64
) : SimilarityDetector {

    override val matchType: SimilarMatchType = SimilarMatchType.PERCEPTUAL_PHASH

    override fun computeSimilarity(first: Photo, second: Photo): Float? {
        if (!hasCompatibleDimensions(first, second)) return null

        val dSim = if (first.dHash != null && second.dHash != null) {
            PerceptualHashCalculator.similarityRatio(first.dHash, second.dHash)
        } else {
            null
        }
        val pSim = if (first.pHash != null && second.pHash != null) {
            PerceptualHashCalculator.similarityRatio(first.pHash, second.pHash)
        } else {
            null
        }

        val combined = when {
            dSim != null && pSim != null -> (dSim * 0.45f) + (pSim * 0.55f)
            pSim != null -> pSim
            dSim != null -> dSim
            else -> return null
        }

        return if (combined >= minSimilarityThreshold) combined else null
    }

    private fun hasCompatibleDimensions(first: Photo, second: Photo): Boolean {
        if (first.width <= 0 || first.height <= 0 || second.width <= 0 || second.height <= 0) {
            return true
        }
        val ratioA = first.width.toFloat() / first.height.toFloat()
        val ratioB = second.width.toFloat() / second.height.toFloat()
        val maxRatio = max(ratioA, ratioB)
        return abs(ratioA - ratioB) / maxRatio <= 0.25f
    }
}

data class ClusteredSimilarGroup(
    val matchType: SimilarMatchType,
    val members: List<Pair<Photo, Float>>
)

/**
 * Combines exact and perceptual detectors to partition photos into non-overlapping similarity groups.
 */
class ImageSimilarityAnalyzer(
    private val exactDetector: ExactFileHashDetector = ExactFileHashDetector(),
    private val perceptualDetectors: List<SimilarityDetector> = listOf(PerceptualHashDetector())
) {

    fun groupSimilarPhotos(photos: List<Photo>): List<ClusteredSimilarGroup> {
        if (photos.size < 2) return emptyList()

        val result = mutableListOf<ClusteredSimilarGroup>()
        val assignedToExact = HashSet<Long>()

        // 1. Exact duplicate grouping by (fileSize, fileHash) in O(N)
        val exactBuckets = photos
            .filter { !it.fileHash.isNullOrEmpty() && it.fileSize > 0L }
            .groupBy { it.fileSize to it.fileHash!! }

        for ((_, bucket) in exactBuckets) {
            if (bucket.size >= 2) {
                val valid = bucket.filter { other ->
                    exactDetector.computeSimilarity(bucket.first(), other) != null
                }
                if (valid.size >= 2) {
                    result.add(
                        ClusteredSimilarGroup(
                            matchType = SimilarMatchType.EXACT_HASH,
                            members = valid.sortedByDescending { it.dateTaken }.map { it to 1.0f }
                        )
                    )
                    valid.forEach { assignedToExact.add(it.id) }
                }
            }
        }

        // 2. Perceptual similarity clustering on remaining photos using Union-Find
        val remaining = photos.filter { it.id !in assignedToExact }
        if (remaining.size < 2) return result

        val parent = IntArray(remaining.size) { it }
        val maxScoreForIndex = FloatArray(remaining.size) { 0f }

        fun find(x: Int): Int {
            var root = x
            while (parent[root] != root) root = parent[root]
            var curr = x
            while (curr != root) {
                val next = parent[curr]
                parent[curr] = root
                curr = next
            }
            return root
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        for (i in remaining.indices) {
            for (j in i + 1 until remaining.size) {
                val photoA = remaining[i]
                val photoB = remaining[j]
                var bestScore = 0f
                for (detector in perceptualDetectors) {
                    val score = detector.computeSimilarity(photoA, photoB)
                    if (score != null && score > bestScore) {
                        bestScore = score
                    }
                }
                if (bestScore > 0f) {
                    union(i, j)
                    if (bestScore > maxScoreForIndex[i]) maxScoreForIndex[i] = bestScore
                    if (bestScore > maxScoreForIndex[j]) maxScoreForIndex[j] = bestScore
                }
            }
        }

        val clusters = remaining.indices.groupBy { find(it) }
        for ((_, indices) in clusters) {
            if (indices.size >= 2) {
                val members = indices
                    .map { idx -> remaining[idx] to maxScoreForIndex[idx].coerceIn(0f, 0.99f) }
                    .sortedByDescending { it.first.dateTaken }
                result.add(
                    ClusteredSimilarGroup(
                        matchType = SimilarMatchType.PERCEPTUAL_PHASH,
                        members = members
                    )
                )
            }
        }

        return result
    }
}
