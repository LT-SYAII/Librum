package app.librum.reader.ui.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.librum.reader.data.TranslationTools
import app.librum.reader.ui.Field
import app.librum.reader.ui.Panel
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun modelDownloaded(tag: String): Boolean = suspendCancellableCoroutine { continuation ->
    val language = TranslateLanguage.fromLanguageTag(tag)
    if (language == null) {
        if (continuation.isActive) continuation.resume(false)
        return@suspendCancellableCoroutine
    }
    val model = TranslateRemoteModel.Builder(language).build()
    RemoteModelManager.getInstance().isModelDownloaded(model)
        .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
        .addOnFailureListener { if (continuation.isActive) continuation.resume(false) }
}

private suspend fun deleteModel(tag: String): Boolean = suspendCancellableCoroutine { continuation ->
    val language = TranslateLanguage.fromLanguageTag(tag)
    if (language == null) {
        if (continuation.isActive) continuation.resume(false)
        return@suspendCancellableCoroutine
    }
    val model = TranslateRemoteModel.Builder(language).build()
    RemoteModelManager.getInstance().deleteDownloadedModel(model)
        .addOnSuccessListener { if (continuation.isActive) continuation.resume(true) }
        .addOnFailureListener { if (continuation.isActive) continuation.resume(false) }
}

private suspend fun downloadPair(tag: String) {
    val from = TranslateLanguage.fromLanguageTag(if (tag == "en") "id" else "en")
        ?: throw IllegalArgumentException("Unsupported language")
    val to = TranslateLanguage.fromLanguageTag(tag) ?: throw IllegalArgumentException("Unsupported language")
    val translator = Translation.getClient(
        TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build(),
    )
    try {
        suspendCancellableCoroutine<Unit> { continuation ->
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { if (continuation.isActive) continuation.resume(Unit) }
                .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
        }
    } finally {
        translator.close()
    }
}

@Composable
fun OfflineModelsPanel(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var busy by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val languages = remember { TranslateLanguages }

    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) {
            languages.associate { it.tag to runCatching { modelDownloaded(it.tag) }.getOrDefault(false) }
        }
        installed = found
    }

    Panel("Offline translation languages", onDismiss) {
        Text(
            "ML Kit keeps each language model on this device. Downloading uses Wi-Fi or mobile data once; translation then works without a connection.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        languages.forEach { language ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(language.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (installed[language.tag] == true) "Downloaded" else "Not downloaded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (installed[language.tag] == true) {
                    TextButton(
                        enabled = busy.isEmpty(),
                        onClick = {
                            scope.launch {
                                busy = language.tag
                                val ok = withContext(Dispatchers.IO) { runCatching { deleteModel(language.tag) }.getOrDefault(false) }
                                if (ok) installed = installed + (language.tag to false)
                                else message = "Could not remove ${language.label}."
                                busy = ""
                            }
                        },
                    ) { Text("Remove") }
                } else {
                    TextButton(
                        enabled = busy.isEmpty(),
                        onClick = {
                            scope.launch {
                                busy = language.tag
                                val ok = withContext(Dispatchers.IO) { runCatching { downloadPair(language.tag) }.isSuccess }
                                if (ok) {
                                    installed = installed + (language.tag to true)
                                    message = "${language.label} is ready offline."
                                } else message = "Downloading ${language.label} did not finish."
                                busy = ""
                            }
                        },
                    ) { Text(if (busy == language.tag) "Downloading..." else "Download") }
                }
            }
        }
        if (busy.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = {
            TranslationTools.clearCache(context)
            TranslationMemory.clear()
            message = "Translation cache cleared."
        }) { Text("Clear downloaded translation cache") }
    }
}

@Composable
fun GlossarySection(context: android.content.Context) {
    var glossary by remember { mutableStateOf(TranslationTools.glossary(context)) }
    var term by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Custom glossary", style = MaterialTheme.typography.titleMedium)
        Text(
            "Keep names and invented words consistent. Each term found in the translated text is replaced with your wording.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(term, { term = it.take(60) }, Modifier.weight(1f), label = { Text("Replace") }, singleLine = true)
            OutlinedTextField(replace, { replace = it.take(60) }, Modifier.weight(1f), label = { Text("With") }, singleLine = true)
        }
        Button(
            enabled = term.isNotBlank() && replace.isNotBlank(),
            onClick = {
                TranslationTools.addGlossary(context, term, replace)
                glossary = TranslationTools.glossary(context)
                term = ""
                replace = ""
            },
        ) { Text("Add glossary entry") }
        glossary.forEach { (a, b) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$a  ->  $b", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton({
                    TranslationTools.removeGlossary(context, a)
                    glossary = TranslationTools.glossary(context)
                }) { Text("Remove") }
            }
        }
        val size = remember(glossary) { TranslationTools.cacheSize(context) }
        Text("$size saved page translation${if (size == 1) "" else "s"} in the local cache", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
