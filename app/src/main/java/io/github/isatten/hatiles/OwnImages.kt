package io.github.isatten.hatiles

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.launch

/** Takes a picture of the phone; [failed] tells that the last one could not be read. */
private class Upload(val failed: Boolean, val start: () -> Unit)

@Composable
private fun rememberUpload(onPicture: (String) -> Unit): Upload {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val use by rememberUpdatedState(onPicture)
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            failed = false
            try {
                use(Images.import(context.applicationContext, uri))
            } catch (_: IOException) {
                failed = true
            }
        }
    }
    return Upload(failed) { failed = false; picker.launch("image/*") }
}

/** The pictures of a button as they are seen in the widget. Each opens the choice of another, for all the states or just for its own. */
@Composable
fun StateIcons(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    var phase by rememberSaveable { mutableStateOf(Phase.CLOSED) }
    var all by rememberSaveable { mutableStateOf(true) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val upload = rememberUpload {
        onChange(if (all) withIcon(button, button.icon).copy(closedImage = it) else withPicture(button, phase, it))
    }

    Text(stringResource(R.string.icons), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
        picturedStates(button).forEach { state ->
            OutlinedCard({ phase = state; all = true; choosing = true }, Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ButtonImage(button, state, null, Modifier.size(64.dp))
                    Text(stringResource(labelOf(button, state)!!), textAlign = TextAlign.Center, minLines = if (button.doorLock) 2 else 1)
                    Text(
                        stringResource(R.string.change), Modifier.padding(top = 12.dp, bottom = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (hasOwnPicture(button, state)) TextButton({ onChange(withPicture(button, state, null)) }) {
                        Text(stringResource(R.string.remove_image))
                    }
                }
            }
        }
    }
    if (upload.failed) Text(stringResource(R.string.image_error), color = MaterialTheme.colorScheme.error)

    if (choosing) IconChooser(
        stringResource(R.string.icon), button, if (all) button.icon else iconIn(button, phase),
        onDismiss = { choosing = false }, phase = phase.takeIf { !all },
        onUpload = { choosing = false; upload.start() },
        options = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(all, { all = true }, { Text(stringResource(R.string.all_states)) })
                FilterChip(!all, { all = false }, { Text(stringResource(R.string.only_state, stringResource(labelOf(button, phase)!!))) })
            }
        },
        onPick = {
            choosing = false
            onChange(if (all) withIcon(button, it) else withPicture(button, phase, referenceTo(it)))
        },
    )
}

/** Slots to replace the closed and open pictures of the icon of a new button. */
@Composable
fun OwnImages(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    var forOpen by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    fun use(picture: String?, open: Boolean) =
        onChange(if (open) button.copy(openImage = picture) else button.copy(closedImage = picture))

    val upload = rememberUpload { use(it, forOpen) }
    Text(stringResource(R.string.own_images), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.own_images_help), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        listOf(Phase.CLOSED, Phase.OPEN).forEach { phase ->
            val open = phase == Phase.OPEN
            val own = if (open) button.openImage else button.closedImage
            OutlinedCard({ forOpen = open; choosing = true }, Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ButtonImage(button, phase, null, Modifier.size(64.dp))
                    Text(stringResource(labelOf(button, phase)!!))
                    Text(
                        stringResource(R.string.change_image), Modifier.padding(top = 12.dp, bottom = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (own != null) TextButton({ use(null, open) }) { Text(stringResource(R.string.remove_image)) }
                }
            }
        }
    }
    if (choosing) IconChooser(
        stringResource(labelOf(button, if (forOpen) Phase.OPEN else Phase.CLOSED)!!), button,
        builtInOf(if (forOpen) button.openImage else button.closedImage),
        onDismiss = { choosing = false }, phase = if (forOpen) Phase.OPEN else Phase.CLOSED,
        onUpload = { choosing = false; upload.start() },
        onPick = { choosing = false; use(referenceTo(it), forOpen) },
    )
    if (upload.failed) Text(stringResource(R.string.image_error), color = MaterialTheme.colorScheme.error)
}
