package com.pulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PulseColors = darkColorScheme(primary = PulsePrimary, background = PulseBackground, surface = PulseSurface)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PulseColors, content = content)
}
