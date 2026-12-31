package app.librum.reader.data

import java.security.MessageDigest

/** PINs are kept as a salted-enough one-way digest in private preferences. */
fun pinHash(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(("librum:$pin").toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
}

fun checkPin(storedHash: String, entered: String): Boolean =
    storedHash.isNotBlank() && pinHash(entered) == storedHash

object AppIcons {
    const val PINE = 0
    const val MOSS = 1
    const val CLAY = 2
    val ALL = listOf(PINE, MOSS, CLAY)
    fun label(icon: Int) = when (icon) {
        MOSS -> "Moss"
        CLAY -> "Clay"
        else -> "Pine"
    }
    private val names = listOf(".LauncherPine", ".LauncherMoss", ".LauncherClay")

    fun apply(context: android.content.Context, choice: Int) {
        val selected = choice.coerceIn(0, names.lastIndex)
        val pm = context.packageManager
        names.forEachIndexed { index, name ->
            val component = android.content.ComponentName(context.packageName, context.packageName + name)
            val wanted = if (index == selected) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (pm.getComponentEnabledSetting(component) != wanted) {
                pm.setComponentEnabledSetting(component, wanted, android.content.pm.PackageManager.DONT_KILL_APP)
            }
        }
    }
}
