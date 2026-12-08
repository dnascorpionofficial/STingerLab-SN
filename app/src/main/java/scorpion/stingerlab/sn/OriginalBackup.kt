package scorpion.stingerlab.sn

import com.topjohnwu.superuser.Shell
import scorpion.stingerlab.sn.store.ModuleInstaller.quote

internal const val ORIGINAL_SUFFIX = ".original"
internal const val ORIGINAL_COLOR = 0xFFF57C00.toInt()

internal fun isOriginalName(name: String) = name.length > ORIGINAL_SUFFIX.length && name.endsWith(ORIGINAL_SUFFIX)

internal fun ensureOriginalBackup(path: String): Boolean {
    if (isOriginalName(path)) return true
    val backup = quote(path + ORIGINAL_SUFFIX)
    return Shell.cmd("[ -e $backup ] || cp -p ${quote(path)} $backup").exec().isSuccess
}

internal fun restoreOriginal(path: String): Boolean =
    isOriginalName(path) && Shell.cmd("mv -f ${quote(path)} ${quote(path.removeSuffix(ORIGINAL_SUFFIX))}").exec().isSuccess

internal fun deleteOriginal(path: String): Boolean =
    isOriginalName(path) && Shell.cmd("rm -f ${quote(path)}").exec().isSuccess
