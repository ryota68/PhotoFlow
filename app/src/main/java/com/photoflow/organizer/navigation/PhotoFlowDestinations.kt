package com.photoflow.organizer.navigation

import android.net.Uri
import com.photoflow.organizer.domain.model.AlbumSourceType

/**
 * Navigation routes for all primary PhotoFlow modules.
 */
sealed class PhotoFlowRoute(val route: String) {
    data object Dashboard : PhotoFlowRoute("dashboard")
    data object Organize : PhotoFlowRoute("organize?startPhotoId={startPhotoId}") {
        fun createRoute(startPhotoId: Long? = null): String {
            return if (startPhotoId != null) {
                "organize?startPhotoId=$startPhotoId"
            } else {
                "organize"
            }
        }
    }
    data object AllPhotos : PhotoFlowRoute("all_photos")
    data object Favorites : PhotoFlowRoute("favorites")
    data object Albums : PhotoFlowRoute("albums")
    data object AlbumDetail :
        PhotoFlowRoute("album_detail/{sourceType}/{albumId}?albumName={albumName}") {
        fun createRoute(sourceType: AlbumSourceType, albumId: Long, albumName: String): String {
            val encodedName = Uri.encode(albumName)
            return "album_detail/${sourceType.name}/$albumId?albumName=$encodedName"
        }
    }
    data object Trash : PhotoFlowRoute("trash")
    data object Similar : PhotoFlowRoute("similar")
    data object Settings : PhotoFlowRoute("settings")
}
