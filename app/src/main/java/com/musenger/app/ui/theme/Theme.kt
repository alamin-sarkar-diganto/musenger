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

/** Per-group theme: background gradient, own-bubble gradient, accent, incoming bubble. */
data class GroupTheme(
    val id: String, val name: String,
    val bgTop: Color, val bgBottom: Color,
    val ownA: Color, val ownB: Color,
    val accent: Color, val incoming: Color,
) {
    val background: Brush get() = Brush.verticalGradient(listOf(bgTop, bgBottom))
    val ownBubble: Brush get() = Brush.linearGradient(listOf(ownA, ownB), start = Offset.Zero, end = Offset.Infinite)
}

val GroupThemes = listOf(
    GroupTheme("midnight", "Midnight", Color(0xFF05080F), Color(0xFF0B101C), Purple, Blue, Mention, Card2),
    GroupTheme("ocean", "Ocean", Color(0xFF03141F), Color(0xFF06283D), Color(0xFF0E7C86), Color(0xFF2E9BFF), Color(0xFF5FD4E8), Color(0xFF0D2B3D)),
    GroupTheme("forest", "Forest", Color(0xFF07150D), Color(0xFF0E2A18), Color(0xFF1F8A4C), Color(0xFF57C785), Color(0xFF8FE3B0), Color(0xFF16301F)),
    GroupTheme("sunset", "Sunset", Color(0xFF1D0B12), Color(0xFF33131C), Color(0xFFE05252), Color(0xFFF59E42), Color(0xFFFFB37A), Color(0xFF38202A)),
    GroupTheme("sakura", "Sakura", Color(0xFF1B0E1E), Color(0xFF2E1533), Color(0xFFD94F8E), Color(0xFF9D6BFF), Color(0xFFF2A7C3), Color(0xFF35203D)),
    GroupTheme("gold", "Gold", Color(0xFF171106), Color(0xFF2A1E08), Color(0xFFB8860B), Color(0xFFE3B341), Color(0xFFF0D48A), Color(0xFF332812)),
    GroupTheme("mono", "Mono", Color(0xFF0A0A0B), Color(0xFF161618), Color(0xFF3A3A3E), Color(0xFF5A5A60), Color(0xFFECECEC), Color(0xFF222224)),
    GroupTheme("crimson", "Crimson", Color(0xFF160608), Color(0xFF2B0B10), Color(0xFFB91C2E), Color(0xFFE0455A), Color(0xFFFF9AA6), Color(0xFF33161C)),
)

fun groupTheme(id: String): GroupTheme = GroupThemes.firstOrNull { it.id == id } ?: GroupThemes[0]
