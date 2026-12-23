package io.github.takashyx.amassistantfix

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

const val PROJECT_URL = "https://github.com/takashyx/am-assistant-fix"

/** Opens the project page in the user's browser. This app itself never uses the network. */
fun openProjectPage(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, PROJECT_URL.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser: show the address, so that it can be opened on another device.
        Toast.makeText(context, PROJECT_URL, Toast.LENGTH_LONG).show()
    }
}
