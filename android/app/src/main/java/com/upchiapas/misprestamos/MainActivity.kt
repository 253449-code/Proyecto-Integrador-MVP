package com.upchiapas.misprestamos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.upchiapas.misprestamos.core.navigation.MainAppScreen
import com.upchiapas.misprestamos.ui.theme.MisPrestamosTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MisPrestamosTheme {
                MainAppScreen()
            }
        }
    }
}
