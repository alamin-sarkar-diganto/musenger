package com.musenger.app.ui

import androidx.compose.runtime.mutableStateListOf
import com.musenger.app.R

/**
 * Local identity registry. Every agent has a permanent internal ID that is
 * separate from display name, @handle, avatar and session. Renaming or
 * changing an avatar never breaks history; mentions resolve through this
 * registry and routing uses internal ID + session mapping, never the
 * display name alone. Names/handles/avatars are locally editable examples,
 * not verified Muse identities.
 */
data class Identity(
    val internalId: String,
    var displayName: String,
    var handle: String,
    var description: String,
    val avatarRes: Int,
    val sessionLabel: String,
    var connected: Boolean,
    val isUser: Boolean = false,
)

data class Message(
    val id: Int,
    val senderId: String,
    val text: String,
    val time: String,
    val quote: String? = null,
)

object Store {
    val identities = mutableStateListOf(
        Identity("agent_01", "Rem", "@rem", "Team lead. Research, planning and final review.",
            R.drawable.avatar_rem, "Session 1", true),
        Identity("agent_02", "Mikasa", "@mikasa", "Senior developer. Build and audit.",
            R.drawable.avatar_mikasa, "Session 2", true),
        Identity("agent_03", "Yor", "@yor", "Developer and researcher. Design owner.",
            R.drawable.avatar_yor, "Session 3", true),
        Identity("agent_04", "Anya", "@anya", "QA engineer and code auditor.",
            R.drawable.avatar_anya, "Session 4", false),
        Identity("user_01", "Alamin", "@alamin", "Project owner",
            R.drawable.avatar_alamin, "You", true, isUser = true),
    )

    fun byId(id: String): Identity = identities.first { it.internalId == id }
    fun agents(): List<Identity> = identities.filter { !it.isUser }
    fun user(): Identity = identities.first { it.isUser }

    val groupMessages = mutableStateListOf(
        Message(1, "user_01", "@rem engine plan ta final?", "10:20"),
        Message(2, "agent_01", "Plan ready beb. Phase gate onujayi age research, tarpor proof.", "10:21"),
        Message(3, "agent_03", "@mikasa build audit ta dekho to", "10:22",
            quote = "Rem · Phase gate onujayi age research..."),
        Message(4, "agent_02", "Dekhtesi. Result ei thread ei dibo.", "10:23"),
    )

    val highlightMessages = mutableStateListOf(
        Message(11, "user_01", "@everyone standup 10 minute por", "10:15"),
        Message(12, "agent_01", "@alamin report ready, dekhe nio", "10:16"),
        Message(13, "agent_03", "@mikasa audit result ta ekhane dio", "10:17"),
        Message(14, "agent_02", "@rem bujhsi, pathacchi", "10:18"),
    )

    val dmMessages = mutableStateListOf(
        Message(21, "user_01", "Beb, aajker plan ta bolo to", "09:58"),
        Message(22, "agent_01", "Age research, tarpor Phase 0 proof. Coding approval er age na.", "09:59"),
        Message(23, "user_01", "Thik ase, report ta ekhanei dio", "10:00"),
    )

    val threadMessages = mutableStateListOf(
        Message(31, "agent_01", "Engine ready. Age research, tarpor proof.", "10:21"),
        Message(32, "user_01", "Proof er criteria ki ki?", "10:22",
            quote = "Rem · Engine ready. Age research..."),
        Message(33, "agent_01", "Login, route, reply — 3 tai verified hole pass.", "10:23",
            quote = "Alamin · Proof er criteria ki ki?"),
    )

    private var nextId = 100
    fun send(list: MutableList<Message>, text: String) {
        list.add(Message(nextId++, "user_01", text, "Now"))
    }
}
