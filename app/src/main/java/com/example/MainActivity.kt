package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seisrttv.ui.ScrttvScreen
import com.example.seisrttv.ui.ScrttvViewModel
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.seisrttv.ui.i18n.stringsFor
import com.example.seisrttv.ui.splash.SplashScreen
import com.example.ui.theme.SeisRttvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ScrttvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Pastikan layar tidak mati selama pemantauan seismik aktif di foreground
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.isDarkTheme) {
                val barStyle = if (uiState.isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            CompositionLocalProvider(LocalAppStrings provides stringsFor(uiState.appLanguage)) {
                SeisRttvTheme(darkTheme = uiState.isDarkTheme) {
                    var showSplash by rememberSaveable { mutableStateOf(true) }

                    Crossfade(
                        targetState = showSplash,
                        label = "splash_screen_transition"
                    ) { isSplash ->
                        if (isSplash) {
                            SplashScreen(
                                onSplashFinished = { showSplash = false }
                            )
                        } else {
                            ScrttvScreen(
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Saat user menekan tombol Home atau aplikasi diminimalkan / ditutup, pastikan masuk mode stop streaming
        // Namun jangan hentikan streaming jika hanya terjadi resize jendela desktop atau rotasi layar
        if (!isChangingConfigurations) {
            viewModel.stopStreaming()
        }
    }
}
