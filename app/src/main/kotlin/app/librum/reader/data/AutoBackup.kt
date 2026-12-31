package app.librum.reader.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import app.librum.reader.LibrumApp
import app.librum.reader.Library
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/** Daily local backup into a folder the user granted with the system picker. */
object AutoBackup {
    const val ACTION = "app.librum.reader.AUTO_BACKUP"
    private const val REQUEST = 4711
    private const val NAME = "Librum-auto-backup.zip"

    private fun prefs(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun syncScheduling(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val p = prefs(context)
        val enabled = p.getBoolean("autoBackup", false) && p.getString("backupUri", "").orEmpty().isNotBlank()
        val intent = Intent(context, AutoBackupReceiver::class.java).setAction(ACTION)
        val existing = PendingIntent.getBroadcast(
            context, REQUEST, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!enabled) {
            existing?.let {
                alarm.cancel(it)
                it.cancel()
            }
            return
        }
        if (existing == null) {
            val pending = PendingIntent.getBroadcast(
                context, REQUEST, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val interval = TimeUnit.HOURS.toMillis(24)
            alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + interval, interval, pending)
        }
    }

    fun runIfDue(context: Context) {
        val p = prefs(context)
        if (!p.getBoolean("autoBackup", false) || p.getString("backupUri", "").orEmpty().isBlank()) return
        val last = p.getLong("backupStamp", 0L)
        if (System.currentTimeMillis() - last >= TimeUnit.HOURS.toMillis(24)) run(context)
    }

    fun run(context: Context): Boolean {
        val p = prefs(context)
        val uri = p.getString("backupUri", "").orEmpty().takeIf { it.isNotBlank() } ?: return false
        return runCatching {
            val tree = Uri.parse(uri)
            val resolver = context.contentResolver
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            // Replace an earlier automatic backup so the folder never fills with duplicates.
            runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(root)).let { children ->
                    resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                        while (c.moveToNext()) {
                            if (c.getString(1) == NAME) {
                                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)))
                            }
                        }
                    }
                }
            }
            val app = context.applicationContext as? LibrumApp
            val bytes = if (app != null) runBlocking {
                app.store().exclusive { db -> ByteArrayOutputStream().also { db.backup(it) }.toByteArray() }
            } else ByteArrayOutputStream().also { out -> Library.get(context).backup(out) }.toByteArray()
            val file = DocumentsContract.createDocument(resolver, root, "application/zip", NAME)
                ?: DocumentsContract.createDocument(resolver, root, "application/zip", "Librum-auto-backup-${System.currentTimeMillis()}.zip")
                ?: error("The backup folder can no longer be written")
            resolver.openOutputStream(file)?.use { it.write(bytes) } ?: error("Cannot open backup destination")
            p.edit().putLong("backupStamp", System.currentTimeMillis()).apply()
            true
        }.getOrDefault(false)
    }
}

class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                if (intent.action == AutoBackup.ACTION) AutoBackup.run(context)
                else AutoBackup.runIfDue(context)
                AutoBackup.syncScheduling(context)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
