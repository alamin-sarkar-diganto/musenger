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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.data.*
import com.musenger.app.model.Message
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.PI
import kotlin.math.sin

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
 * Message bubble. Swipe right to reply, long press for copy and reactions.
 * Delivery is shown only as ticks; see [SendStatus] for what each one claims.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(
    m: Message,
    showName: Boolean = true,
    showAvatar: Boolean = true,
    highlighted: Boolean = false,
    theme: GroupTheme = GroupThemes[0],
    mark: SendMark? = null,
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
    val send = mark ?: if (own) Store.mark(m.id) else null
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
            if (!own) {
                if (showAvatar) Avatar(m.senderId, 28.dp) else Spacer(Modifier.width(28.dp))
                Spacer(Modifier.width(8.dp))
            }
            val shape = RoundedCornerShape(
                topStart = if (!own && !showName) 6.dp else 20.dp,
                topEnd = if (own && !showName) 6.dp else 20.dp,
                bottomEnd = if (own) 6.dp else 20.dp,
                bottomStart = if (own) 20.dp else 6.dp,
            )
            Column(horizontalAlignment = if (own) Alignment.End else Alignment.Start) {
                Column(
                    Modifier.widthIn(max = 292.dp).clip(shape)
                        .background(if (own) theme.ownBubble else SolidColor(theme.incoming))
                        .combinedClickable(onClick = onTap, onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHold()
                        })
                        .width(IntrinsicSize.Max)
                        .padding(horizontal = 13.dp, vertical = if (AppPrefs.compact) 6.dp else 9.dp),
                ) {
                    if (!own && showName) Text(Store.identity(m.senderId).name, color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    m.replyTo?.let { Store.message(it) }?.takeUnless { Store.isJunk(it) }?.let { q ->
                        Row(
                            Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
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
                    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.time.substringAfter(", "), fontSize = 11.sp, color = ink.copy(alpha = 0.6f))
                        if (send != null) Ticks(m.id, send.status)
                    }
                }
                m.reaction?.let { emoji ->
                    Text(
                        emoji, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 8.dp).offset(y = (-6).dp)
                            .clip(CircleShape).background(Card2).border(1.dp, Line, CircleShape)
                            .clickable(onClickLabel = "Remove reaction") { Store.setReaction(m.id, null) }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Ticks(messageId: Int, status: SendStatus) {
    val soft = Color.White.copy(alpha = 0.7f)
    val (icon, label, tint) = when (status) {
        SendStatus.NONE -> return
        SendStatus.PENDING -> Triple(Icons.Outlined.Schedule, "Sending", soft)
        SendStatus.PARTIAL -> Triple(Icons.Outlined.Done, "Delivered to some", soft)
        SendStatus.DELIVERED -> Triple(Icons.Outlined.DoneAll, "Delivered to all", Color.White)
        SendStatus.FAILED -> Triple(Icons.Outlined.ErrorOutline, "Not sent. Tap to retry", Color(0xFFFFD2D2))
        SendStatus.UNCONFIRMED -> Triple(Icons.Outlined.Info, "Unconfirmed. Tap for details", Color(0xFFFFE2A8))
    }
    val tap = when (status) {
        SendStatus.FAILED -> Modifier.clickable { ReplyEngine.retry(messageId) }
        SendStatus.UNCONFIRMED -> Modifier.clickable { Nav.go(Screen.Details(messageId)) }
        else -> Modifier
    }
    Spacer(Modifier.width(4.dp))
    Icon(icon, label, tint = tint, modifier = tap.size(14.dp))
}

@Composable
private fun TypingRow(agentId: String, theme: GroupTheme) {
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dots")
    val dot = Muted
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(agentId, 28.dp)
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).background(theme.incoming)
                .semantics { contentDescription = Store.identity(agentId).name + " is typing" }
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(3) { i ->
                Box(
                    Modifier.size(6.dp).graphicsLayer {
                        val wave = sin((phase - i * 0.16f) * 2f * PI.toFloat()).coerceAtLeast(0f)
                        translationY = -3.dp.toPx() * wave
                        alpha = 0.45f + 0.55f * wave
                    }.background(dot, CircleShape),
                )
            }
        }
    }
}

private val quickReactions = listOf("❤️", "😂", "😮", "😢", "👍", "🔥")
private val moreReactions = listOf(
    "😀", "😁", "😅", "🤣", "😊", "😍", "😘", "😎", "🤔", "🙄", "😏", "😴",
    "😭", "😤", "😡", "🥺", "😳", "🤯", "🥳", "🤝", "👎", "👏", "🙏", "💪",
    "👀", "💯", "✨", "🎉", "💔", "💙", "🌸", "⭐", "✅", "❌", "🚀", "🫡",
)

/** Long-press sheet: reactions (local only), copy, reply, thread, details. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActions(m: Message, onReply: () -> Unit, onClose: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var picker by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }
    fun react(emoji: String) {
        Store.setReaction(m.id, if (m.reaction == emoji) null else emoji)
        onClose()
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Surface1) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                quickReactions.forEach { e ->
                    Text(
                        e, fontSize = 26.sp,
                        modifier = Modifier.clip(CircleShape).background(if (m.reaction == e) Card2 else Color.Transparent)
                            .clickable { react(e) }.padding(6.dp),
                    )
                }
                IconAction(Icons.Outlined.AddReaction, "More reactions") { picker = !picker }
            }
            if (picker) {
                moreReactions.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { e -> Text(e, fontSize = 24.sp, modifier = Modifier.clip(CircleShape).clickable { react(e) }.padding(8.dp)) }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field(custom, { custom = it }, "Any emoji from your keyboard", Modifier.weight(1f))
                    TextButton(onClick = {
                        val e = custom.trim()
                        if (e.isNotEmpty() && e.length <= 16 && e.none { it.isLetterOrDigit() }) react(e)
                        else Nav.snack("Enter a single emoji")
                    }) { Text("React", color = Mention) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Line)
            ActionRow(Icons.Outlined.ContentCopy, "Copy text") {
                clipboard.setText(AnnotatedString(Store.plain(m.text))); Nav.snack("Copied"); onClose()
            }
            ActionRow(Icons.AutoMirrored.Outlined.Reply, "Reply") { onReply(); onClose() }
            ActionRow(Icons.Outlined.Forum, "View thread") { onClose(); Nav.go(Screen.Thread(m.id)) }
            ActionRow(Icons.Outlined.Info, "Message details") { onClose(); Nav.go(Screen.Details(m.id)) }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 13.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Fg, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 15.sp)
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
            PersonRow("Everyone", "@everyone · all members in this group", { Box(Modifier.size(36.dp).clip(CircleShape).background(Card2), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Groups, null, tint = theme.accent, modifier = Modifier.size(20.dp)) } }, { pick(EVERYONE) })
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
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(CircleShape)
            .background(Surface1).border(1.dp, Line, CircleShape)
            .padding(start = 20.dp, top = 5.dp, end = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = TextStyle(color = Fg, fontSize = 16.sp),
            cursorBrush = SolidColor(theme.accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        val ready = value.isNotBlank()
        Box(
            Modifier.size(42.dp).clip(CircleShape)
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
    var inviting by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    // Derived so typing / unrelated state never re-filters or recomposes the list.
    val list by remember(id) {
        derivedStateOf {
            val hidden = Pacer.held.mapTo(HashSet()) { it.id }
            Store.messages.filter { it.conversationId == id && it.id !in hidden && !Store.isJunk(it) }
        }
    }
    val execs by remember { derivedStateOf { Store.executions.groupBy { it.messageId } } }
    val typing by remember(id) { derivedStateOf { Store.typing(id) } }
    val lastOwn by remember(id) { derivedStateOf { list.lastOrNull { it.senderId == ME }?.id } }
    // Ids already on screen once: only genuinely new bubbles animate in.
    val born = remember(id) { list.mapTo(HashSet()) { it.id } }
    val state = rememberLazyListState()
    var jumped by rememberSaveable { mutableStateOf(false) }
    var newest by remember(id) { mutableStateOf(list.lastOrNull()?.id) }
    LaunchedEffect(list.lastOrNull()?.id, typing.size) {
        val last = list.lastOrNull()
        if (!jumped) {
            jumped = true
            val at = list.indexOfFirst { it.id == highlight }
            if (list.isNotEmpty()) state.scrollToItem(if (at >= 0) at else list.size)
        } else {
            // Follow only if the reader is already at the bottom, or just sent something.
            val info = state.layoutInfo
            val nearEnd = (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
            val sentNow = last?.id != newest && last?.senderId == ME
            if (nearEnd || sentNow) state.animateScrollToItem(list.size)
        }
        newest = last?.id
    }
    LaunchedEffect(list.size) { Store.markRead(id) }
    val other = c.memberIds.firstOrNull { it != ME } ?: ME

    Column(Modifier.fillMaxSize().wallpaper(theme)) {
        TopBar(
            title = titleOf(c),
            subtitle = if (c.isGroup) "${c.memberIds.size} members"
            else "@${Store.identity(other).handle} · Session ${Store.status(other).lowercase()}",
            leading = { if (c.isGroup) GroupAvatar(c, 40.dp) else Avatar(other, 40.dp) },
            onTitle = { Nav.go(if (c.isGroup) Screen.GroupInfo(id) else Screen.AgentProfile(other)) },
        ) {
            if (c.isGroup) IconAction(Icons.Outlined.Call, "Group call") { Nav.go(Screen.GroupCall(id)) }
            if (c.isGroup) IconAction(Icons.Outlined.PersonAdd, "Invite a guest") { inviting = true }
            if (c.isGroup) IconAction(Icons.Outlined.Palette, "Group theme") { Nav.go(Screen.GroupInfo(id)) }
            IconAction(Icons.Outlined.Search, "Search in chat") { Nav.go(Screen.ConversationSearch(id)) }
        }

        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            itemsIndexed(list, key = { _, m -> m.id }, contentType = { _, m -> m.senderId == ME }) { i, m ->
                val prev = list.getOrNull(i - 1)
                val next = list.getOrNull(i + 1)
                val day = m.time.substringBefore(", ")
                val newDay = prev == null || prev.time.substringBefore(", ") != day
                val first = newDay || prev?.senderId != m.senderId
                val last = next == null || next.senderId != m.senderId || next.time.substringBefore(", ") != day
                val own = m.senderId == ME
                val mark = if (own) remember(m.id) { derivedStateOf { Store.mark(m.id, execs[m.id].orEmpty()) } }.value else null
                val enter = remember(m.id) { Animatable(if (born.add(m.id)) 0f else 1f) }
                LaunchedEffect(m.id) {
                    enter.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
                }
                Column(
                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                        .padding(top = if (first) (if (AppPrefs.compact) 8.dp else 12.dp) else 3.dp)
                        .graphicsLayer {
                            val p = enter.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * 28.dp.toPx()
                            scaleX = 0.9f + 0.1f * p
                            scaleY = 0.9f + 0.1f * p
                            transformOrigin = TransformOrigin(if (own) 1f else 0f, 1f)
                        },
                ) {
                    if (newDay && day.isNotEmpty()) Text(
                        day, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    )
                    Bubble(
                        m, showName = first, showAvatar = last, highlighted = m.id == highlight, theme = theme, mark = mark,
                        onHold = { menu = m },
                        onSwipeReply = { replyTo = m },
                    )
                    // "Seen" = the agents whose group chat accepted the latest own message.
                    if (m.id == lastOwn && mark != null && mark.seenBy.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().padding(top = 3.dp)
                            .semantics { contentDescription = "Delivered to " + mark.seenBy.joinToString { Store.identity(it).name } },
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.End),
                    ) { mark.seenBy.forEach { Avatar(it, 14.dp) } }
                }
            }
            item(key = "tail", contentType = "tail") {
                Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.isEmpty()) Centered("No messages yet")
                    typing.forEach { agent -> key(agent) { TypingRow(agent, theme) } }
                    Spacer(Modifier.height(2.dp))
                }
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

    menu?.let { m -> MessageActions(m, onReply = { replyTo = m }, onClose = { menu = null }) }
    if (inviting) GuestInviteSheet(id) { inviting = false }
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
    var menu by remember { mutableStateOf<Message?>(null) }
    var inviting by remember { mutableStateOf(false) }
    val thread by remember(rootId) {
        derivedStateOf {
            val hidden = Pacer.held.mapTo(HashSet()) { it.id }
            val ids = mutableSetOf(rootId)
            val out = mutableListOf(Store.message(rootId) ?: root)
            Store.messages.forEach { if (it.replyTo in ids && it.id !in hidden) { ids.add(it.id); if (!Store.isJunk(it)) out.add(it) } }
            out
        }
    }
    val title = conv?.let { titleOf(it) } ?: "Chat"
    Column(Modifier.fillMaxSize().wallpaper(theme)) {
        TopBar(title, "Reply thread", leading = { Letter(title, 40.dp) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            thread.forEachIndexed { i, m ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    if (i > 0) { Box(Modifier.padding(start = 14.dp, end = 12.dp).width(2.dp).fillMaxHeight().background(theme.accent.copy(alpha = 0.5f))) }
                    Box(Modifier.weight(1f)) { Bubble(m, theme = theme, onHold = { menu = m }, onSwipeReply = { replyTo = m }) }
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
    menu?.let { m -> MessageActions(m, onReply = { replyTo = m }, onClose = { menu = null }) }
}
