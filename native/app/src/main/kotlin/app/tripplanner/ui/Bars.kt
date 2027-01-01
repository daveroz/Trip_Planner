package app.tripplanner.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.tripplanner.light.Light
import app.tripplanner.model.Model
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A part of a bar: whose, how much, and its colour. */
class Bit(val name: String, val v: Double, val color: Color)
/** What a bar's parts say, for one who can't see it: "Flights 44%, Stays 30%". */
fun List<Bit>.say() = sumOf { it.v }.let { all -> joinToString(", ") { "${it.name} ${Say.pct(it.v / all)}" } }

/** Where parts so heavy start and end along `w` px, `gap` apart, none narrower than `least`. */
private fun share(parts: List<Double>, w: Float, gap: Float, least: Float): List<ClosedFloatingPointRange<Float>> {
    val wide = FloatArray(parts.size) { -1f }; val room = w - gap * (parts.size - 1)
    while (true) { // the least ones take their width, and the rest share what is left
        val free = parts.indices.filter { wide[it] < 0 }; val left = room - wide.filter { it > 0 }.sum(); val all = free.sumOf { parts[it] }
        val small = free.filter { parts[it] / all * left < least }
        if (small.isEmpty() || small.size == free.size) { free.forEach { wide[it] = (parts[it] / all * left).toFloat() }; break }
        small.forEach { wide[it] = least }
    }
    var x = 0f; return wide.map { val a = x; x += it + gap; a.roundToInt().toFloat()..(a + it).roundToInt().toFloat() }
}
/** How far part `i` of `n` has opened: part after part, all landing together, each whole a little past halfway. */
private fun Cue.opened(i: Int, n: Int): Float {
    if (waits) return 0f; if (!plays) return 1f
    val step = min(80.0, lasts / 2 / max(1, n)) / lasts
    return min(1f, LAND.transform(((k - i * step) / (1 - i * step)).toFloat().coerceIn(0f, 1f)) / .55f)
}
private fun DrawScope.parts(all: List<Bit>, rest: Double, cue: Cue, draw: DrawScope.(Int, Float, Float, Float) -> Unit, left: Color) {
    val spans = share(all.map { it.v } + listOfNotNull(rest.takeIf { it > 0 }), size.width, 2.dp.toPx(), 3.dp.toPx())
    all.indices.forEach { i -> val s = spans[i]; val k = cue.opened(i, all.size); if (k > 0) draw(i, s.start, s.endInclusive, s.start + (s.endInclusive - s.start) * k) }
    if (rest > 0) spans.last().let { drawRect(left, Offset(it.start, 0f), Size(size.width - it.start, size.height)) }
}

/** The thick bar: each part lit from its left in its own colour and dark toward its right, where a thin line ends it; `rest`: what is left of a budget; `mark`: where the budget ended, when it was passed. */
@Composable
fun LitBar(all: List<Bit>, say: String, modifier: Modifier = Modifier, rest: Double = 0.0, mark: Float? = null) {
    val cue = rememberCue(Part.LIT); val made = remember { HashMap<Int, Pair<Color, Bitmap>>() }
    Canvas(modifier.fillMaxWidth().height(16.dp).onPlaced { cue.at = it }.semantics { contentDescription = say }) {
        parts(all, rest, cue, { i, x, to, now ->
            val w = (to - x).toInt().coerceAtLeast(1); val h = size.height.roundToInt(); val color = all[i].color; val thin = 1.5.dp.toPx()
            val b = made[i]?.takeIf { it.first == color && it.second.width == w && it.second.height == h }?.second ?: Light.part(w, h, color.toArgb()).also { made[i] = color to it }
            clipRect(x, 0f, now, size.height) { drawIntoCanvas { it.nativeCanvas.drawBitmap(b, x, 0f, null) }; if (now < to) drawRect(color, Offset(now - thin, 0f), Size(thin, size.height)) }
        }, Ink.DIV)
        if (mark != null) mark(mark)
    }
}
private fun DrawScope.mark(at: Float) = drawRect(Ink.ACCENT, Offset(size.width * at - 1.dp.toPx(), -4.dp.toPx()), Size(2.dp.toPx(), size.height + 8.dp.toPx()))
/** A section's bar in its coloured total, flat: a part for each cost. */
@Composable
fun SlimBar(all: List<Bit>, rest: Double, say: String, modifier: Modifier = Modifier, mark: Float? = null) {
    val cue = rememberCue(Part.SLIM)
    Canvas(modifier.fillMaxWidth().height(8.dp).onPlaced { cue.at = it }.semantics { contentDescription = say }) {
        parts(all, rest, cue, { i, x, _, now -> drawRect(all[i].color, Offset(x, 0f), Size(now - x, size.height)) }, Ink.ECRU.copy(alpha = .22f))
        if (mark != null) drawRect(Ink.ECRU, Offset(size.width * mark - 1.dp.toPx(), -4.dp.toPx()), Size(2.dp.toPx(), size.height + 8.dp.toPx()))
    }
}
/** What was paid against its budget. */
@Composable
fun Thin(spent: Double, budget: Double, color: Color, modifier: Modifier = Modifier, high: androidx.compose.ui.unit.Dp = 4.dp) {
    val cue = rememberCue(Part.THIN); val share = if (budget > 0) min(1.0, spent / budget) else if (spent > 0) 1.0 else 0.0; val over = Model.over(spent, budget)
    Canvas(modifier.fillMaxWidth().height(high).onPlaced { cue.at = it }) { drawRect(Ink.TRACK); drawRect(if (over) Ink.SHORT else color, size = Size((size.width * share).toFloat() * cue.opened(0, 1), size.height)) }
}
/** Each saved trip's small bar. */
@Composable
fun Mini(all: List<Bit>) = Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(4.dp)) {
    if (all.isEmpty()) drawRect(Ink.EDGE) else share(all.map { it.v }, size.width, 2.dp.toPx(), 2.dp.toPx()).forEachIndexed { i, s -> drawRect(all[i].color, Offset(s.start, 0f), Size(s.endInclusive - s.start, size.height)) }
}
/** What each part of the trip's bar is, two across. */
@Composable
fun Keys(all: List<Bit>) { val sum = all.sumOf { it.v }
    Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(3.dp)) { all.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        two.forEach { Row(Modifier.weight(1f).cue(Part.KEY), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(it.color)); Say("${it.name} ${Say.pct(it.v / sum)}", Type(400, 14, 1.25), Ink.SOFT, Modifier.weight(1f)) } }
        if (two.size == 1) Box(Modifier.weight(1f))
    } } }
}
