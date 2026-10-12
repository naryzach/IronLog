package com.ryang.ironlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.ui.AppNav
import com.ryang.ironlog.ui.components.LocalPlateColors
import com.ryang.ironlog.ui.theme.IronLogTheme
import com.ryang.ironlog.ui.theme.appearance

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as IronLogApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            CompositionLocalProvider(LocalPlateColors provides settings.plateColors) {
                IronLogTheme(settings.appearance()) { AppNav() }
            }
        }
    }
}
