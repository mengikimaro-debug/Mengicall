package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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
    val incomingContainer: Color,
    val missedAccent: Color,
    val goldAccent: Color,
    val auroraPrimary: Color,
    val auroraSecondary: Color,
    val auroraTertiary: Color,
    val messageIconBlue: Color,
    val messageContainer: Color,
    val dialDisplaySurface: Color,
    val dialKeySurface: Color,
    val dialKeyPressedSurface: Color,
    val dialSymbolKeySurface: Color,
    val dialSymbolPressedSurface: Color,
    val violetAccent: Color,
    val violetContainer: Color,
    val indigoAccent: Color,
    val tealAccent: Color,
    val modalScrim: Color,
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
        incomingContainer = CallGreenContainerDark,
        missedAccent = CrimsonAlert,
        goldAccent = AmberGold,
        auroraPrimary = PhoneBlueDark,
        auroraSecondary = CallGreenDark,
        auroraTertiary = CyanPulse,
        messageIconBlue = MatteMessageBlueDark,
        messageContainer = MatteTealContainerDark,
        dialDisplaySurface = ObsidianDeep,
        dialKeySurface = MatteDialKeyDark,
        dialKeyPressedSurface = MatteDialKeyPressedDark,
        dialSymbolKeySurface = MatteDialSymbolKeyDark,
        dialSymbolPressedSurface = MatteDialSymbolPressedDark,
        violetAccent = MatteVioletDark,
        violetContainer = MatteVioletContainerDark,
        indigoAccent = ElectricIndigo,
        tealAccent = MatteTealAccentDark,
        modalScrim = ObsidianSolidScrim,
        isDark = true
    )
}

private val MengiDarkColorScheme = darkColorScheme(
    primary = PhoneBlueDark,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = PhoneBlueContainerDark,
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = CyanPulse,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CyanDeep,
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = AmberGold,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmberDeep,
    onTertiaryContainer = Color(0xFFFFFFFF),
    error = CrimsonAlert,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonDeep,
    onErrorContainer = Color(0xFFFFFFFF),
    background = ObsidianVoid,
    onBackground = FrostText,
    surface = ObsidianSurface,
    onSurface = FrostText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateSecondary,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF3E4148)
)

private val MengiLightColorScheme = lightColorScheme(
    primary = PhoneBlueLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = PhoneBlueContainerLight,
    onPrimaryContainer = Color(0xFF0B1117),
    secondary = CyanLightSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = Color(0xFF0B1117),
    tertiary = AmberLightAccent,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = Color(0xFF0B1117),
    error = CrimsonLightError,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonLightContainer,
    onErrorContainer = Color(0xFF0B1117),
    background = AlabasterBg,
    onBackground = InkPrimary,
    surface = AlabasterSurface,
    onSurface = InkPrimary,
    surfaceVariant = AlabasterCard,
    onSurfaceVariant = InkSecondary,
    outline = AlabasterBorder,
    outlineVariant = AlabasterElevated
)

// Clean Flat Matte Rounded Geometry
private val MengiShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MengiCallTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MengiDarkColorScheme else MengiLightColorScheme

    val extendedColors = if (darkTheme) {
        MengiExtendedColors(
            emergency = CrimsonAlert,
            emergencyContainer = CrimsonDeep,
            favorite = AmberGold,
            favoriteContainer = AmberDeep,
            shieldAccent = colorScheme.primary,
            cardBorder = ObsidianBorder,
            glassBorder = ObsidianBorder,
            glassSurface = colorScheme.surface,
            glassSubtle = colorScheme.surfaceVariant,
            glassSpecular = colorScheme.outline,
            elevatedSurface = ObsidianElevated,
            incomingAccent = CallGreenDark,
            incomingContainer = CallGreenContainerDark,
            missedAccent = CrimsonAlert,
            goldAccent = AmberGold,
            auroraPrimary = colorScheme.primary,
            auroraSecondary = CallGreenDark,
            auroraTertiary = colorScheme.secondary,
            messageIconBlue = MatteMessageBlueDark,
            messageContainer = MatteTealContainerDark,
            dialDisplaySurface = ObsidianDeep,
            dialKeySurface = MatteDialKeyDark,
            dialKeyPressedSurface = MatteDialKeyPressedDark,
            dialSymbolKeySurface = MatteDialSymbolKeyDark,
            dialSymbolPressedSurface = MatteDialSymbolPressedDark,
            violetAccent = MatteVioletDark,
            violetContainer = MatteVioletContainerDark,
            indigoAccent = ElectricIndigo,
            tealAccent = MatteTealAccentDark,
            modalScrim = ObsidianSolidScrim,
            isDark = true
        )
    } else {
        MengiExtendedColors(
            emergency = CrimsonLightError,
            emergencyContainer = CrimsonLightContainer,
            favorite = AmberLightAccent,
            favoriteContainer = AmberLightContainer,
            shieldAccent = colorScheme.primary,
            cardBorder = AlabasterBorder,
            glassBorder = AlabasterBorder,
            glassSurface = colorScheme.surface,
            glassSubtle = colorScheme.surfaceVariant,
            glassSpecular = colorScheme.outline,
            elevatedSurface = AlabasterElevated,
            incomingAccent = CallGreenLight,
            incomingContainer = CallGreenContainerLight,
            missedAccent = CrimsonLightError,
            goldAccent = AmberLightAccent,
            auroraPrimary = colorScheme.primary,
            auroraSecondary = CallGreenLight,
            auroraTertiary = colorScheme.secondary,
            messageIconBlue = MatteMessageBlueLight,
            messageContainer = AlabasterCard,
            dialDisplaySurface = AlabasterSurface,
            dialKeySurface = AlabasterSurface,
            dialKeyPressedSurface = PhoneBlueContainerLight,
            dialSymbolKeySurface = AlabasterSurface,
            dialSymbolPressedSurface = PhoneBlueContainerLight,
            violetAccent = IndigoLightAccent,
            violetContainer = AlabasterCard,
            indigoAccent = IndigoLightAccent,
            tealAccent = CyanLightSecondary,
            modalScrim = AlabasterSolidScrim,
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
