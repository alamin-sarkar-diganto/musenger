package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

@Composable
fun AgentsScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(0) }
    fun add() = Nav.go(Screen.EditIdentity(Store.addAgent()))
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Agents", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Local identities · editable", color = Muted, fontSize = 13.sp)
            }
            SmallAdd { add() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(query, { query = it }, "Search name or @handle", icon = Icons.Outlined.Search)
            Segments(listOf("All", "Connected", "Disconnected"), filter) { filter = it }
            Store.agents.filter {
                (filter == 0 || (filter == 1) == Store.connected(it.id)) &&
                    (it.name.contains(query, true) || "@${it.handle}".contains(query, true))
            }.forEach { a ->
                PersonRow(
                    a.name, "@${a.handle} · " + (a.sessionNo?.let { "Session $it" } ?: "No session"),
                    { Avatar(a.id, 40.dp) }, { Nav.go(Screen.AgentProfile(a.id)) },
                ) { Pill(Store.status(a.id), if (Store.connected(a.id)) Good else Muted) }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NoteBg).border(1.dp, Purple.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clickable { add() }.padding(14.dp),
            ) {
                Icon(Icons.Outlined.Add, null, tint = Mention)
                Text("Add agent identity", color = Mention, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            Note("Example identities only — every name, avatar and handle is yours to edit.")
        }
        BottomNav(Screen.Agents)
    }
}

@Composable
fun AgentProfileScreen(id: String) {
    val a = Store.identity(id)
    fun edit() = Nav.go(Screen.EditIdentity(id))
    Column(Modifier.fillMaxSize()) {
        TopBar("Agent Profile") { IconAction(Icons.Outlined.Edit, "Edit") { edit() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(id, 64.dp)
                Text(a.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("@${a.handle}", color = Mention, fontWeight = FontWeight.Bold)
                Text(
                    if (id == "agent_01" && a.description == "Team lead") "Team lead. Research, planning and final review." else a.description,
                    color = Muted, textAlign = TextAlign.Center,
                )
            }
            Panel {
                SettingRow(Icons.Outlined.AlternateEmail, "Mention handle", "@${a.handle}", { edit() }) {
                    Icon(Icons.Outlined.Edit, null, tint = Muted)
                }
                SettingRow(Icons.Outlined.PersonOutline, "Internal identity", "${a.id} · permanent, never changes")
                SettingRow(
                    Icons.Outlined.VerifiedUser, "Associated session",
                    (a.sessionNo?.let { "Session $it" } ?: "No session") + " · ${Store.status(id)} (local state)",
                )
                SettingRow(
                    Icons.Outlined.Groups, "Group chat",
                    com.musenger.app.data.ReplyEngine.groupStatus(id),
                )
            }
            var groupUrl by rememberSaveable(id) {
                mutableStateOf(com.musenger.app.data.ReplyEngine.manualGroupUrl(id) ?: "")
            }
            var groupTick by rememberSaveable(id) { mutableStateOf(0) }
            Panel {
                Text("Group chat URL", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "Auto group formation fail hole: muse.ai te ei account e \"group\" namer side chat khule tar URL copy kore ekhane paste koro. Musenger sudhu oi chat ei pathabe, main chat e na.",
                    color = Muted, fontSize = 13.sp,
                )
                GradientButton("Group chat select koro", Modifier.fillMaxWidth()) {
                    Nav.go(Screen.GroupPicker(id))
                }
                Text(
                    "Ekbar tap kore 'group' chat ta select korlei URL save hoye jabe. URL paste o korte paro niche.",
                    color = Muted, fontSize = 13.sp,
                )
                Field(groupUrl, { groupUrl = it }, "https://muse.ai/chat/...", icon = Icons.Outlined.Link)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton("Save group URL", Modifier.weight(1f)) {
                        Nav.snack(com.musenger.app.data.ReplyEngine.setManualGroupUrl(id, groupUrl))
                        groupUrl = com.musenger.app.data.ReplyEngine.manualGroupUrl(id) ?: groupUrl
                        groupTick++
                    }
                    SoftButton("Clear", Modifier.weight(1f)) {
                        com.musenger.app.data.ReplyEngine.clearManualGroupUrl(id)
                        groupUrl = ""; groupTick++
                        Nav.snack("Manual group URL clear hoise")
                    }
                }
                if (groupTick >= 0) Text(
                    com.musenger.app.data.ReplyEngine.groupStatus(id),
                    color = Muted, fontSize = 13.sp,
                )
            }
            Note("Renaming or changing the avatar never breaks conversation history.")
        }
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GradientButton("Message", Modifier.weight(1f)) { Nav.go(Screen.Chat(Store.dmFor(id))) }
            SoftButton("Edit identity", Modifier.weight(1f)) { edit() }
        }
    }
}

@Composable
private fun Labeled(label: String, value: String, onValue: (String) -> Unit, hint: String? = null) {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Muted)
    Field(value, onValue, label)
    if (hint != null) Text(hint, fontSize = 12.sp, color = Muted)
}

@Composable
private fun AvatarWithBadge(id: String, onClick: () -> Unit) {
    Box(Modifier.clickable(onClick = onClick)) {
        Avatar(id, 58.dp)
        Box(Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PhotoCamera, "Change avatar", tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

/** Shared by agent editing and the user profile. */
@Composable
private fun IdentityForm(id: String, isUser: Boolean) {
    val a = Store.identity(id)
    var name by rememberSaveable { mutableStateOf(a.name) }
    var username by rememberSaveable { mutableStateOf("@" + a.username) }
    var handle by rememberSaveable { mutableStateOf("@" + a.handle) }
    var description by rememberSaveable { mutableStateOf(a.description) }
    var session by rememberSaveable { mutableStateOf(a.sessionNo ?: 0) }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarWithBadge(id) { Nav.go(Screen.AvatarPicker(id)) }
                if (isUser) {
                    Text(a.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("@${a.handle}", color = Mention, fontWeight = FontWeight.Bold)
                } else {
                    Text("Change avatar", color = Mention, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            Labeled("Display name", name, { name = it })
            Labeled("Username", username, { username = it })
            Labeled("Mention handle", handle, { handle = it }, if (isUser) "Agents use this to mention you" else "Must be unique in the local registry")
            Labeled("Description", description, { description = it })
            if (!isUser) {
                Text("Associated session", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Muted)
                Box {
                    val s = Store.sessions.firstOrNull { it.number == session }
                    val label = s?.let { "Session ${it.number} · " + (if (it.connected) "Connected" else "Disconnected") } ?: "No session"
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card1).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { menu = true }.padding(14.dp)) {
                        Text("$label ⌄", fontSize = 15.sp)
                    }
                    DropdownMenu(menu, { menu = false }) {
                        Store.sessions.forEach { o ->
                            DropdownMenuItem({ Text("Session ${o.number}") }, { session = o.number; menu = false })
                        }
                    }
                }
                Note("Internal ID stays the same after every edit.", Icons.Outlined.Lock)
            } else {
                Note("Your identity is local and editable, same as every agent.")
            }
        }
        GradientButton("Save changes", Modifier.padding(12.dp).fillMaxWidth()) {
            val h = handle.trim().removePrefix("@")
            when {
                name.isBlank() -> Nav.snack("Display name is required")
                !h.matches(Regex("[A-Za-z0-9_]+")) -> Nav.snack("Handle: letters, numbers and _ only")
                Store.handleTaken(h, id) -> Nav.snack("@$h is already in use")
                else -> {
                    Store.update(
                        Store.identity(id).copy(
                            name = name.trim(), username = username.trim().removePrefix("@"), handle = h,
                            description = description.trim(), sessionNo = session.takeIf { it > 0 },
                        ),
                    )
                    Nav.back()
                    Nav.snack("Saved on this device")
                }
            }
        }
    }
}

@Composable
fun EditIdentityScreen(id: String) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Edit Identity") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        IdentityForm(id, false)
    }
}

@Composable
fun UserProfileScreen() {
    Column(Modifier.fillMaxSize()) {
        TopBar("Your Profile") { IconAction(Icons.Outlined.Edit, "Edit") { Nav.snack("Edit the fields below, then save") } }
        IdentityForm(ME, true)
    }
}

@Composable
fun AvatarPickerScreen(id: String) {
    val who = Store.identity(id)
    var photo by rememberSaveable { mutableStateOf(who.photo) }
    var res by rememberSaveable { mutableStateOf(who.avatar ?: 0) }
    val choosePhoto = rememberPhotoPicker { photo = it }
    Column(Modifier.fillMaxSize()) {
        TopBar("Choose Avatar") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(170.dp).clip(CircleShape).border(2.dp, Purple, CircleShape), contentAlignment = Alignment.Center) {
                val path = photo
                if (path == null && res != 0) {
                    Image(painterResource(res), "Preview", Modifier.fillMaxSize())
                } else {
                    GroupAvatar(who.name, path, 170.dp)
                }
            }
            SoftButton("Choose from device") { choosePhoto() }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Remove", Modifier.weight(1f), Bad) { photo = null; res = 0 }
                SoftButton("Use default", Modifier.weight(1f)) { photo = null; res = Store.defaultAvatars[id] ?: 0 }
            }
        }
        GradientButton("Confirm avatar", Modifier.padding(12.dp).fillMaxWidth()) {
            Store.update(Store.identity(id).copy(avatar = res.takeIf { it != 0 }, photo = photo))
            Nav.back()
        }
    }
}

@Composable
fun SessionsScreen() {
    val (on, off) = Store.agents.partition { Store.connected(it.id) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Agent Sessions", "Local connection state") {
            IconAction(Icons.Outlined.Refresh, "Refresh") { Nav.snack("Local state is already current") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Section("Connected · ${on.size}")
            on.forEach { a ->
                PersonRow(a.name, "@${a.handle} · Session ${a.sessionNo}", { Avatar(a.id, 38.dp) }, { Nav.go(Screen.AgentProfile(a.id)) }) { Dot(true) }
            }
            Section("Disconnected · ${off.size}")
            off.forEach { a ->
                PersonRow(
                    a.name, "@${a.handle} · " + (a.sessionNo?.let { "Session $it expired" } ?: "No session"),
                    { Avatar(a.id, 44.dp) }, { Nav.go(Screen.AgentProfile(a.id)) },
                ) { ReconnectChip(a.id) }
            }
            Note("This is local session state only. Musenger does not claim native Muse presence or online status.", Icons.Outlined.VerifiedUser)
        }
        SoftButton("Manage accounts", Modifier.padding(12.dp).fillMaxWidth()) { Nav.go(Screen.Accounts) }
    }
}

@Composable
fun ReconnectChip(agentId: String) {
    Box(
        Modifier.clip(CircleShape).background(Accent).clickable {
            Nav.go(Screen.SessionLogin(agentId))
        }.padding(horizontal = 12.dp, vertical = 6.dp),
    ) { Text("Login", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}
