package com.musenger.app.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
 * Group-chat picker (v0.3.1): the user browses to the existing "group" side chat
 * and selects it. A slim toolbar sits above the page so it never covers the
 * composer. A chat whose title is not "group" needs an explicit confirm.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GroupPickerScreen(agentId: String) {
    val agent = Store.identity(agentId)
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var wide by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) } // url to title

    // Hidden engine WebView must not fight the visible one for the session.
    LaunchedEffect(agentId) { ReplyEngine.release(agentId) }

    BackHandler {
        val web = webView
        if (web != null && web.canGoBack()) web.goBack() else Nav.back()
    }

    fun handle(result: ReplyEngine.Capture, url: String) {
        when (result) {
            is ReplyEngine.Capture.Saved -> {
                Nav.snack(result.message)
                Store.markLoggedIn(agentId)
                ReplyEngine.prewarm(agentId)
                Nav.back()
            }
            is ReplyEngine.Capture.Rejected -> Nav.snack(result.message)
            is ReplyEngine.Capture.NeedsConfirm -> confirm = url to result.title
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton({ Nav.back() }) { Text("Close") }
            // v0.3.4: force-visible hamburger still rendered invisible on
            // phone, so the picker toolbar gets a native Chats button.
            // User taps it; JS clicks muse.ai's chat-switcher trigger to
            // open the chat list. Selection stays manual: user taps the
            // "group" row, then "Select this chat".
            TextButton({
                webView?.evaluateJavascript(OPEN_CHATS_JS) { result ->
                    if (result == "\"missing\"") {
                        Nav.snack("Chat list button page e pai nai. Reload chapo.")
                    }
                }
            }) { Text("Chats") }
            TextButton({ webView?.loadUrl(SessionProfile.HOME) }) { Text("Home") }
            TextButton({ webView?.let { if (it.canGoBack()) it.goBack() } }) { Text("Back") }
            TextButton({ error = ""; webView?.reload() }) { Text("Reload") }
            TextButton({
                wide = !wide
                webView?.let {
                    // Mobile: respect the page's device-width viewport meta so
                    // muse.ai renders its mobile shell (hamburger + bottom
                    // nav). Wide: same viewport, zoomed out to overview.
                    it.settings.useWideViewPort = true
                    it.settings.loadWithOverviewMode = wide
                    it.reload()
                }
            }) { Text(if (wide) "Mobile view" else "Wide view") }
            TextButton({
                webView?.let { wv ->
                    ReplyEngine.diagnostics(wv) { report ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Musenger diagnostics", report))
                        Nav.snack("Diagnostics copied")
                    }
                }
            }) { Text("Copy diagnostics") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, Modifier.padding(8.dp), color = MaterialTheme.colorScheme.error)
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                WebView(ctx).also { wv ->
                    SessionProfile.apply(wv, agentId, context)
                    wv.setBackgroundColor(Color.WHITE)
                    // Mobile shell fix (v0.3.2): with useWideViewPort=false the
                    // page lays out at device-pixel width (~720) and muse.ai
                    // skips its mobile breakpoint — no hamburger, no bottom
                    // nav, chat list unreachable. Chrome-mobile behaviour is:
                    // honour the device-width viewport meta (CSS width ~360),
                    // no overview zoom-out, default initial scale, 100% text.
                    wv.setInitialScale(0)
                    wv.settings.apply {
                        useWideViewPort = true
                        loadWithOverviewMode = false
                        textZoom = 100
                        // Keep the Mobile token so the server picks the
                        // mobile shell, not a desktop/embedded one.
                        val ua = userAgentString.orEmpty()
                        if (!ua.contains("Mobile")) {
                            userAgentString = ua.replace("Safari/", "Mobile Safari/")
                        }
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    // Drop X-Requested-With (app package id): servers use it
                    // to detect in-app WebViews and may serve a stripped
                    // embedded shell without navigation.
                    runCatching {
                        if (androidx.webkit.WebViewFeature.isFeatureSupported(
                                androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST
                            )
                        ) {
                            androidx.webkit.WebSettingsCompat
                                .setRequestedWithHeaderOriginAllowList(wv.settings, emptySet())
                        }
                    }
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true; error = ""
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            if (view != null) {
                                SessionProfile.flush(view)
                                // If the page ships no/odd viewport meta, force
                                // device-width so mobile media queries (hamburger
                                // + bottom nav) apply, then nudge a resize.
                                if (!wide) view.evaluateJavascript(
                                    "(function(){var m=document.querySelector('meta[name=viewport]');" +
                                        "if(!m){m=document.createElement('meta');m.name='viewport';" +
                                        "(document.head||document.documentElement).appendChild(m);}" +
                                        "var want='width=device-width, initial-scale=1, viewport-fit=cover';" +
                                        "if(m.content!==want){m.content=want;" +
                                        "window.dispatchEvent(new Event('resize'));}})()",
                                    null,
                                )
                                // v0.3.3: diagnostics (viewport 360x630) show the
                                // chat-switcher (hamburger) button exists in DOM at
                                // 12,12 36x36, but it renders invisible in the
                                // WebView, so the user cannot tap it to open the
                                // chat list. NO auto-click: only force the page
                                // chrome visible/tappable; the user taps the
                                // hamburger and the "group" row themselves.
                                view.evaluateJavascript(PICKER_CHROME_JS, null)
                            }
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, err: WebResourceError) {
                            if (request.isForMainFrame) {
                                loading = false; error = "Page load hoy nai. Reload chapo."
                            }
                        }
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val scheme = request.url.scheme?.lowercase()
                            if (scheme == "https" || scheme == "http") return false
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                            return true
                        }
                    }
                    wv.loadUrl(SessionProfile.HOME)
                    webView = wv
                }
            },
            onRelease = { wv ->
                webView = null
                wv.stopLoading(); wv.destroy()
            },
        )
        SoftButton("Select this chat for ${agent.name}", Modifier.fillMaxWidth().padding(8.dp)) {
            webView?.let { wv ->
                val url = wv.url.orEmpty()
                ReplyEngine.pageTitle(wv) { title ->
                    handle(ReplyEngine.captureGroupUrl(agentId, url, title), url)
                }
            }
        }
    }

    confirm?.let { (url, title) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Is this the group chat?") },
            text = { Text("Detected title: \"${title.ifEmpty { "none" }}\". Confirm only if this is the side chat named group, not the main chat.") },
            confirmButton = {
                TextButton({
                    confirm = null
                    handle(ReplyEngine.captureGroupUrl(agentId, url, title, confirmed = true), url)
                }) { Text("Use this chat") }
            },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } },
        )
    }
}

/**
 * Picker-only visibility fix (v0.3.3). Diagnostics proved muse.ai's
 * chat-switcher trigger is in the DOM (12,12, 36x36, viewport 360) but
 * invisible in the WebView screenshot. Force it (and Call/Invite) opaque,
 * high-contrast and tappable. Never clicks anything — manual selection.
 * A light interval re-applies after SPA re-renders.
 */
private const val PICKER_CHROME_JS = """
(function(){
  function fix(){
    var sels=['[data-testid="hatch-chat-switcher-trigger"]',
              'button[aria-label="Call"]',
              'button[aria-label="Invite"]'];
    sels.forEach(function(sel){
      document.querySelectorAll(sel).forEach(function(el){
        el.style.setProperty('opacity','1','important');
        el.style.setProperty('visibility','visible','important');
        el.style.setProperty('display','flex','important');
        el.style.setProperty('background','rgba(58,58,64,0.97)','important');
        el.style.setProperty('color','#ffffff','important');
        el.style.setProperty('border','2px solid #1677FF','important');
        el.style.setProperty('border-radius','999px','important');
        el.style.setProperty('pointer-events','auto','important');
        el.style.setProperty('position','relative','important');
        el.style.setProperty('z-index','2147483647','important');
        el.querySelectorAll('svg,path').forEach(function(n){
          n.style.setProperty('color','#ffffff','important');
          n.style.setProperty('stroke','#ffffff','important');
          n.style.setProperty('opacity','1','important');
        });
        var p=el.parentElement;
        while(p && p!==document.body){
          p.style.setProperty('opacity','1','important');
          p.style.setProperty('visibility','visible','important');
          p=p.parentElement;
        }
      });
    });
  }
  fix();
  if(!window.__musengerChromeFix){
    window.__musengerChromeFix=setInterval(fix,1200);
  }
})()
"""

/**
 * Picker-only (v0.3.4): native toolbar "Chats" button. Runs only when the
 * user taps it. Clicks muse.ai's chat-switcher trigger (proven in DOM at
 * 12,12 by phone diagnostics, but invisible in the WebView) with a real
 * pointer/mouse sequence so React handlers fire, opening the chat list.
 * The user then manually taps the "group" row and "Select this chat".
 */
private const val OPEN_CHATS_JS = """
(function(){
  var el=document.querySelector('[data-testid="hatch-chat-switcher-trigger"]');
  if(!el) return 'missing';
  var r=el.getBoundingClientRect();
  var x=r.left+r.width/2, y=r.top+r.height/2;
  ['pointerdown','mousedown','pointerup','mouseup','click'].forEach(function(t){
    var Ctor=t.indexOf('pointer')===0?PointerEvent:MouseEvent;
    el.dispatchEvent(new Ctor(t,{bubbles:true,cancelable:true,view:window,
      clientX:x,clientY:y,pointerId:1,pointerType:'touch',isPrimary:true}));
  });
  return 'clicked';
})()
"""
