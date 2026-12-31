package com.tracecraft.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.tracecraft.app.core.navigation.TracecraftApp
import com.tracecraft.app.ui.theme.TracecraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContainer = (application as TracecraftApplication).appContainer

        setContent {
            TracecraftTheme {
                TracecraftApp(appContainer)
            }
        }
    }
}
