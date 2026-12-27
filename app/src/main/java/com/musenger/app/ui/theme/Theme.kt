package com.musenger.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF05080F)
val Surface1 = Color(0xFF0B101C)
val Card1 = Color(0xFF121A2A)
val Card2 = Color(0xFF17213A)
val Line = Color(0xFF1E2A3D)
val Muted = Color(0xFF8A9BB5)
val Mention = Color(0xFF9D8CFF)
val Purple = Color(0xFF7B61FF)
val Blue = Color(0xFF2E9BFF)
val Good = Color(0xFF3DDC84)
val Warn = Color(0xFFF5B041)
val Bad = Color(0xFFFF6B6B)
val NoteBg = Color(0xFF1A1A3A)
val Teal = Color(0xFF0B6E8F)
val Accent = Brush.linearGradient(listOf(Purple, Blue), start = Offset.Zero, end = Offset.Infinite)

@Composable
fun MusengerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple, secondary = Blue, background = Bg, surface = Surface1,
            onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White,
            surfaceVariant = Card1, onSurfaceVariant = Muted, outline = Line,
        ),
        content = content,
    )
}
