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

/**
 * One uniform card surface per mode, GoodNotes-style: white paper cards on the
 * cream day ground, elevated navy cards at night. Rotating accent fills made
 * the sheet read loud and busy; colour now stays in the accents (FAB, chips),
 * not the note cards. Kept as a list so the grid's pick-by-index keeps working
 * and a future accent variant stays a one-line change.
 */
val lightCardPalette = listOf(
    CardColors(container = Color(0xFFFFFFFF), onContainer = Color(0xFF212738), controlTint = Color(0xFFE4EAEA)),
)

val darkCardPalette = listOf(
    CardColors(container = Color(0xFF2A3146), onContainer = Color(0xFFEDF2EF), controlTint = Color(0xFF3B445E)),
)

val LocalCardPalette = staticCompositionLocalOf { lightCardPalette }

private val HomeDarkColors = darkColorScheme(
    background = Color(0xFF212738),
    onBackground = Color(0xFFEDF2EF),
    surface = Color(0xFF212738),
    onSurface = Color(0xFFEDF2EF),
    surfaceVariant = Color(0xFF39415A),
    onSurfaceVariant = Color(0xFFB9C1D6),
    surfaceContainerLowest = Color(0xFF181D2B),
    surfaceContainerLow = Color(0xFF242B3D),
    surfaceContainer = Color(0xFF2A3146),
    surfaceContainerHigh = Color(0xFF333B52),
    surfaceContainerHighest = Color(0xFF3D4660),
    primary = Color(0xFFF97068),
    onPrimary = Color(0xFF3A0A06),
    primaryContainer = Color(0xFF8C2F28),
    onPrimaryContainer = Color(0xFFFFDAD5),
    secondary = Color(0xFF57C4E5),
    onSecondary = Color(0xFF042E3C),
    secondaryContainer = Color(0xFF134E60),
    onSecondaryContainer = Color(0xFFCDEBF6),
    outline = Color(0xFF5C6680),
    outlineVariant = Color(0xFF343C52),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF3A0A06),
)

private val HomeLightColors = lightColorScheme(
    background = Color(0xFFEDF2EF),
    onBackground = Color(0xFF212738),
    surface = Color(0xFFEDF2EF),
    onSurface = Color(0xFF212738),
    surfaceVariant = Color(0xFFDDE3E4),
    onSurfaceVariant = Color(0xFF454B52),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFE7ECEC),
    surfaceContainer = Color(0xFFE1E7E7),
    surfaceContainerHigh = Color(0xFFDBE1E2),
    surfaceContainerHighest = Color(0xFFD6DCDD),
    primary = Color(0xFFF97068),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF2E7E97),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEBF6),
    onSecondaryContainer = Color(0xFF071F28),
    outline = Color(0xFF8A9199),
    outlineVariant = Color(0xFFCAD2D6),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

/**
 * The card-sheet home theme: uniform paper cards + Outfit type, on a navy
 * (night) or near-white (day) surface following the app's [LocalPaperDark]
 * preference. Each mode gets its own card surface.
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
    val dark = LocalPaperDark.current
    val scheme = if (dark) HomeDarkColors else HomeLightColors
    val palette = if (dark) darkCardPalette else lightCardPalette
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(LocalCardPalette provides palette, content = content)
    }
}
