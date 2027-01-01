package app.tripplanner.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tripplanner.light.Light
import app.tripplanner.light.Melt
import app.tripplanner.model.Words.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.layout
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

val LocalLight = staticCompositionLocalOf<Light> { error("no light") }
/** What the clock of the living pictures says, in seconds: a new picture thirty times a second. */
val LocalFlow = staticCompositionLocalOf<() -> Float> { { 0f } }
/** In from the screen's sides, and the widest the column gets. */
private val LocalSide = compositionLocalOf { 16.dp }
val BLOCK = 16.dp
private val BAR = 72.dp
private val COL = 440.dp
/** How far each of two columns stands from the middle: half a column and half the 34 between them. */
private val HALF = 237.dp
private val UNDER = 8.dp

/** The app's frame: one page at a time, its tab bar, and a dialog over them; on a wide screen, the summary beside the page. */
@Composable
fun Home(app: App, light: Light, calm: Boolean) {
    val real = LocalDensity.current; val across = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp; val wide = across >= 720; SideEffect { app.wide = across >= 1180 }
    CompositionLocalProvider(LocalDensity provides Density(real.density * if (wide) 1.18f else 1f, 1f)) {
        val d = LocalDensity.current; val scope = rememberCoroutineScope()
        val scene = remember { Scene(scope, calm).also { app.scene = it } }.also { it.calm = calm; it.px = d.density }
        val top = with(d) { WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(d).toDp() }.coerceAtLeast(8.dp)
        val low = with(d) { WindowInsets.navigationBars.getBottom(d).toDp() }.coerceAtLeast(8.dp)
        val flow = remember { mutableFloatStateOf(0f) }
        val awake = LocalLifecycleOwner.current.lifecycle
        val window = LocalWindowInfo.current
        LaunchedEffect(Unit) { // once the app is on the screen, and not behind Android's own opening picture
            withTimeoutOrNull(600) { snapshotFlow { window.isWindowFocused }.first { it } }
            scene.opens()
        }
        LaunchedEffect(calm) {
            if (calm) return@LaunchedEffect
            val from = withFrameNanos { it } - (flow.floatValue * 1e9).toLong()
            while (true) { withFrameNanos { if (awake.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) flow.floatValue = (it - from) / 1e9f }; delay(24) }
        }
        CompositionLocalProvider(LocalApp provides app, LocalScene provides scene, LocalLight provides light, LocalFlow provides { flow.floatValue }) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Ink.BG)) {
                val side = (maxWidth * .056f).coerceIn(16.dp, 24.dp); val high = maxHeight
                SideEffect { scene.floor = with(d) { (high - BAR - low).toPx() } }
                CompositionLocalProvider(LocalSide provides side) {
                    val scrolls = List(4) { rememberScrollState() }; val scroll = scrolls[app.page.ordinal]; val melt = remember { Melt() }; val tall = with(d) { top.toPx() }
                    Box(Modifier.fillMaxSize().then(melt.dims({ scroll.value }, tall))) {
                        Box(Modifier.fillMaxSize().then(melt.over({ scroll.value }, tall))) { key(app.page) { Page(app, scroll, top + UNDER, BAR + low + 96.dp) } }
                    }
                    LaunchedEffect(scroll) { snapshotFlow { scroll.value }.collect { scene.scrolled() } }
                    app.toTop?.let { to -> LaunchedEffect(to) { if (app.page == to && scroll.value > 0) { if (scene.sweep?.to == to.ordinal && uptime() - scene.sweep!!.at < 400) scroll.scrollTo(0) else scroll.animateScrollTo(0) }; app.toTop = null } }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(BAR + low + 40.dp).background(Brush.verticalGradient(0f to Color.Transparent, 40.dp / (BAR + low + 40.dp) to Ink.BG, 1f to Ink.BG)))
                    TopSweep(scene)
                    if (app.wide) Side(app, top + UNDER, BAR + low + 96.dp, Modifier.align(Alignment.TopCenter))
                    if (app.wide) Box(Modifier.align(Alignment.BottomCenter).offset(x = HALF).width(COL).height(BAR + low + 40.dp).background(Brush.verticalGradient(0f to Color.Transparent, 40.dp / (BAR + low + 40.dp) to Ink.BG, 1f to Ink.BG)))
                    TabBar(app, scene, low, Modifier.align(Alignment.BottomCenter))
                    app.dialog?.let { Layer(app, it, max(high.value * .06f, top.value + 12).dp, high) }
                }
            }
        }
    }
}

/** Each thing on a page stands in the one column. */
@Composable
private fun Col(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Box(modifier.fillMaxWidth(), Alignment.TopCenter) { Column(Modifier.offset(x = if (LocalApp.current.wide) -HALF else 0.dp).widthIn(max = COL).fillMaxWidth().padding(horizontal = LocalSide.current), content = content) }
/** A block of a page: it rises in with the others. */
@Composable
fun Block(top: Dp = 0.dp, content: @Composable () -> Unit) = Box(Modifier.padding(top = top).fillMaxWidth().cue(Part.BLOCK)) { content() }

@Composable
private fun Page(app: App, scroll: ScrollState, top: Dp, foot: Dp) = Column(Modifier.fillMaxSize().cue(Part.PAGE).verticalScroll(scroll)) {
    app.tick
    when (app.page) {
        Tab.PLAN -> Plan(app) { Stage(scroll, top, it) }
        Tab.SUMMARY -> Summary(app) { Stage(scroll, top, it) }
        Tab.EXPENSES -> Expenses(app) { Stage(scroll, top, it) }
        Tab.SETTINGS -> Settings(app) { Stage(scroll, top, it) }
    }
    Spacer(Modifier.height(foot))
}
/** The summary beside the page, on the page's own ground; it scrolls by itself. */
@Composable
private fun Side(app: App, top: Dp, foot: Dp, modifier: Modifier) = CompositionLocalProvider(LocalZone provides Zone.SIDE) {
    Column(modifier.offset(x = HALF).width(COL).fillMaxHeight().padding(top = top).clip(RoundedCornerShape(12.dp, 12.dp)).background(Ink.BG).cue(Part.PAGE).verticalScroll(rememberScrollState()).padding(LocalSide.current, 16.dp)) {
        app.tick; SummaryIn(app); Spacer(Modifier.height(foot - 16.dp))
    }
}
@Composable fun Rest(content: @Composable ColumnScope.() -> Unit) = Col(content = content)

/**
 * The stage: a page's top, down to its switch and the round buttons on its line, on the living silk, which runs corner to
 * corner from the top of the screen. It ends halfway down the stage's last piece, the page's solid ground rising over it with
 * the one curve. Scrolled, the page goes up over it and the silk drifts after it a fifth as far.
 */
@Composable
private fun Stage(scroll: ScrollState, top: Dp, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxWidth()) {
    val light = LocalLight.current; val flow = LocalFlow.current
    Box(Modifier.matchParentSize().padding(bottom = 10.dp).graphicsLayer { clip = true }.drawBehind {
        if (scroll.value > size.height) return@drawBehind
        val down = (scroll.value * .8f).roundToInt().toFloat()
        translate(0f, down) { drawIntoCanvas { light.silk(it.nativeCanvas, size.width, size.height - down, flow()) } }
    })
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp).background(Ink.BG, RoundedCornerShape(12.dp, 12.dp)))
    CompositionLocalProvider(LocalZone provides Zone.STAGE) { Col(Modifier.padding(top = top), content) }
}

/** The saved trips and, on their line, the page's round buttons. The open trip, tapped, opens what names, copies or deletes it. */
@Composable
fun Lead(app: App, buttons: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    val trips = app.store.trips; val at = trips.indexOf(app.trip)
    Strip(trips.mapIndexed { i, t -> t.name.trim().ifEmpty { T("New trip") }.let { Choice(it, say = if (i == at) "$it. ${T("Rename or manage this trip")}" else null) } }, at, Modifier.weight(1f)) { if (it == at) { app.phone.feel("tap"); app.open(Dlg.OfTrip()) } else app.switchTo(trips[it].id) }
    buttons()
}
/** Back up now: to Google Drive at once when it is connected, or to Settings until it is. When it lands, a tick for a moment. */
@Composable
fun BackupButton(app: App) {
    app.tick; val st = app.phone.backup(); val q = app.quick; val busy = st.connected && (st.busy || q != null && !q.done)
    when {
        !st.connected -> Round(Sign.UPLOAD, T("Set up Google Drive backup")) { app.backUp() }
        q?.done == true -> Round(Sign.CHECK, T("Backed up"), color = Ink.ACCENT) {}
        else -> Round(Sign.UPLOAD, if (busy) T("Backing up…") else T("Back up now"), enabled = !busy) { app.backUp() }
    }
}

// ---------------------------------------------------------------- over the pages
/** The light that opens along the top when the page changes. */
@Composable
private fun TopSweep(scene: Scene) = Box(Modifier.fillMaxWidth().height(1.dp).drawBehind {
    val s = scene.sweep ?: return@drawBehind; val t = ((scene.now - s.at) / 720).toFloat(); if (t < 0 || t >= 1) return@drawBehind
    val k = EASE.transform(t); val open = min(1f, k / .6f); val alpha = if (k < .6f) 1f else 1 - (k - .6f) / .4f; val x = (s.to + .5f) / s.of * size.width
    val clear = Ink.ACCENT.copy(alpha = 0f); val from = x * (1 - open); val w = size.width * open
    if (w > 0) drawRect(Brush.horizontalGradient(0f to clear, .35f to Ink.ACCENT, .65f to Ink.ACCENT, 1f to clear, startX = from, endX = from + w), Offset(from, 0f), Size(w, size.height), alpha)
})
private val CSS_EASE = CubicBezierEasing(.25f, .1f, .25f, 1f)
@Composable
private fun TabBar(app: App, scene: Scene, low: Dp, modifier: Modifier) = Box(modifier.fillMaxWidth().background(Ink.CARD).padding(bottom = low), Alignment.TopCenter) {
    Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().height(BAR).drawBehind {
        val s = scene.sweep ?: return@drawBehind; val t = ((scene.now - s.at) / 900).toFloat(); if (t < 0 || t >= 1) return@drawBehind
        val k = CSS_EASE.transform(t); val w = size.width / s.of; val x = (s.from + (s.to - s.from) * min(1f, k / .7f)) * w; val a = if (k < .15f) k / .15f else if (k < .7f) 1f else 1 - (k - .7f) / .3f
        val clear = Ink.ACCENT.copy(alpha = 0f)
        drawRect(Brush.horizontalGradient(0f to clear, .3f to Ink.ACCENT, .7f to Ink.ACCENT, 1f to clear, startX = x, endX = x + w), Offset(x, -1.dp.toPx()), Size(w, 2.dp.toPx()), a)
    }) {
        app.tabs.forEach { t ->
            val on = app.page == t; val color by animateColorAsState(if (on) Ink.ACCENT else Ink.LABEL, tween(420, easing = CSS_EASE), label = "")
            Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { app.phone.feel("tap"); app.go(t) }.semantics { selected = on }, Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) { Icon(t.sign, 22.dp, color); Say(caps(T(t.title)), Type(if (on) 600 else 500, 11, 1.0, .06), color, wraps = false) }
            }
        }
    }
}

/** One dialog at a time, over the dimmed page; tapping outside closes it. */
@Composable
private fun Layer(app: App, dialog: Dlg, top: Dp, high: Dp) {
    val scroll = rememberScrollState(); val d = LocalDensity.current; val keys = with(d) { WindowInsets.ime.union(WindowInsets.navigationBars).getBottom(d).toDp() }
    LaunchedEffect(dialog) { scroll.scrollTo(0) }
    val close = Modifier.clickable(remember { MutableInteractionSource() }, null, onClickLabel = T("Cancel")) { app.close() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .72f)).then(close).padding(bottom = keys).verticalScroll(scroll).padding(top = top, bottom = 24.dp), Alignment.TopCenter) {
        Box(Modifier.layout { m, c -> val w = min((c.maxWidth * .92f).roundToInt(), 410.dp.roundToPx()); val it = m.measure(c.copy(minWidth = w, maxWidth = w)); layout(w, it.height) { it.place(0, 0) } }, Alignment.TopCenter) { CompositionLocalProvider(LocalZone provides Zone.DIALOG, LocalInside provides true) { key(dialog) { Dialog(app, dialog, high) } } }
    }
}
