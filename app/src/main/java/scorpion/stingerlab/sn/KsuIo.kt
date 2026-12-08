package scorpion.stingerlab.sn

import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuRandomAccessFile
import com.topjohnwu.superuser.nio.ExtendedFile
import com.topjohnwu.superuser.nio.FileSystemManager
import org.json.JSONArray
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "KsuIo"

private inline fun attempt(block: () -> Boolean) = try {
    block()
} catch (e: Exception) {
    false
}

private fun ExtendedFile.deleteAll(): Boolean {
    if (isDirectory && !isSymlink) listFiles().orEmpty().forEach { it.deleteAll() }
    return delete()
}

private fun ExtendedFile.clearContent() = attempt {
    if (isDirectory) listFiles().orEmpty().all { it.deleteAll() } else {
        newOutputStream(false).close()
        true
    }
}

private fun ExtendedFile.appendStream(): OutputStream {
    val file = SuRandomAccessFile.open(SuFile(path), "rw")
    return try {
        file.seek(file.length())
        object : OutputStream() {
            override fun write(b: Int) = file.write(b)
            override fun write(b: ByteArray, off: Int, len: Int) = file.write(b, off, len)
            override fun close() = file.close()
        }
    } catch (e: Exception) {
        file.close()
        throw e
    }
}

private fun ExtendedFile.bufferedOutput(append: Boolean): OutputStream =
    BufferedOutputStream(if (append) appendStream() else newOutputStream(false), 64 * 1024)

class StreamTable {
    private val streams = ConcurrentHashMap<String, Closeable>()

    fun open(factory: () -> Closeable): String = try {
        UUID.randomUUID().toString().also { streams[it] = factory() }
    } catch (e: Exception) {
        Log.e(TAG, "open failed", e)
        ""
    }

    @Suppress("UNCHECKED_CAST")
    fun <S, R> call(id: String, fallback: R, block: (S) -> R): R {
        val stream = streams[id] ?: return fallback
        return try {
            synchronized(stream) { block(stream as S) }
        } catch (e: Exception) {
            Log.e(TAG, "stream call failed", e)
            fallback
        }
    }

    fun close(id: String): Boolean {
        val stream = streams.remove(id) ?: return false
        return try {
            synchronized(stream) { stream.close() }
            true
        } catch (e: Exception) {
            Log.e(TAG, "close failed", e)
            false
        }
    }

    fun closeAll() = streams.keys.toList().forEach(::close)
}

class KsuIo(private val fs: FileSystemManager) {
    private val streams = StreamTable()
    private val fileInputStream = FileInputStreamInterface(fs, streams)
    private val fileOutputStream = FileOutputStreamInterface(fs, streams)
    private val randomAccessFile = RandomAccessFileInterface(streams)

    @JavascriptInterface
    fun version(): Int = 1

    @JavascriptInterface
    fun File(path: String) = FileInterface(fs.getFile(path), streams)

    @JavascriptInterface
    fun FileInputStream() = fileInputStream

    @JavascriptInterface
    fun FileOutputStream() = fileOutputStream

    @JavascriptInterface
    fun RandomAccessFile() = randomAccessFile

    fun closeAll() = streams.closeAll()
}

class FileInterface(private val file: ExtendedFile, private val streams: StreamTable) {
    @JavascriptInterface
    fun exists() = file.exists()

    @JavascriptInterface
    fun isFile() = file.isFile

    @JavascriptInterface
    fun isDirectory() = file.isDirectory

    @JavascriptInterface
    fun canRead() = file.canRead()

    @JavascriptInterface
    fun canWrite() = file.canWrite()

    @JavascriptInterface
    fun canExecute() = file.canExecute()

    @JavascriptInterface
    fun createNewFile() = attempt { file.createNewFile() }

    @JavascriptInterface
    fun delete() = file.delete()

    @JavascriptInterface
    fun deleteRecursive() = file.deleteAll()

    @JavascriptInterface
    fun mkdir() = file.mkdir()

    @JavascriptInterface
    fun mkdirs() = file.mkdirs()

    @JavascriptInterface
    fun renameTo(destPath: String) = file.renameTo(File(destPath))

    @JavascriptInterface
    fun list(): String = JSONArray(file.list()?.toList().orEmpty()).toString()

    @JavascriptInterface
    fun listFiles(): String = JSONArray(file.listFiles()?.map { it.path }.orEmpty()).toString()

    @JavascriptInterface
    fun length() = file.length()

    @JavascriptInterface
    fun lastModified() = file.lastModified()

    @JavascriptInterface
    fun setLastModified(time: Long) = file.setLastModified(time)

    @JavascriptInterface
    fun getAbsolutePath(): String = file.absolutePath

    @JavascriptInterface
    fun getCanonicalPath(): String = runCatching { file.canonicalPath }.getOrDefault(file.path)

    @JavascriptInterface
    fun getParent(): String? = file.parent

    @JavascriptInterface
    fun getPath(): String = file.path

    @JavascriptInterface
    fun getName(): String = file.name

    @JavascriptInterface
    fun isHidden() = file.isHidden

    @JavascriptInterface
    fun isBlock() = file.isBlock

    @JavascriptInterface
    fun isCharacter() = file.isCharacter

    @JavascriptInterface
    fun isSymlink() = file.isSymlink

    @JavascriptInterface
    fun createNewSymlink(target: String) = attempt { file.createNewSymlink(target) }

    @JavascriptInterface
    fun createNewLink(existing: String) = attempt { file.createNewLink(existing) }

    @JavascriptInterface
    fun clear() = file.clearContent()

    @JavascriptInterface
    fun setReadOnly() = file.setReadOnly()

    @JavascriptInterface
    fun setReadable(readable: Boolean, ownerOnly: Boolean) = file.setReadable(readable, ownerOnly)

    @JavascriptInterface
    fun setWritable(writable: Boolean, ownerOnly: Boolean) = file.setWritable(writable, ownerOnly)

    @JavascriptInterface
    fun setExecutable(executable: Boolean, ownerOnly: Boolean) = file.setExecutable(executable, ownerOnly)

    @JavascriptInterface
    fun getFreeSpace() = file.freeSpace

    @JavascriptInterface
    fun getTotalSpace() = file.totalSpace

    @JavascriptInterface
    fun getUsableSpace() = file.usableSpace

    @JavascriptInterface
    fun newInputStream(): String = streams.open { file.newInputStream() }

    @JavascriptInterface
    fun newOutputStream(): String = newOutputStream(false)

    @JavascriptInterface
    fun newOutputStream(append: Boolean): String = streams.open { file.bufferedOutput(append) }

    @JavascriptInterface
    override fun toString(): String = file.path
}

class FileInputStreamInterface(private val fs: FileSystemManager, private val streams: StreamTable) {
    @JavascriptInterface
    fun open(path: String): String = streams.open { fs.getFile(path).newInputStream() }

    @JavascriptInterface
    fun read(id: String): String = streams.call<InputStream, String>(id, "") { encode(it.readBytes()) }

    @JavascriptInterface
    fun read(id: String, maxBytes: Int): String = streams.call<InputStream, String>(id, "") { stream ->
        val buffer = ByteArray(maxBytes)
        var count = 0
        while (count < maxBytes) {
            val n = stream.read(buffer, count, maxBytes - count)
            if (n < 0) break
            count += n
        }
        encode(buffer.copyOf(count))
    }

    @JavascriptInterface
    fun available(id: String): Int = streams.call<InputStream, Int>(id, 0) { it.available() }

    @JavascriptInterface
    fun close(id: String) = streams.close(id)
}

class FileOutputStreamInterface(private val fs: FileSystemManager, private val streams: StreamTable) {
    @JavascriptInterface
    fun open(path: String, append: Boolean): String = streams.open { fs.getFile(path).bufferedOutput(append) }

    @JavascriptInterface
    fun open(path: String): String = open(path, false)

    @JavascriptInterface
    fun writeByte(id: String, b: Int): Boolean = streams.call<OutputStream, Boolean>(id, false) { it.write(b); true }

    @JavascriptInterface
    fun write(id: String, base64: String): Boolean =
        streams.call<OutputStream, Boolean>(id, false) { it.write(Base64.decode(base64, Base64.NO_WRAP)); true }

    @JavascriptInterface
    fun flush(id: String): Boolean = streams.call<OutputStream, Boolean>(id, false) { it.flush(); true }

    @JavascriptInterface
    fun close(id: String) = streams.close(id)
}

class RandomAccessFileInterface(private val streams: StreamTable) {
    private fun <R> op(id: String, fallback: R, block: (SuRandomAccessFile) -> R) = streams.call(id, fallback, block)

    @JavascriptInterface
    fun open(path: String, mode: String): String = streams.open { SuRandomAccessFile.open(SuFile(path), mode) }

    @JavascriptInterface
    fun read(id: String): Int = op(id, -1) { it.read() }

    @JavascriptInterface
    fun readBytes(id: String, len: Int): String = op(id, "") {
        val buffer = ByteArray(len)
        encode(buffer.copyOf(maxOf(it.read(buffer, 0, len), 0)))
    }

    @JavascriptInterface
    fun readBoolean(id: String): Boolean = op(id, false) { it.readBoolean() }

    @JavascriptInterface
    fun readByte(id: String): Int = op(id, 0) { it.readByte().toInt() }

    @JavascriptInterface
    fun readInt(id: String): Int = op(id, 0) { it.readInt() }

    @JavascriptInterface
    fun readLong(id: String): Long = op(id, 0L) { it.readLong() }

    @JavascriptInterface
    fun readShort(id: String): Int = op(id, 0) { it.readShort().toInt() }

    @JavascriptInterface
    fun readFloat(id: String): Float = op(id, 0f) { it.readFloat() }

    @JavascriptInterface
    fun readDouble(id: String): Double = op(id, 0.0) { it.readDouble() }

    @JavascriptInterface
    fun readUTF(id: String): String = op(id, "") { it.readUTF() }

    @JavascriptInterface
    fun readLine(id: String): String? = op<String?>(id, null) { it.readLine() }

    @JavascriptInterface
    fun write(id: String, b: Int) = op(id, Unit) { it.write(b) }

    @JavascriptInterface
    fun writeBase64(id: String, data: String) = op(id, Unit) { it.write(Base64.decode(data, Base64.NO_WRAP)) }

    @JavascriptInterface
    fun writeBoolean(id: String, v: Boolean) = op(id, Unit) { it.writeBoolean(v) }

    @JavascriptInterface
    fun writeByte(id: String, v: Int) = op(id, Unit) { it.writeByte(v) }

    @JavascriptInterface
    fun writeInt(id: String, v: Int) = op(id, Unit) { it.writeInt(v) }

    @JavascriptInterface
    fun writeLong(id: String, v: Long) = op(id, Unit) { it.writeLong(v) }

    @JavascriptInterface
    fun writeShort(id: String, v: Int) = op(id, Unit) { it.writeShort(v) }

    @JavascriptInterface
    fun writeFloat(id: String, v: Float) = op(id, Unit) { it.writeFloat(v) }

    @JavascriptInterface
    fun writeDouble(id: String, v: Double) = op(id, Unit) { it.writeDouble(v) }

    @JavascriptInterface
    fun writeUTF(id: String, str: String) = op(id, Unit) { it.writeUTF(str) }

    @JavascriptInterface
    fun seek(id: String, pos: Long): Boolean = op(id, false) { it.seek(pos); true }

    @JavascriptInterface
    fun getFilePointer(id: String): Long = op(id, -1L) { it.filePointer }

    @JavascriptInterface
    fun length(id: String): Long = op(id, -1L) { it.length() }

    @JavascriptInterface
    fun setLength(id: String, newLength: Long): Boolean = op(id, false) { it.setLength(newLength); true }

    @JavascriptInterface
    fun close(id: String) = streams.close(id)
}

private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
