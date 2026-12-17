package com.metrorush.game.ads

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.metrorush.game.R

object AdManager {
    private const val TAG = "AdManager"
    private const val PREFS_ADS = "metro_rush_ads_prefs"
    private const val KEY_LEVELS_SINCE_AD = "levels_since_ad"
    private const val AD_FREQUENCY = 3 // Show ad every 3 levels
    private const val RETRY_DELAY_MS = 30_000L

    // Google's public test interstitial unit. Real ad units intentionally do not
    // fill on emulators/unregistered test devices, so debug builds use this.
    private const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    private var interstitialAd: InterstitialAd? = null
    @Volatile private var isLoading = false
    @Volatile private var isInitialized = false

    private var levelsSinceAd = 0
    private var prefs: SharedPreferences? = null
    private val handler = Handler(Looper.getMainLooper())
    private var retryRunnable: Runnable? = null

    fun init(context: Context) {
        if (isInitialized) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREFS_ADS, Context.MODE_PRIVATE)
        levelsSinceAd = prefs?.getInt(KEY_LEVELS_SINCE_AD, 0) ?: 0

        try {
            isInitialized = true
            MobileAds.initialize(appContext) {
                Log.i(TAG, "MobileAds initialized")
                preloadInterstitial(appContext)
            }
        } catch (e: Exception) {
            isInitialized = false
            Log.e(TAG, "MobileAds initialization failed", e)
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || isLoading) return
        val appContext = context.applicationContext
        isLoading = true
        cancelRetry()

        val adUnitId = if (isDebuggable(appContext)) {
            TEST_INTERSTITIAL_AD_UNIT_ID
        } else {
            appContext.getString(R.string.admob_interstitial_video_ad_unit_id)
        }
        val adRequest = AdRequest.Builder().build()
        Log.i(TAG, "Loading interstitial ad, unit=$adUnitId")

        try {
            InterstitialAd.load(
                appContext,
                adUnitId,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isLoading = false
                        interstitialAd = ad
                        Log.i(TAG, "Interstitial ad loaded")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoading = false
                        interstitialAd = null
                        Log.w(TAG, "Interstitial failed to load: code=${error.code} message=${error.message} domain=${error.domain}")
                        scheduleRetry(appContext)
                    }
                }
            )
        } catch (e: Exception) {
            isLoading = false
            Log.e(TAG, "Interstitial load threw", e)
            scheduleRetry(appContext)
        }
    }

    /**
     * Called whenever a level is cleared.
     * Tracks progress and shows a video ad every 3 levels.
     */
    fun onLevelCleared(activity: Activity, onFinished: () -> Unit = {}) {
        levelsSinceAd++
        prefs?.edit()?.putInt(KEY_LEVELS_SINCE_AD, levelsSinceAd)?.apply()
        Log.i(TAG, "Level cleared: levelsSinceAd=$levelsSinceAd/$AD_FREQUENCY, adReady=${interstitialAd != null}")

        if (levelsSinceAd >= AD_FREQUENCY) {
            showInterstitial(activity) { shown ->
                // Only reset the pacing counter once an ad was actually shown,
                // otherwise the ad is silently skipped until another 5 levels.
                if (shown) {
                    levelsSinceAd = 0
                    prefs?.edit()?.putInt(KEY_LEVELS_SINCE_AD, 0)?.apply()
                }
                onFinished()
            }
        } else {
            onFinished()
        }
    }

    private fun showInterstitial(activity: Activity, onDone: (Boolean) -> Unit) {
        val ad = interstitialAd
        if (ad != null && !activity.isFinishing && !activity.isDestroyed) {
            interstitialAd = null
            var completed = false
            val finish: (Boolean) -> Unit = { shown ->
                if (!completed) {
                    completed = true
                    preloadInterstitial(activity.applicationContext)
                    onDone(shown)
                }
            }
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    finish(true)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.w(TAG, "Interstitial failed to show: code=${adError.code} message=${adError.message}")
                    finish(false)
                }
            }
            try {
                ad.show(activity)
            } catch (e: Exception) {
                Log.e(TAG, "Interstitial show threw", e)
                finish(false)
            }
        } else {
            // Ad not loaded yet; preload for the next attempt and continue.
            preloadInterstitial(activity.applicationContext)
            onDone(false)
        }
    }

    private fun scheduleRetry(appContext: Context) {
        cancelRetry()
        val runnable = Runnable { preloadInterstitial(appContext) }
        retryRunnable = runnable
        handler.postDelayed(runnable, RETRY_DELAY_MS)
    }

    private fun cancelRetry() {
        retryRunnable?.let { handler.removeCallbacks(it) }
        retryRunnable = null
    }

    private fun isDebuggable(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
}
