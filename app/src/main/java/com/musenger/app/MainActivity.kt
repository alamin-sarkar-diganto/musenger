package com.musenger.app

import android.app.Activity
import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.musenger.app.data.AppPrefs
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.musenger.app.ui.screens.*
import com.musenger.app.ui.theme.*

private const val LOCK_GRACE_MS = 30_000L

/** Process-wide, so rotation does not ask again. */
private object Lock {
    var locked by mutableStateOf(true)
    var prompting = false
    var leftAt = 0L
}

class MainActivity : ComponentActivity() {
    private val unlock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        Lock.prompting = false
        if (it.resultCode == Activity.RESULT_OK) Lock.locked = false
    }

    private fun askUnlock() {
        if (Lock.prompting) return
        val km = getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val intent = km?.createConfirmDeviceCredentialIntent("Musenger", "Unlock")
        if (km == null || !km.isDeviceSecure || intent == null) { Lock.locked = false; return }
        Lock.prompting = true
        unlock.launch(intent)
    }

    override fun onStart() {
        super.onStart()
        com.musenger.app.data.Notify.foreground = true
        if (!AppPrefs.appLock) { Lock.locked = false; return }
        if (Lock.leftAt > 0 && SystemClock.elapsedRealtime() - Lock.leftAt > LOCK_GRACE_MS) Lock.locked = true
        Lock.leftAt = 0
        if (Lock.locked) askUnlock()
    }

    override fun onStop() {
        super.onStop()
        com.musenger.app.data.Notify.foreground = false
        // v0.4.3: minimized != paused. Keep session pages awake and the
        // foreground service up so queued sends/replies still go out.
        com.musenger.app.data.ReplyEngine.keepSessionsAwake()
        com.musenger.app.data.KeepAlive.ensure()
        if (!isChangingConfigurations && !Lock.locked) Lock.leftAt = SystemClock.elapsedRealtime()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashCapture()
        AppPrefs.init(this)
        com.musenger.app.data.Notify.init(this)
        com.musenger.app.data.Persistence.init(this)
        com.musenger.app.data.ReplyEngine.init(this)
        com.musenger.app.data.GuestHost.init(this)
        enableEdgeToEdge()
        preferHighRefresh()
        setContent {
            MusengerTheme {
                val light = isLight
                // Only when it actually changes, not on every recomposition.
                LaunchedEffect(light, AppPrefs.appLock) {
                    val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    else SystemBarStyle.dark(Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    // Hides chat content from screenshots and the recent-apps preview.
                    if (AppPrefs.appLock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * AppPrefs.fontScale)) {
                    Surface(color = Bg, contentColor = Fg) {
                        if (AppPrefs.appLock && Lock.locked) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = { askUnlock() }) { Text("Musenger locked · Unlock", color = Mention) }
                            }
                        } else App()
                    }
                }
            }
        }
        com.musenger.app.data.ReplyEngine.attach(findViewById(android.R.id.content))
    }

    /** Save last crash; show it once on next launch so one screenshot explains it. */
    private fun installCrashCapture() {
        val file = java.io.File(filesDir, "last_crash.txt")
        runCatching {
            if (file.exists()) {
                val text = file.readText().take(1500)
                file.delete()
                if (text.isNotBlank()) Nav.info("Last crash", text)
            }
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                file.writeText(
                    "Musenger crashed\n" + error.javaClass.name + ": " + (error.message ?: "") +
                        "\n" + error.stackTrace.take(12).joinToString("\n") { "at $it" },
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Asks for the panel's fastest mode at the current resolution. The system may refuse. */
    private fun preferHighRefresh() {
        @Suppress("DEPRECATION")
        val display = windowManager.defaultDisplay ?: return
        val now = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    override fun onDestroy() {
        com.musenger.app.data.ReplyEngine.detach(findViewById(android.R.id.content))
        super.onDestroy()
    }
}

@Composable
private fun App() {
    val snackbar = remember { SnackbarHostState() }
    val holder = rememberSaveableStateHolder()
    BackHandler(enabled = Nav.stack.size > 1) { Nav.back() }
    LaunchedEffect(Nav.toast) {
        val text = Nav.toast ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        Nav.toast = null
    }
    Box(Modifier.fillMaxSize().background(Surface1).safeDrawingPadding()) {
        val screen = Nav.stack.last()
        holder.SaveableStateProvider("${Nav.stack.size}:$screen") { Route(screen) }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }
    Nav.dialog?.let { d ->
        AlertDialog(
            onDismissRequest = { Nav.dialog = null },
            confirmButton = { TextButton(onClick = { Nav.dialog = null }) { Text("OK", color = Mention) } },
            title = { Text(d.title) },
            text = { Text(d.body, color = Muted) },
            containerColor = Card1,
        )
    }
}

@Composable
private fun Route(s: Screen) {
    when (s) {
        Screen.Splash -> SplashScreen()
        Screen.Onboarding -> OnboardingScreen()
        Screen.Connect -> ConnectScreen()
        Screen.Home -> HomeScreen()
        Screen.Feed -> FeedScreen()
        Screen.Agents -> AgentsScreen()
        Screen.Settings -> SettingsScreen()
        is Screen.Chat -> ChatScreen(s.id, s.highlight)
        is Screen.GroupInfo -> GroupInfoScreen(s.id)
        is Screen.GroupCall -> GroupCallScreen(s.id)
        Screen.NewGroup -> NewGroupScreen()
        is Screen.AgentProfile -> AgentProfileScreen(s.id)
        is Screen.EditIdentity -> EditIdentityScreen(s.id)
        is Screen.AvatarPicker -> AvatarPickerScreen(s.id)
        Screen.UserProfile -> UserProfileScreen()
        Screen.Sessions -> SessionsScreen()
        is Screen.SessionLogin -> SessionLoginScreen(s.id)
        is Screen.GroupPicker -> GroupPickerScreen(s.id)
        is Screen.Details -> DetailsScreen(s.messageId)
        is Screen.Thread -> ThreadScreen(s.rootId)
        Screen.Search -> GlobalSearchScreen()
        is Screen.ConversationSearch -> ConversationSearchScreen(s.id)
        Screen.Accounts -> AccountsScreen()
        Screen.Notifications -> NotificationsScreen()
        Screen.Privacy -> PrivacyScreen()
        Screen.Appearance -> AppearanceScreen()
        Screen.Storage -> StorageScreen()
    }
}
