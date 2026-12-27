package com.musenger.app.ui

/** All 27 screens. Single-activity navigation via a simple back stack. */
sealed class Screen {
    data object Splash : Screen()                 // 01
    data object Onboarding : Screen()             // 02
    data object AccountConnection : Screen()      // 03
    data object Home : Screen()                   // 04
    data object GroupChat : Screen()              // 05
    data class DirectMessage(val agentId: String) : Screen() // 06
    data object NewGroup : Screen()               // 07
    data object GroupInfo : Screen()              // 08
    data object Agents : Screen()                 // 09
    data class AgentProfile(val agentId: String) : Screen()  // 10
    data class EditIdentity(val agentId: String) : Screen()  // 11
    data class AvatarPicker(val agentId: String) : Screen()  // 12
    data object UserProfile : Screen()            // 13
    data object AgentSessions : Screen()          // 14
    // 15 Mention Autocomplete is the composer panel inside GroupChat.
    data object MentionHighlight : Screen()       // 16
    data object Activity : Screen()               // 17
    data object MessageDetails : Screen()         // 18
    data object GlobalSearch : Screen()           // 19
    data object ConversationSearch : Screen()     // 20
    data object ReplyThread : Screen()            // 21
    data object Settings : Screen()               // 22
    data object AccountManagement : Screen()      // 23
    data object NotificationSettings : Screen()   // 24
    data object PrivacySecurity : Screen()        // 25
    data object AppearanceSettings : Screen()     // 26
    data object StorageManagement : Screen()      // 27
}

class Navigator {
    val stack = androidx.compose.runtime.mutableStateListOf<Screen>(Screen.Splash)
    val current: Screen get() = stack.last()
    fun go(screen: Screen) { stack.add(screen) }
    fun replace(screen: Screen) { stack[stack.lastIndex] = screen }
    fun root(screen: Screen) { stack.clear(); stack.add(screen) }
    fun back(): Boolean {
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); return true }
        return false
    }
}
