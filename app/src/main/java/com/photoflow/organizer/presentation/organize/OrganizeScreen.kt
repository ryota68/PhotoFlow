package com.photoflow.organizer.presentation.organize

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.presentation.components.AlbumPickerBottomSheet
import com.photoflow.organizer.presentation.components.FullscreenPhotoViewer
import com.photoflow.organizer.presentation.components.PhotoDetailBottomSheet
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import com.photoflow.organizer.utils.DateFormatters
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrganizeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val semanticColors = PhotoFlowThemeExtras.colors
    var showQuickCreateFolderDialog by remember { mutableStateOf(false) }
    var isCurrentPhotoZoomed by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = uiState.currentIndex,
        pageCount = { uiState.photos.size }
    )

    // Sync ViewModel index changes (buttons, quick folder auto-advance, undo) -> Pager
    LaunchedEffect(uiState.currentIndex, uiState.photos.size) {
        if (uiState.photos.isNotEmpty() && pagerState.currentPage != uiState.currentIndex) {
            val target = uiState.currentIndex.coerceIn(0, uiState.photos.lastIndex)
            if (uiState.swipeAnimationEnabled && kotlin.math.abs(pagerState.currentPage - target) == 1) {
                pagerState.animateScrollToPage(target, animationSpec = tween(durationMillis = 150))
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    // Sync user HorizontalPager swipes -> ViewModel
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                isCurrentPhotoZoomed = false
                viewModel.onPageSelected(page)
            }
    }

    // Preload adjacent photos into Coil MemoryCache so switching is instantaneous
    LaunchedEffect(uiState.currentIndex, uiState.photos) {
        if (uiState.photos.isEmpty()) return@LaunchedEffect
        val loader = context.imageLoader
        val indicesToPreload = listOf(
            uiState.currentIndex - 1,
            uiState.currentIndex + 1,
            uiState.currentIndex + 2
        )
        indicesToPreload.forEach { idx ->
            val photo = uiState.photos.getOrNull(idx) ?: return@forEach
            val request = ImageRequest.Builder(context)
                .data(photo.uri)
                .size(Size(1600, 1600))
                .build()
            loader.enqueue(request)
        }
    }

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
                    onNext = { viewModel.onNextPhoto() }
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
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !isCurrentPhotoZoomed,
                        key = { page -> uiState.photos[page].id },
                        pageSpacing = 12.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        val pagePhoto = uiState.photos[page]
                        SwipeablePhotoCard(
                            photo = pagePhoto,
                            swipeSensitivity = uiState.swipeSensitivity,
                            swipeAnimationEnabled = uiState.swipeAnimationEnabled,
                            onSwipeUpTrash = { viewModel.onSwipeUpTrash() },
                            onSwipeDownFavorite = { viewModel.onSwipeDownFavorite(toggle = false) },
                            onTapFullscreen = { viewModel.setFullscreen(true) },
                            onLongPressDetails = { viewModel.setShowDetailSheet(true) },
                            onZoomStateChanged = { zoomed ->
                                if (page == pagerState.currentPage) {
                                    isCurrentPhotoZoomed = zoomed
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    PhotoMetaStrip(
                        dateTaken = DateFormatters.formatDateTime(currentPhoto.dateTaken),
                        deviceAlbumName = currentPhoto.bucketName,
                        virtualAlbumNames = uiState.currentPhotoAlbumNames
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    QuickFolderShortcutBar(
                        albums = uiState.virtualAlbums,
                        selectedAlbumIds = uiState.currentPhotoAlbumIds,
                        onFolderClick = { album ->
                            viewModel.onQuickFolderShortcutClick(album.id, album.name)
                        },
                        onCreateFolderClick = { showQuickCreateFolderDialog = true }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }

    if (showQuickCreateFolderDialog) {
        QuickCreateFolderDialog(
            onConfirm = { name ->
                showQuickCreateFolderDialog = false
                viewModel.onCreateAlbumAndAdd(name, autoAdvance = true)
            },
            onDismiss = { showQuickCreateFolderDialog = false }
        )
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
            onCreateAlbum = { name -> viewModel.onCreateAlbumAndAdd(name, autoAdvance = false) },
            onDismiss = { viewModel.setShowAlbumPicker(false) }
        )
    }
}

@Composable
private fun QuickFolderShortcutBar(
    albums: List<Album>,
    selectedAlbumIds: Set<Long>,
    onFolderClick: (Album) -> Unit,
    onCreateFolderClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "快速分類至資料夾（點選即歸類並跳下一張）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item(key = "add_folder_shortcut") {
                AssistChip(
                    onClick = onCreateFolderClick,
                    label = { Text("新增資料夾") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    )
                )
            }

            items(albums, key = { it.id }) { album ->
                val isSelected = album.id in selectedAlbumIds
                FilterChip(
                    selected = isSelected,
                    onClick = { onFolderClick(album) },
                    label = {
                        Text(
                            text = album.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickCreateFolderDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增分類資料夾") },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = { Text("資料夾名稱（例如：旅遊、工作）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = folderName.isNotBlank(),
                onClick = { onConfirm(folderName.trim()) }
            ) {
                Text("建立並歸類")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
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
            append(" · 已分類：")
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
                label = "全部資料夾",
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
                .size(46.dp)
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
            text = "您已瀏覽完目前佇列中的所有照片，可前往相簿管理將分類匯出到手機資料夾，或到垃圾桶清理空間。",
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
