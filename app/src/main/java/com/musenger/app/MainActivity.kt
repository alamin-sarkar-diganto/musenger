package com.musenger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.musenger.app.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = C.Bg, surface = C.Surface,
                    primary = C.Purple, onBackground = C.Text, onSurface = C.Text,
                )
            ) {
                Surface(Modifier.fillMaxSize().background(C.Bg)) {
                    val nav = remember { Navigator() }
                    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
                    when (val s = nav.current) {
                        Screen.Splash -> SplashScreen(nav)
                        Screen.Onboarding -> OnboardingScreen(nav)
                        Screen.AccountConnection -> AccountConnectionScreen(nav)
                        Screen.Home -> HomeScreen(nav)
                        Screen.GroupChat -> GroupChatScreen(nav)
                        is Screen.DirectMessage -> DirectMessageScreen(nav, s.agentId)
                        Screen.NewGroup -> NewGroupScreen(nav)
                        Screen.GroupInfo -> GroupInfoScreen(nav)
                        Screen.Agents -> AgentsScreen(nav)
                        is Screen.AgentProfile -> AgentProfileScreen(nav, s.agentId)
                        is Screen.EditIdentity -> EditIdentityScreen(nav, s.agentId)
                        is Screen.AvatarPicker -> AvatarPickerScreen(nav, s.agentId)
                        Screen.UserProfile -> UserProfileScreen(nav)
                        Screen.AgentSessions -> AgentSessionsScreen(nav)
                        Screen.MentionHighlight -> MentionHighlightScreen(nav)
                        Screen.Activity -> ActivityScreen(nav)
                        Screen.MessageDetails -> MessageDetailsScreen(nav)
                        Screen.GlobalSearch -> GlobalSearchScreen(nav)
                        Screen.ConversationSearch -> ConversationSearchScreen(nav)
                        Screen.ReplyThread -> ReplyThreadScreen(nav)
                        Screen.Settings -> SettingsScreen(nav)
                        Screen.AccountManagement -> AccountManagementScreen(nav)
                        Screen.NotificationSettings -> NotificationSettingsScreen(nav)
                        Screen.PrivacySecurity -> PrivacySecurityScreen(nav)
                        Screen.AppearanceSettings -> AppearanceSettingsScreen(nav)
                        Screen.StorageManagement -> StorageManagementScreen(nav)
                    }
                }
            }
        }
    }
}
