package org.cowpedia.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.*
import java.util.Locale
import org.cowpedia.app.data.settings.AppSettings
import org.cowpedia.app.data.settings.Appearance
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.cowpedia.app.feature.farm.FarmViewModel
import org.cowpedia.app.feature.updates.ReleaseUpdates
import org.cowpedia.app.feature.updates.UpdatePrompt
import org.cowpedia.app.navigation.CowPediaApp
import org.cowpedia.app.ui.CowPediaTheme
import org.cowpedia.app.ui.cowPediaColors

class MainActivity : ComponentActivity() {
    private val dependencies get() = (application as CowPedia).dependencies
    private val farm: FarmViewModel by viewModels { dependencies.viewModels }
    override fun attachBaseContext(base: Context) {
        val stored = AppSettings(base).language
        val config = Configuration(base.resources.configuration)
        if (stored != null) config.setLocale(Locale.forLanguageTag(stored))
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onStart() {
        super.onStart()
        ReleaseUpdates.schedule(this)
        lifecycleScope.launch { dependencies.reminderScheduler.refresh() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = dependencies.settings
        setContent {
            var appearance by remember { mutableStateOf(settings.appearance) }
            val dark = when (appearance) {
                Appearance.DARK -> true
                Appearance.LIGHT -> false
                Appearance.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                val background = cowPediaColors(dark).background.toArgb()
                val systemBars = if (dark) SystemBarStyle.dark(background)
                    else SystemBarStyle.light(background, 0xFF18281C.toInt())
                window.setBackgroundDrawable(ColorDrawable(background))
                enableEdgeToEdge(statusBarStyle = systemBars, navigationBarStyle = systemBars)
            }
            CowPediaTheme(dark) {
                UpdatePrompt()
                CowPediaApp(farm, dependencies.viewModels, appearance, settings.language, { value ->
                    settings.appearance = value
                    appearance = value
                }) { language ->
                    settings.language = language
                    recreate()
                }
            }
        }
    }
}
