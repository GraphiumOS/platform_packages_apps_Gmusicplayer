package com.graphium.musicplayer.ui.components

import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.graphium.musicplayer.data.CollagePattern
import com.graphium.musicplayer.data.Song
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class RoundedStarShape(
    private val sides: Int,
    private val curve: Double = 0.09,
    private val rotation: Float = 0f,
    iterations: Int = 360,
) : Shape {
    private val steps = (2.0 * PI) / min(iterations, 360)
    private val rotationRad = (PI / 180.0) * rotation

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            val scale = (1.0 - curve) * 0.5 + 0.5
            val r = min(size.height, size.width) * 0.42 * scale
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            fun pt(t: Double): Pair<Float, Float> {
                val mod = 1.0 + curve * cos(sides * t)
                val x = (r * cos(t - rotationRad) * mod + cx).toFloat()
                val y = (r * sin(t - rotationRad) * mod + cy).toFloat()
                return x to y
            }

            val (sx, sy) = pt(0.0)
            moveTo(sx, sy)
            var t = steps
            while (t < 2.0 * PI) {
                val (px, py) = pt(t)
                lineTo(px, py)
                t += steps
            }
            close()
        }
        return Outline.Generic(path)
    }
}

private class MaterialPolygonShape(polygon: RoundedPolygon) : Shape {
    private val basePath: android.graphics.Path = polygon.toPath()
    private val bounds = RectF().also { basePath.computeBounds(it, true) }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = android.graphics.Path(basePath)
        val w = bounds.width()
        val h = bounds.height()
        if (w > 0f && h > 0f) {
            val matrix = Matrix()
            matrix.postTranslate(-bounds.left, -bounds.top)
            val scale = minOf(size.width / w, size.height / h)
            matrix.postScale(scale, scale)
            matrix.postTranslate((size.width - w * scale) / 2f, (size.height - h * scale) / 2f)
            path.transform(matrix)
        }
        return Outline.Generic(path.asComposePath())
    }
}

private fun RoundedPolygon.asShape(): Shape = MaterialPolygonShape(this)

@Stable
data class CollageTileConfig(
    val width: Dp,
    val height: Dp,
    val align: Alignment,
    val rotation: Float,
    val shape: Shape,
    val offsetX: Dp,
    val offsetY: Dp,
)

private fun buildConfigs(pattern: CollagePattern, min: Dp, maxH: Dp): List<CollageTileConfig> {
    return when (pattern) {
        CollagePattern.COSMIC_SWIRL -> listOf(
            CollageTileConfig(min * 0.48f, min * 0.80f, Alignment.Center, 45f, RoundedCornerShape(percent = 50), 0.dp, 0.dp),
            CollageTileConfig(min * 0.25f, min * 0.25f, Alignment.TopStart, 0f, CircleShape, 16.dp, maxH * 0.05f),
            CollageTileConfig(min * 0.25f, min * 0.25f, Alignment.BottomEnd, 0f, CircleShape, (-16).dp, -(maxH * 0.04f)),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopStart, -18f, RoundedCornerShape(22.dp), 26.dp, maxH * 0.06f),
            CollageTileConfig(min * 0.62f, min * 0.62f, Alignment.BottomEnd, 0f, RoundedStarShape(sides = 6, curve = 0.09, rotation = 45f), 8.dp, 6.dp),
        )
        CollagePattern.HONEYCOMB_GROOVE -> listOf(
            CollageTileConfig(min * 0.66f, min * 0.66f, Alignment.Center, 0f, RoundedStarShape(sides = 6, curve = 0.05, rotation = 0f), 0.dp, 0.dp),
            CollageTileConfig(min * 0.24f, min * 0.24f, Alignment.TopEnd, 14f, RoundedCornerShape(18.dp), (-12).dp, maxH * 0.04f),
            CollageTileConfig(min * 0.22f, min * 0.22f, Alignment.BottomStart, 0f, CircleShape, 14.dp, -(maxH * 0.04f)),
            CollageTileConfig(min * 0.48f, min * 0.48f, Alignment.BottomStart, -10f, RoundedStarShape(sides = 6, curve = 0.05, rotation = 30f), 8.dp, 0.dp),
            CollageTileConfig(min * 0.40f, min * 0.50f, Alignment.TopEnd, 26f, RoundedCornerShape(percent = 50), (-16).dp, 8.dp),
        )
        CollagePattern.VINYL_STACK -> listOf(
            CollageTileConfig(min * 0.54f, min * 0.54f, Alignment.CenterStart, 0f, CircleShape, 8.dp, 0.dp),
            CollageTileConfig(min * 0.38f, min * 0.38f, Alignment.CenterEnd, 0f, CircleShape, (-12).dp, -(maxH * 0.06f)),
            CollageTileConfig(min * 0.20f, min * 0.20f, Alignment.BottomEnd, 0f, CircleShape, (-20).dp, -(maxH * 0.02f)),
            CollageTileConfig(min * 0.48f, min * 0.48f, Alignment.CenterEnd, 0f, CircleShape, (-14).dp, 0.dp),
            CollageTileConfig(min * 0.38f, min * 0.38f, Alignment.BottomStart, 0f, RoundedStarShape(sides = 8, curve = 0.06, rotation = 22f), 16.dp, 0.dp),
        )
        CollagePattern.SOFT_ORBIT -> listOf(
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopStart, 0f, MaterialShapes.Puffy.asShape(), 12.dp, 4.dp),
            CollageTileConfig(min * 0.46f, min * 0.30f, Alignment.TopEnd, 0f, MaterialShapes.Bun.asShape(), (-10).dp, 12.dp),
            CollageTileConfig(min * 0.44f, min * 0.44f, Alignment.BottomCenter, 0f, MaterialShapes.Ghostish.asShape(), 0.dp, (-6).dp),
            CollageTileConfig(min * 0.48f, min * 0.24f, Alignment.TopStart, 0f, MaterialShapes.Pill.asShape(), 10.dp, 8.dp),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.BottomEnd, 0f, MaterialShapes.PuffyDiamond.asShape(), (-14).dp, 0.dp),
        )
        CollagePattern.SUNNY_BLOOM -> listOf(
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopStart, 0f, MaterialShapes.Sunny.asShape(), 10.dp, 4.dp),
            CollageTileConfig(min * 0.34f, min * 0.34f, Alignment.TopEnd, 0f, MaterialShapes.Flower.asShape(), (-12).dp, 8.dp),
            CollageTileConfig(min * 0.48f, min * 0.48f, Alignment.BottomCenter, 0f, MaterialShapes.SoftBurst.asShape(), 0.dp, 0.dp),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopStart, 0f, MaterialShapes.Clover4Leaf.asShape(), 12.dp, 4.dp),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.BottomEnd, 0f, MaterialShapes.Boom.asShape(), (-12).dp, 0.dp),
        )
        CollagePattern.PIXEL_COOKIE -> listOf(
            CollageTileConfig(min * 0.38f, min * 0.38f, Alignment.TopStart, 0f, MaterialShapes.PixelCircle.asShape(), 10.dp, 4.dp),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopEnd, 0f, MaterialShapes.Cookie4Sided.asShape(), (-10).dp, 10.dp),
            CollageTileConfig(min * 0.44f, min * 0.44f, Alignment.BottomCenter, 0f, MaterialShapes.Cookie9Sided.asShape(), 0.dp, 0.dp),
            CollageTileConfig(min * 0.36f, min * 0.36f, Alignment.TopStart, 0f, MaterialShapes.Slanted.asShape(), 12.dp, 6.dp),
            CollageTileConfig(min * 0.38f, min * 0.38f, Alignment.BottomEnd, 0f, MaterialShapes.Cookie6Sided.asShape(), (-12).dp, 0.dp),
        )
    }
}

@Composable
fun AlbumArtCollage(
    songs: List<Song>,
    pattern: CollagePattern,
    onSongClick: (Song) -> Unit,
    onSongLongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 360.dp,
) {
    val displayed = remember(songs) {
        if (songs.isEmpty()) emptyList()
        else (0 until 5).map { idx -> songs[idx % songs.size] }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val boxMaxH = maxHeight
        val configs = remember(pattern, boxMaxH) {
            buildConfigs(pattern, minOf(300.dp, height), boxMaxH)
        }

        if (displayed.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(84.dp),
                )
            }
        } else {
            val topConfigs = configs.take(3)
            val bottomConfigs = configs.drop(3)
            Column(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(boxMaxH * 0.62f),
                ) {
                    topConfigs.forEachIndexed { idx, cfg ->
                        val song = displayed.getOrNull(idx) ?: return@forEachIndexed
                        ArtworkImage(
                            artUri = song.albumArtUri,
                            contentUri = song.contentUri,
                            contentDescription = song.title,
                            shape = cfg.shape,
                            maxDim = 400,
                            modifier = Modifier
                                .size(cfg.width, cfg.height)
                                .align(cfg.align)
                                .offset(cfg.offsetX, cfg.offsetY)
                                .graphicsLayer { rotationZ = cfg.rotation }
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSongClick(song) },
                                    onLongClick = { onSongLongClick(song) },
                                ),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(boxMaxH * 0.38f),
                ) {
                    bottomConfigs.forEachIndexed { j, cfg ->
                        val song = displayed.getOrNull(j + 3) ?: return@forEachIndexed
                        ArtworkImage(
                            artUri = song.albumArtUri,
                            contentUri = song.contentUri,
                            contentDescription = song.title,
                            shape = cfg.shape,
                            maxDim = 400,
                            modifier = Modifier
                                .size(cfg.width, cfg.height)
                                .align(cfg.align)
                                .offset(cfg.offsetX, cfg.offsetY)
                                .graphicsLayer { rotationZ = cfg.rotation }
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSongClick(song) },
                                    onLongClick = { onSongLongClick(song) },
                                ),
                        )
                    }
                }
            }
        }
    }
}
