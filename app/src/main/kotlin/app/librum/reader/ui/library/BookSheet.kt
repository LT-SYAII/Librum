@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.librum.reader.Book
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.location

/** Everything you can do with a book without opening it. */
@Composable
fun BookSheet(
    book: Book,
    shelves: List<String>,
    savedPlaces: Int,
    onDismiss: () -> Unit,
    onRead: () -> Unit,
    onMove: (String?) -> Unit,
    onStatus: (Int) -> Unit,
    onRemove: () -> Unit,
    onNewShelf: () -> Unit,
    onEdit: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Jacket(book, Modifier.width(96.dp))
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(book.title, style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        book.format + ", " + if (book.pdf()) "${book.count} pages" else "${book.count} ${if (book.count == 1) "chapter" else "chapters"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            val finished = book.status == Book.FINISHED
            Text(
                when {
                    finished -> "Finished"
                    book.status == Book.READING -> "${book.percent}% read"
                    else -> "Not started"
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 24.dp),
            )
            LinearProgressIndicator(
                progress = { if (finished) 1f else book.percent / 100f },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp),
            )
            Text(
                book.location(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            Text(
                "Reading status",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Book.STATUSES.forEachIndexed { index, label ->
                    val selected = book.status == index
                    SegmentedButton(
                        selected = selected,
                        onClick = { onStatus(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = Book.STATUSES.size),
                        label = { Text(label, maxLines = 1) },
                        icon = if (selected) {
                            { Icon(LibrumIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            {}
                        },
                    )
                }
            }

            Text(
                "Shelf",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = book.shelf == null, onClick = { onMove(null) }, label = { Text("No shelf") })
                shelves.forEach { name ->
                    FilterChip(selected = book.shelf == name, onClick = { onMove(name) }, label = { Text(name, maxLines = 1) })
                }
                AssistChip(
                    onClick = onNewShelf,
                    label = { Text("New shelf") },
                    leadingIcon = { Icon(LibrumIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            Button(onClick = onRead, modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(52.dp)) {
                Icon(LibrumIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        book.status == Book.READING -> "Continue reading"
                        finished -> "Read again"
                        else -> "Start reading"
                    },
                )
            }
            if (savedPlaces > 0) {
                Text(
                    "$savedPlaces saved ${if (savedPlaces == 1) "place" else "places"} in this book",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            TextButton(
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                Icon(LibrumIcons.Pen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Edit details")
            }
            TextButton(
                onClick = onRemove,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(LibrumIcons.Trash, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Remove from library")
            }
        }
    }
}

@Composable
fun RemoveDialog(book: Book, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove “${book.title}”?") },
        text = {
            Text(
                "This removes the library copy with its saved places and reading history. " +
                    "The original file stays where it is.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep") } },
    )
}

@Composable
fun EditBookDialog(book: Book, onChangeCover: () -> Unit, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable(book.id) { mutableStateOf(book.title) }
    var author by rememberSaveable(book.id) { mutableStateOf(book.author) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit details") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    singleLine = true,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it.take(80) },
                    singleLine = true,
                    label = { Text("Author") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                TextButton(onClick = onChangeCover, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(LibrumIcons.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Choose a cover image")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title.trim(), author.trim()) }, enabled = title.isNotBlank() && author.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun NewShelfDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New shelf") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                singleLine = true,
                label = { Text("Shelf name") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
