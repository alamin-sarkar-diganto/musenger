package com.musenger.app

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.musenger.app.data.Persistence.init(this)
        com.musenger.app.data.ReplyEngine.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { MusengerTheme { Surface(color = Bg, contentColor = androidx.compose.ui.graphics.Color.White) { App() } } }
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
        Screen.NewGroup -> NewGroupScreen()
        is Screen.AgentProfile -> AgentProfileScreen(s.id)
        is Screen.EditIdentity -> EditIdentityScreen(s.id)
        is Screen.AvatarPicker -> AvatarPickerScreen(s.id)
        Screen.UserProfile -> UserProfileScreen()
        Screen.Sessions -> SessionsScreen()
        is Screen.SessionLogin -> SessionLoginScreen(s.id)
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
