package com.photoflow.organizer.presentation.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photoflow.organizer.data.media.MediaPermissionHelper
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.model.DashboardCounts
import com.photoflow.organizer.presentation.components.PermissionBanner
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras
import kotlin.math.roundToInt

private data class DashboardMenuItem(
    val title: String,
    val subtitle: String,
    val countLabel: String?,
    val icon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    onStartOrganize: () -> Unit,
    onOpenAllPhotos: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSimilar: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semanticColors = PhotoFlowThemeExtras.colors

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val updatedState = MediaPermissionHelper.getPermissionState(context)
        viewModel.onPermissionStateChanged(updatedState, forceSync = true)
    }

    LaunchedEffect(Unit) {
        val currentState = MediaPermissionHelper.getPermissionState(context)
        viewModel.onPermissionStateChanged(currentState, forceSync = true)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val latestState = MediaPermissionHelper.getPermissionState(context)
        viewModel.onPermissionStateChanged(latestState)
    }

    val counts = uiState.counts
    val menuItems = listOf(
        DashboardMenuItem(
            title = "所有照片",
            subtitle = "依拍攝時間瀏覽全部照片",
            countLabel = "${counts.totalPhotos}",
            icon = Icons.Rounded.PhotoLibrary,
            accentColor = MaterialTheme.colorScheme.primary,
            onClick = onOpenAllPhotos
        ),
        DashboardMenuItem(
            title = "收藏照片",
            subtitle = "查看已標記收藏的精選照片",
            countLabel = "${counts.favoritePhotos}",
            icon = Icons.Rounded.FavoriteBorder,
            accentColor = semanticColors.favorite,
            onClick = onOpenFavorites
        ),
        DashboardMenuItem(
            title = "相簿管理",
            subtitle = "管理自訂虛擬相簿與手機相簿",
            countLabel = "${counts.albumCount}",
            icon = Icons.Rounded.Collections,
            accentColor = semanticColors.album,
            onClick = onOpenAlbums
        ),
        DashboardMenuItem(
            title = "垃圾桶",
            subtitle = "安全暫存區，復原或確認永久刪除",
            countLabel = "${counts.trashedPhotos}",
            icon = Icons.Rounded.DeleteOutline,
            accentColor = semanticColors.trash,
            onClick = onOpenTrash
        ),
        DashboardMenuItem(
            title = "相似照片",
            subtitle = "比對重複或視覺相似照片並手動篩選",
            countLabel = null,
            icon = Icons.Rounded.Compare,
            accentColor = MaterialTheme.colorScheme.secondary,
            onClick = onOpenSimilar
        ),
        DashboardMenuItem(
            title = "設定",
            subtitle = "主題、手勢靈敏度、權限與快取管理",
            countLabel = null,
            icon = Icons.Rounded.Settings,
            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onOpenSettings
        )
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DashboardHeader(
                    isSyncing = uiState.isSyncing,
                    canSync = uiState.permissionState != MediaPermissionState.DENIED,
                    onRefreshClick = { viewModel.syncMediaLibrary() }
                )
            }

            if (uiState.permissionState != MediaPermissionState.GRANTED_ALL) {
                item {
                    PermissionBanner(
                        permissionState = uiState.permissionState,
                        onRequestPermission = {
                            permissionLauncher.launch(
                                MediaPermissionHelper.requiredPermissionsForRequest()
                            )
                        },
                        onOpenSettings = {
                            context.startActivity(
                                MediaPermissionHelper.createAppSettingsIntent(context)
                            )
                        }
                    )
                }
            }

            if (uiState.syncError != null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.syncError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                DashboardStatsCard(counts = counts)
            }

            item {
                StartOrganizeCard(
                    unorganizedCount = counts.unorganizedPhotos,
                    onStartOrganize = onStartOrganize
                )
            }

            item {
                Text(
                    text = "功能分類",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(
                count = menuItems.size,
                key = { index -> menuItems[index].title }
            ) { index ->
                DashboardMenuRow(item = menuItems[index])
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    isSyncing: Boolean,
    canSync: Boolean,
    onRefreshClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesomeMotion,
                contentDescription = "PhotoFlow Logo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PhotoFlow",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "準備好整理您的手機相簿了嗎？",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isSyncing) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp
            )
        } else if (canSync) {
            IconButton(onClick = onRefreshClick) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "重新掃描照片"
                )
            }
        }
    }
}

@Composable
private fun DashboardStatsCard(counts: DashboardCounts) {
    val progressPercent = (counts.organizedProgress * 100f).roundToInt()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近整理進度",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$progressPercent%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { counts.organizedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatCell(label = "照片總數", value = counts.totalPhotos)
                StatCell(label = "已整理", value = counts.organizedPhotos)
                StatCell(label = "待整理", value = counts.unorganizedPhotos)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatCell(label = "收藏數", value = counts.favoritePhotos)
                StatCell(label = "垃圾桶", value = counts.trashedPhotos)
                StatCell(label = "相簿數", value = counts.albumCount)
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StartOrganizeCard(
    unorganizedCount: Int,
    onStartOrganize: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "開始整理照片",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (unorganizedCount > 0) {
                        "尚有 $unorganizedCount 張照片等待整理"
                    } else {
                        "上下左右直覺滑動，快速分類與清理"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(onClick = onStartOrganize) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "開始")
            }
        }
    }
}

@Composable
private fun DashboardMenuRow(item: DashboardMenuItem) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = item.onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(item.accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.countLabel != null) {
                Text(
                    text = item.countLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
