package com.toonmaker.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.toonmaker.core.ui.theme.ToonMakerTheme
import com.toonmaker.studio.navigation.ToonMakerApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ToonMakerTheme {
                ToonMakerApp()
            }
        }
    }
}
