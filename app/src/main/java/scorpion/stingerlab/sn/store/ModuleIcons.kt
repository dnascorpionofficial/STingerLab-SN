package scorpion.stingerlab.sn.store

import android.graphics.Bitmap
import com.topjohnwu.superuser.io.SuFile
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.R
import java.io.File

object ModuleIcons {
    private const val MAX_BYTES = 2L * 1024 * 1024

    fun placeholder(webui: Boolean) = if (webui) R.drawable.ic_module_default_web else R.drawable.ic_module_default

    fun load(id: String): Bitmap? {
        val custom = File(File(App.instance.filesDir, "custom"), "icon_$id.png")
        val dir = "/data/adb/modules/$id/webroot"
        val bytes = if (custom.isFile) custom.readBytes() else read("$dir/icon.png") ?: read("$dir/icon.jpg")
        return bytes?.let { IconLoader.decode(it) }
    }

    private fun read(path: String): ByteArray? = try {
        val f = SuFile.open(path)
        if (!f.isFile || f.length() > MAX_BYTES) null else f.newInputStream().use { it.readBytes() }
    } catch (e: Exception) {
        null
    }
}
