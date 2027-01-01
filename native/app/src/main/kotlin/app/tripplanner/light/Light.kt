package app.tripplanner.light

import android.annotation.TargetApi
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import app.tripplanner.R
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The app's light, alive (js/light.js, whose sums these are). Behind the top of every page it is silk: long folds falling side by side,
 * navy, then a line of soft yellow, then ochre in their heart, swaying where they are, each at its own pace, so it never repeats. On the
 * open section's total two soft swirls in its colour sway where they are, quieter behind the words. The grain over them (tools/grain.py)
 * gives the light a little more or less, as spray does, and holds still while the light moves under it. The graphics chip draws them on
 * Android 13 and later; before that, they are the web app's still pictures of them.
 */
class Light(private val c: Context, private val said: (String) -> String = { it }) {
    private val alive = Build.VERSION.SDK_INT >= 33
    private val grain by lazy { load(R.drawable.grain) }
    private val stills = HashMap<String, Bitmap>()
    private fun load(id: Int) = BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inScaled = false })
    private fun still(name: String) = stills.getOrPut(name) { c.assets.open("light/$name.webp").use(BitmapFactory::decodeStream) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val from = Math.random() * 900 // it begins at some other moment each time
    private val silk by lazy { if (alive) make(SILK, 0) else null }
    private val veils = arrayOfNulls<RuntimeShader>(7)

    @TargetApi(33)
    private fun make(text: String, row: Int): RuntimeShader? = try {
        RuntimeShader(said(FILM + text)).apply {
            setInputShader("ramp", BitmapShader(Bitmap.createBitmap(blend(row), 256, 1, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            setInputShader("grain", BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { filterMode = BitmapShader.FILTER_MODE_NEAREST })
        }
    } catch (e: RuntimeException) { Log.w("Light", e); null } // a phone that won't have it: the still picture

    internal fun works() = alive && silk != null && make(VEIL, 1) != null

    /** The silk, from the canvas's origin, `w` wide, down to `h`, at a moment (seconds). */
    fun silk(canvas: Canvas, w: Float, h: Float, t: Float) {
        val s = silk
        if (alive && s != null) { s.setFloatUniform("unit", w / 390); s.setFloatUniform("t", (from + t).toFloat()); draw(canvas, s, 0f, 0f, w, h) }
        else still("ground").let { b -> canvas.save(); canvas.clipRect(0f, 0f, w, h); canvas.drawBitmap(b, null, RectF(0f, 0f, w, w * b.height / b.width), paint); canvas.restore() }
    }
    /** A section's light: `row` 1 to 6, in the sections' order. */
    fun veil(canvas: Canvas, row: Int, w: Float, h: Float, t: Float) {
        val s = if (alive) veils[row] ?: make(VEIL, row).also { veils[row] = it } else null
        if (alive && s != null) { s.setFloatUniform("unit", w / 346); s.setFloatUniform("tall", h); s.setFloatUniform("t", t); draw(canvas, s, 0f, 0f, w, h) }
        else canvas.drawBitmap(still("veil-" + listOf("flights", "stays", "food", "transit", "experiences", "insurance")[row - 1]), null, RectF(0f, 0f, w, h), paint)
    }
    private val live = Paint()
    private fun draw(canvas: Canvas, s: Shader, x: Float, y: Float, to: Float, foot: Float) { live.shader = s; canvas.drawRect(x, y, to, foot, live) }

    companion object {
        /** What each light is, from none to the most: the page's silk; then each section's, through its colour and back. */
        private val HEAT = listOf(0f to 0x050911, .20f to 0x08142A, .31f to 0x11356A, .395f to 0x3A78BE, .43f to 0xA3C0BC, .47f to 0xFFE08E, .55f to 0xF8C660, .635f to 0xBE8322, .74f to 0x5C3A0C, .85f to 0x140D05)
        private val SECTIONS = listOf(
            listOf(0x121921, 0x1C2734, 0x3A516B, 0x93AECD, 0x648BB8, 0x263546, 0x121921), listOf(0x1C120C, 0x2B1C12, 0x593925, 0xB89279, 0x996340, 0x3A2618, 0x1C120C),
            listOf(0x1F1D11, 0x302E1B, 0x635F38, 0xC4BF90, 0xAAA360, 0x413E24, 0x1F1D11), listOf(0x0A1716, 0x102422, 0x214B47, 0x74A8A2, 0x39827A, 0x16312E, 0x0A1716),
            listOf(0x24181E, 0x38252E, 0x734D5F, 0xD8A9BF, 0xC784A4, 0x4C323E, 0x24181E), listOf(0x191816, 0x272622, 0x514E46, 0xAFAAA1, 0x8C8679, 0x35332E, 0x191816)).map { row -> listOf(HEAT[0]) + listOf(.18f, .34f, .50f, .62f, .75f, .90f, 1f).zip(row) }
        /** A row of them as one continuous blend, 256 steps, smoothed so that no colour leaves a ring. */
        fun blend(row: Int): IntArray {
            val stops = if (row == 0) HEAT else SECTIONS[row - 1]; val soft = if (row > 0) .0356 else .0309
            fun part(c: Int, k: Int) = (c shr (16 - 8 * k) and 255).toDouble()
            fun at(x: Double, k: Int): Double {
                val n = stops.indexOfFirst { it.first >= x }
                if (n == 0) return part(stops[0].second, k); if (n < 0) return part(stops.last().second, k)
                val a = stops[n - 1]; val b = stops[n]
                return part(a.second, k) + (part(b.second, k) - part(a.second, k)) * (x - a.first) / (b.first - a.first)
            }
            val weights = List(61) { val d = -3 + it * .1; d to exp(-d * d / 2) }; val all = weights.sumOf { it.second }
            return IntArray(256) { i -> (0..2).fold(0xFF) { out, k -> out shl 8 or Math.round(weights.sumOf { (d, w) -> w * at(i / 255.0 + d * soft, k) } / all).toInt() } }
        }

        private const val FILM = """
            uniform shader ramp; uniform shader grain; uniform float unit; // unit: one of the picture's units, in pixels
            half3 film(float v, float2 at) { // the light's colour, where the grain gives it a little more or less light, or a speck of the next colour
              v += (grain.eval(floor(at * 3. / unit) + .5).r - .5) * .30;
              return ramp.eval(float2(clamp(v, 0., 1.) * 255. + .5, .5)).rgb;
            }
"""
        // long folds falling side by side, each with its own sway, width and light: softly ended under it, melting longer over it
        private const val SILK = """
            uniform float t;
            float hash(float3 p) { p = fract(p * .1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
            half4 main(float2 xy) {
              float2 at = floor(xy) + .5, q = at / unit;
              float2 r = float2(q.x * .921 + q.y * .389, q.y * .921 - q.x * .389); // x along the folds, y across them
              float v = 0., first = floor(r.y / 118.);
              for (int n = -1; n < 4; n++) { // the ones near enough to be seen here
                float i = first + float(n), h = hash(float3(i + 20., 3., 7.)), g = hash(float3(i + 20., 9., 2.));
                float a = r.x * (.0085 + .003 * h) + 6.28 * g + t * (.29 + .14 * h), b = r.x * .0047 + 2.6 * i - t * .24;
                float lean = 20. * (.0085 * cos(a) + .0037 * cos(b));
                float d = (r.y - (i + .35 * (h - .5)) * 118. - 20. * (sin(a) + .8 * sin(b))) / sqrt(1. + lean * lean);
                float on = .42 + .58 * (.5 + .5 * sin(r.x * .0105 + 4. * g + 1.9 * i + t * .31));
                v = max(v, (.5 + .16 * g) * on * exp(-pow(abs(d) / (d > 0. ? 30. * (.8 + .5 * h) : 62. * (.8 + .5 * g)), d > 0. ? 1.7 : 1.4)));
              }
              return half4(film(.10 + .92 * v, at) * half(.66 + .34 * smoothstep(14., 50., q.y)), 1.); // quieter behind the clock
            }"""
        // two soft swirls over the whole card; its units are 346 across and 101 down
        private const val VEIL = """
            uniform float t, tall;
            float swirl(float2 q, float4 a, float4 s) { // from a.xy to a.zw, rising as an S; s: its peak, its soft edge, its longer melt, how far it curls
              float u = (q.x - a.x) / (a.z - a.x), k = clamp(u, 0., 1.), lean = ((a.w - a.y) * 6. * k * (1. - k) + 6.2832 * s.w * cos(6.2832 * k)) / (a.z - a.x);
              float d = (q.y - mix(a.y, a.w, k * k * (3. - 2. * k)) - s.w * sin(6.2832 * k)) / sqrt(1. + lean * lean);
              float on = smoothstep(-.05, .35, u) * (1. - smoothstep(.7, 1.08, u)), w = 1. + .8 * (1. - on);
              return s.x * on * exp(-pow(abs(d) / ((d > 0. ? s.y : s.z) * w), d > 0. ? 1.7 : 1.4));
            }
            half4 main(float2 xy) {
              float2 at = floor(xy) + .5, q = at / unit; q.y *= 101. / (tall / unit);
              float2 a = q + float2(12. * sin(t * .31 + q.y * .02), 7. * sin(t * .43 + q.x * .013) + 3. * sin(t * .29 - q.x * .021));
              float2 b = q + float2(12. * sin(t * .27 + 2. - q.y * .02), 7. * sin(t * .37 + 1.7 + q.x * .012) + 3. * sin(t * .33 + q.x * .023));
              float v = max(swirl(a, float4(20., -10., 450., 66.), float4(.61, 24., 42., -20.)), swirl(b, float4(-110., 34., 330., 112.), float4(.58, 23., 42., 18.)));
              v *= mix(.68, 1., smoothstep(215., 320., q.x)) * (1. - .4 * smoothstep(58., 78., q.y)); // quieter behind the words and the bar
              return half4(film(v, at), 1.);
            }"""

        private val YELLOW = intArrayOf(0xFF, 0xE0, 0x8E)
        /**
         * A part of a trip's thick bar: lit from its left in its own colour and dark toward its right, where a line in that colour ends it, with a sprayed
         * grain of the light's own steps, its brightest specks soft yellow. Painted once at its very size (px), the same each time (js/light.js, paint).
         */
        fun part(w: Int, h: Int, color: Int): Bitmap {
            val own = intArrayOf(color shr 16 and 255, color shr 8 and 255, color and 255); val full = if (own.max() > 195) .9 else 1.0 // the palest let down a little
            val steps = listOf(.1, .17, .36, .74 * full, full).map { k -> DoubleArray(3) { own[it] * k } } + DoubleArray(3) { own[it] * .6 + YELLOW[it] * .4 } + List(2) { DoubleArray(3) { YELLOW[it].toDouble() } }
            val out = IntArray(w * h); val line = w - maxOf(1, Math.round(h / 12f))
            for (y in 0 until h) {
                var seed = (y + 1) * 7919; var speck = 0.0
                fun chance(): Double { seed += 0x6D2B79F5; var n = (seed xor (seed ushr 15)) * (1 or seed); n = (n + (n xor (n ushr 7)) * (61 or n)) xor n; return ((n xor (n ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0 }
                for (x in 0 until w) {
                    val light = 14 * (.05 + .265 * (1 - x / w.toDouble()).pow(1.25)); val grain = chance() + chance() + chance() - 1.5
                    speck = if (chance() < .05) chance() else speck * .45
                    val v = (light + grain * .55 + speck * 1.5 * light / 4.4).coerceIn(0.0, 6.9); val i = v.toInt()
                    out[y * w + x] = (0..2).fold(0xFF) { c, k -> c shl 8 or (if (x >= line) own[k] * full else steps[i][k] + (steps[i + 1][k] - steps[i][k]) * (v - i)).roundToInt().coerceIn(0, 255) }
                }
            }
            return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        }
    }
}
