package com.cnpstar.framesafe

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.cnpstar.framesafe.ui.FrameSafeScreen
import com.cnpstar.framesafe.ui.theme.FrameSafeTheme
import com.cnpstar.framesafe.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {

    private val studioViewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val adMobCoordinator = (application as FrameSafeApplication).adMobCoordinator
        // Start Google UMP consent check; MobileAds.initialize is strictly gated behind canRequestAds().
        adMobCoordinator.initializeConsentAndAds(this)

        setContent {
            FrameSafeTheme {
                FrameSafeScreen(
                    activity = this,
                    viewModel = studioViewModel,
                    adCoordinator = adMobCoordinator,
                )
            }
        }
    }
}
