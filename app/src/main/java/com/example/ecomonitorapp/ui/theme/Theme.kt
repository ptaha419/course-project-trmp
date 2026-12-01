package com.example.ecomonitorapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = GreenOnPrimary,
    primaryContainer = GreenPrimaryContainer,
    onPrimaryContainer = GreenOnPrimaryContainer,
    secondary = GreenSecondary,
    secondaryContainer = GreenSecondaryContainer,
    onSecondaryContainer = GreenOnSecondaryContainer,
    tertiary = GreenTertiary,
    tertiaryContainer = GreenTertiaryContainer,
    onTertiaryContainer = GreenOnTertiaryContainer,
    background = GreenBackground,
    onBackground = Color(0xFF181D18),
    surface = GreenSurface,
    onSurface = Color(0xFF181D18),
    surfaceVariant = GreenSurfaceVariant,
    onSurfaceVariant = GreenOnSurfaceVariant,

    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8EF),
    surfaceContainer = Color(0xFFF1F2E8),
    surfaceContainerHigh = Color(0xFFEAECE2),
    surfaceContainerHighest = Color(0xFFE4E6DC),
    surfaceDim = Color(0xFFDCDFD0),
    surfaceBright = Color(0xFFFDFDF4),

    outline = Color(0xFF757C6E),
    outlineVariant = Color(0xFFC5C8B9),

    inverseSurface = Color(0xFF30322B),
    inverseOnSurface = Color(0xFFF2F1E9),
    inversePrimary = Color(0xFF9DD66A),

    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF81D99A),
    onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF005229),
    onPrimaryContainer = GreenPrimaryContainer,
    secondary = Color(0xFFB6CCBA),
    secondaryContainer = Color(0xFF354B3C),
    tertiary = Color(0xFFA3CDD9),
    background = Color(0xFF101510),
    surface = Color(0xFF101510),

    surfaceContainerLowest = Color(0xFF0F120B),
    surfaceContainerLow = Color(0xFF1C1F16),
    surfaceContainer = Color(0xFF20231A),
    surfaceContainerHigh = Color(0xFF2B2E24),
    surfaceContainerHighest = Color(0xFF36392E),
    surfaceDim = Color(0xFF141710),
    surfaceBright = Color(0xFF3B3E33),

    outline = Color(0xFF8F9789),
    outlineVariant = Color(0xFF454A3C),

    inverseSurface = Color(0xFFE2E3D9),
    inverseOnSurface = Color(0xFF30322B),
    inversePrimary = Color(0xFF5C9E31),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun EcoMonitorAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

//private val DarkColorScheme = darkColorScheme(
//    primary = Purple80,
//    secondary = PurpleGrey80,
//    tertiary = Pink80
//)
//
//private val LightColorScheme = lightColorScheme(
//    primary = Purple40,
//    secondary = PurpleGrey40,
//    tertiary = Pink40
//
//    /* Other default colors to override
//    background = Color(0xFFFFFBFE),
//    surface = Color(0xFFFFFBFE),
//    onPrimary = Color.White,
//    onSecondary = Color.White,
//    onTertiary = Color.White,
//    onBackground = Color(0xFF1C1B1F),
//    onSurface = Color(0xFF1C1B1F),
//    */
//)

//@Composable
//fun EcoMonitorAppTheme(
//    darkTheme: Boolean = isSystemInDarkTheme(),
//    // Dynamic color is available on Android 12+
//    dynamicColor: Boolean = true,
//    content: @Composable () -> Unit
//) {
//    val colorScheme = when {
//        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
//            val context = LocalContext.current
//            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
//        }
//
//        darkTheme -> DarkColorScheme
//        else -> LightColorScheme
//    }
//
//    MaterialTheme(
//        colorScheme = colorScheme,
//        typography = Typography,
//        content = content
//    )
//}