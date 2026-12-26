package scorpion.stingerlab.sn

import android.content.SharedPreferences
import com.topjohnwu.superuser.nio.FileSystemManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import scorpion.stingerlab.sn.store.PendingReboot

internal object BackupRestore {
    const val NAME_PREFIX = "STingerLab-SN"
    const val EXTENSION = ".config"
    private const val FORMAT = 1
    private const val MAX_BYTES = 8L * 1024 * 1024
    private val EXCLUDED = setOf(PendingReboot.KEY_PENDING_REBOOT, PendingReboot.KEY_PENDING_BOOT, KEY_KNOWN)

    fun fileName(): String =
        "$NAME_PREFIX.${SimpleDateFormat("dd-MMM-yyyy.HH-mm-ss", Locale.ENGLISH).format(Date())}$EXTENSION"

    private fun encode(value: Any?): JSONObject? = when (value) {
        is Boolean -> JSONObject().put("t", "b").put("v", value)
        is Int -> JSONObject().put("t", "i").put("v", value)
        is Long -> JSONObject().put("t", "l").put("v", value)
        is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
        is String -> JSONObject().put("t", "s").put("v", value)
        is Set<*> -> JSONObject().put("t", "a").put("v", JSONArray(value.filterIsInstance<String>()))
        else -> null
    }

    fun write(fs: FileSystemManager, prefs: SharedPreferences, path: String): Boolean = try {
        val settings = JSONObject()
        prefs.all.forEach { (key, value) -> if (key !in EXCLUDED) encode(value)?.let { settings.put(key, it) } }
        val json = JSONObject().put("app", NAME_PREFIX).put("format", FORMAT).put("settings", settings)
        fs.getFile(path).newOutputStream(false).use { it.write(json.toString().toByteArray()) }
        true
    } catch (e: Exception) {
        false
    }

    fun read(fs: FileSystemManager, path: String): JSONObject? = try {
        fs.readNamed(path, NAME_PREFIX, EXTENSION, MAX_BYTES)?.let { JSONObject(it) }
            ?.takeIf { it.optString("app") == NAME_PREFIX && it.optInt("format") in 1..FORMAT }
            ?.getJSONObject("settings")
    } catch (e: Exception) {
        null
    }

    fun apply(prefs: SharedPreferences, settings: JSONObject): Boolean = try {
        val editor = prefs.edit()
        prefs.all.keys.filter { it !in EXCLUDED }.forEach { editor.remove(it) }
        settings.keys().forEach { key ->
            if (key in EXCLUDED) return@forEach
            val entry = settings.getJSONObject(key)
            when (entry.getString("t")) {
                "b" -> editor.putBoolean(key, entry.getBoolean("v"))
                "i" -> editor.putInt(key, entry.getInt("v"))
                "l" -> editor.putLong(key, entry.getLong("v"))
                "f" -> editor.putFloat(key, entry.getDouble("v").toFloat())
                "s" -> editor.putString(key, entry.getString("v"))
                "a" -> editor.putStringSet(key, entry.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        editor.commit()
    } catch (e: Exception) {
        false
    }
}
