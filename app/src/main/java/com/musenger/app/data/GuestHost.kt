package com.musenger.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.musenger.app.model.Message
import org.json.JSONArray
import org.json.JSONObject

/**
 * Guest invite host (v0.4.1). The phone is the local host: chat state,
 * history and agent routing live here in Musenger. The public MQTT broker
 * is only encrypted transport (AES-256-GCM, room+key only in the link
 * fragment) — no cloud account, no chat stored on a server, and no agent
 * credential/session ever leaves this phone. The guest web page is a
 * plain client: name entry only, no login.
 *
 * Honest states: [status] is ONLINE only while the broker connection is
 * up; [guestName]/[guestSeenAtMs] come only from a fresh guest heartbeat.
 * Turning the invite off or regenerating revokes the old link at once
 * (new room + key; the old room is abandoned).
 */
object GuestHost {
    enum class Status { OFF, CONNECTING, ONLINE, ERROR }

    // Transport only. EMQX public broker: phone MQTT/TLS 8883, browser WSS 8084.
    private const val BROKER_HOST = "broker.emqx.io"
    private const val BROKER_PORT = 8883
    const val GUEST_PAGE = "https://alamin-sarkar-diganto.github.io/musenger/guest/"

    private var prefs: SharedPreferences? = null
    private val main = Handler(Looper.getMainLooper())

    var status by mutableStateOf(Status.OFF); private set
    var statusDetail by mutableStateOf(""); private set
    var guestName by mutableStateOf<String?>(null); private set
    var guestSeenAtMs by mutableStateOf(0L); private set
    var conversationId by mutableStateOf<String?>(null); private set
    var inviteLink by mutableStateOf<String?>(null); private set

    private var room: String? = null
    private var lastRevokedRoom: String? = null // revoke -> next URL must differ
    private var key: ByteArray? = null
    @Volatile private var client: MqttClient? = null
    @Volatile private var generation = 0
    private val seenGuestMids = mutableSetOf<String>()
    private var lastSentMessageId = 0
    private var lastTyping = ""

    private val guestTopic get() = "musenger/v1/$room/g"
    private val hostTopic get() = "musenger/v1/$room/h"

    fun init(context: Context) {
        KeepAlive.init(context)
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("musenger_guest", Context.MODE_PRIVATE)
        prefs = p
        if (p.getBoolean("enabled", false)) {
            room = p.getString("room", null)
            key = p.getString("key", null)?.let { GuestCrypto.unb64url(it) }
            conversationId = p.getString("conv", null)
            if (room != null && key != null && conversationId != null) {
                inviteLink = buildLink()
                start()
                KeepAlive.ensure()
            }
        }
    }

    /**
     * Create (or move) the invite for [convId] and go online. Returns the
     * link. Group chat only: a DM or unknown conversation can never be
     * shared with a guest.
     */
    private fun freshRoom(): String {
        var r = GuestCrypto.newRoom()
        while (r == room || r == lastRevokedRoom) r = GuestCrypto.newRoom()
        return r
    }

    fun enable(convId: String): String {
        if (Store.conversation(convId)?.isGroup != true) return ""
        if (room == null || key == null || conversationId != convId) {
            room = freshRoom()
            key = GuestCrypto.newKey()
            seenGuestMids.clear()
        }
        conversationId = convId
        persist(true)
        inviteLink = buildLink()
        start()
        KeepAlive.ensure()
        return inviteLink ?: ""
    }

    /** New room + key: the old link stops working immediately. */
    fun regenerate(convId: String): String {
        if (Store.conversation(convId)?.isGroup != true) return ""
        publishSealed(JSONObject().put("t", "revoked"))
        stopClient()
        lastRevokedRoom = room
        room = freshRoom()
        key = GuestCrypto.newKey()
        seenGuestMids.clear()
        guestName = null; guestSeenAtMs = 0L
        conversationId = convId
        persist(true)
        inviteLink = buildLink()
        start()
        return inviteLink ?: ""
    }

    /** Invite off: guest is told, connection closes, link is dead. */
    fun disable() {
        publishSealed(JSONObject().put("t", "revoked"))
        generation++
        stopClient()
        status = Status.OFF; statusDetail = ""
        guestName = null; guestSeenAtMs = 0L
        inviteLink = null
        lastRevokedRoom = room
        room = null; key = null; conversationId = null
        persist(false)
    }

    val guestOnline: Boolean
        get() = guestSeenAtMs > 0 && System.currentTimeMillis() - guestSeenAtMs < 25_000

    private fun buildLink(): String =
        GUEST_PAGE + "#r=" + room + "&k=" + GuestCrypto.b64url(key ?: ByteArray(0))

    private fun persist(enabled: Boolean) {
        prefs?.edit()?.apply {
            putBoolean("enabled", enabled)
            if (enabled) {
                putString("room", room)
                putString("key", key?.let { GuestCrypto.b64url(it) })
                putString("conv", conversationId)
            } else { remove("room"); remove("key"); remove("conv") }
            apply()
        }
    }

    private fun start() {
        val gen = ++generation
        stopClient()
        status = Status.CONNECTING; statusDetail = "Connecting…"
        Thread({ connectLoop(gen) }, "musenger-guest-host").apply { isDaemon = true }.start()
    }

    private fun stopClient() {
        client?.close()
        client = null
    }

    private fun connectLoop(gen: Int) {
        var backoffMs = 2_000L
        while (gen == generation) {
            val r = room ?: return
            val k = key ?: return
            try {
                val will = GuestCrypto.seal(k, presenceJson(false).toString())
                val c = MqttClient(
                    BROKER_HOST, BROKER_PORT, "musenger-host-" + GuestCrypto.hex(6),
                    onMessage = { _, payload -> onGuestPayload(payload) },
                    onClosed = { reason ->
                        if (gen == generation) main.post {
                            if (status == Status.ONLINE) { status = Status.ERROR; statusDetail = reason }
                        }
                    },
                )
                client = c
                c.connect("musenger/v1/$r/g", "musenger/v1/$r/h", will)
                if (gen != generation) { c.close(); return }
                main.post { status = Status.ONLINE; statusDetail = "Invite live — this phone is hosting" }
                backoffMs = 2_000L
                publishSealed(presenceJson(true), retain = true)
                syncLoop(gen, c)
            } catch (e: Exception) {
                if (gen != generation) return
                main.post { status = Status.ERROR; statusDetail = "Relay unreachable — retrying" }
            }
            if (gen != generation) return
            Thread.sleep(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            main.post { if (gen == generation && status != Status.ONLINE) status = Status.CONNECTING }
        }
    }

    /** While connected: heartbeat presence, stream new group messages + typing. */
    private fun syncLoop(gen: Int, c: MqttClient) {
        var lastBeat = 0L
        while (gen == generation && c.connected) {
            val now = System.currentTimeMillis()
            if (now - lastBeat > 10_000) {
                lastBeat = now
                publishSealed(presenceJson(true), retain = true)
            }
            streamNewMessages()
            streamTyping()
            Thread.sleep(700)
        }
        if (gen == generation) throw IllegalStateException("relay connection lost")
    }

    private fun presenceJson(online: Boolean): JSONObject = JSONObject()
        .put("t", "presence").put("online", online).put("ts", System.currentTimeMillis())

    private fun publishSealed(json: JSONObject, retain: Boolean = false): Boolean {
        val k = key ?: return false
        val c = client ?: return false
        if (room == null) return false
        return c.publish(hostTopic, GuestCrypto.seal(k, json.toString()), retain)
    }

    private fun messageJson(m: Message): JSONObject = JSONObject()
        .put("id", m.id).put("senderId", m.senderId)
        .put("name", Store.identity(m.senderId).name)
        .put("text", Store.plain(m.text)).put("time", m.time)
        .put("origin", m.origin)

    private fun historyJson(): JSONObject {
        val convId = conversationId ?: return JSONObject().put("t", "history")
        val conv = Store.conversation(convId)
        val msgs = Store.messages
            .filter { it.conversationId == convId && !Store.isJunk(it) && !Pacer.held.any { h -> h.id == it.id } }
            .takeLast(100)
        lastSentMessageId = msgs.maxOfOrNull { it.id } ?: 0
        val members = JSONArray()
        conv?.memberIds?.forEach { id ->
            members.put(JSONObject().put("id", id).put("name", Store.identity(id).name)
                .put("handle", Store.identity(id).handle))
        }
        return JSONObject().put("t", "history")
            .put("title", conv?.title?.ifBlank { "Team Core" } ?: "Musenger")
            .put("members", members)
            .put("msgs", JSONArray().apply { msgs.forEach { put(messageJson(it)) } })
            .put("ts", System.currentTimeMillis())
    }

    private fun streamNewMessages() {
        val convId = conversationId ?: return
        val held = Pacer.held.mapTo(HashSet()) { it.id }
        val fresh = Store.messages.filter {
            it.conversationId == convId && it.id > lastSentMessageId && it.id !in held && !Store.isJunk(it)
        }
        for (m in fresh) {
            if (publishSealed(JSONObject().put("t", "msg").put("msg", messageJson(m))))
                lastSentMessageId = maxOf(lastSentMessageId, m.id)
        }
    }

    private fun streamTyping() {
        val convId = conversationId ?: return
        val names = Store.typing(convId).map { Store.identity(it).name }
        val joined = names.joinToString(",")
        if (joined != lastTyping) {
            lastTyping = joined
            publishSealed(JSONObject().put("t", "typing").put("names", JSONArray(names)))
        }
    }

    /** Guest -> host payloads. Runs on the MQTT reader thread; Store work posts to main. */
    private fun onGuestPayload(payload: String) {
        val k = key ?: return
        val plain = GuestCrypto.open(k, payload) ?: return // wrong key / garbage: ignore
        val json = runCatching { JSONObject(plain) }.getOrNull() ?: return
        val gid = json.optString("gid").take(32)
        if (gid.isBlank()) return
        val guestId = "guest_" + gid.filter { it.isLetterOrDigit() || it == '_' }
        val name = json.optString("name").trim().take(40).ifBlank { "Guest" }
        main.post {
            guestName = name
            guestSeenAtMs = System.currentTimeMillis()
            when (json.optString("t")) {
                "hello" -> {
                    Store.guestNames[guestId] = name
                    publishSealed(historyJson())
                }
                "msg" -> {
                    val mid = json.optString("mid").take(64)
                    val convId = conversationId ?: return@post
                    if (mid.isNotEmpty() && !seenGuestMids.add(mid)) {
                        publishSealed(JSONObject().put("t", "ack").put("mid", mid))
                        return@post
                    }
                    val sent = Store.sendGuest(convId, guestId, name, json.optString("text"))
                    if (sent != null) {
                        publishSealed(JSONObject().put("t", "ack").put("mid", mid).put("id", sent.id))
                        // Echo with the real id so the guest bubble settles.
                        publishSealed(JSONObject().put("t", "msg").put("msg", messageJson(sent)))
                        lastSentMessageId = maxOf(lastSentMessageId, sent.id)
                    }
                }
                "bye" -> { guestSeenAtMs = 0L }
                // "ping": heartbeat only, handled above.
            }
        }
    }
}
