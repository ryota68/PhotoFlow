package com.photoflow.organizer.presentation.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.presentation.components.AlbumPickerBottomSheet
import com.photoflow.organizer.presentation.components.FullscreenPhotoViewer
import com.photoflow.organizer.presentation.components.PhotoGrid
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    onNavigateBack: () -> Unit,
    onStartOrganizeFromPhoto: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlbumDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
                    Column {
                        Text(
                            if (uiState.selectionMode) {
                                "已選取 ${uiState.selectedIds.size} 張"
                            } else {
                                uiState.albumName
                            }
                        )
                        if (!uiState.selectionMode) {
                            Text(
                                text = if (uiState.sourceType == AlbumSourceType.VIRTUAL) {
                                    "${uiState.photos.size} 張 · 虛擬相簿"
                                } else {
                                    "${uiState.photos.size} 張 · 手機相簿 (唯讀)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                actions = {
                    if (uiState.sourceType == AlbumSourceType.VIRTUAL && !uiState.selectionMode) {
                        IconButton(onClick = { viewModel.setShowAddPhotosSheet(true) }) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "加入照片")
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
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (uiState.sourceType == AlbumSourceType.VIRTUAL) {
                            TextButton(onClick = { viewModel.removeSelectedFromVirtualAlbum() }) {
                                Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null)
                                Text(" 移出")
                            }
                        }
                        TextButton(onClick = { viewModel.setShowAlbumPicker(true) }) {
                            Icon(
                                Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = semanticColors.album
                            )
                            Text(" 分類")
                        }
                        TextButton(onClick = { viewModel.favoriteSelected() }) {
                            Icon(
                                Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = semanticColors.favorite
                            )
                            Text(" 收藏")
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
        if (uiState.photos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("此相簿目前沒有照片", style = MaterialTheme.typography.titleMedium)
                    if (uiState.sourceType == AlbumSourceType.VIRTUAL) {
                        TextButton(
                            onClick = { viewModel.setShowAddPhotosSheet(true) },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text("選擇照片加入此相簿")
                        }
                    }
                }
            }
        } else {
            PhotoGrid(
                photos = uiState.photos,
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
            onDismiss = { viewModel.dismissPreview() },
            onOrganizeFromHere = {
                viewModel.dismissPreview()
                onStartOrganizeFromPhoto(photo.id)
            }
        )
    }

    if (uiState.showAlbumPicker) {
        AlbumPickerBottomSheet(
            albums = uiState.virtualAlbums,
            selectedAlbumIds = emptySet(),
            onToggleAlbum = { targetAlbumId -> viewModel.addSelectedToOtherAlbum(targetAlbumId) },
            onCreateAlbum = { name -> viewModel.createAlbumAndAddSelected(name) },
            onDismiss = { viewModel.setShowAlbumPicker(false) }
        )
    }

    if (uiState.showAddPhotosSheet) {
        ModalBottomSheet(onDismissRequest = { viewModel.setShowAddPhotosSheet(false) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "加入照片至「${uiState.albumName}」",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        enabled = uiState.addCandidateSelectedIds.isNotEmpty(),
                        onClick = { viewModel.confirmAddPhotosToCurrentAlbum() }
                    ) {
                        Text("加入 (${uiState.addCandidateSelectedIds.size})")
                    }
                }
                if (uiState.allAvailablePhotos.isEmpty()) {
                    Text(
                        text = "沒有更多可加入的照片。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    PhotoGrid(
                        photos = uiState.allAvailablePhotos,
                        selectedIds = uiState.addCandidateSelectedIds,
                        selectionMode = true,
                        onPhotoClick = { viewModel.toggleAddCandidate(it.id) },
                        onPhotoLongClick = { viewModel.toggleAddCandidate(it.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                    )
                }
            }
        }
    }
}
