package io.github.isatten.hatiles

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.launch

/** Settings of the notification shown in the car when getting somewhere. */
@Composable
fun ArrivalCard() {
    val context = LocalContext.current
    val data by Store.data.collectAsState()
    var picking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    fun test() { message = if (CarAlert.show(context, null)) R.string.arrival_tested else R.string.arrival_blocked }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { test() }

    Section(stringResource(R.string.arrival)) {
        Text(stringResource(R.string.arrival_help), style = MaterialTheme.typography.bodyMedium)
        data.arrivals.forEach { arrival ->
            fun replace(new: Arrival?) = Store.update { it.copy(arrivals = it.arrivals.mapNotNull { a -> if (a.entity == arrival.entity) new else a }) }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
                    Text(arrival.entity, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        arrival.state, { replace(arrival.copy(state = it.take(60))) }, Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.arrival_state)) }, singleLine = true,
                    )
                    TextButton({ replace(null) }) { Text(stringResource(R.string.remove_image)) }
                }
            }
        }
        if (data.arrivals.isNotEmpty()) {
            Text(stringResource(R.string.arrival_state_help), style = MaterialTheme.typography.bodySmall)
            if (!data.live) Text(stringResource(R.string.arrival_needs_live), color = MaterialTheme.colorScheme.error)
            if (data.externalUrl.isEmpty()) Text(stringResource(R.string.arrival_needs_url), color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ picking = true }, enabled = data.configured && data.arrivals.size < MAX_ARRIVALS) { Text(stringResource(R.string.add)) }
            OutlinedButton({
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else test()
            }) { Text(stringResource(R.string.arrival_test)) }
        }
        message?.let { Text(stringResource(it)) }
    }
    if (picking) ArrivalPicker({ picking = false }) { entity ->
        picking = false
        Store.update { if (it.arrivals.any { a -> a.entity == entity }) it else it.copy(arrivals = it.arrivals + arrivalOf(entity)) }
        // Its state has to be known beforehand to notice the change.
        Home.scope.launch { Home.refresh() }
    }
}

@Composable
private fun ArrivalPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var entities by remember { mutableStateOf<List<Entity>?>(null) }
    LaunchedEffect(Unit) {
        entities = try {
            Home.client().entities().filter { domainOf(it.id) in ARRIVAL_DOMAINS }.sortedBy { it.name.lowercase() }
        } catch (e: IOException) {
            Home.markFailed(e)
            onDismiss()
            null
        }
    }
    EntityPicker(entities, null, onDismiss) { entity -> entity?.let { onPick(it.id) } }
}
