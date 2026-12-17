package com.fitvault.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fitvault.app.ui.navigation.FitVaultRoot
import com.fitvault.app.ui.theme.FitVaultTheme
import com.fitvault.app.worker.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var highlightedOutfitId by mutableStateOf<String?>(null)

    private val startupPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locationGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locationGranted) {
            val app = application as FitVaultApp
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { app.container.weatherRepository.getFreshOrCachedWeather(forceRefresh = true) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        highlightedOutfitId = intent?.getStringExtra(NotificationHelper.EXTRA_OUTFIT_ID)

        val app = application as FitVaultApp
        app.container.analyticsManager.trackAppSessionAsync()
        app.container.proManager.handleDeepLink(intent?.data)
        requestInitialPermissionsOnce()

        setContent {
            val themeMode by app.container.apiKeyStore.themeModeFlow.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            FitVaultTheme(darkTheme = darkTheme) {
                FitVaultRoot(
                    container = app.container,
                    highlightedOutfitId = highlightedOutfitId
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as FitVaultApp).container.proManager.syncProStatusAsync()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as FitVaultApp).container.proManager.handleDeepLink(intent.data)
        highlightedOutfitId = intent.getStringExtra(NotificationHelper.EXTRA_OUTFIT_ID)
    }

    private fun requestInitialPermissionsOnce() {
        val prefs = getSharedPreferences("attire_permissions", MODE_PRIVATE)
        if (prefs.getBoolean("startup_prompted", false)) return

        val required = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        prefs.edit().putBoolean("startup_prompted", true).apply()
        if (required.isNotEmpty()) {
            startupPermissionsLauncher.launch(required.toTypedArray())
        }
    }
}
