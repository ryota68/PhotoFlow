package com.photoflow.organizer.domain.similarity

import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.SimilarMatchType
import java.io.InputStream
import java.security.MessageDigest

/**
 * Extensible contract for similarity scoring between two photos.
 * Returning null indicates the two photos are not considered a match by this detector.
 */
interface SimilarityDetector {
    val matchType: SimilarMatchType
    fun computeSimilarity(first: Photo, second: Photo): Float?
}

object FileHashCalculator {
    private const val BUFFER_SIZE = 16 * 1024

    fun sha256(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
}
