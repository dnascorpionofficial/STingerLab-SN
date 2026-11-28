package scorpion.stingerlab.sn.store

import android.os.SystemClock
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.nio.FileSystemManager

object PendingReboot {
    const val STAGING_DIR = "/data/adb/modules_update"

    private const val SLACK_MS = 5_000L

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
}
