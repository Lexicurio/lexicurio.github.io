package com.lexicurio.app.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns consent, SDK start-up and the full-screen ad formats.
 * Nothing loads or shows while the player owns Lexicurio Pro.
 *
 * | Format       | Where                                   | Limits                                   |
 * |--------------|-----------------------------------------|------------------------------------------|
 * | Banner       | Under the bottom navigation bar         | Hidden for Pro                           |
 * | Interstitial | After a finished game                   | At most once every 3 minutes             |
 * | Rewarded     | "Watch an ad for a hint", practice only | Pro gets hints free                      |
 * | App open     | Returning to the app                    | Once every 4 hours, never on first launch|
 */
object AdsManager {
    private const val TAG = "Ads"

    var isAdFree by mutableStateOf(false); private set
    var sdkStarted by mutableStateOf(false); private set
    var privacyOptionsRequired by mutableStateOf(false); private set
    var rewardedReady by mutableStateOf(false); private set

    val canShowAds: Boolean get() = sdkStarted && !isAdFree

    private val starting = AtomicBoolean(false)
    private lateinit var consent: ConsentInformation

    private var interstitial: InterstitialAd? = null
    private var lastInterstitial = 0L
    private const val INTERSTITIAL_GAP_MS = 3 * 60 * 1000L

    private var rewarded: RewardedAd? = null

    private var appOpen: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var lastAppOpen = SystemClock.elapsedRealtime() // launch counts as "just shown"
    private var appOpenShowing = false
    private const val FOUR_HOURS_MS = 4 * 3600 * 1000L

    fun setAdFree(value: Boolean, context: Context) {
        isAdFree = value
        if (value) {
            interstitial = null; rewarded = null; appOpen = null; rewardedReady = false
        } else if (sdkStarted) {
            loadAll(context.applicationContext)
        }
    }

    /**
     * 1. Ask for GDPR / US-state consent through Google's UMP form when required.
     * 2. Start the Mobile Ads SDK only if consent allows requesting ads.
     */
    fun startIfAllowed(activity: Activity) {
        if (isAdFree || sdkStarted || !starting.compareAndSet(false, true)) return
        consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    afterConsent(activity)
                }
            },
            { error ->
                Log.w(TAG, "Consent info: ${error.message}")
                afterConsent(activity)
            },
        )
        // Consent from an earlier session may already allow ads.
        if (consent.canRequestAds()) initializeSdk(activity)
    }

    private fun afterConsent(activity: Activity) {
        privacyOptionsRequired =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (consent.canRequestAds()) initializeSdk(activity) else starting.set(false)
    }

    private val sdkInitCalled = AtomicBoolean(false)

    private fun initializeSdk(activity: Activity) {
        if (!sdkInitCalled.compareAndSet(false, true)) return
        val app = activity.applicationContext
        Thread {
            MobileAds.initialize(app) {
                activity.runOnUiThread {
                    sdkStarted = true
                    if (!isAdFree) loadAll(app)
                }
            }
        }.start()
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
        }
    }

    private fun loadAll(context: Context) {
        loadInterstitial(context)
        loadRewarded(context)
        loadAppOpen(context)
    }

    // Interstitial

    private fun loadInterstitial(context: Context) {
        if (isAdFree) return
        InterstitialAd.load(context, AdUnits.interstitial, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            })
    }

    /** Called when a game ends. */
    fun gameFinished(activity: Activity) {
        if (!canShowAds) return
        val ad = interstitial ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastInterstitial < INTERSTITIAL_GAP_MS) return
        lastInterstitial = now
        ad.fullScreenContentCallback = reloadAfter(activity) { interstitial = null; loadInterstitial(it) }
        ad.show(activity)
    }

    // Rewarded

    private fun loadRewarded(context: Context) {
        if (isAdFree) return
        RewardedAd.load(context, AdUnits.rewarded, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewarded = ad; rewardedReady = true }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded failed to load: ${error.message}")
                }
            })
    }

    fun showRewarded(activity: Activity, onReward: () -> Unit) {
        val ad = rewarded ?: return
        ad.fullScreenContentCallback = reloadAfter(activity) { rewarded = null; rewardedReady = false; loadRewarded(it) }
        ad.show(activity) { onReward() }
    }

    // App open

    private fun loadAppOpen(context: Context) {
        if (isAdFree) return
        AppOpenAd.load(context, AdUnits.appOpen, AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpen = ad
                    appOpenLoadedAt = SystemClock.elapsedRealtime()
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "App open failed to load: ${error.message}")
                }
            })
    }

    /** Called when the app returns to the foreground. */
    fun showAppOpenIfAvailable(activity: Activity) {
        if (!canShowAds || appOpenShowing) return
        val ad = appOpen ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - appOpenLoadedAt > FOUR_HOURS_MS) { appOpen = null; loadAppOpen(activity.applicationContext); return }
        if (now - lastAppOpen < FOUR_HOURS_MS) return
        appOpenShowing = true
        lastAppOpen = now
        ad.fullScreenContentCallback = reloadAfter(activity) { appOpenShowing = false; appOpen = null; loadAppOpen(it) }
        ad.show(activity)
    }

    private fun reloadAfter(activity: Activity, reload: (Context) -> Unit) = object : FullScreenContentCallback() {
        private val app = activity.applicationContext
        override fun onAdDismissedFullScreenContent() = reload(app)
        override fun onAdFailedToShowFullScreenContent(error: AdError) {
            Log.w(TAG, "Ad failed to show: ${error.message}")
            reload(app)
        }
    }
}
