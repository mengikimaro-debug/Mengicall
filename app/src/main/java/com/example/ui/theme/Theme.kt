package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode

@Immutable
data class MengiExtendedColors(
    val emergency: Color,
    val emergencyContainer: Color,
    val favorite: Color,
    val favoriteContainer: Color,
    val shieldAccent: Color,
    val cardBorder: Color,
    val glassBorder: Color,
    val glassSurface: Color,
    val glassSubtle: Color,
    val glassSpecular: Color,
    val elevatedSurface: Color,
    val incomingAccent: Color,
    val missedAccent: Color,
    val goldAccent: Color,
    val auroraPrimary: Color,
    val auroraSecondary: Color,
    val auroraTertiary: Color,
    val messageIconBlue: Color,
    val isDark: Boolean
)

val LocalMengiColors = staticCompositionLocalOf {
    MengiExtendedColors(
        emergency = CrimsonAlert,
        emergencyContainer = CrimsonDeep,
        favorite = AmberGold,
        favoriteContainer = AmberDeep,
        shieldAccent = PhoneBlueDark,
        cardBorder = ObsidianBorder,
        glassBorder = ObsidianBorder,
        glassSurface = ObsidianSurface,
        glassSubtle = ObsidianCard,
        glassSpecular = ObsidianBorder,
        elevatedSurface = ObsidianElevated,
        incomingAccent = CallGreenDark,
        missedAccent = CrimsonAlert,
        goldAccent = AmberGold,
        auroraPrimary = PhoneBlueDark,
        auroraSecondary = CallGreenDark,
        auroraTertiary = CyanPulse,
        messageIconBlue = MatteMessageBlueDark,
        isDark = true
    )
}

private val MengiDarkColorScheme = darkColorScheme(
    primary = PhoneBlueDark,
    onPrimary = Color(0xFFF6F8FB),
    primaryContainer = PhoneBlueContainerDark,
    onPrimaryContainer = Color(0xFFDCE9F7),
    secondary = CyanPulse,
    onSecondary = Color(0xFFF6F8FB),
    secondaryContainer = CyanDeep,
    onSecondaryContainer = Color(0xFFD5EBEF),
    tertiary = AmberGold,
    onTertiary = Color(0xFF1A140A),
    tertiaryContainer = AmberDeep,
    onTertiaryContainer = Color(0xFFF3DFC0),
    error = CrimsonAlert,
    onError = Color(0xFFF6F8FB),
    errorContainer = CrimsonDeep,
    onErrorContainer = Color(0xFFF2D8B8),
    background = ObsidianVoid,
    onBackground = FrostText,
    surface = ObsidianSurface,
    onSurface = FrostText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateSecondary,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF2B323E)
)

private val MengiLightColorScheme = lightColorScheme(
    primary = PhoneBlueLight,
    onPrimary = Color(0xFFF8FAFC),
    primaryContainer = PhoneBlueContainerLight,
    onPrimaryContainer = Color(0xFF1A324B),
    secondary = CyanLightSecondary,
    onSecondary = Color(0xFFF8FAFC),
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = Color(0xFF1A3A42),
    tertiary = AmberLightAccent,
    onTertiary = Color(0xFFF8FAFC),
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = Color(0xFF473110),
    error = CrimsonLightError,
    onError = Color(0xFFF8FAFC),
    errorContainer = CrimsonLightContainer,
    onErrorContainer = Color(0xFF4A2E0E),
    background = AlabasterBg,
    onBackground = InkPrimary,
    surface = AlabasterSurface,
    onSurface = InkPrimary,
    surfaceVariant = AlabasterCard,
    onSurfaceVariant = InkSecondary,
    outline = AlabasterBorder,
    outlineVariant = AlabasterElevated
)

// Clean Matte Rounded Geometry
private val MengiShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun resolveEffectiveDarkTheme(themeMode: AppThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
}

@Composable
fun MengiCallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicSystemColors: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicSystemColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> MengiDarkColorScheme
        else -> MengiLightColorScheme
    }

    val extendedColors = if (darkTheme) {
        MengiExtendedColors(
            emergency = CrimsonAlert,
            emergencyContainer = CrimsonDeep,
            favorite = AmberGold,
            favoriteContainer = AmberDeep,
            shieldAccent = colorScheme.primary,
            cardBorder = if (useDynamic) colorScheme.outlineVariant else ObsidianBorder,
            glassBorder = if (useDynamic) colorScheme.outlineVariant else ObsidianBorder,
            glassSurface = colorScheme.surface,
            glassSubtle = colorScheme.surfaceVariant,
            glassSpecular = colorScheme.outline,
            elevatedSurface = if (useDynamic) colorScheme.surfaceVariant else ObsidianElevated,
            incomingAccent = CallGreenDark,
            missedAccent = CrimsonAlert,
            goldAccent = AmberGold,
            auroraPrimary = colorScheme.primary,
            auroraSecondary = CallGreenDark,
            auroraTertiary = colorScheme.secondary,
            messageIconBlue = if (useDynamic) colorScheme.primary else MatteMessageBlueDark,
            isDark = true
        )
    } else {
        MengiExtendedColors(
            emergency = CrimsonLightError,
            emergencyContainer = CrimsonLightContainer,
            favorite = AmberLightAccent,
            favoriteContainer = AmberLightContainer,
            shieldAccent = colorScheme.primary,
            cardBorder = if (useDynamic) colorScheme.outlineVariant else AlabasterBorder,
            glassBorder = if (useDynamic) colorScheme.outlineVariant else AlabasterBorder,
            glassSurface = colorScheme.surface,
            glassSubtle = colorScheme.surfaceVariant,
            glassSpecular = colorScheme.outline,
            elevatedSurface = if (useDynamic) colorScheme.surfaceVariant else AlabasterElevated,
            incomingAccent = CallGreenLight,
            missedAccent = CrimsonLightError,
            goldAccent = AmberLightAccent,
            auroraPrimary = colorScheme.primary,
            auroraSecondary = CallGreenLight,
            auroraTertiary = colorScheme.secondary,
            messageIconBlue = if (useDynamic) colorScheme.primary else MatteMessageBlueLight,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalMengiColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MengiCallTypography,
            shapes = MengiShapes,
            content = content
        )
    }
}
