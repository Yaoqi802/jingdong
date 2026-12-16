package com.example.jdtakeouthelper.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val JdRed = Color(0xFFE1251B)
val JdRedLight = Color(0xFFFFECEA)
val JdGoldBg = Color(0xFFFFF4E0)
val JdGoldText = Color(0xFF8C5300)
val JdYellowTag = Color(0xFFFFD633)
val JdGreen = Color(0xFF1F7A5A)

private val JdColorScheme = lightColorScheme(
    primary = JdRed,
    onPrimary = Color.White,
    primaryContainer = JdRedLight,
    onPrimaryContainer = Color(0xFF5C0A06),
    secondary = JdGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5E7),
    onSecondaryContainer = Color(0xFF002116),
    background = Color(0xFFF5F6F8),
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
