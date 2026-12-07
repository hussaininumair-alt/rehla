package app.rehla

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.rehla.core.designsystem.RehlaTheme
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.prefs.ThemeMode
import app.rehla.ui.AppViewModel
import app.rehla.ui.LocalApp
import app.rehla.ui.nav.RehlaRoot
import app.rehla.ui.onboarding.OnboardingScreen
import app.rehla.ui.tv.TvRoot
import app.rehla.ui.tv.isTelevision
import androidx.compose.runtime.LaunchedEffect
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val app: AppViewModel by viewModels()
    @Inject lateinit var settingsRepo: SettingsRepository
    private var destination by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Keep the splash until preferences are read, so onboarding never flashes for returning users.
        splash.setKeepOnScreenCondition { app.settings.value == null }
        destination = intent?.getStringExtra(EXTRA_DESTINATION)
        val tv = isTelevision(this)

        setContent {
            val settings by app.settings.collectAsState()
            val s = settings ?: return@setContent
            // TV rooms are usually dim; the TV app always uses the dark theme.
            val theme = if (tv) ThemeMode.Dark else s.theme
            val dark = when (theme) { ThemeMode.System -> isSystemInDarkTheme(); ThemeMode.Dark -> true; ThemeMode.Light -> false }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            val arabicUi = LocalConfiguration.current.locales[0].language == "ar"
            val scope = rememberCoroutineScope()
            RehlaTheme(themeMode = theme, arabicUi = arabicUi) {
                CompositionLocalProvider(LocalApp provides app) {
                    // Surface (not Box) so every Text inherits onBackground as its content colour.
                    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        if (tv) {
                            // Onboarding is phone-shaped (location, notifications); on TV everything it sets is reachable from Settings.
                            LaunchedEffect(Unit) { if (!s.onboardingDone) settingsRepo.setOnboardingDone() }
                            TvRoot()
                        } else if (!s.onboardingDone) {
                            OnboardingScreen(onFinished = { scope.launch { settingsRepo.setOnboardingDone() } })
                        } else {
                            RehlaRoot(destination, onDestinationHandled = { destination = null })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        destination = intent.getStringExtra(EXTRA_DESTINATION)
    }

    companion object {
        const val EXTRA_DESTINATION = "destination"
    }
}
