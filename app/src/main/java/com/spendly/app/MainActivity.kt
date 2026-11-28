package com.spendly.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import com.spendly.app.ui.SpendlyRootApp

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as SpendlyApplication).repository

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            SpendlyRootApp(
                repository = repository,
                widthSizeClass = windowSizeClass.widthSizeClass
            )
        }
    }
}
