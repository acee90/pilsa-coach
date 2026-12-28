package com.pilsacoach.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pilsacoach.app.ui.navigation.PilsaNavHost
import com.pilsacoach.app.ui.theme.PilsaCoachTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PilsaCoachTheme {
                PilsaNavHost()
            }
        }
    }
}
