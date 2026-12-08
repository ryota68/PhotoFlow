package com.photoflow.organizer.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.photoflow.organizer.presentation.albums.AlbumDetailScreen
import com.photoflow.organizer.presentation.albums.AlbumsScreen
import com.photoflow.organizer.presentation.allphotos.AllPhotosScreen
import com.photoflow.organizer.presentation.dashboard.DashboardScreen
import com.photoflow.organizer.presentation.favorites.FavoritesScreen
import com.photoflow.organizer.presentation.organize.OrganizeScreen
import com.photoflow.organizer.presentation.settings.SettingsScreen
import com.photoflow.organizer.presentation.similar.SimilarPhotosScreen
import com.photoflow.organizer.presentation.trash.TrashScreen

@Composable
fun PhotoFlowNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = PhotoFlowRoute.Dashboard.route,
        modifier = modifier
    ) {
        composable(PhotoFlowRoute.Dashboard.route) {
            DashboardScreen(
                onStartOrganize = {
                    navController.navigate(PhotoFlowRoute.Organize.createRoute())
                },
                onOpenAllPhotos = {
                    navController.navigate(PhotoFlowRoute.AllPhotos.route)
                },
                onOpenFavorites = {
                    navController.navigate(PhotoFlowRoute.Favorites.route)
                },
                onOpenAlbums = {
                    navController.navigate(PhotoFlowRoute.Albums.route)
                },
                onOpenTrash = {
                    navController.navigate(PhotoFlowRoute.Trash.route)
                },
                onOpenSimilar = {
                    navController.navigate(PhotoFlowRoute.Similar.route)
                },
                onOpenSettings = {
                    navController.navigate(PhotoFlowRoute.Settings.route)
                }
            )
        }

        composable(
            route = PhotoFlowRoute.Organize.route,
            arguments = listOf(
                navArgument("startPhotoId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) {
            OrganizeScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(PhotoFlowRoute.AllPhotos.route) {
            AllPhotosScreen(
                onNavigateBack = { navController.popBackStack() },
                onStartOrganizeFromPhoto = { photoId ->
                    navController.navigate(PhotoFlowRoute.Organize.createRoute(photoId))
                }
            )
        }

        composable(PhotoFlowRoute.Favorites.route) {
            FavoritesScreen(
                onNavigateBack = { navController.popBackStack() },
                onStartOrganizeFromPhoto = { photoId ->
                    navController.navigate(PhotoFlowRoute.Organize.createRoute(photoId))
                }
            )
        }

        composable(PhotoFlowRoute.Albums.route) {
            AlbumsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenAlbumDetail = { album ->
                    navController.navigate(
                        PhotoFlowRoute.AlbumDetail.createRoute(
                            sourceType = album.sourceType,
                            albumId = album.id,
                            albumName = album.name
                        )
                    )
                }
            )
        }

        composable(
            route = PhotoFlowRoute.AlbumDetail.route,
            arguments = listOf(
                navArgument("sourceType") { type = NavType.StringType },
                navArgument("albumId") { type = NavType.LongType },
                navArgument("albumName") {
                    type = NavType.StringType
                    defaultValue = "相簿"
                }
            )
        ) {
            AlbumDetailScreen(
                onNavigateBack = { navController.popBackStack() },
                onStartOrganizeFromPhoto = { photoId ->
                    navController.navigate(PhotoFlowRoute.Organize.createRoute(photoId))
                }
            )
        }

        composable(PhotoFlowRoute.Trash.route) {
            TrashScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(PhotoFlowRoute.Similar.route) {
            SimilarPhotosScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(PhotoFlowRoute.Settings.route) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
