package com.jeiel85.retropixelracer.shop

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader
import com.jeiel85.retropixelracer.core.Breaks
import kotlin.concurrent.thread

/**
 * Google's sample ids: they serve test ads only, to anyone, and earn nothing. The game has no AdMob app of its own yet;
 * when it has, its ids go here (and the consent that Europe asks for has to be asked before the first ad: see BACKLOG.md).
 */
private const val ADS_APP = "ca-app-pub-3940256099942544~3347511713"
private const val ADS_BETWEEN = "ca-app-pub-3940256099942544/1033173712"
private const val ADS_REWARD = "ca-app-pub-3940256099942544/5224354917"

/**
 * Google's ads: one that is watched for something (going on with a race, other parts, twice the coins), and a full-screen one between two races now and then. Nothing of it is started while the ads are bought off (`free`).
 * One of each kind is got ready ahead by the library itself (its "preloading"): it gets the next one when one was taken, replaces one before it is too old to be shown, and asks again by itself, after longer and longer waits, when none could be had.
 * All of it runs on the main thread, but for `hasGift`. `tell`, if given, is told what happens ("ads ready", "ads reward loaded", "ads reward earned", "ads between closed", …).
 */
class PlayAds(private val activity: Activity, private val free: () -> Boolean, private val breaks: Breaks, private val tell: ((String) -> Unit)? = null) {
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private var ready = false
    @Volatile private var looked = 0L
    @Volatile private var gift = false
    /** Whether an ad with a reward can be shown. (The game's own thread asks this for every picture it draws; the library is asked once a second.) */
    val hasGift: Boolean get() {
        val now = SystemClock.elapsedRealtime()
        if (now - looked >= 1000) { looked = now; gift = stocks && RewardedAdPreloader.isAdAvailable(ADS_REWARD) }
        return gift
    }

    /** Starts the ads, off the main thread as their maker asks; or stops them, if they have been bought off since. */
    fun start() {
        if (free()) { stop(); return }
        if (!started) {
            started = true
            thread(name = "ads") {
                MobileAds.initialize(activity.applicationContext, InitializationConfig.Builder(ADS_APP).build())
                main.post { ready = true; tell?.invoke("ads ready"); start() }
            }
        }
        if (!ready || stocks) return
        stocks = true
        // (One of each is enough: they are heavy, and shown minutes apart.)
        InterstitialAdPreloader.start(ADS_BETWEEN, PreloadConfiguration(AdRequest.Builder(ADS_BETWEEN).build(), 1), Heard("between", tell))
        RewardedAdPreloader.start(ADS_REWARD, PreloadConfiguration(AdRequest.Builder(ADS_REWARD).build(), 1), Heard("reward", tell))
    }
    private fun stop() {
        if (!stocks) return
        stocks = false; gift = false
        InterstitialAdPreloader.destroy(ADS_BETWEEN); RewardedAdPreloader.destroy(ADS_REWARD); tell?.invoke("ads stopped")
    }
    private companion object {
        /** Whether the library is getting ads ready. (It does so for the whole process: an activity that is made anew finds it at work, and has to be able to stop it.) */
        @Volatile var stocks = false
    }
    /** Passes on how it goes. (The library keeps this for as long as the process lives, so it holds nothing of the activity: `tell` is there in a debug build only.) */
    private class Heard(private val kind: String, private val tell: ((String) -> Unit)?) : PreloadCallback {
        override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) { tell?.invoke("ads $kind loaded") }
        override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) { tell?.invoke("ads $kind none ${adError.code}") }
    }

    fun finished() { breaks.finished(); start() }

    /** Shows the ad with a reward; `then` is told, once it is closed, whether the reward was earned. */
    fun watch(then: (Boolean) -> Unit) {
        val ad = if (stocks) RewardedAdPreloader.pollAd(ADS_REWARD) else null
        looked = 0
        if (ad == null) { then(false); return }
        breaks.shown(SystemClock.elapsedRealtime() / 1000)
        var earned = false; var gone = false
        fun on() { main.post { if (!gone) { gone = true; tell?.invoke("ads reward closed $earned"); then(earned) } } }
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdShowedFullScreenContent() { tell?.invoke("ads reward shown") }
            override fun onAdDismissedFullScreenContent() = on()
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = on()
        }
        ad.show(activity, OnUserEarnedRewardListener { main.post { earned = true; tell?.invoke("ads reward earned") } })
    }

    /** Between two races: shows a full-screen ad if one is due and ready, and calls `then` when it is closed (at once if none is shown). */
    fun between(then: () -> Unit) {
        val now = SystemClock.elapsedRealtime() / 1000
        // (One is taken only to be shown at once: what is taken is gone from the stock.)
        val ad = if (stocks && !free() && breaks.due(now)) InterstitialAdPreloader.pollAd(ADS_BETWEEN) else null
        if (ad == null) { then(); return }
        breaks.shown(now)
        var gone = false
        fun on() { main.post { if (!gone) { gone = true; tell?.invoke("ads between closed"); then() } } }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() { tell?.invoke("ads between shown") }
            override fun onAdDismissedFullScreenContent() = on()
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = on()
        }
        ad.show(activity)
    }
}
