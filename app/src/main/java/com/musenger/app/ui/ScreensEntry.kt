package com.musenger.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.R
import kotlinx.coroutines.delay

// 01 Splash
@Composable
fun SplashScreen(nav: Navigator) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        delay(900)
        nav.replace(Screen.Onboarding)
    }
    Column(
        Modifier.fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF3B2A8F), Color(0xFF14265C), C.Bg),
                    center = Offset(540f, 1500f), radius = 1100f,
                )
            )
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Image(
            painterResource(R.drawable.logo), "Musenger logo",
            Modifier.size(158.dp).scale(0.85f + 0.15f * anim.value).alpha(anim.value)
                .clip(RoundedCornerShape(38.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(28.dp))
        Text("Musenger", color = C.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.alpha(anim.value))
        Spacer(Modifier.height(8.dp))
        Text("Your AI Team. One Conversation.", color = Color(0xFFCFC4FF), fontSize = 16.sp)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { i ->
                Box(Modifier.size(8.dp).clip(CircleShape)
                    .background(if (i == 0) C.Text else C.Muted.copy(alpha = 0.5f)))
            }
        }
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .border(1.dp, C.Mention.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Animation: logo fade + scale in · purple-blue motion sweep · wordmark rises",
                color = Color(0xFFCFC4FF), fontSize = 13.sp, textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text("Private · Local-first", color = C.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(26.dp))
    }
}

// 02 Onboarding
@Composable
fun OnboardingScreen(nav: Navigator) {
    ScreenBox {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End) {
            Text("Skip", color = C.Muted, fontSize = 15.sp,
                modifier = Modifier.clickable { nav.go(Screen.AccountConnection) })
        }
        Column(
            Modifier.weight(1f).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = C.Purple.copy(alpha = 0.55f),
                        style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))),
                    )
                }
                Avatar(R.drawable.avatar_rem, 88)
                Box(Modifier.align(Alignment.TopStart)) { Avatar(R.drawable.avatar_mikasa, 58) }
                Box(Modifier.align(Alignment.TopEnd)) { Avatar(R.drawable.avatar_yor, 58) }
                Box(Modifier.align(Alignment.BottomStart)) { Avatar(R.drawable.avatar_anya, 58) }
                Box(Modifier.align(Alignment.BottomEnd)) { Avatar(R.drawable.avatar_alamin, 58) }
            }
            Spacer(Modifier.height(36.dp))
            Text("Your AI Team,\nTogether.", color = C.Text, fontSize = 34.sp,
                fontWeight = FontWeight.Bold, lineHeight = 40.sp,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text(
                "One private conversation for every agent on your team — group chats, " +
                    "direct messages and mentions in a single place.",
                color = C.Muted, fontSize = 16.sp, lineHeight = 23.sp,
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(26.dp).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(C.Purple))
                repeat(2) {
                    Box(Modifier.size(8.dp).clip(CircleShape)
                        .background(Color(0xFF26334D)))
                }
            }
            Spacer(Modifier.height(24.dp))
            GradientButton("Get Started", Modifier.fillMaxWidth()) {
                nav.go(Screen.AccountConnection)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

// 03 Account Connection (dummy — no login in skeleton)
@Composable
fun AccountConnectionScreen(nav: Navigator) {
    ScreenBox {
        TopBar("Connect Muse Account", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                "Connect an account session to route your messages to its agent. " +
                    "Each account stays in its own isolated container.",
                color = C.Muted, fontSize = 15.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(18.dp))
            val rows = listOf(
                Triple(Icons.Filled.Person, "Session container", "Not connected yet"),
                Triple(Icons.Filled.Shield, "Isolated session", "Cookies stay inside this container"),
                Triple(Icons.Filled.Lock, "Local identity", "Names & avatars are stored on-device"),
            )
            rows.forEach { (icon, title, sub) ->
                RowCard {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(C.Purple.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, tint = C.MentionSoft, modifier = Modifier.size(21.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = C.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(sub, color = C.Muted, fontSize = 12.sp)
                    }
                    if (title == "Session container") {
                        Box(Modifier.clip(RoundedCornerShape(12.dp))
                            .background(C.Amber.copy(alpha = 0.18f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Pending", color = C.Amber, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            NoteCard("Musenger never shows a fake Muse name or avatar. You set each agent identity locally.")
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            GradientButton("Connect account", Modifier.fillMaxWidth()) { nav.root(Screen.Home) }
            Spacer(Modifier.height(12.dp))
            GhostButton("Continue", Modifier.fillMaxWidth()) { nav.root(Screen.Home) }
            Spacer(Modifier.height(10.dp))
        }
    }
}
