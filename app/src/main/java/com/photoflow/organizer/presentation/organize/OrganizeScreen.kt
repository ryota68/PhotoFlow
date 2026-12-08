package com.photoflow.organizer.presentation.organize

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photoflow.organizer.presentation.components.AlbumPickerBottomSheet
import com.photoflow.organizer.presentation.components.FullscreenPhotoViewer
import com.photoflow.organizer.presentation.components.PhotoDetailBottomSheet
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import com.photoflow.organizer.utils.DateFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrganizeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val semanticColors = PhotoFlowThemeExtras.colors

    LaunchedEffect(uiState.statusBannerMessage, uiState.latestAction?.id) {
        val message = uiState.statusBannerMessage ?: return@LaunchedEffect
        val actionLabel = if (uiState.latestAction != null) "復原" else null
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = actionLabel,
            withDismissAction = true
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.onUndoLastAction()
        }
        viewModel.clearBannerMessage()
    }

    val currentPhoto = uiState.currentPhoto

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(snackbarData = data)
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "整理照片",
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (uiState.photos.isNotEmpty()) {
                            Text(
                                text = "第 ${uiState.currentIndex + 1} / ${uiState.photos.size} 張 · 剩餘 ${uiState.remainingCount} 張",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(
                        enabled = uiState.latestAction != null,
                        onClick = { viewModel.onUndoLastAction() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "復原上一步"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (currentPhoto != null && !uiState.isCompletedSession) {
                OrganizeBottomBar(
                    isFavorite = currentPhoto.isFavorite,
                    hasPrevious = uiState.currentIndex > 0,
                    hasNext = uiState.currentIndex < uiState.photos.lastIndex,
                    trashColor = semanticColors.trash,
                    favoriteColor = semanticColors.favorite,
                    albumColor = semanticColors.album,
                    onTrash = { viewModel.onSwipeUpTrash() },
                    onToggleFavorite = { viewModel.onSwipeDownFavorite(toggle = true) },
                    onOpenAlbums = { viewModel.setShowAlbumPicker(true) },
                    onPrevious = { viewModel.onPreviousPhoto() },
                    onNext = { viewModel.onNextPhoto(markAsReviewed = true) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            if (uiState.photos.isNotEmpty()) {
                val progress = ((uiState.currentIndex + 1).toFloat() / uiState.photos.size.toFloat())
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            when {
                uiState.photos.isEmpty() -> {
                    EmptyOrganizeView(
                        onNavigateBack = onNavigateBack,
                        modifier = Modifier.weight(1f)
                    )
                }
                uiState.isCompletedSession -> {
                    CompletedOrganizeView(
                        onReviewAgain = { viewModel.restartSession() },
                        onNavigateBack = onNavigateBack,
                        modifier = Modifier.weight(1f)
                    )
                }
                currentPhoto != null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        SwipeablePhotoCard(
                            photo = currentPhoto,
                            swipeSensitivity = uiState.swipeSensitivity,
                            swipeAnimationEnabled = uiState.swipeAnimationEnabled,
                            onSwipeUpTrash = { viewModel.onSwipeUpTrash() },
                            onSwipeDownFavorite = { viewModel.onSwipeDownFavorite(toggle = false) },
                            onSwipeLeftNext = { viewModel.onNextPhoto(markAsReviewed = true) },
                            onSwipeRightPrevious = { viewModel.onPreviousPhoto() },
                            onTapFullscreen = { viewModel.setFullscreen(true) },
                            onLongPressDetails = { viewModel.setShowDetailSheet(true) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PhotoMetaStrip(
                        dateTaken = DateFormatters.formatDateTime(currentPhoto.dateTaken),
                        deviceAlbumName = currentPhoto.bucketName,
                        virtualAlbumNames = uiState.currentPhotoAlbumNames
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (uiState.isFullscreen && currentPhoto != null) {
        FullscreenPhotoViewer(
            photo = currentPhoto,
            onDismiss = { viewModel.setFullscreen(false) },
            onShowDetails = {
                viewModel.setFullscreen(false)
                viewModel.setShowDetailSheet(true)
            }
        )
    }

    if (uiState.showDetailSheet && currentPhoto != null) {
        PhotoDetailBottomSheet(
            photo = currentPhoto,
            virtualAlbumNames = uiState.currentPhotoAlbumNames,
            onDismiss = { viewModel.setShowDetailSheet(false) }
        )
    }

    if (uiState.showAlbumPicker && currentPhoto != null) {
        AlbumPickerBottomSheet(
            albums = uiState.virtualAlbums,
            selectedAlbumIds = uiState.currentPhotoAlbumIds,
            onToggleAlbum = { albumId -> viewModel.onToggleAlbum(albumId) },
            onCreateAlbum = { name -> viewModel.onCreateAlbumAndAdd(name) },
            onDismiss = { viewModel.setShowAlbumPicker(false) }
        )
    }
}

@Composable
private fun PhotoMetaStrip(
    dateTaken: String,
    deviceAlbumName: String,
    virtualAlbumNames: List<String>
) {
    val albumDisplay = buildString {
        append(deviceAlbumName)
        if (virtualAlbumNames.isNotEmpty()) {
            append(" · ")
            append(virtualAlbumNames.joinToString("、"))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = dateTaken,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = albumDisplay,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OrganizeBottomBar(
    isFavorite: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    trashColor: Color,
    favoriteColor: Color,
    albumColor: Color,
    onTrash: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAlbums: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrganizeActionButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = "上一張",
                tint = MaterialTheme.colorScheme.onSurface,
                enabled = hasPrevious,
                onClick = onPrevious
            )
            OrganizeActionButton(
                icon = Icons.Rounded.DeleteOutline,
                label = "垃圾桶",
                tint = trashColor,
                enabled = true,
                onClick = onTrash
            )
            OrganizeActionButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (isFavorite) "已收藏" else "收藏",
                tint = favoriteColor,
                enabled = true,
                onClick = onToggleFavorite
            )
            OrganizeActionButton(
                icon = Icons.Rounded.Collections,
                label = "相簿",
                tint = albumColor,
                enabled = true,
                onClick = onOpenAlbums
            )
            OrganizeActionButton(
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                label = "下一張",
                tint = MaterialTheme.colorScheme.primary,
                enabled = hasNext,
                onClick = onNext
            )
        }
    }
}

@Composable
private fun OrganizeActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) tint.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun EmptyOrganizeView(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "目前沒有可整理的照片",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "請確認已授予照片存取權限，或於首頁重新同步手機相簿。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onNavigateBack) {
            Text("返回首頁")
        }
    }
}

@Composable
private fun CompletedOrganizeView(
    onReviewAgain: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircleOutline,
            contentDescription = null,
            tint = PhotoFlowThemeExtras.colors.success,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "太棒了！本輪整理完成",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "您已瀏覽完目前佇列中的所有照片，可前往暫存垃圾桶確認清理或再看一次。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onReviewAgain) {
                Text("再整理一次")
            }
            Button(onClick = onNavigateBack) {
                Text("返回首頁")
            }
        }
    }
}
