package iad1tya.kusical.music.ui.visualizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity

@Composable
fun WaveformVisualizer(
    waveformData: ByteArray,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF6C63FF),
    barCount: Int = 64,
    barWidthDp: Float = 3f,
    gapDp: Float = 2f
) {
    val displayData = remember { FloatArray(barCount) }
    val density = LocalDensity.current

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .height(200.dp)
            .background(Color.Black)
    ) {
        if (waveformData.isNotEmpty()) {
            val step = maxOf(1, waveformData.size / barCount)
            for (i in 0 until barCount) {
                val value = waveformData[i * step].toFloat() / 128f
                displayData[i] = value
            }
        }

        val totalWidth = size.width
        val barWidth = barWidthDp * density.density
        val gap = gapDp * density.density
        val totalBarWidth = barWidth + gap
        val visibleBars = (totalWidth / totalBarWidth).toInt().coerceAtMost(barCount)
        val startX = (totalWidth - visibleBars * totalBarWidth) / 2

        for (i in 0 until visibleBars) {
            val value = kotlin.math.abs(displayData.getOrElse(i) { 0f })
            val barHeight = (value * size.height * 0.4f).coerceAtLeast(2f)
            val x = startX + i * totalBarWidth
            val topY = (size.height - barHeight) / 2

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        color,
                        color.copy(alpha = 0.6f),
                        color.copy(alpha = 0.1f)
                    )
                ),
                topLeft = Offset(x, topY),
                size = Size(barWidth, barHeight),
                alpha = 0.8f + value * 0.2f
            )
        }
    }
}

@Composable
fun FrequencyVisualizer(
    fftData: FloatArray,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF00D4AA),
    barCount: Int = 32
) {
    val density = LocalDensity.current

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .height(150.dp)
            .background(Color.Black)
    ) {
        if (fftData.isNotEmpty()) {
            val step = maxOf(1, fftData.size / barCount)
            for (i in 0 until barCount) {
                val value = kotlin.math.abs(fftData.getOrElse(i * step) { 0f })
                val barHeight = (value * size.height * 0.5f).coerceAtLeast(1f)
                val barWidth = size.width / barCount
                val x = i * barWidth
                val topY = size.height - barHeight

                drawRect(
                    color = color,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth - 1, barHeight)
                )
            }
        }
    }
}