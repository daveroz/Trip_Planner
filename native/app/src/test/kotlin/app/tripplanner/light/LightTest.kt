package app.tripplanner.light

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The living light, drawn as the phone's graphics chip would: that its shaders work at all, and move. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], application = android.app.Application::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class LightTest {
    private fun draw(w: Int, h: Int, name: String, how: (android.graphics.Canvas) -> Unit): Bitmap {
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1); val node = RenderNode("light").apply { setPosition(0, 0, w, h) }
        how(node.beginRecording()); node.endRecording()
        val r = HardwareRenderer(); r.setSurface(reader.surface); r.setContentRoot(node); r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val p = reader.acquireNextImage().planes[0]; val wide = p.rowStride / p.pixelStride; val all = Bitmap.createBitmap(wide, h, Bitmap.Config.ARGB_8888); all.copyPixelsFromBuffer(p.buffer); r.destroy()
        return Bitmap.createBitmap(all, 0, 0, w, h).also { b -> System.getProperty("trip.out")?.let { o -> File(o, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    }
    private fun Bitmap.look() = (0 until 200).map { getPixel((it * 37) % width, (it * 53) % height) }

    /** The pretend phone's Skia is older than Android 13's, where `ramp.eval(at)` was `sample(ramp, at)`, and it hands a shader none of its values: here they stand in its text. */
    private fun light(vararg values: Pair<String, String>) = Light(RuntimeEnvironment.getApplication()) { text ->
        text.lines().joinToString("\n") { line -> if ("uniform" in line) line else values.fold(Regex("(ramp|grain)\\.eval\\(").replace(line, "sample($1, ")) { l, (name, v) -> Regex("\\b$name\\b").replace(l, v) } }
    }
    @Test fun lives() {
        assertTrue("its shaders are taken", light().works())
        fun silk(t: String) = draw(780, 900, "light-silk$t") { light("unit" to "2.", "t" to t).silk(it, 780f, 900f, 0f) }
        val a = silk("0."); val b = silk("3."); assertTrue("it is drawn", a.look().distinct().size > 20); assertTrue("and moves", a.look() != b.look()); assertTrue(a.look().any { Color.green(it) > 80 })
        for (row in 1..6) assertTrue(draw(692, 202, "light-veil$row") { light("unit" to "2.", "tall" to "202.", "t" to "0.").veil(it, row, 692f, 202f, 0f) }.look().distinct().size > 20)
        for (i in 0 until 6) assertTrue("a section's part of the bar is lit", Light.part(300, 48, Color.rgb(90 + 20 * i, 140, 190)).look().distinct().size > 20)
    }
}
