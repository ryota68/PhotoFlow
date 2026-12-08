package com.photoflow.organizer.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.photoflow.organizer.presentation.theme.PhotoFlowThemeExtras

@Composable
fun ConfirmDeleteDialog(
    targetCount: Int,
    isEmptyTrash: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val trashColor = PhotoFlowThemeExtras.colors.trash
    val title = if (isEmptyTrash) {
        "確定要清空垃圾桶嗎？"
    } else {
        "確定永久刪除 $targetCount 張照片？"
    }
    val body = "永久刪除後將無法復原，接下來系統將會跳出刪除授權確認視窗，需您允許後才會實際從手機移除檔案。"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = trashColor
            )
        },
        title = { Text(text = title) },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "確認永久刪除", color = trashColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}
