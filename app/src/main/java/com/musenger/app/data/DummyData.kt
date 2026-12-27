package com.musenger.app.data

import androidx.compose.runtime.*
import com.musenger.app.R
import com.musenger.app.model.*

const val ME = "user_01"
const val EVERYONE = "everyone"
const val TEAM = "team_core"
const val DEMO_THREAD = "demo_thread"

/** One routed task for one agent. State stays QUEUED until the user confirms send in the agent session. */
data class Execution(val id: Int, val messageId: Int, val agentId: String, val state: String)

/** Local identity registry + messaging store. Persisted locally; nothing is sent without user confirmation. */
object Store {
    val identities = mutableStateListOf(
        Identity(ME, "Alamin", "alamin", "alamin", "Project owner", R.drawable.avatar_alamin, null),
        Identity("agent_01", "Rem", "rem", "rem", "Team lead", R.drawable.avatar_rem, 1),
        Identity("agent_02", "Mikasa", "mikasa", "mikasa", "Build audit", R.drawable.avatar_mikasa, 2),
        Identity("agent_03", "Yor", "yor", "yor", "Design", R.drawable.avatar_yor, 3),
        Identity("agent_04", "Anya", "anya", "anya", "QA checklist", R.drawable.avatar_anya, 4),
    )
    val sessions = mutableStateListOf(Session(1, false), Session(2, false), Session(3, false), Session(4, false))
    val executions = mutableStateListOf<Execution>()
    val agents: List<Identity> get() = identities.filter { it.id != ME }
    val defaultAvatars = mapOf(
        ME to R.drawable.avatar_alamin, "agent_01" to R.drawable.avatar_rem, "agent_02" to R.drawable.avatar_mikasa,
        "agent_03" to R.drawable.avatar_yor, "agent_04" to R.drawable.avatar_anya,
    )

    fun identity(id: String): Identity = identities.firstOrNull { it.id == id }
        ?: Identity(id, "Unknown", "unknown", "unknown", "", null, null)

    fun update(value: Identity) {
        val i = identities.indexOfFirst { it.id == value.id }
        if (i >= 0) identities[i] = value
        Persistence.save()
    }

    fun handleTaken(handle: String, ownerId: String) =
        handle.equals(EVERYONE, true) || identities.any { it.id != ownerId && it.handle.equals(handle, true) }

    fun addAgent(): String {
        var n = identities.size
        while (handleTaken("agent$n", "") || identities.any { it.id == "agent_0$n" }) n++
        val id = "agent_0$n"
        identities.add(Identity(id, "New agent", "agent$n", "agent$n", "", null, null))
        Persistence.save()
        return id
    }

    fun connected(id: String): Boolean {
        val n = identity(id).sessionNo ?: return false
        return sessions.any { it.number == n && it.connected }
    }

    fun status(id: String) = if (connected(id)) "Connected" else "Disconnected"

    fun setSession(number: Int, connected: Boolean) {
        val i = sessions.indexOfFirst { it.number == number }
        if (i >= 0) sessions[i] = Session(number, connected)
        Persistence.save()
    }

    /** Manual login finished in the agent's isolated session container. */
    fun markLoggedIn(agentId: String) {
        val a = identity(agentId)
        val n = a.sessionNo ?: run {
            addSession()
            sessions.last().number
        }
        if (a.sessionNo == null) update(a.copy(sessionNo = n))
        setSession(n, true)
    }

    fun addSession() {
        sessions.add(Session((sessions.maxOfOrNull { it.number } ?: 0) + 1, false))
        Persistence.save()
    }

    fun removeSession(number: Int) {
        sessions.removeAll { it.number == number }
        identities.filter { it.sessionNo == number }.forEach { update(it.copy(sessionNo = null)) }
        Persistence.save()
    }

    private val everyoneIds = listOf(ME, "agent_01", "agent_02", "agent_03", "agent_04")

    val conversations = mutableStateListOf(
        Conversation(TEAM, "Team Core", true, everyoneIds, "Blueprint ta ready, review koro", "agent_01", "10:24", 3),
        Conversation("dm_agent_01", "", false, listOf(ME, "agent_01"), "Engine gate niye decision lagbe", null, "10:18", 1),
        Conversation("dm_agent_02", "", false, listOf(ME, "agent_02"), "Build ta audit kore janacchi", null, "09:52"),
        Conversation("dm_agent_03", "", false, listOf(ME, "agent_03"), "Design option 2 ta pathaisi", null, "09:31", 2),
        Conversation("dm_agent_04", "", false, listOf(ME, "agent_04"), "QA checklist update hoise", null, "Yesterday"),
        Conversation("release", "Release Room", true, everyoneIds, "<@everyone> standup 9 tay", ME, "Yesterday"),
    )

    fun conversation(id: String) = conversations.firstOrNull { it.id == id }

    fun dmFor(agentId: String): String {
        val id = "dm_$agentId"
        if (conversation(id) == null) {
            conversations.add(Conversation(id, "", false, listOf(ME, agentId), "No messages yet", null, ""))
            Persistence.save()
        }
        return id
    }

    fun createGroup(name: String, memberIds: List<String>): String {
        val id = "group_${conversations.size}"
        conversations.add(0, Conversation(id, name, true, listOf(ME) + memberIds, "Group created locally", null, "Now"))
        Persistence.save()
        return id
    }

    val messages = mutableStateListOf(
        Message(1, TEAM, ME, "<@everyone> standup 10 minute por", "10:15"),
        Message(2, TEAM, "agent_01", "<@user_01> report ready, dekhe nio", "10:16"),
        Message(3, TEAM, "agent_03", "<@agent_02> audit result ta ekhane dio", "10:17"),
        Message(4, TEAM, "agent_02", "<@agent_01> bujhsi, pathacchi", "10:18"),
        Message(5, TEAM, ME, "<@agent_01> engine plan ta final?", "10:20"),
        Message(6, TEAM, "agent_01", "Plan ready beb. Phase gate onujayi age research, tarpor proof.", "10:21"),
        Message(7, TEAM, "agent_03", "<@agent_02> build audit ta dekho to", "10:22", replyTo = 6),
        Message(8, TEAM, "agent_02", "Dekhtesi. Result ei thread ei dibo.", "10:23"),
        Message(9, "dm_agent_01", ME, "Beb, aajker plan ta bolo to", "09:58"),
        Message(10, "dm_agent_01", "agent_01", "Age research review, tarpor Phase 0 proof. Coding approval er age na.", "09:59"),
        Message(11, "dm_agent_01", ME, "Thik ase, report ta ekhanei dio", "10:00"),
        Message(12, DEMO_THREAD, "agent_01", "Engine plan ready. Age research, tarpor proof.", "10:21"),
        Message(13, DEMO_THREAD, ME, "Proof er criteria ki ki?", "10:22", replyTo = 12),
        Message(14, DEMO_THREAD, "agent_01", "Login, route, reply — 3 tai verified hole pass.", "10:23", replyTo = 13),
        Message(15, "dm_agent_02", "agent_02", "Build ta audit kore janacchi", "09:52"),
        Message(16, "dm_agent_03", "agent_03", "Design option 2 ta pathaisi", "09:31"),
        Message(17, "dm_agent_04", "agent_04", "QA checklist update hoise", "Yesterday"),
        Message(18, "release", ME, "<@everyone> standup 9 tay", "Yesterday"),
    )

    /** Older local history, used only by search. */
    val archive = listOf(
        Message(101, TEAM, "agent_01", "Blueprint ta ready, review koro", "10:24"),
        Message(102, "release", "agent_03", "blueprint onujayi design v2", "09:31"),
        Message(103, TEAM, "agent_02", "build audit kore janacchi", "09:52"),
        Message(104, TEAM, "agent_03", "<@agent_02> audit result ta dio", "10:17"),
        Message(105, TEAM, "agent_01", "audit gate pass holei release", "Yesterday"),
    )

    private var nextId = 200
    fun peekNextId() = nextId
    fun restoreNextId(value: Int) { if (value > nextId) nextId = value }
    private val sentIds = mutableStateListOf<Int>()

    fun searchable(): List<Message> = archive + messages.filter { it.id in sentIds }
    fun message(id: Int) = messages.firstOrNull { it.id == id } ?: archive.firstOrNull { it.id == id }
    fun sentThisSession(id: Int) = id in sentIds

    /** Turns typed @handles into permanent ids. */
    fun encode(text: String): String = Regex("@([A-Za-z0-9_]+)").replace(text) { m ->
        val h = m.groupValues[1]
        val id = if (h.equals(EVERYONE, true)) EVERYONE else identities.firstOrNull { it.handle.equals(h, true) }?.id
        if (id != null) "<@$id>" else m.value
    }

    fun handleOf(id: String) = if (id == EVERYONE) EVERYONE else identity(id).handle
    fun plain(text: String) = Regex("<@([a-z0-9_]+)>").replace(text) { "@" + handleOf(it.groupValues[1]) }

    fun send(conversationId: String, text: String, replyTo: Int? = null) {
        val body = encode(text.trim())
        if (body.isEmpty()) return
        val m = Message(nextId++, conversationId, ME, body, "Now", replyTo)
        messages.add(m)
        sentIds.add(m.id)
        val i = conversations.indexOfFirst { it.id == conversationId }
        if (i >= 0) conversations[i] = conversations[i].copy(preview = body, previewSenderId = ME, time = "Now")
        route(m)
        Persistence.save()
    }

    /** Mention router: one queued execution per mentioned agent. No auto-send. */
    fun route(message: Message) {
        val ids = Regex("<@([a-z0-9_]+)>").findAll(message.text).map { it.groupValues[1] }.toSet()
        val targets = when {
            EVERYONE in ids -> agents.map { it.id }
            ids.isNotEmpty() -> ids.filter { id -> agents.any { it.id == id } }
            else -> conversation(message.conversationId)?.memberIds?.filter { id -> agents.any { it.id == id } } ?: emptyList()
        }
        targets.distinct().forEach { agentId ->
            executions.add(Execution(nextId++, message.id, agentId, "QUEUED"))
        }
    }

    fun markRead(conversationId: String) {
        val i = conversations.indexOfFirst { it.id == conversationId }
        if (i >= 0 && conversations[i].unread != 0) {
            conversations[i] = conversations[i].copy(unread = 0)
            Persistence.save()
        }
    }

    fun leave(conversationId: String) {
        conversations.removeAll { it.id == conversationId }
        Persistence.save()
    }
}
