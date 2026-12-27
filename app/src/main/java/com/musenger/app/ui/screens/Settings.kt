package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

/** Local preferences. Theme and accent currently show selection only. */
private object Prefs {
    var group by mutableStateOf(true)
    var direct by mutableStateOf(true)
    var mentions by mutableStateOf(true)
    var sound by mutableStateOf(true)
    var vibration by mutableStateOf(false)
    var preview by mutableStateOf(0)
    var biometric by mutableStateOf(true)
    var protection by mutableStateOf(true)
    var theme by mutableStateOf(0)
    var accent by mutableStateOf(0)
    var font by mutableStateOf(0.45f)
    var density by mutableStateOf(0)
    var cache by mutableStateOf(31)
}

@Composable
private fun Chevron() = Icon(Icons.Outlined.ChevronRight, null, tint = Muted)

@Composable
fun SettingsScreen() {
    val me = Store.identity(ME)
    @Composable
    fun item(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) =
        SettingRow(icon, title, subtitle, onClick) { Chevron() }
    Column(Modifier.fillMaxSize()) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PersonRow(me.name, "@${me.handle} · ${me.description}", { Avatar(ME, 48.dp) }, { Nav.go(Screen.UserProfile) }) { Chevron() }
            Panel {
                item(Icons.Outlined.PersonOutline, "Accounts", "${Store.sessions.size} Muse sessions") { Nav.go(Screen.Accounts) }
                item(Icons.Outlined.VerifiedUser, "Sessions", "Isolated containers") { Nav.go(Screen.Sessions) }
                item(Icons.Outlined.NotificationsNone, "Notifications", "Mentions & messages") { Nav.go(Screen.Notifications) }
                item(Icons.Outlined.DarkMode, "Appearance", "Dark · Purple-blue accent") { Nav.go(Screen.Appearance) }
                item(Icons.Outlined.Lock, "Privacy", "Local data & diagnostics") { Nav.go(Screen.Privacy) }
                item(Icons.Outlined.Fingerprint, "App Lock", "Biometric") { Nav.info("App Lock", "No biometric lock is active yet.") }
                item(Icons.Outlined.Storage, "Storage", "History, avatars, cache") { Nav.go(Screen.Storage) }
                item(Icons.Outlined.Archive, "Backup and Restore", "Export / import") { Nav.info("Backup and Restore", "Export/import is not available yet. Local data is stored on this device.") }
                item(Icons.Outlined.Info, "About Musenger", "Version & licenses") { Nav.info("Musenger", "Version 0.1.0-engine. Manual email-code login per agent, local persistence, mention routing queue.") }
            }
        }
        BottomNav(Screen.Settings)
    }
}

@Composable
fun AccountsScreen() {
    fun add() {
        Store.addSession()
        Nav.snack("Empty session added. Login manually to connect it.")
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Accounts", "Multiple Muse sessions") { IconAction(Icons.Outlined.Add, "Add account") { add() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Store.sessions.toList().forEach { s ->
                val agent = Store.agents.firstOrNull { it.sessionNo == s.number }
                PersonRow(
                    "Session ${s.number}", "${agent?.name ?: "Unassigned"} · Isolated container",
                    { if (agent != null) Avatar(agent.id, 44.dp) else Letter("?", 44.dp) },
                ) {
                    if (s.connected) Pill("Connected", Good) else if (agent != null) ReconnectChip(agent.id)
                    IconAction(Icons.Outlined.DeleteOutline, "Remove", Muted) {
                        Store.removeSession(s.number)
                        Nav.snack("Session ${s.number} removed locally")
                    }
                }
            }
            Note("Removing an account deletes its session container. Local chat history stays until you delete it.", Icons.Outlined.VerifiedUser)
        }
        GradientButton("Add account", Modifier.padding(12.dp).fillMaxWidth()) { add() }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, value: Boolean, onChange: (Boolean) -> Unit) =
    SettingRow(icon, title, subtitle) { Toggle(value, onChange) }

@Composable
private fun Page(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title, subtitle)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun NotificationsScreen() = Page("Notifications") {
    val previews = listOf("Name + message", "Name only", "Hidden")
    Panel {
        SwitchRow(Icons.Outlined.Group, "Group messages", "All group activity", Prefs.group) { Prefs.group = it }
        SwitchRow(Icons.Outlined.ChatBubbleOutline, "Direct messages", "One-to-one chats", Prefs.direct) { Prefs.direct = it }
        SwitchRow(Icons.Outlined.AlternateEmail, "Mentions", "When @${Store.identity(ME).handle} or @everyone is used", Prefs.mentions) { Prefs.mentions = it }
    }
    Panel {
        SwitchRow(Icons.Outlined.VolumeUp, "Sound", "Default tone", Prefs.sound) { Prefs.sound = it }
        SwitchRow(Icons.Outlined.NotificationsNone, "Vibration", "Short pulse", Prefs.vibration) { Prefs.vibration = it }
        SettingRow(Icons.Outlined.Visibility, "Notification preview", previews[Prefs.preview] + " ⌄", { Prefs.preview = (Prefs.preview + 1) % previews.size })
    }
    Note("Preview can be hidden so message text never shows on the lock screen.", Icons.Outlined.Lock)
}

@Composable
fun PrivacyScreen() {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            Page("Privacy & Security") {
                Panel {
                    SwitchRow(Icons.Outlined.Fingerprint, "Biometric app lock", "Require fingerprint to open", Prefs.biometric) {
                        Prefs.biometric = it
                        Nav.snack("No lock is enforced yet")
                    }
                    SwitchRow(Icons.Outlined.Lock, "Local data protection", "Encrypted on-device storage", Prefs.protection) {
                        Prefs.protection = it
                        Nav.snack("Stored locally on this device, not encrypted yet")
                    }
                    SettingRow(Icons.Outlined.VerifiedUser, "Session security", "Isolated account containers", { Nav.go(Screen.Sessions) })
                }
                Panel {
                    SettingRow(Icons.Outlined.Timeline, "Privacy diagnostics", "Check what stays local", { Nav.info("Diagnostics", "Network is used only inside the manual login session. Chats and identities stay on this device.") })
                    SettingRow(Icons.Outlined.FileDownload, "Export my data", "Chats, identities, settings", { Nav.snack("Export is not available yet") })
                }
                Note("No telemetry. No cloud sync. No relay server in this design.", Icons.Outlined.VerifiedUser)
            }
        }
        GradientButton("Delete local data", Modifier.padding(12.dp).fillMaxWidth(), Brush.linearGradient(listOf(Color(0xFFB42318), Color(0xFFB42318)))) {
            Nav.info("Delete local data", "Local data is stored on this device. Delete is not available yet.")
        }
    }
}

@Composable
fun AppearanceScreen() = Page("Appearance") {
    Section("Theme")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("Dark", "Light", "System").forEachIndexed { i, label ->
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(Card1).border(1.dp, if (Prefs.theme == i) Purple else Line, shape)
                    .clickable { Prefs.theme = i; if (i > 0) Nav.snack("Dark theme only for now") }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(if (i == 1) Color.White else if (i == 0) Bg else Muted), contentAlignment = Alignment.BottomEnd) {
                    Box(Modifier.padding(8.dp).size(28.dp, 12.dp).clip(CircleShape).background(Blue))
                }
                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (Prefs.theme == i) "✓" else " ", color = Mention)
            }
        }
    }
    Section("Accent color")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Purple, Color(0xFF35D9C6), Color(0xFFB4490A), Color(0xFFB4236C), Color(0xFF344055)).forEachIndexed { i, color ->
            Box(Modifier.size(36.dp).border(2.dp, if (Prefs.accent == i) Purple else Color.Transparent, CircleShape).padding(4.dp).clip(CircleShape).background(color).clickable { Prefs.accent = i })
        }
    }
    Section("Font size")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("A", fontSize = 12.sp)
        Slider(Prefs.font, { Prefs.font = it }, Modifier.weight(1f).padding(horizontal = 10.dp))
        Text("A", fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
    Section("Chat density")
    Segments(listOf("Comfortable", "Compact"), Prefs.density) { Prefs.density = it }
    Section("Preview")
    val size = (12f + Prefs.font * 7f).sp
    val pad = if (Prefs.density == 0) 12.dp else 6.dp
    Panel {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.Bottom) {
            Avatar("agent_01", 28.dp)
            Column(Modifier.padding(start = 6.dp).clip(RoundedCornerShape(16.dp)).background(Card2).padding(pad)) {
                Text(Store.identity("agent_01").name, color = Mention, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Preview bubble — @${Store.identity("agent_01").handle}", fontSize = size)
            }
        }
        Box(Modifier.align(Alignment.End).padding(10.dp).clip(RoundedCornerShape(16.dp)).background(Accent).padding(pad)) {
            Text("Looks clean.", fontSize = size)
        }
    }
}

@Composable
fun StorageScreen() = Page("Storage", "On this device") {
    val parts = listOf(
        Triple("Messages", 59, Color(0xFF1877FF)), Triple("Avatars", 23, Color(0xFF0D9488)),
        Triple("Cache", Prefs.cache, Color(0xFFF5A524)), Triple("Attachments", 15, Color(0xFF98A2B3)),
    )
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${parts.sumOf { it.second }} MB used", fontWeight = FontWeight.Bold)
            Text("Local Musenger data · sample figures", color = Muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
                parts.filter { it.second > 0 }.forEach { Box(Modifier.weight(it.second.toFloat()).fillMaxHeight().background(it.third)) }
            }
            parts.chunked(2).forEach { row ->
                Row {
                    row.forEach { (name, mb, color) ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).background(color))
                            Text(" $name $mb MB", fontSize = 12.sp, color = Muted)
                        }
                    }
                }
            }
        }
    }
    Panel {
        SettingRow(Icons.Outlined.ChatBubbleOutline, "Local message history", "59 MB")
        SettingRow(Icons.Outlined.Image, "Avatar storage", "23 MB")
        SettingRow(Icons.Outlined.Archive, "Cached media", "${Prefs.cache} MB")
        SettingRow(Icons.Outlined.AttachFile, "Attachments", "15 MB")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SoftButton("Clear cache", Modifier.weight(1f)) { Prefs.cache = 0; Nav.snack("Sample cache figure cleared") }
        SoftButton("Export", Modifier.weight(1f)) { Nav.snack("Export is not available yet") }
    }
    GradientButton("Backup and restore") { Nav.info("Backup and Restore", "Export/import is not available yet. Local data is stored on this device.") }
}
