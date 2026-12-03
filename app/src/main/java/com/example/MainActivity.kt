package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.core.CallNotificationManager
import com.example.telecom.CallSessionController
import com.example.ui.MengiCallApp
import com.example.ui.MengiCallViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MengiCallViewModel by viewModels()

    private var initialDialNumber by mutableStateOf<String?>(null)
    private var openRecentsRequestToken by mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        // Ensure FLAG_SECURE is cleared at startup so normal displays and streaming emulators render visibly
        runCatching { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        configureLockscreenVisibility(keepScreenOn = CallSessionController.session.value != null)
        runCatching { CallNotificationManager.ensureChannels(this) }
        handleIncomingIntent(intent)

        // Sync system bar appearance & privacy shield with Android System Theme and user preferences
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.preferences
                    .map { Triple(it.themeMode, it.isDarkMode, it.screenShieldEnabled) }
                    .distinctUntilChanged()
                    .collect { (themeMode, _, screenShieldEnabled) ->
                        applyPrivacyScreenShield(screenShieldEnabled)
                        val systemNightMode =
                            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                                android.content.res.Configuration.UI_MODE_NIGHT_YES
                        val effectiveDark = when (themeMode) {
                            com.example.data.AppThemeMode.SYSTEM -> systemNightMode
                            com.example.data.AppThemeMode.DARK -> true
                            com.example.data.AppThemeMode.LIGHT -> false
                        }
                        val barStyle = if (effectiveDark) {
                            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            androidx.activity.SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                        runCatching {
                            enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                        }
                    }
            }
        }

        // Keep screen awake & above lockscreen automatically whenever a call session is active
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CallSessionController.session.collect { session ->
                    configureLockscreenVisibility(keepScreenOn = session != null)
                }
            }
        }

        setContent {
            MengiCallApp(
                viewModel = viewModel,
                initialDialNumber = initialDialNumber,
                openRecentsRequestToken = openRecentsRequestToken
            )
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { CallSessionController.setAppInForeground(this, true) }
    }

    override fun onResume() {
        super.onResume()
        runCatching { CallSessionController.setAppInForeground(this, true) }
        viewModel.refreshDeviceData()
        viewModel.resumePendingUpdateInstallIfReady()
    }

    override fun onStop() {
        runCatching { CallSessionController.setAppInForeground(this, false) }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        runCatching {
            if (intent.getBooleanExtra(EXTRA_OPEN_CALL_POPUP, false)) {
                configureLockscreenVisibility(keepScreenOn = true)
                CallSessionController.setAppInForeground(this, true)
                CallSessionController.expandToFullScreen(this)
            }
            if (intent.getBooleanExtra(EXTRA_OPEN_RECENTS_TAB, false)) {
                CallNotificationManager.dismissMissedCallNotifications(this)
                openRecentsRequestToken += 1L
                viewModel.refreshDeviceData()
            }
            val data = intent.data
            if (data?.scheme == "tel") {
                val number = data.schemeSpecificPart.orEmpty().trim()
                if (number.isNotBlank()) {
                    initialDialNumber = number
                }
            }
        }
    }

    private fun applyPrivacyScreenShield(enabled: Boolean) {
        runCatching {
            if (enabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    private fun configureLockscreenVisibility(keepScreenOn: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_CALL_POPUP = "extra_open_call_popup"
        const val EXTRA_OPEN_RECENTS_TAB = "extra_open_recents_tab"
    }
}
