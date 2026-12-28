package com.musenger.app.data

import android.content.Context
import com.musenger.app.model.Conversation
import com.musenger.app.model.Identity
import com.musenger.app.model.Message
import com.musenger.app.model.Session
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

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
    fun export(): String = toJson().toString(2)

    /** Replaces local data with a backup. On any error the current data is put back. */
    fun import(text: String): Boolean {
        val before = toJson().toString()
        return runCatching {
            val root = JSONObject(text)
            require(root.getInt("version") == 2)
            root.getJSONArray("identities"); root.getJSONArray("conversations"); root.getJSONArray("messages")
            Store.agents.forEach { ReplyEngine.release(it.id) }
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
                                o.optBoolean("muted"), o.optBoolean("mentionsOnly"),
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
                            )
                        )
                    }
                }
            }
            Store.restoreNextId(root.optInt("nextId", 200))
            root.optJSONArray("executions")?.let { arr ->
                Store.executions.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    Store.executions.add(
                        Execution(
                            o.getInt("id"), o.getInt("messageId"), o.getString("agentId"),
                            o.getString("state"),
                        )
                    )
                }
            }
    }

    fun save() {
        val f = file ?: return
        runCatching {
            val text = toJson().toString()
            // Falls back to plain text if the keystore fails; the Privacy screen shows which.
            val bytes = runCatching { Vault.seal(text) }.getOrElse { text.toByteArray() }
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(f)) { f.writeBytes(bytes); tmp.delete() }
        }
    }

    private fun toJson(): JSONObject {
            val root = JSONObject()
            root.put("version", 2)
            root.put("identities", JSONArray().apply {
                Store.identities.forEach { a ->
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
                Store.sessions.forEach { s ->
                    put(JSONObject().apply { put("number", s.number); put("connected", s.connected) })
                }
            })
            root.put("conversations", JSONArray().apply {
                Store.conversations.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("title", c.title); put("isGroup", c.isGroup)
                        put("memberIds", JSONArray(c.memberIds)); put("preview", c.preview)
                        c.previewSenderId?.let { put("previewSenderId", it) }
                        put("time", c.time); put("unread", c.unread); put("themeId", c.themeId)
                        c.photo?.let { put("photo", it) }
                        put("muted", c.muted); put("mentionsOnly", c.mentionsOnly)
                    })
                }
            })
            root.put("messages", JSONArray().apply {
                Store.messages.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("conversationId", m.conversationId)
                        put("senderId", m.senderId); put("text", m.text); put("time", m.time)
                        m.replyTo?.let { put("replyTo", it) }
                    })
                }
            })
            root.put("nextId", Store.peekNextId())
            root.put("executions", JSONArray().apply {
                Store.executions.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id); put("messageId", e.messageId)
                        put("agentId", e.agentId); put("state", e.state)
                    })
                }
            })
            return root
    }
}
