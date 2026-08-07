package iad1tya.kusical.music.ui.effects

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import android.util.Log

data class AudioEffectConfig(
    val bassBoostStrength: Short = 0,
    val virtualizerStrength: Short = 0,
    val isBassBoostEnabled: Boolean = false,
    val isVirtualizerEnabled: Boolean = false
)

object AudioEffectsManager {
    private const val TAG = "AudioEffectsManager"
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentConfig = AudioEffectConfig()

    fun applyEffects(audioSessionId: Int, context: Context) {
        release()
        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = currentConfig.isBassBoostEnabled
                setStrength(currentConfig.bassBoostStrength)
            }
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = currentConfig.isVirtualizerEnabled
                setStrength(currentConfig.virtualizerStrength)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply audio effects", e)
        }
    }

    fun updateBassBoost(strength: Short, enabled: Boolean) {
        currentConfig = currentConfig.copy(
            bassBoostStrength = strength,
            isBassBoostEnabled = enabled
        )
        bassBoost?.let {
            try {
                it.setStrength(strength)
                it.enabled = enabled
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update bass boost", e)
            }
        }
    }

    fun updateVirtualizer(strength: Short, enabled: Boolean) {
        currentConfig = currentConfig.copy(
            virtualizerStrength = strength,
            isVirtualizerEnabled = enabled
        )
        virtualizer?.let {
            try {
                it.setStrength(strength)
                it.enabled = enabled
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update virtualizer", e)
            }
        }
    }

    fun release() {
        bassBoost?.release()
        bassBoost = null
        virtualizer?.release()
        virtualizer = null
        currentConfig = AudioEffectConfig()
    }

    fun getCurrentConfig(): AudioEffectConfig = currentConfig
}