package app.tripplanner.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A figure changing as a car's speed does (js/motion.js, "numbers that roll"): in each place the old digit leaves upwards
 * and the ones before the new one switch by, soft at the edges, quick at first and slow to settle, the last place a moment
 * ahead of the first. A digit that stays the same stays still; an amount that falls rolls the other way. Those that only
 * pass are dim, so that no amount is ever read that isn't one.
 */
class Roll {
    /** Whether its digits are rolling now. */
    var live by mutableStateOf(false); private set
    private var to = ""; private var was = ""; private var down = false
    private var from = Double.NaN; private var lasts = 1.0
    private class Place(val i: Int, val j: Int, val k: Int, val cells: List<Char?>, val moves: Boolean)
    private var places = emptyList<Place>()

    /** From `was`, or in from nothing; `from` NaN starts it with the next frame. */
    fun go(was: String, to: String, up: Boolean, from: Double, lasts: Double) {
        this.was = was; this.to = to; down = !up; this.from = from; this.lasts = lasts
        // both from their last place back, so ones stand over ones; what the old one had more of leaves
        places = List(max(to.length, was.length)) { k ->
            val i = to.length - 1 - k; val j = was.length - 1 - k
            val a = was.getOrNull(j); val b = to.getOrNull(i)
            Place(i, j, k, if (a == b) listOf(b) else listOf(a) + passed(a, b, max(2, 4 - k)) + b, a != b)
        }
        live = true
    }
    /** The digits a place passes on its way from `a` to `b`: at most `most`, the last ones before `b`. */
    private fun passed(a: Char?, b: Char?, most: Int): List<Char> {
        if (b == null || !b.isDigit()) return emptyList()
        val x = b - '0'; val back = if (down) 1 else 9
        val between = if (a != null && a.isDigit()) ((if (down) (a - '0') - x else x - (a - '0')) + 10) % 10 - 1 else most
        return List(max(0, min(most, between))) { '0' + (x + back * (it + 1)) % 10 }.reversed()
    }
    /** Whether it has settled by now. */
    fun tick(now: Double): Boolean {
        if (from.isNaN()) from = now
        if (live && now >= from + lasts) live = false
        return !live
    }
    private fun turn(k: Int, now: Double): Float {
        val late = min(26.0, 160.0 / max(1, places.size))
        val t = if (from.isNaN()) 0.0 else ((now - from - k * late) / max(200.0, lasts - k * late)).coerceIn(0.0, 1.0)
        return (1 - (1 - t).pow(3.5)).toFloat()
    }
    /** Draws it over where the figure stands: `new` is that figure laid out, `old` what it showed. */
    fun ContentDrawScope.draw(now: Double, new: TextLayoutResult, old: TextLayoutResult?, style: TextStyle, color: Color, glyph: (Char) -> TextLayoutResult) {
        val em = style.fontSize.toPx(); val extra = spare(new.size.height, style); val up = (extra / 2).toFloat(); val cell = (new.size.height - extra).toFloat(); val mid = (cell + .22f * em) / 2
        val box = Rect(-.5f * em, up, max(size.width, new.size.width.toFloat()) + .5f * em, up + cell + .22f * em)
        // a shorter amount ends at the same right-hand edge only where the page puts it there; each place glides from where it stood
        fun x(l: TextLayoutResult, i: Int) = l.getHorizontalPosition(min(i, l.layoutInput.text.length), true)
        val canvas = drawContext.canvas
        canvas.saveLayer(box, Paint())
        for (p in places) {
            val k = turn(p.k, now)
            val here = if (p.i >= 0) x(new, p.i) else null; val there = if (p.j >= 0 && old != null) x(old, p.j) else null
            val left = if (here != null && there != null) here + (there - here) * (1 - k) else here ?: there ?: continue
            val steps = p.cells.size - 1
            p.cells.forEachIndexed { n, c ->
                if (c == null) return@forEachIndexed
                val y = (if (down) k - n.toFloat() / max(1, steps) else n.toFloat() / max(1, steps) - k) * steps * cell
                if (abs(y) > cell) return@forEachIndexed
                drawText(glyph(c), color, Offset(left, if (steps == 0) 0f else y), alpha = if (n in 1 until steps) .4f else 1f)
            }
        }
        val clear = Color.Transparent; val whole = Color.Black
        fun at(d: Float) = ((mid + d * em) / box.height).coerceIn(0f, 1f)
        drawRect(Brush.verticalGradient(at(-.61f) to clear, at(-.43f) to whole, at(.43f) to whole, at(.6f) to clear, startY = box.top, endY = box.bottom), box.topLeft, Size(box.width, box.height), blendMode = BlendMode.DstIn)
        canvas.restore()
    }
}

/** Draws single characters in one style, each laid out once. */
private class Glyphs(val measurer: TextMeasurer, val style: TextStyle) : (Char) -> TextLayoutResult {
    private val made = HashMap<Char, TextLayoutResult>()
    override fun invoke(c: Char) = made.getOrPut(c) { measurer.measure(c.toString(), style) }
}

/**
 * A figure that rolls: in from nothing as its page, section or dialog comes in, and from what it showed when it changes where
 * it stands (not under a dialog: it waits, and rolls once that closes).
 */
@Composable
fun Rolling(text: String, size: Double, style: TextStyle, color: Color, modifier: Modifier = Modifier, part: Part = Part.FIGURE) {
    val scene = LocalScene.current; val zone = LocalZone.current; val app = LocalApp.current
    val cue = rememberCue(part)
    val roll = remember { Roll() }
    val measurer = rememberTextMeasurer()
    val glyphs = remember(style) { Glyphs(measurer, style) }
    val shown = remember { arrayOf<Any?>(null, 0.0, null) } // the text it showed last, its amount, and that text laid out
    val laid = remember { arrayOfNulls<TextLayoutResult>(1) }
    cue.onPlay = { from, lasts -> shown[2] = null; roll.go("", text, true, from, lasts); scene.roll(roll) }
    if ((zone == Zone.DIALOG || app.dialog == null) && shown[0] != text) {
        val was = shown[0] as String?
        if (was != null && zone != Zone.DIALOG && !scene.calm && !cue.waits && !cue.plays) {
            shown[2] = measurer.measure(was, style)
            roll.go(was, text, abs(size) >= abs(shown[1] as Double), Double.NaN, 600.0); scene.roll(roll)
        }
        else if (was != null && cue.plays) { shown[2] = null; roll.go("", text, true, cue.from, cue.lasts) } // changed as it rolls in: it lands on what it is now
        shown[0] = text; shown[1] = size
    }
    BasicText(text, modifier.trimmed(style).onPlaced { cue.at = it }.drawWithContent {
        val new = laid[0]
        when {
            cue.waits -> {}
            roll.live && new != null -> with(roll) { draw(scene.now, new, shown[2] as TextLayoutResult?, style, color, glyphs) }
            else -> drawContent()
        }
    }, style.copy(color = color), onTextLayout = { laid[0] = it }, overflow = TextOverflow.Visible, softWrap = false, maxLines = 1)
}

/** An amount: whole, or a price in `cur`, with its cents; `mark` stands before it (~, ≈, +) and `unit` after it, still. */
@Composable
fun Money(v: Double, style: TextStyle, color: Color = Ink.ECRU, modifier: Modifier = Modifier, cur: String? = null, mark: String = "", unit: String = "", part: Part = Part.FIGURE) {
    val say = @Composable { m: Modifier -> Rolling(if (cur != null) Say.price(v, cur) else Say.money(v), v, style, color, m, part) }
    if (mark.isEmpty() && unit.isEmpty()) say(modifier)
    else Row(modifier) { if (mark.isNotEmpty()) Say(mark, style, color, Modifier.alignByBaseline(), wraps = false); say(Modifier.alignByBaseline()); if (unit.isNotEmpty()) Say(" $unit", style, color, Modifier.alignByBaseline(), wraps = false) }
}
