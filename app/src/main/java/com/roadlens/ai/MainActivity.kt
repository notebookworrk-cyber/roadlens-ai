package com.roadlens.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.roadlens.ai.ui.navigation.RoadLensNavHost
import com.roadlens.ai.ui.theme.RoadLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoadLensTheme {
                RoadLensNavHost()
            }
        }
    }
}
