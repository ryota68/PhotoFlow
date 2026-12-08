package com.photoflow.organizer.presentation.similar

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.photoflow.organizer.domain.model.SimilarGroup
import com.photoflow.organizer.domain.model.SimilarMember
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import com.photoflow.organizer.utils.DateFormatters
import com.photoflow.organizer.utils.FileSizeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparePhotosScreen(
    group: SimilarGroup,
    uiState: SimilarUiState,
    onNavigateBack: () -> Unit,
    onSelectMode: (CompareDisplayMode) -> Unit,
    onSelectLeft: (Int) -> Unit,
    onSelectRight: (Int) -> Unit,
    onTogglePair: () -> Unit,
    onToggleMarkTrash: (Long) -> Unit,
    onKeepOnlyThis: (Long) -> Unit,
    onMoveMarkedToTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val members = group.members
    val leftMember = members.getOrNull(uiState.leftIndex) ?: members.firstOrNull()
    val rightMember = members.getOrNull(uiState.rightIndex) ?: members.lastOrNull()
    val trashColor = PhotoFlowThemeExtras.colors.trash

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("並排 / 切換比較 (${members.size} 張)") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已勾選清理 ${uiState.markedForTrashIds.size} 張",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = uiState.markedForTrashIds.isNotEmpty(),
                        onClick = onMoveMarkedToTrash,
                        colors = ButtonDefaults.buttonColors(containerColor = trashColor)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("移至垃圾桶")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.compareMode == CompareDisplayMode.SIDE_BY_SIDE,
                    onClick = { onSelectMode(CompareDisplayMode.SIDE_BY_SIDE) },
                    label = { Text("左右並排") },
                    leadingIcon = {
                        Icon(Icons.Rounded.ViewColumn, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
                FilterChip(
                    selected = uiState.compareMode == CompareDisplayMode.TOGGLE_SWITCH,
                    onClick = { onSelectMode(CompareDisplayMode.TOGGLE_SWITCH) },
                    label = { Text("前後切換") },
                    leadingIcon = {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (leftMember != null && rightMember != null) {
                when (uiState.compareMode) {
                    CompareDisplayMode.SIDE_BY_SIDE -> {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComparePhotoPane(
                                label = "圖 A (#${uiState.leftIndex + 1})",
                                member = leftMember,
                                isMarkedTrash = leftMember.photo.id in uiState.markedForTrashIds,
                                onToggleTrash = { onToggleMarkTrash(leftMember.photo.id) },
                                onKeepOnlyThis = { onKeepOnlyThis(leftMember.photo.id) },
                                modifier = Modifier.weight(1f)
                            )
                            ComparePhotoPane(
                                label = "圖 B (#${uiState.rightIndex + 1})",
                                member = rightMember,
                                isMarkedTrash = rightMember.photo.id in uiState.markedForTrashIds,
                                onToggleTrash = { onToggleMarkTrash(rightMember.photo.id) },
                                onKeepOnlyThis = { onKeepOnlyThis(rightMember.photo.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    CompareDisplayMode.TOGGLE_SWITCH -> {
                        val activeMember = if (uiState.toggleShowingSecond) rightMember else leftMember
                        val activeLabel = if (uiState.toggleShowingSecond) {
                            "圖 B (#${uiState.rightIndex + 1})"
                        } else {
                            "圖 A (#${uiState.leftIndex + 1})"
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComparePhotoPane(
                                label = activeLabel,
                                member = activeMember,
                                isMarkedTrash = activeMember.photo.id in uiState.markedForTrashIds,
                                onToggleTrash = { onToggleMarkTrash(activeMember.photo.id) },
                                onKeepOnlyThis = { onKeepOnlyThis(activeMember.photo.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = onTogglePair,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (uiState.toggleShowingSecond) "切換查看 圖 A" else "切換查看 圖 B"
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "點選縮圖指派至「圖 A」，長按或使用按鈕指派至「圖 B」",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(members, key = { _, m -> m.photo.id }) { index, member ->
                    val isLeft = index == uiState.leftIndex
                    val isRight = index == uiState.rightIndex
                    val isMarkedTrash = member.photo.id in uiState.markedForTrashIds

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isLeft || isRight) 2.dp else 1.dp,
                                color = when {
                                    isMarkedTrash -> trashColor
                                    isLeft -> MaterialTheme.colorScheme.primary
                                    isRight -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (!isLeft) onSelectLeft(index) else onSelectRight(index)
                            }
                            .padding(4.dp)
                    ) {
                        val context = LocalContext.current
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(member.photo.uri)
                                .size(Size(180, 180))
                                .build(),
                            contentDescription = member.photo.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            if (isLeft) Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            if (isRight) Text("B", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            if (isMarkedTrash) Text("刪", style = MaterialTheme.typography.labelMedium, color = trashColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparePhotoPane(
    label: String,
    member: SimilarMember,
    isMarkedTrash: Boolean,
    onToggleTrash: () -> Unit,
    onKeepOnlyThis: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photo = member.photo
    val trashColor = PhotoFlowThemeExtras.colors.trash
    val similarityPct = (member.similarityScore * 100f).roundToInt()

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$label · $similarityPct%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onToggleTrash,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isMarkedTrash) {
                            Icons.Rounded.DeleteOutline
                        } else {
                            Icons.Rounded.CheckCircle
                        },
                        contentDescription = if (isMarkedTrash) "已標記清理" else "保留此張",
                        tint = if (isMarkedTrash) trashColor else PhotoFlowThemeExtras.colors.success
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photo.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = photo.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = photo.fileName,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = DateFormatters.formatDateTime(photo.dateTaken),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${photo.width}x${photo.height} · ${FileSizeFormatter.format(photo.fileSize)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onKeepOnlyThis,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("只留此張", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onToggleTrash,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isMarkedTrash) "取消清理" else "標記清理",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMarkedTrash) MaterialTheme.colorScheme.onSurface else trashColor
                    )
                }
            }
        }
    }
}
