package com.graphium.musicplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.graphium.musicplayer.playback.AudioEffectManager
import com.graphium.musicplayer.playback.MusicPlayerController

@Composable
fun EqualizerScreen(
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val eqState by controller.equalizerState.collectAsState()
    val bands by controller.audioEffectManager.bands.collectAsState()
    val levelRange by controller.audioEffectManager.levelRangeMb.collectAsState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = statusTop + 10.dp,
            bottom = bottomPadding + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(42.dp),
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text("Equalizer", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = if (eqState.enabled) "Active • ${eqState.presetName}" else "Bypassed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = {
                        controller.selectEqualizerPreset(AudioEffectManager.BuiltInPresets.first())
                        controller.setBassBoost(0)
                        controller.setVirtualizer(0)
                        controller.setLoudnessGain(0)
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset")
                    }
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = { controller.setEqualizerEnabled(it) },
                    )
                }
            }
        }

        // Preset Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Presets", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioEffectManager.BuiltInPresets.forEach { preset ->
                        FilterChip(
                            selected = eqState.presetName == preset.name,
                            onClick = { controller.selectEqualizerPreset(preset) },
                            label = { Text(preset.name) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }
        }

        // Band Sliders Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Frequency Bands", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val (minMb, maxMb) = levelRange
                        bands.forEach { band ->
                            val currentMb = eqState.bandLevelsMb.getOrElse(band.index) { 0 }
                            val db = currentMb / 100f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = String.format("%+.0fdB", db),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (eqState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier.height(180.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Slider(
                                        value = currentMb.toFloat(),
                                        onValueChange = { controller.setEqualizerBandLevel(band.index, it.toInt()) },
                                        valueRange = minMb.toFloat()..maxMb.toFloat(),
                                        enabled = eqState.enabled,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                rotationZ = 270f
                                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                            }
                                            .layout { measurable, constraints ->
                                                val placeable = measurable.measure(
                                                    Constraints(
                                                        minWidth = constraints.minHeight,
                                                        maxWidth = constraints.maxHeight,
                                                        minHeight = constraints.minWidth,
                                                        maxHeight = constraints.maxHeight,
                                                    )
                                                )
                                                layout(placeable.height, placeable.width) {
                                                    placeable.place(
                                                        x = -(placeable.width - placeable.height) / 2,
                                                        y = (placeable.width - placeable.height) / 2,
                                                    )
                                                }
                                            }
                                            .width(170.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = band.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Audio Effects Card: Bass Boost, Virtualizer, Loudness Enhancer
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Audio Effects", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

                    EffectSliderRow(
                        label = "Bass Boost",
                        valueLabel = "${(eqState.bassBoostStrength / 10)}%",
                        value = eqState.bassBoostStrength.toFloat(),
                        range = 0f..1000f,
                        enabled = eqState.enabled,
                        onValueChange = { controller.setBassBoost(it.toInt()) },
                    )

                    EffectSliderRow(
                        label = "Virtualizer / Surround",
                        valueLabel = "${(eqState.virtualizerStrength / 10)}%",
                        value = eqState.virtualizerStrength.toFloat(),
                        range = 0f..1000f,
                        enabled = eqState.enabled,
                        onValueChange = { controller.setVirtualizer(it.toInt()) },
                    )

                    EffectSliderRow(
                        label = "Loudness Enhancer",
                        valueLabel = "+${String.format("%.1f", eqState.loudnessGainMb / 100f)} dB",
                        value = eqState.loudnessGainMb.toFloat(),
                        range = 0f..1000f,
                        enabled = eqState.enabled,
                        onValueChange = { controller.setLoudnessGain(it.toInt()) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
        )
    }
}
