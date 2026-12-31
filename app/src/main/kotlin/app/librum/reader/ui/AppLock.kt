package app.librum.reader.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.librum.reader.data.AppSettings
import app.librum.reader.data.checkPin
import app.librum.reader.data.pinHash

internal fun Context.librumActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Requires the PIN (or biometrics) before showing the app whenever a PIN is configured. */
@Composable
fun AppLockGate(settings: AppSettings, content: @Composable () -> Unit) {
    val stored by settings.pin.collectAsStateWithLifecycle()
    var unlocked by remember { mutableStateOf(false) }
    var wasBlank by remember { mutableStateOf(stored.isBlank()) }
    var leftApp by remember { mutableStateOf(false) }

    LaunchedEffect(stored) {
        if (stored.isBlank()) {
            unlocked = false
            wasBlank = true
        } else if (wasBlank) {
            // The user just created the lock from inside the app; don't lock them out immediately.
            unlocked = true
            wasBlank = false
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, stored) {
        val observer = LifecycleEventObserver { _, event ->
            if (stored.isBlank()) return@LifecycleEventObserver
            if (event == Lifecycle.Event.ON_STOP) {
                leftApp = true
            } else if (event == Lifecycle.Event.ON_START && leftApp) {
                unlocked = false
                leftApp = false
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    if (stored.isBlank() || unlocked) content()
    else LockScreen(stored) { unlocked = true }
}

@Composable
private fun LockScreen(stored: String, onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(LibrumIcons.OpenBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Text("Librum is locked", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
            Text(
                "Enter your PIN to continue reading.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            PinPad(stored, "Unlock", onUnlock)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val context = LocalContext.current
                var biometricMessage by remember { mutableStateOf("") }
                TextButton(onClick = {
                    val activity = context.librumActivity()
                    if (activity == null) {
                        biometricMessage = "Biometric unlock needs the app window."
                    } else runCatching { showBiometric(activity, onUnlock) }.onFailure {
                        biometricMessage = "Biometric unlock is not available on this device."
                    }
                }) { Text("Use fingerprint or face") }
                if (biometricMessage.isNotBlank()) Text(biometricMessage, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private fun showBiometric(activity: Activity, onUnlock: () -> Unit) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt.Builder(activity)
        .setTitle("Unlock Librum")
        .setNegativeButton("Use PIN", executor) { _, _ -> }
        .build()
    prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onUnlock()
            }
        },
    )
}

@Composable
private fun PinPad(stored: String, action: String, onUnlock: () -> Unit) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier.size(14.dp).background(
                        if (index < entered.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape,
                    ),
                )
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "clear", "0", "back")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.size(68.dp).clickable {
                            error = ""
                            when (key) {
                                "clear" -> entered = ""
                                "back" -> entered = entered.dropLast(1)
                                else -> {
                                    entered += key
                                    if (entered.length >= 4 && checkPin(stored, entered)) onUnlock()
                                    else if (entered.length >= 8) {
                                        if (checkPin(stored, entered)) onUnlock() else {
                                            error = "That PIN does not match."
                                            entered = ""
                                        }
                                    }
                                }
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (key) {
                            "back" -> Icon(LibrumIcons.ArrowLeft, contentDescription = "Delete digit", modifier = Modifier.size(22.dp))
                            "clear" -> Text("Clear", style = MaterialTheme.typography.labelSmall)
                            else -> Text(key, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
            }
        }
        if (entered.length >= 8) Button(onClick = {
            if (checkPin(stored, entered)) onUnlock() else {
                error = "That PIN does not match."
                entered = ""
            }
        }) { Text(action) }
    }
}

/** Confirms the PIN before revealing the private shelf. */
@Composable
fun PinPromptDialog(stored: String, title: String = "Private shelf", onUnlock: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Confirm your PIN to open the private shelf.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                PinPad(stored, "Open") {
                    onUnlock()
                    onDismiss()
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** App lock settings: set, change, or remove the PIN. Biometrics work automatically when available. */
@Composable
fun PinSettingsSection(settings: AppSettings) {
    val stored by settings.pin.collectAsStateWithLifecycle()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("App lock", style = MaterialTheme.typography.titleMedium)
        Text(
            "A 4-8 digit PIN protects Librum when it opens or returns from the background. Fingerprint or face unlock is offered when the device supports it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (stored.isNotBlank()) {
            OutlinedTextField(current, { current = it.filter(Char::isDigit).take(8) }, Modifier.fillMaxWidth(),
                label = { Text("Current PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        }
        OutlinedTextField(next, { next = it.filter(Char::isDigit).take(8) }, Modifier.fillMaxWidth(),
            label = { Text(if (stored.isBlank()) "New PIN (4-8 digits)" else "New PIN") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(8) }, Modifier.fillMaxWidth(),
            label = { Text("Confirm new PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = next.length in 4..8 && next == confirm && (stored.isBlank() || checkPin(stored, current)),
                onClick = {
                    settings.setPin(pinHash(next))
                    current = ""; next = ""; confirm = ""
                    message = "App lock PIN saved."
                },
            ) { Text(if (stored.isBlank()) "Turn on app lock" else "Change PIN") }
            if (stored.isNotBlank()) {
                TextButton(enabled = checkPin(stored, current), onClick = {
                    settings.setPin("")
                    current = ""; next = ""; confirm = ""
                    message = "App lock removed."
                }) { Text("Remove PIN") }
            }
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}
