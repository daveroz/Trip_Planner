package app.tripplanner.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/** Small parts every page is made of. The corner rule: 12 on the page, 6 inside a card or a dialog, 4 the least; buttons are pills and discs. */
val LocalInside = compositionLocalOf { false }
val corner: Dp @Composable get() = if (LocalInside.current) 6.dp else 12.dp
private val EASED = CubicBezierEasing(.25f, .1f, .25f, 1f)
fun uptime() = SystemClock.uptimeMillis().toDouble()

@Composable
fun Say(text: String, style: TextStyle, color: Color = Ink.ECRU, modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE, align: TextAlign = TextAlign.Unspecified, wraps: Boolean = true) =
    BasicText(text, modifier.trimmed(style), if (align == TextAlign.Unspecified) style.copy(color = color) else style.copy(color = color, textAlign = align), maxLines = lines, softWrap = wraps, overflow = if (lines == 1) TextOverflow.Ellipsis else TextOverflow.Clip)
private val LOCALE get() = if (Words.es) java.util.Locale("es", "CO") else java.util.Locale.US
fun caps(s: String) = s.uppercase(LOCALE)
fun upFirst(s: String) = s.replaceFirstChar { it.titlecase(LOCALE) }
@Composable fun Hint(text: String) = Say(text, Type.hint, Ink.LABEL, Modifier.padding(top = 12.dp))
@Composable fun Note(text: String, modifier: Modifier = Modifier) = Say(text, Type.hint, Ink.LABEL, modifier.padding(top = 12.dp))

/** What can be tapped: its ground lightens under the finger at once, and lets go slowly. */
@Composable
fun Modifier.tap(rest: Color, held: Color, shape: Shape, enabled: Boolean = true, feel: String? = "tap", role: Role = Role.Button, slow: Int = 360, on: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState(); val app = LocalApp.current
    val colour = animateColorAsState(if (pressed) held else rest, if (pressed || slow == 0) snap() else tween(slow, easing = EASED), label = "")
    return this.clip(shape).drawBehind { drawRect(colour.value) }.clickable(touch, null, enabled, role = role) { feel?.let(app.phone::feel); on() }
}
/** A card: what it holds is cut by its corners. */
@Composable
fun Card(modifier: Modifier = Modifier, color: Color = Ink.CARD, content: @Composable ColumnScope.() -> Unit) {
    val r = corner
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(r)).background(color)) { CompositionLocalProvider(LocalInside provides true) { content() } }
}

// ---------------------------------------------------------------- buttons
@Composable
fun Pill(label: String, modifier: Modifier = Modifier, lit: Boolean = false, enabled: Boolean = true, rests: Boolean = false, sign: Sign? = null, on: () -> Unit) {
    Row(modifier.graphicsLayer { alpha = if (enabled || rests) 1f else .35f }.defaultMinSize(minHeight = 44.dp)
        .tap(if (rests) Ink.RESTS else if (lit) Ink.FILL else Ink.GROUND, if (lit) Ink.HELD else Ink.CHOSEN, RoundedCornerShape(22.dp), enabled && !rests, on = on).padding(horizontal = 18.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (sign != null) Icon(sign, 17.dp, Ink.ECRU)
        Say(caps(label), Type.button, if (rests) Ink.SOFT else Ink.ECRU, align = TextAlign.Center)
    }
}
/** A round button: pressed, it dips, and a light runs once round its edge. `hold` repeats while the finger stays. */
@Composable
fun Round(sign: Sign, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Ink.ECRU, hold: (() -> Boolean)? = null, on: () -> Unit) {
    val run = remember { Animatable(1f) }; val scope = rememberCoroutineScope(); val scene = LocalScene.current; val app = LocalApp.current
    val act by rememberUpdatedState(hold); val able by rememberUpdatedState(enabled)
    var fired by remember { mutableStateOf(false) }
    Box(modifier.size(44.dp).graphicsLayer { alpha = if (enabled) 1f else .35f; val k = .88f + .12f * EASE.transform((run.value * 760 / 300).coerceAtMost(1f)); scaleX = k; scaleY = k }
        .drawWithContent {
            drawContent()
            if (run.value < 1f && run.value > 0f) rotate(-180 + 360 * CubicBezierEasing(0f, 0f, .58f, 1f).transform(run.value)) {
                val a = (1 - (run.value - .75f) / .25f).coerceIn(0f, 1f)
                drawCircle(Brush.sweepGradient(0f to Ink.ACCENT.copy(alpha = 0f), 60 / 360f to Ink.ACCENT.copy(alpha = a), 110 / 360f to Ink.ACCENT.copy(alpha = 0f), 1f to Ink.ACCENT.copy(alpha = 0f)), size.width / 2 - 1.dp.toPx(), style = Stroke(1.75.dp.toPx()))
            }
        }
        .then(if (hold == null) Modifier else Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(false); fired = false
                val again = scope.launch { delay(420); while (able && act!!()) { fired = true; app.phone.feel("step"); delay(70) } }
                waitForUpOrCancellation(); again.cancel()
            }
        })
        .tap(Ink.GROUND, Ink.CHOSEN, CircleShape, enabled) {
            if (!scene.calm) scope.launch { run.snapTo(0f); run.animateTo(1f, tween(760, easing = LinearEasing)) }
            if (!fired) on(); fired = false
        }.semantics { contentDescription = label }, Alignment.Center) { Icon(sign, 16.dp, color) }
}
/** A row of buttons: the pills share what room there is, the discs stay round; what doesn't fit goes under. */
@Composable
fun Actions(modifier: Modifier = Modifier, top: Dp = 16.dp, content: @Composable () -> Unit) = Layout(content, modifier.fillMaxWidth().padding(top = top)) { all, c ->
    val gap = 12.dp.roundToPx(); val lines = ArrayList<MutableList<Int>>(); var room = 0
    val wide = all.map { if (it.layoutId == "round") 44.dp.roundToPx() else it.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(c.maxWidth) }
    all.indices.forEach { i -> if (lines.isEmpty() || room + gap + wide[i] > c.maxWidth) { lines += mutableListOf(i); room = wide[i] } else { lines.last() += i; room += gap + wide[i] } }
    val put = lines.map { line ->
        val pills = line.count { all[it].layoutId != "round" }; val spare = c.maxWidth - line.sumOf { wide[it] } - gap * (line.size - 1)
        line.map { i -> all[i].measure(if (all[i].layoutId == "round") Constraints() else Constraints.fixedWidth(wide[i] + spare / max(1, pills))) }
    }
    val high = put.map { l -> l.maxOf { it.height } }
    layout(c.maxWidth, high.sum() + gap * max(0, lines.size - 1)) {
        var y = 0
        put.forEachIndexed { n, line -> var x = 0; line.forEach { it.place(x, y + (high[n] - it.height) / 2); x += it.width + gap }; y += high[n] + gap }
    }
}
@Composable fun Bin(label: String, sign: Sign = Sign.TRASH, enabled: Boolean = true, on: () -> Unit) = Round(sign, label, Modifier.layoutId("round"), enabled, on = on)

// ---------------------------------------------------------------- choices
class Choice(val label: String, val sign: Sign? = null, val say: String? = null, val warns: Boolean = false)

/** The switch, after the car's mode selector: the chosen word stands on a lighter piece that slides to the next choice. Tap a word or swipe across. A page's own (`lead`) has its piece in ochre; `small`: signs with a few letters beside them. */
@Composable
fun Switch(options: List<Choice>, at: Int, modifier: Modifier = Modifier, lead: Boolean = false, small: Boolean = false, onPick: (Int) -> Unit) {
    val out = corner; val app = LocalApp.current; val n = options.size; val measurer = rememberTextMeasurer(); val calm = LocalScene.current.calm
    val k by animateFloatAsState(at.toFloat(), if (calm) snap() else tween(320, easing = GLIDE), label = ""); val pick by rememberUpdatedState(onPick); val here by rememberUpdatedState(at)
    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(out)).background(Ink.GROUND).pointerInput(n) {
        var far = 0f
        detectHorizontalDragGestures({ far = 0f }, onDragEnd = {
            if (abs(far) >= 24.dp.toPx()) { val to = (here + if (far > 0) 1 else -1).coerceIn(0, n - 1); if (to != here) { app.phone.feel("switch"); pick(to) } }
        }) { _, d -> far += d }
    }) {
        val d = LocalDensity.current; val cell = (maxWidth - 8.dp) / n
        // whether its words fit as if each were chosen, so the size is the same whichever is
        val tight = small || remember(options.map { it.label }, maxWidth) { !fits(options, maxWidth, measurer, d) }
        val r = if (out > 8.dp) 8.dp else 4.dp
        Box(Modifier.padding(4.dp).width(cell).fillMaxHeight().graphicsLayer { translationX = k * cell.toPx() }.background(if (lead) Ink.FILL else Ink.PICKED, RoundedCornerShape(r)))
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            options.forEachIndexed { i, o ->
                val on = i == at; val color by animateColorAsState(if (on) Ink.ECRU else Ink.LABEL, tween(320, easing = EASED), label = "")
                Row(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { if (!on) app.phone.feel("switch"); pick(i) }
                    .semantics { selected = on; o.say?.let { contentDescription = it } }.padding(horizontal = if (small) 1.dp else if (tight) 2.dp else 6.dp), Arrangement.Center, Alignment.CenterVertically) { Chosen(o, on, color, if (tight) 12 else 14, if (small) 4.dp else 7.dp, lead && !small) }
            }
        }
    }
}
@Composable
private fun RowScope.Chosen(o: Choice, on: Boolean, color: Color, size: Int, gap: Dp, one: Boolean) {
    if (o.sign != null) Icon(o.sign, 16.dp, color, Modifier.padding(end = gap).requiredWidth(16.dp))
    Say(o.label, Type(if (on) 600 else 400, size, if (gap < 7.dp) 1.0 else 1.15), if (o.warns && !on) Ink.SHORT else color, Modifier.weight(1f, false), align = TextAlign.Center, lines = if (one) 1 else Int.MAX_VALUE)
}
/** Whether a switch so wide has room for its words on one line each, whichever is chosen. */
fun fits(options: List<Choice>, wide: Dp, measurer: TextMeasurer, d: Density) = with(d) { options.all { o ->
    measurer.measure(o.label, Type(600, 14, 1.15), softWrap = false).size.width + (if (o.sign != null) 23.dp.roundToPx() else 0) <= ((wide - 8.dp) / options.size - 12.dp).toPx() + .5f } }
/** A page's own choice: up to three are a switch; more are a strip that scrolls sideways, the chosen one filled. */
@Composable
fun Strip(options: List<Choice>, at: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    if (options.size <= 3) return Switch(options, at, modifier, true, onPick = onPick)
    val scroll = rememberScrollState(); val app = LocalApp.current; val places = remember { HashMap<Int, IntArray>() }; var first by remember { mutableStateOf(true) }
    LaunchedEffect(at, options.size) {
        places[at]?.let { (x, w) -> val to = x - (scroll.viewportSize - w) / 2; if (first) scroll.scrollTo(to) else scroll.animateScrollTo(to) }
        first = false
    }
    Row(modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(Ink.GROUND).horizontalScroll(scroll).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == at; val color by animateColorAsState(if (on) Ink.ECRU else Ink.LABEL, tween(320, easing = EASED), label = ""); val ground by animateColorAsState(if (on) Ink.FILL else Color.Transparent, tween(320, easing = EASED), label = "")
            Row(Modifier.fillMaxHeight().onPlaced { places[i] = intArrayOf(it.parentLayoutCoordinates!!.localPositionOf(it, Offset.Zero).x.toInt(), it.size.width) }.background(ground, RoundedCornerShape(8.dp))
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { if (!on) app.phone.feel("switch"); onPick(i) }.semantics { selected = on; o.say?.let { contentDescription = it } }.padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterVertically) { Box(Modifier.widthIn(max = 160.dp)) { Row { Chosen(o, on, color, 14, 7.dp, true) } } }
        }
    }
}
// ---------------------------------------------------------------- rows
/** A row in a card, a hairline over it unless it is the first. */
@Composable
fun Item(onTap: (() -> Unit)? = null, modifier: Modifier = Modifier, line: Boolean = false, pad: Dp = 12.dp, least: Dp = 56.dp, enabled: Boolean = true, held: Color = Ink.PRESS, feel: String = "tap", role: Role = Role.Button, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().defaultMinSize(minHeight = least).then(if (onTap == null) Modifier else Modifier.tap(Color.Transparent, held, RoundedCornerShape(0.dp), enabled, feel, role, 0, onTap))
        .drawBehind { if (line) drawRect(Ink.DIV, Offset(16.dp.toPx(), 0f), Size(size.width - 32.dp.toPx(), 1.dp.toPx())) }
        .graphicsLayer { alpha = if (enabled) 1f else .35f }.padding(16.dp, pad), Arrangement.spacedBy(12.dp), Alignment.CenterVertically, content)
/** The square beside a name in the colour of its part of the bar, or hollow where it has none. */
@Composable fun Swatch(color: Color?) = Box(Modifier.size(8.dp).background(color ?: Ink.TRACK))
/** A row's name, its square, and what stands under it. */
@Composable
fun RowScope.Words(name: String, detail: String? = null, square: Boolean = false, color: Color? = null, ink: Color = Ink.ECRU, more: String? = null) = Column(Modifier.weight(1f)) {
    Row {
        if (square) Box(Modifier.padding(top = 6.dp, end = 10.dp)) { Swatch(color) } // a second line starts under the first's words
        Say(name, Type.name, ink, Modifier.weight(1f, false))
    }
    if (detail != null) Say(detail, Type.detail, Ink.SOFT, Modifier.padding(start = if (square) 18.dp else 0.dp, top = 4.dp))
    if (more != null) Say(more, Type.detail, Ink.SHORT, Modifier.padding(top = 4.dp))
}
/** A square with a few letters, standing for a currency or an airline. */
@Composable fun Flag(code: String, size: Dp = 40.dp) = Box(Modifier.size(size).background(Ink.RAISED, RoundedCornerShape(corner)), Alignment.Center) { Say(code.take(3), Type(600, 11, 1.0, .08), wraps = false) }
/** A quiet word to tap at a row's end. */
@Composable fun Quiet(text: String, enabled: Boolean = true, on: () -> Unit) { val app = LocalApp.current
    Box(Modifier.height(32.dp).graphicsLayer { alpha = if (enabled) 1f else .35f }.clickable(remember { MutableInteractionSource() }, null, enabled, role = Role.Button) { app.phone.feel("tap"); on() }, Alignment.Center) { Say(text, Type.value, Ink.ACCENT, wraps = false) } }
@Composable fun AddRow(label: String, line: Boolean = true, modifier: Modifier = Modifier, size: Dp = 18.dp, on: () -> Unit) = Item(on, modifier, line) { Icon(Sign.PLUS, size, Ink.SOFT); Say(label, Type.name, Ink.SOFT, Modifier.weight(1f)) }
/** A section's title and, at the right, where it stands. */
@Composable
fun Head(title: String, modifier: Modifier = Modifier, top: Dp = 32.dp, end: (@Composable RowScope.() -> Unit)? = null) =
    Row(modifier.fillMaxWidth().padding(top = top, bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Say(caps(title), Type.section, Ink.SOFT, Modifier.weight(1f).cue(Part.LABEL).semantics { heading() }); end?.invoke(this)
    }
/** A long list in a dialog scrolls by itself; its foot fades while there is more under it. */
@Composable
fun Modifier.fades(most: Dp): Modifier {
    val scroll = rememberScrollState()
    return this.drawWithContent {
        if (scroll.maxValue - scroll.value <= 2) return@drawWithContent drawContent()
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint()); drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - 48.dp.toPx(), size.height), blendMode = BlendMode.DstIn); drawContext.canvas.restore()
    }.heightIn(max = most).verticalScroll(scroll)
}

// ---------------------------------------------------------------- what is typed
/** The dialog's boxes to type in, top to bottom: the keyboard's own button goes to the next one, and from the last one closes it. */
class Fields(val done: () -> Unit) {
    class One(val focus: FocusRequester) { var at: LayoutCoordinates? = null }
    val all = ArrayList<One>()
    fun next(one: One) {
        val list = all.filter { it.at?.isAttached == true }.sortedWith(compareBy({ it.at!!.positionInRoot().y }, { it.at!!.positionInRoot().x }))
        list.getOrNull(list.indexOf(one) + 1)?.focus?.requestFocus() ?: done()
    }
}
val LocalFields = compositionLocalOf<Fields?> { null }

@Composable
fun Field(label: String, modifier: Modifier = Modifier, top: Dp = 16.dp, content: @Composable () -> Unit) = Column(modifier.padding(top = top)) { Say(label, Type.label, Ink.LABEL, Modifier.padding(bottom = 8.dp)); content() }

@Composable
private fun Typing(text: TextFieldValue, onText: (TextFieldValue) -> Unit, hint: String, style: TextStyle, modifier: Modifier, keys: KeyboardType, first: Boolean, say: String, done: (() -> Unit)? = null, onFocus: (Boolean) -> Unit) {
    val fields = LocalFields.current; val one = remember { Fields.One(FocusRequester()) }; var focused by remember { mutableStateOf(false) }
    DisposableEffect(fields) { fields?.all?.add(one); onDispose { fields?.all?.remove(one) } }
    if (first) LaunchedEffect(Unit) { one.focus.requestFocus() }
    BasicTextField(text, onText, modifier.trimmed(style).focusRequester(one.focus).onPlaced { one.at = it }.onFocusChanged { if (it.isFocused != focused) { focused = it.isFocused; onFocus(it.isFocused) } }.semantics { contentDescription = say },
        textStyle = style.copy(color = Ink.ECRU), singleLine = true, cursorBrush = SolidColor(Ink.ACCENT),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences.takeIf { keys == KeyboardType.Text } ?: KeyboardCapitalization.None, keyboardType = keys, imeAction = if (done != null) ImeAction.Done else ImeAction.Next),
        keyboardActions = KeyboardActions { if (done != null) done() else fields?.next(one) },
        decorationBox = { inner -> Box(contentAlignment = if (style.textAlign == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) { if (text.text.isEmpty()) Say(hint, style, if (focused) Ink.LABEL else Ink.TICK, lines = 1); inner() } })
}
@Composable
private fun ground(focused: Boolean, rest: Color = Ink.RAISED) = animateColorAsState(if (focused) (if (rest == Ink.RAISED) Ink.CHOSEN else Ink.PICKED) else rest, tween(360, easing = EASED), label = "").value

/** A box for words. */
@Composable
fun TextWell(value: String, hint: String, label: String, most: Int = 60, first: Boolean = false, done: (() -> Unit)? = null, on: (String) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }; var focused by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp).background(ground(focused), RoundedCornerShape(corner)).padding(16.dp, 13.dp), Alignment.CenterStart) {
        Typing(text, { if (it.text.length <= most) { text = it; if (it.text != value) on(it.text) } }, hint, Type(500, 16, 1.4), Modifier.fillMaxWidth(), KeyboardType.Text, first, label, done) { focused = it }
    }
}
/** What an amount being typed shows and is worth: thousands set apart as it goes. */
@Composable
fun Amount(value: Double?, hint: String, label: String, style: TextStyle, modifier: Modifier = Modifier, places: Int = 2, first: Boolean = false, done: (() -> Unit)? = null, onFocus: (Boolean) -> Unit = {}, on: (Double?) -> Unit) {
    fun shown(v: Double?) = Say.shown(v, places).let { TextFieldValue(it, TextRange(it.length)) }
    var text by remember { mutableStateOf(shown(value)) }
    val mine = remember { arrayOf(value) } // the amount it last took or gave
    if ((value ?: 0.0) != (mine[0] ?: 0.0)) { mine[0] = value; text = shown(value) }
    Typing(text, { next ->
        // a comma typed is a point, as a phone's keyboard in Spanish has it
        val comma = next.selection.end.let { p -> p > 0 && next.text.length == text.text.length + 1 && next.text[p - 1] == ',' && !text.text.contains('.') }
        val raw = if (comma) next.text.replaceRange(next.selection.end - 1, next.selection.end, ".") else next.text
        val g = Say.group(raw, places); val before = raw.take(next.selection.end).count { it.isDigit() || it == '.' }
        var pos = 0; var seen = 0
        while (pos < g.length && seen < before) { if (g[pos].isDigit() || g[pos] == '.') seen++; pos++ }
        val same = g == text.text; text = if (g == next.text) next else TextFieldValue(g, TextRange(pos))
        if (!same) Say.parse(g).let { mine[0] = it; on(it) }
    }, hint, style, modifier, KeyboardType.Decimal, first, label, done, onFocus)
}
/** A box for an amount; its currency, or a %, stands at its left. */
@Composable
fun MoneyWell(value: Double?, code: String, label: String, hint: String = "0", modifier: Modifier = Modifier, first: Boolean = false, done: (() -> Unit)? = null, on: (Double?) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp).background(ground(focused), RoundedCornerShape(corner)).padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Say(code, Type(400, 14, 1.0), Ink.SOFT)
        Amount(value, hint, label, Type(500, 22, 1.3, fig = true).copy(textAlign = TextAlign.End), Modifier.weight(1f).padding(vertical = 10.dp), first = first, done = done, onFocus = { focused = it }, on = on)
    }
}
/** The small box for an amount at a row's end, and its unit. */
@Composable
fun SmallWell(value: Double?, label: String, hint: String, unit: String? = null, places: Int = 2, ground: Color = Ink.RAISED, on: (Double?) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    var focused by remember { mutableStateOf(false) }
    Box(Modifier.width(112.dp).defaultMinSize(minHeight = 44.dp).background(ground(focused, ground), RoundedCornerShape(6.dp)).padding(12.dp, 10.dp), Alignment.CenterEnd) {
        Amount(value, hint, label, Type(500, 16, 1.4).copy(textAlign = TextAlign.End), Modifier.fillMaxWidth(), places, onFocus = { focused = it }, on = on)
    }
    if (unit != null) Say(unit, Type(400, 14, 1.0), Ink.SOFT, Modifier.defaultMinSize(minWidth = 10.dp), wraps = false)
}
/** A count, with a minus and a plus that repeat while held. */
@Composable
fun Stepper(name: String, detail: String?, count: Int, low: Boolean, high: Boolean, less: String, more: String, on: (Int) -> Boolean) = Card(color = Ink.RAISED) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).padding(16.dp, 8.dp, 12.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Say(name, Type.name); if (detail != null) Say(detail, Type.detail, Ink.SOFT, Modifier.padding(top = 4.dp)) }
        Round(Sign.MINUS, less, enabled = low, hold = { on(-1) }) { on(-1) }
        Box(Modifier.defaultMinSize(minWidth = 30.dp), Alignment.Center) { Rolling("$count", count.toDouble(), Type(500, 22, 1.0, fig = true), Ink.ECRU) }
        Round(Sign.PLUS, more, enabled = high, hold = { on(1) }) { on(1) }
    }
}
/** What something comes to, beside what it is worked out from. */
@Composable
fun Result(math: String, v: Double, cur: String) = Row(Modifier.padding(top = 16.dp).fillMaxWidth().background(Ink.GROUND, RoundedCornerShape(corner)).padding(16.dp, 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Say(math, Type(400, 14, 1.45), Ink.SOFT, Modifier.weight(1f)); Money(v, Type.fig22, cur = cur); Say(cur, Type(400, 14, 1.0), Ink.LABEL, wraps = false)
}
/** Two things at the two ends of a line, on one baseline; the second under the first where they don't both fit. */
@Composable
fun Apart(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { two, c ->
    val (a, b) = two.map { it.measure(Constraints(maxWidth = c.maxWidth)) }; val w = c.maxWidth
    if (a.width + 12.dp.roundToPx() + b.width > w) layout(w, a.height + b.height) { a.place(0, 0); b.place(0, a.height) }
    else { val down = b[FirstBaseline] - a[FirstBaseline]; val x = max(0, down); val y = max(0, -down); layout(w, max(a.height + x, b.height + y)) { a.place(0, x); b.place(w - b.width, y) } }
}
/** Two figures side by side are 22; both step down to 16 where either wouldn't fit its half of `wide`. */
@Composable
fun BoxWithConstraintsScope.pair(vararg said: String, room: Dp): Int {
    val measurer = rememberTextMeasurer(); val d = LocalDensity.current
    return remember(said.toList(), room) { if (with(d) { said.all { measurer.measure(it, Type(500, 22, 1.1, -.01, true), softWrap = false).size.width <= room.toPx() } }) 22 else 16 }
}
