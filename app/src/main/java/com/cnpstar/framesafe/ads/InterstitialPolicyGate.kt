package com.cnpstar.framesafe.ads

/**
 * Pure policy gate enforcing interstitial session cap and minimum cooldown.
 * Default rules: at most 1 interstitial per session, minimum 2-minute cooldown,
 * and zero preloading once the session cap is reached (no silent ad probes).
 */
class InterstitialPolicyGate(
    private val maxPerSession: Int = DEFAULT_MAX_PER_SESSION,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
) {
    private var shownCount: Int = 0
    private var lastShownElapsedMs: Long? = null

    fun currentShownCount(): Int = shownCount

    fun canPreload(): Boolean = shownCount < maxPerSession

    fun canShow(
        canRequestAds: Boolean,
        isAdReady: Boolean,
        nowElapsedMs: Long,
    ): Boolean {
        if (!canRequestAds || !isAdReady) return false
        if (shownCount >= maxPerSession) return false
        val previous = lastShownElapsedMs ?: return true
        return (nowElapsedMs - previous) >= cooldownMs
    }

    fun recordShown(nowElapsedMs: Long) {
        shownCount += 1
        lastShownElapsedMs = nowElapsedMs
    }

    companion object {
        const val DEFAULT_MAX_PER_SESSION = 1
        const val DEFAULT_COOLDOWN_MS = 120_000L
    }
}
