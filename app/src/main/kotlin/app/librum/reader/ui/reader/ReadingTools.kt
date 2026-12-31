package app.librum.reader.ui.reader

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.librum.reader.BookFiles
import app.librum.reader.data.ReaderPreferences
import app.librum.reader.data.ReaderSettings
import app.librum.reader.ui.*
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.roundToInt

@Composable
fun PageTexture(settings:ReaderSettings) {
    if(settings.texture.isBlank()) return
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,settings.texture) {
        value = withContext(Dispatchers.IO) { BookFiles.image(File(settings.texture),1440)?.asImageBitmap() }
    }
    image?.let { Image(it,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,alpha=settings.opacity/100f) }
}

@Composable
fun ReadingTools(prefs:ReaderPreferences, s:ReaderSettings, pdf:Boolean, auto:Boolean, timer:Long,
                 onAuto:(Boolean)->Unit, onTimer:(Int)->Unit, close:()->Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                val file = File.createTempFile("paper", ".img",context.filesDir)
                try {
                    context.contentResolver.openInputStream(uri)!!.use { input -> file.writeBytes(BookFiles.bytes(input,16*1024*1024)) }
                    requireNotNull(BookFiles.image(file,128))
                    file.absolutePath
                } catch(e:Exception) { file.delete(); throw e }
            } }.onSuccess { path -> prefs.update { it.copy(texture=path) } }
                .onFailure { message="Choose a readable image under 16 MB." }
        }
    }
    Panel("Reading tools",close) {
        Toggle("Settings just for this book",prefs.personal,prefs::personalize)
        if(!pdf) {
            Text("Auto scroll: ${s.speed} dp/s")
            Slider(s.speed.toFloat(),{ v -> prefs.update { it.copy(speed=v.roundToInt()) } },valueRange=5f..90f)
            Button({ onAuto(!auto); close() }) { Text(if(auto) "Stop auto scroll" else "Start in scroll mode") }
            Toggle("Focus on one paragraph",s.focus) { v -> prefs.update { it.copy(focus=v) } }
            Toggle("Bold text",s.weight>400) { v -> prefs.update { it.copy(weight=if(v) 650 else 400) } }
            Choices("First line indent",listOf("None","Normal","Wide"),listOf(0f,1.4f,2f).indexOf(s.indent)) { i ->
                prefs.update { it.copy(indent=listOf(0f,1.4f,2f)[i]) }
            }
            Choices("Paragraph gap",listOf("Default","Small","Medium","Large"),listOf(0,6,14,24).indexOf(s.gap)) { i ->
                prefs.update { it.copy(gap=listOf(0,6,14,24)[i]) }
            }
            Choices("Page turn",listOf("Slide","Fade","Instant"),s.motion) { i -> prefs.update { it.copy(motion=i) } }
            Toggle("Auto-translate new chapters",s.autoTranslate) { v ->
                prefs.update { it.copy(autoTranslate=v, pair=if(v && it.pair.isBlank()) "0|auto|en" else it.pair) }
            }
            if(s.pair.isNotBlank()) {
                val parts=s.pair.split('|')
                Text("Translation: ${if(parts.getOrNull(0)=="ml") "ML Kit" else "Google"} · ${parts.getOrNull(1).orEmpty()} to ${parts.getOrNull(2).orEmpty()}",
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Toggle("Spoiler protection",s.spoiler) { v -> prefs.update { it.copy(spoiler=v) } }
            TextButton({ picker.launch(arrayOf("image/*")) }) { Text("Choose background image") }
            if(s.texture.isNotBlank()) {
                Text("Image opacity: ${s.opacity}%")
                Slider(s.opacity.toFloat(),{ v -> prefs.update { it.copy(opacity=v.roundToInt()) } },valueRange=4f..40f)
                TextButton({prefs.update { it.copy(texture="") }}) { Text("Remove background") }
            }
        }
        if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.error)
        Choices("Sleep timer",listOf("Off","10 min","30 min","60 min"),if(timer==0L) 0 else -1) {
            onTimer(listOf(0,10,30,60)[it])
        }
        if(timer>0) Text("Return to library at ${android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(timer))}")
        listOf("Left tap","Center tap","Right tap").forEachIndexed { zone,label ->
            Choices(label,listOf("Previous","Controls","Next"),"PCN".indexOf(s.taps[zone])) { i ->
                val mapping=s.taps.replaceRange(zone,zone+1,"PCN"[i].toString())
                if('C' in mapping) prefs.update { it.copy(taps=mapping) } else message="Keep one zone for controls."
            }
        }
        var name by remember { mutableStateOf("") }
        var presets by remember { mutableStateOf(prefs.names()) }
        Field("Preset name",name){ name=it.take(40) }
        Button({prefs.save(name.trim()); presets=prefs.names(); name=""},enabled=name.isNotBlank()) { Text("Save preset") }
        presets.forEach { preset -> Row {
            TextButton({prefs.load(preset);close()},Modifier.weight(1f)){Text("Apply $preset")}
            TextButton({prefs.delete(preset);presets=prefs.names()}){Text("Delete")}
        } }
    }
}
