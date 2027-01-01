package com.jodmdia.bowlsmeasure.core.ads

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.collectAsState
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

/**
 * A banner in a space whose height never changes, with a gap above it. The space exists from the first
 * frame, also while nothing is loaded, so content cannot jump under a thumb.
 *
 * @param visible false while a dialog is open or outdoor mode is on. The space closes then.
 */
@Composable
fun AdBanner(placement: AdPlacement, modifier: Modifier = Modifier, visible: Boolean = true) {
    val ads = LocalAds.current as? AdMobManager ?: return
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (!visible || keyboardOpen || LocalInspectionMode.current) return
    val state by ads.state.collectAsState()
    val context = LocalContext.current
    val area = stringResource(R.string.ads_area)
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = AdPolicy.BANNER_GAP_DP.dp).semantics { contentDescription = area }) {
        val width = maxWidth.value.toInt()
        // The newer "large" size may take a fifth of the screen, which is too much beside a scorecard.
        @Suppress("DEPRECATION")
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
        Box(Modifier.fillMaxWidth().height(size.height.coerceAtLeast(50).dp), contentAlignment = Alignment.Center) {
            if (state.ready) {
                val view = remember(size) { bannerView(context, ads, size, placement) }
                DisposableEffect(view) { onDispose { view.destroy() } }
                AndroidView({ view })
            }
        }
    }
}

private fun bannerView(context: Context, ads: AdMobManager, size: AdSize, placement: AdPlacement) = AdView(context).apply {
    loadAd(
        BannerAdRequest.Builder(ads.ids.banner, size).build(),
        object : AdLoadCallback<BannerAd> {
            override fun onAdLoaded(ad: BannerAd) {
                ad.adEventCallback = object : BannerAdEventCallback {
                    override fun onAdImpression() = ads.onMain { ads.events.onImpression(AdFormat.BANNER, placement) }
                }
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.i("AdBanner", adError.message)
            }
        },
    )
}

/**
 * One native ad for a list. It sits in a box with an "Ad" label and a border, unlike the plain rows
 * around it. Nothing is drawn until an ad is there.
 */
@Composable
fun NativeAdRow(placement: AdPlacement, modifier: Modifier = Modifier) {
    val ads = LocalAds.current as? AdMobManager ?: return
    if (LocalInspectionMode.current) return
    val state by ads.state.collectAsState()
    if (!state.ready) return
    var ad by remember { mutableStateOf<NativeAd?>(null) }
    DisposableEffect(Unit) {
        var gone = false
        NativeAdLoader.load(
            NativeAdRequest.Builder(ads.ids.native, listOf(NativeAd.NativeAdType.NATIVE)).build(),
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) = ads.onMain {
                    if (gone) {
                        nativeAd.destroy()
                    } else {
                        nativeAd.adEventCallback = object : NativeAdEventCallback {
                            override fun onAdImpression() = ads.onMain { ads.events.onImpression(AdFormat.NATIVE, placement) }
                        }
                        ad = nativeAd
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.i("NativeAdRow", adError.message)
                }
            },
        )
        onDispose {
            gone = true
            ad?.destroy()
        }
    }
    val loaded = ad ?: return
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth().padding(vertical = AdPolicy.BANNER_GAP_DP.dp),
        shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLow, border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(Modifier.padding(12.dp)) {
            Surface(color = colors.tertiary, contentColor = colors.onTertiary, shape = MaterialTheme.shapes.extraSmall) {
                Text(stringResource(R.string.ads_label), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
            }
            AndroidView(
                factory = { nativeView(it) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                update = { bind(it, loaded, colors.onSurface.toArgb(), colors.primary.toArgb(), colors.onPrimary.toArgb()) },
            )
        }
    }
}

private fun nativeView(c: Context): NativeAdView {
    val d = c.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()
    val icon = ImageView(c).apply { layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) } }
    val headline = TextView(c).apply { textSize = 17f; typeface = Typeface.DEFAULT_BOLD; maxLines = 2 }
    val body = TextView(c).apply { textSize = 15f; maxLines = 2 }
    val texts = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        addView(headline)
        addView(body)
    }
    val action = Button(c).apply { minHeight = dp(48); isAllCaps = false; textSize = 16f }
    val top = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; addView(icon); addView(texts) }
    return NativeAdView(c).apply {
        addView(
            LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                addView(top)
                addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            },
        )
        headlineView = headline
        bodyView = body
        iconView = icon
        callToActionView = action
    }
}

private fun bind(view: NativeAdView, ad: NativeAd, ink: Int, fill: Int, onFill: Int) {
    fun TextView.show(text: String?) {
        this.text = text
        visibility = if (text.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    (view.headlineView as TextView).apply { show(ad.headline); setTextColor(ink) }
    (view.bodyView as TextView).apply { show(ad.body); setTextColor(ink) }
    (view.callToActionView as Button).apply { show(ad.callToAction); setBackgroundColor(fill); setTextColor(onFill) }
    (view.iconView as ImageView).apply {
        setImageDrawable(ad.icon?.drawable)
        visibility = if (ad.icon == null) android.view.View.GONE else android.view.View.VISIBLE
    }
    view.registerNativeAd(ad, null)
}
