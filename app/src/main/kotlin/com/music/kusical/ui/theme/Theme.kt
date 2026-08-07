package iad1tya.kusical.music.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.materialkolor.score.Score

val DefaultThemeColor = Color(0xFFED5564)

fun gothicLuxuryScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFFE8E2D3),
            onPrimary = Color(0xFF232119),
            primaryContainer = Color(0xFF35322A),
            onPrimaryContainer = Color(0xFFF0EBDE),
            secondary = Color(0xFFC6C0B0),
            onSecondary = Color(0xFF2B2820),
            secondaryContainer = Color(0xFF3A372E),
            onSecondaryContainer = Color(0xFFE8E2D3),
            tertiary = Color(0xFFA8A28F),
            onTertiary = Color(0xFF201E16),
            tertiaryContainer = Color(0xFF3C3930),
            onTertiaryContainer = Color(0xFFE4DED0),
            error = Color(0xFFEFB3AB),
            onError = Color(0xFF3D130F),
            errorContainer = Color(0xFF5A2420),
            onErrorContainer = Color(0xFFF3DCD8),
            background = Color(0xFF13120D),
            onBackground = Color(0xFFE3DED1),
            surface = Color(0xFF16150F),
            onSurface = Color(0xFFE3DED1),
            surfaceVariant = Color(0xFF2B2922),
            onSurfaceVariant = Color(0xFFB5B0A0),
            surfaceTint = Color(0xFFE8E2D3),
            inverseSurface = Color(0xFFE3DED1),
            inverseOnSurface = Color(0xFF26241C),
            inversePrimary = Color(0xFF3B3830),
            outline = Color(0xFF8A8577),
            outlineVariant = Color(0xFF414039),
            scrim = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF0E0D09),
            surfaceContainerLow = Color(0xFF1D1C16),
            surfaceContainer = Color(0xFF212018),
            surfaceContainerHigh = Color(0xFF2C2A21),
            surfaceContainerHighest = Color(0xFF37352B),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF16160F),
            onPrimary = Color(0xFFF7F3EA),
            primaryContainer = Color(0xFFE9E3D6),
            onPrimaryContainer = Color(0xFF1A1A13),
            secondary = Color(0xFF45423A),
            onSecondary = Color(0xFFF7F3EA),
            secondaryContainer = Color(0xFFDCD6C8),
            onSecondaryContainer = Color(0xFF1A1A13),
            tertiary = Color(0xFF6F6A5E),
            onTertiary = Color(0xFFF7F3EA),
            tertiaryContainer = Color(0xFFE4DED0),
            onTertiaryContainer = Color(0xFF24221C),
            error = Color(0xFF7A3833),
            onError = Color(0xFFF7F3EA),
            errorContainer = Color(0xFFF3DCD8),
            onErrorContainer = Color(0xFF2C1410),
            background = Color(0xFFF5F1E7),
            onBackground = Color(0xFF1B1A15),
            surface = Color(0xFFF8F5ED),
            onSurface = Color(0xFF1B1A15),
            surfaceVariant = Color(0xFFE9E4D8),
            onSurfaceVariant = Color(0xFF4B4840),
            surfaceTint = Color(0xFF16160F),
            inverseSurface = Color(0xFF2C2B24),
            inverseOnSurface = Color(0xFFF5F1E7),
            inversePrimary = Color(0xFFD9D2C2),
            outline = Color(0xFF7C776B),
            outlineVariant = Color(0xFFD5CFC1),
            scrim = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF3EFE4),
            surfaceContainer = Color(0xFFEDE8DC),
            surfaceContainerHigh = Color(0xFFE7E1D4),
            surfaceContainerHighest = Color(0xFFE1DBCE),
        )
    }

@Composable
fun kusicalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(darkTheme, pureBlack) {
        val base = gothicLuxuryScheme(darkTheme)
        if (darkTheme && pureBlack) base.pureBlack() else base
    }

    val appColors = remember(colorScheme, darkTheme, pureBlack) {
        if (darkTheme && pureBlack) {
            AppColors(
                scrimOverlay = Color.Black.copy(alpha = 0.40f),
                scrimOverlayMedium = Color.Black.copy(alpha = 0.56f),
                scrimOverlayHeavy = Color.Black.copy(alpha = 0.72f),
                scrimOverlayFull = Color.Black.copy(alpha = 0.92f),
                thumbnailPlaceholder = Color(0xFF0A0A0A),
            )
        } else if (darkTheme) {
            AppColors(
                thumbnailPlaceholder = Color(0xFF1A1A1A),
            )
        } else {
            AppColors(
                scrimOverlay = Color.Black.copy(alpha = 0.32f),
                scrimOverlayMedium = Color.Black.copy(alpha = 0.50f),
                scrimOverlayHeavy = Color.Black.copy(alpha = 0.68f),
                scrimOverlayFull = Color.Black.copy(alpha = 0.88f),
                thumbnailPlaceholder = Color(0xFFE8E8E8),
            )
        }
    }

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first())
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff4285f4.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(Color(orderedColors[0]), Color(orderedColors[1]))
    else
        listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}

fun ColorScheme.pureBlack() = copy(
    surface = Color.Black,
    background = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF222222),
    surfaceVariant = Color(0xFF1E1E1E),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFCACACA),
    outline = Color(0xFF444444),
    outlineVariant = Color(0xFF2A2A2A),
)

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
