package io.github.isatten.hatiles

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.launch

/** Slots for the user to replace the closed and open pictures of the icon. */
@Composable
fun OwnImages(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(button)
    var forOpen by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun use(picture: String?, open: Boolean) =
        onChange(if (open) current.copy(openImage = picture) else current.copy(closedImage = picture))

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            failed = false
            try {
                use(Images.import(context.applicationContext, uri), forOpen)
            } catch (_: IOException) {
                failed = true
            }
        }
    }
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
        onDismiss = { choosing = false }, open = forOpen,
        onUpload = { choosing = false; picker.launch("image/*") },
        onPick = { choosing = false; failed = false; use(referenceTo(it), forOpen) },
    )
    if (failed) Text(stringResource(R.string.image_error), color = MaterialTheme.colorScheme.error)
}
