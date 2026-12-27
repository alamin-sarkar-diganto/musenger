package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.model.Message
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

private fun marked(text: String, query: String): AnnotatedString = buildAnnotatedString {
    append("“")
    var from = 0
    while (query.isNotEmpty()) {
        val at = text.indexOf(query, from, ignoreCase = true)
        if (at < 0) break
        append(text.substring(from, at))
        withStyle(SpanStyle(color = Color.White, background = Blue.copy(alpha = 0.4f))) { append(text.substring(at, at + query.length)) }
        from = at + query.length
    }
    append(text.substring(from))
    append("”")
}

@Composable
private fun Hit(m: Message, query: String, selected: Boolean = false, onClick: () -> Unit) {
    PersonRow(
        Store.identity(m.senderId).name + if (selected) "  ◂" else "",
        marked(Store.plain(m.text), query), { Avatar(m.senderId, 40.dp) }, onClick,
    ) { Text(m.time, color = Muted, fontSize = 12.sp) }
}

@Composable
fun GlobalSearchScreen() {
    var query by rememberSaveable { mutableStateOf("blueprint") }
    var tab by rememberSaveable { mutableStateOf(0) }
    val q = query.trim()
    val messages = if (q.isEmpty()) emptyList() else Store.searchable().filter { Store.plain(it.text).contains(q, true) }
    val groups = Store.conversations.filter { c ->
        c.isGroup && q.isNotEmpty() && (c.title.contains(q, true) || messages.any { it.conversationId == c.id })
    }
    val agents = Store.agents.filter { q.isNotEmpty() && (it.name.contains(q, true) || "@${it.handle}".contains(q, true)) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Search") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Field(query, { query = it }, "Search", icon = Icons.Outlined.Search)
            Segments(listOf("Messages", "Groups", "Agents"), tab, Modifier.padding(vertical = 4.dp)) { tab = it }
            if (tab == 0 && messages.isNotEmpty()) {
                Section("Messages")
                messages.forEach { m -> Hit(m, q) { if (Store.conversation(m.conversationId) != null) Nav.go(Screen.Chat(m.conversationId)) } }
            }
            if (tab != 2 && groups.isNotEmpty()) {
                Section("Groups")
                groups.forEach { c -> PersonRow(c.title, "${c.memberIds.size} members", { Letter(c.title, 40.dp) }, { Nav.go(Screen.Chat(c.id)) }) }
            }
            if (tab != 1 && agents.isNotEmpty()) {
                Section("Agents")
                agents.forEach { a -> PersonRow(a.name, "@${a.handle} · ${Store.status(a.id)}", { Avatar(a.id, 40.dp) }, { Nav.go(Screen.AgentProfile(a.id)) }) }
            }
            val empty = listOf(messages.isEmpty() && groups.isEmpty() && agents.isEmpty(), groups.isEmpty(), agents.isEmpty())[tab]
            if (empty) Centered(if (q.isEmpty()) "Type to search local data" else "No results")
        }
    }
}

@Composable
fun ConversationSearchScreen(id: String) {
    val c = Store.conversation(id) ?: return
    var query by rememberSaveable { mutableStateOf(if (id == TEAM) "audit" else "") }
    var index by rememberSaveable { mutableStateOf(0) }
    val q = query.trim()
    val hits = if (q.isEmpty()) emptyList() else Store.searchable().filter { it.conversationId == id && Store.plain(it.text).contains(q, true) }
    val current = if (hits.isEmpty()) 0 else index.mod(hits.size)
    Column(Modifier.fillMaxSize()) {
        TopBar("Search in ${titleOf(c)}", "${hits.size} results") { IconAction(Icons.Outlined.Close, "Close") { Nav.back() } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Field(query, { query = it; index = 0 }, "Search messages", icon = Icons.Outlined.Search)
            hits.forEachIndexed { i, m -> Hit(m, q, i == current) { index = i } }
            Note("Search runs over local message history on this device.", Icons.Outlined.Lock)
        }
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("Previous", Modifier.weight(1f)) { index = current - 1 }
            SoftButton("Next", Modifier.weight(1f)) { index = current + 1 }
        }
    }
}
