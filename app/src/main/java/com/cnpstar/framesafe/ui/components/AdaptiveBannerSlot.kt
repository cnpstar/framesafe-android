package com.cnpstar.framesafe.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.cnpstar.framesafe.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * Policy-compliant Anchored Adaptive Banner strictly placed at the bottom of the control deck,
 * separated by 12dp spacing and never overlapping the 9:16 preview stage or action buttons.
 * Mounted ONLY after Google UMP consentInfo.canRequestAds() is confirmed true.
 */
@Composable
fun AdaptiveBannerSlot(
    canRequestAds: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!canRequestAds) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_adaptive_banner_slot"),
        contentAlignment = Alignment.Center,
    ) {
        val context = LocalContext.current
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adaptiveSize = remember(context, adWidthDp) {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
        }
        val adView = remember(context, adaptiveSize) {
            AdView(context).apply {
                adUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID
                setAdSize(adaptiveSize)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                loadAd(AdRequest.Builder().build())
            }
        }

        LifecycleResumeEffect(adView) {
            adView.resume()
            onPauseOrDispose {
                adView.pause()
            }
        }

        DisposableEffect(adView) {
            onDispose {
                adView.destroy()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = adaptiveSize.height.dp),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
