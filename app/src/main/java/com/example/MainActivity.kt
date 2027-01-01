package com.example

import android.os.Bundle
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.view.WindowCompat
import com.example.di.AppContainer
import com.example.presentation.navigation.WearWiseApp
import com.example.ui.theme.WearWiseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        val startupStartedAt = SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)
        Log.d("Splash", "${System.currentTimeMillis()} MainActivity.onCreate")
        enableEdgeToEdge()

        setContent {
            Log.d("Splash", "${System.currentTimeMillis()} MainActivity.setContent")
            val container by produceState<AppContainer?>(initialValue = null) {
                value = withContext(Dispatchers.Default) { AppContainer(applicationContext) }
                android.util.Log.d(
                    "WearWiseStartup",
                    "AppContainer ready after ${SystemClock.elapsedRealtime() - startupStartedAt} ms"
                )
            }
            if (container == null) {
                WearWiseTheme(
                    darkTheme = isSystemInDarkTheme(),
                    content = { WearWiseApp(container = null) }
                )
            } else {
                val readyContainer = checkNotNull(container)
                val themeMode by readyContainer.themePreferences.themeMode.collectAsState()
                val fontType by readyContainer.themePreferences.fontType.collectAsState()
                val fontSize by readyContainer.themePreferences.fontSize.collectAsState()
                val darkTheme = themeMode.resolvesToDark(isSystemInDarkTheme())
                SideEffect {
                    window.statusBarColor = AndroidColor.TRANSPARENT
                    window.navigationBarColor = AndroidColor.TRANSPARENT
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
                WearWiseTheme(
                    darkTheme = darkTheme,
                    fontType = fontType,
                    fontSize = fontSize,
                    content = { WearWiseApp(container = readyContainer) }
                )
            }
        }
    }
}
