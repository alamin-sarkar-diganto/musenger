package com.musenger.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.musenger.app.Nav
import com.musenger.app.data.ReplyEngine
import com.musenger.app.data.SessionProfile
import com.musenger.app.data.Store
import com.musenger.app.ui.components.Note
import com.musenger.app.ui.components.SoftButton
import com.musenger.app.ui.components.TopBar
import kotlinx.coroutines.delay
import org.json.JSONArray

/**
 * Manual login container (v0.2.2 black-blank fix).
 * Concept learned from MusePrime Android session container, own code:
 * entry https://muse.ai/, sanitized real default UA (no fabricated
 * Chrome UA), per-agent MULTI_PROFILE with cookies accepted on that
 * profile's CookieManager, popup windows in same profile, white
 * background + loading state so slow page never looks dead black.
 * Musenger never sees/stores login code, never auto-sends.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SessionLoginScreen(agentId: String) {
    val agent = Store.identity(agentId)
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }

    var container by remember { mutableStateOf<FrameLayout?>(null) }

    // The hidden engine WebView for this agent must not run while logging in.
    LaunchedEffect(agentId) { ReplyEngine.release(agentId) }

    BackHandler {
        val box = container
        val web = webView
        if (box != null && box.childCount > 1) {
            val popup = box.getChildAt(box.childCount - 1) as WebView
            box.removeView(popup)
            popup.destroy()
        } else if (web != null && web.canGoBack()) web.goBack()
        else Nav.back()
    }

    fun configure(wv: WebView, isPopup: Boolean) {
        SessionProfile.apply(wv, agentId, context)
        wv.setBackgroundColor(Color.WHITE)
        wv.settings.apply {
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }
        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!isPopup) { loading = true; currentUrl = url ?: "" }
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                if (!isPopup) { loading = false; loadError = null; currentUrl = url ?: "" }
                if (view != null) SessionProfile.flush(view)
            }
            override fun onReceivedError(
                view: WebView?, request: WebResourceRequest?, error: WebResourceError?,
            ) {
                if (!isPopup && request?.isForMainFrame == true) {
                    loading = false
                    loadError = error?.description?.toString() ?: "Page load failed"
                }
            }
            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url.isNullOrBlank()) return false
                val scheme = Uri.parse(url).scheme?.lowercase()
                if (scheme == "https" || scheme == "http") return false
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
                return true
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?,
            ): Boolean {
                if (resultMsg == null || view == null) return false
                val popup = WebView(view.context)
                popup.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                configure(popup, isPopup = true)
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val box = container ?: return false
                box.addView(popup)
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }
            override fun onCloseWindow(window: WebView?) {
                (window?.parent as? ViewGroup)?.removeView(window)
                window?.destroy()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("${agent.name} session", "Manual login · @${agent.handle}") {}
        Note(
            "Email ar code diye tumi nije login koro. Code Musenger dekhbe na, save o korbe na. " +
                "Login sesh hole niche Connected mark koro.",
            Icons.Outlined.VerifiedUser,
        )
        if (loading && loadError == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                "Login page load hocche… ${currentUrl.take(60)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        loadError?.let { err ->
            Note(
                "Login page load hoy nai: $err. Retry koro, na hole browser e muse.ai khule login kore Connected mark koro.",
                Icons.Outlined.VerifiedUser,
            )
            Row(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SoftButton("Retry", Modifier.weight(1f)) {
                    loadError = null; loading = true; webView?.loadUrl(SessionProfile.HOME)
                }
                SoftButton("Browser e kholo", Modifier.weight(1f)) {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SessionProfile.HOME)))
                }
            }
        }
        if (!SessionProfile.isolated) {
            Note(
                "Ei phone er WebView alada profile support kore na: sob agent EKTAI Muse account e login thakbe. Android System WebView update koro.",
                Icons.Outlined.VerifiedUser,
            )
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                val match = ViewGroup.LayoutParams.MATCH_PARENT
                FrameLayout(ctx).also { box ->
                    val wv = WebView(ctx)
                    configure(wv, isPopup = false)
                    box.addView(wv, FrameLayout.LayoutParams(match, match))
                    wv.loadUrl(SessionProfile.HOME)
                    webView = wv
                    container = box
                }
            },
            onRelease = { box ->
                webView = null
                container = null
                val children = (0 until box.childCount).map { box.getChildAt(it) as WebView }
                box.removeAllViews()
                children.forEach { it.stopLoading(); it.destroy() }
            },
        )
        Row(
            Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SoftButton("Connected mark koro", Modifier.weight(1f)) {
                Store.markLoggedIn(agentId)
                Nav.snack("${agent.name} session connected")
                Nav.back()
            }
            SoftButton("Disconnect", Modifier.weight(1f)) {
                agent.sessionNo?.let { Store.setSession(it, false) }
                ReplyEngine.clearSession(agentId)
                webView?.let { wv ->
                    wv.clearCache(true)
                    loading = true
                    wv.loadUrl(SessionProfile.HOME)
                }
                Nav.snack("${agent.name} disconnected")
            }
        }
    }
}

/**
 * Visible group-chat picker (v0.2.14). The hidden session WebView often never
 * renders the sidebar/chat list, so auto formation cannot find the existing
 * "group" chat. Here the same per-agent session is shown full-size: the user
 * taps their "group" side chat once, then Save captures that chat's URL.
 * After that the engine goes straight to the saved URL, like Mikasa's path.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GroupPickerScreen(agentId: String) {
    val agent = Store.identity(agentId)
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    // v0.2.15: muse.ai home is the MAIN chat; there is no chat-list route.
    // Side chats live at /thread/<id> and their links sit in the (often
    // hidden) sidebar DOM. So scan the DOM for /thread/ links and show them
    // as a native list here; "group" is auto-opened when found.
    var chatLinks by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    // v0.2.16: auto selection OFF (user order). Nothing opens by itself;
    // the user taps a chat in the list, then Save. Scan pauses after a tap
    // so the page/list stay stable while selecting.
    var selectedUrl by remember { mutableStateOf<String?>(null) }
    var scanNote by remember { mutableStateOf("Chat list khujtesi…") }

    // Hidden engine WebView must not fight the visible one for the session.
    LaunchedEffect(agentId) { ReplyEngine.release(agentId) }

    LaunchedEffect(agentId) {
        while (true) {
            delay(2500)
            if (selectedUrl != null) continue
            val wv = webView ?: continue
            wv.evaluateJavascript(SCAN_CHATS_JS) { raw ->
                val text = runCatching { org.json.JSONObject("{\"v\":$raw}").getString("v") }.getOrDefault("")
                val arr = runCatching { JSONArray(text) }.getOrNull() ?: return@evaluateJavascript
                val found = mutableListOf<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("t").ifBlank { "Side chat" }
                    val url = o.optString("u")
                    if (url.isNotBlank() && found.none { it.second == url }) found.add(title to url)
                }
                if (found.isNotEmpty()) {
                    // Stable list: keep existing order, append only new
                    // chats; never reshuffle under the user's finger.
                    val merged = chatLinks + found.filter { f -> chatLinks.none { it.second == f.second } }
                    if (merged != chatLinks) chatLinks = merged
                    scanNote = "${merged.size} ta side chat paisi — nije 'group' chat ta tap koro, tarpor Save dao"
                }
            }
        }
    }

    BackHandler {
        val web = webView
        if (web != null && web.canGoBack()) web.goBack() else Nav.back()
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("${agent.name} group chat", "Ekbar select koro · @${agent.handle}") {}
        Note(
            "Manual selection: niche list theke nije 'group' chat ta tap koro, khulle Save dao. Auto kichu khulbe na. Ekbar-i lagbe.",
            Icons.Outlined.VerifiedUser,
        )
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            currentUrl.take(90).ifBlank { "Load hocche…" },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).also { wv ->
                    SessionProfile.apply(wv, agentId, context)
                    wv.setBackgroundColor(Color.WHITE)
                    wv.settings.apply {
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true; currentUrl = url ?: ""
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false; currentUrl = url ?: view?.url ?: ""
                            if (view != null) SessionProfile.flush(view)
                            // Home = main chat, list hidden in sidebar: open it
                            // so /thread/ links exist for the scan to find.
                            if (view != null && (url == SessionProfile.HOME || url == "https://muse.ai")) {
                                view.postDelayed({ view.evaluateJavascript(OPEN_SIDEBAR_JS, null) }, 1800)
                                view.postDelayed({ view.evaluateJavascript(OPEN_SIDEBAR_JS, null) }, 3800)
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                            if (url.isNullOrBlank()) return false
                            val scheme = Uri.parse(url).scheme?.lowercase()
                            if (scheme == "https" || scheme == "http") {
                                currentUrl = url
                                return false
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                            return true
                        }
                    }
                    wv.loadUrl(ReplyEngine.manualGroupUrl(agentId) ?: SessionProfile.HOME)
                    webView = wv
                }
            },
            onRelease = { wv ->
                webView = null
                wv.stopLoading(); wv.destroy()
            },
        )
        Text(
            scanNote,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (chatLinks.isNotEmpty()) {
            Column(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().heightIn(max = 190.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chatLinks.forEach { (title, url) ->
                    val mark = when {
                        url == selectedUrl -> "✓ "
                        title.trim().equals("group", true) -> "★ "
                        else -> ""
                    }
                    SoftButton(mark + title) {
                        selectedUrl = url
                        loading = true
                        scanNote = "'$title' khultesi… khulle niche Save dao"
                        webView?.loadUrl(url)
                    }
                }
            }
        }
        Row(
            Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SoftButton("Chat list kholo", Modifier.weight(1f)) {
                // No list route exists: home + open the sidebar in-page so
                // /thread/ links render into the DOM for the scan above.
                loading = true
                selectedUrl = null
                scanNote = "Chat list khujtesi…"
                webView?.loadUrl(SessionProfile.HOME)
                webView?.postDelayed({ webView?.evaluateJavascript(OPEN_SIDEBAR_JS, null) }, 2500)
                webView?.postDelayed({ webView?.evaluateJavascript(OPEN_SIDEBAR_JS, null) }, 4500)
            }
            SoftButton(if (saved) "Save hoise ✓" else "Ei chat tai group — Save", Modifier.weight(1f)) {
                val url = webView?.url ?: currentUrl
                val result = ReplyEngine.captureGroupUrl(agentId, url)
                Nav.snack(result)
                if (result.startsWith("Group chat connect")) {
                    saved = true
                    Store.markLoggedIn(agentId)
                    ReplyEngine.prewarm(agentId)
                    Nav.back()
                }
            }
        }
    }
}

/** All /thread/<id> links in the page DOM, shown or hidden in the sidebar. */
private val SCAN_CHATS_JS = """
(function(){
  function norm(s){return (s||'').replace(/\s+/g,' ').trim();}
  var seen={}, out=[];
  [].slice.call(document.querySelectorAll('a[href]')).forEach(function(a){
    var href=a.href||'';
    if(!/muse\.ai\/thread\/[A-Za-z0-9_-]+/.test(href)) return;
    if(/\/thread\/new(\/|$|\?|#)/.test(href)) return;
    var clean=href.split('#')[0].split('?')[0];
    if(seen[clean]) return; seen[clean]=1;
    var raw=(a.innerText||a.textContent||'');
    var first=norm(raw.split('\n').filter(function(l){return norm(l);})[0]||'');
    var title=first||norm(a.getAttribute('aria-label')||a.title||'');
    out.push({t:title.slice(0,60), u:clean});
  });
  return JSON.stringify(out.slice(0,30));
})()
""".trimIndent()

/** Click the hamburger/sidebar toggle so the chat list renders. */
private val OPEN_SIDEBAR_JS = """
(function(){
  function norm(s){return (s||'').replace(/\s+/g,' ').trim();}
  function label(e){return ((e.getAttribute('aria-label')||'')+' '+(e.title||'')+' '+norm(e.innerText||e.textContent||'')).toLowerCase();}
  var els=[].slice.call(document.querySelectorAll('button,[role="button"],a'));
  var t=els.filter(function(b){
    var r=b.getBoundingClientRect();
    return r.width>0&&r.top<220&&/(menu|sidebar|navigation|hamburger|chat list|history|open panel|toggle|chats)/.test(label(b))
      && !/more|options|search|send|attach|settings|new/.test(label(b));
  }).sort(function(a,b){return a.getBoundingClientRect().left-b.getBoundingClientRect().left;})[0];
  if(!t){
    t=els.filter(function(b){
      var r=b.getBoundingClientRect();
      return r.width>0&&r.top<160&&r.left<100&&r.width<84&&r.height<84&&!norm(b.innerText||'');
    })[0];
  }
  if(!t) return 'none';
  ['pointerdown','mousedown','pointerup','mouseup'].forEach(function(x){
    t.dispatchEvent(new MouseEvent(x,{bubbles:true,cancelable:true,view:window}));
  });
  t.click();
  return 'clicked';
})()
""".trimIndent()
