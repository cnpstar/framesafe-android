package com.cnpstar.framesafe.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.cnpstar.framesafe.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

data class AdConsentState(
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val isRewardedReady: Boolean = false,
    val isInterstitialReady: Boolean = false,
)

enum class PrivacyFormOutcome {
    UPDATED,
    UNAVAILABLE,
    ERROR,
}

/**
 * Policy-compliant Google UMP + Google Mobile Ads coordinator.
 *
 * Scoped to Application lifecycle (never retains an Activity reference).
 * Key compliance guarantees:
 * 1. MobileAds.initialize() and all ad preloading start ONLY after the UMP consent flow finishes
 *    and consentInfo.canRequestAds() is confirmed true.
 * 2. Rewarded ads never grant free rewards if unavailable, failed, or dismissed before reward earned.
 * 3. Interstitial ads are never shown on app launch or exit; shown only immediately after PNG save,
 *    preloaded only, max 1 per session and respecting a minimum 2-minute cooldown, before Share UI.
 * 4. Zero silent ad probes: interstitial is never reloaded after the session cap (1) is reached.
 */
class AdMobCoordinator(context: Context) {

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private val interstitialGate = InterstitialPolicyGate()

    private var consentInformation: ConsentInformation? = null

    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false

    private val _state = MutableStateFlow(AdConsentState())
    val state: StateFlow<AdConsentState> = _state.asStateFlow()

    fun initializeConsentAndAds(activity: Activity) {
        if (!isActivityUsable(activity)) return

        val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
        consentInformation = consentInfo

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (!isActivityUsable(activity)) {
                    syncConsentStateAndStartAds(consentInfo)
                    return@requestConsentInfoUpdate
                }
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form warning: ${formError.message}")
                    }
                    syncConsentStateAndStartAds(consentInfo)
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent info update failed: ${requestError.message}")
                // Strictly respect consentInfo.canRequestAds() — never bypass UMP.
                syncConsentStateAndStartAds(consentInfo)
            },
        )
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onFinished: (PrivacyFormOutcome) -> Unit,
    ) {
        val consentInfo = consentInformation ?: UserMessagingPlatform.getConsentInformation(appContext)
        consentInformation = consentInfo

        if (!isActivityUsable(activity)) {
            onFinished(PrivacyFormOutcome.ERROR)
            return
        }

        if (consentInfo.privacyOptionsRequirementStatus != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            onFinished(PrivacyFormOutcome.UNAVAILABLE)
            return
        }

        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "UMP privacy options form error: ${formError.message}")
            }
            syncConsentStateAndStartAds(consentInfo)
            onFinished(if (formError == null) PrivacyFormOutcome.UPDATED else PrivacyFormOutcome.ERROR)
        }
    }

    private fun syncConsentStateAndStartAds(consentInfo: ConsentInformation) {
        val canRequest = consentInfo.canRequestAds()
        val privacyRequired =
            consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

        _state.update {
            it.copy(
                canRequestAds = canRequest,
                isPrivacyOptionsRequired = privacyRequired,
            )
        }

        if (!canRequest) {
            return
        }

        if (isMobileAdsInitialized.compareAndSet(false, true)) {
            MobileAds.initialize(appContext) {
                mainHandler.post {
                    loadRewardedAd()
                    loadInterstitialAdIfEligible()
                }
            }
        } else {
            mainHandler.post {
                loadRewardedAd()
                loadInterstitialAdIfEligible()
            }
        }
    }

    private fun loadRewardedAd() {
        val consentInfo = consentInformation
        if (consentInfo == null || !consentInfo.canRequestAds()) return
        if (rewardedAd != null || isLoadingRewarded) return

        isLoadingRewarded = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            BuildConfig.ADMOB_REWARDED_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingRewarded = false
                    rewardedAd = ad
                    _state.update { it.copy(isRewardedReady = true) }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingRewarded = false
                    rewardedAd = null
                    _state.update { it.copy(isRewardedReady = false) }
                    Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                }
            },
        )
    }

    private fun loadInterstitialAdIfEligible() {
        val consentInfo = consentInformation
        if (consentInfo == null || !consentInfo.canRequestAds()) return
        // Zero silent probes: do not request an interstitial if the session cap has already been reached.
        if (!interstitialGate.canPreload()) return
        if (interstitialAd != null || isLoadingInterstitial) return

        isLoadingInterstitial = true
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoadingInterstitial = false
                    interstitialAd = ad
                    _state.update { it.copy(isInterstitialReady = true) }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingInterstitial = false
                    interstitialAd = null
                    _state.update { it.copy(isInterstitialReady = false) }
                    Log.w(TAG, "Interstitial ad failed to load: ${error.message}")
                }
            },
        )
    }

    /**
     * Opt-in rewarded gate. Strictly refuses to grant any free reward if the ad is not ready,
     * fails to show, or is closed before earning the reward.
     */
    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onNotReady: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
    ) {
        val consentInfo = consentInformation
        if (consentInfo == null || !consentInfo.canRequestAds() || !isActivityUsable(activity)) {
            onNotReady()
            return
        }

        val currentAd = rewardedAd
        if (currentAd == null) {
            onNotReady()
            mainHandler.post { loadRewardedAd() }
            return
        }

        var rewardEarned = false
        rewardedAd = null
        _state.update { it.copy(isRewardedReady = false) }

        currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                mainHandler.post { loadRewardedAd() }
                if (rewardEarned) {
                    onRewardEarned()
                } else {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${adError.message}")
                mainHandler.post { loadRewardedAd() }
                onNotReady()
            }
        }

        currentAd.show(activity) {
            rewardEarned = true
        }
    }

    /**
     * Post-PNG-save interstitial trigger. Called immediately after MediaStore save completes
     * and BEFORE the Share confirmation UI is shown, preventing any tap collision.
     * Enforces: preloaded only, max 1 per session, min 2-minute cooldown.
     */
    fun maybeShowPostSaveInterstitial(
        activity: Activity,
        onFinished: () -> Unit,
    ) {
        val consentInfo = consentInformation
        val canRequest = consentInfo?.canRequestAds() == true
        val nowElapsed = SystemClock.elapsedRealtime()
        val readyAd = interstitialAd

        if (!isActivityUsable(activity) ||
            !interstitialGate.canShow(
                canRequestAds = canRequest,
                isAdReady = readyAd != null,
                nowElapsedMs = nowElapsed,
            ) ||
            readyAd == null
        ) {
            onFinished()
            return
        }

        interstitialAd = null
        _state.update { it.copy(isInterstitialReady = false) }
        interstitialGate.recordShown(nowElapsed)

        readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                onFinished()
            }
        }

        readyAd.show(activity)
    }

    private fun isActivityUsable(activity: Activity): Boolean =
        !activity.isFinishing && !activity.isDestroyed

    companion object {
        private const val TAG = "FrameSafeAds"
    }
}
