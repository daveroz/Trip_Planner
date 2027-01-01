package app.tripplanner.light

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.tripplanner.ui.Ink

/**
 * What goes up under the clock melts: in a strip a little taller than the status bar it is drawn out toward the top edge, runs
 * together and sinks into the dark, each of them easing in from nothing at the strip's foot, so no line shows where it starts.
 * At rest there is none of it: it comes with the finger, all there once the page is 56 dp up. The graphics chip draws it on
 * Android 13 and later; before that the strip only dims.
 */
class Melt {
    private var plain = Build.VERSION.SDK_INT < 33
    private val ways = arrayOfNulls<RuntimeShader>(2)
    private fun eased(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /** Melts the top of what it is on; `scroll`: how far up the page is, in px; `top`: the status bar's height. */
    fun over(scroll: () -> Int, top: Float): Modifier = Modifier.graphicsLayer {
        val much = eased(scroll() / 56.dp.toPx())
        renderEffect = if (plain || much <= 0) null else try { effect(top + 22.dp.toPx(), much, density).asComposeRenderEffect() } catch (e: RuntimeException) { plain = true; null }
    }
    fun dims(scroll: () -> Int, top: Float): Modifier = Modifier.drawWithContent {
        drawContent()
        val much = eased(scroll() / 56.dp.toPx()); val tall = top + 22.dp.toPx()
        if (much > 0) drawRect(Brush.verticalGradient(List(17) { Ink.BG.copy(alpha = .78f * (1 - eased(it / 16f))) }, 0f, tall), size = Size(size.width, tall), alpha = much)
    }
    @RequiresApi(33)
    private fun effect(tall: Float, much: Float, px: Float): RenderEffect {
        fun way(down: Int) = RenderEffect.createRuntimeShaderEffect((ways[down] ?: RuntimeShader(BLUR).also { ways[down] = it }).apply {
            setFloatUniform("tall", tall); setFloatUniform("much", much); setFloatUniform("px", px); setFloatUniform("down", down.toFloat())
        }, "page")
        return RenderEffect.createChainEffect(way(1), way(0))
    }
    companion object {
        /** One way of the blur, the wider the nearer to the top edge; across, each line is also taken from further down the page. */
        const val BLUR = """
            uniform shader page; uniform float tall, much, px, down;
            half4 main(float2 at) {
              float up = 1. - at.y / tall;
              if (up <= 0.) return page.eval(at);
              float wide = 15. * px * much * up * up * up;
              if (down < .5) at.y += .5 * tall * much * up * up;
              if (wide < .2) return page.eval(at);
              float2 step = (down < .5 ? float2(1., 0.) : float2(0., 1.)) * wide * .2;
              half4 sum = half4(0.); float all = 0.;
              for (int i = -13; i <= 13; i++) {
                float w = exp(-.02 * float(i * i));
                float2 q = at + step * float(i);
                sum += page.eval(float2(q.x, max(q.y, .5))) * half(w); all += w;
              }
              return sum / half(all);
            }"""
    }
}
