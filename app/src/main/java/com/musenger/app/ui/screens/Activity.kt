package com.musenger.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.model.Delivery
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

private data class Event(
    val sender: String,
    val where: String,
    val text: String,
    val time: String,
    val mention: Boolean,
    val conversation: String,
    val messageId: Int? = null,
)

@Composable
fun FeedScreen() {
    var tab by rememberSaveable { mutableStateOf(1) }
    val events = Store.messages.reversed().filterNot { Store.isJunk(it) }.map { m ->
        Event(
            m.senderId,
            Store.conversation(m.conversationId)?.let { it.title.ifEmpty { "Direct message" } } ?: "Left group",
            m.text, m.time, m.text.contains("<@$ME>") || m.text.contains("<@$EVERYONE>"), m.conversationId, m.id,
        )
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Activity", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconAction(Icons.Outlined.Search, "Search") { Nav.go(Screen.Search) }
        }
        Segments(listOf("All activity", "Mentions"), tab, Modifier.padding(12.dp)) { tab = it }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            // Mentions tab: everything that mentions you, directly or through @everyone.
            events.filter { tab == 0 || it.mention }.forEach { e ->
                PersonRow(
                    Store.identity(e.sender).name, "${e.where} · “${Store.plain(e.text)}”", { Avatar(e.sender, 40.dp) },
                    { if (Store.conversation(e.conversation) != null) Nav.go(Screen.Chat(e.conversation, e.messageId)) else Nav.snack("That conversation was removed") },
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(e.time, color = Muted, fontSize = 12.sp)
                        if (e.mention) {
                            Box(Modifier.size(20.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) { Text("@", color = Color.White, fontSize = 12.sp) }
                        }
                    }
                }
            }
            if (events.isEmpty()) Note("No activity yet. Send a message with @mention, queued tasks will show here.")
            Store.executions.reversed().forEach { e ->
                val agent = Store.identity(e.agentId)
                PersonRow(agent.name, when {
                    e.state == "QUEUED" -> "Task queued"
                    e.state.startsWith("SENDING") -> "Sending"
                    e.state == "SENT_WAITING_REPLY" -> "Waiting for reply"
                    e.state == "REPLIED" -> "Replied"
                    e.state.startsWith("FAILED") -> "Failed: " + e.state.removePrefix("FAILED:")
                    e.state.startsWith("UNKNOWN") -> "Unconfirmed: " + e.state.removePrefix("UNKNOWN:")
                    else -> "No reply needed"
                }, { Avatar(e.agentId, 40.dp) },
                    {
                        val m = Store.message(e.messageId)
                        if (!Store.connected(e.agentId)) Nav.go(Screen.SessionLogin(e.agentId))
                        else if (m != null) Nav.go(Screen.Chat(m.conversationId, m.id))
                    }) {
                    Pill(if (Store.connected(e.agentId)) "Connected" else "Login needed",
                        if (Store.connected(e.agentId)) Good else Warn)
                }
            }
            Note("Event history is local. No fabricated read or presence events.")
        }
        BottomNav(Screen.Feed)
    }
}

@Composable
fun DetailsScreen(messageId: Int) {
    val m = Store.message(messageId) ?: return
    val conversation = Store.conversation(m.conversationId)
    val recipients = (conversation?.memberIds ?: listOf(ME, "agent_01")).filter { it != m.senderId }
    fun state(id: String): Delivery {
        val e = Store.executions.lastOrNull { it.messageId == m.id && it.agentId == id }
        val s = e?.state ?: return Delivery.UNKNOWN
        return when {
            s == "QUEUED" -> Delivery.QUEUED
            s.startsWith("SENDING") || s == "SENT_WAITING_REPLY" -> Delivery.ATTEMPTED
            s == "REPLIED" -> Delivery.VERIFIED
            s.startsWith("FAILED") -> Delivery.FAILED
            else -> Delivery.UNKNOWN
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Message Details")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Panel(Modifier.padding(bottom = 4.dp)) {
                Box(Modifier.padding(8.dp)) { Bubble(m) }
                val who = Store.identity(m.senderId)
                Text("${m.time} · ${who.name} @${who.handle}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp))
            }
            Section("Delivery by recipient")
            recipients.filter { it != ME }.forEach { r ->
                val who = Store.identity(r)
                val d = state(r)
                PersonRow(who.name, "@${who.handle}", { Avatar(r, 40.dp) }) {
                    when (d) {
                        Delivery.VERIFIED -> Pill(d.label, Good, Icons.Outlined.Check)
                        Delivery.ATTEMPTED -> Pill(d.label, Warn, Icons.Outlined.Schedule)
                        Delivery.FAILED -> Pill(d.label, Bad, Icons.Outlined.Close)
                        Delivery.QUEUED -> Pill(d.label, Muted, Icons.Outlined.Schedule)
                        Delivery.UNKNOWN -> Pill(d.label, Muted, Icons.Outlined.Info)
                    }
                }
            }
            Panel {
                val q = m.replyTo?.let { Store.message(it) }?.takeUnless { Store.isJunk(it) }
                SettingRow(
                    Icons.Outlined.ChatBubbleOutline, "Reply reference",
                    q?.let { "Replying to ${Store.identity(it.senderId).name} · ${it.time}" } ?: "Not a reply",
                )
            }
            Note("Honest states only: queued, attempted, verified, failed or unknown. Never fake read receipts.", Icons.Outlined.VerifiedUser)
        }
    }
}
