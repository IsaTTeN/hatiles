package io.github.isatten.hatiles

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.launch

/** Saves the settings to a file and restores them. [onRestored] is called after they change. */
@Composable
fun BackupCard(widgetIds: List<Int>, onRestored: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    // How to open the backup that is waiting for the user to confirm.
    var pending by remember { mutableStateOf<(() -> InputStream?)?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pending = { context.contentResolver.openInputStream(uri) }
    }

    fun save(place: Int, write: suspend (Context) -> String) {
        saving = false
        scope.launch {
            message = try {
                resources.getString(place, write(context.applicationContext))
            } catch (_: IOException) {
                resources.getString(R.string.backup_failed)
            }
        }
    }
    fun restore(open: () -> InputStream?) {
        pending = null
        scope.launch {
            message = try {
                Backup.restore(context.applicationContext, open() ?: throw IOException("Unreadable"), widgetIds.toSet())
                val data = Store.data.value
                onRestored()
                listOfNotNull(
                    resources.getString(R.string.restored),
                    resources.getString(R.string.restored_token).takeIf { data.token.isEmpty() },
                    resources.getString(R.string.restored_spare).takeIf { data.spare.isNotEmpty() },
                ).joinToString(" ")
            } catch (_: IOException) {
                resources.getString(R.string.restore_failed)
            } catch (_: SecurityException) {
                resources.getString(R.string.restore_failed)
            }
        }
    }

    Section(stringResource(R.string.backup)) {
        Text(stringResource(R.string.backup_help), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ saving = true }) { Text(stringResource(R.string.backup_save)) }
            OutlinedButton({ choosing = true }) { Text(stringResource(R.string.restore)) }
        }
        message?.let { Text(it) }
    }

    if (saving) Choice(stringResource(R.string.backup_where), onDismiss = { saving = false }) {
        Option(stringResource(R.string.downloads)) { save(R.string.saved_downloads, Backup::saveToDownloads) }
        Option(stringResource(R.string.app_folder)) { save(R.string.saved_app_folder, Backup::saveToAppFolder) }
        Text(stringResource(R.string.app_folder_warning), style = MaterialTheme.typography.bodySmall)
    }
    if (choosing) Choice(stringResource(R.string.restore_from), onDismiss = { choosing = false }) {
        Option(stringResource(R.string.pick_file)) {
            choosing = false
            // Some file managers do not know that a zip is one.
            picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
        val files = remember { Backup.list(context) }
        if (files.isNotEmpty()) Text(stringResource(R.string.app_folder), style = MaterialTheme.typography.titleSmall)
        files.forEach { file ->
            Option(file.name) {
                choosing = false
                pending = { file.inputStream() }
            }
        }
    }
    pending?.let { open ->
        AlertDialog(
            onDismissRequest = { pending = null },
            confirmButton = { TextButton({ restore(open) }) { Text(stringResource(R.string.restore)) } },
            dismissButton = { TextButton({ pending = null }) { Text(stringResource(R.string.cancel)) } },
            text = { Text(stringResource(R.string.restore_confirm)) },
        )
    }
}

/** Dialog to choose one of a list. */
@Composable
private fun Choice(title: String, onDismiss: () -> Unit, options: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(title) },
        text = { Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) { options() } },
    )
}

@Composable
private fun Option(text: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth()) { Text(text) }
}
