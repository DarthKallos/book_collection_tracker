package com.example.shelfie.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF7A4E2D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC4),
    onPrimaryContainer = Color(0xFF2E1500),
    secondary = Color(0xFF715A48),
    secondaryContainer = Color(0xFFFCDDC6),
    background = Color(0xFFFFF8F3),
    surface = Color(0xFFFFF8F3),
    surfaceVariant = Color(0xFFF3DFD2),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF0BB8E),
    onPrimary = Color(0xFF482808),
    primaryContainer = Color(0xFF623D1D),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFE0C1AB),
    secondaryContainer = Color(0xFF584232),
    background = Color(0xFF1A120D),
    surface = Color(0xFF1A120D),
    surfaceVariant = Color(0xFF52443B),
)

@Composable
fun ShelfieTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content,
    )
}
