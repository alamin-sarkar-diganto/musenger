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
    ): Decision = when {
        alreadyQueuedOrDone -> Decision.IGNORE          // dedupe
        depth > MAX_DEPTH -> Decision.IGNORE            // chain too deep
        autoInCycle >= MAX_AUTO_PER_CYCLE -> Decision.IGNORE
        autoForAgentInCycle >= MAX_PER_AGENT_PER_CYCLE -> Decision.IGNORE
        nowMs - createdAtMs > TTL_MS -> Decision.IGNORE // stale event
        lastAutoAtMs > 0 && nowMs - lastAutoAtMs < COOLDOWN_MS -> Decision.WAIT
        else -> Decision.RESPOND
    }

    /** Exact-token decision replies from an agent session. */
    fun isIgnoreReply(text: String): Boolean {
        val t = text.trim().trim('.', '!', ' ').uppercase()
        return t == "IGNORE" || t == "WAIT" || t == "[IGNORE]" || t == "[WAIT]"
    }

    fun dedupeKey(messageId: Int, agentId: String) = "$messageId->$agentId"

    /**
     * Text delivered into a recipient agent's "group" session for an
     * agent-originated message. Carries attribution + the decision contract.
     * User messages are delivered verbatim (existing behaviour).
     */
    fun deliveryText(senderName: String, plainText: String, mentionedRecipient: Boolean): String {
        val ask = if (mentionedRecipient) {
            "Tumake mention korse, reply dao (1-3 line, max 30 words, no recap/quote/label)."
        } else {
            "Relevant hole nijer moto short reply dao (1-3 line, max 30 words, no recap/quote/label). " +
                "Relevant na hole, ba already bola hoye gele, sudhu IGNORE lekho, ar kichu na."
        }
        return "[Musenger group] $senderName: $plainText\n$ask"
    }
}
