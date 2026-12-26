package io.ak1.paper.feature.home.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.outfit_light
import io.ak1.paper.core.ui.generated.resources.outfit_medium
import io.ak1.paper.core.ui.generated.resources.outfit_regular
import io.ak1.paper.core.ui.generated.resources.outfit_semibold
import org.jetbrains.compose.resources.Font

/** One card colour: fill, near-black ink, and a darker tint for inner controls. */
data class CardColors(val container: Color, val onContainer: Color, val controlTint: Color)

/** Non-colour style knobs for the dark home. Kept here so composables read tokens,
 * not literals. */
object HomeTokens {
    val ScreenPadding = 16.dp
    val CardGap = 6.dp
    val CardCorner = 28.dp
    val ControlSize = 44.dp
    val PressScale = 0.97f
    val EntranceRise = 24.dp
    val EntranceStaggerMs = 40
    // Dot-grid background
    val DotRadius = 1.dp
    val DotPitch = 26.dp
    val DotAlpha = 0.06f
}

/** The five card fills sampled from the reference; cards pick by index, wrapping. */
val cardPalette = listOf(
    CardColors(Color(0xFFE07A5A), Color(0xFF231410), Color(0xFFC96A4B)), // coral
    CardColors(Color(0xFFF3D250), Color(0xFF231D08), Color(0xFFD9B93F)), // yellow
    CardColors(Color(0xFFF2EAC8), Color(0xFF232010), Color(0xFFD9D0A8)), // cream
    CardColors(Color(0xFFA6D46C), Color(0xFF17230C), Color(0xFF8ABD52)), // green
    CardColors(Color(0xFF9CB9E6), Color(0xFF101C2C), Color(0xFF7E9ED0)), // blue
)

val LocalCardPalette = staticCompositionLocalOf { cardPalette }

private val HomeDarkColors = darkColorScheme(
    background = Color(0xFF0E0E0F),
    onBackground = Color(0xFFF4F1EC),
    surface = Color(0xFF0E0E0F),
    onSurface = Color(0xFFF4F1EC),
    surfaceVariant = Color(0xFF26262A),
    onSurfaceVariant = Color(0xFFBDBAC2),
    surfaceContainerLowest = Color(0xFF0A0A0B),
    surfaceContainerLow = Color(0xFF131315),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF1F1F22),
    surfaceContainerHighest = Color(0xFF26262A),
    primary = Color(0xFFE07A5A),
    onPrimary = Color(0xFF231410),
    primaryContainer = Color(0xFFE07A5A),
    onPrimaryContainer = Color(0xFF231410),
    secondary = Color(0xFFC7CBD4),
    onSecondary = Color(0xFF1A1C20),
    outline = Color(0xFF55555A),
    outlineVariant = Color(0xFF2C2C30),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF231410),
)

/**
 * Home-only dark theme: the colourful card-sheet look stays Material3 (dark
 * scheme + Outfit type + card palette) regardless of the app's light/dark
 * setting, so the rest of the app keeps the warm-paper theme.
 */
@Composable
fun HomeDarkTheme(content: @Composable () -> Unit) {
    val outfit = FontFamily(
        Font(Res.font.outfit_light, FontWeight.Light),
        Font(Res.font.outfit_regular, FontWeight.Normal),
        Font(Res.font.outfit_medium, FontWeight.Medium),
        Font(Res.font.outfit_semibold, FontWeight.SemiBold),
    )
    val base = Typography()
    val typography = base.copy(
        displayLarge = base.displayLarge.copy(
            fontFamily = outfit, fontWeight = FontWeight.Light, fontSize = 52.sp, lineHeight = 52.sp,
            letterSpacing = (-1).sp,
        ),
        headlineSmall = base.headlineSmall.copy(fontFamily = outfit, fontWeight = FontWeight.Medium),
        titleMedium = base.titleMedium.copy(fontFamily = outfit, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        titleSmall = base.titleSmall.copy(fontFamily = outfit, fontWeight = FontWeight.SemiBold),
        bodyMedium = base.bodyMedium.copy(fontFamily = outfit),
        bodySmall = base.bodySmall.copy(fontFamily = outfit),
        labelLarge = base.labelLarge.copy(fontFamily = outfit, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.copy(fontFamily = outfit, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontFamily = outfit, fontWeight = FontWeight.Medium, fontSize = 11.sp),
    )
    MaterialTheme(colorScheme = HomeDarkColors, typography = typography) {
        CompositionLocalProvider(LocalCardPalette provides cardPalette, content = content)
    }
}
