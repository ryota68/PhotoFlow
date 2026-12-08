package com.photoflow.organizer.domain.model

enum class SimilarMatchType {
    EXACT_HASH,
    PERCEPTUAL_DHASH,
    PERCEPTUAL_PHASH
}

data class SimilarMember(
    val photo: Photo,
    val similarityScore: Float
)

data class SimilarGroup(
    val id: Long,
    val matchType: SimilarMatchType,
    val members: List<SimilarMember>,
    val createdAt: Long
)
