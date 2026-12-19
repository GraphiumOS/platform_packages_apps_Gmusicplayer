@file:android.annotation.SuppressLint("RestrictedApi")

package com.graphium.musicplayer.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.QuantizerCelebi
import com.google.android.material.color.utilities.SchemeExpressive
import com.google.android.material.color.utilities.SchemeFruitSalad
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.google.android.material.color.utilities.SchemeVibrant
import com.google.android.material.color.utilities.Score
import com.graphium.musicplayer.data.PaletteStyle
import com.graphium.musicplayer.ui.components.ArtworkCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class ColorSchemePair(
    val light: ColorScheme,
    val dark: ColorScheme,
)

object AlbumColorExtractor {

    private val schemeCache = LruCache<String, ColorSchemePair>(48)

    suspend fun extractForUri(
        context: Context,
        artUri: String?,
        contentUri: String?,
        style: PaletteStyle,
    ): ColorSchemePair? = withContext(Dispatchers.Default) {
        if (artUri.isNullOrBlank() && contentUri.isNullOrBlank()) return@withContext null
        val key = "${artUri.orEmpty()}|${style.name}"
        schemeCache.get(key)?.let { return@withContext it }

        val bitmap = ArtworkCache.loadBitmap(context, artUri, contentUri, maxDim = 128)
            ?: return@withContext null

        val seedArgb = extractBestSeedArgb(bitmap)
        val pair = generatePairFromSeed(seedArgb, style)
        schemeCache.put(key, pair)
        pair
    }

    private fun extractBestSeedArgb(bitmap: Bitmap): Int {
        // Primary: Material QuantizerCelebi + Score (same engine as PixelPlayerOSS)
        val quantizedSeed = runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val quantized = QuantizerCelebi.quantize(pixels, 64)
            val scored = Score.score(quantized)
            scored.firstOrNull()
        }.getOrNull()
        if (quantizedSeed != null) return quantizedSeed

        // Fallback: AndroidX Palette
        val palette = Palette.from(bitmap).generate()
        return palette.vibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
            ?: GraphiumDarkColorScheme.primary.toArgb()
    }

    fun generatePairFromSeed(seedArgb: Int, style: PaletteStyle): ColorSchemePair {
        return runCatching {
            val hct = Hct.fromInt(seedArgb)
            val light = createDynamicScheme(hct, style, isDark = false).toComposeColorScheme(isDark = false)
            val dark = createDynamicScheme(hct, style, isDark = true).toComposeColorScheme(isDark = true)
            ColorSchemePair(light = light, dark = dark)
        }.getOrElse {
            ColorSchemePair(GraphiumLightColorScheme, GraphiumDarkColorScheme)
        }
    }

    private fun createDynamicScheme(hct: Hct, style: PaletteStyle, isDark: Boolean): DynamicScheme {
        return when (style) {
            PaletteStyle.TONAL_SPOT -> SchemeTonalSpot(hct, isDark, 0.0)
            PaletteStyle.VIBRANT -> SchemeVibrant(hct, isDark, 0.0)
            PaletteStyle.EXPRESSIVE -> SchemeExpressive(hct, isDark, 0.0)
            PaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(hct, isDark, 0.0)
            PaletteStyle.MONOCHROME -> SchemeMonochrome(hct, isDark, 0.0)
        }
    }

    private fun DynamicScheme.toComposeColorScheme(isDark: Boolean): ColorScheme {
        return if (isDark) {
            darkColorScheme(
                primary = Color(primary),
                onPrimary = Color(onPrimary),
                primaryContainer = Color(primaryContainer),
                onPrimaryContainer = Color(onPrimaryContainer),
                secondary = Color(secondary),
                onSecondary = Color(onSecondary),
                secondaryContainer = Color(secondaryContainer),
                onSecondaryContainer = Color(onSecondaryContainer),
                tertiary = Color(tertiary),
                onTertiary = Color(onTertiary),
                tertiaryContainer = Color(tertiaryContainer),
                onTertiaryContainer = Color(onTertiaryContainer),
                background = Color(background),
                onBackground = Color(onBackground),
                surface = Color(surface),
                onSurface = Color(onSurface),
                surfaceVariant = Color(surfaceVariant),
                onSurfaceVariant = Color(onSurfaceVariant),
                surfaceContainerLowest = Color(surfaceContainerLowest),
                surfaceContainerLow = Color(surfaceContainerLow),
                surfaceContainer = Color(surfaceContainer),
                surfaceContainerHigh = Color(surfaceContainerHigh),
                surfaceContainerHighest = Color(surfaceContainerHighest),
                outline = Color(outline),
                outlineVariant = Color(outlineVariant),
                error = Color(error),
                onError = Color(onError),
            )
        } else {
            lightColorScheme(
                primary = Color(primary),
                onPrimary = Color(onPrimary),
                primaryContainer = Color(primaryContainer),
                onPrimaryContainer = Color(onPrimaryContainer),
                secondary = Color(secondary),
                onSecondary = Color(onSecondary),
                secondaryContainer = Color(secondaryContainer),
                onSecondaryContainer = Color(onSecondaryContainer),
                tertiary = Color(tertiary),
                onTertiary = Color(onTertiary),
                tertiaryContainer = Color(tertiaryContainer),
                onTertiaryContainer = Color(onTertiaryContainer),
                background = Color(background),
                onBackground = Color(onBackground),
                surface = Color(surface),
                onSurface = Color(onSurface),
                surfaceVariant = Color(surfaceVariant),
                onSurfaceVariant = Color(onSurfaceVariant),
                surfaceContainerLowest = Color(surfaceContainerLowest),
                surfaceContainerLow = Color(surfaceContainerLow),
                surfaceContainer = Color(surfaceContainer),
                surfaceContainerHigh = Color(surfaceContainerHigh),
                surfaceContainerHighest = Color(surfaceContainerHighest),
                outline = Color(outline),
                outlineVariant = Color(outlineVariant),
                error = Color(error),
                onError = Color(onError),
            )
        }
    }
}
