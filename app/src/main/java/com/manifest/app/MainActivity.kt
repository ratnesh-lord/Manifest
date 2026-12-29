package com.manifest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.manifest.app.ui.AppNav
import com.manifest.app.ui.AppViewModel
import com.manifest.app.ui.StarField
import com.manifest.app.ui.onboarding.Onboarding
import com.manifest.app.ui.theme.ManifestTheme
import com.manifest.app.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { vm.settings.value == null }
        enableEdgeToEdge()
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            val dark = isDark(s.theme)
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            ManifestTheme(s.theme) {
                val colors = MaterialTheme.colorScheme
                Surface(Modifier.fillMaxSize(), color = colors.background) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(colors.background, colors.primaryContainer.copy(alpha = 0.35f))),
                        ),
                    ) {
                        if (s.appBackground.isNotEmpty()) {
                            AsyncImage(vm.images.file(s.appBackground), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.25f)
                        }
                        if (dark) StarField()
                        Box(Modifier.fillMaxSize().background(Color.Transparent)) {
                            if (s.onboarded) AppNav(vm) else Onboarding(vm)
                        }
                    }
                }
            }
        }
    }
}
