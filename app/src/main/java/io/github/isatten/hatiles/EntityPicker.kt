package io.github.isatten.hatiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Full-screen list to search an entity by name or id. [none], if given, is the choice of no entity. */
@Composable
fun EntityPicker(entities: List<Entity>?, none: String?, onDismiss: () -> Unit, onPick: (Entity?) -> Unit) {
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
                            supportingContent = { Text(if (entity.id == UPDATES) stringResource(R.string.home_help) else entity.id) }, trailingContent = { Text(entity.state.take(16)) },
                        )
                    }
                }
            }
        }
    }
}
