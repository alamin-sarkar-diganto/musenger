package com.musenger.app

import androidx.compose.runtime.*

sealed interface Screen {
    data object Splash : Screen
    data object Onboarding : Screen
    data object Connect : Screen
    data object Home : Screen
    data object Feed : Screen
    data object Agents : Screen
    data object Settings : Screen
    data class Chat(val id: String, val highlight: Int? = null) : Screen
    data class GroupInfo(val id: String) : Screen
    data class GroupCall(val id: String) : Screen
    data object NewGroup : Screen
    data class AgentProfile(val id: String) : Screen
    data class EditIdentity(val id: String) : Screen
    data class AvatarPicker(val id: String) : Screen
    data object UserProfile : Screen
    data object Sessions : Screen
    data class SessionLogin(val id: String) : Screen
    data class GroupPicker(val id: String) : Screen
    data class Details(val messageId: Int) : Screen
    data class Thread(val rootId: Int) : Screen
    data object Search : Screen
    data class ConversationSearch(val id: String) : Screen
    data object Accounts : Screen
    data object Notifications : Screen
    data object Privacy : Screen
    data object Appearance : Screen
    data object Storage : Screen
}

data class Info(val title: String, val body: String)

/** One back stack, one snackbar, one dialog. */
object Nav {
    val stack = mutableStateListOf<Screen>(Screen.Splash)
    var toast by mutableStateOf<String?>(null)
    var dialog by mutableStateOf<Info?>(null)

    fun go(s: Screen) { if (stack.lastOrNull() != s) stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(s: Screen) { stack[stack.lastIndex] = s }
    fun reset(s: Screen) { stack.add(s); stack.removeRange(0, stack.lastIndex) }
    fun tab(s: Screen) { reset(Screen.Home); if (s != Screen.Home) stack.add(s) }
    fun snack(message: String) { toast = message }
    fun info(title: String, body: String) { dialog = Info(title, body) }
}
