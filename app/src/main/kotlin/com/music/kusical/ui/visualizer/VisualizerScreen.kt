package iad1tya.kusical.music.ui.visualizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import iad1tya.kusical.music.LocalPlayerConnection
import iad1tya.kusical.music.R
import kotlin.math.abs

@Composable
fun VisualizerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualizerViewModel = remember { VisualizerViewModel() }
    val playerConnection = LocalPlayerConnection.current
    val player = playerConnection?.player
    val audioSessionId = player?.audioSessionId ?: 0

    DisposableEffect(Unit) {
        visualizerViewModel.start(audioSessionId)
        onDispose {
            visualizerViewModel.stop()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.visualizer)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding)
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            WaveformVisualizer(
                waveformData = visualizerViewModel.waveformData.value,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(horizontal = 16.dp),
                color = Color(0xFF6C63FF)
            )

            Spacer(modifier = Modifier.height(24.dp))

            FrequencyVisualizer(
                fftData = visualizerViewModel.fftData.value,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .padding(horizontal = 16.dp),
                color = Color(0xFF00D4AA)
            )

            Spacer(modifier = Modifier.height(32.dp))

            PlayerVisualizerIndicator(
                waveformData = visualizerViewModel.waveformData.value,
                color = Color(0xFF6C63FF)
            )
        }
    }
}

@Composable
fun PlayerVisualizerIndicator(
    waveformData: ByteArray,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF6C63FF)
) {
    val barCount = 32
    val displayData = remember(waveformData) {
        if (waveformData.isNotEmpty()) {
            val step = maxOf(1, waveformData.size / barCount)
            FloatArray(barCount) { i ->
                abs(waveformData[i * step].toFloat() / 128f)
            }
        } else FloatArray(barCount)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(horizontal = 16.dp)
            .clipToBounds(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val barHeight = (displayData.getOrElse(i) { 0f } * 28f).coerceAtLeast(1f)
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .background(color.copy(alpha = 0.6f))
            )
        }
    }
}