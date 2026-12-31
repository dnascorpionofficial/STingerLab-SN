package scorpion.stingerlab.sn.store

import com.topjohnwu.superuser.Shell
import scorpion.stingerlab.sn.ShEnv
import scorpion.stingerlab.sn.withNewRootShell
import java.io.File
import java.util.zip.ZipFile

enum class Manager(val label: String) {
    MAGISK("Magisk"),
    KERNELSU("KernelSU"),
    APATCH("APatch"),
}

class ManagerInfo(val type: Manager, val bin: String)

internal fun MutableMap<String, String>.putProp(line: String) {
    val i = line.indexOf('=')
    if (i > 0) put(line.substring(0, i).trim().lowercase(), line.substring(i + 1).trim())
}

object ModuleInstaller {
    private const val MODULES_DIR = "/data/adb/modules"
    const val DISABLE = "disable"
    const val REMOVE = "remove"
    const val DOWNLOAD_FOLDER = "Download/STingerLab-SN"
    const val DOWNLOAD_DIR = "/storage/emulated/0/$DOWNLOAD_FOLDER"

    fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    fun detect(): ManagerInfo? {
        val script = "if [ -x /data/adb/ksud ]; then echo \"ksu /data/adb/ksud\"; " +
            "elif command -v ksud >/dev/null 2>&1; then echo \"ksu \$(command -v ksud)\"; fi; " +
            "if [ -x /data/adb/apd ]; then echo \"ap /data/adb/apd\"; " +
            "elif command -v apd >/dev/null 2>&1; then echo \"ap \$(command -v apd)\"; fi; " +
            "if command -v magisk >/dev/null 2>&1; then echo \"magisk \$(command -v magisk)\"; fi"
        val lines = Shell.cmd(script).exec().out

        fun find(tag: String): String? =
            lines.firstOrNull { it.startsWith("$tag ") }?.substringAfter(' ')?.trim()?.takeIf { it.isNotEmpty() }

        find("ksu")?.let { return ManagerInfo(Manager.KERNELSU, it) }
        find("ap")?.let { return ManagerInfo(Manager.APATCH, it) }
        find("magisk")?.let { return ManagerInfo(Manager.MAGISK, it) }
        return null
    }

    fun command(info: ManagerInfo, zip: String): String {
        val bin = quote(info.bin)
        val path = quote(zip)
        val install = when (info.type) {
            Manager.MAGISK -> "MAGISKTMP=\"\$($bin --path)\" BOOTMODE=true OUTFD=1 ZIPFILE=$path ASH_STANDALONE=1 " +
                "/data/adb/magisk/busybox sh -c '. /data/adb/magisk/util_functions.sh; install_module; exit 0'"
            Manager.KERNELSU -> "$bin module install $path"
            Manager.APATCH -> "$bin module install $path"
        }
        return "${ShEnv.EXPORT}; $install 2>&1"
    }

    fun actionCommand(info: ManagerInfo?, id: String): String {
        val dir = modulePath(id)
        if (info != null && info.type != Manager.MAGISK) {
            return "${ShEnv.EXPORT}; ${quote(info.bin)} module action ${quote(id)} 2>&1"
        }
        return "${ShEnv.EXPORT}; cd $dir && if [ -x /data/adb/magisk/busybox ]; then " +
            "ASH_STANDALONE=1 /data/adb/magisk/busybox sh ./action.sh; else sh ./action.sh; fi 2>&1"
    }

    fun traced(command: String, info: String?, trace: (String) -> Unit, run: () -> Shell.Result): Shell.Result {
        info?.let { trace("$it\n") }
        trace("Command: $command")
        val result = run()
        trace("Exit code: ${result.code}")
        return result
    }

    fun readProps(zip: File): Map<String, String>? = try {
        ZipFile(zip).use { z ->
            val entry = z.getEntry("module.prop") ?: return@use null
            val props = HashMap<String, String>()
            z.getInputStream(entry).bufferedReader().useLines { lines ->
                lines.forEach { props.putProp(it) }
            }
            props
        }
    } catch (e: Exception) {
        null
    }

    fun describe(zip: File, props: Map<String, String> = readProps(zip).orEmpty()): String {
        return "${summary(props)}\nzip = ${zip.name} (${zip.length()} bytes)"
    }

    fun describeInstalled(id: String): String {
        val props = HashMap<String, String>()
        Shell.cmd("cat ${modulePath(id, "module.prop")}").exec().out.forEach { props.putProp(it) }
        return summary(props)
    }

    private fun summary(props: Map<String, String>) =
        "module id = ${props["id"].orEmpty()}\nmodule name = ${props["name"].orEmpty()}\n" +
            "version = ${props["version"].orEmpty()}\nversionCode = ${props["versioncode"].orEmpty()}"

    fun restore(from: String, sha256: String, to: String): Boolean = withNewRootShell {
        val src = quote(from)
        newJob()
            .add("[ -f $src ] && [ \"\$(sha256sum $src | cut -c1-64)\" = ${quote(sha256.lowercase())} ] && cp $src ${quote(to)}")
            .exec().isSuccess
    }

    fun copy(from: String, to: String): Boolean =
        Shell.cmd("mkdir -p ${quote(to.substringBeforeLast('/'))} && cp ${quote(from)} ${quote(to)}").exec().isSuccess

    fun reboot() {
        Shell.cmd("svc power reboot || reboot").exec()
    }

    fun remove(path: String): Boolean = Shell.cmd("rm -f ${quote(path)}").exec().isSuccess

    private fun modulePath(id: String, name: String = "") = quote("$MODULES_DIR/$id" + if (name.isEmpty()) "" else "/$name")

    fun markerCommand(id: String, name: String, on: Boolean) = "${if (on) "touch" else "rm -f"} ${modulePath(id, name)}"

    fun setMarker(id: String, name: String, on: Boolean): Boolean = Shell.cmd(markerCommand(id, name, on)).exec().isSuccess

    fun hasMarker(id: String, name: String): Boolean? =
        Shell.cmd("[ -d ${modulePath(id)} ] && { [ -e ${modulePath(id, name)} ] && echo 1 || echo 0; }").exec().out
            .firstOrNull()?.trim()?.let { it == "1" }
}
