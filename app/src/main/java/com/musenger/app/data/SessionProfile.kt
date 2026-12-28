package com.musenger.app.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/** WebView setup shared by the manual login screen and the reply engine. */
object SessionProfile {
    const val HOME = "https://muse.ai/"

    /** Without MULTI_PROFILE every agent shares one cookie jar, i.e. one account. */
    val isolated: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    private fun name(agentId: String) = "musenger_$agentId"

    /** Must run before the WebView loads anything. */
    fun apply(wv: WebView, agentId: String, context: Context) {
        val cm = if (isolated) {
            ProfileStore.getInstance().getOrCreateProfile(name(agentId))
            WebViewCompat.setProfile(wv, name(agentId))
            WebViewCompat.getProfile(wv).cookieManager
        } else CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(wv, true)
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
            val base = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrElse { userAgentString }
            userAgentString = base.replace("; wv)", ")").replace(Regex("""Version/\d+(?:\.\d+)*\s+"""), "")
        }
    }

    fun flush(wv: WebView) {
        runCatching {
            if (isolated) WebViewCompat.getProfile(wv).cookieManager.flush()
            else CookieManager.getInstance().flush()
        }
    }

    /**
     * Logs the agent out by wiping its data. A profile that has been loaded in this
     * process cannot be deleted (deleteProfile throws), so it is emptied instead.
     */
    fun wipe(agentId: String) {
        runCatching {
            val cm: CookieManager
            val storage: WebStorage
            if (isolated) {
                val p = ProfileStore.getInstance().getOrCreateProfile(name(agentId))
                cm = p.cookieManager
                storage = p.webStorage
            } else {
                cm = CookieManager.getInstance()
                storage = WebStorage.getInstance()
            }
            cm.removeAllCookies(null)
            cm.flush()
            storage.deleteAllData()
        }
    }
}
