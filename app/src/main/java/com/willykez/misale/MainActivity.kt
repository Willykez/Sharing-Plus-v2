package com.willykez.misale

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.willykez.misale.ui.navigation.MisaleApp
import com.willykez.misale.ui.theme.MisaleYaWauminiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MisaleYaWauminiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MisaleApp()
                }
            }
        }
    }
}
