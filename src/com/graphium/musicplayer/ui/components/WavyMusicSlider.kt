package com.graphium.musicplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Expressive animated wavy seekbar inspired by PixelPlayerOSS.
 * Waves gently while audio is playing, flattens smoothly when paused or scrubbed,
 * and morphs its circular thumb into a rounded vertical pill during interaction.
 */
@Composable
fun WavyMusicSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    trackHeight: Dp = 4.5.dp,
    waveAmplitude: Dp = 3.5.dp,
    waveLength: Dp = 42.dp,
    thumbRadius: Dp = 7.5.dp,
    interactingThumbHeight: Dp = 24.dp,
) {
    val haptic = LocalHapticFeedback.current
    var isInteracting by remember { mutableStateOf(false) }
    val lastHapticStep = remember { mutableIntStateOf(-1) }

    val clamped = value.coerceIn(0f, 1f)
    val shouldWave = isPlaying && !isInteracting

    val animatedAmplitude by animateDpAsState(
        targetValue = if (shouldWave) waveAmplitude else 0.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "WaveAmplitude",
    )
    val interactionFraction by animateFloatAsState(
        targetValue = if (isInteracting) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "ThumbMorph",
    )

    val phase = remember { Animatable(0f) }
    LaunchedEffect(shouldWave) {
        if (shouldWave) {
            val twoPi = (2.0 * PI).toFloat()
            while (true) {
                val start = phase.value % twoPi
                phase.snapTo(start)
                phase.animateTo(
                    targetValue = start + twoPi,
                    animationSpec = tween(durationMillis = 1600, easing = LinearEasing),
                )
            }
        }
    }

    val density = LocalDensity.current
    val trackHeightPx = with(density) { trackHeight.toPx() }
    val amplitudePx = with(density) { animatedAmplitude.toPx() }
    val waveLengthPx = with(density) { waveLength.toPx() }
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }
    val interactingHeightPx = with(density) { interactingThumbHeight.toPx() }
    val thumbGapPx = with(density) { 5.dp.toPx() }
    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val usable = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                    val fraction = ((offset.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange(fraction)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isInteracting = true
                        val usable = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                        val fraction = ((offset.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val usable = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                        val fraction = ((change.position.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
                        val step = (fraction * 40f).roundToInt()
                        if (step != lastHapticStep.intValue) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastHapticStep.intValue = step
                        }
                        onValueChange(fraction)
                    },
                    onDragEnd = {
                        isInteracting = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        isInteracting = false
                        onValueChangeFinished()
                    },
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(36.dp)) {
            val centerY = size.height / 2f
            val startX = thumbRadiusPx
            val endX = (size.width - thumbRadiusPx).coerceAtLeast(startX + 1f)
            val usableWidth = (endX - startX).coerceAtLeast(1f)
            val thumbX = startX + usableWidth * clamped

            // Inactive track right of thumb
            val inactiveStart = (thumbX + thumbRadiusPx + thumbGapPx).coerceAtMost(endX)
            if (inactiveStart < endX) {
                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(inactiveStart, centerY),
                    end = Offset(endX, centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round,
                )
                // Small end dot (PixelPlayerOSS touch)
                drawCircle(
                    color = activeTrackColor.copy(alpha = 0.55f),
                    radius = trackHeightPx * 0.5f,
                    center = Offset(endX, centerY),
                )
            }

            // Active wavy track left of thumb
            val activeEnd = (thumbX - thumbRadiusPx - thumbGapPx * interactionFraction).coerceAtLeast(startX)
            if (activeEnd > startX) {
                if (amplitudePx <= 0.35f) {
                    drawLine(
                        color = activeTrackColor,
                        start = Offset(startX, centerY),
                        end = Offset(activeEnd, centerY),
                        strokeWidth = trackHeightPx,
                        cap = StrokeCap.Round,
                    )
                } else {
                    wavePath.reset()
                    val freq = ((2.0 * PI) / waveLengthPx).toFloat()
                    val stepPx = 4f
                    var x = startX
                    var first = true
                    while (x <= activeEnd) {
                        val edgeFade = ((activeEnd - x) / (thumbRadiusPx * 2.5f)).coerceIn(0f, 1f)
                        val y = centerY + sin(x * freq - phase.value) * amplitudePx * edgeFade
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        x += stepPx
                    }
                    wavePath.lineTo(activeEnd, centerY)
                    drawPath(
                        path = wavePath,
                        color = activeTrackColor,
                        style = Stroke(width = trackHeightPx, cap = StrokeCap.Round),
                    )
                }
            }

            // Morphing thumb (circle -> vertical pill while scrubbing)
            val thumbWidth = lerp(thumbRadiusPx * 2f, trackHeightPx * 1.45f, interactionFraction)
            val thumbHeight = lerp(thumbRadiusPx * 2f, interactingHeightPx, interactionFraction)
            val corner = thumbWidth / 2f
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbX - thumbWidth / 2f, centerY - thumbHeight / 2f),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = CornerRadius(corner, corner),
            )
        }
    }
}
