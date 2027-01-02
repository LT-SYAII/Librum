package app.librum.reader.ui.library

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.librum.reader.Book
import app.librum.reader.data.*
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.*
import app.librum.reader.ui.AppLockGate
import app.librum.reader.ui.PinSettingsSection
import app.librum.reader.ui.reader.TranslationSettingsPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun LibraryAppearanceDialog(settings: AppSettings, dismiss: () -> Unit) {
    val width by settings.coverWidth.collectAsState()
    val authors by settings.showAuthors.collectAsState()
    val progress by settings.showProgress.collectAsState()
    val accent by settings.accent.collectAsState()
    val brand = app.librum.reader.ui.theme.LocalBrandColors.current
    Panel("Library appearance", dismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(brand.cardSurface)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Cover width",
                    style = MaterialTheme.typography.labelMedium,
                    color = brand.muted,
                    modifier = Modifier.weight(1f),
                )
                Text("$width dp", style = MaterialTheme.typography.labelLarge, color = brand.ink)
            }
            Slider(width.toFloat(), { settings.setCoverWidth(it.toInt()) }, valueRange = 76f..180f)
            Toggle("Show authors under covers", authors, settings::setShowAuthors)
            Toggle("Show reading progress on covers", progress, settings::setShowProgress)
        }
        Choices("Accent colour", listOf("Pine", "Moss", "Clay"), accent, settings::setAccent)
        Text(
            "Changes apply to the library right away.",
            style = MaterialTheme.typography.bodySmall,
            color = brand.muted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
fun RecentlyDeletedDialog(store: LibraryStore, dismiss: () -> Unit) {
    val deleted by store.trash.collectAsState()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Recently deleted") },
        text = {
            if (deleted.isEmpty()) Text("Books you remove appear here. You can restore them with their position, marks, and history.")
            else LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(deleted, key = { it.id }) { book ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(book.title, Modifier.weight(1f), maxLines = 2)
                        TextButton({ store.restoreBook(book) }) { Text("Restore") }
                        TextButton({ store.purgeBook(book) }) { Text("Delete") }
                    }
                }
            }
        },
        confirmButton = { TextButton(dismiss) { Text("Close") } },
    )
}

@Composable
fun FolderSyncDialog(settings: AppSettings, store: LibraryStore, pickFolder: () -> Unit, syncNow: () -> Unit, dismiss: () -> Unit) {
    val folder by settings.folderUri.collectAsState()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Sync a folder") },
        text = {
            Column {
                Text("Choose a folder containing EPUB, PDF, or TXT books. Librum checks it when the app starts and adds new books without removing anything.",
                    style = MaterialTheme.typography.bodyMedium)
                if (folder.isNotBlank()) Text("Folder connected. Only supported book files are read.",
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (folder.isNotBlank()) TextButton(syncNow) { Text("Check now") }
            TextButton(pickFolder) { Text("Choose folder") }
        },
        dismissButton = { TextButton(dismiss) { Text("Close") } },
    )
}

@Composable
fun BackupSyncDialog(store: LibraryStore, settings: AppSettings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auto by settings.autoBackup.collectAsState()
    val stamp by settings.backupStamp.collectAsState()
    val folder by settings.backupUri.collectAsState()
    var url by remember { mutableStateOf(store.options.getString("davUrl", "").orEmpty()) }
    var user by remember { mutableStateOf(store.options.getString("davUser", "").orEmpty()) }
    var password by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf(store.options.getString("davFile", "librum-backup.zip").orEmpty()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val folderPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            settings.setBackupUri(uri.toString())
            AutoBackup.syncScheduling(context)
            status = "Daily backup folder connected."
        }
    }
    Panel("Backup and sync", onDismiss) {
        Toggle("Daily automatic backup", auto) { enabled ->
            settings.setAutoBackup(enabled)
            AutoBackup.syncScheduling(context)
        }
        if (stamp > 0) Text("Last automatic backup: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(stamp))}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton({ folderPicker.launch(folder.toUriOrNull()) }) { Text(if (folder.isBlank()) "Choose backup folder" else "Change backup folder") }
        TextButton({
            if (folder.isNotBlank()) scope.launch {
                busy = true
                val ok = runCatching {
                    val bytes = withContext(Dispatchers.IO) { store.exclusive { db -> ByteArrayOutputStream().also { db.backup(it) }.toByteArray() } }
                    val tree = Uri.parse(folder)
                    val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
                    val file = android.provider.DocumentsContract.createDocument(context.contentResolver, parent, "application/zip", "Librum-backup.zip")
                        ?: error("Cannot create backup file")
                    context.contentResolver.openOutputStream(file)?.use { it.write(bytes) } ?: error("Cannot open backup file")
                    settings.markBackup()
                }.isSuccess
                status = if (ok) "Backup saved." else "The backup folder is no longer available."
                busy = false
            }
        }, enabled = folder.isNotBlank() && !busy) { Text("Back up now") }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("WebDAV", style = MaterialTheme.typography.titleMedium)
        Field("Server URL", url) { url = it }
        Field("Username", user) { user = it }
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password (kept for this session)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Field("Backup file name", remote) { remote = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                if (url.isBlank()) { status = "Enter a WebDAV server URL."; return@OutlinedButton }
                store.options.edit().putString("davUrl", url.trim()).putString("davUser", user).putString("davFile", remote.ifBlank { "librum-backup.zip" }).apply()
                scope.launch {
                    busy = true
                    status = runCatching {
                        val bytes = withContext(Dispatchers.IO) { store.exclusive { db -> ByteArrayOutputStream().also { db.backup(it) }.toByteArray() } }
                        withContext(Dispatchers.IO) { davPut(url, user, password, remote, "application/zip", bytes) }
                        "Backup uploaded."
                    }.getOrElse { "Upload failed: ${it.message}" }
                    busy = false
                }
            }, enabled = !busy) { Text("Upload") }
            OutlinedButton({
                store.options.edit().putString("davUrl", url.trim()).putString("davUser", user).putString("davFile", remote.ifBlank { "librum-backup.zip" }).apply()
                scope.launch {
                    busy = true
                    status = runCatching {
                        val bytes = withContext(Dispatchers.IO) { davGet(url, user, password, remote) }
                        withContext(Dispatchers.IO) { store.exclusive { db -> db.restore(ByteArrayInputStream(bytes)) } }
                        store.refresh()
                        clearJacketCache()
                        "Backup downloaded and restored."
                    }.getOrElse { "Download failed: ${it.message}" }
                    busy = false
                }
            }, enabled = !busy) { Text("Download and restore") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        Text("Passwords are never stored. Download replaces the current library, so upload a backup first.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun String.toUriOrNull(): Uri? = takeIf { it.isNotBlank() }?.let(Uri::parse)

private fun davConnection(url: String, user: String, password: String, file: String, method: String): HttpURLConnection {
    val base = url.trim().trimEnd('/') + "/" + file.trim().trimStart('/')
    val connection = URL(base).openConnection() as HttpURLConnection
    connection.requestMethod = method
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    connection.setRequestProperty("Authorization", "Basic " + android.util.Base64.encodeToString("$user:$password".toByteArray(), android.util.Base64.NO_WRAP))
    return connection
}

private fun davPut(url: String, user: String, password: String, file: String, mime: String, bytes: ByteArray) {
    val c = davConnection(url, user, password, file, "PUT")
    c.doOutput = true
    c.setRequestProperty("Content-Type", mime)
    c.setFixedLengthStreamingMode(bytes.size)
    c.outputStream.use { it.write(bytes) }
    if (c.responseCode !in 200..299) throw java.io.IOException("server returned ${c.responseCode}")
    c.disconnect()
}

private fun davGet(url: String, user: String, password: String, file: String): ByteArray {
    val c = davConnection(url, user, password, file, "GET")
    if (c.responseCode !in 200..299) throw java.io.IOException("server returned ${c.responseCode}")
    return c.inputStream.use { it.readBytes() }.also { c.disconnect() }
}

@Composable
fun PrivacyPanel(store: LibraryStore, settings: AppSettings, onPrivateShelf: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val incognito by settings.incognito.collectAsState()
    val minimal by settings.minimalNav.collectAsState()
    val icon by settings.icon.collectAsState()
    val privateOpen by store.privateShelf.collectAsState()
    var offline by remember { mutableStateOf(false) }
    Panel("Privacy and personalisation", onDismiss) {
        PinSettingsSection(settings)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Toggle("Incognito reading", incognito, settings::setIncognito)
        Text(
            "Incognito pauses reading time, position history and library updates while a book is open. Saved places you add yourself are kept.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Private shelf", style = MaterialTheme.typography.titleMedium)
        Text(
            "Hide selected books from the library. When app lock is on, the private shelf asks for your PIN before it opens.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Toggle(if (privateOpen) "Lock the private shelf" else "Open the private shelf", privateOpen) { onPrivateShelf() }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Choices("App icon", AppIcons.ALL.map(AppIcons::label), icon) { choice ->
            settings.setIcon(choice)
            AppIcons.apply(context, choice)
        }
        Toggle("Minimal navigation", minimal, settings::setMinimalNav)
        Text(
            "Keep only icons in the bottom bar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton({ offline = true }) { Text("Translation settings") }
        Text(
            "Translation settings hold the optional DeepL API key, cache, and glossary.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Backup, WebDAV sync, folder sync and library appearance are in the Library menu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (offline) TranslationSettingsPanel { offline = false }
}
