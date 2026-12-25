package io.github.takashyx.amassistantfix

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.KeyEvent

/** Receives the media key that Sound Assistant routes to its favorite media app. */
class MediaKeyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        // Any app can send to this receiver, and reading a malformed extra throws.
        val event = try {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } catch (_: RuntimeException) {
            null
        } ?: return
        if (!shouldForward(event.action, event.repeatCount, event.keyCode)) return

        val result = AppleMusic.forward(context, event.keyCode)
        EventLog.add(context, event.keyCode, EventSource.MEDIA_KEY, result)
    }

    companion object {
        // Only keys that can start playback. Otherwise Apple Music may never call
        // startForeground() after startForegroundService(), causing an ANR.
        private val FORWARDED_KEYS = setOf(
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK,
        )

        /** One press arrives as DOWN, optional repeats, and UP. Only the first DOWN counts. */
        fun shouldForward(action: Int, repeatCount: Int, keyCode: Int): Boolean =
            action == KeyEvent.ACTION_DOWN && repeatCount == 0 && keyCode in FORWARDED_KEYS
    }
}
