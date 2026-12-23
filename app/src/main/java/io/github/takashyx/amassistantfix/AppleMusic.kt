package io.github.takashyx.amassistantfix

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent

enum class ForwardResult {
    /** Android accepted the request. Whether playback starts is up to Apple Music. */
    SENT,
    NOT_INSTALLED,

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

    fun installedVersion(context: Context): String? = try {
        context.packageManager
            .getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
            .versionName
            .orEmpty()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    fun findKeyService(context: Context): ComponentName? {
        val query = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(PACKAGE)
        return context.packageManager
            .queryIntentServices(query, PackageManager.ResolveInfoFlags.of(0))
            .map { it.serviceInfo }
            .firstOrNull { it.exported && it.permission == null }
            ?.let { ComponentName(it.packageName, it.name) }
    }

    fun forward(context: Context, keyCode: Int): ForwardResult {
        if (installedVersion(context) == null) return ForwardResult.NOT_INSTALLED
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
