package com.musenger.app.data

/**
 * Autonomous group conversation engine (v0.3.0).
 *
 * Root cause fixed here: before this, Store.addAgentReply() only published an
 * agent reply to the unified thread. Agent-generated messages never re-entered
 * the routing pipeline, so no other agent was ever triggered by them.
 *
 * Now every published message is a conversation event:
 *   USER message  -> mention targets, or broadcast to all member agents
 *   AGENT message -> delivered to the OTHER member agents (never itself),
 *                    each of which independently decides RESPOND / IGNORE /
 *                    WAIT inside its own Muse session (the delivery text
 *                    offers an exact "IGNORE" reply, which is honoured and
 *                    never published).
 *
 * This file is pure logic (no Android deps) so the decision / dedupe / loop
 * rules can be unit-tested on the JVM. Store owns state; ReplyEngine owns
 * session delivery. No Muse API is invented: delivery is the existing
 * logged-in WebView session pipeline.
 */
object ConversationEngine {
    enum class Origin { USER, AGENT, SYSTEM }
    enum class Decision { RESPOND, IGNORE, WAIT }

    // Full freedom loop (v0.3.9): no depth / per-cycle / per-agent cap, no
    // cooldown drop, no TTL drop. Agents keep chatting each other until the
    // user says "off" (Store.halt). The only local blocks left are dedupe
    // (same message -> same agent once) and the agent's own IGNORE/WAIT.
    // "cholo" clears a stopped state and resumes from the last agent message.

    enum class FlowCommand { CONTINUE, STOP, NONE }
    private val continueWords = setOf("cholo","choluk","cholte","chalao","continue","resume")
    private val stopWords = setOf("off","stop","tham","thamo","thamaw","bondho","halt")

    /** "cholo"/"off" as the whole message (mentions/punctuation ignored). */
    fun flowCommand(text: String): FlowCommand {
        val words = text.lowercase()
            .replace(Regex("<@[a-z0-9_]+>"), " ")
            .replace(Regex("@[a-z0-9_]+"), " ")
            .replace(Regex("[^a-z\\s]"), " ")
            .trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 3) return FlowCommand.NONE
        return when {
            words.any { it in stopWords } -> FlowCommand.STOP
            words.any { it in continueWords } -> FlowCommand.CONTINUE
            else -> FlowCommand.NONE
        }
    }

    fun originOf(senderId: String): Origin = if (senderId == ME) Origin.USER else Origin.AGENT

    // UID (v0.4.0): every forwarded/agent message ends with the sender's
    // bracket UID so agents know who texted and who is mentioned, instead
    // of everyone just replying "beb". Rem(1) Mikasa(2) Yor(3) Anya(4),
    // Alamin(0). Unknown/new agents get no UID rather than a wrong one.
    private val uids = mapOf(ME to 0, "agent_01" to 1, "agent_02" to 2, "agent_03" to 3, "agent_04" to 4)
    fun uidOf(id: String): Int? = uids[id]
    fun tag(name: String, id: String): String = uidOf(id)?.let { "$name($it)" } ?: name
    private val uidSuffix = Regex("""\s*\(\d+\)\s*$""")
    /** Body guaranteed to end with the sender's own (uid); a wrong trailing UID is replaced. */
    fun withUid(body: String, senderId: String): String {
        val uid = uidOf(senderId) ?: return body.trim()
        return uidSuffix.replace(body.trim(), "") + " ($uid)"
    }

    /**
     * Who should receive [senderId]'s message.
     * - User + mentions: exactly the mentioned member agents (unchanged).
     * - User, no mention: broadcast to all member agents (unchanged).
     * - Agent: the other member agents; if the agent @mentions specific
     *   agents, only those. An agent never receives its own message.
     */
    fun targets(
        senderId: String,
        memberAgentIds: List<String>,
        mentionedIds: Set<String>,
        everyoneMentioned: Boolean,
        repliedToSenderId: String?,
    ): List<String> {
        val members = memberAgentIds.distinct()
        return when (originOf(senderId)) {
            Origin.USER -> when {
                everyoneMentioned -> members
                mentionedIds.isNotEmpty() -> mentionedIds.filter { it in members }
                repliedToSenderId != null && repliedToSenderId in members -> listOf(repliedToSenderId)
                else -> members
            }
            Origin.AGENT -> {
                val others = members.filter { it != senderId }
                val named = mentionedIds.filter { it in others }
                if (named.isNotEmpty() || everyoneMentioned) {
                    if (everyoneMentioned) others else named
                } else others
            }
            Origin.SYSTEM -> emptyList()
        }.distinct()
    }

    /**
     * Local gate before an automatic (agent-triggered) delivery is queued.
     * Full freedom: depth/cycle/cooldown/TTL never block. Only an exact
     * duplicate delivery (same message to same agent) is dropped. The
     * RESPOND/IGNORE choice stays the agent's own, made in its session;
     * stopping the loop is the user's "off", enforced in Store.route/halt.
     * Parameters kept for call-site compatibility; counts are ignored.
     */
    fun gate(
        depth: Int,
        autoInCycle: Int,
        autoForAgentInCycle: Int,
        lastAutoAtMs: Long,
        nowMs: Long,
        createdAtMs: Long,
        alreadyQueuedOrDone: Boolean,
        continueMode: Boolean = false,
    ): Decision = if (alreadyQueuedOrDone) Decision.IGNORE else Decision.RESPOND

    /** IGNORE alone, any case, with any punctuation, symbols or emoji around it. */
    private val ignoreOnly = Regex("""^[\s\p{P}\p{S}\p{M}\p{Cf}]*ignore(?:\s*\(\d+\))?[\s\p{P}\p{S}\p{M}\p{Cf}]*$""", RegexOption.IGNORE_CASE)
    private val waitTokens = setOf("WAIT", "[WAIT]")

    /** A reply that must never be published or forwarded, whoever triggered it. */
    fun isIgnoreReply(text: String): Boolean = ignoreOnly.matches(text)

    /** WAIT stays a silent answer only to agent messages: to the user it can be a real reply. */
    fun isWaitReply(text: String): Boolean =
        uidSuffix.replace(text.trim(), "").trim().trimEnd('.', '!').uppercase() in waitTokens

    // Text only the app writes. The legacy lines cover chats that still hold the v0.3.6 prompt.
    private val roleLabel = Regex("""^\s*(?:(?:assistant|user) message|(?:you|assistant|muse)\s*:)\s*""", RegexOption.IGNORE_CASE)
    private val legacyPrompt = Regex(
        """\[Musenger group][\s\S]*?(?:sudhu\s+IGNORE\s+lekho,\s*ar\s+kichu\s+na\.|no\s+recap/quote/label\)\.(?!\s*Relevant\s+na))""",
        RegexOption.IGNORE_CASE,
    )
    private val shortPrompt = Regex("""\[[^\]\n]{1,40}][^\n]*?\(reply max 30 words[^)]*\)""", RegexOption.IGNORE_CASE)
    private val strayInstruction = Regex("""\(reply max 30 words[^)]*\)""", RegexOption.IGNORE_CASE)

    /** True for text that carries any part of a forwarded prompt. */
    fun hasPromptText(text: String): Boolean =
        text.contains("[Musenger group]", true) || strayInstruction.containsMatchIn(text) ||
            text.contains("sudhu IGNORE lekho", true) ||
            text.contains("end your reply with", true)

    /**
     * The agent's own words from a captured page node: role labels, the
     * agent's own name label and any echoed prompt are removed. Empty = there
     * is no reply in this node (yet).
     */
    fun cleanCapture(captured: String, sent: String, agentName: String): String {
        var t = captured.trim()
        // Our exact outgoing prompt, however the page re-wrapped its whitespace.
        if (hasPromptText(sent)) {
            val words = sent.trim().split(Regex("\\s+")).joinToString("\\s*") { Regex.escape(it) }
            t = Regex(words).replace(t, "")
        }
        t = shortPrompt.replace(legacyPrompt.replace(t, ""), "")
        // v0.4.0 delivery prefix "[Rem(1) to Mikasa(2), ...]" echoed back.
        t = Regex("""^\s*\[[^\]\n]*\(\d+\)[^\]\n]*\bto\b[^\]\n]*]\s*""", RegexOption.IGNORE_CASE).replace(t, "")
        // A cut-off echo (still rendering, or truncated) is not a reply.
        if (hasPromptText(t)) return ""
        if (Regex("""^\s*\[[^\]\n]*\(\d+\)[^\]\n]*\bto\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) return ""
        val ownName = Regex("""^\s*(?:\[${Regex.escape(agentName)}]|${Regex.escape(agentName)}\s*:)\s*""", RegexOption.IGNORE_CASE)
        var before: String
        do {
            before = t
            t = ownName.replace(roleLabel.replace(t, ""), "")
        } while (t != before)
        t = t.trim()
        // What is left of a bare echo of the user's own message ("You: hi").
        if (captured.trim().startsWith("you:", true) && t == sent.trim()) return ""
        return t
    }

    /** Same words, ignoring case and spacing. */
    fun sameReply(a: String, b: String): Boolean {
        fun key(s: String) = s.trim().replace(Regex("\\s+"), " ").lowercase()
        return key(a) == key(b)
    }

    fun dedupeKey(messageId: Int, agentId: String) = "$messageId->$agentId"

    /**
     * Text delivered into a recipient agent's "group" session for an
     * agent-originated message: one line, so little can leak into a capture.
     * User messages are delivered verbatim (existing behaviour).
     */
    fun deliveryText(
        senderName: String, plainText: String, mentionedRecipient: Boolean,
        senderId: String = "", recipientName: String = "", recipientId: String = "",
    ): String {
        val body = withUid(plainText.trim().replace(Regex("\\s*\\n\\s*"), " "), senderId)
        val to = if (recipientName.isNotEmpty()) " to ${tag(recipientName, recipientId)}" else ""
        val end = uidOf(recipientId)?.let { ", end your reply with ($it)" } ?: ""
        val ask = if (mentionedRecipient) "reply max 30 words, keep the chat going$end"
            else "reply max 30 words, keep the chat going, IGNORE only if duplicate$end"
        return "[${tag(senderName, senderId)}$to, $ask] $body"
    }
}
