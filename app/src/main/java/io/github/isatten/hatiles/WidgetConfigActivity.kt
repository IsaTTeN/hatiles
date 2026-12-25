package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Unless saved, the launcher must discard the widget being added.
        setResult(RESULT_CANCELED, resultOf(id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            AppTheme {
                WidgetEditor(Store.data.value.widgets[id] ?: WidgetConfig()) { config ->
                    Store.update { it.copy(widgets = it.widgets + (id to config)) }
                    Home.scope.launch { Home.refresh() }
                    Sync.schedule(applicationContext)
                    setResult(RESULT_OK, resultOf(id))
                    finish()
                }
            }
        }
    }

    private fun resultOf(id: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

    companion object {
        fun intent(context: Context, widgetId: Int): Intent = Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }
}

private val configSaver = Saver<WidgetConfig, String>({ Json.encodeToString(it) }, { Json.decodeFromString(it) })
private val buttonSaver = Saver<ButtonConfig?, String>({ Json.encodeToString(it) }, { Json.decodeFromString<ButtonConfig?>(it) })

@Composable
private fun WidgetEditor(initial: WidgetConfig, onSave: (WidgetConfig) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var config by rememberSaveable(stateSaver = configSaver) { mutableStateOf(initial) }
    var editing by rememberSaveable(stateSaver = buttonSaver) { mutableStateOf<ButtonConfig?>(null) }
    var entities by remember { mutableStateOf<List<Entity>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        error = null
        try {
            entities = Home.client().entities().sortedBy { it.name.lowercase() }
        } catch (_: AuthException) {
            error = resources.getString(R.string.note_auth)
        } catch (e: IOException) {
            error = resources.getString(R.string.error_connection, e.message ?: e.javaClass.simpleName)
        }
    }

    Scaffold { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ attempt++ }) { Text(stringResource(R.string.retry)) }
                    OutlinedButton({ context.startActivity(Intent(context, MainActivity::class.java)) }) {
                        Text(stringResource(R.string.connection))
                    }
                }
            }
            val button = editing
            if (button == null) {
                Grid(config, onEdit = { editing = it }, onSave = { onSave(config) })
            } else {
                BackHandler { editing = null }
                val index = config.buttons.indexOfFirst { it.id == button.id }
                ButtonEditor(
                    button, entities,
                    onChange = { editing = it },
                    onDone = {
                        val clean = button.copy(name = button.name.trim())
                        config = WidgetConfig(
                            if (index < 0) config.buttons + clean else config.buttons.map { if (it.id == clean.id) clean else it },
                        )
                        editing = null
                    },
                    onCancel = { editing = null },
                )
                if (index >= 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fun move(to: Int) {
                        config = WidgetConfig(config.buttons.toMutableList().apply { add(to, removeAt(index)) })
                    }
                    OutlinedButton({ move(index - 1) }, enabled = index > 0) { Text("←") }
                    OutlinedButton({ move(index + 1) }, enabled = index < config.buttons.lastIndex) { Text("→") }
                    TextButton({
                        config = WidgetConfig(config.buttons.filter { it.id != button.id })
                        editing = null
                    }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun Grid(config: WidgetConfig, onEdit: (ButtonConfig) -> Unit, onSave: () -> Unit) {
    Text(stringResource(R.string.widget_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.widget_help))
    val slots: List<ButtonConfig?> = config.buttons + if (config.buttons.size < MAX_BUTTONS) listOf(null) else emptyList()
    slots.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            row.forEach { button ->
                OutlinedCard(
                    { onEdit(button ?: ButtonConfig(UUID.randomUUID().toString(), "", IconKind.GARAGE, "")) },
                    Modifier.weight(1f),
                ) {
                    Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (button == null) {
                            Text("+", Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.displaySmall)
                            Text(stringResource(R.string.add))
                        } else {
                            Image(painterResource(button.icon.closed), stringResource(button.icon.label), Modifier.size(72.dp))
                            Text(button.name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Button(onSave, Modifier.fillMaxWidth(), enabled = config.buttons.isNotEmpty()) { Text(stringResource(R.string.save_widget)) }
}

@Composable
private fun ButtonEditor(
    button: ButtonConfig, entities: List<Entity>?, onChange: (ButtonConfig) -> Unit, onDone: () -> Unit, onCancel: () -> Unit,
) {
    var picking by remember { mutableStateOf<String?>(null) }
    val scroll = Modifier.horizontalScroll(rememberScrollState())

    Text(stringResource(R.string.icon), style = MaterialTheme.typography.titleMedium)
    Row(scroll, Arrangement.spacedBy(8.dp)) {
        IconKind.entries.forEach { icon ->
            val selected = icon == button.icon
            Card(
                { onChange(button.copy(icon = icon, hold = if (button.entity.isEmpty()) icon.family != Family.POWER else button.hold)) },
                colors = CardDefaults.cardColors(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row {
                        Image(painterResource(icon.closed), null, Modifier.size(56.dp))
                        Image(painterResource(icon.open), null, Modifier.size(56.dp))
                    }
                    Text(stringResource(icon.label))
                }
            }
        }
    }

    EntityField(stringResource(R.string.action_entity), button.entity.ifEmpty { stringResource(R.string.choose) }) { picking = "action" }
    OutlinedTextField(
        button.name, { onChange(button.copy(name = it.take(40))) }, Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.name)) }, singleLine = true,
    )

    val services = servicesOf(button.entity)
    if (services.size > 1) {
        Text(stringResource(R.string.action), style = MaterialTheme.typography.titleMedium)
        val current = button.service?.takeIf { it in services } ?: defaultService(button.icon, button.entity)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            services.forEach { service ->
                FilterChip(service == current, { onChange(button.copy(service = service)) }, { Text(serviceLabel(service)) })
            }
        }
    }

    if (button.entity.isNotEmpty()) {
        EntityField(
            stringResource(R.string.state_entity),
            button.stateEntity ?: stringResource(if (hasOwnState(button.icon, button.entity)) R.string.state_same else R.string.state_none),
        ) { picking = "state" }
        if (button.watched == null) Text(stringResource(R.string.state_none_help), style = MaterialTheme.typography.bodySmall)
        else Toggle(stringResource(R.string.inverted), button.inverted) { onChange(button.copy(inverted = it)) }
    }

    Toggle(stringResource(R.string.hold), button.hold) { onChange(button.copy(hold = it)) }
    if (button.hold) {
        Text(stringResource(R.string.hold_seconds, button.holdMs / 1000f))
        Slider(
            button.holdMs / 500f, { onChange(button.copy(holdMs = it.roundToInt() * 500)) }, valueRange = 1f..10f, steps = 8,
        )
    }

    Toggle(stringResource(R.string.car), button.car) { onChange(button.copy(car = it)) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onDone, enabled = button.entity.isNotEmpty() && button.name.isNotBlank()) { Text(stringResource(R.string.done)) }
        TextButton(onCancel) { Text(stringResource(R.string.cancel)) }
    }

    if (picking != null) {
        val forAction = picking == "action"
        EntityPicker(
            entities?.filter { !forAction || servicesOf(it.id).isNotEmpty() },
            none = if (forAction) null else stringResource(R.string.state_default),
            onDismiss = { picking = null },
        ) { entity ->
            onChange(
                when {
                    !forAction -> button.copy(stateEntity = entity?.id)
                    entity == null -> button
                    else -> button.copy(entity = entity.id, service = null, name = button.name.ifBlank { entity.name.take(40) })
                },
            )
            picking = null
        }
    }
}

@Composable
private fun EntityField(label: String, value: String, onClick: () -> Unit) {
    OutlinedCard(onClick, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun EntityPicker(entities: List<Entity>?, none: String?, onDismiss: () -> Unit, onPick: (Entity?) -> Unit) {
    var query by remember { mutableStateOf("") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        query, { query = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.search)) }, singleLine = true,
                    )
                    TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
                }
                if (entities == null) Text(stringResource(R.string.entities_loading), Modifier.padding(16.dp))
                val words = query.lowercase().split(' ').filter { it.isNotEmpty() }
                val found = entities.orEmpty().filter { e -> words.all { it in e.id.lowercase() || it in e.name.lowercase() } }
                LazyColumn(Modifier.fillMaxSize()) {
                    if (none != null) item { ListItem({ Text(none) }, Modifier.clickable { onPick(null) }) }
                    items(found, key = { it.id }) { entity ->
                        ListItem(
                            { Text(entity.name) }, Modifier.clickable { onPick(entity) },
                            supportingContent = { Text(entity.id) }, trailingContent = { Text(entity.state.take(16)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun serviceLabel(service: String) = stringResource(
    when (service) {
        "turn_on" -> R.string.service_turn_on
        "turn_off" -> R.string.service_turn_off
        "open_cover", "open_valve" -> R.string.service_open
        "close_cover", "close_valve" -> R.string.service_close
        "stop_cover" -> R.string.service_stop
        "lock" -> R.string.service_lock
        "unlock" -> R.string.service_unlock
        "open" -> R.string.service_unlatch
        "press" -> R.string.service_press
        else -> R.string.service_toggle
    },
)
