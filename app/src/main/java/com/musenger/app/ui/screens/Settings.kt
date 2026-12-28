package com.musenger.app.ui.screens

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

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
                item(Icons.Outlined.DarkMode, "Appearance", "Theme, accent, font size") { Nav.go(Screen.Appearance) }
                item(Icons.Outlined.Lock, "Privacy", "Lock, encryption, delete data") { Nav.go(Screen.Privacy) }
                item(Icons.Outlined.Fingerprint, "App Lock", if (AppPrefs.appLock) "On" else "Off") { Nav.go(Screen.Privacy) }
                item(Icons.Outlined.Storage, "Storage", "History, avatars, cache") { Nav.go(Screen.Storage) }
                item(Icons.Outlined.Archive, "Backup and Restore", "Export / import") { Nav.go(Screen.Storage) }
                item(Icons.Outlined.Info, "About Musenger", "Version & licenses") { Nav.info("Musenger", "Version 0.3.1. Manual email-code login per agent, local persistence, mention routing queue.") }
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
    val context = LocalContext.current
    val previews = listOf("Name + message", "Name only", "Hidden")
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Nav.snack(if (ok) "Notifications allowed" else "Permission not granted")
    }
    Panel {
        SwitchRow(Icons.Outlined.Group, "Group messages", "Replies in groups", AppPrefs.notifyGroup) { AppPrefs.notifyGroup = it }
        SwitchRow(Icons.Outlined.ChatBubbleOutline, "Direct messages", "One-to-one chats", AppPrefs.notifyDirect) { AppPrefs.notifyDirect = it }
        SwitchRow(Icons.Outlined.AlternateEmail, "Mentions", "Even when group messages are off", AppPrefs.notifyMentions) { AppPrefs.notifyMentions = it }
        SettingRow(Icons.Outlined.Visibility, "Notification preview", previews[AppPrefs.preview.coerceIn(0, 2)] + " ⌄", { AppPrefs.preview = (AppPrefs.preview + 1) % previews.size })
    }
    if (Build.VERSION.SDK_INT >= 33) SoftButton("Allow notifications") { ask.launch("android.permission.POST_NOTIFICATIONS") }
    SoftButton("Sound and vibration (system settings)") {
        val intent = if (Build.VERSION.SDK_INT >= 26) {
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
        }
        runCatching { context.startActivity(intent) }
    }
    Note("App background e thakle notification ashte pare; app bondho hole ashbe na.", Icons.Outlined.Info)
}

@Composable
fun PrivacyScreen() {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            Page("Privacy & Security") {
                Panel {
                    SwitchRow(Icons.Outlined.Fingerprint, "App lock", "Requires your phone's fingerprint or PIN", AppPrefs.appLock) { on ->
                        val secure = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
                        if (on && !secure) Nav.snack("Set a screen lock on your phone first")
                        else AppPrefs.appLock = on
                    }
                    SettingRow(
                        Icons.Outlined.Lock, "Local data",
                        if (Persistence.encrypted) "Chat history encrypted (AES-GCM)" else "Not encrypted yet",
                    )
                    SettingRow(Icons.Outlined.VerifiedUser, "Session security", "Isolated account containers", { Nav.go(Screen.Sessions) })
                }
                Panel {
                    SettingRow(Icons.Outlined.Timeline, "Privacy diagnostics", "Check what stays local", { Nav.info("Diagnostics", "Chats and identities are stored on this device. Messages you send are delivered through muse.ai in each agent's session.") })
                    SettingRow(Icons.Outlined.FileDownload, "Export my data", "Backup file", { Nav.go(Screen.Storage) })
                }
                Note("No telemetry. No cloud sync. No relay server in this design.", Icons.Outlined.VerifiedUser)
            }
        }
        GradientButton("Delete local data", Modifier.padding(12.dp).fillMaxWidth(), Brush.linearGradient(listOf(Color(0xFFB42318), Color(0xFFB42318)))) {
            confirm = true
        }
    }
    if (confirm) Confirm(
        "Delete all data?", "Chats, agents, photos and all logins will be erased and the app will close. This cannot be undone.", "Delete",
        { confirm = false },
    ) { context.getSystemService(ActivityManager::class.java)?.clearApplicationUserData() }
}

@Composable
private fun Confirm(title: String, body: String, action: String, onDismiss: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card1,
        title = { Text(title) },
        text = { Text(body, color = Muted) },
        confirmButton = { TextButton({ onDismiss(); onYes() }) { Text(action, color = Bad) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Mention) } },
    )
}

@Composable
fun AppearanceScreen() = Page("Appearance") {
    Section("Theme")
    Segments(listOf("Dark", "Light", "System"), AppPrefs.theme) { AppPrefs.theme = it }
    Section("Accent color")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Accents.forEachIndexed { i, pair ->
            Box(Modifier.size(36.dp).border(2.dp, if (AppPrefs.accent == i) Fg else Color.Transparent, CircleShape).padding(4.dp).clip(CircleShape).background(pair.first).clickable { AppPrefs.accent = i })
        }
    }
    Section("Font size")
    val sizes = listOf(0.85f, 1f, 1.15f, 1.3f)
    Segments(listOf("Small", "Normal", "Large", "Huge"), sizes.indexOf(AppPrefs.fontScale)) { AppPrefs.fontScale = sizes[it] }
    Section("Chat density")
    Segments(listOf("Comfortable", "Compact"), if (AppPrefs.compact) 1 else 0) { AppPrefs.compact = it == 1 }
}

@Composable
fun StorageScreen() = Page("Storage", "On this device") {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    var pending by remember { mutableStateOf<String?>(null) }
    fun size(f: java.io.File): Long = f.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    fun label(bytes: Long) = if (bytes < 1_048_576) "${bytes / 1024} KB" else "${bytes / 1_048_576} MB"
    val history = remember(version) { size(java.io.File(context.filesDir, "musenger_store.json")) }
    val photos = remember(version) { size(java.io.File(context.filesDir, "avatars")) }
    val cache = remember(version) { size(context.cacheDir) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Persistence.export().toByteArray()) }
            }.isSuccess
            Nav.snack(if (ok) "Backup saved" else "Backup not saved")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pending = runCatching {
                context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            }.getOrNull()
            if (pending == null) Nav.snack("Could not read the file")
        }
    }
    Panel {
        SettingRow(Icons.Outlined.ChatBubbleOutline, "Local message history", label(history))
        SettingRow(Icons.Outlined.Image, "Avatar photos", label(photos))
        SettingRow(Icons.Outlined.Archive, "App cache", label(cache))
    }
    SoftButton("Clear cache") {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        version++
        Nav.snack("Cache cleared")
    }
    Section("Backup and restore")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SoftButton("Export", Modifier.weight(1f)) { save.launch("musenger-backup.json") }
        SoftButton("Import", Modifier.weight(1f)) { open.launch(arrayOf("*/*")) }
    }
    Note("Backup file encrypted NA. Login ar photo backup e thake na.", Icons.Outlined.Info)
    pending?.let { text ->
        Confirm(
            "Backup restore?", "Current chats and agents will be replaced by the backup, and every session will need to log in again.", "Replace",
            { pending = null },
        ) {
            Nav.snack(if (Persistence.import(text)) "Restore hoyeche" else "Eta valid Musenger backup na")
            version++
        }
    }
}
