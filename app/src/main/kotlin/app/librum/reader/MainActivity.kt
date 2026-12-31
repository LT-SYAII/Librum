package app.librum.reader

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.librum.reader.data.AppIcons
import app.librum.reader.data.AppSettings
import app.librum.reader.data.AutoBackup
import app.librum.reader.data.folderDocuments
import app.librum.reader.data.ReaderPreferences
import app.librum.reader.ui.LibrumApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val store = (application as LibrumApp).store()
        val library = AppSettings(this)
        val reader = ReaderPreferences(this)
        AppIcons.apply(this, library.icon.value)
        AutoBackup.syncScheduling(this)
        Thread {
            AutoBackup.runIfDue(applicationContext)
            val folder = library.folderUri.value
            if (folder.isNotBlank()) {
                val found = runCatching {
                    folderDocuments(applicationContext, Uri.parse(folder))
                }.getOrDefault(emptyList())
                if (found.isNotEmpty()) runOnUiThread { store.import(found, announceUnchanged = false) }
            }
        }.start()
        setContent {
            LibrumApp(store = store, settings = library, reader = reader)
        }
    }
}
