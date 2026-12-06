package com.lumicam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.lumicam.ui.app.LumicamApp
import com.lumicam.ui.theme.LumicamColors
import com.lumicam.ui.theme.LumicamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LumicamTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LumicamColors.Background)
                ) {
                    LumicamApp()
                }
            }
        }
    }
}
