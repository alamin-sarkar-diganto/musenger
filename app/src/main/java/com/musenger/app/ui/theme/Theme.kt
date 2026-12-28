package com.musenger.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.musenger.app.data.AppPrefs

private var systemDark by mutableStateOf(true)
val isLight: Boolean get() = AppPrefs.theme == 1 || (AppPrefs.theme == 2 && !systemDark)

private fun pick(dark: Long, light: Long) = Color(if (isLight) light else dark)

/** Selectable accents: main color and its brighter highlight. */
val Accents = listOf(
    Color(0xFF1677FF) to Color(0xFF5EA8FF),
    Color(0xFF7B61FF) to Color(0xFF9D8CFF),
    Color(0xFF12A594) to Color(0xFF35D9C6),
    Color(0xFFB4490A) to Color(0xFFF08A4B),
    Color(0xFFB4236C) to Color(0xFFF06BAA),
    Color(0xFF475569) to Color(0xFF94A3B8),
)
private val accentPair get() = Accents.getOrElse(AppPrefs.accent) { Accents[0] }

val Fg: Color get() = pick(0xFFFFFFFF, 0xFF0F172A)
val Bg: Color get() = pick(0xFF060A13, 0xFFF4F6FB)
val Surface1: Color get() = pick(0xFF0A111F, 0xFFFFFFFF)
val Card1: Color get() = pick(0xFF101A2C, 0xFFEEF1F8)
val Card2: Color get() = pick(0xFF16233A, 0xFFE2E7F3)
val Line: Color get() = pick(0xFF22314C, 0xFFCFD6E6)
val Muted: Color get() = pick(0xFF93A5C0, 0xFF52617A)
val Purple: Color get() = accentPair.first
val Mention: Color get() = if (isLight) accentPair.first else accentPair.second
val Blue = Color(0xFF1677FF)
val Good: Color get() = pick(0xFF3DDC84, 0xFF0F7A43)
val Warn: Color get() = pick(0xFFF5B041, 0xFF9A6200)
val Bad: Color get() = pick(0xFFFF6B6B, 0xFFC22D2D)
val NoteBg: Color get() = pick(0xFF12233F, 0xFFECE9FF)
val NoteText: Color get() = pick(0xFFCFE4FF, 0xFF312A6B)
val Teal = Color(0xFF0B6E8F)
private var accentCache: Pair<Int, Brush>? = null
val Accent: Brush get() {
    val key = AppPrefs.accent * 2 + if (isLight) 1 else 0
    accentCache?.let { if (it.first == key) return it.second }
    val brush = Brush.linearGradient(listOf(Purple, lerp(Purple, Blue, 0.55f)), start = Offset.Zero, end = Offset.Infinite)
    accentCache = key to brush
    return brush
}

@Composable
fun MusengerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    SideEffect { systemDark = dark }
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = Purple, secondary = Blue, background = Bg, surface = Surface1,
            onPrimary = Color.White, onBackground = Fg, onSurface = Fg,
            surfaceVariant = Card1, onSurfaceVariant = Muted, outline = Line,
        ),
        content = content,
    )
}

/** Thin line wallpapers, drawn once per size and cached. */
enum class Pattern { NONE, DOTS, DIAGONAL, GRID, WAVES, CROSSES }

fun Modifier.wallpaper(theme: GroupTheme): Modifier = background(theme.background).drawWithCache {
    val ink = theme.accent.copy(alpha = 0.07f)
    val step = 30.dp.toPx()
    val path = Path()
    val cols = (size.width / step).toInt() + 2
    val rows = (size.height / step).toInt() + 2
    when (theme.pattern) {
        Pattern.NONE -> Unit
        Pattern.DOTS -> for (x in 0 until cols) for (y in 0 until rows) {
            val cx = x * step + if (y % 2 == 0) 0f else step / 2
            path.addOval(Rect(Offset(cx, y * step), 1.4.dp.toPx()))
        }
        Pattern.DIAGONAL -> {
            var x = -size.height
            while (x < size.width) { path.moveTo(x, size.height); path.lineTo(x + size.height, 0f); x += step }
        }
        Pattern.GRID -> {
            for (x in 0 until cols) { path.moveTo(x * step, 0f); path.lineTo(x * step, size.height) }
            for (y in 0 until rows) { path.moveTo(0f, y * step); path.lineTo(size.width, y * step) }
        }
        Pattern.WAVES -> for (y in 0 until rows) {
            path.moveTo(0f, y * step)
            for (x in 0 until cols) path.relativeQuadraticTo(step / 2, if (x % 2 == 0) -step / 4 else step / 4, step, 0f)
        }
        Pattern.CROSSES -> for (x in 0 until cols) for (y in 0 until rows) {
            val cx = x * step * 1.3f
            val cy = y * step * 1.3f
            val r = 3.dp.toPx()
            path.moveTo(cx - r, cy); path.lineTo(cx + r, cy); path.moveTo(cx, cy - r); path.lineTo(cx, cy + r)
        }
    }
    val dots = theme.pattern == Pattern.DOTS
    val stroke = Stroke(1.dp.toPx())
    onDrawBehind {
        if (dots) drawPath(path, ink.copy(alpha = 0.14f)) else drawPath(path, ink, style = stroke)
    }
}

/** Per-group theme: background, own-bubble fill, accent, incoming bubble, wallpaper. */
class GroupTheme(
    val id: String, val name: String,
    private val bgTop: Color, private val bgBottom: Color,
    val ownA: Color, val ownB: Color,
    private val tint: Color, private val bubble: Color,
    val pattern: Pattern = Pattern.NONE,
) {
    private fun soften(c: Color, amount: Float) = if (isLight) lerp(c, Color.White, amount) else c
    val accent: Color get() = if (isLight) lerp(tint, Color.Black, 0.4f) else tint
    val incoming: Color get() = soften(bubble, 0.86f)
    private var bgCache: Pair<Boolean, Brush>? = null
    private var ownCache: Brush? = null
    val background: Brush get() {
        bgCache?.let { if (it.first == isLight) return it.second }
        val brush = Brush.verticalGradient(listOf(soften(bgTop, 0.95f), soften(bgBottom, 0.9f)))
        bgCache = isLight to brush
        return brush
    }
    val ownBubble: Brush get() = ownCache
        ?: Brush.linearGradient(listOf(ownA, lerp(ownA, ownB, 0.35f)), start = Offset.Zero, end = Offset.Infinite).also { ownCache = it }
}

private var groupThemesCache: Pair<Int, List<GroupTheme>>? = null
val GroupThemes: List<GroupTheme> get() {
    val key = AppPrefs.accent
    groupThemesCache?.let { if (it.first == key) return it.second }
    val built = listOf(
    GroupTheme("midnight", "Midnight", Color(0xFF05080F), Color(0xFF0B101C), Purple, Blue, accentPair.second, Color(0xFF16233A)),
    GroupTheme("ocean", "Ocean", Color(0xFF03141F), Color(0xFF06283D), Color(0xFF0E7C86), Color(0xFF2E9BFF), Color(0xFF5FD4E8), Color(0xFF0D2B3D)),
    GroupTheme("forest", "Forest", Color(0xFF07150D), Color(0xFF0E2A18), Color(0xFF1F8A4C), Color(0xFF57C785), Color(0xFF8FE3B0), Color(0xFF16301F)),
    GroupTheme("sunset", "Sunset", Color(0xFF1D0B12), Color(0xFF33131C), Color(0xFFE05252), Color(0xFFF59E42), Color(0xFFFFB37A), Color(0xFF38202A)),
    GroupTheme("sakura", "Sakura", Color(0xFF1B0E1E), Color(0xFF2E1533), Color(0xFFD94F8E), Color(0xFF9D6BFF), Color(0xFFF2A7C3), Color(0xFF35203D)),
    GroupTheme("gold", "Gold", Color(0xFF171106), Color(0xFF2A1E08), Color(0xFFB8860B), Color(0xFFE3B341), Color(0xFFF0D48A), Color(0xFF332812)),
    GroupTheme("mono", "Mono", Color(0xFF0A0A0B), Color(0xFF161618), Color(0xFF3A3A3E), Color(0xFF5A5A60), Color(0xFFECECEC), Color(0xFF222224)),
    GroupTheme("crimson", "Crimson", Color(0xFF160608), Color(0xFF2B0B10), Color(0xFFB91C2E), Color(0xFFE0455A), Color(0xFFFF9AA6), Color(0xFF33161C)),
    GroupTheme("indigo", "Indigo", Color(0xFF080A1C), Color(0xFF0E1230), Color(0xFF3F51D8), Color(0xFF6272F0), Color(0xFFAAB4FF), Color(0xFF181D42), Pattern.DOTS),
    GroupTheme("tide", "Tide", Color(0xFF041218), Color(0xFF071C26), Color(0xFF0B7285), Color(0xFF1098AD), Color(0xFF66D9E8), Color(0xFF0E2A35), Pattern.WAVES),
    GroupTheme("graphite", "Graphite", Color(0xFF0C0E12), Color(0xFF12151B), Color(0xFF2F5BD0), Color(0xFF4C7BF0), Color(0xFF9DB7FF), Color(0xFF1D222C), Pattern.GRID),
    GroupTheme("ember", "Ember", Color(0xFF140A06), Color(0xFF20100A), Color(0xFFC2521C), Color(0xFFE8702A), Color(0xFFFFB088), Color(0xFF2E1B13), Pattern.DIAGONAL),
    GroupTheme("jade", "Jade", Color(0xFF05130F), Color(0xFF081D17), Color(0xFF0F7B62), Color(0xFF14A085), Color(0xFF7EE2C8), Color(0xFF102C24), Pattern.CROSSES),
    GroupTheme("plum", "Plum", Color(0xFF110817), Color(0xFF1B0D24), Color(0xFF7B2F8E), Color(0xFF9C45B0), Color(0xFFE2A9F0), Color(0xFF291633), Pattern.DOTS),
    )
    groupThemesCache = key to built
    return built
}

fun groupTheme(id: String): GroupTheme = GroupThemes.firstOrNull { it.id == id } ?: GroupThemes[0]
