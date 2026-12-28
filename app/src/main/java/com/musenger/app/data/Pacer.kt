package com.musenger.app.data

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.mutableStateListOf
import com.musenger.app.model.Message

/**
 * Releases agent replies to the screen one at a time. Messages are already saved
 * and routed before they get here, so this never slows the pipeline; if the
 * process dies, everything held is simply visible on next launch.
 */
object Pacer {
    private const val LEAD_MS = 450L
    private const val GAP_MS = 1_100L

    val held = mutableStateListOf<Message>()
    private val main = Handler(Looper.getMainLooper())
    private var scheduled = false
    private var releasedAt = 0L

    fun hold(m: Message) {
        held.add(m)
        schedule()
    }

    fun drop(conversationId: String) { held.removeAll { it.conversationId == conversationId } }

    fun clear() { held.clear() }

    private fun schedule() {
        if (scheduled || held.isEmpty()) return
        scheduled = true
        val wait = maxOf(LEAD_MS, releasedAt + GAP_MS - SystemClock.elapsedRealtime())
        main.postDelayed({ release() }, wait)
    }

    private fun release() {
        scheduled = false
        val m = held.removeFirstOrNull() ?: return
        releasedAt = SystemClock.elapsedRealtime()
        Store.reveal(m.id)
        schedule()
    }
}
