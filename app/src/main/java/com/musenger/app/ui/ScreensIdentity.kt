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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.R

// 09 Agent Directory
@Composable
fun AgentsScreen(nav: Navigator) {
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var addDialog by remember { mutableStateOf(false) }
    val agents = Store.agents().filter {
        (filter == "All" || (filter == "Connected") == it.connected) &&
            (query.isBlank() || it.displayName.contains(query, true) || it.handle.contains(query, true))
    }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Agents", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Local identities · editable", color = C.Muted, fontSize = 13.sp)
            }
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(C.AccentGradient)
                    .clickable { addDialog = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, "Add agent", tint = C.Text) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            SearchField(query, "Search name or @handle") { query = it }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("All", "Connected", "Disconnected").forEach { f ->
                    TabPill(f, filter == f, Modifier.weight(1f)) { filter = f }
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(agents) { agent ->
                    RowCard(onClick = { nav.go(Screen.AgentProfile(agent.internalId)) }) {
                        Avatar(agent.avatarRes, 50)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(agent.displayName, color = C.Text, fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text("${agent.handle} · ${agent.sessionLabel}",
                                color = C.Muted, fontSize = 12.sp)
                        }
                        StatusPill(agent.connected)
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF4C3D99), RoundedCornerShape(16.dp))
                            .background(C.Purple.copy(alpha = 0.10f))
                            .clickable { addDialog = true }.padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+  Add agent identity", color = C.MentionSoft,
                            fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    NoteCard("Example identities only — every name, avatar and handle is yours to edit.")
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        BottomNav("Agents") { nav.root(it) }
    }
    if (addDialog) InfoDialog(
        "Add agent identity",
        "Skeleton build — new local identities will be created here in the real app.",
    ) { addDialog = false }
}

// 10 Agent Profile
@Composable
fun AgentProfileScreen(nav: Navigator, agentId: String) {
    val agent = Store.byId(agentId)
    ScreenBox {
        TopBar("Agent Profile", onBack = { nav.back() }) {
            IconBtn(Icons.Filled.MoreVert, "More", {})
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(agent.avatarRes, 104)
            Spacer(Modifier.height(14.dp))
            Text(agent.displayName, color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(agent.handle, color = C.Mention, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(agent.description, color = C.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(22.dp))
            val rows = listOf(
                Triple(Icons.Filled.AlternateEmail, "Mention handle", agent.handle),
                Triple(Icons.Filled.Fingerprint, "Internal identity",
                    "${agent.internalId} · permanent, never changes"),
                Triple(Icons.Filled.Link, "Associated session",
                    "${agent.sessionLabel} · " +
                        if (agent.connected) "Connected (local state)" else "Disconnected (local state)"),
            )
            rows.forEach { (icon, title, sub) ->
                SettingRow(icon, title, sub, onClick = { nav.go(Screen.EditIdentity(agentId)) }) {
                    Icon(Icons.Filled.Edit, null, tint = C.Muted, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            NoteCard("Renaming or changing the avatar never breaks conversation history.")
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GradientButton("Message", Modifier.weight(1f)) {
                    nav.go(Screen.DirectMessage(agentId))
                }
                GhostButton("Edit identity", Modifier.weight(1f)) {
                    nav.go(Screen.EditIdentity(agentId))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

// 11 Edit Agent Identity
@Composable
fun EditIdentityScreen(nav: Navigator, agentId: String) {
    val agent = Store.byId(agentId)
    var name by remember { mutableStateOf(agent.displayName) }
    var handle by remember { mutableStateOf(agent.handle) }
    var desc by remember { mutableStateOf(agent.description) }
    var saved by remember { mutableStateOf(false) }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("Edit Identity", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Close, "Close", { nav.back() })
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Avatar(agent.avatarRes, 92)
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(C.AccentGradient)
                            .clickable { nav.go(Screen.AvatarPicker(agentId)) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, null, tint = C.Text, modifier = Modifier.size(16.dp)) }
                }
                Spacer(Modifier.height(10.dp))
                Text("Change avatar", color = C.Mention, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { nav.go(Screen.AvatarPicker(agentId)) })
            }
            LabeledField("Display name", name, { name = it })
            LabeledField("Username", handle, { handle = it })
            LabeledField("Mention handle", handle, { handle = it },
                note = "Must be unique in the local registry")
            LabeledField("Description", desc, { desc = it })
            Text("Associated session", color = Color(0xFFB9C7DE), fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp))
            RowCard(onClick = { nav.go(Screen.AgentSessions) }) {
                Text(
                    "${agent.sessionLabel} · " + if (agent.connected) "Connected" else "Disconnected",
                    color = C.Text, fontSize = 15.sp, modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.Muted)
            }
            Spacer(Modifier.height(16.dp))
            NoteCard("Internal ID stays the same after every edit.")
            Spacer(Modifier.height(22.dp))
            GradientButton("Save changes", Modifier.fillMaxWidth()) {
                agent.displayName = name
                agent.handle = if (handle.startsWith("@")) handle else "@$handle"
                agent.description = desc
                saved = true
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (saved) InfoDialog("Saved", "Identity updated locally. Internal ID ${agent.internalId} unchanged.") {
        saved = false; nav.back()
    }
}

// 12 Avatar Picker
@Composable
fun AvatarPickerScreen(nav: Navigator, agentId: String) {
    val agent = Store.byId(agentId)
    var zoom by remember { mutableStateOf(0.5f) }
    var picked by remember { mutableStateOf(0) }
    val tiles = listOf(
        Color(0xFF2E6BFF), Color(0xFF0E9F8A), Color(0xFFD96C1E),
        Color(0xFFD6337A), Color(0xFF3A465E), Color(0xFF2456D6),
        Color(0xFF1E9E57), Color(0xFF7B3FD4),
    )
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("Choose Avatar", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Close, "Close", { nav.back() })
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(190.dp).clip(CircleShape).background(C.Card)
                        .border(2.dp, C.Purple, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(agent.avatarRes), null,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(12.dp))
                Text("Drag to reposition · pinch to zoom", color = C.Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Zoom", color = C.Muted, fontSize = 13.sp)
                Slider(
                    zoom, { zoom = it }, modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = C.Text, activeTrackColor = C.Purple,
                        inactiveTrackColor = Color(0xFF26334D),
                    ),
                )
            }
            SectionLabel("From device")
            tiles.chunked(4).forEach { rowTiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowTiles.forEach { color ->
                        val index = tiles.indexOf(color)
                        Box(
                            Modifier.weight(1f).aspectRatio(1.25f)
                                .clip(RoundedCornerShape(14.dp)).background(color)
                                .border(
                                    if (picked == index) 2.dp else 0.dp,
                                    if (picked == index) C.Text else Color.Transparent,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable { picked = index },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Image, null, tint = C.Text.copy(alpha = 0.85f)) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostButton("Remove", Modifier.weight(1f), color = C.Red) {}
                GhostButton("Use default", Modifier.weight(1f)) {}
            }
            Spacer(Modifier.height(16.dp))
            GradientButton("Confirm avatar", Modifier.fillMaxWidth()) { nav.back() }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// 13 User Profile
@Composable
fun UserProfileScreen(nav: Navigator) {
    val user = Store.user()
    var name by remember { mutableStateOf(user.displayName) }
    var handle by remember { mutableStateOf(user.handle) }
    var desc by remember { mutableStateOf(user.description) }
    var saved by remember { mutableStateOf(false) }
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Text("Your Profile", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconBtn(Icons.Filled.Edit, "Edit", {})
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Avatar(user.avatarRes, 96)
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(C.AccentGradient),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, null, tint = C.Text, modifier = Modifier.size(16.dp)) }
                }
                Spacer(Modifier.height(12.dp))
                Text(user.displayName, color = C.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(user.handle, color = C.Mention, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            LabeledField("Display name", name, { name = it })
            LabeledField("Username", handle, { handle = it })
            LabeledField("Mention handle", handle, { handle = it },
                note = "Agents use this to mention you")
            LabeledField("Description", desc, { desc = it })
            Spacer(Modifier.height(16.dp))
            NoteCard("Your identity is local and editable, same as every agent.")
            Spacer(Modifier.height(22.dp))
            GradientButton("Save changes", Modifier.fillMaxWidth()) {
                user.displayName = name
                user.handle = if (handle.startsWith("@")) handle else "@$handle"
                user.description = desc
                saved = true
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (saved) InfoDialog("Saved", "Profile updated locally.") { saved = false; nav.back() }
}

// 14 Connected / Disconnected Agents
@Composable
fun AgentSessionsScreen(nav: Navigator) {
    ScreenBox {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.ArrowBack, "Back", { nav.back() })
            Column(Modifier.weight(1f)) {
                Text("Agent Sessions", color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Local connection state", color = C.Muted, fontSize = 12.sp)
            }
            IconBtn(Icons.Filled.Refresh, "Refresh", {})
        }
        HorizontalDivider(color = C.Border)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            val connected = Store.agents().filter { it.connected }
            val disconnected = Store.agents().filter { !it.connected }
            SectionLabel("Connected · ${connected.size}")
            connected.forEach { agent ->
                RowCard(onClick = { nav.go(Screen.AgentProfile(agent.internalId)) }) {
                    Avatar(agent.avatarRes, 48)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(agent.displayName, color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("${agent.handle} · ${agent.sessionLabel}",
                            color = C.Muted, fontSize = 12.sp)
                    }
                    Box(Modifier.size(11.dp).clip(CircleShape).background(C.Green))
                }
                Spacer(Modifier.height(10.dp))
            }
            SectionLabel("Disconnected · ${disconnected.size}")
            disconnected.forEach { agent ->
                RowCard(onClick = { nav.go(Screen.AgentProfile(agent.internalId)) }) {
                    Avatar(agent.avatarRes, 48)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(agent.displayName, color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("${agent.handle} · ${agent.sessionLabel} expired",
                            color = C.Muted, fontSize = 12.sp)
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(C.AccentGradient)
                            .clickable { agent.connected = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("Reconnect", color = C.Text, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            NoteCard("This is local session state only. Musenger does not claim native Muse presence or online status.")
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(22.dp))
            GhostButton("Manage accounts", Modifier.fillMaxWidth()) {
                nav.go(Screen.AccountManagement)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
