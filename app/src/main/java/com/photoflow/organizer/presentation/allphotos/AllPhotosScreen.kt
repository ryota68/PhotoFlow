package com.photoflow.organizer.presentation.allphotos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.photoflow.organizer.presentation.components.AlbumPickerBottomSheet
import com.photoflow.organizer.presentation.components.FullscreenPhotoViewer
import com.photoflow.organizer.presentation.components.PagedPhotoGrid
import com.photoflow.organizer.presentation.components.PhotoDetailBottomSheet
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllPhotosScreen(
    onNavigateBack: () -> Unit,
    onStartOrganizeFromPhoto: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AllPhotosViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagingItems = viewModel.pagedPhotos.collectAsLazyPagingItems()
    val snackbarHostState = remember { SnackbarHostState() }
    val semanticColors = PhotoFlowThemeExtras.colors

    LaunchedEffect(uiState.message) {
        val msg = uiState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (uiState.selectionMode) {
                        Text("已選取 ${uiState.selectedIds.size} 張")
                    } else {
                        Text("所有照片 (${pagingItems.itemCount})")
                    }
                },
                navigationIcon = {
                    if (uiState.selectionMode) {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "取消選取")
                        }
                    } else {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (uiState.selectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(onClick = { viewModel.favoriteSelected() }) {
                            Icon(
                                Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = semanticColors.favorite
                            )
                            Text(" 收藏")
                        }
                        TextButton(onClick = { viewModel.setShowAlbumPicker(true) }) {
                            Icon(
                                Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = semanticColors.album
                            )
                            Text(" 加入相簿")
                        }
                        TextButton(onClick = { viewModel.trashSelected() }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = semanticColors.trash
                            )
                            Text(" 垃圾桶", color = semanticColors.trash)
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (pagingItems.itemCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("尚無照片資料", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "長按照片可進入多選批次分類模式",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        } else {
            PagedPhotoGrid(
                pagingItems = pagingItems,
                selectedIds = uiState.selectedIds,
                selectionMode = uiState.selectionMode,
                onPhotoClick = { viewModel.onPhotoClick(it) },
                onPhotoLongClick = { viewModel.onPhotoLongClick(it) },
                modifier = Modifier.padding(padding)
            )
        }
    }

    uiState.previewPhoto?.let { photo ->
        FullscreenPhotoViewer(
            photo = photo,
            onDismiss = { viewModel.setPreviewPhoto(null) },
            onShowDetails = {
                viewModel.setPreviewPhoto(null)
                viewModel.setDetailPhoto(photo)
            },
            onOrganizeFromHere = {
                viewModel.setPreviewPhoto(null)
                onStartOrganizeFromPhoto(photo.id)
            }
        )
    }

    uiState.detailPhoto?.let { photo ->
        PhotoDetailBottomSheet(
            photo = photo,
            virtualAlbumNames = emptyList(),
            onDismiss = { viewModel.setDetailPhoto(null) }
        )
    }

    if (uiState.showAlbumPicker) {
        AlbumPickerBottomSheet(
            albums = uiState.virtualAlbums,
            selectedAlbumIds = emptySet(),
            onToggleAlbum = { albumId -> viewModel.addSelectedToAlbum(albumId) },
            onCreateAlbum = { name -> viewModel.createAlbumAndAddSelected(name) },
            onDismiss = { viewModel.setShowAlbumPicker(false) }
        )
    }
}
