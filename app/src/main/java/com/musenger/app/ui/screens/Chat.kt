package com.musenger.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.model.Message
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*

/** Only ids that exist in the local registry are highlighted. */
fun rich(text: String, onOwn: Boolean = false): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in Regex("<@([a-z0-9_]+)>").findAll(text)) {
        append(text.substring(last, m.range.first))
        val bg = if (onOwn) Color.White.copy(alpha = 0.25f) else Purple.copy(alpha = 0.28f)
        val fg = if (onOwn) Color.White else Color(0xFFC4BAFF)
        withStyle(SpanStyle(color = fg, background = bg, fontWeight = FontWeight.Bold)) {
            append("@" + Store.handleOf(m.groupValues[1]))
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(
    m: Message,
    showName: Boolean = true,
    highlighted: Boolean = false,
    onTap: () -> Unit = {},
    onHold: () -> Unit = {},
    onSwipe: () -> Unit = {},
) {
    val own = m.senderId == ME
    var drag by remember { mutableStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().background(if (highlighted) Purple.copy(alpha = 0.14f) else Color.Transparent)
            .pointerInput(m.id) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = { if (drag < -80f) onSwipe() },
                ) { _, amount -> drag += amount }
            },
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!own) { Avatar(m.senderId, 30.dp); Spacer(Modifier.width(6.dp)) }
        val shape = RoundedCornerShape(18.dp, 18.dp, if (own) 4.dp else 18.dp, if (own) 18.dp else 4.dp)
        Column(
            Modifier.widthIn(max = 280.dp).width(IntrinsicSize.Max).clip(shape)
                .background(if (own) Accent else SolidColor(Card2))
                .combinedClickable(onClick = onTap, onLongClick = onHold)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            if (!own && showName) Text(Store.identity(m.senderId).name, color = Mention, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            m.replyTo?.let { Store.message(it) }?.let { q ->
                Row(
                    Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.10f)).height(IntrinsicSize.Min),
                ) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(if (own) Color.White else Mention))
                    Text(
                        Store.identity(q.senderId).name + " · " + Store.plain(q.text),
                        fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(8.dp),
                    )
                }
            }
            Text(rich(m.text, own), fontSize = 15.sp, lineHeight = 21.sp)
            Text(
                if (Store.sentThisSession(m.id)) "Queued locally" else m.time,
                fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@Composable
fun Composer(value: String, onValue: (String) -> Unit, placeholder: String, onSend: () -> Unit) {
    HorizontalDivider(color = Line)
    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.Outlined.AttachFile, "Attach", Muted) { Nav.snack("Attachments are not part of this demo") }
        Field(value, onValue, placeholder, Modifier.weight(1f), round = 24.dp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(46.dp).clip(CircleShape).background(Accent).clickable(onClick = onSend), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.Send, "Send", tint = Color.White)
        }
    }
}

private fun replyTarget(m: Message) = if (m.id == 6) 12 else m.id

@Composable
fun ChatScreen(id: String, highlight: Int?) {
    val c = Store.conversation(id)
    if (c == null) { LaunchedEffect(Unit) { Nav.back() }; return }
    var draft by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf<Message?>(null) }
    val list = Store.messages.filter { it.conversationId == id }
    val state = rememberLazyListState()
    LaunchedEffect(list.size) {
        val at = list.indexOfFirst { it.id == highlight }
        if (list.isNotEmpty()) state.scrollToItem(if (at >= 0) at else list.lastIndex)
    }
    LaunchedEffect(id) { Store.markRead(id) }
    val other = c.memberIds.first { it != ME }
    val token = draft.substringAfterLast(' ')
    val mentioning = c.isGroup && token.startsWith("@")

    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = titleOf(c),
            subtitle = if (c.isGroup) "${c.memberIds.size} members · you + ${c.memberIds.size - 1} agents"
            else "@${Store.identity(other).handle} · Session ${Store.status(other).lowercase()}",
            leading = { if (c.isGroup) Letter(c.title, 40.dp) else Avatar(other, 40.dp) },
            onTitle = { Nav.go(if (c.isGroup) Screen.GroupInfo(id) else Screen.AgentProfile(other)) },
        ) { IconAction(Icons.Outlined.Search, "Search in chat") { Nav.go(Screen.ConversationSearch(id)) } }

        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(list, key = { _, m -> m.id }) { i, m ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (i == 0) {
                            Text("Today", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(bottom = 10.dp).clip(CircleShape).background(Card1).padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                        Bubble(m, highlighted = m.id == highlight, onHold = { menu = m }, onSwipe = { Nav.go(Screen.Thread(replyTarget(m))) })
                    }
                }
                item {
                    Centered(if (c.isGroup) "Long-press a message for details and reply. Mentions resolve through the local identity registry." else "← Swipe a message to reply")
                }
            }
            if (mentioning) {
                val q = token.drop(1)
                val people = (Store.agents + Store.identity(ME)).filter { it.id in c.memberIds && (it.handle.startsWith(q, true) || it.name.startsWith(q, true)) }
                fun pick(handle: String) { draft = draft.dropLast(token.length) + "@$handle " }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 390.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(Surface1)
                        .border(1.dp, Line, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Section("Mention")
                    people.forEach { p -> PersonRow(p.name, "@${p.handle}", { Avatar(p.id, 36.dp) }, { pick(p.handle) }) }
                    if (EVERYONE.startsWith(q, true)) PersonRow("Everyone", "@everyone · all members", { Letter("E", 36.dp) }, { pick(EVERYONE) })
                }
            }
        }
        Composer(draft, { draft = it }, "Message " + if (c.isGroup) c.title else "@${Store.identity(other).handle}") {
            Store.send(id, draft)
            draft = ""
        }
    }

    menu?.let { m ->
        AlertDialog(
            onDismissRequest = { menu = null },
            containerColor = Card1,
            title = { Text("Message") },
            text = { Text(Store.plain(m.text), color = Muted) },
            confirmButton = { TextButton({ menu = null; Nav.go(Screen.Thread(replyTarget(m))) }) { Text("Reply", color = Mention) } },
            dismissButton = { TextButton({ menu = null; Nav.go(Screen.Details(m.id)) }) { Text("Details", color = Mention) } },
        )
    }
}

@Composable
fun ThreadScreen(rootId: Int) {
    val root = Store.message(rootId) ?: return
    var draft by rememberSaveable { mutableStateOf("") }
    val thread = remember(Store.messages.size) {
        val ids = mutableSetOf(rootId)
        val out = mutableListOf(root)
        Store.messages.forEach { if (it.replyTo in ids) { ids.add(it.id); out.add(it) } }
        out
    }
    val title = if (root.conversationId == DEMO_THREAD) "Team Core" else Store.conversation(root.conversationId)?.let { titleOf(it) } ?: "Chat"
    Column(Modifier.fillMaxSize()) {
        TopBar(title, "Reply thread", leading = { Letter(title, 40.dp) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            thread.forEachIndexed { i, m ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    if (i > 0) { Box(Modifier.padding(start = 14.dp, end = 12.dp).width(2.dp).fillMaxHeight().background(Purple.copy(alpha = 0.5f))) }
                    Box(Modifier.weight(1f)) { Bubble(m) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Card2).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Replying to ${Store.identity(root.senderId).name} · ${Store.plain(root.text)}",
                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            IconAction(Icons.Outlined.Close, "Cancel reply") { Nav.back() }
        }
        Composer(draft, { draft = it }, "Reply...") {
            Store.send(root.conversationId, draft, rootId)
            draft = ""
        }
    }
}
