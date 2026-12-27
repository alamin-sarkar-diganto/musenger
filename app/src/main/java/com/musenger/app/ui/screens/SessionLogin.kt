package com.musenger.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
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
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.musenger.app.Nav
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
private fun sanitizeUserAgent(raw: String): String =
    raw.replace("; wv)", ")")
        .replace(Regex("""Version/\d+(?:\.\d+)*\s+"""), "")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SessionLoginScreen(agentId: String) {
    val agent = Store.identity(agentId)
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }

    fun configure(wv: WebView, isPopup: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val profile = ProfileStore.getInstance()
                .getOrCreateProfile("musenger_$agentId")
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
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            val baseUa = runCatching { WebSettings.getDefaultUserAgent(context) }
                .getOrElse { userAgentString }
            userAgentString = sanitizeUserAgent(baseUa)
        }
        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!isPopup) { loading = true; currentUrl = url ?: "" }
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                if (!isPopup) { loading = false; loadError = null; currentUrl = url ?: "" }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) && view != null) {
                    runCatching { WebViewCompat.getProfile(view).cookieManager.flush() }
                } else {
                    CookieManager.getInstance().flush()
                }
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
                val popup = WebView(context)
                popup.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                configure(popup, isPopup = true)
                (view.parent as? ViewGroup)?.addView(popup)
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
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
                    loadError = null; loading = true; webView?.loadUrl("https://muse.ai/")
                }
                SoftButton("Browser e kholo", Modifier.weight(1f)) {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://muse.ai/")))
                }
            }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    configure(this, isPopup = false)
                    loadUrl("https://muse.ai/")
                    webView = this
                }
            },
            onRelease = { wv ->
                webView = null
                wv.stopLoading()
                wv.destroy()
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
                webView?.let { wv ->
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                        ProfileStore.getInstance().deleteProfile("musenger_$agentId")
                    }
                    wv.clearCache(true)
                    loading = true
                    wv.loadUrl("https://muse.ai/")
                }
                Nav.snack("${agent.name} disconnected")
            }
        }
    }
}
