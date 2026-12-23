package io.github.takashyx.amassistantfix

import android.app.Activity
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProjectPageTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun `opens the project page in a browser`() {
        openProjectPage(activity)

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("https://github.com/takashyx/am-assistant-fix", started.dataString)
    }

    @Test
    fun `shows the address when there is no browser`() {
        shadowOf(activity.application).checkActivities(true)

        openProjectPage(activity)

        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals(PROJECT_URL, ShadowToast.getTextOfLatestToast())
    }
}
