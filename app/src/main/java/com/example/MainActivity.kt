package com.example

import android.content.Intent
import android.content.res.Configuration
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
import com.example.data.AppThemeMode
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

        // Sync solid opaque matte system bars & privacy shield with user preferences
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.preferences
                    .map { Pair(it.themeMode, it.screenShieldEnabled) }
                    .distinctUntilChanged()
                    .collect { (themeMode, screenShieldEnabled) ->
                        applyPrivacyScreenShield(screenShieldEnabled)
                        applySystemBarsTheme(themeMode, resources.configuration)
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
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBarsTheme(viewModel.preferences.value.themeMode, newConfig)
    }

    private fun applySystemBarsTheme(themeMode: AppThemeMode, config: Configuration) {
        val systemIsDark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val effectiveDark = themeMode.resolveIsDark(systemIsDark)
        val barStyle = if (effectiveDark) {
            androidx.activity.SystemBarStyle.dark(0xFF000000.toInt())
        } else {
            androidx.activity.SystemBarStyle.light(
                0xFFD6DEE6.toInt(),
                0xFFD6DEE6.toInt()
            )
        }
        runCatching {
            enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        runCatching {
            if (intent.getBooleanExtra(EXTRA_ANSWER_CALL, false)) {
                configureLockscreenVisibility(keepScreenOn = true)
                CallSessionController.setAppInForeground(this, true)
                CallSessionController.answerCall(this, keepPopupIfPopup = false)
            } else if (intent.getBooleanExtra(EXTRA_OPEN_CALL_POPUP, false)) {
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
        const val EXTRA_ANSWER_CALL = "extra_answer_call"
        const val EXTRA_OPEN_RECENTS_TAB = "extra_open_recents_tab"
    }
}
