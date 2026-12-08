package com.photoflow.organizer.presentation.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photoflow.organizer.data.media.MediaPermissionHelper
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.presentation.theme.AppThemeMode
import com.photoflow.organizer.utils.FileSizeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.updatePermissionState(MediaPermissionHelper.getPermissionState(context))
    }

    LaunchedEffect(Unit) {
        viewModel.updatePermissionState(MediaPermissionHelper.getPermissionState(context))
        viewModel.refreshCacheSize()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.updatePermissionState(MediaPermissionHelper.getPermissionState(context))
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
                title = { Text("設定") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SettingsSectionCard(title = "外觀主題") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeOptionChip(
                            label = "淺色模式",
                            selected = uiState.settings.themeMode == AppThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(AppThemeMode.LIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeOptionChip(
                            label = "深色模式",
                            selected = uiState.settings.themeMode == AppThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(AppThemeMode.DARK) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeOptionChip(
                            label = "系統主題",
                            selected = uiState.settings.themeMode == AppThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(AppThemeMode.SYSTEM) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SettingsSectionCard(title = "手勢與整理體驗") {
                    val sensitivityPct = (uiState.settings.swipeSensitivity * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("滑動靈敏度", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$sensitivityPct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = uiState.settings.swipeSensitivity,
                        onValueChange = { viewModel.setSwipeSensitivity(it) },
                        valueRange = 0.5f..1.5f
                    )
                    Text(
                        text = "數值越高，輕輕滑動即可觸發分類；數值越低可減少誤觸。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    SettingsSwitchRow(
                        title = "啟用滑動動畫",
                        subtitle = "放開手指時播放流暢 Spring 回彈與飛出動畫",
                        checked = uiState.settings.swipeAnimationEnabled,
                        onCheckedChange = { viewModel.setSwipeAnimationEnabled(it) }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    SettingsSwitchRow(
                        title = "整理完成提示",
                        subtitle = "瀏覽完佇列最後一張照片時顯示本輪完成頁面",
                        checked = uiState.settings.showCompletionPrompt,
                        onCheckedChange = { viewModel.setShowCompletionPrompt(it) }
                    )
                }
            }

            item {
                SettingsSectionCard(title = "垃圾桶安全設定") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(text = "永久刪除二次確認", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "安全保護已強制啟用：永久刪除前一律跳出確認視窗並經 Android 系統授權",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = true, onCheckedChange = null, enabled = false)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "暫存數量提醒門檻",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20, 50, 100).forEach { threshold ->
                            FilterChip(
                                selected = uiState.settings.trashWarningThreshold == threshold,
                                onClick = { viewModel.setTrashWarningThreshold(threshold) },
                                label = { Text("${threshold} 張") }
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "照片權限管理") {
                    val permText = when (uiState.permissionState) {
                        MediaPermissionState.GRANTED_ALL -> "完整照片存取權限（已授權）"
                        MediaPermissionState.GRANTED_PARTIAL -> "部分照片存取權限（Android 14+ 選取項目）"
                        MediaPermissionState.DENIED -> "未授權或權限已被撤銷"
                    }
                    Text(
                        text = "目前狀態：$permText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    MediaPermissionHelper.requiredPermissionsForRequest()
                                )
                            }
                        ) {
                            Text(
                                if (uiState.permissionState == MediaPermissionState.GRANTED_PARTIAL) {
                                    "選取更多照片"
                                } else {
                                    "檢查／要求權限"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    MediaPermissionHelper.createAppSettingsIntent(context)
                                )
                            }
                        ) {
                            Text("前往系統設定")
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "儲存空間與快取") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App 內部快取", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "縮圖快取大小：${FileSizeFormatter.format(uiState.cacheSizeBytes)}（不會影響手機原始照片）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            enabled = !uiState.isClearingCache,
                            onClick = { viewModel.clearCache() }
                        ) {
                            Text(if (uiState.isClearingCache) "清除中…" else "清除快取")
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "關於 PhotoFlow") {
                    Text(
                        text = "版本：${uiState.appVersionName} (${uiState.appVersionCode})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "套件名稱：${uiState.applicationId}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = "隱私聲明：所有照片分類、雜湊比對與資料庫紀錄皆 100% 保留於本機裝置，絕不上傳雲端。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        modifier = modifier
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
