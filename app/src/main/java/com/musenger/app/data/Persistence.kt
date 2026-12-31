package com.musenger.app.data

import android.content.Context
import com.musenger.app.model.Conversation
import com.musenger.app.model.Identity
import com.musenger.app.model.Message
import com.musenger.app.model.Session
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import android.os.Handler
import android.os.Looper

/** Local-first JSON persistence. No passwords, tokens, or cookies are stored here. */
object Persistence {
    private var file: File? = null

    private var prefs: android.content.SharedPreferences? = null
    var onboardingSeen: Boolean
        get() = prefs?.getBoolean("onboarding_seen", false) ?: false
        set(v) { prefs?.edit()?.putBoolean("onboarding_seen", v)?.apply() }

    fun init(context: Context) {
        if (file != null) return // already loaded in this process
        prefs = context.getSharedPreferences("musenger_prefs", Context.MODE_PRIVATE)
        file = File(context.filesDir, "musenger_store.json")
        load()
        Store.repairPreviews()
    }

    private fun load() {
        val f = file ?: return
        if (!f.exists()) return
        runCatching { apply(JSONObject(Vault.open(f.readBytes()))) }.onFailure {
            // Keep the unreadable file: the next save would otherwise overwrite the history.
            runCatching { f.copyTo(File(f.parentFile, f.name + ".bad"), overwrite = true) }
        }
    }

    val encrypted: Boolean
        get() = file?.let { f -> runCatching { f.exists() && Vault.sealed(f.readBytes()) }.getOrDefault(false) } ?: false

    /** Plain JSON of everything except login cookies and photo files. */
    fun export(): String = toJson(Snapshot(Store.identities.toList(), Store.sessions.toList(), Store.conversations.toList(), Store.messages.toList(), Store.executions.toList(), Store.peekNextId(), Store.continueConvs.toList(), Store.stoppedConvs.toList())).toString(2)

    /** Replaces local data with a backup. On any error the current data is put back. */
    fun import(text: String): Boolean {
        val before = export()
        return runCatching {
            val root = JSONObject(text)
            require(root.getInt("version") == 2)
            root.getJSONArray("identities"); root.getJSONArray("conversations"); root.getJSONArray("messages")
            Store.agents.forEach { ReplyEngine.release(it.id) }
            Pacer.clear()
            apply(root)
            // Logins are not part of a backup, and imported tasks must never send by themselves.
            Store.executions.clear()
            Store.sessions.indices.forEach { Store.sessions[it] = Store.sessions[it].copy(connected = false) }
            save()
        }.onFailure { runCatching { apply(JSONObject(before)) } }.isSuccess
    }

    private fun apply(root: JSONObject) {
            if (root.optInt("version", 1) < 2) return // drop demo seed from skeleton builds
            root.optJSONArray("identities")?.let { arr ->
                if (arr.length() > 0) {
                    Store.identities.clear()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        Store.identities.add(
                            Identity(
                                o.getString("id"), o.getString("name"), o.getString("username"),
                                o.getString("handle"), o.optString("description"),
                                if (o.optBoolean("noAvatar")) null else Store.defaultAvatars[o.getString("id")],
                                if (o.has("sessionNo") && !o.isNull("sessionNo")) o.getInt("sessionNo") else null,
                                if (o.has("photo")) o.getString("photo") else null,
                            )
                        )
                    }
                }
            }
            root.optJSONArray("sessions")?.let { arr ->
                Store.sessions.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    Store.sessions.add(Session(o.getInt("number"), o.getBoolean("connected")))
                }
            }
            root.optJSONArray("conversations")?.let { arr ->
                run {
                    Store.conversations.clear()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val members = mutableListOf<String>()
                        val m = o.getJSONArray("memberIds")
                        for (j in 0 until m.length()) members.add(m.getString(j))
                        Store.conversations.add(
                            Conversation(
                                o.getString("id"), o.optString("title"), o.getBoolean("isGroup"),
                                members, o.optString("preview"),
                                if (o.has("previewSenderId") && !o.isNull("previewSenderId")) o.getString("previewSenderId") else null,
                                o.optString("time"), o.optInt("unread"), o.optString("themeId", "midnight"),
                                if (o.has("photo")) o.getString("photo") else null,
                                o.optBoolean("muted"), o.optBoolean("mentionsOnly"), o.optBoolean("pinned"),
                                o.optBoolean("agentCapEnabled"), o.optInt("agentCap", 10),
                            )
                        )
                    }
                }
            }
            root.optJSONArray("messages")?.let { arr ->
                run {
                    Store.messages.clear()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        Store.messages.add(
                            Message(
                                o.getInt("id"), o.getString("conversationId"), o.getString("senderId"),
                                o.getString("text"), o.optString("time"),
                                if (o.has("replyTo") && !o.isNull("replyTo")) o.getInt("replyTo") else null,
                                o.optString("origin", if (o.getString("senderId") == ME) "USER" else "AGENT"),
                                o.optInt("depth", 0), o.optInt("cycleId", 0), o.optLong("createdAtMs", 0L),
                                if (o.has("reaction")) o.getString("reaction") else null,
                            )
                        )
                    }
                }
            }
            Store.restoreNextId(root.optInt("nextId", 200))
            root.optJSONArray("continueConvs")?.let { arr ->
                Store.continueConvs.clear()
                for (i in 0 until arr.length()) Store.continueConvs.add(arr.getString(i))
            }
            root.optJSONArray("stoppedConvs")?.let { arr ->
                Store.stoppedConvs.clear()
                for (i in 0 until arr.length()) Store.stoppedConvs.add(arr.getString(i))
            }
            root.optJSONObject("guestNames")?.let { obj ->
                Store.guestNames.clear()
                obj.keys().forEach { k -> Store.guestNames[k] = obj.optString(k, "Guest") }
            }
            root.optJSONArray("executions")?.let { arr ->
                Store.executions.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    Store.executions.add(
                        Execution(
                            o.getInt("id"), o.getInt("messageId"), o.getString("agentId"),
                            o.getString("state"),
                            // Older stores have no flag: only states that prove acceptance count.
                            o.optBoolean("delivered", o.getString("state").let { it == "REPLIED" || it == "SENT_WAITING_REPLY" || it == "IGNORED:agent decision" }),
                            o.optInt("attempts", 0),
                        )
                    )
                }
            }
    }

    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "musenger-save").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    private class Snapshot(
        val identities: List<Identity>, val sessions: List<Session>,
        val conversations: List<Conversation>, val messages: List<Message>,
        val executions: List<Execution>, val nextId: Int,
        val continueConvs: List<String>, val stoppedConvs: List<String>,
        val guestNames: Map<String, String> = emptyMap(),
    )

    /**
     * Coalesced + off the main thread: serialising, encrypting and writing the
     * whole store used to run synchronously on every send / state change and
     * froze typing. Only cheap list copies happen on the caller thread.
     */
    fun save() {
        val f = file ?: return
        pending?.let { main.removeCallbacks(it) }
        val task = Runnable {
            val snap = Snapshot(
                Store.identities.toList(), Store.sessions.toList(), Store.conversations.toList(),
                Store.messages.toList(), Store.executions.toList(), Store.peekNextId(),
                Store.continueConvs.toList(), Store.stoppedConvs.toList(), Store.guestNames.toMap(),
            )
            writer.execute {
                runCatching {
                    val text = toJson(snap).toString()
                    // Falls back to plain text if the keystore fails; the Privacy screen shows which.
                    val bytes = runCatching { Vault.seal(text) }.getOrElse { text.toByteArray() }
                    val tmp = File(f.parentFile, f.name + ".tmp")
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(f)) { f.writeBytes(bytes); tmp.delete() }
                }
            }
        }
        pending = task
        main.postDelayed(task, 350)
    }

    private fun toJson(snap: Snapshot): JSONObject {
            val root = JSONObject()
            root.put("version", 2)
            root.put("identities", JSONArray().apply {
                snap.identities.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id); put("name", a.name); put("username", a.username)
                        put("handle", a.handle); put("description", a.description)
                        a.sessionNo?.let { put("sessionNo", it) }
                        if (a.avatar == null) put("noAvatar", true)
                        a.photo?.let { put("photo", it) }
                    })
                }
            })
            root.put("sessions", JSONArray().apply {
                snap.sessions.forEach { s ->
                    put(JSONObject().apply { put("number", s.number); put("connected", s.connected) })
                }
            })
            root.put("conversations", JSONArray().apply {
                snap.conversations.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("title", c.title); put("isGroup", c.isGroup)
                        put("memberIds", JSONArray(c.memberIds)); put("preview", c.preview)
                        c.previewSenderId?.let { put("previewSenderId", it) }
                        put("time", c.time); put("unread", c.unread); put("themeId", c.themeId)
                        c.photo?.let { put("photo", it) }
                        put("muted", c.muted); put("mentionsOnly", c.mentionsOnly); put("pinned", c.pinned)
                        put("agentCapEnabled", c.agentCapEnabled); put("agentCap", c.agentCap)
                    })
                }
            })
            root.put("messages", JSONArray().apply {
                snap.messages.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("conversationId", m.conversationId)
                        put("senderId", m.senderId); put("text", m.text); put("time", m.time)
                        m.replyTo?.let { put("replyTo", it) }
                        put("origin", m.origin); put("depth", m.depth)
                        put("cycleId", m.cycleId); put("createdAtMs", m.createdAtMs)
                        m.reaction?.let { put("reaction", it) }
                    })
                }
            })
            root.put("nextId", snap.nextId)
            root.put("continueConvs", JSONArray(snap.continueConvs))
            root.put("stoppedConvs", JSONArray(snap.stoppedConvs))
            root.put("guestNames", JSONObject(snap.guestNames))
            root.put("executions", JSONArray().apply {
                snap.executions.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id); put("messageId", e.messageId)
                        put("agentId", e.agentId); put("state", e.state); put("delivered", e.delivered); put("attempts", e.attempts)
                    })
                }
            })
            return root
    }
}
