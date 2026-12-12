package app.librum.reader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours that belong to Librum rather than to a Material role: jackets, shelves, notes. */
data class BrandColors(
    val pine: Color,
    val lime: Color,
    val paper: Color,
    val terracotta: Color,
    val moon: Color,
    /** The reading desk on the library home. */
    val desk: Color,
    val onDesk: Color,
    val deskAccent: Color,
    val onDeskAccent: Color,
)

val LocalBrandColors = staticCompositionLocalOf {
    BrandColors(Pine, Lime, Paper, Terracotta, Moon, Pine, Paper, Lime, Pine)
}

val Pine = Color(0xFF16473F)
val PineDeep = Color(0xFF0E332C)
val Lime = Color(0xFFD7E9BB)
val Paper = Color(0xFFF7F8F3)
val Terracotta = Color(0xFFD69167)
val Moon = Color(0xFFF8EAB8)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF1F5D4F),
    onPrimary = Color.White,
    primaryContainer = Lime,
    onPrimaryContainer = Color(0xFF0B2E27),
    inversePrimary = Color(0xFFB2CC9E),
    secondary = Color(0xFF4A6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE0D2),
    onSecondaryContainer = Color(0xFF0A241B),
    tertiary = Color(0xFF8F5230),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCC8),
    onTertiaryContainer = Color(0xFF37140A),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Paper,
    onBackground = Color(0xFF191C1A),
    surface = Paper,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFE6EDE1),
    onSurfaceVariant = Color(0xFF414942),
    outline = Color(0xFF727872),
    outlineVariant = Color(0xFFC3C8C1),
    inverseSurface = Color(0xFF2E312F),
    inverseOnSurface = Color(0xFFEFF1EC),
    surfaceDim = Color(0xFFD8DBD6),
    surfaceBright = Paper,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F4EE),
    surfaceContainer = Color(0xFFEBEFE8),
    surfaceContainerHigh = Color(0xFFE5EAE2),
    surfaceContainerHighest = Color(0xFFDFE5DC),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF9FD0B4),
    onPrimary = Color(0xFF042E26),
    primaryContainer = Color(0xFF1F5A4B),
    onPrimaryContainer = Color(0xFFCDEBD3),
    inversePrimary = Color(0xFF1F5D4F),
    secondary = Color(0xFFB4CCBC),
    onSecondary = Color(0xFF20352A),
    secondaryContainer = Color(0xFF374B40),
    onSecondaryContainer = Color(0xFFD0E8D7),
    tertiary = Color(0xFFFFB590),
    onTertiary = Color(0xFF4E2610),
    tertiaryContainer = Color(0xFF6E3D22),
    onTertiaryContainer = Color(0xFFFFDBC7),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111513),
    onBackground = Color(0xFFE1E3DE),
    surface = Color(0xFF111513),
    onSurface = Color(0xFFE1E3DE),
    surfaceVariant = Color(0xFF414942),
    onSurfaceVariant = Color(0xFFC1C5BE),
    outline = Color(0xFF8B918A),
    outlineVariant = Color(0xFF414640),
    inverseSurface = Color(0xFFE1E3DE),
    inverseOnSurface = Color(0xFF2E312F),
    surfaceDim = Color(0xFF111513),
    surfaceBright = Color(0xFF373A38),
    surfaceContainerLowest = Color(0xFF0C100E),
    surfaceContainerLow = Color(0xFF191D1B),
    surfaceContainer = Color(0xFF1D2120),
    surfaceContainerHigh = Color(0xFF282C2A),
    surfaceContainerHighest = Color(0xFF333735),
)

/** Serif carries reading and titles; the default sans carries everything you operate. */
val LibrumTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.3.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
)

val LibrumShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
)

private fun brand(dark: Boolean) = if (dark) {
    BrandColors(
        pine = Color(0xFF9FD0B4),
        lime = Color(0xFF1F5A4B),
        paper = Color(0xFF111513),
        terracotta = Color(0xFFFFB590),
        moon = Color(0xFF0E332C),
        desk = Color(0xFF17211D),
        onDesk = Color(0xFFE1E3DE),
        deskAccent = Color(0xFF9FD0B4),
        onDeskAccent = Color(0xFF042E26),
    )
} else {
    BrandColors(Pine, Lime, Paper, Terracotta, Moon, Pine, Paper, Lime, Pine)
}

@Composable
fun LibrumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    wallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = if (wallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) DarkScheme else LightScheme
    CompositionLocalProvider(LocalBrandColors provides brand(darkTheme)) {
        MaterialTheme(colorScheme = scheme, typography = LibrumTypography, shapes = LibrumShapes, content = content)
    }
}
