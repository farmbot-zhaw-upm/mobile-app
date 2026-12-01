package com.example.farmbot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.farmbot.ui.navigation.FarmBotApp
import com.example.farmbot.ui.theme.FarmBotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FarmBotTheme {
                FarmBotApp()
            }
        }
    }
}
