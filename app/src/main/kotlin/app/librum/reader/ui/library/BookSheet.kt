@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import app.librum.reader.ui.PillTag
import app.librum.reader.ui.ProgressLine
import app.librum.reader.ui.theme.Literata
import app.librum.reader.ui.theme.LocalBrandColors
import app.librum.reader.Book
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.location
import app.librum.reader.data.favorite
import app.librum.reader.data.pinned
import app.librum.reader.data.series
import app.librum.reader.data.genre
import app.librum.reader.data.synopsis
import app.librum.reader.data.rating
import app.librum.reader.data.seriesIndex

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
    onFavorite: () -> Unit = {},
    onPin: () -> Unit = {},
    onPrivate: () -> Unit = {},
) {
    val brand = LocalBrandColors.current
    val series = book.series()
    val genre = book.genre()
    val synopsis = book.synopsis()
    val rating = book.rating()
    val finished = book.status == Book.FINISHED
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Jacket(book, Modifier.width(96.dp).shadow(6.dp, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        book.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = brand.ink,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (book.author.isNotBlank()) Text(
                        book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = brand.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PillTag(
                            book.format,
                            background = brand.accentSoft,
                            content = brand.onAccentSoft,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (book.pdf()) "${book.count} pages" else "${book.count} ${if (book.count == 1) "chapter" else "chapters"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = brand.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = book.favorite(),
                    onClick = onFavorite,
                    label = { Text("Favorite") },
                    leadingIcon = { Icon(LibrumIcons.Star, null, Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = book.pinned(),
                    onClick = onPin,
                    label = { Text("Pin to top") },
                    leadingIcon = { Icon(LibrumIcons.Pin, null, Modifier.size(16.dp)) },
                )
            }
            if (series.isNotBlank() || genre.isNotBlank() || synopsis.isNotBlank() || rating > 0) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(brand.cardSurface)
                        .padding(14.dp),
                ) {
                    val details = listOfNotNull(
                        series.takeIf { it.isNotBlank() }?.let { "Series · $it${if (book.seriesIndex() > 0) " #${book.seriesIndex()}" else ""}" },
                        genre.takeIf { it.isNotBlank() }?.let { "Genre · $it" },
                        rating.takeIf { it > 0 }?.let { "Rated $it/5" },
                    )
                    details.forEachIndexed { index, line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.labelMedium,
                            color = brand.muted,
                            modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp),
                        )
                    }
                    if (synopsis.isNotBlank()) Text(
                        synopsis,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Literata),
                        color = brand.ink,
                        modifier = Modifier.padding(top = if (details.isEmpty()) 0.dp else 8.dp),
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            finished -> "Finished"
                            book.status == Book.READING -> "${book.percent}% read"
                            else -> "Not started"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = brand.ink,
                    )
                    Text(
                        book.location(),
                        style = MaterialTheme.typography.labelMedium,
                        color = brand.muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (book.status == Book.READING) {
                    PillTag("${book.percent}%", background = brand.goldSoft, content = brand.onGoldSoft)
                }
            }
            ProgressLine(
                progress = if (finished) 1f else book.percent / 100f,
                modifier = Modifier.padding(top = 10.dp),
                height = 6.dp,
            )

            Text(
                "Reading status",
                style = MaterialTheme.typography.labelMedium,
                color = brand.muted,
                modifier = Modifier.padding(top = 22.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Book.STATUSES.forEachIndexed { index, label ->
                    val selected = book.status == index
                    SegmentedButton(
                        selected = selected,
                        onClick = { onStatus(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = Book.STATUSES.size),
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = {},
                    )
                }
            }

            Text(
                "Shelf",
                style = MaterialTheme.typography.labelMedium,
                color = brand.muted,
                modifier = Modifier.padding(top = 22.dp),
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

            Button(
                onClick = onRead,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 52.dp),
            ) {
                Icon(LibrumIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        book.status == Book.READING -> "Continue reading"
                        finished -> "Read again"
                        else -> "Start reading"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (savedPlaces > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        LibrumIcons.Bookmark,
                        contentDescription = null,
                        tint = brand.muted,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$savedPlaces saved ${if (savedPlaces == 1) "place" else "places"} in this book",
                        style = MaterialTheme.typography.bodySmall,
                        color = brand.muted,
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(brand.cardSurface),
            ) {
                SheetRow(LibrumIcons.Pen, "Edit details", onEdit)
                SheetRow(
                    LibrumIcons.Pin,
                    if (book.hidden) "Remove from private shelf" else "Move to private shelf",
                    onPrivate,
                )
                SheetRow(LibrumIcons.Trash, "Remove from library", onRemove, danger = true)
            }
        }
    }
}

@Composable
private fun SheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, danger: Boolean = false) {
    val brand = LocalBrandColors.current
    val tint = if (danger) MaterialTheme.colorScheme.error else brand.ink
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint, modifier = Modifier.weight(1f))
        Icon(
            LibrumIcons.ChevronRight,
            contentDescription = null,
            tint = tint.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
fun RemoveDialog(book: Book, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove “${book.title}”?") },
        text = {
            Text("This moves the book to Recently deleted with its saved places and history. You can restore it from Library options. The original file stays where it is.")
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
fun EditBookDialog(
    book: Book, onChangeCover: () -> Unit, onSave: (String, String) -> Unit, onDismiss: () -> Unit,
    onSaveExtra: (String, Int, String, String, Int) -> Unit = { _, _, _, _, _ -> },
) {
    var title by rememberSaveable(book.id) { mutableStateOf(book.title) }
    var author by rememberSaveable(book.id) { mutableStateOf(book.author) }
    var series by rememberSaveable(book.id) { mutableStateOf(book.series()) }
    var index by rememberSaveable(book.id) { mutableStateOf(book.seriesIndex().takeIf { it > 0 }?.toString().orEmpty()) }
    var genre by rememberSaveable(book.id) { mutableStateOf(book.genre()) }
    var synopsis by rememberSaveable(book.id) { mutableStateOf(book.synopsis()) }
    var rating by rememberSaveable(book.id) { mutableIntStateOf(book.rating()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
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
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(series, { series = it.take(80) }, Modifier.weight(1f), label = { Text("Series") }, singleLine = true)
                    OutlinedTextField(index, { index = it.filter(Char::isDigit).take(3) }, Modifier.width(78.dp),
                        label = { Text("Book #") }, singleLine = true)
                }
                OutlinedTextField(genre, { genre = it.take(40) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Genre") }, singleLine = true)
                OutlinedTextField(synopsis, { synopsis = it.take(800) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Synopsis or private note") }, minLines = 2, maxLines = 4)
                Text("Personal rating: ${if (rating == 0) "None" else "$rating / 5"}", Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..5).forEach { value ->
                        FilterChip(value == rating, { rating = value }, { Text(if (value == 0) "None" else value.toString()) })
                    }
                }
                TextButton(onClick = onChangeCover, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(LibrumIcons.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Choose a cover image")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(title.trim(), author.trim())
                onSaveExtra(series.trim(), index.toIntOrNull() ?: 0, genre.trim(), synopsis.trim(), rating)
            }, enabled = title.isNotBlank() && author.isNotBlank()) {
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
