package com.musenger.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.R

private data class Conversation(
    val title: String, val preview: String, val time: String,
    val unread: Int, val avatarRes: Int?, val isGroup: Boolean,
    val agentId: String? = null,
)

// 04 Home / Chats
@Composable
fun HomeScreen(nav: Navigator) {
    var tab by remember { mutableStateOf("Chats") }
    var query by remember { mutableStateOf("") }
    val all = listOf(
        Conversation("Team Core", "Rem: Blueprint ta ready, review koro", "10:24", 3, null, true),
        Conversation("Rem", "Engine gate niye decision lagbe", "10:18", 1, R.drawable.avatar_rem, false, "agent_01"),
        Conversation("Mikasa", "Build ta audit kore janacchi", "09:52", 0, R.drawable.avatar_mikasa, false, "agent_02"),
        Conversation("Yor", "Design option 2 ta pathaisi", "09:31", 2, R.drawable.avatar_yor, false, "agent_03"),
        Conversation("Anya", "QA checklist update hoise", "Yesterday", 0, R.drawable.avatar_anya, false, "agent_04"),
        Conversation("Release Room", "Alamin: @everyone standup 9 tay", "Yesterday", 0, null, true),
    )
    val filtered = all.filter {
        (tab == "Chats" || (tab == "Groups") == it.isGroup) &&
            (query.isBlank() || it.title.contains(query, true) || it.preview.contains(query, true))
    }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.logo), "Musenger",
                Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)),
                contentScale = ContentScale.Crop)
            Spacer(Modifier.width(12.dp))
            Text("Musenger", color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Search, "Search", { nav.go(Screen.GlobalSearch) })
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.AccentGradient)
                    .clickable { nav.go(Screen.NewGroup) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, "New group", tint = C.Text) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            SearchField(query, "Search chats, groups, agents") { query = it }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Chats", "Groups", "Agents").forEach { t ->
                    TabPill(t, tab == t, Modifier.weight(1f)) { tab = t }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.weight(1f)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered) { conv ->
                        RowCard(onClick = {
                            if (conv.isGroup) nav.go(Screen.GroupChat)
                            else nav.go(Screen.DirectMessage(conv.agentId ?: "agent_01"))
                        }) {
                            if (conv.avatarRes != null) Avatar(conv.avatarRes, 50)
                            else GroupAvatar(50, conv.title.first().toString())
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(conv.title, color = C.Text, fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold)
                                Text(conv.preview, color = C.Muted, fontSize = 13.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(conv.time, color = C.Muted, fontSize = 12.sp)
                                if (conv.unread > 0) {
                                    Spacer(Modifier.height(5.dp))
                                    Box(
                                        Modifier.size(21.dp).clip(CircleShape)
                                            .background(C.AccentGradient),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(conv.unread.toString(), color = C.Text,
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp)
                        .size(58.dp).clip(RoundedCornerShape(18.dp)).background(C.AccentGradient)
                        .clickable { nav.go(Screen.NewGroup) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Edit, "Compose", tint = C.Text) }
            }
        }
        BottomNav("Chats") { nav.root(it) }
    }
}

@Composable
private fun ChatBody(
    nav: Navigator,
    messages: MutableList<Message>,
    showSender: Boolean,
    placeholder: String,
    mentionPanel: Boolean,
    header: @Composable () -> Unit,
    banner: (@Composable () -> Unit)? = null,
) {
    var optionsFor by remember { mutableStateOf<Message?>(null) }
    ScreenBox {
        header()
        if (banner != null) banner()
        LazyColumn(
            Modifier.weight(1f).padding(vertical = 10.dp),
            reverseLayout = false,
        ) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(C.BubbleOther)
                        .padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("Today", color = C.Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            items(messages.toList()) { msg ->
                MessageBubble(msg, showSender) { optionsFor = msg }
            }
        }
        Composer(placeholder, onSend = { Store.send(messages, it) }, mentionPanel = mentionPanel)
    }
    if (optionsFor != null) {
        AlertDialog(
            onDismissRequest = { optionsFor = null },
            containerColor = C.Card,
            title = { Text("Message", color = C.Text, fontWeight = FontWeight.Bold) },
            text = { Text(optionsFor!!.text, color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { optionsFor = null; nav.go(Screen.ReplyThread) }) {
                    Text("Reply", color = C.Mention)
                }
            },
            dismissButton = {
                TextButton(onClick = { optionsFor = null; nav.go(Screen.MessageDetails) }) {
                    Text("Message details", color = C.Mention)
                }
            },
        )
    }
}

@Composable
private fun GroupHeader(nav: Navigator, title: String, subtitle: String, onTitle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
        Row(Modifier.weight(1f).clickable { onTitle() },
            verticalAlignment = Alignment.CenterVertically) {
            GroupAvatar(42, "T")
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = C.Muted, fontSize = 12.sp)
            }
        }
        IconBtn(Icons.Filled.Search, "Search in conversation",
            { nav.go(Screen.ConversationSearch) })
    }
    HorizontalDivider(color = C.Border)
}

// 05 Group Chat (15 Mention Autocomplete = composer panel)
@Composable
fun GroupChatScreen(nav: Navigator) {
    ChatBody(
        nav, Store.groupMessages, showSender = true,
        placeholder = "Message Team Core", mentionPanel = true,
        header = { GroupHeader(nav, "Team Core", "5 members · you + 4 agents") { nav.go(Screen.GroupInfo) } },
    )
}

// 16 Mention Highlighting
@Composable
fun MentionHighlightScreen(nav: Navigator) {
    ChatBody(
        nav, Store.highlightMessages, showSender = true,
        placeholder = "Message Team Core", mentionPanel = true,
        header = { GroupHeader(nav, "Team Core", "5 members") { nav.go(Screen.GroupInfo) } },
        banner = {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                NoteCard("Mentions resolve through the local identity registry — never by display name alone.")
            }
        },
    )
}

// 06 Direct Message
@Composable
fun DirectMessageScreen(nav: Navigator, agentId: String) {
    val agent = Store.byId(agentId)
    ChatBody(
        nav, Store.dmMessages, showSender = false,
        placeholder = "Message ${agent.handle}", mentionPanel = false,
        header = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
                Row(Modifier.weight(1f).clickable { nav.go(Screen.AgentProfile(agentId)) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Avatar(agent.avatarRes, 42)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(agent.displayName, color = C.Text, fontSize = 17.sp,
                            fontWeight = FontWeight.Bold)
                        Text(
                            "${agent.handle} · " +
                                if (agent.connected) "Session connected" else "Disconnected",
                            color = C.Muted, fontSize = 12.sp,
                        )
                    }
                }
                IconBtn(Icons.Filled.Search, "Search", { nav.go(Screen.ConversationSearch) })
            }
            HorizontalDivider(color = C.Border)
        },
        banner = {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                contentAlignment = Alignment.Center) {
                Text("← Tap a message for details / reply", color = C.Muted, fontSize = 12.sp)
            }
        },
    )
}

// 07 New Group
@Composable
fun NewGroupScreen(nav: Navigator) {
    var name by remember { mutableStateOf("Team Core") }
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf("agent_01", "agent_02", "agent_03") }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("New Group", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Close, "Close", { nav.back() })
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).background(C.BubbleOther)
                            .border(1.dp, C.Border, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Groups, null, tint = C.MentionSoft, modifier = Modifier.size(38.dp)) }
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(C.AccentGradient),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, null, tint = C.Text, modifier = Modifier.size(15.dp)) }
                }
                Spacer(Modifier.height(10.dp))
                Text("Choose group avatar", color = C.Mention, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
            LabeledField("Group name", name, { name = it })
            Spacer(Modifier.height(14.dp))
            SearchField(query, "Search agents") { query = it }
            SectionLabel("Add agents")
            Store.agents()
                .filter { query.isBlank() || it.displayName.contains(query, true) }
                .forEach { agent ->
                    val on = selected.contains(agent.internalId)
                    RowCard(onClick = {
                        if (on) selected.remove(agent.internalId) else selected.add(agent.internalId)
                    }) {
                        Avatar(agent.avatarRes, 46)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(agent.displayName, color = C.Text, fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(
                                "${agent.handle} · " +
                                    if (agent.connected) "Connected" else "Disconnected",
                                color = C.Muted, fontSize = 12.sp,
                            )
                        }
                        if (on) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(C.AccentGradient),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, null, tint = C.Text,
                                    modifier = Modifier.size(17.dp))
                            }
                        } else {
                            Box(Modifier.size(28.dp).clip(CircleShape)
                                .border(2.dp, Color(0xFF33455F), CircleShape))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            Spacer(Modifier.height(10.dp))
            GradientButton("Create group · ${selected.size} selected", Modifier.fillMaxWidth()) {
                nav.go(Screen.GroupChat)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// 08 Group Information
@Composable
fun GroupInfoScreen(nav: Navigator) {
    var mute by remember { mutableStateOf(false) }
    var leaveDialog by remember { mutableStateOf(false) }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("Group Info", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Edit, "Edit", {})
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                GroupAvatar(76, "T")
                Spacer(Modifier.height(12.dp))
                Text("Team Core", color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("5 members · Created locally", color = C.Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val actions = listOf(
                    Icons.Filled.Search to "Search",
                    Icons.Filled.NotificationsOff to "Mute",
                    Icons.Filled.FileUpload to "Export",
                )
                actions.forEach { (icon, label) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(C.Card)
                            .clickable {
                                if (label == "Search") nav.go(Screen.ConversationSearch)
                                if (label == "Mute") mute = !mute
                            }.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icon, label, tint = C.MentionSoft)
                        Spacer(Modifier.height(6.dp))
                        Text(label, color = C.Text, fontSize = 13.sp)
                    }
                }
            }
            SectionLabel("Members")
            Store.identities.forEach { id ->
                RowCard(onClick = {
                    if (id.isUser) nav.go(Screen.UserProfile)
                    else nav.go(Screen.AgentProfile(id.internalId))
                }) {
                    Avatar(id.avatarRes, 46)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(id.displayName, color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(
                            if (id.isUser) "${id.handle} · You"
                            else "${id.handle} · " + if (id.connected) "Session connected" else "Disconnected",
                            color = C.Muted, fontSize = 12.sp,
                        )
                    }
                    Box(Modifier.size(10.dp).clip(CircleShape)
                        .background(if (id.connected) C.Green else C.Muted))
                }
                Spacer(Modifier.height(10.dp))
            }
            ToggleRow(Icons.Filled.Notifications, "Notifications", "Mentions only", mute) { mute = it }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.clickable { leaveDialog = true }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ExitToApp, null, tint = C.Red, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Leave group", color = C.Red, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (leaveDialog) {
        AlertDialog(
            onDismissRequest = { leaveDialog = false },
            containerColor = C.Card,
            title = { Text("Leave group?", color = C.Text, fontWeight = FontWeight.Bold) },
            text = { Text("Skeleton build — leaving is not wired to anything yet.", color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { leaveDialog = false; nav.root(Screen.Home) }) {
                    Text("Leave", color = C.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { leaveDialog = false }) { Text("Cancel", color = C.Mention) }
            },
        )
    }
}

// 20 Conversation Search
@Composable
fun ConversationSearchScreen(nav: Navigator) {
    var query by remember { mutableStateOf("audit") }
    val pool = listOf(
        Triple("Mikasa", "\"...build audit kore janacchi\"", "09:52"),
        Triple("Yor", "@mikasa audit result ta dio", "10:17"),
        Triple("Rem", "\"audit gate pass holei release\"", "Yesterday"),
    )
    val results = pool.filter { query.isBlank() || it.second.contains(query, true) }
    ScreenBox {
        TopBar("Search in Team Core", "${results.size} results", onBack = { nav.back() })
        Column(Modifier.weight(1f).padding(18.dp)) {
            SearchField(query, "Search this conversation") { query = it }
            Spacer(Modifier.height(16.dp))
            results.forEach { (name, text, time) ->
                val agent = Store.agents().firstOrNull { it.displayName == name }
                RowCard(onClick = { nav.back() }) {
                    if (agent != null) Avatar(agent.avatarRes, 44)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(text, color = C.Muted, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(time, color = C.Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            NoteCard("Search runs over local message history on this device.")
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostButton("Previous", Modifier.weight(1f)) {}
                GhostButton("Next", Modifier.weight(1f)) {}
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// 21 Reply / Thread
@Composable
fun ReplyThreadScreen(nav: Navigator) {
    var optionsFor by remember { mutableStateOf<Message?>(null) }
    ScreenBox {
        GroupHeader(nav, "Team Core", "Reply thread") { nav.go(Screen.GroupInfo) }
        LazyColumn(Modifier.weight(1f).padding(vertical = 12.dp)) {
            items(Store.threadMessages.toList()) { msg ->
                Row(Modifier.padding(start = 22.dp)) {
                    Box(Modifier.width(2.dp).height(74.dp).background(Color(0xFF4C3D99)))
                    Box(Modifier.weight(1f)) {
                        MessageBubble(msg, showSender = true) { optionsFor = msg }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(C.BubbleOther)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Replying to Rem · Engine ready. Age research...", color = Color(0xFFC7D8F5),
                fontSize = 13.sp, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.Close, "Cancel reply", tint = C.Muted,
                modifier = Modifier.size(18.dp).clickable { nav.back() })
        }
        Composer("Reply...", onSend = { Store.send(Store.threadMessages, it) }, mentionPanel = true)
    }
    if (optionsFor != null) {
        AlertDialog(
            onDismissRequest = { optionsFor = null },
            containerColor = C.Card,
            title = { Text("Message", color = C.Text, fontWeight = FontWeight.Bold) },
            text = { Text(optionsFor!!.text, color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { optionsFor = null; nav.go(Screen.MessageDetails) }) {
                    Text("Message details", color = C.Mention)
                }
            },
            dismissButton = {
                TextButton(onClick = { optionsFor = null }) { Text("Close", color = C.Mention) }
            },
        )
    }
}
