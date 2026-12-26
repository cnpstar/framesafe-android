package com.cnpstar.framesafe

import android.app.Application
import com.cnpstar.framesafe.ads.AdMobCoordinator

class FrameSafeApplication : Application() {

    // Session-scoped coordinator so interstitial session cap and cooldown survive Activity recreation.
    val adMobCoordinator: AdMobCoordinator by lazy { AdMobCoordinator(this) }
}
