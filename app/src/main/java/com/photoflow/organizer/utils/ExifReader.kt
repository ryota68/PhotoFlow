package com.photoflow.organizer.utils

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PhotoExifSummary(
    val cameraModel: String? = null,
    val fNumber: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null
)

object ExifReader {
    suspend fun readSummary(context: Context, uriString: String): PhotoExifSummary =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                    val camera = listOf(make, model)
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .joinToString(" ")
                        .takeIf { it.isNotEmpty() }

                    val aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                    val exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { "${it}s" }
                    val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" }
                    val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { "${it}mm" }

                    PhotoExifSummary(
                        cameraModel = camera,
                        fNumber = aperture,
                        exposureTime = exposure,
                        iso = iso,
                        focalLength = focal
                    )
                } ?: PhotoExifSummary()
            }.getOrDefault(PhotoExifSummary())
        }
}
