package com.musenger.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

/**
 * Reply pipeline v0.2.3 (own implementation; concept only from MusePrime
 * broadcast: find composer, native value setter + input events, send
 * button/Enter, then read reply from DOM).
 *
 * Flow: user taps Send in Musenger (confirmation) -> message routed to
 * mentioned agents -> for each connected agent, a hidden WebView on that
 * agent's MULTI_PROFILE session loads muse.ai, injects the text into the
 * chat composer, submits, then polls the DOM for a new stable reply and
 * posts it into the unified thread as that agent.
 *
 * Honest states: QUEUED -> SENDING -> SENT_WAITING_REPLY -> REPLIED /
 * FAILED:<reason> / UNKNOWN (timeout; reply may still be in session).
 * No fake typing/presence/read receipts.
 */
object ReplyEngine {
    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private val webViews = mutableMapOf<String, WebView>()
    private val busy = mutableSetOf<String>()

    fun init(context: Context) {
        appContext = context.applicationContext
        main.postDelayed({ processAll() }, 3000)
    }

    fun processAll() {
        Store.agents.filter { Store.connected(it.id) }.forEach { process(it.id) }
    }

    private fun setState(execId: Int, state: String) {
        val i = Store.executions.indexOfFirst { it.id == execId }
        if (i >= 0) {
            Store.executions[i] = Store.executions[i].copy(state = state)
            Persistence.save()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun webViewFor(agentId: String): WebView? {
        webViews[agentId]?.let { return it }
        val ctx = appContext ?: return null
        val wv = WebView(ctx)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val profile = ProfileStore.getInstance().getOrCreateProfile("musenger_$agentId")
            WebViewCompat.setProfile(wv, profile.name)
            val cm = WebViewCompat.getProfile(wv).cookieManager
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(wv, true)
        } else {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(wv, true)
        }
        wv.setBackgroundColor(Color.WHITE)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            val baseUa = runCatching { WebSettings.getDefaultUserAgent(ctx) }
                .getOrElse { userAgentString }
            userAgentString = baseUa.replace("; wv)", ")")
                .replace(Regex("""Version/\d+(?:\.\d+)*\s+"""), "")
        }
        wv.webViewClient = WebViewClient()
        webViews[agentId] = wv
        return wv
    }

    fun process(agentId: String) {
        if (agentId in busy) return
        if (!Store.connected(agentId)) return
        val exec = Store.executions.firstOrNull {
            it.agentId == agentId && it.state == "QUEUED"
        } ?: return
        val msg = Store.message(exec.messageId) ?: run {
            setState(exec.id, "FAILED:message missing"); return
        }
        val wv = webViewFor(agentId) ?: run {
            setState(exec.id, "FAILED:engine not ready"); return
        }
        busy.add(agentId)
        setState(exec.id, "SENDING")
        val text = Store.plain(msg.text)
        wv.loadUrl("https://muse.ai/")
        waitForComposer(wv, exec.id, agentId, msg.conversationId, msg.id, text, tries = 0)
    }

    private fun finish(agentId: String) {
        busy.remove(agentId)
        main.postDelayed({ process(agentId) }, 1500)
    }

    private fun eval(wv: WebView, js: String, cb: (String) -> Unit) {
        wv.evaluateJavascript(js) { raw ->
            val unquoted = runCatching {
                if (raw == null || raw == "null") "" else JSONObject("{\"v\":$raw}").optString("v")
            }.getOrElse { raw?.trim('"') ?: "" }
            cb(unquoted)
        }
    }

    private val composerJs = """
        (function(){
          var els=[].slice.call(document.querySelectorAll('textarea,[contenteditable="true"],[role="textbox"]'));
          var vis=els.filter(function(e){var r=e.getBoundingClientRect();return r.width>80&&r.height>18&&r.bottom>0;});
          vis.sort(function(a,b){return b.getBoundingClientRect().bottom-a.getBoundingClientRect().bottom;});
          return vis.length?('found:'+vis[0].tagName):'none';
        })()
    """.trimIndent()

    private fun waitForComposer(
        wv: WebView, execId: Int, agentId: String, convId: String,
        msgId: Int, text: String, tries: Int,
    ) {
        eval(wv, composerJs) { result ->
            when {
                result.startsWith("found") -> inject(wv, execId, agentId, convId, msgId, text)
                tries >= 20 -> {
                    setState(execId, "FAILED:composer not found (login/page check koro)")
                    finish(agentId)
                }
                else -> main.postDelayed(
                    { waitForComposer(wv, execId, agentId, convId, msgId, text, tries + 1) },
                    2000,
                )
            }
        }
    }

    private fun inject(
        wv: WebView, execId: Int, agentId: String, convId: String, msgId: Int, text: String,
    ) {
        val quoted = JSONObject.quote(text)
        val js = """
        (function(){
          var text=$quoted;
          window.__musengerBaseline=(document.body?document.body.innerText:'');
          var els=[].slice.call(document.querySelectorAll('textarea,[contenteditable="true"],[role="textbox"]'));
          var vis=els.filter(function(e){var r=e.getBoundingClientRect();return r.width>80&&r.height>18;});
          vis.sort(function(a,b){return b.getBoundingClientRect().bottom-a.getBoundingClientRect().bottom;});
          var c=vis[0]; if(!c) return 'no-composer';
          c.focus();
          if(c.tagName==='TEXTAREA'||c.tagName==='INPUT'){
            var proto=c.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;
            var setter=Object.getOwnPropertyDescriptor(proto,'value').set;
            setter.call(c,text);
          } else {
            document.execCommand('selectAll',false,null);
            document.execCommand('insertText',false,text);
            if(!(c.innerText||'').includes(text.slice(0,20))) c.innerText=text;
          }
          c.dispatchEvent(new InputEvent('beforeinput',{bubbles:true,cancelable:true,inputType:'insertText',data:text}));
          c.dispatchEvent(new InputEvent('input',{bubbles:true,cancelable:true,inputType:'insertText',data:text}));
          c.dispatchEvent(new Event('change',{bubbles:true}));
          return 'filled:'+((c.value||c.innerText||'').length);
        })()
        """.trimIndent()
        eval(wv, js) { result ->
            if (!result.startsWith("filled")) {
                setState(execId, "FAILED:composer fill failed ($result)")
                finish(agentId)
                return@eval
            }
            main.postDelayed({ submit(wv, execId, agentId, convId, msgId, text) }, 800)
        }
    }

    private fun submit(
        wv: WebView, execId: Int, agentId: String, convId: String, msgId: Int, text: String,
    ) {
        val js = """
        (function(){
          var btns=[].slice.call(document.querySelectorAll('button,[role="button"]'));
          var vis=btns.filter(function(b){var r=b.getBoundingClientRect();return r.width>10&&r.height>10&&!b.disabled;});
          var send=vis.filter(function(b){
            var s=((b.getAttribute('aria-label')||'')+' '+(b.title||'')+' '+(b.innerText||'')).toLowerCase();
            return s.includes('send')||s.includes('submit');
          })[0];
          if(!send){
            var els=[].slice.call(document.querySelectorAll('textarea,[contenteditable="true"],[role="textbox"]'));
            var c=els.filter(function(e){var r=e.getBoundingClientRect();return r.width>80;})[0];
            if(c){
              ['keydown','keypress','keyup'].forEach(function(t){
                c.dispatchEvent(new KeyboardEvent(t,{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true}));
              });
              return 'enter';
            }
            return 'no-send';
          }
          send.dispatchEvent(new PointerEvent('pointerdown',{bubbles:true,cancelable:true}));
          send.dispatchEvent(new MouseEvent('mousedown',{bubbles:true,cancelable:true}));
          send.dispatchEvent(new PointerEvent('pointerup',{bubbles:true,cancelable:true}));
          send.dispatchEvent(new MouseEvent('mouseup',{bubbles:true,cancelable:true}));
          send.click();
          return 'clicked';
        })()
        """.trimIndent()
        eval(wv, js) { result ->
            if (result == "no-send") {
                setState(execId, "FAILED:send button not found")
                finish(agentId)
                return@eval
            }
            setState(execId, "SENT_WAITING_REPLY")
            main.postDelayed(
                { pollReply(wv, execId, agentId, convId, msgId, text, tries = 0, last = "", stable = 0) },
                3000,
            )
        }
    }

    private fun pollReply(
        wv: WebView, execId: Int, agentId: String, convId: String, msgId: Int,
        sentText: String, tries: Int, last: String, stable: Int,
    ) {
        val quotedSent = JSONObject.quote(sentText.take(80))
        val js = """
        (function(){
          var sent=$quotedSent;
          var base=window.__musengerBaseline||'';
          var now=document.body?document.body.innerText:'';
          var baseLines={}; base.split('\n').forEach(function(l){baseLines[l.trim()]=1;});
          var stop=[].slice.call(document.querySelectorAll('button')).some(function(b){
            var s=((b.getAttribute('aria-label')||'')+' '+(b.innerText||'')).toLowerCase();
            return s.includes('stop');
          });
          var fresh=now.split('\n').map(function(l){return l.trim();}).filter(function(l){
            return l.length>1 && !baseLines[l] && !sent.includes(l.slice(0,40)) && !l.includes(sent.slice(0,40));
          });
          var ui=/^(send|attach|new chat|search|settings|home|menu|thinking|working|loading|stop|cancel|retry|copy|share|like|dislike)$/i;
          fresh=fresh.filter(function(l){return !ui.test(l);});
          return JSON.stringify({stop:stop,text:fresh.join('\n').slice(0,4000)});
        })()
        """.trimIndent()
        eval(wv, js) { result ->
            val obj = runCatching { JSONObject(result) }.getOrNull()
            val candidate = obj?.optString("text")?.trim() ?: ""
            val streaming = obj?.optBoolean("stop") ?: false
            val newStable = if (candidate.isNotEmpty() && candidate == last) stable + 1 else 0
            when {
                candidate.length >= 2 && newStable >= 2 && !streaming -> {
                    Store.addAgentReply(agentId, convId, msgId, candidate)
                    setState(execId, "REPLIED")
                    finish(agentId)
                }
                tries >= 90 -> {
                    if (candidate.length >= 2) {
                        Store.addAgentReply(agentId, convId, msgId, candidate)
                        setState(execId, "REPLIED")
                    } else {
                        setState(execId, "UNKNOWN:reply timeout, session e check koro")
                    }
                    finish(agentId)
                }
                else -> main.postDelayed(
                    { pollReply(wv, execId, agentId, convId, msgId, sentText, tries + 1, candidate, newStable) },
                    2500,
                )
            }
        }
    }
}
