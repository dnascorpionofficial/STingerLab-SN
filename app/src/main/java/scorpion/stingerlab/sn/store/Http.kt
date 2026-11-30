package scorpion.stingerlab.sn.store

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class DownloadCancelled : IOException("cancelled")

object Http {
    private const val USER_AGENT = "STingerLab-SN"

    private fun open(url: String, timeout: Int, connect: Int = timeout): HttpURLConnection {
        val u = URL(url)
        if (u.protocol != "https" && u.protocol != "http") throw IOException("Unsupported URL")
        val c = u.openConnection() as HttpURLConnection
        c.connectTimeout = connect
        c.readTimeout = timeout
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", USER_AGENT)
        return c
    }

    private val warmed = HashSet<String>()

    fun warm(url: String) {
        val host = runCatching { URL(url).host }.getOrNull() ?: return
        if (!synchronized(warmed) { warmed.add(host) }) return
        runCatching {
            val c = open(url, 20000, 5000)
            c.requestMethod = "HEAD"
            c.responseCode
            c.disconnect()
        }
    }

    fun bytes(url: String, maxBytes: Int, timeout: Int = 15000): ByteArray {
        val c = open(url, timeout)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (out.size() + n > maxBytes) throw IOException("Response too large")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally {
            c.disconnect()
        }
    }

    fun text(url: String, maxBytes: Int = 8 * 1024 * 1024, timeout: Int = 15000): String =
        String(bytes(url, maxBytes, timeout), Charsets.UTF_8)

    fun <T> retrying(attempts: Int, delayMs: Long, block: () -> T): T {
        var attempt = 1
        while (true) {
            try {
                return block()
            } catch (e: IOException) {
                if (e is DownloadCancelled || attempt++ >= attempts) throw e
                Thread.sleep(delayMs)
            }
        }
    }

    fun download(
        url: String,
        dest: File,
        cancelled: () -> Boolean,
        progress: (done: Long, total: Long) -> Unit,
    ): String {
        val c = open(url, 20000, 5000)
        c.setRequestProperty("Accept-Encoding", "identity")
        val part = File(dest.parentFile, dest.name + ".part")
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            progress(0, total)
            val md = MessageDigest.getInstance("SHA-256")
            dest.parentFile?.mkdirs()
            var done = 0L
            var lastReport = 0L
            c.inputStream.use { input ->
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) throw DownloadCancelled()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        val now = System.nanoTime()
                        if (now - lastReport > 80_000_000L) {
                            lastReport = now
                            progress(done, total)
                        }
                    }
                }
            }
            progress(done, total)
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IOException("Could not save the file")
            return md.digest().joinToString("") { "%02x".format(it) }
        } finally {
            c.disconnect()
            part.delete()
        }
    }
}
