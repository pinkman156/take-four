package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalTakeFourEdition = staticCompositionLocalOf { TakeFourEdition.BOOTLEG }

/** Hard-edged print aesthetic — zero rounded corners. */
val TakeFourShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

@Composable
fun TakeFourTheme(
    edition: TakeFourEdition = TakeFourEdition.BOOTLEG,
    forceDarkSystemBars: Boolean = edition.isDark,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (edition.isDark) {
        darkColorScheme(
            primary = edition.accent,
            onPrimary = edition.onAccent,
            secondary = edition.ink,
            onSecondary = edition.paper,
            background = edition.paper,
            onBackground = edition.ink,
            surface = edition.paper,
            onSurface = edition.ink,
            surfaceVariant = edition.surfaceAlt,
            onSurfaceVariant = edition.mutedInk,
            outline = edition.hairline,
            outlineVariant = edition.hairline,
        )
    } else {
        lightColorScheme(
            primary = edition.accent,
            onPrimary = edition.onAccent,
            secondary = edition.ink,
            onSecondary = edition.paper,
            background = edition.paper,
            onBackground = edition.ink,
            surface = edition.paper,
            onSurface = edition.ink,
            surfaceVariant = edition.surfaceAlt,
            onSurfaceVariant = edition.mutedInk,
            outline = edition.hairline,
            outlineVariant = edition.hairline,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !forceDarkSystemBars
                controller.isAppearanceLightNavigationBars = !forceDarkSystemBars
            }
        }
    }

    CompositionLocalProvider(LocalTakeFourEdition provides edition) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TakeFourTypography,
            shapes = TakeFourShapes,
            content = content,
        )
    }
}
