package com.dtv.androidtv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val Background = Color(0xFF0D0F14)
private val SurfaceBg = Color(0xFF181C26)
private val Accent = Color(0xFFE94560)
private val OnBg = Color(0xFFF0F2F7)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DtvTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            secondary = Color(0xFF4ECDC4),
            background = Background,
            onBackground = OnBg,
            surface = SurfaceBg,
            onSurface = OnBg,
            border = Color(0xFF2B3242),
        ),
        content = content,
    )
}
