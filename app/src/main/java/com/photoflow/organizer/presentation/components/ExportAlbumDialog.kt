package com.photoflow.organizer.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.photoflow.organizer.domain.repository.AlbumExportMode

@Composable
fun ExportAlbumDialog(
    albumName: String,
    photoCount: Int,
    onSelectMode: (AlbumExportMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("寫入手機實體資料夾") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "將虛擬相簿「$albumName」（共 $photoCount 張照片）整理到手機儲存空間：",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "目標位置：Pictures/PhotoFlow/$albumName",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "• 複製：另存一份到新資料夾，原本位置的照片會保留。\n• 搬移：複製完成後，跳出系統授權確認以移除原本位置的照片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { onSelectMode(AlbumExportMode.COPY) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("複製到手機資料夾")
                }
                Button(
                    onClick = { onSelectMode(AlbumExportMode.MOVE) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("搬移到手機資料夾")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
