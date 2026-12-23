package com.ionicbyte.ibancalculator

import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

@Composable
fun GuideAd() {
    val context = LocalContext.current
    val unit = androidx.compose.ui.res.stringResource(R.string.native_guide).trim()
    if (unit.isEmpty()) return
    var creative by remember(context, unit) { mutableStateOf<NativeAd?>(null) }
    DisposableEffect(context, unit) {
        var disposed = false
        AdLoader.Builder(context, unit).forNativeAd { ad ->
            if (disposed) ad.destroy() else creative = ad
        }.build().loadAd(AdRequest.Builder().build())
        onDispose {
            disposed = true
            creative?.destroy()
        }
    }
    creative?.let { ad ->
        AndroidView(
            factory = { NativeAdView(it).apply { render(ad) } },
            modifier = Modifier.fillMaxWidth(),
            onRelease = { it.destroy() }
        )
    }
}

private fun NativeAdView.render(ad: NativeAd) {
    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(12), dp(12), dp(12), dp(12))
    }
    addView(content, android.widget.FrameLayout.LayoutParams(-1, -2))
    fun label(value: String, size: Float) = TextView(context).also {
        it.text = value
        it.textSize = size
        it.setTextColor(Color.BLACK)
        it.setPadding(0, dp(4), 0, dp(6))
        content.addView(it)
    }
    label(context.getString(R.string.ad), 13f).setTypeface(null, Typeface.BOLD)
    ad.icon?.drawable?.let { image ->
        iconView = ImageView(context).also {
            it.setImageDrawable(image)
            it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            content.addView(it, dp(48), dp(48))
        }
    }
    headlineView = label(ad.headline.orEmpty(), 19f).apply { setTypeface(null, Typeface.BOLD) }
    ad.advertiser?.let { advertiserView = label(it, 14f) }
    ad.mediaContent?.let { media ->
        mediaView = MediaView(context).also {
            content.addView(it, LinearLayout.LayoutParams.MATCH_PARENT, dp(150))
            it.mediaContent = media
        }
    }
    ad.body?.let { bodyView = label(it, 15f) }
    ad.callToAction?.let { action ->
        callToActionView = label(action, 16f).apply {
            setBackgroundColor(Color.rgb(40, 59, 90))
            setTextColor(Color.WHITE)
            minHeight = dp(48)
            gravity = Gravity.CENTER
        }
    }
    setNativeAd(ad)
}


