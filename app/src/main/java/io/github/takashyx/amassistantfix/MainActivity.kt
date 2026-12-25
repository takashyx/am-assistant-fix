package io.github.takashyx.amassistantfix

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

private const val SOUND_ASSISTANT = "com.samsung.android.soundassistant"

/** What the screen shows about other apps. Re-read on every resume, as it can change meanwhile. */
internal data class Status(
    val appleMusicVersion: String?,
    val appleMusicDisabled: Boolean,
    val acceptsKeys: Boolean,
    val soundAssistant: Intent?,
) {
    companion object {
        fun read(context: Context) = Status(
            appleMusicVersion = AppleMusic.installedVersion(context),
            appleMusicDisabled = AppleMusic.isDisabled(context),
            acceptsKeys = AppleMusic.findKeyService(context) != null,
            soundAssistant = context.packageManager.getLaunchIntentForPackage(SOUND_ASSISTANT),
        )
    }
}

class MainActivity : ComponentActivity() {
    private var status by mutableStateOf<Status?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors =
                if (isSystemInDarkTheme()) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
            MaterialTheme(colorScheme = colors) {
                status?.let { MainScreen(it, onTest = ::sendTestKey, onClearLog = { EventLog.clear(this) }) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        status = Status.read(this)
        EventLog.load(this)
    }

    private fun sendTestKey() {
        val key = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        EventLog.add(this, key, EventSource.TEST_BUTTON, AppleMusic.forward(this, key))
    }
}

@Composable
internal fun MainScreen(status: Status, onTest: () -> Unit, onClearLog: () -> Unit) {
    val context = LocalContext.current
    Scaffold { insets ->
        LazyColumn(
            modifier = Modifier.padding(insets),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            item {
                Section(R.string.status_title) {
                    Text(
                        when {
                            status.appleMusicVersion == null -> stringResource(R.string.status_not_installed)
                            status.appleMusicDisabled -> stringResource(R.string.status_disabled)
                            status.acceptsKeys -> stringResource(R.string.status_ready, status.appleMusicVersion)
                            else -> stringResource(R.string.status_no_service, status.appleMusicVersion)
                        },
                    )
                }
            }
            item {
                Section(R.string.setup_title) {
                    Text(stringResource(R.string.setup_step_1))
                    Text(stringResource(R.string.setup_step_2))
                    Text(stringResource(R.string.setup_step_3))
                    Text(
                        stringResource(R.string.setup_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (status.soundAssistant != null) {
                        OutlinedButton(onClick = { context.startActivity(status.soundAssistant) }) {
                            Text(stringResource(R.string.setup_open))
                        }
                    } else {
                        Text(stringResource(R.string.setup_missing), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                Section(R.string.test_title) {
                    Text(stringResource(R.string.test_body))
                    Button(onClick = onTest, enabled = status.acceptsKeys) {
                        Text(stringResource(R.string.test_button))
                    }
                }
            }
            item {
                Section(R.string.about_title) {
                    Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
                    Text(stringResource(R.string.about_open_source))
                    Text(stringResource(R.string.about_updates))
                    OutlinedButton(onClick = { openProjectPage(context) }) {
                        Text(stringResource(R.string.about_open))
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle(R.string.log_title)
                    if (EventLog.entries.isNotEmpty()) {
                        TextButton(onClick = onClearLog) { Text(stringResource(R.string.log_clear)) }
                    }
                }
            }
            if (EventLog.entries.isEmpty()) {
                item { Text(stringResource(R.string.log_empty)) }
            } else {
                items(EventLog.entries) { LogRow(it) }
            }
        }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun LogRow(entry: LogEntry) {
    val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(entry.timeMillis))
    val key = KeyEvent.keyCodeToString(entry.keyCode).removePrefix("KEYCODE_").removePrefix("MEDIA_")
    val source = when (entry.source) {
        EventSource.MEDIA_KEY -> R.string.log_source_key
        EventSource.TEST_BUTTON -> R.string.log_source_test
    }
    val result = when (entry.result) {
        ForwardResult.SENT -> R.string.result_sent
        ForwardResult.NOT_INSTALLED -> R.string.result_not_installed
        ForwardResult.DISABLED -> R.string.result_disabled
        ForwardResult.SERVICE_NOT_FOUND -> R.string.result_service_not_found
        ForwardResult.BLOCKED -> R.string.result_blocked
        ForwardResult.FAILED -> R.string.result_failed
    }
    Column {
        Text("$key · ${stringResource(source)}", style = MaterialTheme.typography.bodyLarge)
        Text(
            "$time · ${stringResource(result)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
