package iad1tya.kusical.music.ui.effects

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import iad1tya.kusical.music.R

@Composable
fun AudioEffectsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.audio_effects),
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        BassBoostEffect()

        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        VirtualizerEffect()
    }
}

@Composable
fun BassBoostEffect() {
    val boostStrength = remember { mutableFloatStateOf(0f) }
    val isEnabled = remember { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.bass_boost),
        style = MaterialTheme.typography.titleMedium
    )

    Spacer(modifier = Modifier.height(4.dp))

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Switch(
            checked = isEnabled.value,
            onCheckedChange = {
                isEnabled.value = it
                AudioEffectsManager.updateBassBoost(boostStrength.value.toInt().toShort(), it)
            }
        )
    }

    if (isEnabled.value) {
        Spacer(modifier = Modifier.height(8.dp))
        Slider(
            value = boostStrength.value,
            onValueChange = {
                boostStrength.value = it
                AudioEffectsManager.updateBassBoost(it.toInt().toShort(), isEnabled.value)
            },
            valueRange = 0f..1000f,
            steps = 10,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun VirtualizerEffect() {
    val virStrength = remember { mutableFloatStateOf(0f) }
    val isEnabled = remember { mutableStateOf(false) }

    Text(
        text = "Virtualizer",
        style = MaterialTheme.typography.titleMedium
    )

    Spacer(modifier = Modifier.height(4.dp))

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Switch(
            checked = isEnabled.value,
            onCheckedChange = {
                isEnabled.value = it
                AudioEffectsManager.updateVirtualizer(virStrength.value.toInt().toShort(), it)
            }
        )
    }

    if (isEnabled.value) {
        Spacer(modifier = Modifier.height(8.dp))
        Slider(
            value = virStrength.value,
            onValueChange = {
                virStrength.value = it
                AudioEffectsManager.updateVirtualizer(it.toInt().toShort(), isEnabled.value)
            },
            valueRange = 0f..1000f,
            steps = 10,
            modifier = Modifier.fillMaxWidth()
        )
    }
}