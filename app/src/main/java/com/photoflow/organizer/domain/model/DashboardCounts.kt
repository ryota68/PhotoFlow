package com.photoflow.organizer.domain.model

data class DashboardCounts(
    val totalPhotos: Int = 0,
    val organizedPhotos: Int = 0,
    val unorganizedPhotos: Int = 0,
    val favoritePhotos: Int = 0,
    val trashedPhotos: Int = 0,
    val albumCount: Int = 0
) {
    val organizedProgress: Float
        get() = if (totalPhotos <= 0) 0f else (organizedPhotos.toFloat() / totalPhotos.toFloat()).coerceIn(0f, 1f)
}
