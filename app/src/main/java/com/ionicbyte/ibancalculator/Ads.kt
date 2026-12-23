package com.ionicbyte.ibancalculator

import android.app.Activity
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.*

class AdSession(private val activity: Activity) {
    private val consent = UserMessagingPlatform.getConsentInformation(activity)
    var ready by mutableStateOf(false)
        private set
    var privacyOptions by mutableStateOf(false)
        private set
    private var generation = 0
    private var ad: InterstitialAd? = null
    private var loading = false
    private var loadedAt = 0L
    private val frequency = InterstitialFrequency()
    private var retryAt = Long.MAX_VALUE
    private var stopped = false
    private val active get() = !stopped && !activity.isDestroyed && !activity.isFinishing

    fun retryIfNeeded() {
        if (!ready && SystemClock.elapsedRealtime() >= retryAt) start()
    }

    fun stop() {
        stopped = true
        generation++
        ready = false
        loading = false
        ad = null
    }

    fun start() {
        stopped = false
        retryAt = Long.MAX_VALUE
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (active) UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { refresh() }
        }, {
            retryAt = SystemClock.elapsedRealtime() + 60_000L
            refresh()
        })
    }

    fun privacy() {
        generation++
        ready = false
        ad = null
        loading = false
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { refresh() }
    }

    private fun refresh() {
        if (!active) return
        privacyOptions = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds()) return
        val current = generation
        MobileAds.initialize(activity.applicationContext) {
            activity.runOnUiThread {
                if (active && current == generation && consent.canRequestAds()) {
                    ready = true
                    preload()
                }
            }
        }
    }

    private fun preload() {
        if (!ready || loading || ad != null || !active || !consent.canRequestAds()) return
        loading = true
        val current = generation
        InterstitialAd.load(activity, activity.getString(R.string.interstitial),
            AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(value: InterstitialAd) {
                    if (current != generation || !active) return
                    loading = false
                    ad = value
                    loadedAt = SystemClock.elapsedRealtime()
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (current == generation) loading = false
                }
            })
    }

    // Only invoked on an explicit restart after a successful IBAN calculation.
    fun restartCalculation() {
        if (!active || !ready || !consent.canRequestAds()) return
        val now = SystemClock.elapsedRealtime()
        if (now - loadedAt >= 55 * 60_000L) ad = null
        if (!frequency.onRestart(now, ad != null)) {
            preload()
            return
        }
        val current = ad ?: return
        ad = null
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = preload()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = preload()
        }
        current.show(activity)
    }
}

@Composable
fun Banner() {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        val width = maxWidth.value.toInt()
        if (width < 320) return@BoxWithConstraints
        key(width) {
            var banner by remember { mutableStateOf<AdView?>(null) }
            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { banner?.pause() }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { banner?.resume() }
            AndroidView(factory = { context ->
                AdView(context).apply {
                    adUnitId = context.getString(R.string.banner)
                    setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, width))
                    banner = this
                    loadAd(AdRequest.Builder().build())
                }
            }, modifier = Modifier.fillMaxWidth(), onRelease = { it.destroy() })
        }
    }
}


