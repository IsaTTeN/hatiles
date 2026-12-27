package io.github.isatten.hatiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")
private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

/** The words of a text, without capitals or accents. */
private fun wordsOf(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase().split(SEPARATORS).filter { it.isNotEmpty() }

/** The icons in which every word typed is found; [describe] gives the text to look into. */
fun findIcons(query: String, describe: (IconKind) -> String): List<IconKind> {
    val wanted = wordsOf(query)
    return IconKind.entries.filter { icon -> wordsOf(describe(icon)).let { words -> wanted.all { w -> words.any { w in it } } } }
}

/** The icons whose name appears in that of an entity, the closest first. */
fun iconsNamedIn(text: String, label: (IconKind) -> String): List<IconKind> {
    val found = wordsOf(text).toSet()
    // Entities are often named in another language than that of the phone.
    fun score(words: List<String>) = words.filter { it.length > 2 }.let { w -> w.count(found::contains).let { it + it / (w.size + 1f) } }
    // "Home" is in the name of many things that are not Home Assistant.
    return IconKind.entries.filter { it != IconKind.HOME_ASSISTANT }.map { it to maxOf(score(wordsOf(label(it))), score(wordsOf(it.name))) }
        .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
}

/** The icons that make sense for a button: first by the names, then by the kind of entity. */
fun suggestedIcons(button: ButtonConfig, label: (IconKind) -> String): List<IconKind> =
    (iconsNamedIn("${button.name} ${button.entity.substringAfter('.', "")}", label) + iconsOf(button.entity)).distinct().take(8)

/**
 * Full-screen choice among the built-in icons, with search and categories. They are drawn in both
 * states, or only in [phase] if given; [onUpload], if given, offers a picture of the phone, and
 * [options] go before everything else.
 */
@Composable
fun IconChooser(
    title: String, button: ButtonConfig, current: IconKind?, onDismiss: () -> Unit, phase: Phase? = null, onUpload: (() -> Unit)? = null,
    options: @Composable () -> Unit = {}, onPick: (IconKind) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    val names = IconKind.entries.associateWith { stringResource(it.label) }
    val categories = Category.entries.associateWith { stringResource(it.label) }
    val cell = @Composable { icon: IconKind ->
        // In a single state, exactly as it is going to look.
        val drawings = if (phase == null) listOf(icon.closed, icon.unlocked) else listOf(drawableOf(withPicture(button, phase, referenceTo(icon)), phase))
        IconCell(drawings, names.getValue(icon), icon == current) { onPick(icon) }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
                }
                options()
                if (onUpload != null) OutlinedButton(onUpload, Modifier.fillMaxWidth()) { Text(stringResource(R.string.upload_from_phone)) }
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search_icon)) }, singleLine = true,
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    FilterChip(category == null, { category = null }, { Text(stringResource(R.string.category_all)) })
                    categories.forEach { (it, name) -> FilterChip(category == it, { category = it }, { Text(name) }) }
                }
                val found = findIcons(query) { "${names[it]} ${categories[it.category]} ${it.name}" }.filter { category == null || it.category == category }
                if (found.isEmpty()) Text(stringResource(R.string.no_icons), Modifier.padding(16.dp))
                LazyVerticalGrid(
                    GridCells.Adaptive(100.dp), Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val suggested = if (query.isBlank() && category == null) suggestedIcons(button, names::getValue) else emptyList()
                    val header = @Composable { text: String ->
                        Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (suggested.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { header(stringResource(R.string.suggested)) }
                        items(suggested) { cell(it) }
                    }
                    found.groupBy { it.category }.toSortedMap().forEach { (group, icons) ->
                        item(span = { GridItemSpan(maxLineSpan) }) { header(categories.getValue(group)) }
                        items(icons) { cell(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconCell(drawings: List<Int>, name: String, chosen: Boolean, onClick: () -> Unit) {
    Card(
        onClick,
        colors = CardDefaults.cardColors(if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                drawings.forEach { DrawingImage(it, null, Modifier.size(if (drawings.size > 1) 44.dp else 60.dp)) }
            }
            Text(
                name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
