package com.musenger.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*

/** User settings. Compose state, written through to SharedPreferences. */
object AppPrefs {
    private var p: SharedPreferences? = null

    private var themeState by mutableStateOf(0) // 0 dark, 1 light, 2 system
    private var accentState by mutableStateOf(0)
    private var fontState by mutableStateOf(1f)
    private var compactState by mutableStateOf(false)
    private var lockState by mutableStateOf(false)
    private var previewState by mutableStateOf(0) // 0 name+text, 1 name, 2 hidden
    private var groupState by mutableStateOf(true)
    private var directState by mutableStateOf(true)
    private var mentionState by mutableStateOf(true)

    fun init(context: Context) {
        val s = context.applicationContext.getSharedPreferences("musenger_prefs", Context.MODE_PRIVATE)
        p = s
        themeState = s.getInt("theme", 0)
        accentState = s.getInt("accent", 0)
        fontState = s.getFloat("font", 1f)
        compactState = s.getBoolean("compact", false)
        lockState = s.getBoolean("app_lock", false)
        previewState = s.getInt("preview", 0)
        groupState = s.getBoolean("notify_group", true)
        directState = s.getBoolean("notify_direct", true)
        mentionState = s.getBoolean("notify_mention", true)
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        p?.edit()?.apply { block(); apply() }
    }

    var theme: Int get() = themeState; set(v) { themeState = v; edit { putInt("theme", v) } }
    var accent: Int get() = accentState; set(v) { accentState = v; edit { putInt("accent", v) } }
    var fontScale: Float get() = fontState; set(v) { fontState = v; edit { putFloat("font", v) } }
    var compact: Boolean get() = compactState; set(v) { compactState = v; edit { putBoolean("compact", v) } }
    var appLock: Boolean get() = lockState; set(v) { lockState = v; edit { putBoolean("app_lock", v) } }
    var preview: Int get() = previewState; set(v) { previewState = v; edit { putInt("preview", v) } }
    var notifyGroup: Boolean get() = groupState; set(v) { groupState = v; edit { putBoolean("notify_group", v) } }
    var notifyDirect: Boolean get() = directState; set(v) { directState = v; edit { putBoolean("notify_direct", v) } }
    var notifyMentions: Boolean get() = mentionState; set(v) { mentionState = v; edit { putBoolean("notify_mention", v) } }
}
