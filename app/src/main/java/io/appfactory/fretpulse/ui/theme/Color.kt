package io.appfactory.fretpulse.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Analog Atelier & Teenage-Engineering-Inspired Luthier Bench Palette

val LightPaperIvory = Color(0xFFF7F4EC)
val LightSurfaceLowest = Color(0xFFFFFFFF)
val LightSurfaceLow = Color(0xFFF1EDE2)
val LightSurfaceContainer = Color(0xFFEAE4D6)
val LightSurfaceHigh = Color(0xFFE2DAC9)
val LightSurfaceHighest = Color(0xFFD8CFBC)
val LightInk = Color(0xFF181715)
val LightInkVariant = Color(0xFF5A564E)
val LightOutline = Color(0xFF7A7467)
val LightOutlineVariant = Color(0xFFCFC7B5)

val LightPrimaryAmber = Color(0xFF9A4206) // >= 5.3:1 AA on #F1EDE2, #F7F4EC & White
val LightPrimaryContainer = Color(0xFFFDE6C4)
val LightOnPrimaryContainer = Color(0xFF3B1A02)
val LightSecondaryEmerald = Color(0xFF046C4E) // >= 5.2:1 AA on #F1EDE2 & #F7F4EC
val LightSecondaryContainer = Color(0xFFD1FAE5)
val LightOnSecondaryContainer = Color(0xFF022C22)
val LightTertiarySteel = Color(0xFF475569)
val LightErrorCrimson = Color(0xFFB91C1C)

val DarkMatteBakelite = Color(0xFF131417)
val DarkSurfaceLowest = Color(0xFF0C0D10)
val DarkSurfaceLow = Color(0xFF191B20)
val DarkSurfaceContainer = Color(0xFF20232A)
val DarkSurfaceHigh = Color(0xFF282C34)
val DarkSurfaceHighest = Color(0xFF323741)
val DarkInk = Color(0xFFF2EFE7)
val DarkInkVariant = Color(0xFFB3AEA1)
val DarkOutline = Color(0xFF8A8579)
val DarkOutlineVariant = Color(0xFF353943)

val DarkPrimaryAmber = Color(0xFFF59E0B)
val DarkOnPrimary = Color(0xFF1C1202)
val DarkPrimaryContainer = Color(0xFF4A2B04)
val DarkOnPrimaryContainer = Color(0xFFFDE68A)
val DarkSecondaryEmerald = Color(0xFF34D399)
val DarkOnSecondary = Color(0xFF022C22)
val DarkSecondaryContainer = Color(0xFF064E3B)
val DarkOnSecondaryContainer = Color(0xFFA7F3D0)
val DarkTertiarySteel = Color(0xFF94A3B8)
val DarkErrorCrimson = Color(0xFFF87171)
val DarkOnError = Color(0xFF450A0A)

val LightColorScheme =
    lightColorScheme(
        primary = LightPrimaryAmber,
        onPrimary = Color.White,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        secondary = LightSecondaryEmerald,
        onSecondary = Color.White,
        secondaryContainer = LightSecondaryContainer,
        onSecondaryContainer = LightOnSecondaryContainer,
        tertiary = LightTertiarySteel,
        onTertiary = Color.White,
        background = LightPaperIvory,
        onBackground = LightInk,
        surface = LightPaperIvory,
        onSurface = LightInk,
        surfaceVariant = LightSurfaceContainer,
        onSurfaceVariant = LightInkVariant,
        surfaceContainerLowest = LightSurfaceLowest,
        surfaceContainerLow = LightSurfaceLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceHigh,
        surfaceContainerHighest = LightSurfaceHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightErrorCrimson,
        onError = Color.White,
    )

val DarkColorScheme =
    darkColorScheme(
        primary = DarkPrimaryAmber,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = DarkSecondaryEmerald,
        onSecondary = DarkOnSecondary,
        secondaryContainer = DarkSecondaryContainer,
        onSecondaryContainer = DarkOnSecondaryContainer,
        tertiary = DarkTertiarySteel,
        onTertiary = Color(0xFF0F172A),
        background = DarkMatteBakelite,
        onBackground = DarkInk,
        surface = DarkMatteBakelite,
        onSurface = DarkInk,
        surfaceVariant = DarkSurfaceContainer,
        onSurfaceVariant = DarkInkVariant,
        surfaceContainerLowest = DarkSurfaceLowest,
        surfaceContainerLow = DarkSurfaceLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceHigh,
        surfaceContainerHighest = DarkSurfaceHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkErrorCrimson,
        onError = DarkOnError,
    )

@Immutable
data class LuthierTokens(
    val oscilloscopeAmber: Color,
    val signalEmerald: Color,
    val sharpCrimson: Color,
    val textAmber: Color,
    val textEmerald: Color,
    val textCrimson: Color,
    val brassMarker: Color,
    val dialTrack: Color,
    val gridHairline: Color,
    val waveformIdle: Color,
    val isDark: Boolean,
)

val LightLuthierTokens =
    LuthierTokens(
        oscilloscopeAmber = Color(0xFFD97706),
        signalEmerald = Color(0xFF059669),
        sharpCrimson = Color(0xFFDC2626),
        textAmber = Color(0xFF9A4206),
        textEmerald = Color(0xFF046C4E),
        textCrimson = Color(0xFFB91C1C),
        brassMarker = Color(0xFF9A4206),
        dialTrack = Color(0xFFD8CFBC),
        gridHairline = Color(0xFFCFC7B5),
        waveformIdle = Color(0xFFA8A08F),
        isDark = false,
    )

val DarkLuthierTokens =
    LuthierTokens(
        oscilloscopeAmber = Color(0xFFF59E0B),
        signalEmerald = Color(0xFF10B981),
        sharpCrimson = Color(0xFFF87171),
        textAmber = Color(0xFFF59E0B),
        textEmerald = Color(0xFF34D399),
        textCrimson = Color(0xFFF87171),
        brassMarker = Color(0xFFFBBF24),
        dialTrack = Color(0xFF282C34),
        gridHairline = Color(0xFF353943),
        waveformIdle = Color(0xFF5D6370),
        isDark = true,
    )

val LocalLuthierTokens = staticCompositionLocalOf { LightLuthierTokens }
