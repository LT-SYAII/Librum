package app.librum.reader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.librum.reader.data.TranslationTools
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.Panel
import app.librum.reader.ui.theme.LocalBrandColors

/** Manages the DeepL translation key, the downloaded cache, and the custom glossary. */
@Composable
fun TranslationSettingsPanel(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val brand = LocalBrandColors.current
    var key by remember { mutableStateOf(TranslationTools.deepLApiKey(context)) }
    var status by remember { mutableStateOf("") }
    Panel("Translation settings", onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(brand.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    LibrumIcons.Sparkle,
                    contentDescription = null,
                    tint = brand.onAccentSoft,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("DeepL", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pages, selections and chapters are translated by DeepL.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            if (key.isBlank()) "No API key saved. Using DeepL's free web translation."
            else "Using the official DeepL API.",
            style = MaterialTheme.typography.bodySmall,
            color = brand.progressFill,
            modifier = Modifier.padding(top = 8.dp),
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim().take(120) },
            label = { Text("DeepL API key (optional)") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    TranslationTools.setDeepLApiKey(context, key)
                    status = if (key.isBlank()) "DeepL key removed." else "DeepL key saved."
                },
                shape = RoundedCornerShape(14.dp),
            ) { Text("Save key") }
            if (key.isNotBlank()) {
                TextButton(onClick = {
                    key = ""
                    TranslationTools.setDeepLApiKey(context, "")
                    status = "DeepL key removed."
                }) { Text("Remove") }
            }
        }
        Text(
            "Free web translation needs no key. Add a free API key ending in :fx from deepl.com/pro-api to use the official DeepL API.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (status.isNotBlank()) {
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color = brand.progressFill,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${TranslationTools.cacheSize(context)} saved page translations",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                TranslationTools.clearCache(context)
                TranslationMemory.clear()
                status = "Translation cache cleared."
            }) { Text("Clear cache") }
        }
        GlossarySection(context)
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
            shape = RoundedCornerShape(14.dp),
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
        val size = TranslationTools.cacheSize(context)
        Text(
            "$size saved page translation${if (size == 1) "" else "s"} in the local cache",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
