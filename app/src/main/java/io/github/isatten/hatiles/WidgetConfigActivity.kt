package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Screen to set up a widget, opened by the launcher when adding it and from the app afterwards.
 * There is no save button: each change is stored, and seen on the home screen, at once.
 */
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
        Store.update { it.adopt(listOf(id)) }
        if (!Store.data.value.widgets[id]?.buttons.isNullOrEmpty()) setResult(RESULT_OK, resultOf(id))
        setContent {
            AppTheme {
                WidgetEditor(Store.data.value.widgets[id] ?: WidgetConfig(), onChange = { save(id, it) }, onClose = ::finish)
            }
        }
    }

    private fun save(id: Int, config: WidgetConfig) {
        val watched = Store.data.value.watched
        Store.update { it.copy(widgets = it.widgets + (id to config)) }
        if (config.buttons.isNotEmpty()) setResult(RESULT_OK, resultOf(id))
        if (Store.data.value.watched != watched) Home.scope.launch { Home.refresh() }
        Sync.schedule(applicationContext)
    }

    override fun onStop() {
        super.onStop()
        Home.scope.launch(Dispatchers.IO) { Images.clean(applicationContext, Store.data.value) }
    }

    private fun resultOf(id: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

    companion object {
        fun intent(context: Context, widgetId: Int): Intent = Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }
}

private val configSaver = Saver<WidgetConfig, String>({ Json.encodeToString(it) }, { Json.decodeFromString(it) })
private val buttonSaver = Saver<ButtonConfig?, String>({ Json.encodeToString(it) }, { Json.decodeFromString<ButtonConfig?>(it) })

/** Shows the grid of buttons or, while one is being edited, its form. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetEditor(initial: WidgetConfig, onChange: (WidgetConfig) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var config by rememberSaveable(stateSaver = configSaver) { mutableStateOf(initial) }
    var editing by rememberSaveable(stateSaver = buttonSaver) { mutableStateOf<ButtonConfig?>(null) }
    // Decided on opening it, so that the form does not change while a button is being added.
    var isNew by rememberSaveable { mutableStateOf(false) }
    var entities by remember { mutableStateOf<List<Entity>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    fun set(new: WidgetConfig) {
        config = new
        onChange(new)
    }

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

    // There is nothing to confirm, so going back is the only way out.
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(if (editing == null) R.string.widget_title else R.string.button_title)) },
            navigationIcon = {
                IconButton({ if (editing == null) onClose() else editing = null }) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                }
            },
        )
    }) { padding ->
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
                if (config.buttons.isEmpty()) SpareWidgets { set(it) }
                Grid(config, onChange = ::set, onEdit = { button ->
                    isNew = config.buttons.none { it.id == button.id }
                    editing = button
                })
            } else {
                BackHandler { editing = null }
                ButtonEditor(
                    button, isNew, entities,
                    onChange = { changed ->
                        editing = changed
                        // Kept as a draft until it can work; from then on, stored as it is edited.
                        if (changed.isComplete) {
                            set(config.copy(buttons = config.buttons.with(changed.copy(name = changed.name.trim()))))
                        }
                    },
                )
                if (config.buttons.any { it.id == button.id }) DeleteButton(R.string.delete, stringResource(R.string.delete_confirm, button.name)) {
                    editing = null
                    set(config.copy(buttons = config.buttons.filter { it.id != button.id }))
                }
            }
        }
    }
}

/** Deletes something, after asking. */
@Composable
fun DeleteButton(@StringRes label: Int, question: String, onDelete: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    val delete = @Composable { Text(stringResource(label), color = MaterialTheme.colorScheme.error) }
    TextButton({ asking = true }) { delete() }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        confirmButton = { TextButton({ asking = false; onDelete() }) { delete() } },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel)) } },
        text = { Text(question) },
    )
}

/** Widgets of a restored backup that are waiting for a place. */
@Composable
private fun SpareWidgets(onPick: (WidgetConfig) -> Unit) {
    val data by Store.data.collectAsState()
    if (data.spare.isEmpty()) return
    Text(stringResource(R.string.spare_title), style = MaterialTheme.typography.titleMedium)
    data.spare.forEach { widget ->
        OutlinedButton({
            Store.update { it.copy(spare = it.spare - widget) }
            onPick(widget)
        }, Modifier.fillMaxWidth()) {
            Text(widget.name.ifBlank { widget.buttons.joinToString(", ") { it.name } }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Overview of the widget: its name and its buttons, to be opened or dragged around. */
@Composable
private fun Grid(config: WidgetConfig, onChange: (WidgetConfig) -> Unit, onEdit: (ButtonConfig) -> Unit) {
    OutlinedTextField(
        config.name, { onChange(config.copy(name = it.take(40))) }, Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.widget_name)) },
        placeholder = { Text(stringResource(R.string.widget_name_example)) }, singleLine = true,
    )
    Text(stringResource(R.string.widget_help))
    ReorderableGrid(
        config.buttons, onMove = { from, to -> onChange(config.copy(buttons = config.buttons.moved(from, to))) }, onEdit = onEdit,
    )
    // Only the launcher can take the widget itself away, and the question says how.
    if (config != WidgetConfig()) DeleteButton(R.string.empty_widget, stringResource(R.string.empty_widget_confirm)) { onChange(WidgetConfig()) }
}
