package com.photoflow.organizer.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.similarity.FileHashCalculator
import com.photoflow.organizer.domain.similarity.PerceptualHashCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class PhotoFingerprints(
    val fileHash: String?,
    val dHash: Long?,
    val pHash: Long?
)

@Singleton
class ThumbnailDecoder @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun computeFingerprints(uriString: String): PhotoFingerprints = withContext(ioDispatcher) {
        val uri = Uri.parse(uriString)
        val fileHash = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                FileHashCalculator.sha256(stream)
            }
        }.getOrNull()

        val sampledBitmap = decodeSmallBitmap(uri, targetSize = 64)
        var dHash: Long? = null
        var pHash: Long? = null

        if (sampledBitmap != null) {
            try {
                val bmp9x8 = Bitmap.createScaledBitmap(
                    sampledBitmap,
                    PerceptualHashCalculator.DHASH_WIDTH,
                    PerceptualHashCalculator.DHASH_HEIGHT,
                    true
                )
                try {
                    val pixels9x8 = IntArray(
                        PerceptualHashCalculator.DHASH_WIDTH * PerceptualHashCalculator.DHASH_HEIGHT
                    )
                    bmp9x8.getPixels(
                        pixels9x8,
                        0,
                        PerceptualHashCalculator.DHASH_WIDTH,
                        0,
                        0,
                        PerceptualHashCalculator.DHASH_WIDTH,
                        PerceptualHashCalculator.DHASH_HEIGHT
                    )
                    val lum9x8 = IntArray(pixels9x8.size) { i ->
                        PerceptualHashCalculator.argbToLuminance(pixels9x8[i])
                    }
                    dHash = PerceptualHashCalculator.computeDHash(lum9x8)
                } finally {
                    if (bmp9x8 !== sampledBitmap) bmp9x8.recycle()
                }

                val bmp32 = Bitmap.createScaledBitmap(
                    sampledBitmap,
                    PerceptualHashCalculator.PHASH_SIZE,
                    PerceptualHashCalculator.PHASH_SIZE,
                    true
                )
                try {
                    val pixels32 = IntArray(
                        PerceptualHashCalculator.PHASH_SIZE * PerceptualHashCalculator.PHASH_SIZE
                    )
                    bmp32.getPixels(
                        pixels32,
                        0,
                        PerceptualHashCalculator.PHASH_SIZE,
                        0,
                        0,
                        PerceptualHashCalculator.PHASH_SIZE,
                        PerceptualHashCalculator.PHASH_SIZE
                    )
                    val lum32 = IntArray(pixels32.size) { i ->
                        PerceptualHashCalculator.argbToLuminance(pixels32[i])
                    }
                    pHash = PerceptualHashCalculator.computePHash(lum32)
                } finally {
                    if (bmp32 !== sampledBitmap) bmp32.recycle()
                }
            } finally {
                sampledBitmap.recycle()
            }
        }

        PhotoFingerprints(
            fileHash = fileHash,
            dHash = dHash,
            pHash = pHash
        )
    }

    private fun decodeSmallBitmap(uri: Uri, targetSize: Int): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                    val sample = (maxDim / targetSize).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (maxDim / (sampleSize * 2) >= targetSize) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        }.getOrNull()
    }
}
