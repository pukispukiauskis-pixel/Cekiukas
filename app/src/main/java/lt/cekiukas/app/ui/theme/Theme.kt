package lt.cekiukas.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.data.local.AppThemeMode

/** „Dark Forest Green“ paletė. */
object ForestColors {
    val Background = Color(0xFF0E120F)
    val Card = Color(0xFF1A241E)
    val CardBorder = Color(0xFF26352C)
    val BottomBar = Color(0xFF16211B)

    val Mint = Color(0xFF7BD8A8)
    val Amber = Color(0xFFEBB44B)
    val AmberDark = Color(0xFF4A3516)
    val Coral = Color(0xFFE57373)

    val TextPrimary = Color(0xFFE8EDE9)
    val TextSecondary = Color(0xFF8F9E94)
    val OnAccent = Color(0xFF0E120F)
}

private val ForestDarkScheme = darkColorScheme(
    primary = ForestColors.Mint,
    onPrimary = ForestColors.OnAccent,
    primaryContainer = Color(0xFF1F3A2C),
    onPrimaryContainer = ForestColors.TextPrimary,
    inversePrimary = Color(0xFF1B6B52),
    secondary = ForestColors.Amber,
    onSecondary = Color(0xFF2A1C00),
    secondaryContainer = ForestColors.AmberDark,
    onSecondaryContainer = Color(0xFFFFE0A3),
    tertiary = ForestColors.Coral,
    onTertiary = Color(0xFF2D0A0A),
    tertiaryContainer = Color(0xFF4A2222),
    onTertiaryContainer = Color(0xFFFFDAD6),
    background = ForestColors.Background,
    onBackground = ForestColors.TextPrimary,
    surface = ForestColors.Card,
    onSurface = ForestColors.TextPrimary,
    surfaceVariant = ForestColors.CardBorder,
    onSurfaceVariant = ForestColors.TextSecondary,
    surfaceTint = ForestColors.Mint,
    inverseSurface = ForestColors.TextPrimary,
    inverseOnSurface = ForestColors.Background,
    error = ForestColors.Coral,
    onError = ForestColors.OnAccent,
    errorContainer = Color(0xFF4A2222),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF3A4B40),
    outlineVariant = ForestColors.CardBorder,
    scrim = Color.Black,
    surfaceBright = Color(0xFF2C3A31),
    surfaceDim = ForestColors.Background,
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF141B16),
    surfaceContainer = ForestColors.BottomBar,
    surfaceContainerHigh = Color(0xFF1E2A23),
    surfaceContainerHighest = ForestColors.CardBorder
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

private val ForestLightScheme = lightColorScheme(
    primary = Color(0xFF1B6B52),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5F2DF),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFFB37D15),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4B5),
    onSecondaryContainer = Color(0xFF2B1C00),
    tertiary = Color(0xFFC64747),
    onTertiary = Color.White,
    background = Color(0xFFF3F7F4),
    onBackground = Color(0xFF141D17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141D17),
    surfaceVariant = Color(0xFFDBE5DE),
    onSurfaceVariant = Color(0xFF47574D),
    outline = Color(0xFF728278),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

@Composable
fun CekiukasTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) ForestDarkScheme else ForestLightScheme,
        typography = CekiukasTypography,
        shapes = CekiukasShapes,
        content = content
    )
}
