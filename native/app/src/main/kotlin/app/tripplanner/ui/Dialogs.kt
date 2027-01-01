package app.tripplanner.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tripplanner.model.Airline
import app.tripplanner.model.Cat
import app.tripplanner.model.Data
import app.tripplanner.model.Fee
import app.tripplanner.model.Kind
import app.tripplanner.model.Model
import app.tripplanner.model.Often
import app.tripplanner.model.Seat
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T
import java.util.TreeSet
import kotlin.math.abs

/** What is open, if what it shows is still there. */
@Composable
fun Dialog(app: App, d: Dlg, high: Dp) {
    app.tick
    when (d) {
        is Dlg.OfCost -> CostDialog(app, d)
        is Dlg.Flight -> if (d.airlines) AirlinePicker(app, d, high) else FlightDialog(app, d)
        is Dlg.Seats -> SeatsDialog(app)
        is Dlg.Bags -> BagsDialog(app)
        is Dlg.Nights -> NightsDialog(app)
        is Dlg.Cleaning, is Dlg.Service, is Dlg.Taxes, is Dlg.Tips -> RateDialog(app, d)
        is Dlg.Spend -> SpendDialog(app, d)
        is Dlg.Currency -> CurrencyDialog(app, d, high)
        is Dlg.Fees -> FeesDialog(app)
        is Dlg.OfTrip -> { val t = app.trip
            Sheet(app, T("Trip"), "${Words.n(t.days, "day")} · ${Words.n(t.people, "person")}") {
                piece { Field(T("Name"), top = 0.dp) { TextWell(t.name, T("Where to?"), T("Name"), 40, d.isNew) { v -> app.change { t.name = v } } } }
                actions { Pill(T("Duplicate")) { app.duplicate(t.id) }; Pill(T("Delete")) { app.open(Dlg.Delete(t.id)) } }
                actions(10.dp) { Done(app) }
            } }
        is Dlg.Delete -> app.store.trips.find { it.id == d.id }?.let { t -> Ask(app, T("Delete trip"), t.name, T("{name} and all its costs will be gone from this device.", "name" to t.name), T("Delete"), T("Keep it")) { app.delete(t.id) } } ?: Gone(app)
        is Dlg.AutoBackup -> { val st = app.phone.backup()
            Sheet(app, T("Automatic backups"), T("Google Drive")) {
                piece { Field(T("How often"), top = 0.dp) { Switch(OFTEN.map { Choice(T(it.second)) }, OFTEN.indexOfFirst { it.first == st.frequency }) { app.store.saveNow(); app.phone.schedule(OFTEN[it].first, st.wifiOnly); app.draw() } } }
                piece { Field(T("Network")) { Switch(listOf(Choice(T("Wi-Fi only")), Choice(T("Any network"))), if (st.wifiOnly) 0 else 1) { app.phone.schedule(st.frequency, it == 0); app.draw() } } }
                piece { Note(T("Wi-Fi only never uses mobile data. Off backs up only when you tap the round button at the top of a page.")) }
                actions { Done(app) }
            } }
        is Dlg.RestoreFrom -> Sheet(app, T("Restore"), T("Google Drive or a file")) {
            piece { Say(T("Google Drive's backup replaces the trips on this phone; a backup file adds its trips to them."), Type.text, Ink.SOFT) }
            actions { Pill(T("From Google Drive")) { app.close(); app.phone.fetchBackup(); app.draw() }; Pill(T("From a file")) { app.close(); app.phone.pickFile() } }
            actions { Pill(T("Cancel")) { app.close() } }
        }
        is Dlg.Restore -> { val at = d.found.exported?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
            Ask(app, T("Restore this backup?"), T("From Google Drive"), T("It replaces the trips on this phone with the backup's {trips}: {names}.", "trips" to Words.n(d.found.names.size, "trip"), "names" to d.found.names.joinToString(", ")) +
                if (at != null) " " + T("Made {when}.", "when" to Say.made(at)) else "", T("Restore")) { app.restore(d) } }
        is Dlg.BackupFailed -> Sheet(app, T("Couldn't back up"), T("Google Drive")) {
            piece { Say(d.text, Type.text, Ink.SOFT) }
            actions { Pill(T("Backup settings")) { app.close(); app.go(Tab.SETTINGS, true) }; Done(app, T("OK")) }
        }
        is Dlg.Message -> Sheet(app, d.title, d.sub) { piece { Say(d.text, Type.text, Ink.SOFT) }; actions { Done(app, T("OK")) } }
    }
}
@Composable private fun Gone(app: App) = LaunchedEffect(Unit) { app.close() }

// ---------------------------------------------------------------- what a dialog is made of
/** A dialog's parts, which arrive one after another. */
private object Pieces {
    @Composable fun piece(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().cue(Part.PIECE)) { content() }
    @Composable fun actions(top: Dp = 16.dp, content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().cue(Part.PIECE)) { Actions(top = top) { content() } }
}
@Composable
private fun Sheet(app: App, title: String, sub: String, body: @Composable Pieces.() -> Unit) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current; val fields = remember { Fields { focus.clearFocus(); app.close() } }
    Column(Modifier.fillMaxWidth().cue(Part.PAGE).clip(RoundedCornerShape(12.dp)).background(Ink.CARD).clickable(remember { MutableInteractionSource() }, null) { focus.clearFocus() }.padding(16.dp, 20.dp, 16.dp, 16.dp)) {
        Column(Modifier.fillMaxWidth().cue(Part.BLOCK).padding(bottom = 16.dp)) {
            Box(Modifier.cue(Part.TITLE)) { Say(caps(title), Type(600, 22, 1.0, .04), modifier = Modifier.semantics { heading() }) }
            if (sub.isNotEmpty()) Say(sub, Type(400, 14, 1.35), Ink.SOFT, Modifier.padding(top = 4.dp))
        }
        CompositionLocalProvider(LocalFields provides fields) { Column(Modifier.fillMaxWidth().cue(Part.BLOCK)) { Pieces.body() } }
    }
}
@Composable private fun Done(app: App, label: String = T("Done")) = Pill(label, Modifier.cue(Part.BUTTON), lit = true) { app.close() }
@Composable private fun Ask(app: App, title: String, sub: String, text: String, go: String, no: String = T("Cancel"), on: () -> Unit) = Sheet(app, title, sub) {
    piece { Say(text, Type.text, Ink.SOFT) }; actions { Pill(no) { app.close() }; Pill(go, Modifier.cue(Part.BUTTON), lit = true, on = on) }
}
/** A long list to choose from, from side to side of its dialog. */
@Composable
private fun Picker(high: Dp, content: @Composable () -> Unit) = Column(Modifier.layout { m, c -> val out = 16.dp.roundToPx(); val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * out, maxWidth = c.maxWidth + 2 * out)); layout(c.maxWidth, p.height) { p.place(-out, 0) } }.fades(minOf(high * .52f, 420.dp))) { content() }
/** Figures to compare, on the page's darker ground. */
@Composable
private fun Box2(top: Dp = 12.dp, content: @Composable () -> Unit) = Column(Modifier.padding(top = top).fillMaxWidth().clip(RoundedCornerShape(corner)).background(Ink.GROUND).padding(vertical = 2.dp)) { content() }
@Composable
private fun Est(name: String, detail: String?, line: Boolean, on: Boolean = false, end: @Composable RowScope.() -> Unit) = Item(null, if (on) Modifier.drawBehind { drawRect(Ink.ACCENT, Offset(0f, 10.dp.toPx()), Size(2.dp.toPx(), size.height - 20.dp.toPx())) } else Modifier, line, 10.dp, 0.dp) { Words(name, detail, ink = if (on) Ink.ACCENT else Ink.ECRU); end() }

// ---------------------------------------------------------------- a cost
@Composable
private fun CostDialog(app: App, d: Dlg.OfCost) {
    val c = app.cost(d) ?: return Gone(app); val t = app.trip; val cur = app.figures[d.cat].cur
    Sheet(app, c.name.ifEmpty { T("New cost") }, T(d.cat.title)) {
        piece { Field(T("What it is"), top = 0.dp) { TextWell(c.name, T("Lunch, museum pass, ferry…"), T("What it is"), first = d.isNew) { v -> app.change { c.name = v } } } }
        piece { Field(T("Price")) { MoneyWell(c.price.takeIf { it > 0 }, cur, T("Price")) { v -> app.change { c.price = v ?: 0.0 } } } }
        piece { Field(T("Who it's for")) { Switch(listOf(Choice(T("The group"), Sign.GROUP), Choice(T("Each person"), Sign.PERSON)), if (c.each) 1 else 0) { app.change { c.each = it == 1 } } } }
        piece { Field(T("How often")) { Switch(listOf("Once", "Every day", "Every night").map { Choice(T(it)) }, c.often.ordinal) { app.change { c.often = Often.entries[it] } } } }
        piece { Box(Modifier.padding(top = 16.dp)) { Stepper(T("Times"), T(when (c.often) { Often.ONCE -> "How many of it"; Often.DAY -> "How many each day"; Often.NIGHT -> "How many each night" }), c.count, c.count > 1, c.count < 99, T("Fewer"), T("More")) { by -> app.step(c.count, by, 1, 99) { c.count = it } } } }
        piece { Result(math(c, t, cur), c.price * Model.quantity(c, t), cur) }
        actions { Bin(T("Delete this cost")) { app.delete(d) }; Done(app) }
    }
}

// ---------------------------------------------------------------- flights
@Composable
private fun AirlinePicker(app: App, d: Dlg.Flight, high: Dp) {
    val s = app.trip[Cat.FLIGHTS]; var query by remember { mutableStateOf("") }; val q = query.lowercase()
    val list = Data.AIRLINES.filter { q.isEmpty() || "${it.name} ${it.code} ${it.home} ${it.from}".lowercase().contains(q) }
    fun choose(id: String) { val at = app.tap; app.change { s.airline = id; d.airlines = false }; app.scene?.dialogIn(at) }
    Sheet(app, T("Airline"), T("Seat and bag fees follow it")) {
        piece { TextWell(query, T("Search"), T("Search airlines"), done = { choose((list.firstOrNull() ?: Data.OTHER).id) }) { query = it } }
        piece { Box(Modifier.padding(top = 8.dp)) { Picker(high) {
            list.forEachIndexed { i, a -> key(a.id) { Item({ choose(a.id) }, line = i > 0) { Flag(a.code, 36.dp); Words(a.name, "${a.kind} · ${a.from}" + if (a.longHaul) "" else T(" · short-haul only")); if (s.airline == a.id) Icon(Sign.CHECK, 18.dp, Ink.ACCENT, weight = 2f) } } }
            if (list.isEmpty()) Say(T("No airline by that name. Choose \"Another airline\" and type its fees."), Type.hint, Ink.LABEL, Modifier.padding(16.dp, 14.dp))
            Item({ choose(Data.OTHER.id) }, line = true) { Words(T("Another airline"), T("Type its seat and bag prices yourself")); if (s.airline == Data.OTHER.id) Icon(Sign.CHECK, 18.dp, Ink.ACCENT, weight = 2f) }
        } } }
    }
}
@Composable
private fun FlightDialog(app: App, d: Dlg.Flight) {
    val s = app.trip[Cat.FLIGHTS]; val a = Data.airline(s.airline); val own = a.id == Data.OTHER.id
    Sheet(app, T("Flights"), a.says) {
        piece { Row(Modifier.fillMaxWidth().tap(Ink.RAISED, Ink.CHOSEN, RoundedCornerShape(corner)) { val at = app.tap; d.airlines = true; app.draw(); app.scene?.dialogIn(at) }.defaultMinSize(minHeight = 50.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(Sign.PLANE, 22.dp, Ink.SOFT); Words(a.says, if (own) T("Your own seat and bag prices") else "${a.kind} · ${a.from} · ${T("tap to change")}"); Icon(Sign.CHEVRON, 16.dp, Ink.SOFT)
        } }
        piece { Field(T("Route")) { Switch(listOf("Short-haul", "Long-haul").map { Choice(T(it)) }, if (s.long) 1 else 0) { app.change { s.long = it == 1 } } } }
        piece { Field(T("Journey")) { Switch(listOf("One way", "Round trip").map { Choice(T(it)) }, if (s.roundTrip) 1 else 0) { app.change { s.roundTrip = it == 1 } } } }
        piece { Field(T("Stops each way")) { Switch(listOf("Direct", "1 stop", "2 stops").map { Choice(T(it)) }, s.stops.coerceIn(0, 2)) { app.change { s.stops = it } } } }
        piece { Fees(app, a, false) }
        piece { Note(listOfNotNull(T("Seats are paid on every flight, bags once each way. Long-haul: across an ocean, roughly six hours or more."), if (a.longHaul) null else T("{airline} flies short-haul only, so its short-haul fees apply.", "airline" to a.says),
            T("Fees are typical for the cheapest economy fare and vary by route and date.")).joinToString(" ")) }
        actions { Done(app) }
    }
}
/** The airline's typical fees: how often each is paid, in the section's money, with the airline's dollars under it. */
@Composable
private fun Fees(app: App, a: Airline, bags: Boolean) {
    if (a.id == Data.OTHER.id) return Note(T("Type this airline's seat and bag prices in Seats and Bags."))
    val long = app.trip[Cat.FLIGHTS].long; val cur = app.figures[Cat.FLIGHTS].cur; val usd = app.figures.rate("USD", cur)
    Box2 {
        @Composable fun fee(f: Fee, name: String, each: String, line: Boolean = true) { val v = Model.fee(a, f, long)
            Est(T(name), T(each).takeIf { v > 0 }, line) { Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!(v > 0)) Say(T("Included"), Type.value, wraps = false)
                else if (cur != "USD" && usd.isFinite()) { Say("~${Say.price(v * usd, cur)} $cur", Type.value, wraps = false); Say("${Say.plain(v)} USD", Type.detail, Ink.SOFT, wraps = false) }
                else Say("~${Say.plain(v)} USD", Type.value, wraps = false)
            } } }
        if (!bags) { fee(a.seat, "Standard seat", "Each flight", false); fee(a.extra, "Extra legroom", "Each flight") }
        fee(a.bag1, "First checked bag", "Each way", !bags); if (bags) fee(a.bag2, "Second checked bag", "Each way"); fee(a.cabin, "Cabin bag", "Each way")
    }
}
@Composable
private fun SeatsDialog(app: App) {
    val t = app.trip; val s = t[Cat.FLIGHTS]; val f = app.figures[Cat.FLIGHTS]; val cur = f.cur; val a = Data.airline(s.airline); val x = f.row("seats")!!
    val est = Say.price(Model.fee(a, if (s.seat == Seat.EXTRA) a.extra else a.seat, s.long) * app.figures.rate("USD", cur), cur)
    Sheet(app, T("Seats"), "${a.says} · ${T(if (s.long) "long-haul" else "short-haul")}") {
        piece { Field(T("Seat"), top = 0.dp) { Switch(listOf("None", "Standard", "Extra legroom").map { Choice(T(it)) }, s.seat.ordinal) { app.change { s.seat = Seat.entries[it] } } } }
        if (s.seat == Seat.NONE) piece { Note(T("The airline assigns a seat free at check-in. Families may not sit together.")) }
        else {
            piece { Field(T("Your price a seat, per flight")) { MoneyWell(s.seatPrice, cur, T("Your price a seat, per flight"), est) { v -> app.change { s.seatPrice = v } } } }
            piece { Note(T(if (s.seat == Seat.EXTRA) "Leave it empty to use {airline}'s typical extra legroom seat, ~{price}." else "Leave it empty to use {airline}'s typical standard seat, ~{price}.", "airline" to a.says, "price" to "$est $cur")) }
        }
        piece { Result(if (x.amount > 0) "${Say.price(x.unit, cur)} × ${Words.n(x.times, "flight")} × ${Words.n(t.people, "person")}" else T("No seat fees"), x.amount, cur) }
        actions { Done(app) }
    }
}
@Composable
private fun BagsDialog(app: App) {
    val t = app.trip; val s = t[Cat.FLIGHTS]; val f = app.figures[Cat.FLIGHTS]; val cur = f.cur; val a = Data.airline(s.airline); val x = f.row("bags")!!
    fun est(fee: Fee) = Model.fee(a, fee, s.long) * app.figures.rate("USD", cur)
    val count = x.first + x.second; val one = x.first - x.second; val most = 2 * t.people; val amount = x.amount + (f.row("cabin")?.amount ?: 0.0)
    Sheet(app, T("Bags"), a.says) {
        piece { Field(T("Checked bags, for everyone"), top = 0.dp) { Stepper(T("Checked bags"), if (count == 0) T("None checked") else if (x.second == 0) T("{people} with one each", "people" to Words.n(one, "person")) else if (one == 0) T("{people} with two each", "people" to Words.n(x.second, "person"))
            else T("{two} with two, {one} with one", "two" to Words.n(x.second, "person"), "one" to Words.n(one, "person")), count, count > 0, count < most, T("One bag fewer"), T("One more bag")) { by -> app.step(s.bagCount, by, 0, 2 * t.people) { s.bagCount = it } } } }
        piece { Note(T("Bags are shared out one a person first: an airline's dearer second-bag price is only for a person's second bag, so it starts past {people}. Two each at most.", "people" to Words.n(t.people, "bag"))) }
        if (x.first > 0) piece { Field(T("First bag, each way")) { MoneyWell(s.bagFirst, cur, T("First bag, each way"), Say.price(est(a.bag1), cur)) { v -> app.change { s.bagFirst = v } } } }
        if (x.second > 0) piece { Field(T("A person's second bag, each way")) { MoneyWell(s.bagSecond, cur, T("A person's second bag, each way"), Say.price(est(a.bag2), cur)) { v -> app.change { s.bagSecond = v } } } }
        if (est(a.cabin) > 0 || s.cabinPrice != null) {
            piece { Field(T("On board")) { Switch(listOf(Choice(T("Personal item"), Sign.BACKPACK), Choice(T("Cabin bag"), Sign.SUITCASE)), if (s.cabin) 1 else 0) { app.change { s.cabin = it == 1 } } } }
            if (s.cabin) piece { Field(T("Your price for the cabin bag, each way")) { MoneyWell(s.cabinPrice, cur, T("Your price for the cabin bag, each way"), Say.price(est(a.cabin), cur)) { v -> app.change { s.cabinPrice = v } } } }
        } else piece { Note(T("A cabin bag is included with {airline}'s cheapest fare.", "airline" to a.says)) }
        piece { Fees(app, a, true) }
        piece { Result(if (amount > 0) T("All the bags, each way × {legs}", "legs" to T(if (s.roundTrip) "both ways" else "one way")) else T("No bag fees"), amount, cur) }
        actions { Done(app) }
    }
}

// ---------------------------------------------------------------- stays, and food's service
/** The price a night for the trip's people, then for other numbers of people: what the listing shows for each. */
@Composable
private fun NightsDialog(app: App) {
    val t = app.trip; val s = t[Cat.STAYS]; val f = app.figures[Cat.STAYS]; val cur = f.cur; val x = f.row("nights")!!; val p = Data.platform(s.platform); val nights = Model.stayNights(s, t)
    fun guess(n: Int) = Model.night(s, n).price.let { if (it > 0) Say.price(it, cur) else "0" }
    fun set(n: Int, v: Double?) = app.change { if (v != null && v > 0) s.byPeople[n] = v else s.byPeople.remove(n) }
    val others = remember { TreeSet(listOf(t.people - 1, t.people + 1, t.people + 2) + s.byPeople.keys) }.filter { it in 1..60 && it != t.people } // one being emptied stays while this is open
    Sheet(app, T("Nights"), T(p.name)) {
        val label = T("Price a night, for {people}", "people" to Words.n(t.people, "person"))
        piece { Field(label, top = 0.dp) { MoneyWell(s.byPeople[t.people], cur, label, guess(t.people)) { set(t.people, it) } } }
        piece { Note("${T(p.guestNote)}. " + T("The plan uses the price for the trip's people. For other numbers it estimates the way most hosts charge: the price covers {n} guests, and each guest past them adds about {pct} of a night. Type the prices you see to replace the estimates; with two typed, it follows the step between them.",
            "n" to Data.GUESTS, "pct" to "${Math.round(Data.GUEST_SHARE * 100)}%")) }
        piece { Field(T("For other numbers of people")) { Card(color = Color.Transparent) { others.forEachIndexed { i, n -> key(n) { val who = Words.n(n, "person")
            Item(line = i > 0) { Words(T("For {people}", "people" to who), T(if (s.byPeople[n] != null) "Your price" else "Estimate")); SmallWell(s.byPeople[n], T("Price a night, for {people}", "people" to who), guess(n)) { set(n, it) } }
        } } } } }
        piece { Box(Modifier.padding(top = 16.dp)) { Stepper(T("Nights"), T(if (s.nights == null) "The trip's {nights}" else "Yours · the trip has {nights}", "nights" to Words.n(Model.nights(t), "night")), nights, nights > 0, nights < 365, T("One night fewer"), T("One more night")) { by -> app.step(Model.stayNights(s, t), by, 0, 365) { s.nights = it } } } }
        if (s.nights != null) actions(12.dp) { Pill(T("Follow the trip's nights")) { app.change { s.nights = null } } }
        piece { Result("${if (x.est) "~" else ""}${Say.price(x.unit, cur)} $cur × ${Words.n(nights, "night")}", x.amount, cur) }
        actions { Done(app) }
    }
}
/** One fee or tax: the estimate it goes by, until yours is typed. */
@Composable
private fun RateDialog(app: App, d: Dlg) {
    val t = app.trip; val c = if (d is Dlg.Tips) Cat.FOOD else Cat.STAYS; val s = t[c]; val f = app.figures[c]; val cur = f.cur; val p = Data.platform(s.platform)
    fun sum(vararg of: Kind) = "${Say.price(f.rows.filter { it.kind in of }.sumOf { it.amount }, cur)} $cur"
    when (d) {
        is Dlg.Cleaning -> { val x = f.row("cleaning")!!; val est = Say.price(if (Model.stayNights(s, t) > 0) Model.night(s, t.people).base * p.cleaning else 0.0, cur)
            Sheet(app, T("Cleaning"), T(p.name)) {
                piece { Field(T("Cleaning fee, once per stay"), top = 0.dp) { MoneyWell(s.cleaning, cur, T("Cleaning fee, once per stay"), est) { v -> app.change { s.cleaning = v } } } }
                piece { Note(T(p.cleaningNote) + (if (p.cleaning > 0) T(": ~{price} here", "price" to "$est $cur") else "") + ". " + T("Leave it empty to use the estimate, or type the listing's fee.")) }
                piece { Result(T(if (s.cleaning != null) "Your price" else "Estimate"), x.amount, cur) }
                actions { Done(app) }
            } }
        is Dlg.Service -> { val x = f.row("service")
            Sheet(app, T("Service fee"), T(p.name)) {
                piece { Field(T("Of nights and cleaning"), top = 0.dp) { MoneyWell(s.service, "%", T("Of nights and cleaning"), Say.plain(p.service)) { v -> app.change { s.service = v } } } }
                piece { Note(T(p.serviceNote) + if (p.service > 0) ": " + T("up to {pct}% where it's charged. Some listings already include it in the price; type 0 for those.", "pct" to Say.plain(p.service)) else ". " + T("Type a fee only if your booking shows one.")) }
                piece { Result(T("{pct}% of {amount}", "pct" to Say.points(x?.pct ?: 0.0), "amount" to sum(Kind.NIGHTS, Kind.CLEANING)), x?.amount ?: 0.0, cur) }
                actions { Done(app) }
            } }
        is Dlg.Taxes -> { val x = f.row("taxes")!!; val e = x.tax!!
            Sheet(app, T("Taxes"), T(p.name)) {
                piece { Field(T("Tax rate, on nights and cleaning"), top = 0.dp) { MoneyWell(s.tax, "%", T("Tax rate, on nights and cleaning"), Say.points(e.pct)) { v -> app.change { s.tax = v } } } }
                piece { Field(T("City tax, a person a night")) { MoneyWell(s.cityTaxNight, cur, T("City tax, a person a night"), if (e.city > 0) Say.price(e.city, cur) else "0") { v -> app.change { s.cityTaxNight = v } } } }
                piece { Note(T(e.note) + if (e.dest) ". " + T("The estimate follows the trip's currency, {cur}; type the rate and the city tax you see to replace it.", "cur" to t.currency)
                    else ", " + T("about {pct}% on average. Many European cities add a city tax of 1 to 10 euros a person a night; type it if you know it.", "pct" to Say.plain(e.pct))) }
                piece { Result("${Say.points(x.pct)}%" + if (x.cityTax > 0) T(" + city tax") else "", x.amount, cur) }
                actions { Done(app) }
            } }
        else -> { val x = f.row("service")!!
            Sheet(app, T("Service and tips"), T("Food & drink")) {
                piece { Field(T("On top of food and drink"), top = 0.dp) { MoneyWell(s.service.takeIf { it != null && it > 0 }, "%", T("On top of food and drink")) { v -> app.change { s.service = v ?: 0.0 } } } }
                piece { Note(T("The workbook's service fee: 10% is usual where service isn't in the price. Type 0 where it is.")) }
                piece { Result(T("{pct}% of {amount}", "pct" to Say.points(x.pct), "amount" to sum(Kind.ITEM)), x.amount, cur) }
                actions { Done(app) }
            } }
    }
}

// ---------------------------------------------------------------- what was paid
/** A cost on the Expenses page: its budget, what has been paid and what is left; add what you paid, or take a payment off. */
@Composable
private fun SpendDialog(app: App, d: Dlg.Spend) {
    val t = app.trip; val s = t[d.cat]; val x = app.actuals[d.cat]; val l = x.lines.find { it.key == d.key } ?: return Gone(app); val cur = x.cur; val over = Model.over(l.spent, l.budget); val own = s.extras.find { it.id == d.key }
    val since = remember { System.currentTimeMillis() }
    Sheet(app, if (l.extra && !l.lost && l.name.isEmpty()) T("New cost") else l.says(d.cat), T(d.cat.title)) {
        if (own != null && l.extra) piece { Box(Modifier.padding(bottom = 16.dp)) { Field(T("What it is"), top = 0.dp) { TextWell(own.name, T("Taxi, souvenirs, a show…"), T("What it is"), first = d.isNew) { v -> app.change { own.name = v } } } } }
        piece { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(corner)).background(Ink.GROUND)) {
            Row(Modifier.drawBehind { for (i in 1..2) drawRect(Ink.DIV, Offset(size.width * i / 3, 0f), Size(1.dp.toPx(), size.height)) }) {
                listOf(Triple(T("Budget"), l.budget, false), Triple(T("Spent"), l.spent, false), Triple(T(if (over) "Over budget" else "Left"), abs(l.budget - l.spent), over)).forEach { (name, v, warns) ->
                    Column(Modifier.weight(1f).padding(12.dp, 12.dp, 8.dp, 10.dp)) { Say(name, Type.label, Ink.LABEL); Money(v, Type(500, 16, 1.0, -.01, true, true), if (warns) Ink.SHORT else Ink.ECRU, Modifier.padding(top = 4.dp), cur = cur) } }
            }
            Thin(l.spent, l.budget, d.cat.tone.bar, Modifier.padding(12.dp, 2.dp, 12.dp, 12.dp))
        } }
        piece { Note(if (l.whole) T(if (d.cat == Cat.FLIGHTS) "The plan's fares with their seats and bags. Type what the tickets cost you with them: all of it, or each booking on its own." else "The plan's nights with cleaning, fees and taxes. Type what the stay cost you: all of it, or each booking on its own.")
            else if (l.cost != null) T("In the plan: {math}", "math" to math(l.cost, t, cur) + if (d.cat == Cat.FOOD && (s.service ?: 0.0) > 0) T(", + {pct}% service", "pct" to Say.points(s.service!!)) else "")
            else T("Not in the plan, so all of it is over the budget. To give it a budget, add it on the Plan page.")) }
        piece { Field(T("Add what you paid")) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { MoneyWell(d.draft, cur, T("Add what you paid"), done = { app.pay(d) }) { d.draft = it } }
            Round(Sign.PLUS, T("Add it"), enabled = (d.draft ?: 0.0) > 0) { app.pay(d) }
        } } }
        if (l.entries.isNotEmpty()) piece { Field("${T("Paid")} · ${l.entries.size}") { Box2(0.dp) { l.entries.reversed().forEachIndexed { i, e -> key(e.id) {
            Box(Modifier.rises(e.at > since)) { Item(null, line = i > 0, pad = 10.dp, least = 0.dp) { Words("${Say.price(e.amount, cur)} $cur", Say.moment(e.at)); Round(Sign.TRASH, T("Take this payment off")) { app.unpay(d, e.id) } } }
        } } } } }
        actions { if (l.extra) Bin(T("Delete this cost")) { app.delete(d) }; Done(app) }
    }
}
/** Something just added rises into its place. */
@Composable
private fun Modifier.rises(new: Boolean): Modifier {
    val calm = LocalScene.current.calm; val k = remember { Animatable(if (new && !calm) 0f else 1f) }; LaunchedEffect(Unit) { k.animateTo(1f, tween(420, easing = LAND)) }
    return graphicsLayer { alpha = k.value; translationY = 12.dp.toPx() * (1 - k.value) }
}

// ---------------------------------------------------------------- currencies
@Composable
private fun CurrencyDialog(app: App, d: Dlg.Currency, high: Dp) {
    var query by remember { mutableStateOf("") }; val q = query.lowercase(); val h = app.home; val now = if (d.home) h else app.trip.currency
    val list = Data.CURRENCIES.filter { q.isEmpty() || "${it.code} ${it.name} ${Words.currency(it.code)}".lowercase().contains(q) }
    Sheet(app, T(if (d.home) "Home currency" else "Trip currency"), T(if (d.home) "What totals add up in" else "What you pay in there")) {
        piece { TextWell(query, T("Search"), T("Search currencies"), done = { list.firstOrNull()?.let { app.choose(d, it.code) } }) { query = it } }
        piece { Box(Modifier.padding(top = 8.dp)) { Picker(high) {
            list.forEachIndexed { i, c -> key(c.code) { val v = app.rates(c.code, h); Item({ app.choose(d, c.code) }, line = i > 0) { Flag(c.code, 36.dp); Words(Words.currency(c.code), c.code)
                if (c.code != h && v.isFinite()) Say("${Say.price(v, h)} $h", Type.value, wraps = false); if (now == c.code) Icon(Sign.CHECK, 18.dp, Ink.ACCENT, weight = 2f) } } }
            if (list.isEmpty()) Say(T("No currency by that name."), Type.hint, Ink.LABEL, Modifier.padding(16.dp, 14.dp))
        } } }
    }
}
/** What paying in another currency costs, with this trip's numbers. */
@Composable
private fun FeesDialog(app: App) {
    val t = app.trip; val h = app.home; val cur = t.currency; val abroad = cur != h; val c = app.figures.cash; val market = app.figures.rate(cur, h); val fee = app.settings.cardFee / 100
    Sheet(app, T("Cash rate"), if (abroad) T("What {cur} in cash costs you", "cur" to cur) else T("What cash costs you")) {
        piece { Column(Modifier.fillMaxWidth().background(Ink.CHOSEN, RoundedCornerShape(corner)).padding(16.dp, 14.dp), Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Sign.CASH, 15.dp, Ink.SOFT); Say(T(if (c.viaDollars) "Dollars, changed there" else "The exchange house's rate"), Type.label) }
            Say(if (c.viaDollars) T("You buy dollars at home and change them into {cur} there. Type what a dollar costs at home and how many {cur} it gets you there (the \"buy\" rate for dollars on their board).", "cur" to cur)
                else T("Exchange houses sell cash for a little more than the market rate and keep the difference. Type the rate on their board (the \"sell\" rate{for}), and every section paid in cash uses it.", "for" to if (abroad) T(" for {cur}", "cur" to cur) else ""), Type.hint, Ink.SOFT)
        } }
        if (abroad && market > 0) {
            piece { Box2 {
                @Composable fun way(name: String, detail: String, v: Double, line: Boolean = true, on: Boolean = false) = Est(name, detail, line, on) { Say("${Say.rate(v)} $h", Type.value, wraps = false) }
                way(T("Market rate"), T("The mid-market rate") + if (t.manual) T(" (your own)") else "", market, false)
                way(T("By card"), T("+{pct} card fee", "pct" to "${Say.points(app.settings.cardFee)}%"), market * (1 + fee))
                way(T(if (c.viaDollars) "In cash, via dollars" else "In cash"), if (c.set) Say.over(c.rate, market) else T("At the market rate until you type yours"), c.rate, on = true)
            } }
            piece { Note(T("What 1 {cur} costs you each way, today.", "cur" to cur)) }
        }
        actions { Done(app) }
    }
}
