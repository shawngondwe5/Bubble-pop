package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.GameTheme

val LocalGameTheme = staticCompositionLocalOf { GameTheme.FARM_MEADOW }

@Composable
fun BubblePopTheme(
    selectedTheme: GameTheme = GameTheme.FARM_MEADOW,
    content: @Composable () -> Unit
) {
    val dynamicScheme = lightColorScheme(
        primary = selectedTheme.primaryColor,
        onPrimary = Color.White,
        primaryContainer = selectedTheme.primaryLightColor,
        onPrimaryContainer = selectedTheme.primaryDarkColor,
        secondary = selectedTheme.accentColor,
        onSecondary = selectedTheme.frameDarkColor,
        secondaryContainer = selectedTheme.accentColor,
        onSecondaryContainer = selectedTheme.frameDarkColor,
        tertiary = selectedTheme.frameColor,
        onTertiary = Color.White,
        background = SurfaceCream,
        onBackground = TextDark,
        surface = Color.White,
        onSurface = TextDark
    )

    CompositionLocalProvider(LocalGameTheme provides selectedTheme) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            typography = GameTypography,
            content = content
        )
    }
}
