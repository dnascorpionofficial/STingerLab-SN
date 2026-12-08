package scorpion.stingerlab.sn

import com.topjohnwu.superuser.Shell
import scorpion.stingerlab.sn.store.ModuleInstaller.quote

internal const val ORIGINAL_SUFFIX = ".original"

internal fun isOriginalName(name: String) = name.length > ORIGINAL_SUFFIX.length && name.endsWith(ORIGINAL_SUFFIX)

internal fun ensureOriginalBackup(path: String): Boolean {
    if (isOriginalName(path)) return true
    val backup = quote(path + ORIGINAL_SUFFIX)
    return Shell.cmd("[ -e $backup ] || cp -p ${quote(path)} $backup").exec().isSuccess
}
