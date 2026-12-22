package lt.cekiukas.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.data.local.AppLanguage
import lt.cekiukas.app.data.local.AppThemeMode

@Immutable
data class CekiukasPalette(
    val background: Color,
    val card: Color,
    val cardBorder: Color,
    val bottomBar: Color,
    val mint: Color,
    val emerald: Color,
    val champagneGold: Color,
    val amber: Color,
    val amberDark: Color,
    val coral: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onAccent: Color,
    val isDark: Boolean
)

/** Tamsi „Smaragdas + šampaninis auksas“ Liquid Glass paletė (#040806 + #10B981 + #E6C27A). */
val DarkForestPalette = CekiukasPalette(
    background = Color(0xFF040806),
    card = Color(0xE00A1712),
    cardBorder = Color(0x47E6C27A),
    bottomBar = Color(0xEB06110C),
    mint = Color(0xFF34D399),
    emerald = Color(0xFF10B981),
    champagneGold = Color(0xFFE6C27A),
    amber = Color(0xFFE6C27A),
    amberDark = Color(0xFF0B1C15),
    coral = Color(0xFFF07178),
    textPrimary = Color(0xFFF2FBF6),
    textSecondary = Color(0xFF8CA89B),
    onAccent = Color(0xFF04120C),
    isDark = true
)

/** Švari šviesi „Light Forest Emerald-Gold“ paletė. */
val LightForestPalette = CekiukasPalette(
    background = Color(0xFFF2F7F4),
    card = Color(0xF5FFFFFF),
    cardBorder = Color(0x5510B981),
    bottomBar = Color(0xF5FFFFFF),
    mint = Color(0xFF059669),
    emerald = Color(0xFF10B981),
    champagneGold = Color(0xFFB38728),
    amber = Color(0xFFB38728),
    amberDark = Color(0xFFF5E6C8),
    coral = Color(0xFFD64545),
    textPrimary = Color(0xFF0D1F16),
    textSecondary = Color(0xFF4B6658),
    onAccent = Color(0xFFFFFFFF),
    isDark = false
)

val LocalCekiukasColors = staticCompositionLocalOf { DarkForestPalette }

/** Dinaminė spalvų prieiga – automatiškai prisitaiko prie pasirinktos tamsios arba šviesios temos. */
object ForestColors {
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.background
    val Card: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.card
    val CardBorder: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.cardBorder
    val BottomBar: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.bottomBar
    val Mint: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.mint
    val Emerald: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.emerald
    val ChampagneGold: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.champagneGold
    val Amber: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.amber
    val AmberDark: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.amberDark
    val Coral: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.coral
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.textSecondary
    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.onAccent
    val IsDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalCekiukasColors.current.isDark
}

private val ForestDarkScheme = darkColorScheme(
    primary = DarkForestPalette.mint,
    onPrimary = DarkForestPalette.onAccent,
    primaryContainer = Color(0xFF10291F),
    onPrimaryContainer = DarkForestPalette.textPrimary,
    inversePrimary = Color(0xFF2E8B57),
    secondary = DarkForestPalette.amber,
    onSecondary = Color(0xFF04120C),
    secondaryContainer = Color(0xFF0E221A),
    onSecondaryContainer = DarkForestPalette.champagneGold,
    tertiary = DarkForestPalette.coral,
    onTertiary = Color(0xFF2D0A0A),
    tertiaryContainer = Color(0xFF3A1A1E),
    onTertiaryContainer = Color(0xFFFFDAD6),
    background = Color(0xFF040806),
    onBackground = DarkForestPalette.textPrimary,
    surface = Color(0xFF06110C),
    onSurface = DarkForestPalette.textPrimary,
    surfaceVariant = Color(0xFF0A1712),
    onSurfaceVariant = DarkForestPalette.textSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = DarkForestPalette.textPrimary,
    inverseOnSurface = Color(0xFF040806),
    error = DarkForestPalette.coral,
    onError = DarkForestPalette.onAccent,
    errorContainer = Color(0xFF3A1A1E),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF234A3B),
    outlineVariant = DarkForestPalette.cardBorder,
    scrim = Color.Black,
    surfaceBright = Color(0xFF10221B),
    surfaceDim = Color(0xFF040806),
    surfaceContainerLowest = Color(0xFF040806),
    surfaceContainerLow = Color(0xFF050D09),
    surfaceContainer = Color(0xFF06110C),
    surfaceContainerHigh = Color(0xFF0A1712),
    surfaceContainerHighest = Color(0xFF0F221A)
)

private val ForestLightScheme = lightColorScheme(
    primary = LightForestPalette.mint,
    onPrimary = LightForestPalette.onAccent,
    primaryContainer = Color(0xFFD6F2E2),
    onPrimaryContainer = Color(0xFF0D3320),
    inversePrimary = DarkForestPalette.mint,
    secondary = LightForestPalette.amber,
    onSecondary = Color.White,
    secondaryContainer = LightForestPalette.amberDark,
    onSecondaryContainer = Color(0xFF3A2500),
    tertiary = LightForestPalette.coral,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD6),
    onTertiaryContainer = Color(0xFF410002),
    background = LightForestPalette.background,
    onBackground = LightForestPalette.textPrimary,
    surface = LightForestPalette.card,
    onSurface = LightForestPalette.textPrimary,
    surfaceVariant = Color(0xFFE7EFEA),
    onSurfaceVariant = LightForestPalette.textSecondary,
    surfaceTint = LightForestPalette.mint,
    inverseSurface = Color(0xFF1A241E),
    inverseOnSurface = Color(0xFFE8EDE9),
    error = LightForestPalette.coral,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF8FA396),
    outlineVariant = LightForestPalette.cardBorder,
    scrim = Color.Black,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE4ECE7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FAF8),
    surfaceContainer = Color(0xFFF0F5F2),
    surfaceContainerHigh = Color(0xFFE9F0EC),
    surfaceContainerHighest = LightForestPalette.cardBorder
)

private val CekiukasTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

private val CekiukasShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CekiukasTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    language: AppLanguage = AppLanguage.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    // Tamsioje temoje dynamicColor (Material You) griežtai išjungta, kad neatsirastų rudo atspalvio.
    @Suppress("UNUSED_VARIABLE")
    val allowDynamicColor = if (useDark) false else dynamicColor
    val palette = if (useDark) DarkForestPalette else LightForestPalette
    val strings = remember(language) { appStringsFor(language) }

    CompositionLocalProvider(
        LocalCekiukasColors provides palette,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = if (useDark) ForestDarkScheme else ForestLightScheme,
            typography = CekiukasTypography,
            shapes = CekiukasShapes,
            content = content
        )
    }
}
