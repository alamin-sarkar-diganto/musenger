package com.musenger.app.data

import androidx.compose.runtime.*
import com.musenger.app.R
import com.musenger.app.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val ME = "user_01"
const val EVERYONE = "everyone"
const val TEAM = "team_core"
const val DEMO_THREAD = "demo_thread"

/** One routed task for one agent. State stays QUEUED until the user confirms send in the agent session. */
data class Execution(val id: Int, val messageId: Int, val agentId: String, val state: String, val delivered: Boolean = false, val attempts: Int = 0)

/** What the ticks under an own message may claim. Nothing here is inferred presence. */
enum class SendStatus { NONE, PENDING, PARTIAL, DELIVERED, FAILED, UNCONFIRMED }
data class SendMark(val status: SendStatus, val seenBy: List<String>)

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

    /** Web guests (v0.4.1): display names only; never agent identities, never sessions. */
    val guestNames = mutableStateMapOf<String, String>()

    fun identity(id: String): Identity = identities.firstOrNull { it.id == id }
        ?: if (id.startsWith("guest_")) Identity(id, guestNames[id] ?: "Guest", "guest", "guest", "Web guest", null, null)
        else Identity(id, "Unknown", "unknown", "unknown", "", null, null)

    fun update(value: Identity) {
        val i = identities.indexOfFirst { it.id == value.id }
        if (i >= 0) identities[i] = value
        // One session slot belongs to one agent.
        value.sessionNo?.let { n ->
            identities.indices.forEach { j ->
                if (identities[j].id != value.id && identities[j].sessionNo == n) identities[j] = identities[j].copy(sessionNo = null)
            }
        }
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
        ReplyEngine.prewarm(agentId); ReplyEngine.process(agentId)
    }

    fun addSession() {
        sessions.add(Session((sessions.maxOfOrNull { it.number } ?: 0) + 1, false))
        Persistence.save()
    }

    fun removeSession(number: Int) {
        sessions.removeAll { it.number == number }
        identities.filter { it.sessionNo == number }.forEach { ReplyEngine.clearSession(it.id) }
        identities.filter { it.sessionNo == number }.forEach { update(it.copy(sessionNo = null)) }
        Persistence.save()
    }

    private val everyoneIds = listOf(ME, "agent_01", "agent_02", "agent_03", "agent_04")

    val conversations = mutableStateListOf(
        Conversation(TEAM, "Team Core", true, everyoneIds, "No messages yet", null, ""),
        Conversation("dm_agent_01", "", false, listOf(ME, "agent_01"), "No messages yet", null, ""),
        Conversation("dm_agent_02", "", false, listOf(ME, "agent_02"), "No messages yet", null, ""),
        Conversation("dm_agent_03", "", false, listOf(ME, "agent_03"), "No messages yet", null, ""),
        Conversation("dm_agent_04", "", false, listOf(ME, "agent_04"), "No messages yet", null, ""),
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

    fun createGroup(name: String, memberIds: List<String>, themeId: String = "midnight", photo: String? = null): String {
        val id = "group_${nextId++}"
        conversations.add(0, Conversation(id, name, true, listOf(ME) + memberIds.distinct(), "Group created locally", null, "Now", themeId = themeId, photo = photo))
        Persistence.save()
        return id
    }

    val messages = mutableStateListOf<Message>()

    private var nextId = 200
    fun peekNextId() = nextId
    fun restoreNextId(value: Int) { if (value > nextId) nextId = value }

    fun searchable(): List<Message> = messages.filterNot { isJunk(it) }
    fun message(id: Int) = messages.firstOrNull { it.id == id }

    private val timeFormat = SimpleDateFormat("d MMM, h:mm a", Locale.US)
    private fun now() = synchronized(timeFormat) { timeFormat.format(Date()) }

    /** Newest conversation goes to the top of the chat list. */
    private fun touch(conversationId: String, body: String, senderId: String, time: String, unread: Int) {
        val i = conversations.indexOfFirst { it.id == conversationId }
        if (i < 0) return
        val c = conversations.removeAt(i)
        conversations.add(0, c.copy(preview = body, previewSenderId = senderId, time = time, unread = c.unread + unread))
    }

    /** Replaces chat-list previews that an older version saved from a junk bubble. */
    fun repairPreviews() {
        conversations.indices.forEach { i ->
            val c = conversations[i]
            val sender = c.previewSenderId
            if (sender == null || sender == ME) return@forEach
            if (!ConversationEngine.isIgnoreReply(c.preview) && !ConversationEngine.hasPromptText(c.preview)) return@forEach
            val last = messages.lastOrNull { it.conversationId == c.id && !isJunk(it) }
            conversations[i] = c.copy(preview = last?.text ?: "No messages yet", previewSenderId = last?.senderId, unread = 0)
        }
    }

    /** Turns typed @handles into permanent ids. */
    private val handleRegex = Regex("@([A-Za-z0-9_]+)")
    private val encodedRegex = Regex("<@([a-z0-9_]+)>")

    fun encode(text: String): String = handleRegex.replace(text) { m ->
        val h = m.groupValues[1]
        val id = if (h.equals(EVERYONE, true)) EVERYONE else identities.firstOrNull { it.handle.equals(h, true) }?.id
        if (id != null) "<@$id>" else m.value
    }

    fun handleOf(id: String) = if (id == EVERYONE) EVERYONE else identity(id).handle
    fun plain(text: String) = encodedRegex.replace(text) { "@" + handleOf(it.groupValues[1]) }

    // Full freedom loop (v0.3.9): agents chat each other with no cap by
    // default. "off" is the only stop; "cholo" clears it and resumes.
    val continueConvs = mutableStateListOf<String>()
    val stoppedConvs = mutableStateListOf<String>()
    // v0.4.0 loop liveness (in-memory): conversations whose agent chain was
    // active this session, last pipeline activity, and bounded auto-continue
    // attempts since the last published agent reply. "off" clears all three.
    val activeLoopConvs = mutableSetOf<String>()
    private val loopActivityAt = mutableMapOf<String, Long>()
    private val continueAttempts = mutableMapOf<String, Int>()
    fun noteLoopActivity(conversationId: String) { loopActivityAt[conversationId] = System.currentTimeMillis() }

    // Agent chat cap (v0.4.3): per-group, persisted on the Conversation.
    // OFF (default) = full-freedom loop. ON = agent-to-agent forwarding
    // stops after agentCap agent messages in the current cycle; a user or
    // guest message (new cycle) or "cholo" starts a fresh count.
    val cappedConvs = mutableStateListOf<String>()

    private fun agentMsgsInCycle(conversationId: String, cycleId: Int): Int =
        messages.count {
            it.conversationId == conversationId && it.origin == "AGENT" &&
                it.cycleId == cycleId && !isJunk(it)
        }

    /** True when this agent message must not be forwarded because the cap is hit. */
    private fun capReached(message: Message): Boolean {
        val conv = conversation(message.conversationId) ?: return false
        if (!conv.agentCapEnabled) return false
        return agentMsgsInCycle(message.conversationId, message.cycleId) >= conv.agentCap
    }

    /** Group Settings: cap on/off + value. Turning it off resumes a capped chain. */
    fun setAgentCap(conversationId: String, enabled: Boolean, cap: Int) {
        changeConversation(conversationId) {
            it.copy(agentCapEnabled = enabled, agentCap = cap.coerceIn(1, 500))
        }
        if (!enabled && conversationId in cappedConvs) {
            cappedConvs.remove(conversationId)
            resumeLast(conversationId, nextId++)
            Persistence.save()
        }
    }

    fun send(conversationId: String, text: String, replyTo: Int? = null) {
        val body = encode(text.trim())
        if (body.isEmpty()) return
        val id = nextId++
        val m = Message(id, conversationId, ME, body, now(), replyTo,
            origin = "USER", depth = 0, cycleId = id, createdAtMs = System.currentTimeMillis())
        messages.add(m)
        touch(conversationId, body, ME, m.time, 0)
        when (ConversationEngine.flowCommand(body)) {
            ConversationEngine.FlowCommand.STOP -> halt(conversationId)
            ConversationEngine.FlowCommand.CONTINUE -> {
                stoppedConvs.remove(conversationId)
                if (conversationId !in continueConvs) continueConvs.add(conversationId)
                // Resume a stopped/dead chain: re-route the last
                // agent message as a fresh cycle. If none, "cholo" itself is
                // delivered so agents pick the conversation up.
                if (!resumeLast(conversationId, id)) route(m)
            }
            ConversationEngine.FlowCommand.NONE -> route(m)
        }
        Persistence.save()
    }

    /**
     * Web guest message (v0.4.1), hosted on this phone: attributed to the
     * guest, routed to agents like a user message. Flow commands ("off" /
     * "cholo") stay owner-only — a guest saying them is just chat.
     */
    fun sendGuest(conversationId: String, guestId: String, guestName: String, text: String): Message? {
        val body = encode(text.trim().take(2000))
        if (body.isEmpty() || conversation(conversationId) == null) return null
        guestNames[guestId] = guestName.trim().take(40).ifBlank { "Guest" }
        val id = nextId++
        val m = Message(id, conversationId, guestId, body, now(), null,
            origin = "GUEST", depth = 0, cycleId = id, createdAtMs = System.currentTimeMillis())
        messages.add(m)
        touch(conversationId, body, guestId, m.time, 1)
        route(m)
        Persistence.save()
        return m
    }

    /** "off": no more agent-to-agent forwarding here until "cholo". Queued auto work is dropped. */
    private fun halt(conversationId: String) {
        continueConvs.remove(conversationId)
        activeLoopConvs.remove(conversationId); continueAttempts.remove(conversationId)
        if (conversationId !in stoppedConvs) stoppedConvs.add(conversationId)
        val agentMsgIds = messages.filter { it.conversationId == conversationId && it.origin == "AGENT" }.map { it.id }.toSet()
        executions.indices.forEach { i ->
            val e = executions[i]
            if (e.messageId in agentMsgIds && e.state == "QUEUED") executions[i] = e.copy(state = "IGNORED:stopped")
        }
    }

    /** Re-route the newest agent message with depth/cycle reset. False if there is none. */
    private fun resumeLast(conversationId: String, cycleId: Int): Boolean {
        if (conversation(conversationId)?.isGroup != true) return false
        val i = messages.indexOfLast { it.conversationId == conversationId && it.origin == "AGENT" && !isJunk(it) }
        if (i < 0) return false
        val fresh = messages[i].copy(depth = 0, cycleId = cycleId, createdAtMs = System.currentTimeMillis())
        messages[i] = fresh
        // v0.4.0: FAILED/UNKNOWN rows also blocked re-delivery via route
        // dedupe, so "cholo" resumed nothing when the chain died on errors.
        executions.removeAll { it.messageId == fresh.id && it.state != "REPLIED" }
        continueAttempts.remove(conversationId)
        cappedConvs.remove(conversationId) // "cholo" = fresh cycle, fresh cap count
        route(fresh)
        return true
    }

    /**
     * Conversation event dispatcher. User messages keep the exact old
     * behaviour (mention = only those agents, no mention = broadcast).
     * Agent messages are events too: they are delivered to the OTHER member
     * agents of a group (never the sender, never in a DM), with no cap:
     * only dedupe and the user's "off" stop forwarding. Each recipient agent
     * then decides RESPOND/IGNORE itself in its own session.
     */
    /** IGNORE bubbles and prompt echoes (including ones saved by older versions) are never shown or forwarded. */
    fun isJunk(m: Message): Boolean = m.senderId != ME && !m.senderId.startsWith("guest_") &&
        (ConversationEngine.isIgnoreReply(m.text) || ConversationEngine.hasPromptText(m.text))

    fun route(message: Message) {
        if (isJunk(message)) return
        val conv = conversation(message.conversationId) ?: return
        val ids = encodedRegex.findAll(message.text).map { it.groupValues[1] }.toSet()
        val members = conv.memberIds
        val memberAgents = agents.filter { it.id in members }.map { it.id }
        val repliedTo = message.replyTo?.let { message(it)?.senderId }
        val origin = ConversationEngine.originOf(message.senderId)
        if (origin == ConversationEngine.Origin.AGENT && !conv.isGroup) return
        // "off" said: agent replies still publish, but are not forwarded.
        if (origin == ConversationEngine.Origin.AGENT && message.conversationId in stoppedConvs) return
        // Agent chat cap (v0.4.3): reply publishes, forwarding stops at cap.
        if (origin == ConversationEngine.Origin.AGENT && capReached(message)) {
            if (message.conversationId !in cappedConvs) cappedConvs.add(message.conversationId)
            activeLoopConvs.remove(message.conversationId)
            return
        }
        if (origin != ConversationEngine.Origin.AGENT) cappedConvs.remove(message.conversationId)
        val targets = ConversationEngine.targets(
            message.senderId, memberAgents, ids - EVERYONE, EVERYONE in ids, repliedTo,
        )
        if (origin == ConversationEngine.Origin.AGENT) {
            activeLoopConvs.add(message.conversationId); noteLoopActivity(message.conversationId)
            KeepAlive.ensure()
        }
        targets.forEach { agentId ->
            if (executions.any { it.messageId == message.id && it.agentId == agentId }) return@forEach
            // v0.4.0 anti-backlog: every agent reply routes to 3 others, so a
            // FIFO queue grows faster than serial per-agent jobs drain it and
            // replies arrive minutes late (Mikasa) or the loop looks stuck.
            // A newer agent message supersedes older still-queued broadcast
            // deliveries to the same agent in this conversation; user
            // messages and explicit mentions are never superseded.
            if (origin == ConversationEngine.Origin.AGENT) {
                executions.indices.forEach { i ->
                    val e = executions[i]
                    if (e.agentId == agentId && e.state == "QUEUED") {
                        val old = message(e.messageId)
                        val oldMentioned = old != null && encodedRegex.findAll(old.text)
                            .any { it.groupValues[1] == agentId }
                        if (old != null && old.origin == "AGENT" &&
                            old.conversationId == message.conversationId && !oldMentioned
                        ) executions[i] = e.copy(state = "IGNORED:superseded")
                    }
                }
            }
            // Full freedom: no depth/cycle/per-agent cap, no cooldown, no TTL.
            // Dedupe above (same message -> same agent) and "off" are the
            // only stops; IGNORE/WAIT remain the recipient agent's choice.
            executions.add(Execution(nextId++, message.id, agentId, "QUEUED"))
        }
        // User tapping Send (or an agent reply landing) is the trigger; route
        // into each connected agent session and bring replies back here.
        ReplyEngine.processAll()
    }

    /** Text actually injected into a recipient session for [message]. */
    fun deliveryText(message: Message, recipientId: String): String {
        val plain = plain(message.text)
        if (message.origin == "GUEST") {
            val mentioned = encodedRegex.findAll(message.text).any { it.groupValues[1] == recipientId }
            return ConversationEngine.deliveryText(identity(message.senderId).name + " (guest)", plain, mentioned)
        }
        if (message.origin != "AGENT") return plain
        val mentioned = encodedRegex.findAll(message.text).any { it.groupValues[1] == recipientId }
        return ConversationEngine.deliveryText(identity(message.senderId).name, plain, mentioned)
    }

    /**
     * Incoming reply detected in the agent session, posted to unified thread.
     * The only place an agent bubble is created, so pacing and agent-to-agent
     * routing can never see what is rejected here. False = nothing published.
     */
    fun addAgentReply(agentId: String, conversationId: String, replyToMsgId: Int, text: String): Boolean {
        val body = text.trim()
        if (body.isEmpty() || ConversationEngine.isIgnoreReply(body) || ConversationEngine.hasPromptText(body)) return false
        if (conversation(conversationId) == null) return false
        val parent = message(replyToMsgId)
        // Dedupe only an exact duplicate capture: same agent, same parent
        // message, same words. Natural repeats later in a long loop are
        // real chat and must not kill the chain (v0.3.9).
        val encoded = encode(body)
        if (messages.any {
                it.senderId == agentId && it.conversationId == conversationId &&
                    it.replyTo == replyToMsgId && ConversationEngine.sameReply(it.text, encoded)
            }
        ) return false
        val m = Message(nextId++, conversationId, agentId, encoded, now(), replyToMsgId,
            origin = "AGENT", depth = (parent?.depth ?: 0) + 1,
            cycleId = parent?.cycleId?.takeIf { it != 0 } ?: replyToMsgId,
            createdAtMs = System.currentTimeMillis())
        messages.add(m)
        continueAttempts.remove(conversationId); noteLoopActivity(conversationId)
        // Display is paced; routing to the other agents is immediate.
        Pacer.hold(m)
        Persistence.save()
        route(m)
        return true
    }

    /** A paced reply becomes visible: list order follows what the user actually saw. */
    fun reveal(messageId: Int) {
        val i = messages.indexOfFirst { it.id == messageId }
        if (i < 0) return
        val m = messages[i]
        if (i != messages.lastIndex) { messages.removeAt(i); messages.add(m) }
        val c = conversation(m.conversationId) ?: return
        touch(c.id, m.text, m.senderId, m.time, 1)
        val body = plain(m.text)
        val mine = body.contains("@" + identity(ME).handle, true) || body.contains("@" + EVERYONE, true)
        Notify.reply(c, identity(m.senderId).name, body, mine)
        Persistence.save()
    }

    /**
     * Watchdog entry (ReplyEngine, every 15s): a chain that was active this
     * session, is not stopped, and has had no queued/running work for 15s
     * died on IGNORE/FAILED/UNKNOWN, not on a cap. Re-route the last agent
     * message to agents who never replied to it. Bounded: 3 attempts with
     * no new published reply, then pause honestly ("cholo" resumes).
     */
    fun continueChainIfIdle(): Boolean {
        var acted = false
        for (convId in activeLoopConvs.toList()) {
            if (convId in stoppedConvs) continue
            if (convId in cappedConvs) continue // cap hit: only user/guest/cholo resumes
            val conv = conversation(convId) ?: continue
            if (!conv.isGroup) continue
            val msgIds = messages.filter { it.conversationId == convId }.map { it.id }.toSet()
            val busy = executions.any {
                it.messageId in msgIds && (it.state == "QUEUED" || it.state == "RETRY_WAIT" ||
                    it.state.startsWith("SENDING") || it.state == "SENT_WAITING_REPLY")
            }
            if (busy) continue
            if (System.currentTimeMillis() - (loopActivityAt[convId] ?: 0L) < 15_000) continue
            val last = messages.lastOrNull { it.conversationId == convId && it.origin == "AGENT" && !isJunk(it) }
                ?: continue
            val attempts = continueAttempts[convId] ?: 0
            if (attempts >= 3) { activeLoopConvs.remove(convId); continue }
            continueAttempts[convId] = attempts + 1
            noteLoopActivity(convId)
            executions.removeAll { it.messageId == last.id && it.state != "REPLIED" }
            route(last)
            acted = true
        }
        return acted
    }

    fun setReaction(messageId: Int, emoji: String?) {
        val i = messages.indexOfFirst { it.id == messageId }
        if (i >= 0) { messages[i] = messages[i].copy(reaction = emoji); Persistence.save() }
    }

    fun mark(messageId: Int, known: List<Execution>? = null): SendMark {
        // Ignored rows (stopped/duplicate/agent decision) were never sent.
        val execs = (known ?: executions.filter { it.messageId == messageId })
            .filter { !it.state.startsWith("IGNORED:") }
        val seen = execs.filter { it.delivered }.map { it.agentId }
        val status = when {
            execs.isEmpty() -> SendStatus.NONE
            execs.any { it.state.startsWith("FAILED") } -> SendStatus.FAILED
            execs.any { it.state.startsWith("UNKNOWN") } -> SendStatus.UNCONFIRMED
            seen.size == execs.size -> SendStatus.DELIVERED
            seen.isNotEmpty() -> SendStatus.PARTIAL
            else -> SendStatus.PENDING
        }
        return SendMark(status, seen)
    }

    /** Agents the app is currently waiting on, plus the one whose paced bubble is next. */
    fun typing(conversationId: String): List<String> {
        val waiting = executions.filter { it.state == "SENT_WAITING_REPLY" && message(it.messageId)?.conversationId == conversationId }
            .map { it.agentId }
        val next = Pacer.held.firstOrNull { it.conversationId == conversationId }?.senderId
        return (listOfNotNull(next) + waiting).distinct()
    }

    fun changeConversation(id: String, change: (Conversation) -> Conversation) {
        val i = conversations.indexOfFirst { it.id == id }
        if (i >= 0) { conversations[i] = change(conversations[i]); Persistence.save() }
    }

    fun updateGroup(id: String, title: String, agentIds: List<String>) {
        changeConversation(id) { it.copy(title = title, memberIds = listOf(ME) + agentIds.distinct()) }
        val ids = messages.filter { it.conversationId == id }.map { it.id }.toSet()
        executions.removeAll { it.messageId in ids && it.state == "QUEUED" && it.agentId !in agentIds }
    }

    fun setGroupTheme(conversationId: String, themeId: String) {
        val i = conversations.indexOfFirst { it.id == conversationId }
        if (i >= 0) { conversations[i] = conversations[i].copy(themeId = themeId); Persistence.save() }
    }

    fun markRead(conversationId: String) {
        val i = conversations.indexOfFirst { it.id == conversationId }
        if (i >= 0 && conversations[i].unread != 0) {
            conversations[i] = conversations[i].copy(unread = 0)
            Persistence.save()
        }
    }

    fun togglePin(conversationId: String) =
        changeConversation(conversationId) { it.copy(pinned = !it.pinned) }

    fun markUnread(conversationId: String) =
        changeConversation(conversationId) { if (it.unread == 0) it.copy(unread = 1) else it }

    /** Delete chat: conversation + its messages gone (confirm in UI first). */
    fun deleteChat(conversationId: String) {
        leave(conversationId)
        messages.removeAll { it.conversationId == conversationId }
        Persistence.save()
    }

    fun leave(conversationId: String) {
        conversations.removeAll { it.id == conversationId }
        Pacer.drop(conversationId)
        // History stays; only work still waiting to be sent is dropped.
        val ids = messages.filter { it.conversationId == conversationId }.map { it.id }.toSet()
        executions.removeAll { it.messageId in ids && it.state != "REPLIED" }
        ReplyEngine.cancelConversation(conversationId)
        Persistence.save()
    }
}
