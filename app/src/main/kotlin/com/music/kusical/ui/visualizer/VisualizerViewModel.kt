package iad1tya.kusical.music.ui.visualizer

import android.media.audiofx.Visualizer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class VisualizerViewModel : ViewModel() {

    private var visualizer: Visualizer? = null
    private var isCapturing = false

    private val _waveformData = MutableStateFlow(ByteArray(0))
    val waveformData: StateFlow<ByteArray> = _waveformData

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive

    private val _fftData = MutableStateFlow(FloatArray(0))
    val fftData: StateFlow<FloatArray> = _fftData

    fun start(audioSessionId: Int) {
        if (isCapturing) return
        isCapturing = true

        viewModelScope.launch {
            try {
                visualizer = Visualizer(audioSessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1]
                    setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                visualizer: Visualizer?,
                                waveform: ByteArray?,
                                samplingRate: Int
                            ) {
                                waveform?.let { _waveformData.value = it }
                            }

                            override fun onFftDataCapture(
                                visualizer: Visualizer?,
                                fft: ByteArray?,
                                samplingRate: Int
                            ) {
                                fft?.let {
                                    val floatData = FloatArray(it.size / 2)
                                    for (i in floatData.indices) {
                                        floatData[i] = it[i * 2].toFloat() / 128f
                                    }
                                    _fftData.value = floatData
                                }
                            }
                        },
                        Visualizer.getMaxCaptureRate() / 2,
                        true,
                        false
                    )
                    enabled = true
                }
                _isActive.value = true
            } catch (e: Exception) {
                _isActive.value = false
            }
        }
    }

    fun stop() {
        viewModelScope.launch {
            visualizer?.enabled = false
            visualizer?.release()
            visualizer = null
            isCapturing = false
            _isActive.value = false
            _waveformData.value = ByteArray(0)
            _fftData.value = FloatArray(0)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stop()
    }
}