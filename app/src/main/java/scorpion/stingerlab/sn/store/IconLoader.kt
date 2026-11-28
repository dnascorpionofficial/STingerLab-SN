package scorpion.stingerlab.sn.store

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.ImageView
import scorpion.stingerlab.sn.App

object IconLoader {
    private const val MAX_BYTES = 2 * 1024 * 1024
    private const val TARGET_PX = 160
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val failed = HashSet<String>()

    fun load(view: ImageView, url: String, fallback: Int, onLoaded: (() -> Unit)? = null) {
        view.tag = url
        if (url.isEmpty()) {
            view.setImageResource(fallback)
            return
        }
        val hit = cache.get(url)
        if (hit != null) {
            view.setImageBitmap(hit)
            onLoaded?.invoke()
            return
        }
        view.setImageResource(fallback)
        if (synchronized(failed) { url in failed }) return
        App.executor.execute {
            val bmp = try {
                decode(Http.bytes(url, MAX_BYTES, 10000))
            } catch (e: Exception) {
                null
            }
            if (bmp == null) {
                synchronized(failed) { failed.add(url) }
                return@execute
            }
            cache.put(url, bmp)
            App.handler.post {
                if (view.tag == url) {
                    view.setImageBitmap(bmp)
                    onLoaded?.invoke()
                }
            }
        }
    }

    fun decode(data: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= TARGET_PX) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
    }
}
