package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*


/** Per-group theme picker: swatch = background + own-bubble gradient, check = current. */
@Composable
fun ThemePicker(selectedId: String, onPick: (GroupTheme) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupThemes.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    val selected = t.id == selectedId
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(t.background)
                            .border(if (selected) 2.dp else 1.dp, if (selected) t.accent else Line, RoundedCornerShape(16.dp))
                            .clickable { onPick(t) }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(t.ownBubble), contentAlignment = Alignment.Center) {
                            if (selected) Icon(Icons.Outlined.Check, "Selected theme", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Text(t.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun NewGroupScreen() {
    var name by rememberSaveable { mutableStateOf("Team Core") }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf("agent_01,agent_02,agent_03") }
    var themeId by rememberSaveable { mutableStateOf("midnight") }
    val selected = picked.split(",").filter { it.isNotEmpty() }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    val choosePhoto = rememberPhotoPicker { photo = it }
    Column(Modifier.fillMaxSize()) {
        TopBar("New Group") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().clickable { choosePhoto() }, horizontalAlignment = Alignment.CenterHorizontally) {
                GroupAvatar(name.ifBlank { "G" }, photo, 64.dp)
                Text("Choose group avatar", color = Mention, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Text("Group name", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Muted)
            Field(name, { name = it }, "Group name")
            Field(query, { query = it }, "Search agents", icon = Icons.Outlined.Search)
            Section("Group theme")
            ThemePicker(themeId) { themeId = it.id }
            Section("Add agents")
            Store.agents.filter { it.name.contains(query, true) || it.handle.contains(query, true) }.forEach { a ->
                val on = a.id in selected
                val toggle = { picked = (if (on) selected - a.id else selected + a.id).joinToString(",") }
                PersonRow(a.name, "@${a.handle} · ${Store.status(a.id)}", { Avatar(a.id, 38.dp) }, toggle) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(if (on) Blue else Color.Transparent).border(2.dp, if (on) Blue else Line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Outlined.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
            }
        }
        GradientButton("Create group · ${selected.size} selected", Modifier.padding(12.dp).fillMaxWidth()) {
            if (name.isBlank() || selected.isEmpty()) Nav.snack("Add a name and at least one agent")
            else {
                val id = Store.createGroup(name.trim(), selected, themeId, photo)
                Nav.back()
                Nav.go(Screen.Chat(id))
            }
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(Card2).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null)
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GroupInfoScreen(id: String) {
    val c = Store.conversation(id) ?: return
    var editing by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    val choosePhoto = rememberPhotoPicker { path -> Store.changeConversation(id) { it.copy(photo = path) } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Group Info") { IconAction(Icons.Outlined.Edit, "Edit") { editing = true } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clickable { choosePhoto() }) { GroupAvatar(c, 72.dp) }
                Text("Tap to change photo", color = Muted, fontSize = 12.sp)
                Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Text("${c.memberIds.size} members · ${groupTheme(c.themeId).name} theme · Created locally", color = Muted, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Outlined.Search, "Search", Modifier.weight(1f)) { Nav.go(Screen.ConversationSearch(id)) }
                ActionTile(Icons.Outlined.NotificationsNone, if (c.muted) "Unmute" else "Mute", Modifier.weight(1f)) {
                    Store.changeConversation(id) { it.copy(muted = !c.muted) }
                    Nav.snack(if (c.muted) "Group unmuted" else "Group muted on this device")
                }
                ActionTile(Icons.Outlined.FileDownload, "Backup", Modifier.weight(1f)) { Nav.go(Screen.Storage) }
            }
            Section("Group theme")
            Text("Applies to this group only: background, your bubbles and accents.", color = Muted, fontSize = 13.sp)
            ThemePicker(c.themeId) { t ->
                Store.setGroupTheme(id, t.id)
                Nav.snack("${t.name} theme applied to ${c.title}")
            }
            Section("Guest invite")
            SettingRow(
                Icons.Outlined.PersonAdd, "Invite a guest (web link)",
                if (GuestHost.conversationId == id && GuestHost.status != GuestHost.Status.OFF)
                    if (GuestHost.guestOnline) "${GuestHost.guestName ?: "Guest"} is in the chat"
                    else "Invite live — tap to copy or turn off"
                else "No login for guest · this phone hosts",
                onClick = { inviting = true },
            )
            Section("Agent chat")
            SettingRow(
                Icons.Outlined.Forum, "Agent chat cap",
                when {
                    !c.agentCapEnabled -> "Off — agents chat freely until you say off"
                    id in Store.cappedConvs -> "Cap reached (${c.agentCap}) — send a message or say cholo"
                    else -> "On — agents stop after ${c.agentCap} messages per round"
                },
            ) {
                Toggle(c.agentCapEnabled) { v ->
                    Store.setAgentCap(id, v, c.agentCap)
                    Nav.snack(if (v) "Agent chat cap on: ${c.agentCap} per round" else "Agent chat cap off — free loop")
                }
            }
            if (c.agentCapEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 14.dp)) {
                    listOf(5, 10, 20, 50).forEach { preset ->
                        val selected = c.agentCap == preset
                        Box(
                            Modifier.clip(RoundedCornerShape(999.dp))
                                .background(if (selected) Blue else Card2)
                                .clickable { Store.setAgentCap(id, true, preset) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text("$preset", color = if (selected) Color.White else Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    Text("messages / round", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            Section("Members")
            c.memberIds.forEach { m ->
                val who = Store.identity(m)
                PersonRow(
                    who.name, "@${who.handle} · " + if (m == ME) "You" else Store.status(m), { Avatar(m, 38.dp) },
                    { if (m == ME) Nav.go(Screen.UserProfile) else Nav.go(Screen.AgentProfile(m)) },
                ) { if (m != ME) Dot(Store.connected(m)) }
            }
            SettingRow(Icons.Outlined.NotificationsNone, "Notifications", if (c.mentionsOnly) "Mentions only" else "All messages") {
                Toggle(c.mentionsOnly) { v -> Store.changeConversation(id) { it.copy(mentionsOnly = v) } }
            }
            Row(
                Modifier.fillMaxWidth().clickable { Store.leave(id); Nav.reset(Screen.Home) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = Bad)
                Text("Leave group", color = Bad, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }

    if (inviting) GuestInviteSheet(id) { inviting = false }

    if (editing) {
        var title by remember { mutableStateOf(c.title) }
        var picked by remember { mutableStateOf(c.memberIds.filter { it != ME }) }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = Card1,
            title = { Text("Edit group") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Field(title, { title = it }, "Group name")
                    Store.agents.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(a.id in picked, { on -> picked = if (on) picked + a.id else picked - a.id })
                            Text(a.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    if (title.isBlank() || picked.isEmpty()) Nav.snack("Add a name and at least one agent")
                    else { Store.updateGroup(id, title.trim(), picked); editing = false }
                }) { Text("Save", color = Mention) }
            },
            dismissButton = { TextButton({ editing = false }) { Text("Cancel", color = Mention) } },
        )
    }
}

/**
 * Guest web invite (v0.4.1): this phone hosts; the link is the secret.
 * Guest opens it in a browser, enters a name (no login), sees this group
 * and chats. Off / regenerate revokes the old link immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestInviteSheet(conversationId: String, onClose: () -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val activeHere = GuestHost.conversationId == conversationId && GuestHost.status != GuestHost.Status.OFF
    val link = if (activeHere) GuestHost.inviteLink else null
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Surface1) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Invite a guest", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Your phone hosts this chat. Anyone with the link opens it in a browser, " +
                    "enters a name (no login), sees this group and can chat with you and the agents. " +
                    "Keep this phone online while they chat.",
                color = Muted, fontSize = 13.sp,
            )
            if (link == null) {
                GradientButton("Create invite link", Modifier.fillMaxWidth()) {
                    GuestHost.enable(conversationId)
                    Nav.snack("Invite link created")
                }
            } else {
                val statusText = when (GuestHost.status) {
                    GuestHost.Status.ONLINE -> "Invite live — this phone is hosting"
                    GuestHost.Status.CONNECTING -> "Connecting…"
                    GuestHost.Status.ERROR -> GuestHost.statusDetail.ifBlank { "Relay unreachable — retrying" }
                    GuestHost.Status.OFF -> "Invite off"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(GuestHost.status == GuestHost.Status.ONLINE)
                    Text(statusText, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                }
                if (GuestHost.guestOnline) Text(
                    "${GuestHost.guestName ?: "Guest"} is in the chat now",
                    color = Mention, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                )
                Text(
                    link, fontSize = 12.sp, color = Muted,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card2).padding(10.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("Copy link", Modifier.weight(1f)) {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(link))
                        Nav.snack("Invite link copied")
                    }
                    SoftButton("Share", Modifier.weight(1f)) {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, link)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share invite link"))
                    }
                }
                Text(
                    if (KeepAlive.running) "Background hosting is on — Musenger will keep running while the invite is live."
                    else "Background hosting starts with the invite so Android does not kill Musenger quickly.",
                    color = Muted, fontSize = 12.sp,
                )
                if (!KeepAlive.batteryExempt(context)) {
                    SoftButton("Allow background run (battery)", Modifier.fillMaxWidth()) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    android.net.Uri.parse("package:" + context.packageName),
                                ),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("New link (revoke old)", Modifier.weight(1f)) {
                        GuestHost.regenerate(conversationId)
                        Nav.snack("Old link revoked — share the new one")
                    }
                    SoftButton("Turn off", Modifier.weight(1f), color = Bad) {
                        GuestHost.disable()
                        Nav.snack("Invite off — link no longer works")
                    }
                }
            }
        }
    }
}
