package com.example.jdtakeouthelper.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JdColorScheme = lightColorScheme(
    primary = Color(0xFFD92B2B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF1F6F5B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F4E8),
    onSecondaryContainer = Color(0xFF002018),
    background = Color(0xFFF7F7F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFF0F1F5)
)

@Composable
fun JdTakeoutHelperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JdColorScheme,
        content = content
    )
}
