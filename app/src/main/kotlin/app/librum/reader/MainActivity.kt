package app.librum.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.librum.reader.data.AppSettings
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
        setContent {
            LibrumApp(store = store, settings = library, reader = reader)
        }
    }
}
