package com.musenger.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser

/**
 * Manual login container: the user signs in themselves inside an isolated
 * WebView profile per agent. Musenger never sees or stores the login code,
 * and never auto-sends. Connected state is marked only by the user.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SessionLoginScreen(agentId: String) {
    val agent = Store.identity(agentId)
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("${agent.name} session", "Manual login · @${agent.handle}") {}
        Note(
            "Email ar code diye tumi nije login koro. Code Musenger dekhbe na, save o korbe na. " +
                "Login sesh hole niche Connected mark koro.",
            Icons.Outlined.VerifiedUser,
        )
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                    webViewClient = WebViewClient()
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                        val profile = ProfileStore.getInstance()
                            .getOrCreateProfile("musenger_$agentId")
                        WebViewCompat.setProfile(this, profile.name)
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    loadUrl("https://auth.muse.ai/")
                    webView = this
                }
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
                    wv.loadUrl("https://auth.muse.ai/")
                }
                Nav.snack("${agent.name} disconnected")
            }
        }
    }
}
