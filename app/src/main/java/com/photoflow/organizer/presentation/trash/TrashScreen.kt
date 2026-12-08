package com.photoflow.organizer.presentation.trash

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.presentation.components.ConfirmDeleteDialog
import com.photoflow.organizer.presentation.components.FullscreenPhotoViewer
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import com.photoflow.organizer.utils.DateFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrashViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val semanticColors = PhotoFlowThemeExtras.colors

    val osDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onOsDeleteResult(resultOk = result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(uiState.pendingOsDeleteRequest) {
        val request = uiState.pendingOsDeleteRequest ?: return@LaunchedEffect
        val intentSenderRequest = IntentSenderRequest.Builder(request.intentSender).build()
        osDeleteLauncher.launch(intentSenderRequest)
    }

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
                            if (uiState.selectedCount > 0) {
                                "已選取 ${uiState.selectedCount} 張"
                            } else {
                                "暫存垃圾桶 (${uiState.trashedPhotos.size})"
                            }
                        )
                        if (uiState.selectedCount == 0 && uiState.trashedPhotos.isNotEmpty()) {
                            Text(
                                text = "照片尚未從手機刪除，可隨時復原",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (uiState.selectedCount > 0) {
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
                    if (uiState.trashedPhotos.isNotEmpty()) {
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "全選")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (uiState.trashedPhotos.isNotEmpty()) {
                TrashBottomActionBar(
                    selectedCount = uiState.selectedCount,
                    trashColor = semanticColors.trash,
                    onRestoreSelected = { viewModel.restoreSelected() },
                    onDeleteSelected = { viewModel.requestDeleteSelected() },
                    onRestoreAll = { viewModel.restoreAll() },
                    onEmptyTrash = { viewModel.requestEmptyTrash() }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isDeleting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (uiState.trashedPhotos.size >= uiState.trashWarningThreshold) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = semanticColors.trashContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "暫存垃圾桶已累計 ${uiState.trashedPhotos.size} 張照片，建議檢視後復原或確認清理空間。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semanticColors.trash,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (uiState.trashedPhotos.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("暫存垃圾桶是空的", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "整理照片時向上滑動會先暫存於此，不會立即刪除",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.trashedPhotos, key = { it.id }) { photo ->
                        TrashPhotoRow(
                            photo = photo,
                            isSelected = photo.id in uiState.selectedIds,
                            trashColor = semanticColors.trash,
                            onToggleSelect = { viewModel.toggleSelection(photo.id) },
                            onPreview = { viewModel.setPreviewPhoto(photo) },
                            onRestore = { viewModel.restoreSingle(photo.id) },
                            onDeletePermanent = { viewModel.requestDeleteSingle(photo) }
                        )
                    }
                }
            }
        }
    }

    uiState.pendingConfirmation?.let { confirmation ->
        ConfirmDeleteDialog(
            targetCount = confirmation.photos.size,
            isEmptyTrash = confirmation.isEmptyTrash,
            onConfirm = { viewModel.confirmPermanentDelete() },
            onDismiss = { viewModel.dismissConfirmation() }
        )
    }

    uiState.previewPhoto?.let { photo ->
        FullscreenPhotoViewer(
            photo = photo,
            onDismiss = { viewModel.setPreviewPhoto(null) }
        )
    }
}

@Composable
private fun TrashPhotoRow(
    photo: Photo,
    isSelected: Boolean,
    trashColor: androidx.compose.ui.graphics.Color,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanent: () -> Unit
) {
    val context = LocalContext.current
    val shape = MaterialTheme.shapes.medium

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onToggleSelect),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleSelect) {
                Icon(
                    imageVector = if (isSelected) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = if (isSelected) "已選取" else "選取",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .size(Size(240, 240))
                    .crossfade(true)
                    .build(),
                contentDescription = photo.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPreview)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = photo.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "移入日期：${DateFormatters.formatDateTime(photo.trashedAt ?: photo.dateModified)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onRestore) {
                Icon(
                    imageVector = Icons.Rounded.RestoreFromTrash,
                    contentDescription = "單張復原",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDeletePermanent) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = "單張永久刪除",
                    tint = trashColor
                )
            }
        }
    }
}

@Composable
private fun TrashBottomActionBar(
    selectedCount: Int,
    trashColor: androidx.compose.ui.graphics.Color,
    onRestoreSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRestoreAll: () -> Unit,
    onEmptyTrash: () -> Unit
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedCount > 0) {
                OutlinedButton(
                    onClick = onRestoreSelected,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("復原 ($selectedCount)")
                }
                Button(
                    onClick = onDeleteSelected,
                    colors = ButtonDefaults.buttonColors(containerColor = trashColor),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("永久刪除 ($selectedCount)")
                }
            } else {
                OutlinedButton(
                    onClick = onRestoreAll,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("全部復原")
                }
                Button(
                    onClick = onEmptyTrash,
                    colors = ButtonDefaults.buttonColors(containerColor = trashColor),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("清空垃圾桶")
                }
            }
        }
    }
}
