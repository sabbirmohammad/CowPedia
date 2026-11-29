package org.cowpedia.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val farm: FarmViewModel by viewModels()
    override fun attachBaseContext(base: Context) {
        val stored = base.getSharedPreferences("settings", MODE_PRIVATE).getString("language", null)
        val config = Configuration(base.resources.configuration)
        if (stored != null) config.setLocale(Locale.forLanguageTag(stored))
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onStart() {
        super.onStart()
        ReleaseUpdates.schedule(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CowPediaTheme {
                UpdatePrompt()
                CowPediaApp(farm) { language ->
                    getSharedPreferences("settings", MODE_PRIVATE).edit().putString("language", language).apply()
                    recreate()
                }
            }
        }
    }
}
