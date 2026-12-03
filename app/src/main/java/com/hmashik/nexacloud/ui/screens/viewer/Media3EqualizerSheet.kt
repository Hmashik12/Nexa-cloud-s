package com.hmashik.nexacloud.ui.screens.viewer

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class EqBandUi(
    val index: Short,
    val centerFreqHz: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Media3EqualizerSheet(
    audioSessionId: Int,
    onDismiss: () -> Unit
) {
    val eqHolder = remember(audioSessionId) {
        if (audioSessionId == 0) null
        else runCatching { Equalizer(0, audioSessionId).apply { enabled = true } }.getOrNull()
    }
    val bassHolder = remember(audioSessionId) {
        if (audioSessionId == 0) null
        else runCatching { BassBoost(0, audioSessionId).apply { enabled = true } }.getOrNull()
    }
    val loudnessHolder = remember(audioSessionId) {
        if (audioSessionId == 0) null
        else runCatching { LoudnessEnhancer(audioSessionId).apply { enabled = false } }.getOrNull()
    }

    DisposableEffect(eqHolder, bassHolder, loudnessHolder) {
        onDispose {
            runCatching { eqHolder?.release() }
            runCatching { bassHolder?.release() }
            runCatching { loudnessHolder?.release() }
        }
    }

    val bandRange = remember(eqHolder) {
        runCatching { eqHolder?.bandLevelRange }.getOrNull() ?: shortArrayOf(-1500, 1500)
    }
    val minMb = bandRange.getOrElse(0) { -1500 }.toFloat()
    val maxMb = bandRange.getOrElse(1) { 1500 }.toFloat().coerceAtLeast(minMb + 100f)

    val bands = remember(eqHolder) {
        val count = runCatching { eqHolder?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)
        (0 until count).map { idx ->
            val shortIdx = idx.toShort()
            val freqHz = runCatching { (eqHolder?.getCenterFreq(shortIdx) ?: 0) / 1000 }.getOrDefault(0)
            EqBandUi(shortIdx, freqHz)
        }
    }

    val presetNames = remember(eqHolder) {
        val count = runCatching { eqHolder?.numberOfPresets?.toInt() ?: 0 }.getOrDefault(0)
        (0 until count).map { idx ->
            runCatching { eqHolder?.getPresetName(idx.toShort()).orEmpty() }.getOrDefault("Preset ${idx + 1}")
        }
    }

    var eqEnabled by remember(eqHolder) { mutableStateOf(eqHolder != null) }
    var selectedPreset by remember { mutableIntStateOf(-1) }
    val bandLevels = remember(bands, eqHolder) {
        mutableStateListOf<Float>().apply {
            bands.forEach { band ->
                val cur = runCatching { eqHolder?.getBandLevel(band.index)?.toFloat() ?: 0f }.getOrDefault(0f)
                add(cur)
            }
        }
    }
    var bassStrength by remember { mutableFloatStateOf(0f) }
    var loudnessGainMb by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Audio Equalizer & FX",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (eqHolder != null) "Hardware session #$audioSessionId active" else "Start playback to attach audio FX",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = eqEnabled,
                    enabled = eqHolder != null,
                    onCheckedChange = { checked ->
                        eqEnabled = checked
                        runCatching { eqHolder?.enabled = checked }
                        runCatching { bassHolder?.enabled = checked && bassStrength > 0f }
                        runCatching { loudnessHolder?.enabled = checked && loudnessGainMb > 0f }
                    },
                    modifier = Modifier.testTag("eq_master_toggle")
                )
            }

            if (presetNames.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetNames.forEachIndexed { idx, name ->
                        val active = selectedPreset == idx
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = eqEnabled) {
                                    selectedPreset = idx
                                    runCatching {
                                        eqHolder?.usePreset(idx.toShort())
                                        bands.forEachIndexed { bIdx, band ->
                                            val lv = eqHolder?.getBandLevel(band.index)?.toFloat() ?: 0f
                                            if (bIdx in bandLevels.indices) bandLevels[bIdx] = lv
                                        }
                                    }
                                }
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (bands.isNotEmpty()) {
                bands.forEachIndexed { idx, band ->
                    val freqLabel = if (band.centerFreqHz >= 1000) {
                        "${band.centerFreqHz / 1000} kHz"
                    } else {
                        "${band.centerFreqHz} Hz"
                    }
                    val levelMb = bandLevels.getOrElse(idx) { 0f }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(freqLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${(levelMb / 100f).roundToInt()} dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = levelMb.coerceIn(minMb, maxMb),
                            enabled = eqEnabled,
                            onValueChange = { v ->
                                selectedPreset = -1
                                if (idx in bandLevels.indices) bandLevels[idx] = v
                                runCatching { eqHolder?.setBandLevel(band.index, v.toInt().toShort()) }
                            },
                            valueRange = minMb..maxMb
                        )
                    }
                }
            }

            if (bassHolder != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Bass Boost", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${(bassStrength / 10f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = bassStrength,
                        enabled = eqEnabled,
                        onValueChange = { v ->
                            bassStrength = v
                            runCatching {
                                bassHolder.enabled = eqEnabled && v > 5f
                                if (bassHolder.strengthSupported) {
                                    bassHolder.setStrength(v.toInt().coerceIn(0, 1000).toShort())
                                }
                            }
                        },
                        valueRange = 0f..1000f
                    )
                }
            }

            if (loudnessHolder != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Loudness Enhancer", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "+${(loudnessGainMb / 100f).roundToInt()} dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = loudnessGainMb,
                        enabled = eqEnabled,
                        onValueChange = { v ->
                            loudnessGainMb = v
                            runCatching {
                                loudnessHolder.enabled = eqEnabled && v > 10f
                                loudnessHolder.setTargetGain(v.toInt().coerceIn(0, 1500))
                            }
                        },
                        valueRange = 0f..1500f
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
