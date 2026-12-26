package it.nutrisearch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.nutrisearch.app.data.AppViewModel
import it.nutrisearch.app.data.ThemeMode
import it.nutrisearch.app.ui.NutriApp
import it.nutrisearch.app.ui.theme.NutriTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mode by vm.theme.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            NutriTheme(dark = dark) { NutriApp(vm, dark) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }
}
