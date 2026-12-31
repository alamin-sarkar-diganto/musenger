package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.R
import com.musenger.app.data.*
import com.musenger.app.model.Conversation
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

fun titleOf(c: Conversation): String = if (c.isGroup) c.title else Store.identity(c.memberIds.first { it != ME }).name

private fun previewOf(c: Conversation): String {
    val who = c.previewSenderId?.let { Store.identity(it).name + ": " } ?: ""
    return who + Store.plain(c.preview)
}

@Composable
fun HomeScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var menuFor by remember { mutableStateOf<Conversation?>(null) }
    var confirmDelete by remember { mutableStateOf<Conversation?>(null) }
    val list = Store.conversations.filter {
        (tab == 0 || (tab == 1 && it.isGroup) || (tab == 2 && !it.isGroup)) &&
            (titleOf(it).contains(query, true) || previewOf(it).contains(query, true))
    }.sortedByDescending { it.pinned }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Text("Musenger", fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, modifier = Modifier.weight(1f))
            IconAction(Icons.Outlined.Search, "Search") { Nav.go(Screen.Search) }
            SmallAdd { Nav.go(Screen.NewGroup) }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(query, { query = it }, "Search chats, groups, agents", icon = Icons.Outlined.Search)
            Segments(listOf("Chats", "Groups", "Agents"), tab) { tab = it }
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(list, key = { it.id }) { c ->
                    PersonRow(
                        titleOf(c), previewOf(c),
                        leading = { if (c.isGroup) GroupAvatar(c, 44.dp) else Avatar(c.memberIds.first { it != ME }) },
                        onClick = { Nav.go(Screen.Chat(c.id)) },
                        onLongClick = { menuFor = c },
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (c.pinned) Icon(Icons.Outlined.PushPin, "Pinned", tint = Muted, modifier = Modifier.size(13.dp).padding(end = 2.dp))
                                if (c.muted) Icon(Icons.Outlined.NotificationsOff, "Muted", tint = Muted, modifier = Modifier.size(13.dp).padding(end = 2.dp))
                                Text(c.time, color = Muted, fontSize = 12.sp)
                            }
                            if (c.unread > 0) {
                                Box(Modifier.padding(top = 4.dp).size(20.dp).clip(CircleShape).background(Purple), contentAlignment = Alignment.Center) {
                                    Text("${c.unread}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                if (list.isEmpty()) item { Centered("No matches") }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(14.dp).size(56.dp).clip(RoundedCornerShape(18.dp)).background(Purple)
                    .clickable { Nav.go(Screen.NewGroup) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Edit, "New group", tint = Color.White) }
        }
        BottomNav(Screen.Home)
    }
    menuFor?.let { c ->
        val current = Store.conversation(c.id) ?: c
        AlertDialog(
            onDismissRequest = { menuFor = null },
            containerColor = Card1,
            title = { Text(titleOf(current)) },
            text = {
                Column {
                    MenuItem(if (current.pinned) "Unpin chat" else "Pin chat") {
                        Store.togglePin(current.id); menuFor = null
                        Nav.snack(if (current.pinned) "Chat unpinned" else "Chat pinned to top")
                    }
                    MenuItem(if (current.unread > 0) "Mark as read" else "Mark as unread") {
                        if (current.unread > 0) Store.markRead(current.id) else Store.markUnread(current.id)
                        menuFor = null
                    }
                    MenuItem(if (current.muted) "Unmute" else "Mute") {
                        Store.changeConversation(current.id) { it.copy(muted = !it.muted) }; menuFor = null
                        Nav.snack(if (current.muted) "Chat unmuted" else "Chat muted")
                    }
                    MenuItem("Delete chat", Bad) { confirmDelete = current; menuFor = null }
                }
            },
            confirmButton = { TextButton({ menuFor = null }) { Text("Cancel", color = Mention) } },
        )
    }
    confirmDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = Card1,
            title = { Text("Delete this chat?") },
            text = { Text("\"${titleOf(c)}\" and its messages will be deleted from this phone.", color = Muted) },
            confirmButton = {
                TextButton({
                    Store.deleteChat(c.id); confirmDelete = null; Nav.snack("Chat deleted")
                }) { Text("Delete", color = Bad) }
            },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel", color = Mention) } },
        )
    }
}

@Composable
private fun MenuItem(label: String, color: Color = Fg, onClick: () -> Unit) {
    Text(
        label, color = color, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
    )
}
