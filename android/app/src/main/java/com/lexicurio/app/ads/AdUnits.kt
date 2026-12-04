package com.lexicurio.app.ads

import com.lexicurio.app.BuildConfig

/**
 * AdMob ad unit IDs for Lexicurio on Android.
 *
 * Debug builds use Google's public test units so you never click your own live ads,
 * which AdMob treats as invalid traffic. Release builds use the real units.
 *
 * The RELEASE_ values are Google's test units until the Android app and its four
 * units are created in AdMob. Replace them, and admobAppId in app/build.gradle.kts.
 */
object AdUnits {
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"       // adaptive banner
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"

    private const val RELEASE_BANNER = TEST_BANNER
    private const val RELEASE_INTERSTITIAL = TEST_INTERSTITIAL
    private const val RELEASE_REWARDED = TEST_REWARDED
    private const val RELEASE_APP_OPEN = TEST_APP_OPEN

    val banner = if (BuildConfig.DEBUG) TEST_BANNER else RELEASE_BANNER
    val interstitial = if (BuildConfig.DEBUG) TEST_INTERSTITIAL else RELEASE_INTERSTITIAL
    val rewarded = if (BuildConfig.DEBUG) TEST_REWARDED else RELEASE_REWARDED
    val appOpen = if (BuildConfig.DEBUG) TEST_APP_OPEN else RELEASE_APP_OPEN
}
