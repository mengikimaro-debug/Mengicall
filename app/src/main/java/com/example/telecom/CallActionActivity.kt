package com.example.telecom

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import com.example.MainActivity

/**
 * Lightweight, transparent Activity target for Android CallStyle notification actions (Answer / Decline).
 *
 * Why an Activity target is critical on Android 12–16:
 * - Official Android CallStyle.forIncomingCall expects a user-initiated Activity PendingIntent for Answer.
 * - Immune to Android 10–16 Background Activity Launch (BAL) blocks and OEM background receiver freezes.
 * - Works reliably from Lock Screen, Notification Bar, and Heads-up Pop-up banners.
 * - Immediately answers the call; if the phone is locked or full-screen mode is active, surfaces
 *   MainActivity over the lock screen; if unlocked in pop-up mode, answers in-place and finishes
 *   without pulling the user out of their current app.
 */
class CallActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockscreenAccess()
        handleActionIntent(intent)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleActionIntent(intent)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun configureLockscreenAccess() {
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
        }
    }

    private fun handleActionIntent(intent: Intent?) {
        val appContext = applicationContext
        when (intent?.action) {
            ACTION_ANSWER_CALL -> {
                val forceFullScreen = intent.getBooleanExtra(EXTRA_FORCE_FULLSCREEN, false)
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val isLocked = km?.isKeyguardLocked == true
                val preferPopup = CallSessionController.isPopupPreferredWhenUnlocked()
                val shouldOpenFullScreen = forceFullScreen || isLocked || !preferPopup

                CallSessionController.answerCall(
                    context = appContext,
                    keepPopupIfPopup = !shouldOpenFullScreen
                )

                if (shouldOpenFullScreen) {
                    val openMain = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        putExtra(MainActivity.EXTRA_OPEN_CALL_POPUP, true)
                    }
                    runCatching { startActivity(openMain) }
                }
            }

            ACTION_DECLINE_CALL -> {
                CallSessionController.endOrRejectCall(appContext)
            }
        }
    }

    companion object {
        const val ACTION_ANSWER_CALL = "com.example.mengicall.ACTIVITY_ACTION_ANSWER_CALL"
        const val ACTION_DECLINE_CALL = "com.example.mengicall.ACTIVITY_ACTION_DECLINE_CALL"
        const val EXTRA_FORCE_FULLSCREEN = "extra_force_fullscreen"
    }
}
