package app.tripplanner.ui

import android.content.res.AssetManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.tripplanner.model.Cat
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * The planner's look, as css/app.css has it. 60: a navy let down almost to black. 30: ecru, for words and figures. 10: ochre,
 * for what is chosen and the one filled button. Rust warns, and nothing else. Only the six sections have more colours.
 */
object Ink {
    val BG = Color(0xFF02040B); val CARD = Color(0xFF060B14); val GROUND = Color(0xFF0E141E); val RAISED = Color(0xFF131A24)
    val CHOSEN = Color(0xFF1F2630); val PICKED = Color(0xFF303743); val PRESS = GROUND
    val DIV = Color(0xFF151C26); val EDGE = CHOSEN; val TRACK = Color(0xFF212933); val RING = Color(0xFF4B525F)
    val ECRU = Color(0xFFE9E0D0); val SOFT = Color(0xFFBDB6A9); val LABEL = Color(0xFF9C958A); val TICK = Color(0xFF7F796F)
    val ACCENT = Color(0xFFAF9967); val FILL = Color(0xFF745D2B); val HELD = Color(0xFF544018); val RESTS = Color(0xFF36290E)
    val SHORT = Color(0xFFC18B68); val OK = Color(0xFFAAA58C)
    /** What is paid before you go, and there: one green, light and deep. */
    val BEFORE = Color(0xFF76A375); val THERE = Color(0xFF4A7650)
}

/** A section's sign and its family of colours, light to dark: `lamp` stands for it on the trip's bars, `bar` on its own costs' thin ones, and each of its costs takes a step. */
enum class Tone(val sign: Sign, val lamp: Color, val bar: Color, private vararg val shades: Int) {
    NAVY(Sign.PLANE, Color(0xFF648BB8), Color(0xFF83A2C6), 0xA5BCD6, 0x83A2C6, 0x648BB8, 0x445F7D), SAND(Sign.BED, Color(0xFF996340), Color(0xFFAD8266), 0xC4A590, 0xAD8266, 0x996340, 0x68432C),
    OLIVE(Sign.DINING, Color(0xFFAAA360), Color(0xFFBBB580), 0xCECAA3, 0xBBB580, 0xAAA360, 0x746F41), SPRUCE(Sign.TRANSIT, Color(0xFF39827A), Color(0xFF619B95), 0x8CB7B2, 0x619B95, 0x39827A, 0x275853),
    PLUM(Sign.TICKET, Color(0xFFC784A4), Color(0xFFD29DB6), 0xDFB8CA, 0xD29DB6, 0xC784A4, 0x875A70), STONE(Sign.SHIELD, Color(0xFF8C8679), Color(0xFFA39E94), 0xBCB9B1, 0xA39E94, 0x8C8679, 0x5F5B52);

    /** n of its colours, light to dark, as far apart as they go; with more parts than it has colours, colours in between them, evenly. */
    fun of(n: Int): List<Color> {
        val s = shades.size
        fun whole(c: Int) = Color(0xFF000000.toInt() or c)
        if (n < 2) return shades.take(n).map(::whole)
        if (n <= s) return List(n) { whole(shades[Math.round(it * (s - 1).toFloat() / (n - 1))]) }
        return List(n) { k ->
            val t = k * (s - 1).toFloat() / (n - 1); val i = minOf(s - 2, t.toInt()); val u = t - i
            whole(listOf(16, 8, 0).fold(0) { all, b -> val a = shades[i] shr b and 255; val z = shades[i + 1] shr b and 255; all or (Math.round(a + (z - a) * u) shl b) })
        }
    }
}
val Cat.tone get() = Tone.entries[ordinal]

/**
 * The type: Futura 100 where the build had it, else Jost. Every size was set in Jost, and Futura draws larger at the same
 * size, so it is scaled to Jost's capital height. Seven sizes: 44 34 22 16 14 12 11.
 */
object Type {
    private var scale = 1f
    private var words: FontFamily = FontFamily.SansSerif
    private var figures: FontFamily = FontFamily.SansSerif
    fun load(assets: AssetManager) {
        if (words != FontFamily.SansSerif) return
        fun face(name: String, weight: Int) = Font("fonts/$name.ttf", assets, FontWeight(weight))
        words = FontFamily(listOf(400, 500, 600, 700).map { face("text-$it", it) })
        figures = FontFamily(face("figures-500", 500))
        scale = if (assets.list("fonts")?.contains("futura") == true) .928f else 1f
        made.clear()
    }
    private val made = HashMap<List<Any>, TextStyle>()
    /** As CSS has it: weight, size, line height (times the size), the space between letters (in sizes); `even`: every digit as wide as the next. */
    operator fun invoke(weight: Int, size: Int, line: Double, apart: Double = 0.0, fig: Boolean = false, even: Boolean = false): TextStyle = made.getOrPut(listOf(weight, size, line, apart, fig, even)) {
        TextStyle(fontFamily = if (fig) figures else words, fontWeight = FontWeight(weight), fontSize = (size * scale).sp, lineHeight = (size * line).sp,
            letterSpacing = if (apart == 0.0) 0.sp else (apart / scale).em, fontFeatureSettings = if (even) "tnum" else null, platformStyle = PlatformTextStyle(includeFontPadding = false), textMotion = TextMotion.Animated, // letters where they fall, not on whole pixels
           
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
    }
    val name get() = this(400, 16, 1.25); val detail get() = this(400, 14, 1.4); val value get() = this(400, 16, 1.2); val label get() = this(400, 14, 1.2)
    val hint get() = this(400, 14, 1.5); val section get() = this(600, 12, 1.0, .1); val button get() = this(700, 12, 1.0, .1); val text get() = this(400, 16, 1.5)
    val tag get() = this(500, 11, 1.0, .04); val small get() = this(400, 12, 1.0)
    val fig34 get() = this(500, 34, 1.0, -.02, true, true); val free get() = this(500, 34, 1.0, -.02, true); val fig22 get() = this(500, 22, 1.0, -.01, true, true); val fig16 get() = this(500, 16, 1.0, -.01, true)
}

/**
 * A line of text as tall as its style says, as on a page: Compose keeps a font's whole height around the first and the last
 * line, however close the lines are set, and rounds each line up, so what it adds goes, half above and half below.
 */
fun Modifier.trimmed(style: TextStyle): Modifier = layout { it, c ->
    val p = it.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); val extra = spare(p.height, style)
    layout(p.width, p.height - extra) { p.place(0, -extra / 2) }
}
/** What a text this tall, in px, has over its lines' own height. */
fun Density.spare(height: Int, style: TextStyle): Int { val line = style.lineHeight.toPx(); val lines = (height / ceil(line)).toInt(); return if (lines < 1) 0 else max(0, height - (line * lines).roundToInt()) }
