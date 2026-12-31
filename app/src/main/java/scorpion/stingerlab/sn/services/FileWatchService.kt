package scorpion.stingerlab.sn.services

import android.content.Intent
import android.os.Build
import android.os.FileObserver
import android.os.IBinder
import android.os.RemoteException
import com.topjohnwu.superuser.ipc.RootService
import scorpion.stingerlab.sn.IFileChangeListener
import scorpion.stingerlab.sn.IFileWatcher
import java.io.File

private const val MASK = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO or FileObserver.CREATE
private const val MAX_DEPTH = 6
private const val MAX_DIRS = 100
private val WATCHED = setOf("html", "htm", "js", "mjs", "css")

class FileWatchService : RootService() {

    override fun onBind(intent: Intent): IBinder = Stub()

    private class Stub : IFileWatcher.Stub() {
        private val watches = HashMap<IBinder, List<FileObserver>>()

        override fun start(root: String, listener: IFileChangeListener) {
            stop(listener)
            val rootDir = File(root)
            val dirs = rootDir.walkTopDown().maxDepth(MAX_DEPTH)
                .filter { it.isDirectory }.take(MAX_DIRS).toList()
            val observers = dirs.map { dir ->
                val prefix = dir.relativeTo(rootDir).path
                observe(dir) { path ->
                    if (path == null || path.substringAfterLast('.', "").lowercase() !in WATCHED) return@observe
                    try {
                        listener.onChanged(if (prefix.isEmpty()) path else "$prefix/$path")
                    } catch (_: RemoteException) {
                        stop(listener)
                    }
                }
            }
            synchronized(watches) { watches[listener.asBinder()] = observers }
            observers.forEach { it.startWatching() }
        }

        override fun stop(listener: IFileChangeListener) {
            val observers = synchronized(watches) { watches.remove(listener.asBinder()) } ?: return
            observers.forEach { it.stopWatching() }
        }

        private fun observe(dir: File, handle: (String?) -> Unit): FileObserver =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                object : FileObserver(dir, MASK) {
                    override fun onEvent(event: Int, path: String?) = handle(path)
                }
            } else {
                @Suppress("DEPRECATION")
                object : FileObserver(dir.path, MASK) {
                    override fun onEvent(event: Int, path: String?) = handle(path)
                }
            }
    }
}
