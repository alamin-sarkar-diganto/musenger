package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

@Composable
fun NewGroupScreen() {
    var name by rememberSaveable { mutableStateOf("Team Core") }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf("agent_01,agent_02,agent_03") }
    val selected = picked.split(",").filter { it.isNotEmpty() }
    Column(Modifier.fillMaxSize()) {
        TopBar("New Group") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().clickable { Nav.snack("Group avatar picking is not part of this demo") }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Card2).border(1.dp, Line, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Group, null, tint = Mention, modifier = Modifier.size(30.dp))
                }
                Text("Choose group avatar", color = Mention, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Text("Group name", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Muted)
            Field(name, { name = it }, "Group name")
            Field(query, { query = it }, "Search agents", icon = Icons.Outlined.Search)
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
                val id = Store.createGroup(name.trim(), selected)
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
    var mentionsOnly by rememberSaveable { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Group Info") { IconAction(Icons.Outlined.Edit, "Edit") { Nav.snack("Group editing is not part of this demo") } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Letter(c.title, 56.dp)
                Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Text("${c.memberIds.size} members · Created locally", color = Muted, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Outlined.Search, "Search", Modifier.weight(1f)) { Nav.go(Screen.ConversationSearch(id)) }
                ActionTile(Icons.Outlined.NotificationsNone, if (muted) "Unmute" else "Mute", Modifier.weight(1f)) {
                    muted = !muted
                    Nav.snack(if (muted) "Group muted (local demo)" else "Group unmuted (local demo)")
                }
                ActionTile(Icons.Outlined.FileDownload, "Export", Modifier.weight(1f)) { Nav.snack("Demo build: nothing was exported") }
            }
            Section("Members")
            c.memberIds.forEach { m ->
                val who = Store.identity(m)
                PersonRow(
                    who.name, "@${who.handle} · " + if (m == ME) "You" else Store.status(m), { Avatar(m, 38.dp) },
                    { if (m == ME) Nav.go(Screen.UserProfile) else Nav.go(Screen.AgentProfile(m)) },
                ) { if (m != ME) Dot(Store.connected(m)) }
            }
            SettingRow(Icons.Outlined.NotificationsNone, "Notifications", if (mentionsOnly) "Mentions only" else "All messages") {
                Toggle(mentionsOnly) { mentionsOnly = it }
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
}
