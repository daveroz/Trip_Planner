package app.tripplanner.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.tripplanner.model.Cat
import app.tripplanner.model.Model
import app.tripplanner.model.Trip
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T

val OFTEN = listOf("off" to "Off", "daily" to "Daily", "weekly" to "Weekly", "monthly" to "Monthly")

/** The backups, the saved trips, then the currencies and the rates this trip uses. */
@Composable
fun Settings(app: App, stage: @Composable (@Composable ColumnScope.() -> Unit) -> Unit) {
    val st = app.phone.backup(); val q = app.quick; val busy = st.busy || q != null && !q.done
    stage {
        Block { LastBackup(st, busy) }
        Block(BLOCK) {
            if (!st.connected) Pill(T("Connect Google Drive"), Modifier.fillMaxWidth(), lit = true, rests = st.busy) { app.phone.connect(); app.draw() }
            else Pill(if (q?.done == true) T("Backed up") else if (busy) T("Backing up…") else T("Back up now"), Modifier.fillMaxWidth(), lit = true, rests = busy, sign = Sign.CHECK.takeIf { q?.done == true }) { app.backUp() }
        }
    }
    Rest {
        Block(BLOCK) { Card {
            if (st.setup) Column(Modifier.padding(16.dp)) {
                Say(T("Google lets the app into Drive only once it's registered in Google Cloud, a one-time setup (see the README). Register it with these two, exactly:"), Type.text, Ink.SOFT, Modifier.padding(bottom = 8.dp))
                SelectionContainer { Say("${st.name}\nSHA-1 ${st.sha1}", Type(500, 12, 1.5).copy(fontFamily = FontFamily.Monospace), Ink.SOFT) }
            }
            if (st.connected) {
                Row2(Sign.CALENDAR, T("Automatic backups"), if (st.wifiOnly) T("Wi-Fi only") else T("Any network"), T(OFTEN.first { it.first == st.frequency }.second), line = st.setup) { app.open(Dlg.AutoBackup()) }
                Row2(Sign.DOWNLOAD, T("Restore"), enabled = !st.busy) { app.open(Dlg.RestoreFrom()) }
            } else Row2(Sign.DOWNLOAD, T("Restore from a file"), line = st.setup) { app.phone.pickFile() }
            Row2(Sign.SHARE, T("Save a backup file")) { app.exportFile() }
            if (st.connected) Item(null, Modifier.cue(Part.ITEM), true) {
                Icon(Sign.PERSON, 20.dp, Ink.ACCENT, Modifier.padding(end = 4.dp))
                Column(Modifier.weight(1f)) { Say(if (st.account != null) T("Signed in") else T("Signed in to Google Drive"), Type.name); if (st.account != null) Say(st.account, Type.detail, Ink.SOFT, Modifier.padding(top = 4.dp), lines = 1) }
                Quiet(T("Disconnect")) { app.phone.disconnect(); app.draw() }
            }
        } }
        Block { Hint(T("A copy of every trip, with its people, days, currency and costs, goes to a Trip planner folder in your own Google Drive, as often as you choose. The trip planner has no server.")) }
        Block { Head(T("Saved trips")) }
        app.store.trips.forEachIndexed { i, t -> key(t.id) { Block(if (i > 0) BLOCK else 0.dp) { Tile(app, t) } } }
        Block(BLOCK) { Card { AddRow(T("New trip"), false, Modifier.cue(Part.ITEM)) { app.newTrip() } } }
        Block { Hint(T("Tap a trip to plan it. Each one keeps its own people, days, currency and costs; totals here are in {home}.", "home" to app.home)) }
        Money(app, app.trip)
    }
}
/** A row to tap: its sign, its name, what it is set to, and a chevron. */
@Composable
private fun Row2(sign: Sign, name: String, detail: String? = null, value: String? = null, line: Boolean = true, enabled: Boolean = true, on: () -> Unit) = Item(on, Modifier.cue(Part.ITEM), line, enabled = enabled) {
    Icon(sign, 20.dp, Ink.ACCENT, Modifier.padding(end = 4.dp)); Words(name, detail)
    if (value != null) Say(value, Type.value, Ink.SOFT, wraps = false); Icon(Sign.CHEVRON, 16.dp, Ink.SOFT)
}
/** When the last one went, and its size, or what went wrong. */
@Composable
private fun LastBackup(st: Backup, busy: Boolean) = Column(Modifier.fillMaxWidth().background(Ink.CARD, RoundedCornerShape(12.dp)).padding(16.dp)) {
    Say(T(if (st.connected) "Last backup" else "Google Drive backup"), Type.label, Ink.LABEL, Modifier.cue(Part.LABEL))
    Row(Modifier.padding(top = 4.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
        Say(if (!st.connected) T("Not connected") else if (st.last > 0) upFirst(Say.ago(st.last)) else T("None yet"), Type(500, 22, 1.1), modifier = Modifier.alignByBaseline())
        val more = if (busy) T("Working…") else if (st.connected && st.last > 0 && st.error == null) T("{size} in Google Drive", "size" to Say.size(st.lastSize)) else null
        if (more != null) Say(more, Type.detail, Ink.SOFT, Modifier.alignByBaseline())
    }
    if (!busy && (st.error != null || !st.connected)) Row(Modifier.padding(top = 4.dp)) {
        if (st.error != null) Icon(Sign.ALERT, 14.dp, Ink.SHORT, Modifier.padding(top = 3.dp, end = 6.dp))
        Say(if (st.error != null) T(if (st.connected) "Last try failed: {e}" else "Couldn't connect: {e}", "e" to st.error) else T("Connect it once, then backups run on their own."), Type.detail, Ink.SOFT)
    }
}
/** A saved trip: tapped, it opens on the plan; its two buttons copy it or delete it. */
@Composable
private fun Tile(app: App, t: Trip) {
    val f = app.figures(t); val on = t.id == app.trip.id; val ground by animateColorAsState(if (on) Ink.RAISED else Ink.CARD, tween(360), label = "")
    Row(Modifier.fillMaxWidth().background(ground, RoundedCornerShape(12.dp)).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClickLabel = T("Open {name}", "name" to t.name)) { app.phone.feel("tap"); app.openTrip(t.id) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Say(t.name, Type.name, modifier = Modifier.weight(1f, false), lines = 1); if (on) Icon(Sign.CHECK, 15.dp, Ink.ACCENT, weight = 2f) }
            Say("${Words.n(t.days, "day")} · ${Words.n(t.people, "person")} · ${t.currency} · ${T("saved {when}", "when" to Say.ago(t.updated))}", Type.detail, Ink.SOFT, Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp)) { Money(f.total, Type.fig34, modifier = Modifier.alignByBaseline()); Say(app.home, Type(400, 14, 1.0), Ink.LABEL, Modifier.alignByBaseline(), wraps = false) }
            Mini(Cat.entries.map { Bit(it.title, f[it].home, it.tone.lamp) }.filter { it.v > 0 && it.v.isFinite() })
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Round(Sign.COPY, T("Duplicate {name}", "name" to t.name)) { app.duplicate(t.id) }; Round(Sign.TRASH, T("Delete {name}", "name" to t.name)) { app.open(Dlg.Delete(t.id)) } }
    }
}

// ---------------------------------------------------------------- currencies and rates
@Composable
private fun Money(app: App, t: Trip) {
    val h = app.home; val cur = t.currency; val abroad = cur != h
    Block { Head(T("Home currency")) }
    Block { Card { Item({ app.open(Dlg.Currency(true)) }, Modifier.cue(Part.ITEM)) { Flag(h); Words(Words.currency(h), h); Icon(Sign.CHEVRON, 16.dp, Ink.SOFT) } } }
    Block { Hint(T("Totals add up in it, and what you pay in it carries no fee.")) }
    if (abroad) { val market = app.rates(cur, h)
        Block { Head("${T("Rate used")} · $cur") }
        Block { Switch(listOf(Choice(T("Market"), Sign.WAVE), Choice(T("Your own"), Sign.PENCIL)), if (t.manual) 1 else 0) { app.ownRate(it == 1) } }
        if (t.manual) Block(BLOCK) { Card { Item(null, Modifier.cue(Part.ITEM)) {
            Words(T("1 {cur} in {home}", "cur" to cur, "home" to h), T("As your bank quotes it (market {rate})", "rate" to Say.price(market, h)))
            SmallWell(t.manualRate, T("Your rate"), if (market > 0) Say.shown(Model.round(market, h)) else "", places = 4) { v -> app.change { t.manualRate = v } }
        } } }
        Block { Hint(T(if (t.manual) "Your rate is used for card payments, with the card fee on top. Cash uses the exchange house's rate below." else "Market: the mid-market rate, as Worldly shows it. Card payments add your bank's fee; cash uses the exchange house's rate below.")) }
    }
    Block { Head(T("Card fee")) }
    Block { Card { Item(null, Modifier.cue(Part.ITEM)) { Words(T("Your bank's fee"), T("Added to card purchases in another currency")); SmallWell(app.settings.cardFee.takeIf { it > 0 }, T("Card fee, percent"), "0", "%") { app.cardFee(it) } } } }
    Block { Head(T("Cash")) }
    CashPart(app, t)
    Block { Head(T("Live data")) }
    Block { Card { val r = app.rates; val live = r.live[cur]
        Item(null, Modifier.cue(Part.ITEM)) { Dot(if (r.source == "seed") Ink.SHORT else Ink.OK)
            Words(T("Exchange rates"), if (r.source == "seed") T("Worldly's own rates from 2 Dec, until the first live answer")
                else T("Daily rates from {source}{date} · checked {when}", "source" to if (r.source == "er-api") "open.er-api.com" else "currency-api", "date" to if (r.date.isEmpty()) "" else ", ${r.date}", "when" to Say.ago(r.at)),
                more = r.error?.let { T("{error}. The last rates stay in use.", "error" to "${T("Daily rates")}: ${T(it)}") })
            Quiet(if (r.busy) T("Refreshing") else T("Refresh"), !r.busy) { app.refresh(true) } }
        Item(null, Modifier.cue(Part.ITEM), true) { Dot(if (live != null) Ink.OK else Ink.RING); Words(T("Wise live rate"), if (live != null) T("Mid-market {cur} right now · {when}", "cur" to cur, "when" to Say.ago(live)) else T("Wise didn't answer this page, so the daily rate is used")) }
    } }
    Block { Hint(T("Rates are free and need no account: Wise's live feed, then fawazahmed0's currency-api, then open.er-api.com. They're checked at most once an hour; Refresh asks now.")) }
}
@Composable private fun Dot(color: Color) = Box(Modifier.padding(start = 4.dp, end = 2.dp).size(8.dp).background(color))
/** How this trip's cash is bought: its currency at home, or dollars changed there; then the rates that needs, and what 1 of its currency comes to. */
@Composable
private fun CashPart(app: App, t: Trip) {
    val h = app.home; val cur = t.currency; val c = app.figures.cash; val rate = app.figures.rate; val route = cur != h && cur != "USD"
    if (route) Block { Switch(listOf(Choice(T("{cur} at home", "cur" to cur), say = T("Buy {cur} at home", "cur" to cur)),
        Choice(T(if (h == "USD") "Change there" else "Dollars"), say = T(if (h == "USD") "Change dollars into {cur} there" else "Take dollars and change them into {cur} there", "cur" to cur))), if (c.viaDollars) 1 else 0) { if (c.viaDollars != (it == 1)) app.change { t.viaDollars = it == 1 } } }
    Block(if (route) BLOCK else 0.dp) { Card {
        /** One exchange rate to type, as the board shows it; empty means the market's. */
        @Composable fun typed(name: String, detail: String, unit: String, market: Double, v: Double?, line: Boolean, set: (Double?) -> Unit) = Item(null, Modifier.cue(Part.ITEM), line) {
            Words(name, detail); SmallWell(v, T("{name}, in {unit}", "name" to name, "unit" to unit), if (market > 0) Say.rate(market) else "", unit, 4) { x -> app.change { set(x) } }
        }
        if (cur != h && !c.viaDollars) typed(T("1 {cur} costs", "cur" to cur), if (c.set) T("What the exchange house sells it for · {over} ({market})", "over" to Say.over(c.rate, c.market), "market" to Say.rate(c.market))
            else T("What the exchange house sells it for (its \"sell\" rate) · market {market}", "market" to Say.rate(c.market)), h, c.market, t.cashRate, false) { t.cashRate = it }
        if (cur != h && c.viaDollars) {
            if (h != "USD") typed(T("1 USD at home costs"), T("What an exchange house at home sells a dollar for · market {rate}", "rate" to Say.rate(rate("USD", h))), h, rate("USD", h), t.usdRate, false) { t.usdRate = it }
            typed(T("1 USD there gives"), T("The {cur} an exchange house there gives for a dollar (its \"buy\" rate) · market {rate}", "cur" to cur, "rate" to Say.rate(rate("USD", cur))), cur, rate("USD", cur), t.usdThere, h != "USD") { t.usdThere = it }
            Item(null, Modifier.cue(Part.ITEM), true) { Words(T("So 1 {cur} costs you", "cur" to cur), if (c.set) Say.over(c.rate, c.market) else T("At the market rate, until you type the rates above")); Say("${Say.rate(c.rate)} $h", Type.value, wraps = false) }
        }
        Item({ app.open(Dlg.Fees()) }, Modifier.cue(Part.ITEM), cur != h) { Icon(Sign.INFO, 22.dp, Ink.SOFT); Words(T("How cash and card compare"), T("Today's rate for 1 {cur} each way", "cur" to cur)); Icon(Sign.CHEVRON, 16.dp, Ink.SOFT) }
    } }
    Block { Hint((if (route) T("How you get cash for {name}. ", "name" to t.name) else "") + if (cur == h) T("This trip is in {home}, so its cash needs no exchange.", "home" to h)
        else T(if (c.viaDollars) "Type what a dollar costs at home and how many {cur} it gets there; the planner works out what each {cur} costs you." else "Type the rate on the exchange house's board for {cur}. Every section paid in cash uses it.", "cur" to cur) +
            if (c.set) "" else T(" Until you do, the market rate is used, and real cash usually costs a little more.")) }
}
