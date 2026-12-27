package com.musenger.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.R

@Composable
fun ScreenBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(C.Surface).statusBarsPadding(),
        content = content,
    )
}

@Composable
fun TopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Text)
            }
        } else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = C.Muted, fontSize = 12.sp)
        }
        actions()
    }
    HorizontalDivider(color = C.Border, thickness = 1.dp)
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, tint: Color = C.Text) {
    IconButton(onClick = onClick) { Icon(icon, desc, tint = tint) }
}

@Composable
fun Avatar(res: Int, size: Int = 44) {
    Image(
        painterResource(res), null,
        Modifier.size(size.dp).clip(CircleShape),
        contentScale = ContentScale.Crop,
    )
}

@Composable
fun GroupAvatar(size: Int = 44, label: String = "T") {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF0E7C86)),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = C.Text, fontWeight = FontWeight.Bold, fontSize = (size / 2.4).sp) }
}

@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(54.dp).clip(RoundedCornerShape(27.dp))
            .background(C.AccentGradient).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = C.Text, onClick: () -> Unit) {
    Box(
        modifier.height(54.dp).clip(RoundedCornerShape(27.dp))
            .background(C.BubbleOther).border(1.dp, C.Border, RoundedCornerShape(27.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), color = Color(0xFF6E81A0), fontSize = 12.sp,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
fun SearchField(value: String, placeholder: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Field)
            .border(1.dp, C.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = C.Muted, fontSize = 15.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = C.Text, fontSize = 15.sp),
                cursorBrush = SolidColor(C.Mention),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(Icons.Filled.Close, "Clear", tint = C.Muted,
                modifier = Modifier.size(18.dp).clickable { onChange("") })
        }
    }
}

@Composable
fun LabeledField(label: String, value: String, onChange: (String) -> Unit, note: String? = null) {
    Text(label, color = Color(0xFFB9C7DE), fontSize = 13.sp,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Field)
            .border(1.dp, C.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = C.Text, fontSize = 15.sp),
            cursorBrush = SolidColor(C.Mention),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (note != null) Text(note, color = C.Muted, fontSize = 12.sp,
        modifier = Modifier.padding(start = 4.dp, top = 5.dp))
}

@Composable
fun RowCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    var m = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card)
    if (onClick != null) m = m.clickable { onClick() }
    Row(m.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun SettingRow(
    icon: ImageVector, title: String, subtitle: String,
    onClick: () -> Unit, trailing: @Composable () -> Unit = {
        Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
    },
) {
    RowCard(onClick = onClick) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(C.Purple.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = C.MentionSoft, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = C.Muted, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(icon, title, subtitle, onClick = { onChange(!checked) }) {
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = C.Purple, checkedThumbColor = C.Text,
                uncheckedTrackColor = Color(0xFF26334D), uncheckedThumbColor = C.Muted,
                uncheckedBorderColor = Color.Transparent, checkedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun NoteCard(text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(C.Purple.copy(alpha = 0.13f))
            .border(1.dp, C.Purple.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Icon(Icons.Filled.Info, null, tint = C.MentionSoft, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFFD6CCFF), fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
fun TabPill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var m = modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
    m = if (selected) m.background(C.AccentGradient) else m.background(C.BubbleOther)
    Box(m.clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) C.Text else C.Muted,
            fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun StatusPill(connected: Boolean) {
    val color = if (connected) C.Green else C.Muted
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(if (connected) "Connected" else "Disconnected", color = color,
            fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

fun mentionAnnotated(text: String, mine: Boolean): AnnotatedString {
    val regex = Regex("@[A-Za-z0-9_]+")
    return buildAnnotatedString {
        var last = 0
        for (match in regex.findAll(text)) {
            append(text.substring(last, match.range.first))
            withStyle(
                SpanStyle(
                    color = if (mine) C.Text else C.MentionSoft,
                    fontWeight = FontWeight.Bold,
                    background = if (mine) Color.White.copy(alpha = 0.22f)
                        else C.Purple.copy(alpha = 0.24f),
                )
            ) { append(match.value) }
            last = match.range.last + 1
        }
        append(text.substring(last))
    }
}

@Composable
fun MessageBubble(msg: Message, showSender: Boolean, onLongPress: () -> Unit) {
    val sender = Store.byId(msg.senderId)
    val mine = sender.isUser
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) { Avatar(sender.avatarRes, 30); Spacer(Modifier.width(8.dp)) }
        var m = Modifier.widthIn(max = 290.dp)
            .clip(RoundedCornerShape(18.dp, 18.dp, if (mine) 6.dp else 18.dp, if (mine) 18.dp else 6.dp))
        m = if (mine) m.background(C.AccentGradient)
            else m.background(C.BubbleOther).border(1.dp, C.Border, RoundedCornerShape(18.dp))
        Column(m.clickable { onLongPress() }.padding(horizontal = 14.dp, vertical = 10.dp)) {
            if (showSender && !mine) Text(sender.displayName, color = C.Mention,
                fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (msg.quote != null) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(C.Purple.copy(alpha = 0.14f)).padding(8.dp),
                ) { Text(msg.quote, color = Color(0xFFC7D8F5), fontSize = 12.sp) }
                Spacer(Modifier.height(6.dp))
            }
            Text(mentionAnnotated(msg.text, mine), color = C.Text, fontSize = 15.sp, lineHeight = 20.sp)
            Text(msg.time, color = C.Text.copy(alpha = 0.65f), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.End))
        }
    }
}

/**
 * Composer with local mention autocomplete: typing "@" opens the suggestion
 * panel (screen 15); tapping a suggestion inserts the @handle.
 */
@Composable
fun Composer(
    placeholder: String,
    onSend: (String) -> Unit,
    mentionPanel: Boolean = true,
) {
    var value by remember { mutableStateOf(TextFieldValue("")) }
    val showMentions = mentionPanel && value.text.substringAfterLast(' ').startsWith("@")
    Column(Modifier.background(C.Surface)) {
        if (showMentions) {
            Column(
                Modifier.fillMaxWidth().background(Color(0xFF0E1626))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("MENTION", color = Color(0xFF6E81A0), fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                val query = value.text.substringAfterLast(' ').removePrefix("@").lowercase()
                val all = Store.identities + Identity(
                    "everyone", "Everyone", "@everyone", "All members",
                    R.drawable.avatar_rem, "", true,
                )
                all.filter { it.handle.removePrefix("@").startsWith(query) }.forEach { id ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(C.BubbleOther).clickable {
                                val base = value.text.substringBeforeLast(' ', "")
                                val newText = (if (base.isEmpty()) "" else "$base ") + id.handle + " "
                                value = TextFieldValue(newText, TextRange(newText.length))
                            }.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (id.internalId == "everyone") GroupAvatar(36, "E") else Avatar(id.avatarRes, 36)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(id.displayName, color = C.Text, fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(
                                if (id.internalId == "everyone") "@everyone · all members" else id.handle,
                                color = C.Muted, fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        HorizontalDivider(color = C.Border)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(Icons.Filled.AttachFile, "Attach", {}, C.Muted)
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(C.Field)
                    .border(1.dp, C.Border, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.text.isEmpty()) Text(placeholder, color = C.Muted, fontSize = 15.sp)
                    BasicTextField(
                        value, { value = it },
                        textStyle = TextStyle(color = C.Text, fontSize = 15.sp),
                        cursorBrush = SolidColor(C.Mention),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Icon(Icons.Filled.EmojiEmotions, null, tint = C.Muted, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(C.AccentGradient)
                    .clickable {
                        if (value.text.isNotBlank()) {
                            onSend(value.text.trim())
                            value = TextFieldValue("")
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (value.text.isBlank()) Icons.Filled.Mic else Icons.AutoMirrored.Filled.Send,
                    "Send", tint = C.Text,
                )
            }
        }
    }
}

@Composable
fun BottomNav(selected: String, go: (Screen) -> Unit) {
    Column(Modifier.background(C.Surface).navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(28.dp)).background(Color(0xFF0D1424))
                .border(1.dp, C.Border, RoundedCornerShape(28.dp))
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            val items = listOf(
                Triple("Chats", Icons.Filled.ChatBubble, Screen.Home as Screen),
                Triple("Activity", Icons.Filled.Bolt, Screen.Activity as Screen),
                Triple("Agents", Icons.Filled.Groups, Screen.Agents as Screen),
                Triple("Settings", Icons.Filled.Settings, Screen.Settings as Screen),
            )
            items.forEach { (label, icon, screen) ->
                val on = selected == label
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).clickable { go(screen) }
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, label, tint = if (on) C.Mention else C.Muted,
                        modifier = Modifier.size(23.dp))
                    Text(label, color = if (on) C.Mention else C.Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Card,
        title = { Text(title, color = C.Text, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = C.Muted) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK", color = C.Mention) }
        },
    )
}
