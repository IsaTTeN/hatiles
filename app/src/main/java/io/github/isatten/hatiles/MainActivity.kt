package io.github.isatten.hatiles

import android.Manifest
import android.app.LocaleManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Main screen: connection, widgets, settings and version. */
class MainActivity : ComponentActivity() {
    private var widgetIds by mutableStateOf(emptyList<Int>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Main(widgetIds, onRestored = ::applyBackup) } }
    }

    /** Starts the screen over, so that its fields show what the backup brought. */
    private fun applyBackup() {
        LiveService.sync(this)
        Home.scope.launch { Home.refresh() }
        recreate()
    }

    override fun onResume() {
        super.onResume()
        widgetIds = AppWidgetManager.getInstance(this).getAppWidgetIds(ComponentName(this, ButtonsReceiver::class.java)).toList()
        Store.update { it.adopt(widgetIds) }
        LiveService.sync(this)
        Home.scope.launch { Home.refresh() }
    }
}

@Composable
private fun Main(widgetIds: List<Int>, onRestored: () -> Unit) {
    Scaffold { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            ConnectionCard()
            WidgetsCard(widgetIds)
            TextSizeCard()
            LiveCard()
            ArrivalCard()
            if (Build.VERSION.SDK_INT >= 33) LanguageCard()
            BackupCard(widgetIds, onRestored)
            AboutCard()
        }
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ConnectionCard() {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val saved = remember { Store.data.value }
    // Keyed by the stored value: what was typed must not outlive a restored backup.
    var local by rememberSaveable(key = "local ${saved.localUrl}") { mutableStateOf(saved.localUrl) }
    var external by rememberSaveable(key = "external ${saved.externalUrl}") { mutableStateOf(saved.externalUrl) }
    // Not saveable: that would write the token unencrypted to the saved instance state.
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    fun save() {
        val localUrl = HaClient.normalizeUrl(local)
        val externalUrl = HaClient.normalizeUrl(external)
        // Header values can't hold spaces or line breaks, which a paste often adds.
        val newToken = token.filterNot { it.isWhitespace() }.ifEmpty { Store.data.value.token }
        if (localUrl == null || externalUrl == null || (localUrl + externalUrl).isEmpty()) {
            message = resources.getString(R.string.error_url)
            return
        }
        if (newToken.isEmpty() || newToken.any { it.code !in 33..126 }) {
            message = resources.getString(R.string.error_token)
            return
        }
        Store.update { it.copy(localUrl = localUrl, externalUrl = externalUrl, token = newToken, authFailed = false) }
        local = localUrl
        external = externalUrl
        token = ""
        busy = true
        scope.launch {
            message = try {
                val base = Home.client().states(emptyList()).first
                resources.getString(R.string.connected_through, base)
            } catch (_: AuthException) {
                resources.getString(R.string.note_auth)
            } catch (e: IOException) {
                resources.getString(R.string.error_connection, e.message ?: e.javaClass.simpleName)
            }
            busy = false
            LiveService.sync(context)
            Home.refresh()
        }
    }

    Section(stringResource(R.string.connection)) {
        val uri = KeyboardOptions(keyboardType = KeyboardType.Uri)
        OutlinedTextField(
            local, { local = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.local_url)) },
            placeholder = { Text("http://homeassistant.local:8123") }, singleLine = true, keyboardOptions = uri,
        )
        OutlinedTextField(
            external, { external = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.external_url)) },
            placeholder = { Text("https://…") }, singleLine = true, keyboardOptions = uri,
        )
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.token)) },
            supportingText = {
                Text(stringResource(if (Store.data.collectAsState().value.token.isEmpty()) R.string.token_help else R.string.token_saved))
            },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Text(stringResource(R.string.local_url_warning), style = MaterialTheme.typography.bodySmall)
        val stored by Store.data.collectAsState()
        if (local != stored.localUrl || external != stored.externalUrl || token.isNotEmpty()) {
            Text(stringResource(R.string.unsaved), color = MaterialTheme.colorScheme.error)
        }
        Button(::save, enabled = !busy) { Text(stringResource(R.string.save_and_test)) }
        message?.let { Text(it) }
    }
}

@Composable
private fun WidgetsCard(ids: List<Int>) {
    val context = LocalContext.current
    val data by Store.data.collectAsState()
    Section(stringResource(R.string.widgets)) {
        if (ids.isEmpty()) Text(stringResource(R.string.widgets_none))
        ids.forEachIndexed { index, id ->
            val config = data.widgets[id] ?: WidgetConfig()
            OutlinedCard({ context.startActivity(WidgetConfigActivity.intent(context, id)) }, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        config.name.ifBlank { stringResource(R.string.widget_default_name, index + 1) },
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        config.buttons.joinToString(", ") { it.name }.ifEmpty { stringResource(R.string.widget_unconfigured) },
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        data.spare.forEach { WaitingWidget(it) }
        Button({ requestWidget(context) }, enabled = data.configured) { Text(stringResource(R.string.add_widget)) }
        Text(stringResource(R.string.widget_theme))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetTheme.entries.forEach { theme ->
                FilterChip(theme == data.widgetTheme, { Store.update { it.copy(widgetTheme = theme) } }, { Text(stringResource(theme.label)) })
            }
        }
        Text(stringResource(R.string.transparency, data.transparency))
        Slider(
            data.transparency.toFloat(),
            { value -> Store.update { it.copy(transparency = (value / 5).roundToInt() * 5) } },
            valueRange = 0f..100f, steps = 19,
        )
    }
}

/** Widget of a restored backup that is not on the home screen: only the user can put it there. */
@Composable
private fun WaitingWidget(widget: WidgetConfig) {
    val context = LocalContext.current
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
            val buttons = widget.buttons.joinToString(", ") { it.name }
            Text(widget.name.ifBlank { buttons }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.waiting), style = MaterialTheme.typography.bodySmall)
            Button({
                // The next widget to be placed takes the first one.
                Store.update { it.copy(spare = listOf(widget) + (it.spare - widget)) }
                requestWidget(context)
            }) { Text(stringResource(R.string.place)) }
            DeleteButton(R.string.delete, stringResource(R.string.delete_spare)) { Store.update { it.copy(spare = it.spare - widget) } }
        }
    }
}

private fun requestWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(ComponentName(context, ButtonsReceiver::class.java), null, null)
    }
}

@Composable
private fun LiveCard() {
    val context = LocalContext.current
    val data by Store.data.collectAsState()
    // The service works without it; the notification is just hidden.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Section(stringResource(R.string.live)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.live_help), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(data.live, { on ->
                Store.update { it.copy(live = on) }
                LiveService.sync(context)
                if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
    }
}

@Composable
private fun TextSizeCard() {
    val data by Store.data.collectAsState()
    Section(stringResource(R.string.text_size)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextSize.entries.forEach { size ->
                FilterChip(size == data.textSize, { Store.update { it.copy(textSize = size) } }, { Text(stringResource(size.label)) })
            }
        }
        Text(stringResource(R.string.text_size_help), style = MaterialTheme.typography.bodySmall)
    }
}

/** Android keeps the choice itself, per app, since version 13. */
@RequiresApi(33)
@Composable
private fun LanguageCard() {
    val manager = LocalContext.current.getSystemService(LocaleManager::class.java)
    // Choosing one recreates the activity, so reading it once is enough.
    val current = remember { manager.applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language }
    Section(stringResource(R.string.language)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            listOf(null to stringResource(R.string.language_system), "en" to "English", "es" to "Español").forEach { (tag, name) ->
                FilterChip(
                    current == tag,
                    { manager.applicationLocales = if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag) },
                    { Text(name) },
                )
            }
        }
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val info = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val installed = remember(LocalConfiguration.current) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(info.lastUpdateTime))
    }
    Section(stringResource(R.string.about)) {
        Text(stringResource(R.string.about_version, info.versionName.orEmpty(), info.longVersionCode))
        Text(stringResource(R.string.about_installed, installed), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.about_independent), style = MaterialTheme.typography.bodySmall)
    }
}
