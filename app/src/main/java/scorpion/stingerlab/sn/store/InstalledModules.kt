package scorpion.stingerlab.sn.store

import com.topjohnwu.superuser.Shell

object InstalledModules {
    private const val DIR = "/data/adb/modules"

    fun key(id: String) = id.trimStart('.')

    fun read(): List<InstalledModule> {
        val script = "for d in $DIR/*/ $DIR/.[!.]*/; do p=\"\$d/module.prop\"; " +
            "if [ ! -f \"\$p\" ]; then case \"\$d\" in $DIR/.*) for q in \"\$d\"*/module.prop \"\$d\"*/*/module.prop; do [ -f \"\$q\" ] && p=\"\$q\" && break; done;; *) continue;; esac; fi; " +
            "[ -f \"\$p\" ] || continue; m=\$(dirname \"\$p\"); " +
            "echo \"@@ID:\$(basename \"\$d\")\"; " +
            "[ -e \"\$m/disable\" ] && echo '@@DISABLED'; " +
            "[ -e \"\$m/remove\" ] && echo '@@REMOVE'; " +
            "[ -d \"\$m/webroot\" ] && echo '@@WEBUI'; " +
            "u=\$( { [ -f \"\$m/update\" ] && stat -c %Y \"\$m/update\"; stat -c %Y \"${PendingReboot.STAGING_DIR}/\$(basename \"\$d\")\"; } 2>/dev/null | sort -n | tail -n 1 ); " +
            "[ -n \"\$u\" ] && echo \"@@UPDATED:\$u\"; " +
            "cat \"\$p\"; echo; done"
        val lines = Shell.cmd(script).exec().out
        val toggled = PendingReboot.toggled()
        val result = ArrayList<InstalledModule>()
        var id: String? = null
        var props = HashMap<String, String>()
        var disabled = false
        var removing = false
        var webui = false
        var updated = 0L

        fun flush() {
            val cur = id ?: return
            result.add(
                InstalledModule(
                    id = cur,
                    name = props["name"].orEmpty().ifEmpty { cur },
                    author = props["author"].orEmpty(),
                    description = props["description"].orEmpty(),
                    version = props["version"].orEmpty(),
                    versionCode = props["versioncode"]?.toLongOrNull() ?: 0L,
                    updateJson = props["updatejson"].orEmpty(),
                    disabled = disabled,
                    removing = removing,
                    pendingReboot = PendingReboot.isFreshSeconds(updated) || removing || cur in toggled,
                    hasWebUI = webui,
                )
            )
            id = null
            props = HashMap()
            disabled = false
            removing = false
            webui = false
            updated = 0L
        }

        for (line in lines) {
            when {
                line.startsWith("@@ID:") -> {
                    flush()
                    id = line.removePrefix("@@ID:").trim()
                }
                line == "@@DISABLED" -> disabled = true
                line == "@@REMOVE" -> removing = true
                line == "@@WEBUI" -> webui = true
                line.startsWith("@@UPDATED:") -> updated = line.removePrefix("@@UPDATED:").trim().toLongOrNull() ?: 0L
                else -> props.putProp(line)
            }
        }
        flush()
        return result
    }
}
