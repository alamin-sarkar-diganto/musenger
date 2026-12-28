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

    // Hidden engine WebView must not fight the visible one for the session.
    LaunchedEffect(agentId) { ReplyEngine.release(agentId) }

    BackHandler {
        val web = webView
        if (web != null && web.canGoBack()) web.goBack() else Nav.back()
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("${agent.name} group chat", "Ekbar select koro · @${agent.handle}") {}
        Note(
            "Niche ${agent.name} er Muse khula ache. Chat list theke \"group\" namer side chat ta tap kore kholo, " +
                "tarpor niche Save chap dao. Ekbar-i lagbe — pore Musenger nijei oi chat e pathabe, main chat e na.",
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
        Row(
            Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SoftButton("Chat list / Home", Modifier.weight(1f)) {
                loading = true
                webView?.loadUrl(SessionProfile.HOME)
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
