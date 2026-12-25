package io.github.isatten.hatiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Chooses the picture of one state: from the phone, or one of the built-in icons in that same state. */
@Composable
fun PicturePicker(title: String, open: Boolean, current: IconKind?, onDismiss: () -> Unit, onUpload: () -> Unit, onPick: (IconKind) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onUpload, Modifier.fillMaxWidth()) { Text(stringResource(R.string.upload_from_phone)) }
                Text(stringResource(R.string.built_in_icons), style = MaterialTheme.typography.titleSmall)
                LazyVerticalGrid(
                    GridCells.Adaptive(80.dp), Modifier.heightIn(max = 360.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(IconKind.entries) { icon ->
                        Card(
                            { onPick(icon) },
                            colors = CardDefaults.cardColors(
                                if (icon == current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(painterResource(if (open) icon.unlocked else icon.closed), null, Modifier.size(56.dp))
                                Text(
                                    stringResource(icon.label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
