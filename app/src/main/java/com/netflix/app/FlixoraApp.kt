package com.netflix.app

import android.app.Application
import android.webkit.WebView
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.netflix.app.data.AppState
import com.netflix.app.data.AppStore
import com.netflix.app.data.NetMirrorApi
import com.netflix.app.data.NetMirrorSession
import com.netflix.app.data.NfHome
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Repository
import com.netflix.app.prime.data.AppState as PrimeAppState
import okhttp3.OkHttpClient

/**
 * Global Coil loader. NetMirror's image CDN answers 403 to any request that
 * arrives without `Referer: https://net52.cc/`, so the header is injected on
 * every fetch here rather than at each call site.
 */
class FlixoraApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        purgeStaleImageCache()
        AppAnalytics.init(this)
        NetMirrorSession.init(this)
        AppStore.init(this)
        Repository.loadProfiles()
        AppState.restore()
        PrimeAppState.init(this)
        NfHome.init(this)
        OfflineDownloads.init(this)
        // Only debuggable builds expose the hidden player's WebView so its DOM
        // can be inspected over chrome://inspect; installed builds stay sealed.
        val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) WebView.setWebContentsDebuggingEnabled(true)
    }

    /**
     * The poster CDN serves art with `Cache-Control: max-age=604800` (7 days),
     * so when a title's artwork gets refreshed (e.g. Aakasam Lo Oka Tara's hero
     * art changed on Dec 27) Coil kept painting the old bitmap for a week — and
     * the home ambient tint is sampled from that same bitmap, so the top-right
     * glow froze at the old hue. Drop the pre-fix disk cache once on upgrade;
     * future entries use the 6-hour TTL set in [newImageLoader].
     */
    private fun purgeStaleImageCache() {
        val prefs = getSharedPreferences("flixora_app_meta", MODE_PRIVATE)
        if (prefs.getInt("image_cache_gen", 0) >= 2) return
        runCatching { cacheDir.resolve("image_cache").deleteRecursively() }
        prefs.edit().putInt("image_cache_gen", 2).apply()
    }

    override fun newImageLoader(): ImageLoader {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Referer", NetMirrorApi.REFERER)
                        .header("User-Agent", NetMirrorApi.USER_AGENT)
                        .build(),
                )
            }
            .addNetworkInterceptor { chain ->
                val res = chain.proceed(chain.request())
                if (chain.request().url.host.endsWith("imgcdn.kim")) {
                    res.newBuilder()
                        .header("Cache-Control", "public, max-age=21600")
                        .removeHeader("Expires")
                        .build()
                } else res
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(client)
            .crossfade(true)
            .build()
    }
}
