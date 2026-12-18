package scorpion.stingerlab.sn

import android.app.Application
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import com.topjohnwu.superuser.Shell
import java.io.File
import java.util.concurrent.Executors

class App : Application() {
    companion object {
        lateinit var instance: App
            private set
        val executor by lazy { Executors.newCachedThreadPool() }
        val handler = Handler(Looper.getMainLooper())
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        File(cacheDir, "install").listFiles()?.forEach { it.deleteRecursively() }
        AppCompatDelegate.setDefaultNightMode(nightMode(themeMode(getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE))))
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setInitializers(ShEnvInitializer::class.java)
        )
    }
}

const val PREFS_SETTINGS = "settings"
const val KEY_TAB_WEBUI = "tab_webui"
const val KEY_TAB_MODE = "tab_mode"
const val KEY_CONSOLE_MODULES = "console_modules"
const val KEY_ACTION_OFF = "action_off_modules"
const val KEY_WEBUI_OFF = "webui_off_modules"

fun SharedPreferences.isOff(key: String, id: String) = getStringSet(key, null)?.contains(id) == true

const val KEY_THEME_MODE = "theme_mode"
const val THEME_SYSTEM = 0
const val THEME_DARK = 1
const val THEME_LIGHT = 2

fun themeMode(prefs: SharedPreferences): Int = when {
    prefs.contains(KEY_THEME_MODE) -> prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM)
    prefs.contains("dark_mode") -> if (prefs.getBoolean("dark_mode", true)) THEME_DARK else THEME_LIGHT
    else -> THEME_SYSTEM
}

fun nightMode(mode: Int): Int = when (mode) {
    THEME_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
    else -> AppCompatDelegate.MODE_NIGHT_NO
}
