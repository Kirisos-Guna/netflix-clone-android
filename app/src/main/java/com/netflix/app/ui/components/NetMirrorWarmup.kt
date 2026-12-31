package com.netflix.app.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.netflix.app.data.NetMirrorSession
import kotlinx.coroutines.delay

/**
 * Silent NetMirror session refresh: loads the site home in an invisible WebView
 * so the page's own script (Cloudflare clearance + the site's visitor cookie)
 * hands out a fresh `user_token`. That token is what keeps NetMirror from
 * answering streams with its "STOP Abuse" placeholder after a session goes
 * stale or a network gets flagged. Calls [onDone] once the token is in the
 * cookie jar, or after [timeoutMs] at most.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NetMirrorSessionWarmup(timeoutMs: Long = 14_000, onDone: () -> Unit) {
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val until = System.currentTimeMillis() + timeoutMs
        while (!finished && System.currentTimeMillis() < until) {
            val ck = runCatching {
                CookieManager.getInstance().getCookie(NetMirrorSession.SITE_HOME)
            }.getOrNull().orEmpty()
            if (ck.contains("user_token")) break
            delay(400)
        }
        runCatching { CookieManager.getInstance().flush() }
        if (!finished) {
            finished = true
            onDone()
        }
    }
    AndroidView(
        modifier = Modifier.size(1.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                // Software layer at zero alpha: the WebView never paints over the UI.
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                alpha = 0f
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = NetMirrorSession.WEB_UA
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                val self = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(self, true)
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        runCatching { CookieManager.getInstance().flush() }
                    }
                }
                loadUrl(NetMirrorSession.SITE_HOME)
            }
        },
        onRelease = { runCatching { it.stopLoading(); it.destroy() } },
    )
}
