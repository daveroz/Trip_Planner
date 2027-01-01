package app.tripplanner.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.tripplanner.model.Actuals
import app.tripplanner.model.Cat
import app.tripplanner.model.Cost
import app.tripplanner.model.Extra
import app.tripplanner.model.Figures
import app.tripplanner.model.Model
import app.tripplanner.model.Paid
import app.tripplanner.model.Rates
import app.tripplanner.model.Sec
import app.tripplanner.model.Store
import app.tripplanner.model.Trip
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T
import java.time.LocalDate

/** What the app asks of the phone it runs on (MainActivity). */
interface Phone {
    /** A light tick under the finger: "tap", "switch", or "step" while a stepper is held. */
    fun feel(kind: String)
    fun save(name: String, text: String)
    fun pickFile()
    fun backup(): Backup
    fun connect()
    fun disconnect()
    fun schedule(frequency: String, wifiOnly: Boolean)
    fun backupNow()
    fun fetchBackup()
}
/** How the backups to Google Drive stand. */
class Backup(val connected: Boolean = false, val account: String? = null, val frequency: String = "off", val wifiOnly: Boolean = true, val last: Long = 0, val lastSize: Long = 0,
    val error: String? = null, val busy: Boolean = false, val setup: Boolean = false, val name: String = "", val sha1: String = "")

enum class Tab(val title: String, val sign: Sign) { PLAN("Plan", Sign.PLAN), SUMMARY("Summary", Sign.SUMMARY), EXPENSES("Expenses", Sign.EXPENSES), SETTINGS("Settings", Sign.SETTINGS) }

/** What is open over the page; `isNew`: what it shows was just made, and goes again if left empty. */
sealed class Dlg(val isNew: Boolean = false) {
    class OfCost(val cat: Cat, val id: String, isNew: Boolean = false) : Dlg(isNew)
    class Flight : Dlg() { var airlines by mutableStateOf(false) }
    class Seats : Dlg()
    class Bags : Dlg()
    class Nights : Dlg()
    class Cleaning : Dlg()
    class Service : Dlg()
    class Taxes : Dlg()
    class Tips : Dlg()
    class Spend(val cat: Cat, val key: String, isNew: Boolean = false) : Dlg(isNew) { var draft by mutableStateOf<Double?>(null) }
    class Currency(val home: Boolean) : Dlg()
    class OfTrip(isNew: Boolean = false) : Dlg(isNew)
    class Delete(val id: String) : Dlg()
    class Fees : Dlg()
    class AutoBackup : Dlg()
    class RestoreFrom : Dlg()
    class Restore(val found: Store.Peek) : Dlg()
    class BackupFailed(val text: String) : Dlg()
    class Message(val title: String, val sub: String, val text: String) : Dlg()
}

/** The app's state and everything it can do: js/app.js's `ui` and `act`. */
class App(val store: Store, val rates: Rates, val phone: Phone) {
    /** Goes up with every change, so that what shows is drawn again. */
    var tick by mutableIntStateOf(0); private set
    var tab by mutableStateOf(Tab.PLAN)
    /** Two columns, the summary beside every page and not a page of its own. */
    var wide by mutableStateOf(false)
    val tabs get() = if (wide) Tab.entries - Tab.SUMMARY else Tab.entries
    val page get() = if (wide && tab == Tab.SUMMARY) Tab.PLAN else tab
    var dialog by mutableStateOf<Dlg?>(null); private set
    /** The section open on the plan, and the one open on Expenses. */
    var cat by mutableStateOf(Cat.FLIGHTS)
    var spentCat by mutableStateOf(Cat.FLIGHTS)
    var scene: Scene? = null
    /** When the finger last came down, so motion is timed from it, not from its lifting. */
    var touched = 0.0
    val tap get() = uptime().let { if (it - touched in 0.0..300.0) touched else it }

    val trip get() = store.active
    val settings get() = store.settings
    val home get() = settings.home
    /** The active trip worked out, once for each change. */
    private var worked: Pair<Int, Figures>? = null
    val figures: Figures get() = worked?.takeIf { it.first == tick }?.second ?: figures(trip).also { worked = tick to it }
    fun figures(t: Trip) = Model.compute(t, settings, rates)
    val actuals: Actuals get() = Model.actuals(trip, figures)
    /** The currency totals show in, and what one of home's is in it. */
    val shown get() = if (settings.inTrip && trip.currency != home) trip.currency else home
    val inShown get() = figures.rate(home, shown)

    fun draw() { tick++ }
    private fun changed() { store.touch(); draw() }
    fun change(f: () -> Unit) { f(); changed() }

    // ---------------------------------------------------------------- moving about
    /** To be scrolled to its top. */
    var toTop by mutableStateOf<Tab?>(null)
    fun go(to: Tab, fresh: Boolean = false, side: Boolean = false, at: Double = tap) {
        dialog = null
        val from = page
        if (fresh || to == from) toTop = to
        if (to == from && !side) return
        tab = to; draw()
        if (to != from) scene?.navigate(at, tabs.indexOf(from), tabs.indexOf(to), tabs.size)
        scene?.arrive(at, side = side)
        if (to == Tab.SETTINGS) refresh(false)
    }
    fun show(c: Cat) { if (c != cat) { val at = tap; cat = c; scene?.panelIn(at) } }
    fun showSpent(c: Cat) { if (c != spentCat) { val at = tap; spentCat = c; scene?.panelIn(at) } }
    /** Closes the dialog, then returns to the plan; false when there is nothing to undo. */
    fun back(): Boolean { if (dialog != null) close() else if (page != Tab.PLAN) go(Tab.PLAN) else return false; return true }

    fun open(d: Dlg) { val at = tap; dialog = d; draw(); scene?.dialogIn(at) }
    fun close() {
        when (val d = dialog ?: return) { // a new thing left empty goes away again
            is Dlg.OfCost -> if (d.isNew) trip[d.cat].costs.removeAll { it.id == d.id && it.name.isEmpty() && it.price == 0.0 }
            is Dlg.Spend -> if (d.isNew) trip[d.cat].let { s -> s.extras.removeAll { it.id == d.key && it.name.isBlank() && s.spent[it.id].isNullOrEmpty() } }
            else -> {}
        }
        dialog = null; changed()
    }
    private fun gone(f: () -> Unit) { f(); dialog = null; changed() }

    // ---------------------------------------------------------------- trips
    fun switchTo(id: String) { if (id == trip.id) return; val at = tap; store.open(id); toTop = page; draw(); scene?.arrive(at, moves = false) }
    fun openTrip(id: String) { val at = tap; store.open(id); go(Tab.PLAN, true, true, at) }
    fun newTrip() { val at = tap; store.add(Store.blank(home, trip.currency)); go(Tab.PLAN, true, true, at); open(Dlg.OfTrip(true)) }
    fun duplicate(id: String) { dialog = null; store.duplicate(id)?.let { store.open(it.id) }; draw() }
    fun delete(id: String) { store.remove(id); dialog = null; draw() }

    // ---------------------------------------------------------------- the plan
    fun totalsIn(trips: Boolean) { settings.inTrip = trips; store.save(); draw() }
    fun people(by: Int) = step(trip.people, by, 1, 60) { trip.people = it }
    fun days(by: Int) = step(trip.days, by, 1, 365) { trip.days = it }
    fun step(now: Int, by: Int, lo: Int, hi: Int, set: (Int) -> Unit): Boolean { val n = (now.coerceIn(lo, hi) + by).coerceIn(lo, hi); if (n == now) return false; change { set(n) }; return true }
    /** Prices a section in the other currency at the market rate, so what it comes to holds. */
    fun price(c: Cat, foreign: Boolean) { val s = trip[c]; if (s.foreign == foreign) return; val rate = figures.rate
        change { val from = Model.currency(s, trip, settings); s.foreign = foreign; Model.convert(s, from, Model.currency(s, trip, settings), rate) } }
    fun cost(d: Dlg.OfCost) = trip[d.cat].costs.find { it.id == d.id }
    fun addCost(c: Cat) { val it = Cost(Store.uid(), "", 0.0); trip[c].costs += it; open(Dlg.OfCost(c, it.id, true)) }
    /** What was paid for it stays on Expenses, as a cost that isn't in the plan. */
    fun delete(d: Dlg.OfCost) = gone { val s = trip[d.cat]; val it = cost(d); s.costs.remove(it); if (it != null && !s.spent[it.id].isNullOrEmpty()) s.extras += Extra(it.id, it.name) }

    // ---------------------------------------------------------------- expenses
    fun pay(d: Dlg.Spend) { val v = d.draft?.takeIf { it > 0 } ?: return
        change { trip[d.cat].spent.getOrPut(d.key) { ArrayList() } += Paid(Store.uid(), Model.round(v, figures[d.cat].cur), System.currentTimeMillis()); d.draft = null } }
    fun unpay(d: Dlg.Spend, id: String) = change { val s = trip[d.cat]; s.spent[d.key]?.let { l -> l.removeAll { it.id == id }; if (l.isEmpty()) s.spent.remove(d.key) } }
    fun addSpent(c: Cat) { val x = Extra(Store.uid(), ""); trip[c].extras += x; open(Dlg.Spend(c, x.id, true)) }
    fun delete(d: Dlg.Spend) = gone { val s = trip[d.cat]; s.extras.removeAll { it.id == d.key }; s.spent.remove(d.key) }

    // ---------------------------------------------------------------- currencies and rates
    /** Sets the rates' asking going, away from the screen's thread. */
    var launch: (suspend () -> Unit) -> Unit = {}
    fun refresh(force: Boolean) = launch { rates.refresh(home, store.trips.map { it.currency } + "USD", force) { draw() } }
    fun choose(d: Dlg.Currency, code: String) {
        val t = trip
        if (!d.home && code != t.currency) {
            val rate = figures.rate
            Cat.entries.forEach { if (t[it].foreign) Model.convert(t[it], t.currency, code, rate) }
            t.currency = code; t.manual = false; t.manualRate = null; t.cashRate = null; t.usdThere = null // quoted in or for the old one
        } else if (d.home && code != home) {
            for (x in store.trips) { val rate = figures(x).rate; Cat.entries.forEach { if (!x[it].foreign) Model.convert(x[it], home, code, rate) } }
            settings.home = code
            store.trips.forEach { it.cashRate = null; it.usdRate = null }
            rates.rebase(code); refresh(true)
        }
        gone {}; refresh(false)
    }
    fun ownRate(own: Boolean) { if (trip.manual != own) change { trip.manual = own; if (own && trip.manualRate == null) trip.manualRate = Model.round(rates(trip.currency, home), home).takeIf { it > 0 } } }
    fun cardFee(v: Double?) { settings.cardFee = (v ?: 0.0).coerceIn(0.0, 99.99); store.save(); changed() }

    // ---------------------------------------------------------------- backups
    /** A backup started from a page's head, followed until it lands. */
    class Quick(val since: Long) { var seen = false; var done = false }
    var quick by mutableStateOf<Quick?>(null); private set
    /** Sets a timer, for what shows only a while. */
    var later: (Long, () -> Unit) -> Unit = { _, _ -> }
    fun backUp() {
        val st = phone.backup()
        if (!st.connected) return go(Tab.SETTINGS, true)
        if (st.busy || quick != null) return
        store.saveNow(); val q = Quick(System.currentTimeMillis()); quick = q; phone.backupNow()
        later(6500) { backupChanged() }; draw()
    }
    /** The phone's backup changed state: connected, backed up, failed. */
    fun backupChanged() {
        val q = quick; val st = phone.backup()
        if (q != null && !q.done) {
            val landed = st.last >= q.since && st.error == null
            if (st.busy) q.seen = true
            else if (landed) { q.done = true; later(2400) { if (quick === q) { quick = null; draw() } } }
            else if (q.seen || System.currentTimeMillis() - q.since >= 6000) { quick = null; st.error?.let { open(Dlg.BackupFailed(it)) } }
        }
        draw()
    }
    fun exportFile() = phone.save("trips-${LocalDate.now()}.json", store.exportJSON())
    private fun refused(sub: String) = open(Dlg.Message(T("Couldn't import"), sub, T("That file isn't a trip backup. Save one on the Settings page and try it again.")))
    /** Drive's backup: asked about before it replaces what is here. */
    fun offer(text: String) = runCatching { Store.peek(text) }.getOrNull()?.let { open(Dlg.Restore(it)) } ?: refused(T("From Google Drive"))
    /** A backup file: its trips are added to these. */
    fun import(text: String, name: String) {
        val n = runCatching { store.import(text) }.getOrNull() ?: return refused(name)
        open(Dlg.Message(T("Imported"), name, T("{trips} added to this device.", "trips" to Words.n(n, "trip")))); refresh(false)
    }
    fun restore(d: Dlg.Restore) {
        store.restore(d.found)
        open(Dlg.Message(T("Restored"), "", T("Every trip from the backup is on this phone now."))); refresh(false)
    }
}
val LocalApp = staticCompositionLocalOf<App> { error("no app") }
