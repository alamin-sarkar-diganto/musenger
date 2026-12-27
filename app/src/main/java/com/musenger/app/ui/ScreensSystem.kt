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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.R

// 17 Activity / Mentions
@Composable
fun ActivityScreen(nav: Navigator) {
    var tab by remember { mutableStateOf("Mentions") }
    data class Event(val agentId: String?, val title: String, val sub: String, val time: String, val mention: Boolean)
    val events = listOf(
        Event("agent_01", "Rem mentioned you", "Team Core · \"@alamin report ready\"", "10:16", true),
        Event("agent_02", "Mikasa mentioned you", "Release Room · \"@alamin audit done\"", "09:52", true),
        Event(null, "New member", "Mikasa joined Team Core", "09:34", false),
        Event("agent_04", "Anya reacted ❤", "Team Core · \"Great!\"", "09:32", false),
        Event("agent_01", "Rem mentioned you", "Team Core · \"Phase gate clear\"", "Yesterday", true),
    ).filter { tab == "All activity" || it.mention }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Activity", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Search, "Search", { nav.go(Screen.GlobalSearch) })
        }
        Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("All activity", "Mentions").forEach { t ->
                    TabPill(t, tab == t, Modifier.weight(1f)) { tab = t }
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(events) { event ->
                    RowCard(onClick = { nav.go(Screen.MentionHighlight) }) {
                        if (event.agentId != null) Avatar(Store.byId(event.agentId).avatarRes, 48)
                        else GroupAvatar(48, "+")
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(event.title, color = C.Text, fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(event.sub, color = C.Muted, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(event.time, color = C.Muted, fontSize = 12.sp)
                            if (event.mention) {
                                Spacer(Modifier.height(5.dp))
                                Box(Modifier.size(10.dp).clip(CircleShape).background(C.Purple))
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    NoteCard("Event history is local. No fabricated read or presence events.")
                }
            }
        }
        BottomNav("Activity") { nav.root(it) }
    }
}

// 18 Message Details
@Composable
fun MessageDetailsScreen(nav: Navigator) {
    ScreenBox {
        TopBar("Message Details", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Column(
                    Modifier.widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp))
                        .background(C.AccentGradient).padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(mentionAnnotated("@everyone standup 10 minute por", true),
                        color = C.Text, fontSize = 15.sp)
                    Text("10:15 · Alamin @alamin", color = C.Text.copy(alpha = 0.7f),
                        fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
                }
            }
            SectionLabel("Delivery by recipient")
            val states = listOf(
                Triple("agent_01", "Verified delivery", C.Green),
                Triple("agent_02", "Send attempted", C.Amber),
                Triple("agent_03", "Queued locally", C.Muted),
                Triple("agent_04", "Unknown", C.Muted),
            )
            states.forEach { (id, state, color) ->
                val agent = Store.byId(id)
                RowCard(onClick = { nav.go(Screen.AgentProfile(id)) }) {
                    Avatar(agent.avatarRes, 46)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(agent.displayName, color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(agent.handle, color = C.Muted, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when (state) {
                                "Verified delivery" -> Icons.Filled.CheckCircle
                                "Send attempted" -> Icons.Filled.Schedule
                                "Queued locally" -> Icons.Filled.HourglassEmpty
                                else -> Icons.Filled.HelpOutline
                            },
                            null, tint = color, modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(state, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            RowCard(onClick = { nav.go(Screen.ReplyThread) }) {
                Icon(Icons.Filled.Reply, null, tint = C.MentionSoft)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Reply reference", color = C.Text, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold)
                    Text("Replying to Rem · 10:14", color = C.Muted, fontSize = 12.sp)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
            }
            Spacer(Modifier.height(16.dp))
            NoteCard("Honest states only: queued, attempted, verified, failed or unknown. Never fake read receipts.")
        }
    }
}

// 19 Global Search
@Composable
fun GlobalSearchScreen(nav: Navigator) {
    var query by remember { mutableStateOf("blueprint") }
    var tab by remember { mutableStateOf("Messages") }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("Search", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Close, "Close", { nav.back() })
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            SearchField(query, "Search messages, groups, agents") { query = it }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Messages", "Groups", "Agents").forEach { t ->
                    TabPill(t, tab == t, Modifier.weight(1f)) { tab = t }
                }
            }
            if (tab == "Messages") {
                SectionLabel("Messages")
                val results = listOf(
                    Triple("agent_01", "Rem", "\"blueprint ta ready, review koro\""),
                    Triple("agent_03", "Yor", "\"blueprint onujayi design v2\""),
                ).filter { query.isBlank() || it.third.contains(query, true) }
                results.forEach { (id, name, text) ->
                    RowCard(onClick = { nav.go(Screen.GroupChat) }) {
                        Avatar(Store.byId(id).avatarRes, 46)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = C.Text, fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(
                                buildAnnotatedString {
                                    val idx = text.lowercase().indexOf(query.lowercase())
                                    if (idx >= 0 && query.isNotBlank()) {
                                        append(text.substring(0, idx))
                                        withStyle(SpanStyle(
                                            color = C.Text, fontWeight = FontWeight.Bold,
                                            background = C.Purple.copy(alpha = 0.45f),
                                        )) { append(text.substring(idx, idx + query.length)) }
                                        append(text.substring(idx + query.length))
                                    } else append(text)
                                },
                                color = C.Muted, fontSize = 13.sp,
                            )
                        }
                        Text("10:24", color = C.Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (tab != "Agents") {
                SectionLabel("Groups")
                RowCard(onClick = { nav.go(Screen.GroupChat) }) {
                    GroupAvatar(46, "T")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Team Core", color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("Team Core · 5 members", color = C.Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (tab != "Groups") {
                SectionLabel("Agents")
                Store.agents()
                    .filter { query.isBlank() || it.displayName.contains(query, true) ||
                        it.handle.contains(query, true) || query == "blueprint" && it.internalId == "agent_02" }
                    .forEach { agent ->
                        RowCard(onClick = { nav.go(Screen.AgentProfile(agent.internalId)) }) {
                            Avatar(agent.avatarRes, 46)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(agent.displayName, color = C.Text, fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold)
                                Text("${agent.handle} · " +
                                    if (agent.connected) "Connected" else "Disconnected",
                                    color = C.Muted, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
            }
        }
    }
}

// 22 Settings Home
@Composable
fun SettingsScreen(nav: Navigator) {
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val user = Store.user()
    ScreenBox {
        Text("Settings", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            RowCard(onClick = { nav.go(Screen.UserProfile) }) {
                Avatar(user.avatarRes, 54)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.displayName, color = C.Text, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                    Text("${user.handle} · Project owner", color = C.Muted, fontSize = 13.sp)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
            }
            Spacer(Modifier.height(16.dp))
            val rows = listOf(
                Triple(Icons.Filled.Person, "Accounts", "4 Muse sessions") to
                    { nav.go(Screen.AccountManagement) },
                Triple(Icons.Filled.Link, "Sessions", "Isolated containers") to
                    { nav.go(Screen.AgentSessions) },
                Triple(Icons.Filled.Notifications, "Notifications", "Mentions & messages") to
                    { nav.go(Screen.NotificationSettings) },
                Triple(Icons.Filled.Palette, "Appearance", "Dark · Purple-blue accent") to
                    { nav.go(Screen.AppearanceSettings) },
                Triple(Icons.Filled.Shield, "Privacy", "Local data & diagnostics") to
                    { nav.go(Screen.PrivacySecurity) },
                Triple(Icons.Filled.Fingerprint, "App Lock", "Biometric unlock") to
                    { dialog = "App Lock" to "Biometric app lock will be set up here in the real app." },
                Triple(Icons.Filled.Storage, "Storage", "History, avatars, cache") to
                    { nav.go(Screen.StorageManagement) },
                Triple(Icons.Filled.Backup, "Backup and Restore", "Export / import") to
                    { dialog = "Backup and Restore" to "Local export and import of chats, identities and settings." },
                Triple(Icons.Filled.Info, "About Musenger", "Version & licenses") to
                    { dialog = "About Musenger" to "Musenger 0.1.0-skeleton\nYour AI Team. One Conversation." },
            )
            rows.forEach { (row, action) ->
                SettingRow(row.first, row.second, row.third, onClick = action)
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        BottomNav("Settings") { nav.root(it) }
    }
    dialog?.let { (title, body) -> InfoDialog(title, body) { dialog = null } }
}

// 23 Account Management
@Composable
fun AccountManagementScreen(nav: Navigator) {
    var dialog by remember { mutableStateOf(false) }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Column(Modifier.weight(1f)) {
                Text("Accounts", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Multiple Muse sessions", color = C.Muted, fontSize = 12.sp)
            }
            IconBtn(Icons.Filled.Add, "Add account", { dialog = true })
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Store.agents().forEach { agent ->
                RowCard(onClick = { nav.go(Screen.AgentProfile(agent.internalId)) }) {
                    Avatar(agent.avatarRes, 50)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(agent.sessionLabel, color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("${agent.displayName} · Isolated container",
                            color = C.Muted, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (agent.connected) StatusPill(true)
                    else Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(C.AccentGradient)
                            .clickable { agent.connected = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) { Text("Reconnect", color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Delete, "Remove", tint = C.Muted,
                        modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(6.dp))
            NoteCard("Removing an account deletes its session container. Local chat history stays until you delete it.")
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(22.dp))
            GradientButton("Add account", Modifier.fillMaxWidth()) { dialog = true }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (dialog) InfoDialog(
        "Add account",
        "Skeleton build — no real login here. In the real app each account signs in inside its own isolated container.",
    ) { dialog = false }
}

// 24 Notification Settings
@Composable
fun NotificationSettingsScreen(nav: Navigator) {
    var group by remember { mutableStateOf(true) }
    var dm by remember { mutableStateOf(true) }
    var mentions by remember { mutableStateOf(true) }
    var sound by remember { mutableStateOf(true) }
    var vibration by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf("Name + message") }
    ScreenBox {
        TopBar("Notifications", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            ToggleRow(Icons.Filled.Groups, "Group messages", "All group activity", group) { group = it }
            Spacer(Modifier.height(10.dp))
            ToggleRow(Icons.Filled.ChatBubble, "Direct messages", "One-to-one chats", dm) { dm = it }
            Spacer(Modifier.height(10.dp))
            ToggleRow(Icons.Filled.AlternateEmail, "Mentions",
                "When @alamin or @everyone is used", mentions) { mentions = it }
            Spacer(Modifier.height(10.dp))
            ToggleRow(Icons.Filled.VolumeUp, "Sound", "Default tone", sound) { sound = it }
            Spacer(Modifier.height(10.dp))
            ToggleRow(Icons.Filled.Vibration, "Vibration", "Short pulse", vibration) { vibration = it }
            Spacer(Modifier.height(10.dp))
            SettingRow(Icons.Filled.Visibility, "Notification preview", preview,
                onClick = {
                    preview = if (preview == "Name + message") "Hidden" else "Name + message"
                }) {
                Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
            }
            Spacer(Modifier.height(16.dp))
            NoteCard("Preview can be hidden so message text never shows on the lock screen.")
        }
    }
}

// 25 Privacy & Security
@Composable
fun PrivacySecurityScreen(nav: Navigator) {
    var biometric by remember { mutableStateOf(true) }
    var localData by remember { mutableStateOf(true) }
    var deleteDialog by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    ScreenBox {
        TopBar("Privacy & Security", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            ToggleRow(Icons.Filled.Fingerprint, "Biometric app lock",
                "Require fingerprint to open", biometric) { biometric = it }
            Spacer(Modifier.height(10.dp))
            ToggleRow(Icons.Filled.Lock, "Local data protection",
                "Encrypted on-device storage", localData) { localData = it }
            Spacer(Modifier.height(10.dp))
            SettingRow(Icons.Filled.Shield, "Session security", "Isolated account containers",
                onClick = { nav.go(Screen.AgentSessions) })
            Spacer(Modifier.height(10.dp))
            SettingRow(Icons.Filled.BugReport, "Privacy diagnostics", "Check what stays local",
                onClick = {
                    dialog = "Privacy diagnostics" to
                        "Chats, identities and avatars stay on this device. No telemetry in this design."
                })
            Spacer(Modifier.height(10.dp))
            SettingRow(Icons.Filled.FileDownload, "Export my data", "Chats, identities, settings",
                onClick = {
                    dialog = "Export my data" to "Skeleton build — export is not wired yet."
                })
            Spacer(Modifier.height(16.dp))
            NoteCard("No telemetry. No cloud sync. No relay server in this design.")
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(22.dp))
            Box(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp))
                    .background(Color(0xFFC22E1F)).clickable { deleteDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Text("Delete local data", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    dialog?.let { (t, b) -> InfoDialog(t, b) { dialog = null } }
    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            containerColor = C.Card,
            title = { Text("Delete local data?", color = C.Text, fontWeight = FontWeight.Bold) },
            text = { Text("Skeleton build — nothing will actually be deleted.", color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { deleteDialog = false }) { Text("Delete", color = C.Red) }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialog = false }) { Text("Cancel", color = C.Mention) }
            },
        )
    }
}

// 26 Appearance Settings
@Composable
fun AppearanceSettingsScreen(nav: Navigator) {
    var theme by remember { mutableStateOf("Dark") }
    var accent by remember { mutableStateOf(0) }
    var fontSize by remember { mutableStateOf(0.5f) }
    var density by remember { mutableStateOf("Comfortable") }
    val accents = listOf(
        C.Purple, Color(0xFF36D9C6), Color(0xFFD96C1E),
        Color(0xFFD6337A), Color(0xFF3A465E),
    )
    ScreenBox {
        TopBar("Appearance", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            SectionLabel("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val themes = listOf(
                    Triple("Dark", Icons.Filled.DarkMode, Color(0xFF0B101C)),
                    Triple("Light", Icons.Filled.LightMode, Color(0xFFF4F6FB)),
                    Triple("System", Icons.Filled.SettingsBrightness, Color(0xFF8A9BB5)),
                )
                themes.forEach { (label, icon, bg) ->
                    val on = theme == label
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(C.Card)
                            .border(if (on) 2.dp else 1.dp,
                                if (on) C.Purple else C.Border, RoundedCornerShape(16.dp))
                            .clickable { theme = label }.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(58.dp)
                                .clip(RoundedCornerShape(10.dp)).background(bg),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, label, tint = if (label == "Light") C.Purple else C.MentionSoft) }
                        Spacer(Modifier.height(8.dp))
                        Text(label, color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (on) Icon(Icons.Filled.Check, null, tint = C.Mention,
                            modifier = Modifier.size(16.dp))
                    }
                }
            }
            SectionLabel("Accent color")
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                accents.forEachIndexed { i, color ->
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .background(if (i == 0) C.AccentGradient
                                else androidx.compose.ui.graphics.Brush.linearGradient(listOf(color, color)))
                            .border(if (accent == i) 2.dp else 0.dp,
                                if (accent == i) C.Text else Color.Transparent, CircleShape)
                            .clickable { accent = i },
                    )
                }
            }
            SectionLabel("Font size")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("A", color = C.Muted, fontSize = 13.sp)
                Slider(
                    fontSize, { fontSize = it }, modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = C.Text, activeTrackColor = C.Purple,
                        inactiveTrackColor = Color(0xFF26334D),
                    ),
                )
                Text("A", color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            SectionLabel("Chat density")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card)
                    .border(1.dp, C.Border, RoundedCornerShape(16.dp)).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Comfortable", "Compact").forEach { d ->
                    TabPill(d, density == d, Modifier.weight(1f)) { density = d }
                }
            }
            SectionLabel("Preview")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card)
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Avatar(R.drawable.avatar_rem, 30)
                    Spacer(Modifier.width(8.dp))
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(C.BubbleOther)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("Rem", color = C.Mention, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(mentionAnnotated("Preview bubble — @rem", false),
                            color = C.Text, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(C.AccentGradient)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text("Looks clean.", color = C.Text, fontSize = 14.sp) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// 27 Storage Management
@Composable
fun StorageManagementScreen(nav: Navigator) {
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    ScreenBox {
        TopBar("Storage", "On this device", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("128 MB used", color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Local Musenger data", color = C.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1B2740)),
            ) {
                Box(Modifier.weight(0.46f).fillMaxHeight().background(C.Blue))
                Box(Modifier.weight(0.18f).fillMaxHeight().background(Color(0xFF1E9E57)))
                Box(Modifier.weight(0.24f).fillMaxHeight().background(C.Amber))
                Box(Modifier.weight(0.12f).fillMaxHeight().background(Color(0xFF5B6B84)))
            }
            Spacer(Modifier.height(12.dp))
            val legend = listOf(
                Triple(C.Blue, "Messages", "59 MB"),
                Triple(Color(0xFF1E9E57), "Avatars", "23 MB"),
                Triple(C.Amber, "Cache", "31 MB"),
                Triple(Color(0xFF5B6B84), "Attachments", "15 MB"),
            )
            legend.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    pair.forEach { (color, label, size) ->
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(7.dp))
                            Text("$label $size", color = Color(0xFFB9C7DE), fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
            }
            Spacer(Modifier.height(8.dp))
            val rows = listOf(
                Triple(Icons.Filled.ChatBubble, "Local message history", "59 MB"),
                Triple(Icons.Filled.Image, "Avatar storage", "23 MB"),
                Triple(Icons.Filled.Cached, "Cached media", "31 MB"),
                Triple(Icons.Filled.AttachFile, "Attachments", "15 MB"),
            )
            rows.forEach { (icon, title, size) ->
                SettingRow(icon, title, size, onClick = {
                    dialog = title to "Skeleton build — storage detail is not wired yet."
                }) { Icon(Icons.Filled.ChevronRight, null, tint = C.Muted) }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostButton("Clear cache", Modifier.weight(1f)) {
                    dialog = "Clear cache" to "Skeleton build — cache cleared (dummy)."
                }
                GhostButton("Export", Modifier.weight(1f)) {
                    dialog = "Export" to "Skeleton build — export is not wired yet."
                }
            }
            Spacer(Modifier.height(14.dp))
            GradientButton("Backup and restore", Modifier.fillMaxWidth()) {
                dialog = "Backup and restore" to "Local export and import of chats, identities and settings."
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    dialog?.let { (t, b) -> InfoDialog(t, b) { dialog = null } }
}
