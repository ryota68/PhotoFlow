package com.photoflow.organizer.domain.similarity

import kotlin.math.PI
import kotlin.math.cos

/**
 * Pure Kotlin perceptual hashing algorithms (dHash & DCT-based pHash) operating on grayscale luminance arrays.
 */
object PerceptualHashCalculator {

    const val DHASH_WIDTH = 9
    const val DHASH_HEIGHT = 8
    const val PHASH_SIZE = 32
    private const val PHASH_DCT_SIZE = 8

    /**
     * Computes a 64-bit difference hash (dHash) from a 9x8 grayscale luminance array (values 0..255).
     */
    fun computeDHash(luminance9x8: IntArray): Long {
        require(luminance9x8.size == DHASH_WIDTH * DHASH_HEIGHT) {
            "Expected ${DHASH_WIDTH * DHASH_HEIGHT} pixels for dHash"
        }
        var hash = 0L
        var bit = 0
        for (y in 0 until DHASH_HEIGHT) {
            val rowOffset = y * DHASH_WIDTH
            for (x in 0 until DHASH_HEIGHT) {
                if (luminance9x8[rowOffset + x] < luminance9x8[rowOffset + x + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    /**
     * Computes a 64-bit DCT perceptual hash (pHash) from a 32x32 grayscale luminance array.
     */
    fun computePHash(luminance32x32: IntArray): Long {
        require(luminance32x32.size == PHASH_SIZE * PHASH_SIZE) {
            "Expected ${PHASH_SIZE * PHASH_SIZE} pixels for pHash"
        }

        // 1D DCT on rows (only first 8 frequency columns needed)
        val rowDct = DoubleArray(PHASH_SIZE * PHASH_DCT_SIZE)
        for (y in 0 until PHASH_SIZE) {
            val rowBase = y * PHASH_SIZE
            for (u in 0 until PHASH_DCT_SIZE) {
                var sum = 0.0
                for (x in 0 until PHASH_SIZE) {
                    sum += luminance32x32[rowBase + x] * cos(((2 * x + 1) * u * PI) / (2.0 * PHASH_SIZE))
                }
                rowDct[y * PHASH_DCT_SIZE + u] = sum
            }
        }

        // 1D DCT on columns for top-left 8x8 low-frequency block
        val dctValues = DoubleArray(PHASH_DCT_SIZE * PHASH_DCT_SIZE)
        for (v in 0 until PHASH_DCT_SIZE) {
            for (u in 0 until PHASH_DCT_SIZE) {
                var sum = 0.0
                for (y in 0 until PHASH_SIZE) {
                    sum += rowDct[y * PHASH_DCT_SIZE + u] * cos(((2 * y + 1) * v * PI) / (2.0 * PHASH_SIZE))
                }
                val cu = if (u == 0) 1.0 / kotlin.math.sqrt(2.0) else 1.0
                val cv = if (v == 0) 1.0 / kotlin.math.sqrt(2.0) else 1.0
                dctValues[v * PHASH_DCT_SIZE + u] = (2.0 / PHASH_SIZE) * cu * cv * sum
            }
        }

        // Exclude DC term (index 0) and threshold against median
        val acValues = dctValues.sliceArray(1 until dctValues.size)
        val sorted = acValues.sortedArray()
        val median = (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0

        var hash = 0L
        for (i in 0 until 64) {
            val value = dctValues[i]
            if (i > 0 && value > median) {
                hash = hash or (1L shl i)
            }
        }
        return hash
    }

    fun hammingDistance(hashA: Long, hashB: Long): Int {
        return java.lang.Long.bitCount(hashA xor hashB)
    }

    fun similarityRatio(hashA: Long, hashB: Long): Float {
        val distance = hammingDistance(hashA, hashB)
        return (64 - distance) / 64f
    }

    fun argbToLuminance(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return ((299 * r) + (587 * g) + (114 * b)) / 1000
    }
}
