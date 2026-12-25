package io.github.takashyx.amassistantfix

import android.app.Application
import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.BadParcelableException
import android.content.pm.ServiceInfo
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MediaKeyReceiverTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val service = ComponentName(AppleMusic.PACKAGE, "com.example.PlaybackService")

    @Before
    fun setUp() = EventLog.clear(app)

    @Test
    fun `forwards each supported key once, to Apple Music's service`() {
        installAppleMusic()
        val keys = listOf(
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK,
        )
        for (key in keys) {
            press(key)
            val started = shadowOf(app).nextStartedService
            assertEquals(service, started.component)
            assertEquals(Intent.ACTION_MEDIA_BUTTON, started.action)
            val sent = started.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)!!
            assertEquals(key, sent.keyCode)
            assertEquals(KeyEvent.ACTION_DOWN, sent.action)
            assertNull("UP and repeats must not be forwarded", shadowOf(app).nextStartedService)
        }
        assertEquals(keys.reversed(), EventLog.entries.map { it.keyCode })
        assertTrue(EventLog.entries.all { it.result == ForwardResult.SENT })
    }

    @Test
    fun `pause, next and previous never start Apple Music or enter the log`() {
        installAppleMusic()
        val keys = listOf(
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        )
        for (key in keys) {
            press(key)
            assertNull(KeyEvent.keyCodeToString(key), shadowOf(app).nextStartedService)
        }
        assertTrue(EventLog.entries.isEmpty())
    }

    @Test
    fun `ignores other keys, other actions and missing key events`() {
        installAppleMusic()
        press(KeyEvent.KEYCODE_VOLUME_UP)
        MediaKeyReceiver().onReceive(app, Intent(Intent.ACTION_MEDIA_BUTTON))
        MediaKeyReceiver().onReceive(app, keyIntent(KeyEvent.ACTION_DOWN, 0).setAction("other"))
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(EventLog.entries.isEmpty())
    }

    @Test
    fun `ignores a key event that cannot be read`() {
        installAppleMusic()
        val broken = object : Intent(ACTION_MEDIA_BUTTON) {
            override fun <T : Any?> getParcelableExtra(name: String?, clazz: Class<T>): T? =
                throw BadParcelableException("")
        }
        MediaKeyReceiver().onReceive(app, broken)
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(EventLog.entries.isEmpty())
    }

    @Test
    fun `prefers the playback service when several accept keys`() {
        val other = ComponentName(AppleMusic.PACKAGE, "com.example.CastService")
        installAppleMusic()
        addService(other, Intent.ACTION_MEDIA_BUTTON)
        addService(service, "android.media.browse.MediaBrowserService")
        assertEquals(service, AppleMusic.findKeyService(app))
    }

    @Test
    fun `picks the same service every time when none is a playback service`() {
        installAppleMusic()
        addService(ComponentName(AppleMusic.PACKAGE, "com.example.CastService"), Intent.ACTION_MEDIA_BUTTON)
        assertEquals("com.example.CastService", AppleMusic.findKeyService(app)?.className)
    }

    @Test
    fun `reports when Apple Music is disabled`() {
        installAppleMusic(enabled = false)
        assertTrue(AppleMusic.isDisabled(app))
        press(KeyEvent.KEYCODE_MEDIA_PLAY)
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(ForwardResult.DISABLED, EventLog.entries.single().result)
    }

    @Test
    fun `reports when Apple Music is missing`() {
        press(KeyEvent.KEYCODE_MEDIA_PLAY)
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(ForwardResult.NOT_INSTALLED, EventLog.entries.single().result)
    }

    @Test
    fun `reports when Apple Music has no usable service`() {
        installAppleMusic(exported = false)
        press(KeyEvent.KEYCODE_MEDIA_PLAY)
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(ForwardResult.SERVICE_NOT_FOUND, EventLog.entries.single().result)
    }

    @Test
    fun `reports what Android did with the request`() {
        installAppleMusic()
        fun forward(start: () -> ComponentName?) = AppleMusic.forward(
            object : ContextWrapper(app) {
                override fun startForegroundService(service: Intent) = start()
                override fun startService(service: Intent) = error("must start in the foreground")
            },
            KeyEvent.KEYCODE_MEDIA_PLAY,
        )
        assertEquals(ForwardResult.SENT, forward { service })
        assertEquals(ForwardResult.BLOCKED, forward { null })
        assertEquals(ForwardResult.BLOCKED, forward { throw ForegroundServiceStartNotAllowedException("") })
        assertEquals(ForwardResult.FAILED, forward { throw SecurityException() })
    }

    @Test
    fun `log is capped, newest first, and survives a restart`() {
        repeat(EventLog.MAX_ENTRIES + 5) {
            EventLog.add(app, it, EventSource.TEST_BUTTON, ForwardResult.SENT)
        }
        val before = EventLog.entries
        assertEquals(EventLog.MAX_ENTRIES, before.size)
        assertEquals(EventLog.MAX_ENTRIES + 4, before.first().keyCode)

        // A new process starts with empty memory and the file from the previous one.
        val file = File(app.noBackupFilesDir, "events.log")
        val saved = file.readText()
        EventLog.clear(app)
        file.writeText(saved)
        EventLog.load(app)
        assertEquals(before, EventLog.entries)

        // The first key in a new process must not erase the earlier ones.
        EventLog.clear(app)
        file.writeText(saved)
        EventLog.add(app, 1, EventSource.MEDIA_KEY, ForwardResult.SENT)
        assertEquals(before.dropLast(1), EventLog.entries.drop(1))
    }

    private fun press(keyCode: Int) {
        val receiver = MediaKeyReceiver()
        receiver.onReceive(app, keyIntent(KeyEvent.ACTION_DOWN, 0, keyCode))
        receiver.onReceive(app, keyIntent(KeyEvent.ACTION_DOWN, 1, keyCode))
        receiver.onReceive(app, keyIntent(KeyEvent.ACTION_UP, 0, keyCode))
    }

    private fun keyIntent(action: Int, repeat: Int, keyCode: Int = KeyEvent.KEYCODE_MEDIA_PLAY) =
        Intent(Intent.ACTION_MEDIA_BUTTON)
            .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(0, 0, action, keyCode, repeat))

    private fun installAppleMusic(exported: Boolean = true, enabled: Boolean = true) {
        val pm = shadowOf((app as Context).packageManager)
        pm.installPackage(
            PackageInfo().apply {
                packageName = AppleMusic.PACKAGE
                versionName = "1.0"
                applicationInfo = ApplicationInfo().apply {
                    packageName = AppleMusic.PACKAGE
                    this.enabled = enabled
                }
            },
        )
        // Android does not return the services of a disabled app.
        if (enabled) addService(service, Intent.ACTION_MEDIA_BUTTON, exported)
    }

    private fun addService(component: ComponentName, action: String, exported: Boolean = true) {
        val pm = shadowOf((app as Context).packageManager)
        pm.addOrUpdateService(
            ServiceInfo().apply {
                packageName = component.packageName
                name = component.className
                this.exported = exported
            },
        )
        pm.addIntentFilterForService(component, IntentFilter(action))
    }
}
