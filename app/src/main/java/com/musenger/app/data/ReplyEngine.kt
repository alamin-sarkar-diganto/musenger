package com.musenger.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Sends a routed message through the agent's logged-in muse.ai web session and
 * reads the reply back from the page. This is DOM automation: a page change or a
 * bot check can break it, and failures are reported as FAILED / UNKNOWN.
 *
 * The session WebViews are attached underneath the app UI. A detached WebView is
 * treated as invisible by the page, which can stall rendering.
 *
 * Group formation: every account gets its own side chat named exactly "group".
 * Musenger messages are routed only into that chat, never the account's main
 * chat. If the group chat cannot be found/created, the job fails honestly
 * instead of falling back to the main chat.
 */
object ReplyEngine {
    private const val TAG = "MusengerPipe"
    private const val REPLY_TIMEOUT_MS = 180_000L
    private const val POLL_MS = 500L

    private class Job(
        val execId: Int, val agentId: String, val conversationId: String,
        val messageId: Int, val text: String, val web: WebView,
    ) {
        val startedAt = SystemClock.elapsedRealtime()
        var reloaded = false
        var submitted = false
        var groupTries = 0
        var renameTries = 0
        var groupReady = false
        var verifiedGroup = false
        var sidebarTries = 0
        var createTries = 0
        var beforeUrl = ""
        var beforeTitle = ""
        var beforeChars = 0
        var listScrollTries = 0
        var candidateIdx = 0
        var candidateUrl = ""
    }

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var host: ViewGroup? = null
    private var started = false
    private val webViews = mutableMapOf<String, WebView>()
    private val jobs = mutableMapOf<String, Job>()
    private val ensuringGroup = mutableSetOf<String>()

    fun init(context: Context) {
        appContext = context.applicationContext
        if (started) return
        started = true
        recoverInterrupted()
        main.postDelayed({ keepAlive() }, 300_000)
    }

    // ---- "group" side chat per account ----
    private fun groupPrefs() = appContext?.getSharedPreferences("musenger_group_chat", Context.MODE_PRIVATE)
    private fun groupKey(agentId: String) = "group_${agentId}_${Store.identity(agentId).sessionNo ?: 0}"
    private fun savedGroupUrl(agentId: String): String? = groupPrefs()?.getString(groupKey(agentId), null)
    private fun groupRenamed(agentId: String): Boolean = groupPrefs()?.getBoolean(groupKey(agentId) + "_named", false) ?: false
    fun manualGroupUrl(agentId: String): String? =
        groupPrefs()?.getString(groupKey(agentId) + "_manual", null)
    /**
     * User-pasted URL of this account's existing "group" side chat (Agents >
     * profile > Group chat URL). The reliable path when DOM new-chat creation
     * fails: user opens/creates the "group" chat in muse.ai once, copies its
     * URL, pastes here. Validated muse.ai concrete chat, never the known main.
     * Returns a user-facing result message.
     */
    fun setManualGroupUrl(agentId: String, raw: String): String {
        val text = raw.trim()
        val match = Regex("https?://muse\\.ai/[^\\s\"']+").find(text)?.value
            ?: return "URL thik nai: muse.ai chat er full URL paste koro"
        val url = cleanUrl(match)
        if (!isConcreteChat(url)) return "URL thik nai: eta ekta chat er URL na (home/new page)"
        if (sameUrl(url, knownMainUrl(agentId))) return "Eta main chat er URL, group chat er URL dao"
        groupPrefs()?.edit()?.putString(groupKey(agentId) + "_manual", url)?.apply()
        saveGroupUrl(agentId, url); markGroupNamed(agentId)
        setGroupStatus(agentId, "group connected: manual URL save hoise")
        webViews[agentId]?.let { wv -> wv.onResume(); wv.loadUrl(url) }
        return "Group chat URL save hoise"
    }
    fun hasGroupUrl(agentId: String): Boolean = manualGroupUrl(agentId) != null || savedGroupUrl(agentId) != null
    /**
     * Visible picker capture (v0.2.14): user opens this account's existing
     * "group" chat in a full-size visible WebView and taps save once. The
     * hidden 840px session often never renders the sidebar/chat list, so DOM
     * search fails there; a visible tap is the reliable one-time formation.
     * Stored like a manual URL: priority path, never auto-forgotten.
     */
    sealed class Capture {
        data class Saved(val message: String) : Capture()
        data class Rejected(val message: String) : Capture()
        /** Right kind of URL, but the page title is not "group": the user must confirm. */
        data class NeedsConfirm(val title: String) : Capture()
    }
    fun captureGroupUrl(agentId: String, raw: String?, title: String, confirmed: Boolean = false): Capture {
        val url = cleanUrl(raw.orEmpty())
        if (!isConcreteChat(url)) return Capture.Rejected("Eta side chat na. 'group' chat khulo (URL e /thread/ thakbe)")
        val named = title.trim().equals("group", true)
        if (!named) {
            if (sameUrl(url, knownMainUrl(agentId))) return Capture.Rejected("Eta main chat. 'group' side chat kholo")
            if (!confirmed) return Capture.NeedsConfirm(title)
        } else if (sameUrl(url, knownMainUrl(agentId))) {
            groupPrefs()?.edit()?.remove(groupKey(agentId) + "_main")?.apply()
        }
        groupPrefs()?.edit()?.putString(groupKey(agentId) + "_manual", url)?.apply()
        saveGroupUrl(agentId, url); markGroupNamed(agentId)
        setGroupStatus(agentId, if (named) "group connected: title verified" else "group connected: user confirm korse")
        return Capture.Saved("Group chat connect hoise")
    }
    fun pageTitle(wv: WebView, cb: (String) -> Unit) = eval(wv, titleJs, cb)
    fun diagnostics(wv: WebView, cb: (String) -> Unit) = eval(wv, diagJs, cb)
    /** Full reset of this account's chat selection, including a wrongly recorded main URL. */
    fun clearManualGroupUrl(agentId: String) {
        val key = groupKey(agentId)
        groupPrefs()?.edit()?.remove(key + "_manual")?.remove(key)?.remove(key + "_named")?.remove(key + "_main")?.apply()
        webViews[agentId]?.loadUrl(SessionProfile.HOME)
        setGroupStatus(agentId, "group: selection clear, abar select koro")
    }
    private fun saveGroupUrl(agentId: String, url: String?) {
        if (url.isNullOrBlank() || !isConcreteChat(url)) return
        if (sameUrl(url, knownMainUrl(agentId))) {
            setGroupStatus(agentId, "group: main chat URL save block kora hoise")
            return
        }
        groupPrefs()?.edit()?.putString(groupKey(agentId), cleanUrl(url))?.apply()
        Log.d(TAG, "$agentId group chat saved")
    }
    private fun markGroupNamed(agentId: String) {
        groupPrefs()?.edit()?.putBoolean(groupKey(agentId) + "_named", true)?.apply()
    }
    /** Last group-formation result, shown in Agents and logged as stage reason. */
    fun groupStatus(agentId: String): String =
        groupPrefs()?.getString(groupKey(agentId) + "_status", null) ?: "group chat: ekhono check hoy nai"
    private fun setGroupStatus(agentId: String, status: String) {
        groupPrefs()?.edit()?.putString(groupKey(agentId) + "_status", status)?.apply()
        Log.d(TAG, "$agentId group-status: $status")
    }
    private fun knownMainUrl(agentId: String): String? =
        groupPrefs()?.getString(groupKey(agentId) + "_main", null)
    private fun recordMainUrl(agentId: String, url: String) {
        if (!isConcreteChat(url)) return
        groupPrefs()?.edit()?.putString(groupKey(agentId) + "_main", cleanUrl(url))?.apply()
        // A saved "group" URL that is actually the main chat is poisoned: drop it.
        if (sameUrl(savedGroupUrl(agentId), url)) {
            groupPrefs()?.edit()?.remove(groupKey(agentId))?.remove(groupKey(agentId) + "_named")?.apply()
            setGroupStatus(agentId, "group: purano saved URL main chat chilo, clear kora hoise")
        }
    }
    /**
     * v0.2.8 could save the MAIN chat URL as the group URL (rename-fail path
     * saved whatever page was open). An unnamed saved URL from before v0.2.9 is
     * therefore untrusted: clear it once and re-form the group chat.
     */
    private fun migratePoisonedGroup(agentId: String) {
        val prefs = groupPrefs() ?: return
        val key = groupKey(agentId)
        if (prefs.getBoolean(key + "_v29", false)) return
        val e = prefs.edit().putBoolean(key + "_v29", true)
        if (savedGroupUrl(agentId) != null && !groupRenamed(agentId)) {
            e.remove(key)
            setGroupStatus(agentId, "group: v0.2.8 er unnamed saved URL clear (main chat hote pare)")
        }
        e.apply()
    }
    private fun forgetGroup(agentId: String) {
        val prefs = groupPrefs() ?: return
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("group_${agentId}_") && !it.endsWith("_manual") }
            .forEach { e.remove(it) }
        e.apply()
    }
    /**
     * URL pattern learned from a WORKING group chat (e.g. Mikasa's saved URL):
     * its path prefix tells us where side chats live on muse.ai, so other
     * accounts can try direct new-chat URLs instead of relying on a DOM click
     * that SPA pages often swallow (new-chat-no-change).
     */
    private fun learnedChatPrefixes(): List<String> {
        val prefs = groupPrefs() ?: return emptyList()
        val prefixes = linkedSetOf<String>()
        prefs.all.entries.forEach { (k, v) ->
            val url = v as? String ?: return@forEach
            if (!k.startsWith("group_") || k.endsWith("_status")) return@forEach
            if (!isConcreteChat(url)) return@forEach
            val path = cleanUrl(url).removePrefix("https://muse.ai").removePrefix("http://muse.ai")
            val prefix = path.substringBeforeLast('/', "")
            if (prefix.isNotEmpty()) prefixes.add(prefix)
        }
        return prefixes.toList()
    }
    private fun newChatCandidates(agentId: String): List<String> {
        val out = linkedSetOf<String>()
        learnedChatPrefixes().forEach { out.add("https://muse.ai$it/new") }
        listOf("/thread/new", "/chat/new", "/chats/new", "/side-chat/new", "/side-chats/new", "/new")
            .forEach { out.add("https://muse.ai$it") }
        return out.filter { !sameUrl(it, knownMainUrl(agentId)) && !sameUrl(it, savedGroupUrl(agentId)) }
    }
    private fun cleanUrl(url: String) = url.substringBefore('#').substringBefore('?').trimEnd('/')
    /** Side chats live at /thread/<id>. Home, main, settings and /thread/new are never accepted. */
    private val threadUrl = Regex("""^https://muse\.ai/thread/(?!new$)[A-Za-z0-9_-]+$""")
    private fun isConcreteChat(url: String): Boolean = threadUrl.matches(cleanUrl(url))
    private fun sameUrl(a: String?, b: String?) =
        a != null && b != null && cleanUrl(a) == cleanUrl(b)

    fun attach(container: ViewGroup) {
        host = container
        webViews.values.forEach { addToHost(it) }
        // Stagger session loads: four muse.ai pages booting at once froze the UI.
        Store.agents.filter { Store.connected(it.id) }.forEachIndexed { i, a ->
            main.postDelayed({ prewarm(a.id) }, 2_000L + i * 4_000L)
        }
        processAll()
    }

    fun detach(container: ViewGroup) {
        if (host !== container) return
        webViews.values.forEach { container.removeView(it) }
        host = null
    }

    /** Work that was in flight when the process died can never complete. */
    private fun recoverInterrupted() {
        Store.executions.indices.forEach { i ->
            val e = Store.executions[i]
            if (e.state.startsWith("SENDING")) {
                Store.executions[i] = e.copy(state = "UNKNOWN:app bondho hoyechilo, muse.ai te check koro")
            } else if (e.state == "SENT_WAITING_REPLY") {
                Store.executions[i] = e.copy(state = "UNKNOWN:pathano hoyeche, reply pora hoy nai")
            }
        }
        Persistence.save()
    }

    private fun addToHost(wv: WebView) {
        val h = host ?: return
        if (wv.parent === h) return
        (wv.parent as? ViewGroup)?.removeView(wv)
        // Small render surface: full-screen hidden pages were the biggest GPU/CPU cost.
        // 1080px wide = a normal phone CSS width; 540px collapsed the page so
        // the sidebar / new-chat controls never rendered for group formation.
        h.addView(wv, 0, ViewGroup.LayoutParams(840, 1050))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun webViewFor(agentId: String): WebView? {
        webViews[agentId]?.let { return it }
        val ctx = appContext ?: return null
        if (host == null) return null
        return runCatching {
            val wv = WebView(ctx)
            SessionProfile.apply(wv, agentId, ctx)
            // Hidden behind the app: it must never take touches, focus or screen reader attention.
            wv.setOnTouchListener { _, _ -> true }
            wv.isFocusable = false
            wv.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            wv.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    SessionProfile.flush(view)
                    // Idle sessions pause their JS timers instead of competing with the UI.
                    main.postDelayed({ if (agentId !in jobs) view.onPause() }, 4_000)
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val scheme = request.url.scheme?.lowercase()
                    return scheme != "https" && scheme != "http"
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    release(agentId)
                    return true // otherwise Android kills the whole app
                }
            }
            webViews[agentId] = wv
            addToHost(wv)
            wv
        }.onFailure { Log.e(TAG, "WebView create failed", it) }.getOrNull()
    }

    /** Stops any work and destroys the agent's hidden WebView. */
    fun release(agentId: String) {
        jobs.remove(agentId)?.let { job ->
            setState(job.execId, if (job.submitted) "UNKNOWN:session bondho holo, muse.ai te check koro" else "FAILED:session bondho holo")
        }
        webViews.remove(agentId)?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
    }

    fun clearSession(agentId: String) {
        release(agentId)
        forgetGroup(agentId)
        SessionProfile.wipe(agentId)
    }

    /** Drops jobs whose messages were removed (for example after leaving a group). */
    fun cancelConversation(conversationId: String) {
        jobs.values.filter { it.conversationId == conversationId }.map { it.agentId }.forEach {
            jobs.remove(it)
            process(it)
        }
    }

    fun prewarm(agentId: String) {
        if (!Store.connected(agentId) || agentId in jobs) return
        migratePoisonedGroup(agentId)
        val wv = webViewFor(agentId) ?: return
        wv.onResume()
        val saved = manualGroupUrl(agentId) ?: savedGroupUrl(agentId)
        when {
            saved != null -> {
                if (!sameUrl(wv.url, saved)) wv.loadUrl(saved) // verified again before any send
            }
            wv.url == null -> {
                wv.loadUrl(SessionProfile.HOME)
                main.postDelayed({ ensureGroupIdle(agentId, 0) }, 2_500)
            }
            else -> main.postDelayed({ ensureGroupIdle(agentId, 0) }, 600)
        }
    }
    /**
     * On login/session: find or create the "group" side chat, then pause idle.
     * Strict: a chat only counts as group when its title is "group", it is the
     * saved verified URL, or a new-chat click provably navigated away from the
     * page that was open before the click. Anything else is recorded as the
     * main chat and never used.
     */
    private fun ensureGroupIdle(agentId: String, tries: Int, beforeUrl: String = "", beforeTitle: String = "", beforeChars: Int = 0, viaGroupLink: Boolean = false) {
        if (agentId in jobs || !Store.connected(agentId)) return
        if (tries == 0 && beforeUrl.isEmpty() && !ensuringGroup.add(agentId)) return
        val wv = webViews[agentId] ?: run { ensuringGroup.remove(agentId); return }
        fun done(status: String) {
            setGroupStatus(agentId, status)
            ensuringGroup.remove(agentId)
            if (agentId !in jobs) wv.onPause()
        }
        eval(wv, probeJs) { res ->
            if (agentId in jobs) { ensuringGroup.remove(agentId); return@eval }
            val o = runCatching { JSONObject(res) }.getOrNull()
            val url = o?.optString("url").orEmpty()
            val title = o?.optString("title").orEmpty()
            val chars = o?.optInt("chars") ?: 0
            val saved = manualGroupUrl(agentId) ?: savedGroupUrl(agentId)
            val manual = manualGroupUrl(agentId)
            val freshNav = beforeUrl.isNotEmpty() && !sameUrl(url, beforeUrl)
            when {
                o == null -> done("group fail: page probe pai nai")
                o.optBoolean("login") -> done("group fail: login page, session nai")
                title.equals("group", true) && isConcreteChat(url) -> {
                    saveGroupUrl(agentId, url); markGroupNamed(agentId)
                    done("group connected: 'group' chat khula ache")
                }
                saved != null && sameUrl(url, saved) && !sameUrl(url, knownMainUrl(agentId)) ->
                    done(if (manual != null) "group connected: manual group chat khula ache" else "group connected: saved group chat khula ache")
                manual != null && tries < 6 -> {
                    if (!sameUrl(wv.url, manual)) wv.loadUrl(manual)
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1) }, 900)
                }
                manual != null ->
                    done("group fail: manual group URL khule nai, Agents theke URL check koro")
                freshNav && isConcreteChat(url) && !viaGroupLink -> {
                    // New-chat click provably left the old page: dedicated chat.
                    saveGroupUrl(agentId, url)
                    renameGroupIdle(agentId, 0)
                }
                freshNav && !viaGroupLink && o.optBoolean("composer") && chars < beforeChars / 2 + 400 -> {
                    renameGroupIdle(agentId, 0)
                }
                beforeUrl.isNotEmpty() && tries >= 3 -> {
                    if (isConcreteChat(url) && !title.equals("group", true)) recordMainUrl(agentId, url)
                    done(
                        if (viaGroupLink) "group fail: group link click e 'group' chat khule nai, pathano hoy nai"
                        else "group fail: new chat click e page bodlay nai (main chat ei chilo), pathano hoy nai"
                    )
                }
                beforeUrl.isNotEmpty() ->
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1, beforeUrl, beforeTitle, beforeChars, viaGroupLink) }, 800)
                o.optString("groupHref").isNotEmpty() -> {
                    wv.loadUrl(o.optString("groupHref"))
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1, url, title, chars, viaGroupLink = true) }, 1100)
                }
                o.optBoolean("groupLink") -> eval(wv, clickGroupJs) {
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1, url, title, chars, viaGroupLink = true) }, 900)
                }
                tries >= 12 -> {
                    if (isConcreteChat(url) && !title.equals("group", true)) recordMainUrl(agentId, url)
                    done("group fail: chat list e 'group' pai nai — Agents > profile > Group chat select koro")
                }
                tries < 2 -> eval(wv, openSidebarJs) { r ->
                    setGroupStatus(agentId, "group: chat list khultese ($r)")
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1) }, 900)
                }
                else -> eval(wv, scrollChatListJs) {
                    setGroupStatus(agentId, "group: chat list e 'group' khujtese")
                    main.postDelayed({ ensureGroupIdle(agentId, tries + 1) }, 700)
                }
            }
        }
    }

    private fun renameGroupIdle(agentId: String, tries: Int) {
        if (agentId in jobs) { ensuringGroup.remove(agentId); return }
        val wv = webViews[agentId] ?: run { ensuringGroup.remove(agentId); return }
        eval(wv, renameJs) { res ->
            if (res == "done") {
                // Verify the rename actually landed before claiming "group".
                main.postDelayed({
                    eval(wv, probeJs) { probe ->
                        val o = runCatching { JSONObject(probe) }.getOrNull()
                        val url = o?.optString("url").orEmpty()
                        if (o?.optString("title").equals("group", true)) {
                            saveGroupUrl(agentId, url); markGroupNamed(agentId)
                            setGroupStatus(agentId, "group connected: notun chat rename hoye 'group'")
                        } else {
                            saveGroupUrl(agentId, url)
                            setGroupStatus(agentId, "group: dedicated chat ready, rename verify hoy nai")
                        }
                        ensuringGroup.remove(agentId)
                        if (agentId !in jobs) wv.onPause()
                    }
                }, 700)
            } else if (tries < 4) {
                main.postDelayed({ renameGroupIdle(agentId, tries + 1) }, 550)
            } else {
                saveGroupUrl(agentId, wv.url)
                setGroupStatus(agentId, "group: dedicated chat ready, rename UI pai nai")
                ensuringGroup.remove(agentId)
                if (agentId !in jobs) wv.onPause()
            }
        }
    }

    private fun keepAlive() {
        if (host != null) {
            // No periodic page scans: only revive a missing session, then drain queues.
            Store.agents.filter { Store.connected(it.id) && it.id !in jobs && webViews[it.id] == null }
                .forEachIndexed { i, a -> main.postDelayed({ prewarm(a.id) }, i * 900L) }
            processAll()
        }
        main.postDelayed({ keepAlive() }, 300_000)
    }

    fun retry(messageId: Int) {
        var any = false
        Store.executions.indices.forEach { i ->
            val e = Store.executions[i]
            if (e.messageId == messageId && e.state.startsWith("FAILED")) {
                Store.executions[i] = e.copy(state = "QUEUED")
                any = true
            }
        }
        if (any) { Persistence.save(); processAll() }
    }

    fun processAll() {
        Store.agents.filter { Store.connected(it.id) }.forEach { process(it.id) }
    }

    fun process(agentId: String) {
        if (agentId in jobs || !Store.connected(agentId)) return
        val exec = Store.executions.firstOrNull { it.agentId == agentId && it.state == "QUEUED" } ?: return
        val msg = Store.message(exec.messageId) ?: run {
            setState(exec.id, "FAILED:message nai")
            main.post { process(agentId) }
            return
        }
        val wv = webViewFor(agentId) ?: return // stays queued until the UI is attached
        val job = Job(exec.id, agentId, msg.conversationId, msg.id, Store.deliveryText(msg, agentId), wv)
        jobs[agentId] = job
        wv.onResume()
        stage(job, "group chat")
        ensureGroup(job)
    }

    private fun alive(job: Job) = jobs[job.agentId] === job

    private fun later(job: Job, delay: Long, block: () -> Unit) {
        main.postDelayed({ if (alive(job)) block() }, delay)
    }

    private fun finish(job: Job, state: String) {
        if (!alive(job)) return
        setState(job.execId, state)
        jobs.remove(job.agentId)
        val queued = Store.executions.any { it.agentId == job.agentId && it.state == "QUEUED" }
        if (!queued) job.web.onPause()
        main.post { process(job.agentId) }
    }

    /** Only for failures before anything was submitted, so a retry cannot send twice. */
    private fun failOrReload(job: Job, reason: String) {
        if (!job.reloaded) {
            job.reloaded = true
            stage(job, "retrying")
            job.groupReady = false
            job.verifiedGroup = false
            job.groupTries = 0
            job.createTries = 0
            job.beforeUrl = ""

            job.web.loadUrl(manualGroupUrl(job.agentId) ?: savedGroupUrl(job.agentId) ?: SessionProfile.HOME)
            later(job, 600) { ensureGroup(job) }
        } else finish(job, "FAILED:$reason (tap kore retry)")
    }

    private fun stage(job: Job, name: String) {
        val ms = SystemClock.elapsedRealtime() - job.startedAt
        Log.d(TAG, "${job.agentId} exec${job.execId} $name ${ms}ms")
        val label = if (ms < 1000) "${ms}ms" else "${ms / 1000}s"
        setState(job.execId, "SENDING:$name $label", persist = false)
    }

    private fun setState(execId: Int, state: String, persist: Boolean = true) {
        val i = Store.executions.indexOfFirst { it.id == execId }
        if (i >= 0) {
            Store.executions[i] = Store.executions[i].copy(state = state)
            if (persist) Persistence.save()
        }
    }

    private fun eval(wv: WebView, js: String, cb: (String) -> Unit) {
        wv.evaluateJavascript(js) { raw ->
            cb(runCatching {
                if (raw == null || raw == "null") "" else JSONObject("{\"v\":$raw}").optString("v")
            }.getOrDefault(""))
        }
    }

    /**
     * Gate before any inject: the session must provably be in this account's
     * "group" side chat. Proof is one of: title == "group" on a concrete chat,
     * the saved verified group URL, or a new-chat click that navigated away
     * from the page open before the click. No proof = honest failure with the
     * reason in the bubble stage, never a main-chat send. (v0.2.8 bug: a
     * rename-fail path marked the agent ready on whatever page was open, so
     * messages went to main chat and its URL got saved as the group URL.)
     */
    private fun ensureGroup(job: Job) {
        if (!alive(job)) return
        migratePoisonedGroup(job.agentId)
        eval(job.web, probeJs) { res ->
            if (!alive(job)) return@eval
            val o = runCatching { JSONObject(res) }.getOrNull()
            val url = o?.optString("url").orEmpty().ifEmpty { job.web.url.orEmpty() }
            val title = o?.optString("title").orEmpty()
            val chars = o?.optInt("chars") ?: 0
            val manual = manualGroupUrl(job.agentId)
            val saved = manual ?: savedGroupUrl(job.agentId)
            val composer = o?.optBoolean("composer") ?: false
            fun ready(reason: String) {
                job.groupReady = true
                job.verifiedGroup = true
                setGroupStatus(job.agentId, "group connected: $reason")
                stage(job, "group ready")
                if (composer) inject(job) else waitForComposer(job, 0)
            }
            when {
                o == null -> failOrReload(job, "group fail: page probe pai nai")
                o.optBoolean("login") && job.groupTries >= 8 ->
                    finish(job, "FAILED:login expired, abar login koro")
                title.equals("group", true) && isConcreteChat(url) -> {
                    saveGroupUrl(job.agentId, url); markGroupNamed(job.agentId)
                    ready("'group' chat e ache")
                }
                saved != null && sameUrl(url, saved) && !sameUrl(url, knownMainUrl(job.agentId)) ->
                    ready(if (manual != null) "manual group chat e ache" else "saved group chat e ache")
                saved != null && sameUrl(url, knownMainUrl(job.agentId)) -> {
                    recordMainUrl(job.agentId, url)
                    stage(job, "group: saved URL main chilo, clear")
                    ensureGroup(job)
                }
                job.beforeUrl.isNotEmpty() && !sameUrl(url, job.beforeUrl) &&
                    isConcreteChat(url) && job.createTries > 0 -> {
                    // New-chat click provably left the old (main) page.
                    saveGroupUrl(job.agentId, url)
                    job.verifiedGroup = true
                    renameGroup(job)
                }
                job.beforeUrl.isNotEmpty() && !sameUrl(url, job.beforeUrl) &&
                    composer && chars < job.beforeChars / 2 + 400 && job.createTries > 0 -> {
                    job.verifiedGroup = true
                    renameGroup(job)
                }
                job.beforeUrl.isNotEmpty() && job.createTries > 0 && composer &&
                    o.optBoolean("composerEmpty") &&
                    (title.matches(Regex("(?i)new chat|untitled.*|group")) ||
                        (job.beforeChars > 1500 && chars < job.beforeChars / 3)) -> {
                    // SPA new chat: same URL, fresh empty composer, history gone.
                    job.verifiedGroup = true
                    renameGroup(job)
                }
                saved != null && job.groupTries < 10 -> {
                    stage(job, "group chat khultese")
                    if (!sameUrl(job.web.url, saved)) job.web.loadUrl(saved)
                    job.groupTries++
                    later(job, 700) { ensureGroup(job) }
                }
                saved != null && manual != null ->
                    finish(job, "FAILED:group fail [manual-url-khule-nai] Agents theke group URL check koro (tap kore retry)")
                saved != null -> {
                    forgetGroup(job.agentId)
                    migratePoisonedGroup(job.agentId)
                    job.groupTries = 0
                    stage(job, "group: saved chat nai, notun banaitese")
                    ensureGroup(job)
                }
                o.optString("groupHref").isNotEmpty() && job.groupTries < 6 -> {
                    // Chat-list inspection found the "group" chat link: navigate
                    // straight to its href instead of clicking (clicks get swallowed).
                    stage(job, "group chat khultese (link)")
                    job.groupTries++
                    job.beforeUrl = url; job.beforeTitle = title; job.beforeChars = chars
                    job.web.loadUrl(o.optString("groupHref"))
                    later(job, 1100) { ensureGroup(job) }
                }
                o.optBoolean("groupLink") && job.groupTries < 6 -> {
                    stage(job, "group link click")
                    job.groupTries++
                    job.beforeUrl = url; job.beforeTitle = title; job.beforeChars = chars
                    eval(job.web, clickGroupJs) { later(job, 900) { ensureGroup(job) } }
                }
                // User formation: the "group" chat already exists in every
                // account. Open THAT from the chat list; never create a new
                // chat, never send to main chat.
                job.sidebarTries < 2 -> {
                    stage(job, "group: chat list khultese")
                    job.sidebarTries++
                    job.groupTries++
                    eval(job.web, openSidebarJs) { later(job, 900) { ensureGroup(job) } }
                }
                job.listScrollTries < 8 -> {
                    stage(job, "group: chat list e khujtese")
                    job.listScrollTries++
                    job.groupTries++
                    eval(job.web, scrollChatListJs) { later(job, 700) { ensureGroup(job) } }
                }
                else -> finish(job, "FAILED:group fail [group-chat-list-e-pai-nai] Agents > profile > Group chat select koro, main chat e pathai nai (tap kore retry)")
            }
        }
    }

    /** After a new-chat click the page MUST have changed; otherwise it was main chat. */
    private fun verifyCreate(job: Job, tries: Int) {
        eval(job.web, probeJs) { res ->
            if (!alive(job)) return@eval
            val o = runCatching { JSONObject(res) }.getOrNull()
            val url = o?.optString("url").orEmpty()
            val title = o?.optString("title").orEmpty()
            val chars = o?.optInt("chars") ?: 0
            when {
                title.equals("group", true) && isConcreteChat(url) -> {
                    saveGroupUrl(job.agentId, url); markGroupNamed(job.agentId)
                    job.groupReady = true; job.verifiedGroup = true
                    setGroupStatus(job.agentId, "group connected: 'group' chat")
                    waitForComposer(job, 0)
                }
                !sameUrl(url, job.beforeUrl) && isConcreteChat(url) -> {
                    saveGroupUrl(job.agentId, url)
                    job.verifiedGroup = true
                    renameGroup(job)
                }
                !sameUrl(url, job.beforeUrl) && (o?.optBoolean("composer") == true) &&
                    chars < job.beforeChars / 2 + 400 -> {
                    job.verifiedGroup = true
                    renameGroup(job)
                }
                (o?.optBoolean("composer") == true) && (o.optBoolean("composerEmpty")) &&
                    (title.matches(Regex("(?i)new chat|untitled.*")) ||
                        (job.beforeChars > 1500 && chars < job.beforeChars / 3) ||
                        (job.beforeTitle.isNotEmpty() && !title.equals(job.beforeTitle, true) && chars < job.beforeChars / 2)) -> {
                    // SPA: new chat kept the same URL but history/composer cleared.
                    job.verifiedGroup = true
                    setGroupStatus(job.agentId, "group: fresh chat proof (empty composer, history nai)")
                    renameGroup(job)
                }
                tries < 5 -> later(job, 800) { verifyCreate(job, tries + 1) }
                else -> {
                    if (isConcreteChat(url) && !title.equals("group", true)) recordMainUrl(job.agentId, url)
                    setGroupStatus(job.agentId, "group fail: new chat click e page bodlay nai")
                    if (job.createTries < 2 && job.sidebarTries < 3) {
                        stage(job, "group: sidebar khule abar try")
                        job.sidebarTries++
                        eval(job.web, openSidebarJs) { later(job, 800) { ensureGroup(job) } }
                    } else tryCandidateUrl(job)
                }
            }
        }
    }

    /**
     * DOM new-chat click changed nothing (SPA swallow). Alternative: load a
     * direct new-chat URL — first the pattern learned from a working account's
     * group URL (Mikasa), then common muse.ai patterns. A candidate only
     * counts with fresh-chat proof (empty composer, low history, not main).
     */
    private fun tryCandidateUrl(job: Job) {
        // No new chat creation: the existing "group" chat is opened from the
        // chat list only. Not found there = honest failure, never main chat.
        finish(job, "FAILED:group fail [group-chat-list-e-pai-nai] Agents > profile > Group chat select koro, main chat e pathai nai (tap kore retry)")
    }

    private fun verifyCandidate(job: Job, tries: Int) {
        eval(job.web, probeJs) { res ->
            if (!alive(job)) return@eval
            val o = runCatching { JSONObject(res) }.getOrNull()
            val url = o?.optString("url").orEmpty()
            val title = o?.optString("title").orEmpty()
            val chars = o?.optInt("chars") ?: 0
            val fresh = o?.optBoolean("composer") == true && o.optBoolean("composerEmpty") &&
                chars < 2500 && !sameUrl(url, knownMainUrl(job.agentId)) &&
                (title.matches(Regex("(?i)new chat|untitled.*|group|")) || isConcreteChat(url))
            when {
                title.equals("group", true) && isConcreteChat(url) -> {
                    saveGroupUrl(job.agentId, url); markGroupNamed(job.agentId)
                    job.groupReady = true; job.verifiedGroup = true
                    setGroupStatus(job.agentId, "group connected: direct URL e 'group' chat")
                    waitForComposer(job, 0)
                }
                fresh && !sameUrl(url, job.beforeUrl) -> {
                    // Direct URL opened a provably fresh dedicated chat.
                    if (isConcreteChat(url)) saveGroupUrl(job.agentId, url)
                    job.verifiedGroup = true
                    setGroupStatus(job.agentId, "group: direct URL e fresh chat (${job.candidateUrl})")
                    renameGroup(job)
                }
                tries < 3 -> later(job, 900) { verifyCandidate(job, tries + 1) }
                else -> tryCandidateUrl(job)
            }
        }
    }

    private fun renameGroup(job: Job) {
        if (!alive(job)) return
        // Only reached with verifiedGroup: a provably dedicated chat.
        eval(job.web, renameJs) { res ->
            if (!alive(job)) return@eval
            when {
                res == "done" -> later(job, 700) {
                    eval(job.web, probeJs) { probe ->
                        if (!alive(job)) return@eval
                        val o = runCatching { JSONObject(probe) }.getOrNull()
                        val url = o?.optString("url").orEmpty()
                        if (o?.optString("title").equals("group", true)) {
                            saveGroupUrl(job.agentId, url); markGroupNamed(job.agentId)
                            setGroupStatus(job.agentId, "group connected: rename hoye 'group'")
                        } else {
                            saveGroupUrl(job.agentId, url)
                            setGroupStatus(job.agentId, "group: dedicated chat, rename verify hoy nai")
                            stage(job, "group ready (rename baki)")
                        }
                        job.groupReady = true
                        waitForComposer(job, 0)
                    }
                }
                job.renameTries < 4 -> {
                    job.renameTries++
                    later(job, 550) { renameGroup(job) }
                }
                else -> {
                    saveGroupUrl(job.agentId, job.web.url)
                    setGroupStatus(job.agentId, "group: dedicated chat, rename UI pai nai")
                    job.groupReady = true
                    stage(job, "group ready (rename baki)")
                    waitForComposer(job, 0)
                }
            }
        }
    }

    private fun waitForComposer(job: Job, tries: Int) {
        eval(job.web, composerJs) { res ->
            if (!alive(job)) return@eval
            when {
                res == "found" -> inject(job)
                res == "login" && tries >= 10 -> finish(job, "FAILED:login expired, abar login koro")
                tries >= 45 -> failOrReload(job, "chat box pai nai")
                else -> {
                    if (tries % 5 == 0) stage(job, "waiting composer")
                    later(job, 400) { waitForComposer(job, tries + 1) }
                }
            }
        }
    }

    private fun inject(job: Job) {
        if (!job.verifiedGroup) {
            finish(job, "FAILED:group fail [unverified] main chat e pathai nai (tap kore retry)")
            return
        }
        stage(job, "writing")
        eval(job.web, fillJs(job.text)) { res ->
            if (!alive(job)) return@eval
            if (res == "filled") later(job, 120) { submit(job, 0) }
            else failOrReload(job, "lekha boshano gelo na")
        }
    }

    private fun submit(job: Job, tries: Int) {
        eval(job.web, submitJs(allowEnter = tries >= 8)) { res ->
            if (!alive(job)) return@eval
            when (res) {
                "clicked", "enter" -> {
                    job.submitted = true
                    stage(job, "submitting")
                    later(job, 350) { confirmSent(job, 0) }
                }
                "wait" -> later(job, 180) { submit(job, tries + 1) }
                else -> failOrReload(job, "send button pai nai")
            }
        }
    }

    /** A cleared composer is the evidence that the page accepted the message. */
    private fun confirmSent(job: Job, tries: Int) {
        eval(job.web, stillTypedJs(job.text)) { res ->
            if (!alive(job)) return@eval
            when {
                res != "yes" -> {
                    if (job.verifiedGroup) saveGroupUrl(job.agentId, job.web.url)
                    setState(job.execId, "SENT_WAITING_REPLY")
                    later(job, POLL_MS) { pollReply(job, SystemClock.elapsedRealtime(), "", 0) }
                }
                tries >= 10 -> finish(job, "FAILED:send hoy nai (tap kore retry)")
                else -> later(job, 500) { confirmSent(job, tries + 1) }
            }
        }
    }

    private fun pollReply(job: Job, since: Long, last: String, stable: Int) {
        eval(job.web, replyJs(job.text)) { res ->
            if (!alive(job)) return@eval
            val obj = runCatching { JSONObject(res) }.getOrNull()
            if (obj?.optBoolean("lost") == true) {
                finish(job, "UNKNOWN:page reload holo, muse.ai te check koro")
                return@eval
            }
            val rawUrl = obj?.optString("url").orEmpty()
            val savedUrl = savedGroupUrl(job.agentId)
            if (savedUrl != null && rawUrl.isNotEmpty() && !sameUrl(rawUrl, savedUrl) &&
                !obj?.optString("title").equals("group", true)
            ) {
                setGroupStatus(job.agentId, "group fail: reply poll e group chat theke sore gese")
                finish(job, "UNKNOWN:group chat theke sore gese, muse.ai te check koro")
                return@eval
            }
            val text = cleanReply(obj?.optString("text").orEmpty())
            val streaming = obj?.optBoolean("stop") ?: false
            val same = if (text.isNotEmpty() && text == last) stable + 1 else 0
            // ~2.5s unchanged; ~45s if a "stop" button never goes away.
            val done = (same >= 3 && !streaming) || same >= 50
            when {
                done -> {
                    if (job.verifiedGroup) saveGroupUrl(job.agentId, job.web.url)
                    val trigger = Store.message(job.messageId)
                    if (trigger?.origin == "AGENT" && ConversationEngine.isIgnoreReply(text)) {
                        // Agent decided IGNORE/WAIT itself: publish nothing.
                        finish(job, "IGNORED:agent decision")
                        return@eval
                    }
                    Store.addAgentReply(job.agentId, job.conversationId, job.messageId, text)
                    finish(job, "REPLIED")
                }
                SystemClock.elapsedRealtime() - since >= REPLY_TIMEOUT_MS -> {
                    finish(job, if (text.isNotEmpty()) "UNKNOWN:reply shesh hoy nai, muse.ai te check koro" else "UNKNOWN:3 min e reply ashe nai")
                }
                else -> later(job, POLL_MS) { pollReply(job, since, text, same) }
            }
        }
    }

    /** Strip role labels and cap: a reply bubble must never carry history. */
    private fun cleanReply(raw: String): String {
        val lines = raw.lines().map { it.trim() }.toMutableList()
        val labels = setOf("assistant message", "user message", "assistant", "user", "you")
        while (lines.isNotEmpty() && lines.first().lowercase() in labels) lines.removeAt(0)
        return lines.joinToString("\n").trim().take(2000)
    }

    // ---- page scripts ----

    private val findJs = """
        function shown(e){var r=e.getBoundingClientRect();
          return r.width>10&&r.height>10&&(e.offsetParent!==null||r.top>=0);}
        function composer(){
          var els=[].slice.call(document.querySelectorAll('textarea,[contenteditable="true"],[role="textbox"],input[type="text"]'));
          els=els.filter(function(e){var r=e.getBoundingClientRect();
            var hint=((e.getAttribute('placeholder')||'')+' '+(e.getAttribute('aria-label')||'')).toLowerCase();
            return shown(e)&&r.width>60&&r.height>14&&!e.disabled&&!e.readOnly&&hint.indexOf('search')<0;});
          els.sort(function(a,b){return b.getBoundingClientRect().bottom-a.getBoundingClientRect().bottom;});
          return els[0]||null;
        }
        function norm(s){return (s||'').replace(/\s+/g,' ').trim();}
        function label(e){return ((e.getAttribute('aria-label')||'')+' '+(e.title||'')+' '+(e.getAttribute('data-testid')||'')+' '+norm(e.textContent||'').slice(0,80)).toLowerCase();}
        function isGroupEl(e){
          var hint=(e.textContent||'')+' '+(e.getAttribute('aria-label')||'')+' '+(e.title||'');
          if(!/group/i.test(hint)) return false;
          var raw=(e.innerText||e.textContent||'');
          var first=norm(raw.split('\n').filter(function(l){return norm(l);})[0]||'').toLowerCase();
          var t=norm(raw).toLowerCase();
          var a=norm(e.getAttribute('aria-label')||e.title||'').toLowerCase();
          return first==='group'||t==='group'||a==='group'||a.indexOf('group ')===0;
        }
        function groupEls(){
          return [].slice.call(document.querySelectorAll('a,button,[role="button"],[role="listitem"],li'))
            .filter(function(e){return shown(e)&&isGroupEl(e);});
        }
        function newChatEl(){
          var els=[].slice.call(document.querySelectorAll('a,button,[role="button"]'));
          var hit=els.filter(function(e){
            if(!shown(e)||e.disabled) return false;
            var s=label(e);
            var href=(e.href||'').toLowerCase();
            if(/send|search|settings|group info|attach/.test(s)) return false;
            return /(new chat|new conversation|start new|create new|new side chat|side chat|newchat|new-chat)/.test(s)
              || /\/(chat\/)?new(\/|$)/.test(href)
              || norm(e.innerText||e.textContent||'')==='+' ;
          }).sort(function(a,b){return a.getBoundingClientRect().top-b.getBoundingClientRect().top;})[0];
          if(hit) return hit;
          // Icon-only plus button near top/sidebar (no label at all).
          return els.filter(function(e){
            if(!shown(e)||e.disabled) return false;
            var r=e.getBoundingClientRect();
            return r.top<260&&r.width<70&&r.height<70&&!norm(e.innerText||'')
              && !!e.querySelector('svg')&&!/menu|sidebar|search|more|options|settings/.test(label(e));
          }).sort(function(a,b){return a.getBoundingClientRect().top-b.getBoundingClientRect().top;})[0]||null;
        }
        function realClick(e){
          try{e.scrollIntoView({block:'center'});}catch(_){}
          try{e.focus();}catch(_){}
          ['pointerdown','mousedown','pointerup','mouseup'].forEach(function(t){
            e.dispatchEvent(new MouseEvent(t,{bubbles:true,cancelable:true,view:window}));
          });
          e.click();
        }
        function typed(c){return norm(c.tagName==='TEXTAREA'||c.tagName==='INPUT'?c.value:c.innerText);}
        function stripLabels(t){
          var lines=(t||'').split('\n').map(function(l){return l.trim();});
          while(lines.length&&/^(assistant message|user message|assistant|user|you|rem|mikasa|yor|anya)$/i.test(lines[0])) lines.shift();
          return lines.join('\n').replace(/^(assistant|user) message\s*/i,'').trim();
        }
        function msgNodes(){
          var els=[].slice.call(document.querySelectorAll(
            '[data-testid*="message"],[data-role],[class*="message"],[role="article"],article'));
          // Newest candidates only: scanning the whole history every poll caused jank.
          els=els.slice(-120).filter(function(e){
            var t=norm(e.textContent||'');
            return t.length>0&&t.length<6000&&shown(e);
          });
          // Keep outermost node per message: drop nodes with a kept ancestor.
          var kept=new Set(els);
          return els.filter(function(e){
            for(var p=e.parentElement;p;p=p.parentElement){ if(kept.has(p)) return false; }
            return true;
          });
        }
        function nodeRole(e){
          var s=((e.getAttribute('aria-label')||'')+' '+(e.getAttribute('data-testid')||'')+' '+
                 (e.getAttribute('data-role')||'')+' '+(e.className||'')).toLowerCase();
          var first=norm((e.textContent||'').split('\n')[0]||'').toLowerCase();
          if(/assistant/.test(s)||/^assistant message/.test(first)||first==='assistant') return 'assistant';
          if(/\buser\b|human/.test(s)||/^user message/.test(first)||first==='user'||first==='you') return 'user';
          return '';
        }
        function nodeText(e){return stripLabels((e.textContent||'').slice(0,3000));}
        function hash(t){var h=0;for(var i=0;i<t.length;i++){h=((h<<5)-h+t.charCodeAt(i))|0;}return ''+h;}
    """.trimIndent()


    private val probeJs = """
        (function(){
          $findJs
          var body=(document.body?document.body.textContent||'':'');
          var title='';
          var h=document.querySelector('h1,[data-testid*="title"],[class*="chat-title"],[class*="conversation-title"]');
          if(h) title=norm(h.innerText||h.textContent||'');
          if(!title) title=norm((document.title||'').replace(/\s*[-|].*$/,''));
          var gEl=groupEls().map(function(e){
            if((e.href||'').indexOf('muse.ai')>=0) return e;
            var a=e.querySelector&&e.querySelector('a[href*="muse.ai"]');
            return a||e;
          }).filter(function(e){return (e.href||'').indexOf('muse.ai')>=0;})[0];
          var nc=newChatEl();
          var chatLinks=[].slice.call(document.querySelectorAll('a[href]')).filter(function(a){
            return /muse\.ai\/(thread|chat|chats|side-chat|side-chats|c)\//.test(a.href||'');
          }).length;
          return JSON.stringify({
            url: location.href, title: title, groupLink: groupEls().length>0,
            groupHref: gEl?gEl.href:'', chatLinks: chatLinks,
            ncHref: nc?(nc.href||''):'', ncLabel: nc?label(nc).slice(0,60):'',
            newChat: !!nc, chars: body.length,
            composer: !!composer(),
            composerEmpty: (function(){var c=composer();return !!c&&typed(c).length===0;})(),
            login: !composer() && /log ?in|sign ?in|continue with/i.test(body)
          });
        })()
    """.trimIndent()

    /** Scroll the chat-list container so virtualised rows render, then re-probe. */
    private val scrollChatListJs = """
        (function(){
          $findJs
          var links=[].slice.call(document.querySelectorAll('a[href]')).filter(function(a){
            return /muse\.ai\//.test(a.href||'')&&shown(a);
          });
          var el=links.length?links[links.length-1]:null;
          var sc=null;
          while(el&&el!==document.body){
            if(el.scrollHeight>el.clientHeight+40){sc=el;break;}
            el=el.parentElement;
          }
          if(!sc){
            sc=[].slice.call(document.querySelectorAll('div,nav,aside,ul')).filter(function(e){
              return e.scrollHeight>e.clientHeight+200&&e.clientHeight>200;
            }).sort(function(a,b){return b.scrollHeight-a.scrollHeight;})[0]||null;
          }
          if(!sc) return 'no-scroll';
          var before=sc.scrollTop;
          sc.scrollTop=Math.min(sc.scrollHeight,before+Math.max(300,sc.clientHeight*0.8));
          sc.dispatchEvent(new Event('scroll',{bubbles:true}));
          return sc.scrollTop>before?'scrolled':'end';
        })()
    """.trimIndent()

    private val clickGroupJs = """
        (function(){
          $findJs
          var els=groupEls();
          var t=els.filter(function(e){return e.tagName==='A'&&e.href;})[0]||els[0];
          if(!t) return 'none';
          realClick(t.closest('a,button,[role="button"]')||t);
          return 'clicked';
        })()
    """.trimIndent()

    private val clickNewChatJs = """
        (function(){
          $findJs
          var t=newChatEl();
          if(!t) return 'none';
          if(t.href&&/muse\.ai/.test(t.href)&&t.href!==location.href) return 'href:'+t.href;
          realClick(t);
          return 'clicked';
        })()
    """.trimIndent()

    /** Mobile layout hides the chat list behind a hamburger; open it first. */
    private val openSidebarJs = """
        (function(){
          $findJs
          // v0.2.14 root-cause fix: a visible new-chat/+ button on the main
          // page does NOT mean the sidebar/chat list is open. Treating it as
          // 'already' meant the sidebar was never opened in the hidden
          // WebView, the chat list never rendered, and every account without
          // a saved group URL failed [group-chat-list-e-pai-nai]. Only a
          // visible group row or several visible chat links prove it open.
          var chatLinks=[].slice.call(document.querySelectorAll('a[href]')).filter(function(a){
            return shown(a)&&/muse\.ai\/(thread|chat|chats|side-chat|side-chats|c)\//.test(a.href||'');
          }).length;
          if(groupEls().length>0||chatLinks>=2) return 'already:'+chatLinks;
          var els=[].slice.call(document.querySelectorAll('button,[role="button"],a'));
          var t=els.filter(function(b){
            if(!shown(b)) return false;
            var r=b.getBoundingClientRect();
            return r.top<200&&/(menu|sidebar|navigation|hamburger|chat list|history|open panel|toggle)/.test(label(b))
              && !/more|options|search|send|attach|settings/.test(label(b));
          }).sort(function(a,b){return a.getBoundingClientRect().left-b.getBoundingClientRect().left;})[0];
          if(!t){
            t=els.filter(function(b){
              var r=b.getBoundingClientRect();
              return shown(b)&&r.top<140&&r.left<90&&r.width<80&&r.height<80&&!norm(b.innerText||'');
            })[0];
          }
          if(!t) return 'none';
          realClick(t);
          return 'clicked';
        })()
    """.trimIndent()

    /**
     * One rename step per call; Kotlin retries while menus render.
     * Returns done / menu / none. Never touches the message composer.
     */
    private val renameJs = """
        (function(){
          $findJs
          var name='group';
          if(!composer()&&/log ?in|sign ?in|continue with/i.test(document.body?document.body.textContent||'':'')) return 'none';
          // 1) rename input already open
          var inputs=[].slice.call(document.querySelectorAll('input[type="text"],input:not([type])')).filter(function(e){
            var hint=((e.getAttribute('placeholder')||'')+' '+(e.getAttribute('aria-label')||'')).toLowerCase();
            return shown(e)&&hint.indexOf('search')<0&&hint.indexOf('message')<0;
          });
          var input=inputs.filter(function(e){
            var hint=((e.getAttribute('placeholder')||'')+' '+(e.getAttribute('aria-label')||'')+' '+(e.name||'')).toLowerCase();
            return /title|name|rename|chat/.test(hint)||inputs.length===1;
          })[0];
          if(input){
            input.focus();
            var proto=HTMLInputElement.prototype;
            Object.getOwnPropertyDescriptor(proto,'value').set.call(input,name);
            input.dispatchEvent(new Event('input',{bubbles:true}));
            input.dispatchEvent(new Event('change',{bubbles:true}));
            var save=[].slice.call(document.querySelectorAll('button,[role="button"]')).filter(function(b){
              return shown(b)&&/^(save|rename|done|ok|confirm)$/i.test(norm(b.innerText||b.getAttribute('aria-label')||''));
            })[0];
            if(save) save.click();
            else ['keydown','keyup'].forEach(function(t){
              input.dispatchEvent(new KeyboardEvent(t,{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true}));
            });
            return 'done';
          }
          // 2) rename item in an open menu
          var item=[].slice.call(document.querySelectorAll('button,[role="menuitem"],[role="button"],li,a')).filter(function(e){
            return shown(e)&&/(rename|edit title|change title)/.test(label(e));
          })[0];
          if(item){ item.click(); return 'menu'; }
          // 3) editable title in the header
          var h=document.querySelector('h1,[data-testid*="title"],[class*="chat-title"],[class*="conversation-title"]');
          if(h&&shown(h)){ h.click(); return 'menu'; }
          // 4) header overflow menu
          var more=[].slice.call(document.querySelectorAll('button,[role="button"]')).filter(function(b){
            var r=b.getBoundingClientRect();
            return shown(b)&&r.top<160&&/(more|options|menu|\.\.\.|⋮|…)/.test(label(b))
              && !/sidebar|navigation|search|send|attach/.test(label(b));
          })[0];
          if(more){ more.click(); return 'menu'; }
          return 'none';
        })()
    """.trimIndent()

    private val composerJs = """
        (function(){
          $findJs
          if(composer()) return 'found';
          var body=(document.body?document.body.textContent||'':'').toLowerCase();
          if(/log ?in|sign ?in|continue with/.test(body)) return 'login';
          return 'none';
        })()
    """.trimIndent()

    private fun fillJs(text: String) = """
        (function(){
          $findJs
          var text=${JSONObject.quote(text)};
          var c=composer(); if(!c) return 'no-composer';
          c.focus();
          if(c.tagName==='TEXTAREA'||c.tagName==='INPUT'){
            var proto=c.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;
            Object.getOwnPropertyDescriptor(proto,'value').set.call(c,text);
            c.dispatchEvent(new Event('input',{bubbles:true}));
            c.dispatchEvent(new Event('change',{bubbles:true}));
          } else {
            var range=document.createRange(); range.selectNodeContents(c);
            var sel=window.getSelection(); sel.removeAllRanges(); sel.addRange(range);
            document.execCommand('insertText',false,text);
            if(typed(c).indexOf(norm(text).slice(0,20))<0){
              c.textContent=text;
              c.dispatchEvent(new InputEvent('input',{bubbles:true,inputType:'insertText',data:text}));
            }
          }
          return typed(c).indexOf(norm(text).slice(0,20))>=0?'filled':'empty';
        })()
    """.trimIndent()

    /** Records the page text, then presses send. */
    private fun submitJs(allowEnter: Boolean) = """
        (function(){
          $findJs
          var c=composer(); if(!c) return 'no-composer';
          var send=[].slice.call(document.querySelectorAll('button,[role="button"]')).filter(function(b){
            if(!shown(b)||b.disabled||b.getAttribute('aria-disabled')==='true') return false;
            var s=((b.getAttribute('aria-label')||'')+' '+(b.title||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.innerText||'')).toLowerCase();
            return /(^|[^a-z])(send|submit)([^a-z]|$)/.test(s)&&!/feedback|invite|report|email|code/.test(s);
          }).sort(function(a,b){return b.getBoundingClientRect().bottom-a.getBoundingClientRect().bottom;})[0];
          if(!send&&!$allowEnter) return 'wait';
          var nodes=msgNodes();
          var seen=Object.create(null);
          nodes.forEach(function(n){var k=hash(nodeRole(n)+'|'+nodeText(n));seen[k]=(seen[k]||0)+1;});
          window.__musengerSnap={count:nodes.length,seen:seen};
          if(send){ send.click(); return 'clicked'; }
          ['keydown','keyup'].forEach(function(t){
            c.dispatchEvent(new KeyboardEvent(t,{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true}));
          });
          return 'enter';
        })()
    """.trimIndent()

    private fun stillTypedJs(text: String) = """
        (function(){
          $findJs
          var c=composer(); if(!c) return 'no';
          return typed(c).indexOf(norm(${JSONObject.quote(text)}).slice(0,20))>=0?'yes':'no';
        })()
    """.trimIndent()

    /**
     * Only the NEW assistant reply after our sent message. Never history:
     * message nodes present in the pre-send snapshot are ignored, nodes before
     * our sent message are ignored, "Assistant message"/"User message" labels
     * are stripped, and the result is capped. No message nodes = no reply.
     */
    private fun replyJs(sent: String) = """
        (function(){
          $findJs
          var snap=window.__musengerSnap;
          if(!snap) return JSON.stringify({lost:true});
          var sentNorm=norm(${JSONObject.quote(sent)});
          var title='';
          var h=document.querySelector('h1,[data-testid*="title"],[class*="chat-title"],[class*="conversation-title"]');
          if(h) title=norm(h.innerText||h.textContent||'');
          var stop=[].slice.call(document.querySelectorAll('button,[role="button"]')).some(function(b){
            return shown(b)&&/(^|[^a-z])stop([^a-z]|$)/i.test((b.getAttribute('aria-label')||'')+' '+(b.innerText||''));
          });
          var nodes=msgNodes();
          var text='';
          // A node is new only if it occurs more often than in the pre-send snapshot.
          var count=Object.create(null);
          var isNew=nodes.map(function(n){
            var k=hash(nodeRole(n)+'|'+nodeText(n));
            count[k]=(count[k]||0)+1;
            return count[k]>(snap.seen[k]||0);
          });
          // Locate OUR sent message. v0.3.4 bug (Rem stuck "sent, reply
          // ashtese", Mikasa fine): substring match on a short sent text
          // ("hi") also matched the short reply itself ("hi jaan"), so
          // sentIdx landed ON the reply and i>sentIdx excluded it forever.
          // Mikasa's "Hi beb" escaped only by capital H. Match exactly, or
          // a user-role node containing the text; never an assistant node.
          var sentIdx=-1;
          nodes.forEach(function(n,i){
            if(norm(nodeText(n))===sentNorm&&nodeRole(n)!=='assistant') sentIdx=i;
          });
          if(sentIdx<0) nodes.forEach(function(n,i){
            if(nodeRole(n)==='user'&&norm(nodeText(n)).indexOf(sentNorm.slice(0,40))>=0) sentIdx=i;
          });
          // Anything after our sent message is fresh by position, even if an
          // identical short reply ("hi jaan") already exists in history and
          // virtualisation unmounted the old copy, which made the snapshot
          // hash count fail to rise. Before/without a sent node, snapshot
          // newness still guards against history.
          var fresh=nodes.filter(function(n,i){
            return nodeRole(n)!=='user'&&i>sentIdx&&(sentIdx>=0||isNew[i]);
          });
          var assistants=fresh.filter(function(n){return nodeRole(n)==='assistant';});
          // If this page marks assistant messages at all, accept nothing else (task/thinking cards).
          var marked=nodes.some(function(n){return nodeRole(n)==='assistant';});
          var pick=(marked?assistants:fresh).slice(-1)[0];
          if(pick) text=nodeText(pick);
          // No body-text fallback: an unknown page gives UNKNOWN, never a history dump.
          text=stripLabels(text).slice(0,2000);
          return JSON.stringify({stop:stop,text:text,url:location.href,title:title});
        })()
    """.trimIndent()

    private val titleJs = """
        (function(){
          $findJs
          var h=document.querySelector('h1,[data-testid*="title"],[class*="chat-title"],[class*="conversation-title"]');
          var t=h?norm(h.textContent||''):'';
          if(!t) t=norm((document.title||'').replace(/\s*[-|].*$/,''));
          return t.slice(0,60);
        })()
    """.trimIndent()

    /** Page structure for debugging. Message bodies are reported as lengths only. */
    private val diagJs = """
        (function(){
          $findJs
          function attrs(e){
            var o={tag:e.tagName.toLowerCase()};
            [].slice.call(e.attributes).forEach(function(a){
              if(/^(role|class|type|data-testid|data-role|data-message-author-role|aria-label|placeholder)$/.test(a.name)) o[a.name]=(a.value||'').slice(0,60);
            });
            var r=e.getBoundingClientRect();
            o.box=[Math.round(r.left),Math.round(r.top),Math.round(r.width),Math.round(r.height)];
            o.len=(e.textContent||'').length;
            return o;
          }
          function all(q){return [].slice.call(document.querySelectorAll(q));}
          var scroller=all('div,main,section,ul,ol').filter(function(e){return e.scrollHeight>e.clientHeight+100&&e.clientHeight>200;})
            .sort(function(a,b){return b.scrollHeight-a.scrollHeight;})[0];
          var list=scroller;
          while(list&&list.children.length<3&&list.firstElementChild) list=list.firstElementChild;
          var c=composer();
          return JSON.stringify({
            path:location.pathname, docTitle:document.title, viewport:[innerWidth,innerHeight],
            headings:all('h1,h2,header,[data-testid*="title"],[class*="title"]').slice(0,15).map(function(e){
              var o=attrs(e); if(o.len<40) o.text=norm(e.textContent); return o;}),
            buttons:all('button,[role="button"]').slice(0,40).map(attrs),
            threadLinks:all('a[href*="/thread/"]').slice(0,30).map(function(e){
              var o=attrs(e); o.href=e.getAttribute('href'); o.text=norm(e.textContent).slice(0,30); return o;}),
            composer:c?attrs(c):null,
            scroller:scroller?attrs(scroller):null,
            rows:list?[].slice.call(list.children).slice(-12).map(function(e){
              var o=attrs(e); o.inner=[].slice.call(e.querySelectorAll('*')).slice(0,8).map(attrs); return o;}):[]
          });
        })()
    """.trimIndent()
}
