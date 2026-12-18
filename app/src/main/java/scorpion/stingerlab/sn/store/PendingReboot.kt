package scorpion.stingerlab.sn.store

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.PREFS_SETTINGS

object PendingReboot {
    const val STAGING_DIR = "/data/adb/modules_update"

    private const val SLACK_MS = 5_000L
    internal const val KEY_PENDING_REBOOT = "pending_reboot"
    internal const val KEY_PENDING_BOOT = "pending_boot_id"

    private fun bootMillis() = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    fun isFresh(modifiedMs: Long): Boolean = modifiedMs > 0 && modifiedMs >= bootMillis() - SLACK_MS

    fun isFreshSeconds(modifiedSec: Long): Boolean = isFresh(modifiedSec * 1000L)

    private fun safe(id: String) = id.isNotEmpty() && '/' !in id && id != "." && id != ".."

    fun isPending(fs: FileSystemManager, id: String): Boolean {
        if (!safe(id)) return false
        return try {
            listOf(fs.getFile("/data/adb/modules/$id/update"), fs.getFile("$STAGING_DIR/$id"))
                .any { it.exists() && isFresh(it.lastModified()) }
        } catch (e: Exception) {
            false
        }
    }

    fun isPending(id: String): Boolean {
        if (!safe(id) || "'" in id) return false
        return Shell.cmd("stat -c %Y '/data/adb/modules/$id/update' '$STAGING_DIR/$id' 2>/dev/null").exec().out
            .any { isFreshSeconds(it.trim().toLongOrNull() ?: 0L) }
    }

    private val prefs get() = App.instance.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)

    private fun bootId() = Shell.cmd("cat /proc/sys/kernel/random/boot_id").exec().out.firstOrNull()?.trim().orEmpty()

    fun toggled(): Set<String> {
        val boot = bootId()
        if (boot.isEmpty() || prefs.getString(KEY_PENDING_BOOT, null) != boot) return emptySet()
        return prefs.getStringSet(KEY_PENDING_REBOOT, emptySet()).orEmpty()
    }

    fun pendingAmong(ids: Collection<String>): Set<String> {
        val toggled = toggled()
        return ids.filter { it in toggled || isPending(it) || ModuleInstaller.hasMarker(it, ModuleInstaller.REMOVE) == true }.toSet()
    }

    fun toggle(ids: Collection<String>): Boolean {
        val boot = bootId()
        if (boot.isEmpty()) return true
        if (prefs.getString(KEY_PENDING_BOOT, null) != boot) {
            prefs.edit {
                putString(KEY_PENDING_BOOT, boot)
                remove(KEY_PENDING_REBOOT)
            }
        }
        val pending = prefs.getStringSet(KEY_PENDING_REBOOT, emptySet())?.toMutableSet() ?: mutableSetOf()
        var anyNeeded = false
        for (id in ids) {
            if (pending.add(id)) anyNeeded = true else pending.remove(id)
        }
        prefs.edit { putStringSet(KEY_PENDING_REBOOT, pending) }
        return anyNeeded
    }
}
