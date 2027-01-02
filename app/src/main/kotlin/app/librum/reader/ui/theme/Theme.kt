@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package app.librum.reader.ui.theme

import android.os.Build
import android.provider.Settings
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.R

/**
 * Literata carries titles and reading text; the system sans carries the controls. The variable
 * font is pinned to a weight per entry so Medium and SemiBold render as real instances.
 */
val Literata = FontFamily(
    Font(R.font.literata, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.literata, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.literata, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.literata, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

/** Colours that belong to Librum rather than to a Material role: jackets, shelves, notes. */
data class BrandColors(
    val pine: Color,
    val paper: Color,
    val terracotta: Color,
    val moon: Color,
    /** The reading desk on the library home. */
    val desk: Color,
    val onDesk: Color,
    val deskAccent: Color,
    val onDeskAccent: Color,
    /** Body text on app surfaces. */
    val ink: Color,
    /** Secondary text and meta lines. */
    val muted: Color,
    val navContainer: Color,
    val navLine: Color,
    /** Soft card fill, one step above the page. */
    val cardSurface: Color,
    val progressTrack: Color,
    val progressFill: Color,
    val deskLabel: Color,
    val deskMeta: Color,
    val markYellow: Color,
    val onMarkYellow: Color,
    val markGreen: Color,
    val onMarkGreen: Color,
    val markClay: Color,
    val onMarkClay: Color,
    /** The unfilled part of the daily goal ring on the Pine card. */
    val goalTrack: Color,
    /** A quiet bar in the seven-day chart. */
    val weekBar: Color,
    /** One step above [cardSurface], for primary cards and raised sheets. */
    val surfaceRaised: Color,
    /** Thin borders between quiet surfaces. */
    val hairline: Color,
    /** Soft Lime-tinted fill for selected states and illustration shapes. */
    val accentSoft: Color,
    val onAccentSoft: Color,
    /** Soft Terracotta-tinted fill. */
    val claySoft: Color,
    val onClaySoft: Color,
    /** Soft Moon-tinted fill. */
    val goldSoft: Color,
    val onGoldSoft: Color,
    val moonSoft: Color,
    val onMoonSoft: Color,
)

private fun lightBrand() = BrandColors(
    pine = Pine,
    paper = Paper,
    terracotta = Terracotta,
    moon = Moon,
    desk = Pine,
    onDesk = Paper,
    deskAccent = Lime,
    onDeskAccent = Pine,
    ink = Color(0xFF1C302B),
    muted = Color(0xFF576960),
    navContainer = Color(0xFFEEF1EA),
    navLine = Color(0xFFDDE3DA),
    cardSurface = Color(0xFFEBEFE8),
    progressTrack = Color(0xFFDAE0D6),
    progressFill = Color(0xFF1F5D4F),
    deskLabel = Color(0xFFC9DFB0),
    deskMeta = Color(0xFFCFE0D5),
    markYellow = Color(0xFFE8D88D),
    onMarkYellow = Color(0xFF352F1D),
    markGreen = Color(0xFFCFE3AE),
    onMarkGreen = Color(0xFF26331C),
    markClay = Color(0xFFF2C9AE),
    onMarkClay = Color(0xFF3A2114),
    goalTrack = Color(0xFF2C6A5E),
    weekBar = Color(0xFF648373),
    surfaceRaised = Color(0xFFFFFFFF),
    hairline = Color(0xFFDEE4DA),
    accentSoft = Color(0xFFE3EED4),
    onAccentSoft = Color(0xFF143A30),
    claySoft = Color(0xFFF5E0D2),
    onClaySoft = Color(0xFF5B2F1A),
    goldSoft = Color(0xFFF4EAC5),
    onGoldSoft = Color(0xFF4E4215),
    moonSoft = Color(0xFFF7EDCB),
    onMoonSoft = Color(0xFF4A3B12),
)

private fun darkBrand() = BrandColors(
    pine = Color(0xFF9FD0B4),
    paper = Color(0xFF111513),
    terracotta = Color(0xFFFFB590),
    moon = Color(0xFF0E332C),
    desk = Color(0xFF183B32),
    onDesk = Color(0xFFE1E3DE),
    deskAccent = Color(0xFF9FD0B4),
    onDeskAccent = Color(0xFF042E26),
    ink = Color(0xFFE1E3DE),
    muted = Color(0xFFAFC0B7),
    navContainer = Color(0xFF191D1B),
    navLine = Color(0xFF2A302D),
    cardSurface = Color(0xFF1D2120),
    progressTrack = Color(0xFF33403A),
    progressFill = Color(0xFF9FD0B4),
    deskLabel = Color(0xFFC9DFB0),
    deskMeta = Color(0xFFCFE0D5),
    markYellow = Color(0xFF4A421F),
    onMarkYellow = Color(0xFFF2E6B8),
    markGreen = Color(0xFF33472A),
    onMarkGreen = Color(0xFFD8ECC0),
    markClay = Color(0xFF4E3226),
    onMarkClay = Color(0xFFF4D4C1),
    goalTrack = Color(0xFF2A4A40),
    weekBar = Color(0xFF648D7A),
    surfaceRaised = Color(0xFF202623),
    hairline = Color(0xFF2F3732),
    accentSoft = Color(0xFF1F3D32),
    onAccentSoft = Color(0xFFCDEBD3),
    claySoft = Color(0xFF432D23),
    onClaySoft = Color(0xFFF6D7C2),
    goldSoft = Color(0xFF3B3319),
    onGoldSoft = Color(0xFFF2E6B8),
    moonSoft = Color(0xFF3A2F1C),
    onMoonSoft = Color(0xFFF8EAB8),
)

val LocalBrandColors = staticCompositionLocalOf { lightBrand() }

/** True when the system asks apps to remove animations (animator duration scale is off). */
val LocalReducedMotion = staticCompositionLocalOf { false }

val Pine = Color(0xFF16473F)
val PineDeep = Color(0xFF0E332C)
val Lime = Color(0xFFD7E9BB)
val Paper = Color(0xFFF7F8F3)
val Terracotta = Color(0xFFD69167)
val Moon = Color(0xFFF8EAB8)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF1B564A),
    onPrimary = Color.White,
    primaryContainer = Lime,
    onPrimaryContainer = Color(0xFF0B2E27),
    inversePrimary = Color(0xFFB2CC9E),
    secondary = Color(0xFF4A6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4E6D4),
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
    surfaceTint = Color(0xFF1B564A),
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
    surfaceContainerLow = Color(0xFFF2F4EE),
    surfaceContainer = Color(0xFFEBEFE8),
    surfaceContainerHigh = Color(0xFFE5EAE2),
    surfaceContainerHighest = Color(0xFFDFE5DC),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFA5D3B8),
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
    surfaceTint = Color(0xFFA5D3B8),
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

/** Literata carries reading and titles; the default sans carries everything you operate. */
val LibrumTypography = Typography(
    displayMedium = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-0.5).sp),
    displaySmall = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Literata, fontWeight = FontWeight.Normal, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.3.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.7.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.6.sp),
)

/** Shared timings, so motion on every screen feels like one system rather than per-screen taste. */
object LibrumMotion {
    const val Quick = 160
    const val Standard = 260
    const val Slow = 420
    const val Emphasized = 620
    const val SpringDamping = 0.72f
    const val SpringStiffness = 380f
}

val LibrumShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(7.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

private fun brand(dark: Boolean) = if (dark) darkBrand() else lightBrand()

private fun brand(dark: Boolean, accent: Int): BrandColors {
    val base = brand(dark)
    return when (accent) {
        1 -> base.copy(
            pine = if (dark) Color(0xFFB4D8A0) else Color(0xFF3D6B35),
            desk = if (dark) base.desk else Color(0xFF3D6B35),
            progressFill = if (dark) Color(0xFFB4D8A0) else Color(0xFF3D6B35),
            weekBar = if (dark) Color(0xFF8EB47E) else Color(0xFF6E9A61),
        )
        2 -> base.copy(
            pine = if (dark) Color(0xFFFFB59A) else Color(0xFF8A4B32),
            desk = if (dark) base.desk else Color(0xFF8A4B32),
            progressFill = if (dark) Color(0xFFFFB59A) else Color(0xFF8A4B32),
            weekBar = if (dark) Color(0xFFC48A72) else Color(0xFFB88265),
        )
        else -> base
    }
}

private fun withAccent(scheme: ColorScheme, dark: Boolean, accent: Int): ColorScheme = when (accent) {
    1 -> scheme.copy(
        primary = if (dark) Color(0xFFB4D8A0) else Color(0xFF3D6B35),
        onPrimary = if (dark) Color(0xFF1F3615) else Color.White,
        primaryContainer = if (dark) Color(0xFF2F5223) else Color(0xFFD5EBC2),
        onPrimaryContainer = if (dark) Color(0xFFD2EFC0) else Color(0xFF0D2008),
        secondaryContainer = if (dark) Color(0xFF2F3F2A) else Color(0xFFD8E8D0),
        onSecondaryContainer = if (dark) Color(0xFFD5E8CD) else Color(0xFF12210C),
        surfaceTint = if (dark) Color(0xFFB4D8A0) else Color(0xFF3D6B35),
    )
    2 -> scheme.copy(
        primary = if (dark) Color(0xFFFFB59A) else Color(0xFF8A4B32),
        onPrimary = if (dark) Color(0xFF56200B) else Color.White,
        primaryContainer = if (dark) Color(0xFF6E3420) else Color(0xFFFFDBC8),
        onPrimaryContainer = if (dark) Color(0xFFFFDBC8) else Color(0xFF37140A),
        secondaryContainer = if (dark) Color(0xFF4E3226) else Color(0xFFF7DCCF),
        onSecondaryContainer = if (dark) Color(0xFFF4D4C1) else Color(0xFF31170D),
        surfaceTint = if (dark) Color(0xFFFFB59A) else Color(0xFF8A4B32),
    )
    else -> scheme
}

@Composable
fun LibrumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    wallpaperColors: Boolean = false,
    accent: Int = 0,
    content: @Composable () -> Unit,
) {
    val baseScheme = if (wallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) DarkScheme else LightScheme
    val scheme = withAccent(baseScheme, darkTheme, accent)
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    CompositionLocalProvider(
        LocalBrandColors provides brand(darkTheme, accent),
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(colorScheme = scheme, typography = LibrumTypography, shapes = LibrumShapes, content = content)
    }
}
