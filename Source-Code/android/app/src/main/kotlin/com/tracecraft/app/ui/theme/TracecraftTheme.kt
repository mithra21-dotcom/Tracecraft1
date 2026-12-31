package com.tracecraft.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun TracecraftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF176B58),
            secondary = Color(0xFF467C6D),
            background = Color(0xFFF7F8F5),
            surface = Color(0xFFF7F8F5),
        ),
        content = content,
    )
}
