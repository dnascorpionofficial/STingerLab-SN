package scorpion.stingerlab.sn

import android.graphics.Canvas
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.S)
class GlassBlur(private val host: View, private val source: View, radius: Float) {

    private val node = RenderNode("glass").apply {
        setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
    }
    private val hostPos = IntArray(2)
    private val sourcePos = IntArray(2)

    fun draw(canvas: Canvas) {
        if (!canvas.isHardwareAccelerated || source.width == 0 || host.width == 0 || host.height == 0) return
        host.getLocationInWindow(hostPos)
        source.getLocationInWindow(sourcePos)
        node.setPosition(0, 0, host.width, host.height)
        val recording = node.beginRecording(host.width, host.height)
        recording.translate((sourcePos[0] - hostPos[0]).toFloat(), (sourcePos[1] - hostPos[1]).toFloat())
        source.draw(recording)
        node.endRecording()
        canvas.drawRenderNode(node)
    }
}
