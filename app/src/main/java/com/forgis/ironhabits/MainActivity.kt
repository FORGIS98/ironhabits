package com.forgis.ironhabits

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import com.forgis.ironhabits.ui.navigation.IronHabitsApp
import com.forgis.ironhabits.ui.theme.IronhabitsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.statusBarColor = Color(0xFF111317).toArgb()
        window.navigationBarColor = Color(0xFF111317).toArgb()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false
        setContent {
            IronhabitsTheme {
                IronHabitsApp()
            }
        }
    }
}