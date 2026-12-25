package io.github.takashyx.amassistantfix

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File
import java.time.Instant
import java.util.TimeZone

/** Render the real screen with sample data, independent of the host's apps and wallpaper. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h1086dp-280dpi", shadows = [ReadmeScreenshotTest.KeyNames::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReadmeScreenshotTest {
    // Robolectric's native key name lookup returns the numeric code instead of the Android label.
    @Implements(KeyEvent::class)
    class KeyNames {
        companion object {
            @Implementation
            @JvmStatic
            fun keyCodeToString(code: Int): String =
                if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) "KEYCODE_MEDIA_PLAY_PAUSE" else code.toString()
        }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark")

    private fun render(theme: String) {
        val originalZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
                val activity = controller.get()
                val status = Status("7.1.0", appleMusicDisabled = false, acceptsKeys = true, soundAssistant = Intent())
                val example = LogEntry(
                    Instant.parse("2026-12-23T15:19:26Z").toEpochMilli(),
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    EventSource.TEST_BUTTON,
                    ForwardResult.SENT,
                )
                File(activity.noBackupFilesDir, "events.log").writeText(example.encode())
                EventLog.load(activity)
                activity.setContent {
                    MaterialTheme(colorScheme = if (theme == "dark") darkColorScheme() else lightColorScheme()) {
                        MainScreen(status, onTest = {}, onClearLog = {})
                    }
                }
                shadowOf(Looper.getMainLooper()).idle()
                val view = activity.findViewById<View>(android.R.id.content)
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                val output = File("build/readme/${BuildConfig.BUILD_TYPE}/${BuildConfig.VERSION_NAME}")
                output.mkdirs()
                output.resolve("screen-$theme.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }
}
