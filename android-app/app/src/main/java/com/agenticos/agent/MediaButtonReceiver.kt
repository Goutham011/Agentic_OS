package com.agenticos.agent

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import com.agenticos.agent.service.AgentForegroundService

/**
 * Handles hardware media-button events while the assistant service is active.
 *
 * Play-style buttons start listening; stop/pause buttons stop listening.
 * The action is forwarded to [AgentForegroundService], which owns the
 * audio pipeline and permission state.
 */
class MediaButtonReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "MediaButtonReceiver"
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_MEDIA_BUTTON) return

        val keyEvent: KeyEvent? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT) as? KeyEvent
            }

        val keycode = keyEvent?.keyCode
        Log.d(TAG, "Media button event: ${keycode?.let { KeyEvent.keyCodeToString(it) } ?: "unknown"}")

        val stopKey =
            keycode == KeyEvent.KEYCODE_MEDIA_STOP ||
                keycode == KeyEvent.KEYCODE_MEDIA_PAUSE
        val serviceIntent = Intent(context, AgentForegroundService::class.java)
        serviceIntent.action =
            if (stopKey) {
                AgentForegroundService.ACTION_STOP_LISTENING
            } else {
                AgentForegroundService.ACTION_START_LISTENING
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
