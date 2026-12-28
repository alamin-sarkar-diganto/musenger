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
 */
object ReplyEngine {
    private const val TAG = "MusengerPipe"
    private const val REPLY_TIMEOUT_MS = 180_000L
    private const val POLL_MS = 650L

    private class Job(
        val execId: Int, val agentId: String, val conversationId: String,
        val messageId: Int, val text: String, val web: WebView,
    ) {
        val startedAt = SystemClock.elapsedRealtime()
        var reloaded = false
        var submitted = false
    }

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var host: ViewGroup? = null
    private var started = false
    private val webViews = mutableMapOf<String, WebView>()
    private val jobs = mutableMapOf<String, Job>()

    fun init(context: Context) {
        appContext = context.applicationContext
        if (started) return
        started = true
        recoverInterrupted()
        main.postDelayed({ keepAlive() }, 300_000)
    }

    fun attach(container: ViewGroup) {
        host = container
        webViews.values.forEach { addToHost(it) }
        // Stagger session loads: four muse.ai pages booting at once froze the UI.
        Store.agents.filter { Store.connected(it.id) }.forEachIndexed { i, a ->
            main.postDelayed({ prewarm(a.id) }, 600L + i * 900L)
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
        h.addView(wv, 0, ViewGroup.LayoutParams(540, 960))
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
        val wv = webViewFor(agentId) ?: return
        wv.onResume()
        if (wv.url == null) wv.loadUrl(SessionProfile.HOME)
        else main.postDelayed({ if (agentId !in jobs) wv.onPause() }, 4_000)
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
            if (e.messageId == messageId && (e.state.startsWith("FAILED") || e.state.startsWith("UNKNOWN"))) {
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
        val job = Job(exec.id, agentId, msg.conversationId, msg.id, Store.plain(msg.text), wv)
        jobs[agentId] = job
        wv.onResume()
        stage(job, "start")
        eval(wv, composerJs) { res ->
            if (!alive(job)) return@eval
            if (res == "found") inject(job)
            else {
                stage(job, "loading page")
                wv.loadUrl(SessionProfile.HOME)
                later(job, 400) { waitForComposer(job, 0) }
            }
        }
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
            job.web.loadUrl(SessionProfile.HOME)
            later(job, 400) { waitForComposer(job, 0) }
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
            val text = obj?.optString("text")?.trim().orEmpty()
            val streaming = obj?.optBoolean("stop") ?: false
            val same = if (text.isNotEmpty() && text == last) stable + 1 else 0
            // ~3s unchanged; ~21s if a "stop" button never goes away.
            val done = (same >= 5 && !streaming) || same >= 32
            when {
                done -> {
                    Store.addAgentReply(job.agentId, job.conversationId, job.messageId, text)
                    finish(job, "REPLIED")
                }
                SystemClock.elapsedRealtime() - since >= REPLY_TIMEOUT_MS -> {
                    if (text.isNotEmpty()) {
                        Store.addAgentReply(job.agentId, job.conversationId, job.messageId, text)
                        finish(job, "UNKNOWN:reply adha hote pare")
                    } else finish(job, "UNKNOWN:3 min e reply ashe nai")
                }
                else -> later(job, POLL_MS) { pollReply(job, since, text, same) }
            }
        }
    }

    // ---- page scripts ----

    private val findJs = """
        function shown(e){var r=e.getBoundingClientRect();var s=getComputedStyle(e);
          return r.width>10&&r.height>10&&s.visibility!=='hidden'&&s.display!=='none';}
        function composer(){
          var els=[].slice.call(document.querySelectorAll('textarea,[contenteditable="true"],[role="textbox"],input[type="text"]'));
          els=els.filter(function(e){var r=e.getBoundingClientRect();
            var hint=((e.getAttribute('placeholder')||'')+' '+(e.getAttribute('aria-label')||'')).toLowerCase();
            return shown(e)&&r.width>60&&r.height>14&&!e.disabled&&!e.readOnly&&hint.indexOf('search')<0;});
          els.sort(function(a,b){return b.getBoundingClientRect().bottom-a.getBoundingClientRect().bottom;});
          return els[0]||null;
        }
        function norm(s){return (s||'').replace(/\s+/g,' ').trim();}
        function typed(c){return norm(c.tagName==='TEXTAREA'||c.tagName==='INPUT'?c.value:c.innerText);}
    """.trimIndent()

    private val composerJs = """
        (function(){
          $findJs
          if(composer()) return 'found';
          var body=(document.body?document.body.innerText:'').toLowerCase();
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
          var counts=Object.create(null);
          (document.body.innerText||'').split('\n').forEach(function(l){l=norm(l); if(l) counts[l]=(counts[l]||0)+1;});
          window.__musengerBase=counts;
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

    /** New lines = lines that occur more often now than before sending. */
    private fun replyJs(sent: String) = """
        (function(){
          $findJs
          var base=window.__musengerBase;
          if(!base) return JSON.stringify({lost:true});
          var left=Object.assign(Object.create(null),base);
          var echo=norm(${JSONObject.quote(sent)});
          var ui=/^(send|attach|new chat|search|settings|home|menu|thinking|working|loading|stop|cancel|retry|copy|share|like|dislike|you|just now|now)[.…]*$/i;
          var time=/^\d{1,2}:\d{2}( ?[ap]m)?$/i;
          var out=[];
          (document.body.innerText||'').split('\n').forEach(function(l){
            l=norm(l); if(!l) return;
            if(left[l]>0){left[l]--; return;}
            if(echo!==null&&l===echo){echo=null; return;}
            if(!ui.test(l)&&!time.test(l)) out.push(l);
          });
          var stop=[].slice.call(document.querySelectorAll('button,[role="button"]')).some(function(b){
            return shown(b)&&/(^|[^a-z])stop([^a-z]|$)/i.test((b.getAttribute('aria-label')||'')+' '+(b.innerText||''));
          });
          return JSON.stringify({stop:stop,text:out.join('\n').slice(0,8000)});
        })()
    """.trimIndent()
}
