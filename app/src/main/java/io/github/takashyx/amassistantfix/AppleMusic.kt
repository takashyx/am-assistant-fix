package io.github.takashyx.amassistantfix

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent

enum class ForwardResult {
    /** Android accepted the request. Whether playback starts is up to Apple Music. */
    SENT,
    NOT_INSTALLED,

    /** Apple Music is installed but the user has disabled it, which hides its services. */
    DISABLED,

    /** Apple Music is installed but no longer exposes a service that accepts media keys. */
    SERVICE_NOT_FOUND,

    /** Android refused to start the service, for example because of battery restrictions. */
    BLOCKED,
    FAILED,
}

/**
 * Hands media keys to Apple Music.
 *
 * Apple Music accepts MEDIA_BUTTON on its exported playback service but has no broadcast receiver
 * for it. Starting that service with the key is what such a receiver would do, and it also works
 * when Apple Music is not running.
 */
object AppleMusic {
    const val PACKAGE = "com.apple.android.music"

    /** Services that own playback declare one of these, whichever media library they use. */
    private val PLAYBACK_ACTIONS = listOf(
        "android.media.browse.MediaBrowserService",
        "androidx.media3.session.MediaSessionService",
        "androidx.media3.session.MediaLibraryService",
    )

    private fun packageInfo(context: Context): PackageInfo? = try {
        context.packageManager.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** Null when Apple Music is not installed. A disabled app still counts as installed. */
    fun installedVersion(context: Context): String? =
        packageInfo(context)?.let { it.versionName.orEmpty() }

    fun isDisabled(context: Context): Boolean =
        packageInfo(context)?.applicationInfo?.enabled == false

    /**
     * The service to hand keys to. If several accept MEDIA_BUTTON, the playback service is
     * preferred, and otherwise the choice is at least the same on every call.
     */
    fun findKeyService(context: Context): ComponentName? {
        val candidates = openServices(context, Intent.ACTION_MEDIA_BUTTON)
        if (candidates.size <= 1) return candidates.firstOrNull()
        val playback = PLAYBACK_ACTIONS.flatMap { openServices(context, it) }.toSet()
        return candidates.firstOrNull { it in playback } ?: candidates.minBy { it.className }
    }

    /** Apple Music's services for [action] that any app may start. */
    private fun openServices(context: Context, action: String): List<ComponentName> =
        context.packageManager
            .queryIntentServices(Intent(action).setPackage(PACKAGE), PackageManager.ResolveInfoFlags.of(0))
            .map { it.serviceInfo }
            .filter { it.exported && it.permission == null }
            .map { ComponentName(it.packageName, it.name) }

    fun forward(context: Context, keyCode: Int): ForwardResult {
        if (installedVersion(context) == null) return ForwardResult.NOT_INSTALLED
        if (isDisabled(context)) return ForwardResult.DISABLED
        val service = findKeyService(context) ?: return ForwardResult.SERVICE_NOT_FOUND

        val now = SystemClock.uptimeMillis()
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
            .setComponent(service)
            .putExtra(
                Intent.EXTRA_KEY_EVENT,
                KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0),
            )
        return try {
            // The service was found above, so null means Android dropped the request. It does that
            // without an exception when the user has restricted Apple Music's battery usage.
            if (context.startForegroundService(intent) != null) {
                ForwardResult.SENT
            } else {
                ForwardResult.BLOCKED
            }
        } catch (_: ForegroundServiceStartNotAllowedException) {
            ForwardResult.BLOCKED
        } catch (_: IllegalStateException) {
            ForwardResult.FAILED
        } catch (_: SecurityException) {
            ForwardResult.FAILED
        }
    }
}
