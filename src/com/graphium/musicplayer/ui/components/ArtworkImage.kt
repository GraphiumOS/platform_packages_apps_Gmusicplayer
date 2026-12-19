package com.graphium.musicplayer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtworkCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceIn(8_192, 48_000)

    private val memoryCache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val missingUris = LinkedHashSet<String>()

    fun getCached(key: String): Bitmap? = memoryCache.get(key)

    suspend fun loadBitmap(
        context: Context,
        artUri: String?,
        contentUri: String? = null,
        maxDim: Int = 512,
    ): Bitmap? {
        val primary = artUri?.takeIf { it.isNotBlank() }
        val secondary = contentUri?.takeIf { it.isNotBlank() }
        if (primary == null && secondary == null) return null

        val cacheKey = "${primary ?: secondary}@$maxDim"
        memoryCache.get(cacheKey)?.let { return it }
        synchronized(missingUris) {
            if (cacheKey in missingUris) return null
        }

        val decoded = withContext(Dispatchers.IO) {
            // 1. Try MediaStore album art content URI
            val fromArtUri = primary?.let { decodeStreamScaled(context, Uri.parse(it), maxDim) }
            if (fromArtUri != null) return@withContext fromArtUri

            // 2. Fallback: embedded picture inside the audio file
            val fromEmbedded = secondary?.let { decodeEmbeddedScaled(context, Uri.parse(it), maxDim) }
            fromEmbedded
        }

        if (decoded != null) {
            memoryCache.put(cacheKey, decoded)
        } else {
            synchronized(missingUris) {
                if (missingUris.size > 500) missingUris.clear()
                missingUris.add(cacheKey)
            }
        }
        return decoded
    }

    private fun decodeStreamScaled(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun decodeEmbeddedScaled(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull().also {
            runCatching { retriever.release() }
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = maxOf(width, height)
        while (largest / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }
}

@Composable
fun ArtworkImage(
    artUri: String?,
    contentUri: String? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    maxDim: Int = 360,
    placeholderIconSize: Dp = 28.dp,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val context = LocalContext.current
    val cacheKey = "${artUri?.takeIf { it.isNotBlank() } ?: contentUri.orEmpty()}@$maxDim"
    val bitmapState = produceState(initialValue = ArtworkCache.getCached(cacheKey), artUri, contentUri, maxDim) {
        if (value == null) {
            value = ArtworkCache.loadBitmap(context, artUri, contentUri, maxDim)
        }
    }

    val bmp = bitmapState.value
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        placeholderColor,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(placeholderIconSize),
            )
        }
    }
}
