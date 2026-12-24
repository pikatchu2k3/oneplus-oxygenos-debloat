package io.github.pikatchu2k3.oneplusdebloat.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private val Light = lightColorScheme(
    primary = Color(0xFF006B5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9FF2E0),
    onPrimaryContainer = Color(0xFF00201B),
    inversePrimary = Color(0xFF83D5C5),
    secondary = Color(0xFF4A635D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E0),
    onSecondaryContainer = Color(0xFF05201B),
    tertiary = Color(0xFF446179),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCAE6FF),
    onTertiaryContainer = Color(0xFF001E31),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF7),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FBF7),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E0),
    onSurfaceVariant = Color(0xFF3F4945),
    surfaceTint = Color(0xFF006B5E),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EE),
    outline = Color(0xFF6F7975),
    outlineVariant = Color(0xFFBEC9C4),
    // Dialogs, sheets and the navigation bar sit on these; unset they fall back to Material's purple.
    surfaceBright = Color(0xFFF5FBF7),
    surfaceDim = Color(0xFFD5DBD8),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEFF5F1),
    surfaceContainer = Color(0xFFE9EFEC),
    surfaceContainerHigh = Color(0xFFE3EAE6),
    surfaceContainerHighest = Color(0xFFDEE4E0),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF83D5C5),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = Color(0xFF9FF2E0),
    inversePrimary = Color(0xFF006B5E),
    secondary = Color(0xFFB1CCC4),
    onSecondary = Color(0xFF1C352F),
    secondaryContainer = Color(0xFF334B45),
    onSecondaryContainer = Color(0xFFCCE8E0),
    tertiary = Color(0xFFABCAE5),
    onTertiary = Color(0xFF123349),
    tertiaryContainer = Color(0xFF2C4960),
    onTertiaryContainer = Color(0xFFCAE6FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1513),
    onBackground = Color(0xFFDEE4E0),
    surface = Color(0xFF0E1513),
    onSurface = Color(0xFFDEE4E0),
    surfaceVariant = Color(0xFF3F4945),
    onSurfaceVariant = Color(0xFFBEC9C4),
    surfaceTint = Color(0xFF83D5C5),
    inverseSurface = Color(0xFFDEE4E0),
    inverseOnSurface = Color(0xFF2B3230),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4945),
    surfaceBright = Color(0xFF343B38),
    surfaceDim = Color(0xFF0E1513),
    surfaceContainerLowest = Color(0xFF090F0E),
    surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B211F),
    surfaceContainerHigh = Color(0xFF252B29),
    surfaceContainerHighest = Color(0xFF303634),
)

/** Extra colours for the package states; Material has no "success" or "warning" role. */
data class StateColors(val ok: Color, val onOk: Color, val warn: Color, val onWarn: Color)

val LocalStateColors = staticCompositionLocalOf {
    StateColors(Color(0xFFBEEBC8), Color(0xFF0B3D1C), Color(0xFFFFE08A), Color(0xFF4A3800))
}

val LocalTxt = staticCompositionLocalOf<Txt> { En }

@Composable
fun CleanupTheme(
    dark: Boolean = isSystemInDarkTheme(),
    german: Boolean = Locale.getDefault().language == "de",
    dynamic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dark -> Dark
        else -> Light
    }
    val stateColors = if (dark) {
        StateColors(Color(0xFF1F5130), Color(0xFFBEEBC8), Color(0xFF5C4700), Color(0xFFFFE08A))
    } else {
        StateColors(Color(0xFFBEEBC8), Color(0xFF0B3D1C), Color(0xFFFFE08A), Color(0xFF4A3800))
    }
    CompositionLocalProvider(
        LocalTxt provides (if (german) De else En),
        LocalStateColors provides stateColors,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
