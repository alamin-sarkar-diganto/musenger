package com.musenger.app.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF05080F)
    val Surface = Color(0xFF0B101C)
    val Card = Color(0xFF121A2A)
    val CardAlt = Color(0xFF101827)
    val Border = Color(0xFF1E2A3D)
    val Field = Color(0xFF121A2A)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFF8A9BB5)
    val Purple = Color(0xFF7B61FF)
    val Blue = Color(0xFF2E9BFF)
    val Mention = Color(0xFF9D8CFF)
    val MentionSoft = Color(0xFFC4B5FD)
    val Green = Color(0xFF2FBF71)
    val Amber = Color(0xFFF5A623)
    val Red = Color(0xFFFF5A5A)
    val BubbleOther = Color(0xFF16203A)
    val AccentGradient: Brush
        get() = Brush.linearGradient(listOf(Purple, Blue))
}
