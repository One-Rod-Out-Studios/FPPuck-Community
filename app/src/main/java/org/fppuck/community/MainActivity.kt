package org.fppuck.community

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import org.fppuck.community.notifications.NotificationNavigation
import org.fppuck.community.data.DeviceFavoritesStore
import org.fppuck.community.data.AccountFavoritesStore
import com.google.firebase.auth.FirebaseAuth
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.fppuck.community.ui.FphlApp
import org.fppuck.community.ui.theme.FPHLTheme
import org.fppuck.community.ui.theme.FppuckAppearance

class MainActivity : ComponentActivity() {

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationNavigation.accept(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationNavigation.accept(intent)
        val settings = getSharedPreferences("fphl_preferences", MODE_PRIVATE)
        val systemBars = WindowCompat.getInsetsController(window, window.decorView)
        setContent {
            LaunchedEffect(Unit) {
                DeviceFavoritesStore.initialize(applicationContext)
                if (BuildConfig.PUSH_ENABLED) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (isActive) {
                        AccountFavoritesStore.syncQuietly(applicationContext)
                        delay(30_000)
                    }
                }
            }
            DisposableEffect(Unit) {
                val auth = if (BuildConfig.PUSH_ENABLED) FirebaseAuth.getInstance() else null
                val listener = FirebaseAuth.AuthStateListener { AccountFavoritesStore.accountChanged(applicationContext) }
                auth?.addAuthStateListener(listener)
                onDispose { auth?.removeAuthStateListener(listener) }
            }
            var appearance by remember {
                val saved = settings.getString("appearance", null)
                mutableStateOf(FppuckAppearance.entries.firstOrNull { it.name == saved } ?: FppuckAppearance.DARK)
            }
            FPHLTheme(appearance) {
                val lightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
                SideEffect {
                    systemBars.isAppearanceLightStatusBars = lightSurface
                    systemBars.isAppearanceLightNavigationBars = lightSurface
                }
                var policy by remember { mutableStateOf<org.fppuck.community.data.VersionPolicy?>(null) }
                var promptDismissed by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { if (org.fppuck.community.data.AppUpdates.enabled) policy = org.fppuck.community.data.AppUpdates.fetch() }
                val update = org.fppuck.community.data.AppUpdates.state(BuildConfig.VERSION_CODE, policy)
                if (update == org.fppuck.community.data.UpdateState.REQUIRED) {
                    org.fppuck.community.ui.components.UpdateRequiredScreen()
                } else {
                    FphlApp(appearance) { mode ->
                        settings.edit().putString("appearance", mode.name).apply()
                        appearance = mode
                    }
                    val latest = policy?.latestVersionCode ?: 0
                    if (update == org.fppuck.community.data.UpdateState.AVAILABLE && !promptDismissed &&
                        org.fppuck.community.data.AppUpdates.shouldPrompt(this@MainActivity, latest)) {
                        org.fppuck.community.ui.components.UpdateAvailableDialog(onLater = {
                            org.fppuck.community.data.AppUpdates.dismiss(this@MainActivity, latest); promptDismissed = true
                        })
                    }
                }
            }
        }
    }
}
