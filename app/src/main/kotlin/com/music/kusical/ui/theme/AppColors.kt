package iad1tya.kusical.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val scrimOverlay: Color = Color.Black.copy(alpha = 0.32f),
    val scrimOverlayMedium: Color = Color.Black.copy(alpha = 0.50f),
    val scrimOverlayHeavy: Color = Color.Black.copy(alpha = 0.68f),
    val scrimOverlayFull: Color = Color.Black.copy(alpha = 0.88f),
    val thumbnailPlaceholder: Color = Color(0xFF1A1A1A),
    val playerButtonDefault: Color = Color.White,
    val playerButtonDisabled: Color = Color.White.copy(alpha = 0.38f),
    val losslessBadge: Color = Color(0xFF2196F3),
    val explicitBadge: Color = Color(0xFFBDBDBD),
    val warningSurface: Color = Color(0xFFFFF3CD),
    val warningContent: Color = Color(0xFF856404),
    val dangerAction: Color = Color(0xFFE57373),
    val statusGreen: Color = Color(0xFF4CAF50),
    val statusRed: Color = Color(0xFFF44336),
    val githubTint: Color = Color(0xFFEA3829),
    val glassTintLight: Color = Color(0xFFFAFAFA),
    val glassTintDark: Color = Color(0xFF121212),
)

val LocalAppColors = staticCompositionLocalOf { AppColors() }

val appColors: AppColors
    @Composable
    get() = LocalAppColors.current
