package app.tripplanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tripplanner.model.Airline
import app.tripplanner.model.Cat
import app.tripplanner.model.Cost
import app.tripplanner.model.Data
import app.tripplanner.model.Kind
import app.tripplanner.model.Line
import app.tripplanner.model.Model
import app.tripplanner.model.Often
import app.tripplanner.model.Seat
import app.tripplanner.model.Sec
import app.tripplanner.model.SecFigures
import app.tripplanner.model.Trip
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T

val Airline.says get() = if (id == "custom") T(name) else name
val Airline.from get() = home.split(" · ").joinToString(" · ") { T(it) }
val Airline.kind get() = T(if (low) "Low cost" else "Full service")
private val LINE = Modifier.drawBehind { drawRect(Ink.DIV, size = Size(size.width, 1.dp.toPx())) }

@Composable
fun Plan(app: App, stage: @Composable (@Composable ColumnScope.() -> Unit) -> Unit) {
    val t = app.trip
    stage {
        Block { Total(app) }
        Block(BLOCK) { Lead(app) { BackupButton(app); Round(Sign.PLUS, T("New trip")) { app.newTrip() } } }
    }
    Rest {
        Block(BLOCK) { Levers(app, t) }
        Block(BLOCK) { Six(app.cat, Cat.entries.map { c -> Say.pct(app.figures.share(c)).let { Choice(it, c.tone.sign, T("{name}, {p} of the trip", "name" to T(c.title), "p" to it)) } }) { app.show(it) } }
        CompositionLocalProvider(LocalZone provides Zone.PANEL) { key(app.cat) { Block(BLOCK) { Panel(app, t, app.cat) } } }
        Block { Hint(T("~ marks an estimate from typical airline and platform fees: tap it to put in the real price. Switching a section between {home} and {trip} converts its prices at the market rate, so only the fee changes.", "home" to app.home, "trip" to t.currency)) }
    }
}
/** The six sections side by side, each its sign and its share. */
@Composable
fun Six(at: Cat, options: List<Choice>, pick: (Cat) -> Unit) = Switch(options, at.ordinal, lead = true, small = true) { pick(Cat.entries[it]) }

// ---------------------------------------------------------------- the total
/** A page's total, read left to right like a headline: what it is and a word at the end of that line, the figure, a bar, and two figures side by side. */
@Composable
fun Headline(label: String, v: Double, cur: String, end: (@Composable () -> Unit)?, two: List<Triple<String, Double, Color>>, body: (@Composable ColumnScope.() -> Unit)?) = Card {
    Column(Modifier.padding(16.dp, 14.dp, 16.dp, 0.dp)) {
        Apart { Say(label, Type.label, Ink.LABEL, Modifier.cue(Part.WORD)); if (end != null) end() else Box(Modifier) { Say("", Type.label) } }
        BoxWithConstraints(Modifier.padding(top = 4.dp)) { // a very long one steps down to fit
            val size = minOf(34, ((maxWidth.value - 16) / (Say.money(v).length * .6f)).toInt())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Money(v, if (size == 34) Type.fig34 else Type(500, size, 1.0, -.02, true, true), modifier = Modifier.alignByBaseline()); Say(cur, Type(400, 14, 1.0), Ink.LABEL, Modifier.alignByBaseline().cue(Part.WORD), wraps = false) }
        }
        if (body != null) Column(Modifier.padding(top = 14.dp), content = body)
    }
    BoxWithConstraints(Modifier.padding(top = if (body != null) 12.dp else 14.dp).fillMaxWidth().then(if (body != null) LINE else Modifier)) {
        val size = pair(*two.map { Say.money(it.second) }.toTypedArray(), room = maxWidth / 2 - 33.dp)
        Row(Modifier.height(IntrinsicSize.Min)) { two.forEachIndexed { i, (name, x, color) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Ink.DIV))
            Column(Modifier.weight(1f).padding(if (i > 0) 15.dp else 16.dp, 10.dp, 16.dp, 10.dp)) { Say(name, Type.label, Ink.LABEL, Modifier.cue(Part.WIDE)); Money(x, Type(500, size, 1.15, -.01, true), color, Modifier.padding(top = 4.dp)) }
        } }
    }
}
@Composable
private fun Total(app: App) {
    val t = app.trip; val f = app.figures; val cur = app.shown; val k = app.inShown
    val all = Cat.entries.map { Bit(T(it.title), f[it].home, it.tone.lamp) }.filter { it.v > 0 && it.v.isFinite() }
    Headline(T("Trip total"), f.total * k, cur, if (t.currency == app.home) null else ({
        val other = if (cur == app.home) t.currency else app.home
        Box(Modifier.height(17.dp).cue(Part.WORD)) { Row(Modifier.requiredHeight(44.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClickLabel = T("Show totals in {cur}", "cur" to other)) { app.phone.feel("tap"); app.totalsIn(cur == app.home) }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Money(f.total * f.rate(app.home, other), Type.detail, Ink.SOFT, mark = "≈ ", unit = other); Icon(Sign.SWAP, 14.dp, Ink.SOFT)
        } }
    }), listOf(Triple(T("A person"), f.perPerson * k, Ink.ECRU), Triple(T("A day"), f.perDay * k, Ink.ECRU)),
        if (all.isEmpty()) null else ({ LitBar(all, T("Where the money goes: {list}", "list" to all.say())); Keys(all) }))
}

// ---------------------------------------------------------------- people, days and the trip's currency
@Composable
private fun Levers(app: App, t: Trip) = Card {
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360
    Row(Modifier.height(IntrinsicSize.Min)) {
        Fact(T("People"), t.people, 60, T("One person fewer"), T("One more person"), narrow, app::people)
        Box(Modifier.width(1.dp).fillMaxHeight().background(Ink.DIV))
        Fact(T("Days"), t.days, 365, T("One day fewer"), T("One more day"), narrow, app::days)
    }
    Row(Modifier.fillMaxWidth().tap(Color.Transparent, Ink.PRESS, RoundedCornerShape(0.dp), slow = 0) { app.open(Dlg.Currency(false)) }.then(LINE).semantics(true) { contentDescription = T("Trip currency: {cur}. Change", "cur" to t.currency) }
        .padding(16.dp, 13.dp, 10.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Flag(t.currency)
        Words(Words.currency(t.currency), if (t.currency == app.home) T("Home currency") else "1 ${t.currency} = ${Say.price(app.figures.rate(t.currency, app.home), app.home)} ${app.home}".replace(' ', '\u00A0') + T(if (t.manual) " · yours" else " · market rate"))
        Box(Modifier.size(44.dp).background(Ink.GROUND, CircleShape), Alignment.Center) { Icon(Sign.SWAP, 16.dp, Ink.ECRU) }
    }
}
/** A count with its two buttons beside it; on the narrowest phones, and in Spanish, its name stands over them. */
@Composable
private fun RowScope.Fact(name: String, v: Int, most: Int, less: String, more: String, narrow: Boolean, step: (Int) -> Boolean) {
    val over = narrow || Words.es; val gap = if (narrow && !Words.es) 4.dp else 6.dp; val disc = Modifier.then(if (narrow) Modifier.size(40.dp) else Modifier)
    val count = @Composable { m: Modifier -> Box(m) { Rolling("$v", v.toDouble(), Type(500, 22, 1.0, 0.0, true), Ink.ECRU) } }
    Column(Modifier.weight(1f).padding(if (narrow) 12.dp else 16.dp, 12.dp, if (narrow) 8.dp else 10.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
        if (over) Say(name, Type.label, Ink.LABEL)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap), Alignment.CenterVertically) {
            if (over) count(Modifier.weight(1f)) else Column(Modifier.weight(1f)) { Say(name, Type.label, Ink.LABEL); count(Modifier.padding(top = 4.dp)) }
            Round(Sign.MINUS, less, disc, v > 1, hold = { step(-1) }) { step(-1) }; Round(Sign.PLUS, more, disc, v < most, hold = { step(1) }) { step(1) }
        }
    }
}

// ---------------------------------------------------------------- the open section
/** A section's total, in the light of its colour: what it is, the figure, and its bar. */
@Composable
fun Lit(c: Cat, label: String, v: Double, unit: String, cur: String? = null, bar: @Composable () -> Unit) {
    val light = LocalLight.current; val flow = LocalFlow.current
    Column(Modifier.fillMaxWidth().drawBehind { drawIntoCanvas { light.veil(it.nativeCanvas, c.ordinal + 1, size.width, size.height, flow()) } }.padding(16.dp, 14.dp)) {
        Say(label, Type.label, modifier = Modifier.cue(Part.LABEL).semantics { heading() })
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) { Money(v, Type.fig34, modifier = Modifier.alignByBaseline(), cur = cur); Say(unit, Type(400, 14, 1.0), modifier = Modifier.alignByBaseline(), wraps = false) }
        Box(Modifier.padding(top = 12.dp)) { bar() }
    }
}
@Composable
private fun Panel(app: App, t: Trip, c: Cat) = Card {
    val s = t[c]; val f = app.figures[c]; val live = f.rows.filter { it.amount > 0 && it.amount.isFinite() }; val hues = c.tone.of(live.size) // each cost with something in it, a step of the section's family
    val parts = live.mapIndexed { i, x -> Bit(x.says, x.amount, hues[i]) }
    Lit(c, T("{name} · {p} of the trip", "name" to T(c.title), "p" to Say.pct(app.figures.share(c))), f.home * app.inShown, app.shown) {
        if (parts.isEmpty()) SlimBar(parts, 1.0, T("Nothing planned yet")) else SlimBar(parts, 0.0, T("Costs in this section: {list}", "list" to parts.say()))
    }
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
        val coins = listOf(app.home, t.currency).map { Choice(it, say = T("Paid in {cur}", "cur" to it)) }; val ways = listOf(Choice(T("Card"), Sign.CARD), Choice(T("Cash"), Sign.CASH))
        val coin = @Composable { m: Modifier -> Field(T("Price in"), m, 0.dp) { Switch(coins, if (s.foreign) 1 else 0) { app.price(c, it == 1) } } }
        val way = @Composable { m: Modifier -> Field(T("Paid by"), m, 0.dp) { Switch(ways, if (s.cash) 1 else 0) { if (s.cash != (it == 1)) app.change { s.cash = it == 1 } } } }
        if (t.currency == app.home) way(Modifier) else BoxWithConstraints {
            val half = (maxWidth - 12.dp) / 2; val m = rememberTextMeasurer(); val d = LocalDensity.current
            if (fits(coins, half, m, d) && fits(ways, half, m, d)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { coin(Modifier.weight(1f)); way(Modifier.weight(1f)) }
            else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { coin(Modifier); way(Modifier) }
        }
        if (c == Cat.STAYS) Switch(Data.STAYS.map { Choice(T(it.name)) }, Data.STAYS.indexOfFirst { it.id == s.platform }) { if (Data.STAYS[it].id != s.platform) app.change { s.platform = Data.STAYS[it].id } }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.DIV))
    if (c == Cat.FLIGHTS) { val a = Data.airline(s.airline)
        Item({ app.open(Dlg.Flight()) }, Modifier.cue(Part.ITEM)) {
            if (a.id == "custom") Box(Modifier.size(40.dp).background(Ink.RAISED, RoundedCornerShape(6.dp)), Alignment.Center) { Icon(Sign.PLANE, 20.dp, Ink.SOFT) } else Flag(a.code)
            Words(a.says, T("{kind} · {route} {shape}{stops}", "kind" to if (a.id == "custom") T("Your own fees") else a.kind, "route" to T(if (s.long) "long-haul" else "short-haul"), "shape" to T(if (s.roundTrip) "round trip" else "one way"),
                "stops" to if (s.stops > 0) T(", {stops} each way", "stops" to Words.n(s.stops, "stop")) else T(", direct")))
            Icon(Sign.CHEVRON, 16.dp, Ink.SOFT)
        } }
    f.rows.forEachIndexed { i, x -> key(x.key) { Item({ app.open(x.dialog(c)) }, Modifier.cue(Part.ITEM), line = i > 0 || c == Cat.FLIGHTS) {
        Words(x.says, detail(app, t, s, f, x), true, hues.getOrNull(live.indexOf(x)))
        Worth(x.amount, f.cur, if (x.est) "~" else "", if (x.amount > 0 && f.subtotal > 0) Say.pct(x.amount / f.subtotal).let { if (x.est) T("Estimate · {p}", "p" to it) else it } else null)
    } } }
    AddRow(T("Add a cost"), f.rows.isNotEmpty() || c == Cat.FLIGHTS, Modifier.cue(Part.ITEM)) { app.addCost(c) }
}
/** What a row comes to, and a word under it. */
@Composable
fun Worth(v: Double, cur: String, mark: String = "", under: String? = null, ink: Color = Ink.SOFT) = Column(horizontalAlignment = Alignment.End) {
    if (v > 0) Money(v, Type.value, cur = cur, mark = mark, unit = cur) else Say("—", Type.value, Ink.LABEL)
    if (under != null) Say(under, Type.detail, ink, Modifier.padding(top = 4.dp), wraps = false)
}
private val Line.says get() = if (kind == Kind.ITEM) name.ifEmpty { T("Untitled cost") } else T(name)
private fun Line.dialog(c: Cat) = when (kind) { Kind.ITEM -> Dlg.OfCost(c, key); Kind.SEATS -> Dlg.Seats(); Kind.BAGS, Kind.CABIN -> Dlg.Bags(); Kind.NIGHTS -> Dlg.Nights(); Kind.CLEANING -> Dlg.Cleaning(); Kind.SERVICE -> Dlg.Service(); Kind.TAXES -> Dlg.Taxes(); Kind.TIPS -> Dlg.Tips() }

/** How a cost comes about: "15 EUR × 3 people × 14 nights". */
fun math(c: Cost, t: Trip, cur: String): String {
    val parts = listOfNotNull("${c.count}".takeIf { c.count != 1 }, Words.n(t.people, "person").takeIf { c.each }, when (c.often) { Often.ONCE -> null; Often.DAY -> Words.n(t.days, "day"); Often.NIGHT -> Words.n(Model.nights(t), "night") })
    return "${Say.price(c.price, cur)} $cur" + if (parts.isEmpty()) T(", once") else parts.joinToString("") { " × $it" }
}
private fun detail(app: App, t: Trip, s: Sec, f: SecFigures, x: Line): String {
    val cur = f.cur; val p = Data.platform(s.platform)
    fun at(v: Double, guess: Boolean) = (if (guess) "~" else "") + Say.price(v, cur)
    val people = Words.n(t.people, "person"); val legs = T(if (x.times == 2) "both ways" else "one way")
    return when (x.kind) {
        Kind.ITEM -> if (x.cost!!.price > 0) math(x.cost, t, cur) else T("Tap to set a price")
        Kind.SEATS -> if (s.seat == Seat.NONE) T("None chosen: assigned free at check-in") else T("{seat}, {price} a flight · {flights} × {people}", "seat" to T(if (s.seat == Seat.EXTRA) "Extra legroom" else "Standard"), "price" to at(x.unit, x.est), "flights" to Words.n(x.times, "flight"), "people" to people)
        Kind.BAGS -> { val bags = Words.n(x.first + x.second, "bag"); val one = at(x.firstEach, s.bagFirst == null)
            if (x.first == 0) T("None checked") else if (x.second == 0) T("{bags}, one each · {price} a bag, each way · {legs}", "bags" to bags, "price" to one, "legs" to legs)
            else T("{bags} · {first} first at {p1}, {second} second at {p2}, each way · {legs}", "bags" to bags, "first" to x.first, "p1" to one, "second" to x.second, "p2" to at(x.secondEach, s.bagSecond == null), "legs" to legs) }
        Kind.CABIN -> if (s.cabin) T("{price} a way · {legs} × {people}", "price" to at(x.unit, x.est), "legs" to legs, "people" to people)
            else T("Personal item only (a cabin bag is ~{price} a way)", "price" to Say.price(s.cabinPrice ?: Data.airline(s.airline).let { Model.fee(it, it.cabin, s.long) * app.figures.rate("USD", cur) }, cur))
        Kind.NIGHTS -> if (x.unit > 0) T("{price} a night for {people} × {nights}", "price" to "${at(x.unit, x.est)} $cur", "people" to people, "nights" to Words.n(x.times, "night")) else T("Tap to set the price a night")
        Kind.CLEANING -> T(if (s.cleaning != null) "Your price, once per stay" else p.cleaningNote)
        Kind.SERVICE -> T("{pct}% of nights and cleaning · {note}", "pct" to Say.points(x.pct), "note" to T(p.serviceNote))
        Kind.TAXES -> "${Say.points(x.pct)}%" + (if (x.cityTax > 0) T(" + city tax {price} a person a night", "price" to at(x.cityEach, s.cityTaxNight == null)) else "") + " · " + T(x.tax!!.note)
        Kind.TIPS -> T("{pct}% on food and drink", "pct" to Say.points(x.pct))
    }
}
