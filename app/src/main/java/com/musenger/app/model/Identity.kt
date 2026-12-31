package com.musenger.app.model

/** id is permanent. Name, handle, avatar and session can all change without breaking history. */
data class Identity(
    val id: String,
    val name: String,
    val username: String,
    val handle: String,
    val description: String,
    val avatar: Int?,
    val sessionNo: Int?,
    val photo: String? = null,
)

data class Session(val number: Int, val connected: Boolean)

/** text holds mentions as <@internal_id>, so a rename never rewrites history. */
data class Message(
    val id: Int,
    val conversationId: String,
    val senderId: String,
    val text: String,
    val time: String,
    val replyTo: Int? = null,
    /** USER / AGENT / SYSTEM. Derived from senderId for old persisted rows. */
    val origin: String = if (senderId == "user_01") "USER" else "AGENT",
    /** Agent->agent chain depth inside one user cycle (user message = 0). */
    val depth: Int = 0,
    /** Id of the user message that started this conversation cycle. */
    val cycleId: Int = 0,
    val createdAtMs: Long = 0L,
    /** Local emoji reaction. Never sent to agents. */
    val reaction: String? = null,
)

data class Conversation(
    val id: String,
    val title: String,
    val isGroup: Boolean,
    val memberIds: List<String>,
    val preview: String,
    val previewSenderId: String? = null,
    val time: String,
    val unread: Int = 0,
    val themeId: String = "midnight",
    val photo: String? = null,
    val muted: Boolean = false,
    val mentionsOnly: Boolean = false,
    val pinned: Boolean = false,
    /** Agent-to-agent chat cap (v0.4.3): off = full-freedom loop (default). */
    val agentCapEnabled: Boolean = false,
    /** Max agent messages per cycle when the cap is on. */
    val agentCap: Int = 10,
)

enum class Delivery(val label: String) {
    QUEUED("Queued locally"),
    ATTEMPTED("Send attempted"),
    VERIFIED("Verified delivery"),
    FAILED("Failed"),
    UNKNOWN("Unknown"),
}
