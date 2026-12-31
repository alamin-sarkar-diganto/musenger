package com.musenger.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.musenger.app.Nav
import com.musenger.app.data.ME
import com.musenger.app.data.Store
import com.musenger.app.ui.components.*
import com.musenger.app.ui.theme.*
import java.util.Locale

/**
 * Turn-based group voice call (v0.4.3).
 *
 * Honest ceiling: four Muse accounts cannot join a real simultaneous voice
 * call through WebView sessions. This is turn-based: your speech becomes a
 * group message (mic speech-to-text), agents reply in the group as usual,
 * and their replies are spoken aloud one by one (TTS, per-agent pitch).
 * Every member agent is in the roster; one whose session is not connected
 * shows "Unavailable" instead of being silently excluded. The transcript
 * is the group chat itself, so a web guest sees it live too.
 */
@Composable
fun GroupCallScreen(id: String) {
    val conv = Store.conversation(id) ?: return
    val context = LocalContext.current
    val agents = conv.memberIds.filter { it != ME }
    var muted by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var speakingName by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Tap the mic and speak") }
    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val startedAtMsgId = remember { Store.messages.maxOfOrNull { it.id } ?: 0 }
    val spokenIds = remember { mutableStateListOf<Int>() }
    val speakQueue = remember { mutableStateListOf<Pair<String, String>>() } // name to text

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun speakNext() {
        val t = tts ?: return
        if (speakingName != null) return
        val next = speakQueue.firstOrNull() ?: return
        speakQueue.removeAt(0)
        speakingName = next.first
        val idx = agents.indexOfFirst { Store.identity(it).name == next.first }.coerceAtLeast(0)
        t.setPitch(0.9f + idx * 0.15f)
        t.setSpeechRate(1.0f)
        t.speak("${next.first}: ${next.second}", TextToSpeech.QUEUE_FLUSH, null, "musenger-call")
    }

    fun startListening() {
        if (muted || !hasMic) return
        val r = recognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { r.startListening(intent) }
            .onFailure { status = "Speech recognition unavailable on this phone" }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMic = granted
        status = if (granted) "Tap the mic and speak" else "Mic permission denied — call is listen-only"
    }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                speakingName = null
                speakNext()
            }
            @Deprecated("deprecated")
            override fun onError(utteranceId: String?) {
                speakingName = null
                speakNext()
            }
        })
        tts = engine
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            val rec = SpeechRecognizer.createSpeechRecognizer(context)
            rec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true; status = "Listening…" }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false }
                override fun onError(error: Int) {
                    listening = false
                    status = if (muted) "Muted" else "Did not catch that — tap the mic again"
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        status = "You: $text"
                        Store.send(id, text) // routes to agents like a group message
                    } else status = "Did not catch that — tap the mic again"
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizer = rec
        } else {
            status = "Speech recognition unavailable on this phone"
        }
        onDispose {
            runCatching { recognizer?.destroy() }
            runCatching { tts?.stop(); tts?.shutdown() }
        }
    }

    // Speak new agent replies one by one as they land in the group.
    val newAgentMsgs = Store.messages.filter {
        it.conversationId == id && it.origin == "AGENT" && it.id > startedAtMsgId &&
            it.id !in spokenIds && !Store.isJunk(it)
    }
    LaunchedEffect(newAgentMsgs.map { it.id }) {
        newAgentMsgs.forEach { m ->
            spokenIds.add(m.id)
            speakQueue.add(Store.identity(m.senderId).name to Store.plain(m.text))
        }
        speakNext()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TopBar("Group call", conv.title) {
            IconAction(Icons.Outlined.Close, "End call") { Nav.back() }
        }
        Text(
            "Turn-based voice: you speak, agents reply in turn and are read aloud. " +
                "Not a live simultaneous call.",
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp),
        )
        // Roster: every member agent, honest availability.
        agents.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                row.forEach { agentId ->
                    val who = Store.identity(agentId)
                    val connected = Store.connected(agentId)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Card2)
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Avatar(agentId, 56.dp)
                        Text(who.name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                        Text(
                            when {
                                speakingName == who.name -> "Speaking…"
                                connected -> "In call"
                                else -> "Unavailable — session not connected"
                            },
                            color = if (connected) Mention else Bad, fontSize = 12.sp,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(status, color = Muted, fontSize = 14.sp)
        // Live transcript = the group chat (web guest sees the same).
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Store.messages.filter { it.conversationId == id && it.id > startedAtMsgId && !Store.isJunk(it) }
                .takeLast(20).forEach { m ->
                    Text(
                        "${Store.identity(m.senderId).name}: ${Store.plain(m.text)}",
                        fontSize = 14.sp,
                        color = if (m.senderId == ME) Mention else Fg,
                    )
                }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        muted = !muted
                        if (muted) { runCatching { recognizer?.stopListening() }; listening = false; status = "Muted" }
                        else status = "Tap the mic and speak"
                    },
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(Card2),
                ) {
                    Icon(
                        if (muted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                        if (muted) "Unmute" else "Mute",
                    )
                }
                Text(if (muted) "Unmute" else "Mute", fontSize = 12.sp, color = Muted)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        if (!hasMic) micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        else if (!muted) startListening()
                    },
                    modifier = Modifier.size(72.dp).clip(CircleShape)
                        .background(if (listening) Bad else Blue),
                ) {
                    Icon(Icons.Outlined.Mic, "Speak", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Text(if (listening) "Listening…" else "Speak", fontSize = 12.sp, color = Muted)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { Nav.back() },
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(Bad),
                ) {
                    Icon(Icons.Outlined.CallEnd, "End call", tint = Color.White)
                }
                Text("End call", fontSize = 12.sp, color = Muted)
            }
        }
    }
}
