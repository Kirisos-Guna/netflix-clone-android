package com.netflix.app

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Minimal, measurement-only Google Analytics (GA4 via Firebase Analytics).
 *
 * Purpose: count **how many people use the app** (Active users DAU/MAU, New users,
 * Realtime users in the Firebase Console dashboard) — nothing else.
 *
 * What runs:
 *  - Firebase's built-in anonymous install/session counting (`first_open`, session
 *    start) backed by a random app-instance ID generated locally by the SDK.
 *
 * What is explicitly blocked:
 *  - Advertising ID (`AD_ID` permission removed and `ads-identifier` excluded,
 *    `google_analytics_adid_collection_enabled = false`).
 *  - Ad storage / ad user data / ad personalization via Consent Mode v2 (`DENIED`).
 *  - Privacy Sandbox AdServices libraries excluded from the build.
 *  - Automatic screen-view reporting disabled (`google_analytics_automatic_screen_reporting_enabled = false`).
 *  - Zero user profiling calls (`setUserId` / `setUserProperty` never called) and no
 *    screen/content logging — titles watched, searches, profile names and downloads
 *    are never sent. The single `app_open` event carries no parameters.
 *
 * The SDK only connects to a backend once `app/google-services.json` (from the
 * operator's own Firebase project) is added and the `google-services` Gradle plugin
 * runs. Until then [init] exits immediately and nothing is sent anywhere.
 */
object AppAnalytics {
    private const val TAG = "AppAnalytics"

    fun init(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            Log.i(TAG, "Firebase config not present (app/google-services.json) — analytics inactive.")
            return
        }
        try {
            val analytics = FirebaseAnalytics.getInstance(context)
            // Consent Mode v2: analytics measurement on, every advertising signal off.
            analytics.setConsent(
                mapOf(
                    FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE to FirebaseAnalytics.ConsentStatus.GRANTED,
                    FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED,
                ),
            )
            analytics.setAnalyticsCollectionEnabled(true)
            // Automatic screen reporting is off, which also suppresses automatic session_start
            // logging on Android. GA4 counts an "Active user" from any recorded event, so log one
            // bare `app_open` per app process start — zero params, no screen/title/user data.
            analytics.logEvent("app_open", null)
            Log.i(TAG, "Active-user analytics active (ad tracking off).")
        } catch (t: Throwable) {
            Log.w(TAG, "Analytics init skipped: ${t.message}")
        }
    }
}
