package com.photoflow.organizer.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.PhotoStatus
import com.photoflow.organizer.utils.DateFormatters
import com.photoflow.organizer.utils.ExifReader
import com.photoflow.organizer.utils.FileSizeFormatter
import com.photoflow.organizer.utils.PhotoExifSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoDetailBottomSheet(
    photo: Photo,
    virtualAlbumNames: List<String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exifSummary by remember(photo.uri) { mutableStateOf(PhotoExifSummary()) }

    LaunchedEffect(photo.uri) {
        exifSummary = ExifReader.readSummary(context, photo.uri)
    }

    val statusText = when (photo.resolveStatus(virtualAlbumNames.isNotEmpty())) {
        PhotoStatus.TRASHED -> "暫存垃圾桶"
        PhotoStatus.FAVORITE -> "已收藏"
        PhotoStatus.ALBUM -> "已加入虛擬相簿"
        PhotoStatus.NORMAL -> if (photo.isOrganized) "已整理" else "待整理"
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "照片詳細資訊",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider()

            DetailRow("檔案名稱", photo.fileName)
            DetailRow("拍攝時間", DateFormatters.formatDateTime(photo.dateTaken))
            DetailRow("修改時間", DateFormatters.formatDateTime(photo.dateModified))
            DetailRow(
                "解析度",
                if (photo.width > 0 && photo.height > 0) "${photo.width} x ${photo.height}" else "未知"
            )
            DetailRow("檔案大小", FileSizeFormatter.format(photo.fileSize))
            DetailRow("格式", photo.mimeType)
            DetailRow("手機相簿", photo.bucketName)
            DetailRow(
                "虛擬相簿",
                if (virtualAlbumNames.isEmpty()) "尚未加入" else virtualAlbumNames.joinToString("、")
            )
            DetailRow("整理狀態", statusText)

            val cameraDetails = listOfNotNull(
                exifSummary.cameraModel,
                exifSummary.focalLength,
                exifSummary.fNumber,
                exifSummary.exposureTime,
                exifSummary.iso
            )
            if (cameraDetails.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                DetailRow("拍攝參數", cameraDetails.joinToString(" · "))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.65f)
        )
    }
}
