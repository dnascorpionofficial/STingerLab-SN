package scorpion.stingerlab.sn

import android.graphics.Canvas
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import kotlin.math.ceil

@RequiresApi(Build.VERSION_CODES.S)
class GlassBlur(private val host: View, private val source: View, radius: Float) {

    private val node = RenderNode("glass").apply {
        setRenderEffect(RenderEffect.createBlurEffect(radius / DOWNSCALE, radius / DOWNSCALE, Shader.TileMode.CLAMP))
    }
    var frozen = false
    private var recorded = false
    private val hostPos = IntArray(2)
    private val sourcePos = IntArray(2)

    fun draw(canvas: Canvas) {
        if (!canvas.isHardwareAccelerated || source.width == 0 || host.width == 0 || host.height == 0) return
        if (!frozen || !recorded) {
            host.getLocationInWindow(hostPos)
            source.getLocationInWindow(sourcePos)
            val w = ceil(host.width / DOWNSCALE).toInt()
            val h = ceil(host.height / DOWNSCALE).toInt()
            node.setPosition(0, 0, w, h)
            val recording = node.beginRecording(w, h)
            recording.scale(1f / DOWNSCALE, 1f / DOWNSCALE)
            recording.translate((sourcePos[0] - hostPos[0]).toFloat(), (sourcePos[1] - hostPos[1]).toFloat())
            source.draw(recording)
            node.endRecording()
            recorded = true
        }
        canvas.save()
        canvas.scale(DOWNSCALE, DOWNSCALE)
        canvas.drawRenderNode(node)
        canvas.restore()
    }

    private companion object {
        const val DOWNSCALE = 4f
    }
}
