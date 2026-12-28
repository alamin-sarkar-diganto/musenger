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

    // Loop prevention / resource control (hard caps, never unlimited).
    const val MAX_DEPTH = 6               // agent->agent chain length per cycle
    const val MAX_AUTO_PER_CYCLE = 12     // automatic deliveries per user cycle
    const val MAX_PER_AGENT_PER_CYCLE = 4 // automatic deliveries to one agent
    const val COOLDOWN_MS = 4_000L        // min gap between auto deliveries to one agent
    const val TTL_MS = 10 * 60_000L       // stale auto events are dropped

    // Continue mode (v0.3.8): user says "cholo" -> agent chat keeps going with
    // a much higher safety cap; "off" halts forwarding. Cap hit is resumable:
    // saying "cholo" again restarts the cycle from the last agent message.
    const val MAX_DEPTH_CONTINUE = 200
    const val MAX_AUTO_PER_CYCLE_CONTINUE = 600
    const val MAX_PER_AGENT_PER_CYCLE_CONTINUE = 200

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
     * The final RESPOND/IGNORE choice is the agent's own, made in its session;
     * this gate only enforces loop/resource limits.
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
    ): Decision = when {
        alreadyQueuedOrDone -> Decision.IGNORE          // dedupe
        depth > (if (continueMode) MAX_DEPTH_CONTINUE else MAX_DEPTH) -> Decision.IGNORE
        autoInCycle >= (if (continueMode) MAX_AUTO_PER_CYCLE_CONTINUE else MAX_AUTO_PER_CYCLE) -> Decision.IGNORE
        autoForAgentInCycle >= (if (continueMode) MAX_PER_AGENT_PER_CYCLE_CONTINUE else MAX_PER_AGENT_PER_CYCLE) -> Decision.IGNORE
        nowMs - createdAtMs > TTL_MS -> Decision.IGNORE // stale event
        lastAutoAtMs > 0 && nowMs - lastAutoAtMs < COOLDOWN_MS -> Decision.WAIT
        else -> Decision.RESPOND
    }

    /** IGNORE alone, any case, with any punctuation, symbols or emoji around it. */
    private val ignoreOnly = Regex("""^[\s\p{P}\p{S}\p{M}\p{Cf}]*ignore[\s\p{P}\p{S}\p{M}\p{Cf}]*$""", RegexOption.IGNORE_CASE)
    private val waitTokens = setOf("WAIT", "[WAIT]")

    /** A reply that must never be published or forwarded, whoever triggered it. */
    fun isIgnoreReply(text: String): Boolean = ignoreOnly.matches(text)

    /** WAIT stays a silent answer only to agent messages: to the user it can be a real reply. */
    fun isWaitReply(text: String): Boolean = text.trim().trimEnd('.', '!').uppercase() in waitTokens

    // Text only the app writes. The legacy lines cover chats that still hold the v0.3.6 prompt.
    private val roleLabel = Regex("""^\s*(?:(?:assistant|user) message|(?:you|assistant|muse)\s*:)\s*""", RegexOption.IGNORE_CASE)
    private val legacyPrompt = Regex(
        """\[Musenger group][\s\S]*?(?:sudhu\s+IGNORE\s+lekho,\s*ar\s+kichu\s+na\.|no\s+recap/quote/label\)\.(?!\s*Relevant\s+na))""",
        RegexOption.IGNORE_CASE,
    )
    private val shortPrompt = Regex("""\[[^\]\n]{1,40}][^\n]*?\(reply max 30 words(?:, or IGNORE)?\)""", RegexOption.IGNORE_CASE)
    private val strayInstruction = Regex("""\(reply max 30 words(?:, or IGNORE)?\)""", RegexOption.IGNORE_CASE)

    /** True for text that carries any part of a forwarded prompt. */
    fun hasPromptText(text: String): Boolean =
        text.contains("[Musenger group]", true) || strayInstruction.containsMatchIn(text) ||
            text.contains("sudhu IGNORE lekho", true)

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
        // A cut-off echo (still rendering, or truncated) is not a reply.
        if (hasPromptText(t)) return ""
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
    fun deliveryText(senderName: String, plainText: String, mentionedRecipient: Boolean): String {
        val ask = if (mentionedRecipient) "(reply max 30 words)" else "(reply max 30 words, or IGNORE)"
        return "[$senderName] ${plainText.trim().replace(Regex("\\s*\\n\\s*"), " ")} $ask"
    }
}
