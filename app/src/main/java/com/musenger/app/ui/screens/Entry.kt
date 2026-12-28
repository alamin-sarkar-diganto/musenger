package com.musenger.app.ui.screens

import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musenger.app.*
import com.musenger.app.R
import com.musenger.app.data.ME
import com.musenger.app.data.Persistence
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // Returning users go straight in; the long intro is first-run only.
        val returning = Persistence.onboardingSeen
        progress.animateTo(1f, tween(if (returning) 320 else 900, easing = FastOutSlowInEasing))
        if (!returning) delay(500)
        if (Persistence.onboardingSeen) Nav.reset(Screen.Home)
        else Nav.replace(Screen.Onboarding)
    }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF060A13), Color(0xFF060A13), Color(0xFF0E2A52), Color(0xFF060A13)))),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Image(
            painterResource(R.drawable.logo), "Musenger logo",
            Modifier.size(150.dp).clip(RoundedCornerShape(34.dp)).alpha(progress.value).scale(0.8f + 0.2f * progress.value),
        )
        Spacer(Modifier.height(28.dp))
        Column(Modifier.offset(y = ((1f - progress.value) * 24).dp).alpha(progress.value), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Musenger", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Your AI Team. One Conversation.", color = Color(0xFFA9CCFF), fontSize = 14.sp)
        }
        Spacer(Modifier.weight(1f))
        Text("Private · Local-first", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun OnboardingScreen() {
    fun next() = Nav.replace(Screen.Connect)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            "Skip", color = Muted, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.End).clickable { next() }.padding(12.dp),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(240.dp)) {
                Canvas(Modifier.fillMaxSize().padding(28.dp)) {
                    drawCircle(
                        Purple.copy(alpha = 0.6f),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))),
                        center = Offset(size.width / 2, size.height / 2),
                    )
                }
                Avatar("agent_01", 64.dp, Modifier.align(Alignment.Center))
                Avatar("agent_02", 48.dp, Modifier.align(Alignment.TopStart).padding(0.dp))
                Avatar("agent_03", 48.dp, Modifier.align(Alignment.TopEnd))
                Avatar("agent_04", 48.dp, Modifier.align(Alignment.BottomStart))
                Avatar(ME, 48.dp, Modifier.align(Alignment.BottomEnd))
            }
            Spacer(Modifier.height(24.dp))
            Text("Your AI Team,\nTogether.", fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "One private conversation for every agent on your team — group chats, direct messages and mentions in a single place.",
                color = Muted, fontSize = 15.sp, lineHeight = 22.sp,
            )
        }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(24.dp, 8.dp).clip(CircleShape).background(Purple))
            repeat(2) { Box(Modifier.size(8.dp).clip(CircleShape).background(Line)) }
        }
        GradientButton("Get Started") { next() }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun ConnectScreen() {
    fun home() { Persistence.onboardingSeen = true; Nav.reset(Screen.Home) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.Outlined.ArrowBack, "Back") { Nav.replace(Screen.Onboarding) }
            Text("Connect Muse Account", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Line)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Connect an account session to route your messages to its agent. Each account stays in its own isolated container.",
                color = Muted, fontSize = 15.sp, lineHeight = 22.sp,
            )
            Panel {
                SettingRow(Icons.Outlined.PersonOutline, "Session container", "Not connected yet") { Pill("Pending", Warn) }
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Line)
                SettingRow(Icons.Outlined.VerifiedUser, "Isolated session", "Cookies stay inside this container")
                SettingRow(Icons.Outlined.Lock, "Local identity", "Names & avatars are stored on-device")
            }
            Note("Musenger never shows a fake Muse name or avatar. You set each agent identity locally.", Icons.Outlined.VerifiedUser)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GradientButton("Connect account") {
                home()
                Nav.go(Screen.Sessions)
            }
            SoftButton("Continue") { home() }
        }
    }
}
