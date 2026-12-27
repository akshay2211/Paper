package io.ak1.paper.feature.home.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import io.ak1.paper.core.designsystem.LocalPaperDark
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

private val HomeLightColors = lightColorScheme(
    background = Color(0xFFFBF3E6),
    onBackground = Color(0xFF231A12),
    surface = Color(0xFFFBF3E6),
    onSurface = Color(0xFF231A12),
    surfaceVariant = Color(0xFFEFE2D2),
    onSurfaceVariant = Color(0xFF574A3C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8EFE1),
    surfaceContainer = Color(0xFFF3E9DA),
    surfaceContainerHigh = Color(0xFFEDE2D1),
    surfaceContainerHighest = Color(0xFFE7DBC8),
    primary = Color(0xFFB5431E),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF77574A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF7DFD2),
    onSecondaryContainer = Color(0xFF2C160D),
    outline = Color(0xFF897868),
    outlineVariant = Color(0xFFD6C6B4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

/**
 * The card-sheet home theme: colourful cards + Outfit type, on a true-black
 * (dark) or warm-cream (light) surface following the app's [LocalPaperDark]
 * preference. The card palette is shared across both modes.
 */
@Composable
fun HomeTheme(content: @Composable () -> Unit) {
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
    val scheme = if (LocalPaperDark.current) HomeDarkColors else HomeLightColors
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(LocalCardPalette provides cardPalette, content = content)
    }
}
