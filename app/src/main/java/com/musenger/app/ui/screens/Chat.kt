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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.model.Message
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*
import kotlin.math.roundToInt

/** Only ids that exist in the local registry are highlighted. */
private val mentionRegex = Regex("<@([a-z0-9_]+)>")
private val mentionQueryRegex = Regex("(?:^|[\\s(])@([A-Za-z0-9_]*)$")

fun rich(text: String, onOwn: Boolean = false, accent: Color = Mention): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in mentionRegex.findAll(text)) {
        append(text.substring(last, m.range.first))
        val bg = if (onOwn) Color.White.copy(alpha = 0.25f) else accent.copy(alpha = 0.28f)
        val fg = if (onOwn) Color.White else accent
        withStyle(SpanStyle(color = fg, background = bg, fontWeight = FontWeight.Bold)) {
            append("@" + Store.handleOf(m.groupValues[1]))
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

/**
 * Message bubble. Swipe (tene) right to reply inline in the same chat:
 * the bubble follows the finger, a reply icon is revealed, releasing past
 * the threshold arms the reply; releasing early springs back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(
    m: Message,
    showName: Boolean = true,
    highlighted: Boolean = false,
    theme: GroupTheme = GroupThemes[0],
    delivery: String? = null,
    onTap: () -> Unit = {},
    onHold: () -> Unit = {},
    onSwipeReply: () -> Unit = {},
) {
    val own = m.senderId == ME
    val ink = if (own) Color.White else Fg
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val threshold = with(density) { 64.dp.toPx() }
    val maxDrag = with(density) { 96.dp.toPx() }
    var drag by remember(m.id) { mutableFloatStateOf(0f) }
    var armed by remember(m.id) { mutableStateOf(false) }
    // Drag is read in the draw phase (graphicsLayer) so swiping never recomposes the bubble.
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(34.dp)
                .graphicsLayer { alpha = (drag / threshold).coerceIn(0f, 1f) }
                .clip(CircleShape).background(theme.accent.copy(alpha = if (armed) 0.95f else 0.4f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.Reply, "Reply", tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Row(
            Modifier.fillMaxWidth()
                .graphicsLayer { translationX = drag }
                .background(if (highlighted) theme.accent.copy(alpha = 0.14f) else Color.Transparent)
                .pointerInput(m.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f; armed = false },
                        onDragEnd = {
                            if (drag >= threshold) onSwipeReply()
                            drag = 0f; armed = false
                        },
                        onDragCancel = { drag = 0f; armed = false },
                    ) { _, amount ->
                        drag = (drag + amount).coerceIn(0f, maxDrag)
                        val nowArmed = drag >= threshold
                        if (nowArmed && !armed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        armed = nowArmed
                    }
                },
            horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (!own) { Avatar(m.senderId, 30.dp); Spacer(Modifier.width(6.dp)) }
            val shape = RoundedCornerShape(20.dp, 20.dp, if (own) 6.dp else 20.dp, if (own) 20.dp else 6.dp)
            Column(
                Modifier.widthIn(max = 300.dp).clip(shape)
                    .background(if (own) theme.ownBubble else SolidColor(theme.incoming))
                    .then(if (own) Modifier else Modifier.border(1.dp, Line.copy(alpha = 0.55f), shape))
                    .combinedClickable(onClick = onTap, onLongClick = onHold)
                    .padding(horizontal = 13.dp, vertical = if (AppPrefs.compact) 6.dp else 10.dp),
            ) {
                if (!own && showName) Text(Store.identity(m.senderId).name, color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                m.replyTo?.let { Store.message(it) }?.let { q ->
                    Row(
                        Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(ink.copy(alpha = 0.10f)),
                    ) {
                        Box(Modifier.width(3.dp).height(34.dp).background(if (own) Color.White else theme.accent))
                        Text(
                            Store.identity(q.senderId).name + " · " + Store.plain(q.text),
                            fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = ink.copy(alpha = 0.8f), modifier = Modifier.padding(8.dp),
                        )
                    }
                }
                val body = remember(m.text, own, theme.accent) { rich(m.text, own, theme.accent) }
                Text(body, color = ink, fontSize = 15.sp, lineHeight = 21.sp)
                Text(
                    if (own) delivery ?: Store.deliveryLabel(m.id) ?: m.time else m.time,
                    fontSize = 11.sp, color = ink.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.End).clickable { if (own) com.musenger.app.data.ReplyEngine.retry(m.id) },
                )
            }
        }
    }
}

/** Trailing @token at the end of the draft, e.g. "hi @re" -> "re", "hi @" -> "". Null when not mentioning. */
fun mentionQuery(draft: String): String? =
    mentionQueryRegex.find(draft)?.groupValues?.get(1)

@Composable
fun MentionSuggestions(
    draft: String,
    memberIds: List<String>,
    theme: GroupTheme,
    onPick: (String) -> Unit,
) {
    val q = mentionQuery(draft) ?: return
    val people = (Store.agents + Store.identity(ME))
        .filter { it.id in memberIds }
        .filter { q.isEmpty() || it.handle.contains(q, true) || it.name.contains(q, true) }
        .sortedWith(compareBy({ !it.handle.startsWith(q, true) }, { it.name }))
    val showEveryone = q.isEmpty() || EVERYONE.contains(q, true)
    if (people.isEmpty() && !showEveryone) return
    fun pick(handle: String) = onPick(draft.dropLast(q.length + 1) + "@$handle ")
    Column(
        Modifier.fillMaxWidth().heightIn(max = 320.dp)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Section("Mention")
        if (showEveryone) {
            PersonRow("Everyone", "@everyone · all members in this group", { Letter("E", 36.dp) }, { pick(EVERYONE) })
        }
        people.forEach { p ->
            PersonRow(
                p.name + if (p.id == ME) " (you)" else "",
                "@${p.handle}" + if (p.id == ME) "" else " · ${Store.status(p.id)}",
                { Avatar(p.id, 36.dp) },
                { pick(p.handle) },
            )
        }
    }
}

@Composable
fun ReplyBar(target: Message, theme: GroupTheme, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Card2).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Reply, null, tint = theme.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text("Replying to ${Store.identity(target.senderId).name}", fontSize = 12.sp, color = theme.accent, fontWeight = FontWeight.Bold)
            Text(Store.plain(target.text), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted)
        }
        IconAction(Icons.Outlined.Close, "Cancel reply") { onCancel() }
    }
}

@Composable
fun Composer(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    theme: GroupTheme = GroupThemes[0],
    onSend: () -> Unit,
) {
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp))
            .background(Surface1.copy(alpha = 0.92f)).border(1.dp, Line.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(Icons.Outlined.AttachFile, "Attach", Muted) { Nav.snack("Attachments are not available yet") }
        Field(value, onValue, placeholder, Modifier.weight(1f), round = 24.dp)
        Spacer(Modifier.width(6.dp))
        val ready = value.isNotBlank()
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (ready) theme.ownBubble else SolidColor(Card2))
                .clickable(enabled = ready, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.Send, "Send", tint = if (ready) Color.White else Muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ChatScreen(id: String, highlight: Int?) {
    val c = Store.conversation(id)
    if (c == null) { LaunchedEffect(Unit) { Nav.back() }; return }
    val theme = groupTheme(c.themeId)
    var menu by remember { mutableStateOf<Message?>(null) }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    // Derived so typing / unrelated state never re-filters or recomposes the list.
    val list by remember(id) { derivedStateOf { Store.messages.filter { it.conversationId == id } } }
    val labels by remember { derivedStateOf { Store.executions.groupBy { it.messageId } } }
    val state = rememberLazyListState()
    var jumped by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(list.size) {
        val at = if (jumped) -1 else list.indexOfFirst { it.id == highlight }
        jumped = true
        if (list.isNotEmpty()) state.scrollToItem(if (at >= 0) at else list.lastIndex)
        Store.markRead(id)
    }
    val other = c.memberIds.firstOrNull { it != ME } ?: ME

    Column(Modifier.fillMaxSize().background(theme.background)) {
        TopBar(
            title = titleOf(c),
            subtitle = if (c.isGroup) "${c.memberIds.size} members · ${theme.name} theme"
            else "@${Store.identity(other).handle} · Session ${Store.status(other).lowercase()}",
            leading = { if (c.isGroup) GroupAvatar(c, 40.dp) else Avatar(other, 40.dp) },
            onTitle = { Nav.go(if (c.isGroup) Screen.GroupInfo(id) else Screen.AgentProfile(other)) },
        ) {
            if (c.isGroup) IconAction(Icons.Outlined.Palette, "Group theme") { Nav.go(Screen.GroupInfo(id)) }
            IconAction(Icons.Outlined.Search, "Search in chat") { Nav.go(Screen.ConversationSearch(id)) }
        }

        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (AppPrefs.compact) 4.dp else 10.dp),
        ) {
            itemsIndexed(list, key = { _, m -> m.id }, contentType = { _, m -> m.senderId == ME }) { _, m ->
                Bubble(
                    m, highlighted = m.id == highlight, theme = theme,
                    delivery = if (m.senderId == ME) Store.deliveryLabel(m.id, labels[m.id]) else null,
                    onHold = { menu = m },
                    onSwipeReply = { replyTo = m },
                )
            }
            item(key = "hint", contentType = "hint") {
                Centered("Swipe a message right to reply · Type @ to mention")
            }
        }
        // Draft state lives here only: each keystroke recomposes this section, not the chat.
        ChatComposerSection(
            memberIds = c.memberIds, theme = theme, replyTo = replyTo,
            placeholder = "Message " + if (c.isGroup) c.title else "@${Store.identity(other).handle}",
            onCancelReply = { replyTo = null },
        ) { text ->
            Store.send(id, text, replyTo?.id)
            replyTo = null
        }
    }

    menu?.let { m ->
        AlertDialog(
            onDismissRequest = { menu = null },
            containerColor = Card1,
            title = { Text("Message") },
            text = { Text(Store.plain(m.text), color = Muted) },
            confirmButton = { TextButton({ menu = null; replyTo = m }) { Text("Reply", color = theme.accent) } },
            dismissButton = {
                Row {
                    TextButton({ menu = null; Nav.go(Screen.Thread(m.id)) }) { Text("Thread", color = theme.accent) }
                    TextButton({ menu = null; Nav.go(Screen.Details(m.id)) }) { Text("Details", color = theme.accent) }
                }
            },
        )
    }
}

@Composable
private fun ChatComposerSection(
    memberIds: List<String>,
    theme: GroupTheme,
    replyTo: Message?,
    placeholder: String,
    onCancelReply: () -> Unit,
    onSendText: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    MentionSuggestions(draft, memberIds, theme) { draft = it }
    replyTo?.let { target -> ReplyBar(target, theme, onCancelReply) }
    Composer(draft, { draft = it }, placeholder, theme) {
        if (draft.isNotBlank()) {
            onSendText(draft)
            draft = ""
        }
    }
}

@Composable
fun ThreadScreen(rootId: Int) {
    val root = Store.message(rootId) ?: return
    val conv = Store.conversation(root.conversationId)
    val theme = groupTheme(conv?.themeId ?: "midnight")
    var draft by rememberSaveable { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<Message?>(root) }
    val thread = remember(Store.messages.size) {
        val ids = mutableSetOf(rootId)
        val out = mutableListOf(root)
        Store.messages.forEach { if (it.replyTo in ids) { ids.add(it.id); out.add(it) } }
        out
    }
    val title = conv?.let { titleOf(it) } ?: "Chat"
    Column(Modifier.fillMaxSize().background(theme.background)) {
        TopBar(title, "Reply thread", leading = { Letter(title, 40.dp) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            thread.forEachIndexed { i, m ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    if (i > 0) { Box(Modifier.padding(start = 14.dp, end = 12.dp).width(2.dp).fillMaxHeight().background(theme.accent.copy(alpha = 0.5f))) }
                    Box(Modifier.weight(1f)) { Bubble(m, theme = theme, onSwipeReply = { replyTo = m }) }
                }
            }
        }
        if (conv != null) MentionSuggestions(draft, conv.memberIds, theme) { draft = it }
        replyTo?.let { target -> ReplyBar(target, theme) { replyTo = null } }
        Composer(draft, { draft = it }, "Reply...", theme) {
            if (draft.isNotBlank()) {
                Store.send(root.conversationId, draft, (replyTo ?: root).id)
                draft = ""
                replyTo = root
            }
        }
    }
}
