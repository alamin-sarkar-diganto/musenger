package com.musenger.app.ui.components

import androidx.compose.ui.graphics.asImageBitmap
import com.musenger.app.data.Photos
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.Nav
import com.musenger.app.Screen
import com.musenger.app.data.Store
import com.musenger.app.ui.theme.*

@Composable
fun Avatar(id: String, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val who = Store.identity(id)
    val res = who.avatar
    val photo = who.photo?.let { Photos.load(it) }
    if (photo != null) {
        Image(photo.asImageBitmap(), who.name, modifier.size(size).clip(CircleShape).border(1.dp, Line.copy(alpha = 0.8f), CircleShape), contentScale = ContentScale.Crop)
    } else if (res != null) {
        Image(painterResource(res), who.name, modifier.size(size).clip(CircleShape).border(1.dp, Line.copy(alpha = 0.8f), CircleShape), contentScale = ContentScale.Crop)
    } else {
        Letter(who.name, size, modifier)
    }
}

@Composable
fun Letter(name: String, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Card2).border(1.dp, Line, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Mention, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
    }
}

@Composable
fun TopBar(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onTitle: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.background(Surface1.copy(alpha = 0.94f))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { Nav.back() }
            Spacer(Modifier.width(4.dp))
            Row(
                Modifier.weight(1f).clickable(enabled = onTitle != null) { onTitle?.invoke() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
                Column {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Muted, maxLines = 1)
                }
            }
            actions()
        }
        HorizontalDivider(color = Line.copy(alpha = 0.6f))
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, tint: Color = Fg, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, label, tint = tint) }
}

@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    brush: Brush = Accent,
    onClick: () -> Unit,
) {
    Box(modifier.height(50.dp).clip(RoundedCornerShape(16.dp)).background(brush).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = Fg, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).clip(RoundedCornerShape(16.dp)).background(Card1).border(1.dp, Line.copy(alpha = 0.7f), RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = color) }
}

@Composable
fun SmallAdd(onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Accent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Outlined.Add, "Add", tint = Color.White) }
}

@Composable
fun Field(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    round: Dp = 14.dp,
) {
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = TextStyle(color = Fg, fontSize = 15.sp),
        cursorBrush = SolidColor(Mention),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier.clip(RoundedCornerShape(round)).background(Card1.copy(alpha = 0.85f)).border(1.dp, Line.copy(alpha = 0.65f), RoundedCornerShape(round))
                    .heightIn(min = 46.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) { Icon(icon, null, tint = Muted, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)) }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 15.sp)
                    inner()
                }
            }
        },
    )
}

@Composable
fun Segments(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Card1.copy(alpha = 0.8f))
            .border(1.dp, Line.copy(alpha = 0.6f), CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            Box(
                Modifier.weight(1f).height(36.dp).clip(CircleShape)
                    .background(if (i == selected) SolidColor(Purple) else SolidColor(Color.Transparent)).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (i == selected) Color.White else Muted) }
        }
    }
}

@Composable
fun Section(text: String) {
    Text(text.uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card1.copy(alpha = 0.72f)).border(1.dp, Line.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun Note(text: String, icon: ImageVector = Icons.Outlined.Info) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NoteBg)
            .border(1.dp, Purple.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(12.dp),
    ) {
        Icon(icon, null, tint = Mention, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 13.sp, color = NoteText, lineHeight = 18.sp)
    }
}

@Composable
fun IconTile(icon: ImageVector) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(NoteBg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Mention, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = onClick != null) { onClick?.invoke() }.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = Muted, fontSize = 13.sp)
        }
        trailing()
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked, onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF527BFF),
            uncheckedThumbColor = Color.White, uncheckedTrackColor = Card2, uncheckedBorderColor = Line,
        ),
    )
}

@Composable
fun PersonRow(
    title: String,
    subtitle: AnnotatedString,
    leading: @Composable () -> Unit,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
            Text(subtitle, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
fun PersonRow(title: String, subtitle: String, leading: @Composable () -> Unit, onClick: () -> Unit = {}, onLongClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) =
    PersonRow(title, AnnotatedString(subtitle), leading, onClick, onLongClick, trailing)

@Composable
fun Pill(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Dot(on: Boolean) {
    Box(Modifier.padding(end = 6.dp).size(10.dp).clip(CircleShape).background(if (on) Good else Muted.copy(alpha = 0.7f)))
}

@Composable
fun Centered(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
}

@Composable
fun BottomNav(current: Screen) {
    val items = listOf(
        Triple(Screen.Home as Screen, "Chats", Icons.Outlined.ChatBubbleOutline),
        Triple(Screen.Feed as Screen, "Activity", Icons.Outlined.Timeline),
        Triple(Screen.Agents as Screen, "Agents", Icons.Outlined.PeopleOutline),
        Triple(Screen.Settings as Screen, "Settings", Icons.Outlined.Tune),
    )
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(CircleShape).background(Surface1.copy(alpha = 0.96f))
            .border(1.dp, Line.copy(alpha = 0.7f), CircleShape).padding(6.dp),
    ) {
        items.forEach { (screen, label, icon) ->
            val color = if (screen == current) Color.White else Muted
            Column(
                Modifier.weight(1f).clip(CircleShape)
                    .background(if (screen == current) Purple else Color.Transparent)
                    .clickable { Nav.tab(screen) }.padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, label, tint = color, modifier = Modifier.size(21.dp))
                Text(label, fontSize = 11.sp, color = color, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
