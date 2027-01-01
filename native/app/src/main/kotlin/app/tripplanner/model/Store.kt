package app.tripplanner.model

import app.tripplanner.model.Words.T
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.TreeMap
import kotlin.math.floor

/** Everything the planner keeps. `fresh`: nothing planned yet, so a scheduled backup never replaces a real one with the sample trip. */
class State(val settings: Settings, val trips: ArrayList<Trip>, var active: String, var fresh: Boolean)

/**
 * The saved trips and the settings, as one JSON text in the web app's own format. The app keeps it in one file (`keep`), the very
 * one the web app wrote for its backups, so the trips carry over; Android's own backup and Google Drive take it from there.
 */
class Store(kept: String?, private val keep: (String) -> Unit, private val later: (() -> Unit) -> Unit = { it() }) {
    var data: State = kept?.let { runCatching { read(JSONObject(it)) }.getOrNull() } ?: sample().let { State(Settings(), arrayListOf(it), it.id, true) }
        private set
    private var waits = false
    val settings get() = data.settings
    val trips: List<Trip> get() = data.trips
    val active: Trip get() = data.trips.find { it.id == data.active } ?: data.trips[0]

    fun saveNow() { waits = false; keep(write(data).toString()) }
    /** Saves a moment later, once for all that changes until then. */
    fun save() { if (!waits) { waits = true; later { if (waits) saveNow() } } }
    private fun planned() { data.fresh = false; save() }
    fun touch() { active.updated = System.currentTimeMillis(); planned() }
    fun open(id: String) { if (trips.any { it.id == id }) { data.active = id; save() } }
    fun add(t: Trip) { data.trips.add(0, t); data.active = t.id; planned() }
    /** A copy is a plan to work on: it starts with nothing paid. */
    fun duplicate(id: String): Trip? {
        val src = trips.find { it.id == id } ?: return null
        val o = write(src).put("id", uid()).put("name", src.name + T(" (copy)")).put("created", now()).put("updated", now())
        val secs = o.getJSONObject("sections")
        for (c in Cat.entries) { val s = secs.getJSONObject(c.id); s.put("spent", JSONObject()).put("extras", JSONArray()); s.getJSONArray("items").each { it.put("id", uid()) } }
        return repair(o, settings.home).also { data.trips.add(data.trips.indexOf(src) + 1, it); planned() }
    }
    fun remove(id: String) {
        data.trips.removeAll { it.id == id }
        if (data.trips.isEmpty()) data.trips += blank(settings.home)
        if (trips.none { it.id == data.active }) data.active = trips[0].id
        planned()
    }
    fun exportJSON(): String = write(data).put("exported", Instant.now().toString()).toString(2)
    /** Adds a backup's trips (new ids where they clash): how many came in. */
    fun import(text: String): Int {
        val list = if (text.trim().startsWith("[")) JSONArray(text) else JSONObject(text).getJSONArray("trips")
        var n = 0
        list.each { o -> if (trips.any { it.id == o.opt("id") }) o.put("id", uid()); data.trips += repair(o, settings.home); n++ }
        require(n > 0); planned(); return n
    }
    /** Replaces every trip and setting here with a backup's. */
    fun restore(p: Peek) { data = read(JSONObject(p.text))!!.also { it.fresh = false }; saveNow() }

    /** What a backup holds, for asking before it replaces what is here. */
    class Peek(val text: String, val names: List<String>, val exported: String?)
    companion object {
        fun peek(text: String): Peek { val o = JSONObject(text); val s = requireNotNull(read(JSONObject(text))); return Peek(text, s.trips.map { it.name }, o.opt("exported") as? String) }
        private var n = 0
        fun uid() = now().toString(36) + (1..5).map { "0123456789abcdefghijklmnopqrstuvwxyz".random() }.joinToString("") + (n++).toString(36)
        private fun now() = System.currentTimeMillis()

        // ---------------------------------------------------------------- new trips
        private fun cost(name: String, price: Double, each: Boolean = true, often: Often = Often.ONCE, count: Int = 1) = Cost(uid(), name, price, each, often, count)
        private fun trip(name: String, people: Int, days: Int, cur: String, vararg s: Sec) = Trip(uid(), T(name), people, days, cur, Cat.entries.zip(s).toMap()).also { it.created = now(); it.updated = it.created }
        /** The workbook's Trip tab: 15 days, 3 people, flights and stay paid in pesos, the rest in euros. */
        fun sample() = trip("Europe", 3, 15, "EUR",
            Sec(false, costs = arrayListOf(cost(T("Tickets"), 5500000.0))).apply { seat = Seat.STANDARD; bagCount = 3 },
            Sec(false).apply { byPeople[3] = 900000.0 },
            Sec(true, costs = arrayListOf(cost(T("Breakfast"), 15.0, often = Often.NIGHT), cost(T("Lunch"), 30.0, often = Often.NIGHT), cost(T("Coffee and snacks"), 7.5, often = Often.NIGHT), cost(T("Dinner"), 30.0, often = Often.DAY))).apply { service = 10.0 },
            Sec(true, costs = arrayListOf(cost(T("Airport to the stay"), 40.0), cost(T("Out and back each day"), 25.0, false, Often.NIGHT, 2), cost(T("Stay to the airport"), 40.0))),
            Sec(true, costs = arrayListOf(cost(T("Day trip by train"), 100.0), cost(T("Second day trip"), 100.0), cost(T("Short train ride"), 50.0))),
            Sec(false, costs = arrayListOf(cost("Assist-365", 405000.0, false)))).also { it.manualRate = 4069.0 }
        /** A new trip: the same shape with nothing priced yet. */
        fun blank(home: String, cur: String? = null) = trip("New trip", 2, 7, cur ?: if (home == "EUR") "USD" else "EUR",
            Sec(false, costs = arrayListOf(cost(T("Tickets"), 0.0))), Sec(true),
            Sec(true, costs = arrayListOf(cost(T("Breakfast"), 0.0, often = Often.NIGHT), cost(T("Lunch"), 0.0, often = Often.NIGHT), cost(T("Dinner"), 0.0, often = Often.DAY))).apply { service = 10.0 },
            Sec(true, true, arrayListOf(cost(T("Airport transfers"), 0.0, count = 2))), Sec(true), Sec(false, costs = arrayListOf(cost(T("Travel insurance"), 0.0))))

        // ---------------------------------------------------------------- the web app's format
        private fun write(s: State): JSONObject = JSONObject().put("app", "trip-planner").put("version", 1)
            .put("settings", JSONObject().put("home", s.settings.home).put("cardFee", s.settings.cardFee).put("display", if (s.settings.inTrip) "trip" else "home"))
            .put("trips", JSONArray(s.trips.map(::write))).put("activeId", s.active).also { if (s.fresh) it.put("fresh", true) }
        private fun JSONObject.maybe(key: String, v: Any?) = put(key, v ?: JSONObject.NULL)
        private fun write(t: Trip): JSONObject = JSONObject().put("id", t.id).put("name", t.name).put("created", t.created).put("updated", t.updated).put("people", t.people).put("days", t.days).put("currency", t.currency)
            .put("rateMode", if (t.manual) "manual" else "live").maybe("manualRate", t.manualRate).put("cashVia", if (t.viaDollars) "usd" else "local").maybe("cashRate", t.cashRate).maybe("usdRate", t.usdRate).maybe("usdThere", t.usdThere)
            .put("sections", JSONObject().also { all -> Cat.entries.forEach { all.put(it.id, write(it, t[it])) } })
        private fun write(c: Cat, s: Sec): JSONObject {
            val o = JSONObject().put("currency", if (s.foreign) "foreign" else "local").put("pay", if (s.cash) "cash" else "card")
            when (c) {
                Cat.FLIGHTS -> o.put("airline", s.airline).put("haul", if (s.long) "long" else "short").put("roundTrip", s.roundTrip).put("stops", s.stops).put("seat", s.seat.id).put("bagCount", s.bagCount).put("cabin", s.cabin)
                    .maybe("seatPrice", s.seatPrice).maybe("bagFirst", s.bagFirst).maybe("bagSecond", s.bagSecond).maybe("cabinPrice", s.cabinPrice)
                Cat.STAYS -> o.put("platform", s.platform).put("nightly", 0).put("byPeople", JSONObject().also { by -> s.byPeople.forEach { (n, v) -> by.put("$n", v) } }).maybe("nights", s.nights)
                    .maybe("cleaning", s.cleaning).maybe("service", s.service).maybe("tax", s.tax).maybe("cityTaxNight", s.cityTaxNight)
                Cat.FOOD -> o.put("service", s.service ?: 0.0)
                else -> {}
            }
            return o.put("items", JSONArray(s.costs.map { JSONObject().put("id", it.id).put("name", it.name).put("price", it.price).put("who", if (it.each) "person" else "group").put("often", it.often.id).put("count", it.count) }))
                .put("spent", JSONObject().also { all -> s.spent.forEach { (key, l) -> all.put(key, JSONArray(l.map { JSONObject().put("id", it.id).put("amount", it.amount).put("at", it.at) })) } })
                .put("extras", JSONArray(s.extras.map { JSONObject().put("id", it.id).put("name", it.name) }))
        }

        private inline fun JSONArray.each(f: (JSONObject) -> Unit) { for (i in 0 until length()) optJSONObject(i)?.let(f) }
        private fun isCode(v: Any?) = v is String && Regex("[A-Z]{3}").matches(v)
        private fun number(v: Any?): Double? = when (v) { is Number -> v.toDouble(); is Boolean -> if (v) 1.0 else 0.0; is String -> if (v.isBlank()) 0.0 else v.trim().toDoubleOrNull(); JSONObject.NULL -> 0.0; else -> null }?.takeIf { it.isFinite() }
        private fun int(v: Any?, lo: Int, hi: Int, or: Int) = number(v)?.let { floor(it + .5).coerceIn(lo.toDouble(), hi.toDouble()).toInt() } ?: or
        private fun amount(v: Any?) = number(v)?.takeIf { it >= 0 } ?: 0.0
        private fun own(v: Any?) = if (v == null || v == JSONObject.NULL || v == "") null else amount(v)
        private fun above0(v: Any?) = (v as? Number)?.toDouble()?.takeIf { it > 0 && it.isFinite() }
        private fun text(v: Any?, or: String, most: Int) = (if (v == null || v == JSONObject.NULL) or else "$v").take(most)

        /** The trips and settings as the planner needs them, or null when there are no trips. */
        private fun read(o: JSONObject): State? {
            val set = o.optJSONObject("settings") ?: JSONObject(); val home = (set.opt("home")).takeIf(::isCode) as String? ?: "COP"
            val settings = Settings(home, (set.opt("cardFee") as? Number)?.toDouble()?.takeIf { it >= 0 && it < 100 } ?: 2.0, set.opt("display") == "trip")
            val trips = ArrayList<Trip>(); (o.optJSONArray("trips") ?: return null).each { trips += repair(it, home) }
            if (trips.isEmpty()) return null
            return State(settings, trips, trips.find { it.id == o.opt("activeId") }?.id ?: trips[0].id, o.opt("fresh") == true)
        }
        /** A trip, whatever an older, hand-edited or imported one lacks or gets wrong filled in. */
        private fun repair(o: JSONObject, home: String): Trip {
            val cur = o.opt("currency").takeIf(::isCode) as String?; val base = blank(home, cur); val people = int(o.opt("people"), 1, 60, base.people); val secs = o.optJSONObject("sections") ?: JSONObject()
            val t = Trip(o.opt("id") as? String ?: base.id, text(o.opt("name"), base.name, 40), people, int(o.opt("days"), 1, 365, base.days), base.currency, Cat.entries.associateWith { c -> secs.optJSONObject(c.id)?.let { repair(c, it, base[c], people) } ?: base[c] })
            t.manual = o.opt("rateMode") == "manual"; t.manualRate = number(o.opt("manualRate"))?.takeIf { it > 0 }; t.viaDollars = o.opt("cashVia") == "usd"
            t.cashRate = above0(o.opt("cashRate")); t.usdRate = above0(o.opt("usdRate")); t.usdThere = above0(o.opt("usdThere"))
            t.created = (o.opt("created") as? Number)?.toLong() ?: now(); t.updated = (o.opt("updated") as? Number)?.toLong() ?: now()
            return t
        }
        private fun repair(c: Cat, o: JSONObject, base: Sec, people: Int): Sec {
            fun <X> or(key: String, was: X, f: (Any?) -> X) = if (o.has(key)) f(o.opt(key)) else was
            val s = Sec(or("currency", base.foreign) { it == "foreign" }, or("pay", base.cash) { it == "cash" })
            if (o.has("items")) o.optJSONArray("items")?.each { i -> s.costs += Cost(i.opt("id") as? String ?: uid(), text(i.opt("name"), "", 60), amount(i.opt("price")), i.opt("who") != "group", Often.entries.find { it.id == i.opt("often") } ?: Often.ONCE, int(i.opt("count"), 1, 99, 1)) }
            else s.costs += base.costs
            o.optJSONObject("spent")?.let { all -> for (key in all.keys()) { val kept = ArrayList<Paid>()
                all.optJSONArray(key)?.each { e -> if (amount(e.opt("amount")) > 0) kept += Paid(e.opt("id") as? String ?: uid(), amount(e.opt("amount")), (e.opt("at") as? Number)?.toLong() ?: now()) }
                if (kept.isNotEmpty()) s.spent[key.take(40)] = kept } }
            o.optJSONArray("extras")?.each { s.extras += Extra((it.opt("id") as? String)?.take(40) ?: uid(), text(it.opt("name"), "", 60)) }
            when (c) {
                Cat.FLIGHTS -> {
                    s.airline = (o.opt("airline") as? String)?.let { if (it == "custom") it else Data.airline(it).id } ?: if (o.has("airline")) Data.AIRLINES[0].id else base.airline
                    s.long = o.opt("haul") != "short"; s.seat = Seat.entries.find { it.id == o.opt("seat") } ?: Seat.NONE; s.stops = int(o.opt("stops"), 0, 2, 0); s.roundTrip = o.opt("roundTrip") != false; s.cabin = o.opt("cabin") == true
                    s.seatPrice = own(o.opt("seatPrice")); s.bagFirst = own(o.opt("bagFirst")); s.bagSecond = own(o.opt("bagSecond")); s.cabinPrice = own(o.opt("cabinPrice"))
                    s.bagCount = int(o.opt("bagCount"), 0, 120, base.bagCount)
                    if (o.has("bags")) { // they were 0 to 2 for each person, at one price for that person's bags: the price for two splits as the airline's two do
                        val each = int(o.opt("bags"), 0, 2, 1); s.bagCount = (each * people).coerceAtMost(120); val paid = own(o.opt("bagPrice")); val a = Data.airline(s.airline)
                        if (paid != null && each == 1) s.bagFirst = paid
                        if (paid != null && each == 2) { val f1 = Model.fee(a, a.bag1, s.long); val f2 = Model.fee(a, a.bag2, s.long); s.bagFirst = paid * if (f1 + f2 > 0) f1 / (f1 + f2) else .5; s.bagSecond = paid - s.bagFirst!! }
                    }
                }
                Cat.STAYS -> {
                    s.platform = Data.platform(o.opt("platform") as? String ?: "").id; s.nights = own(o.opt("nights"))?.toInt()
                    s.cleaning = own(o.opt("cleaning")); s.service = own(o.opt("service")); s.tax = own(o.opt("tax")); s.cityTaxNight = own(o.opt("cityTaxNight")) ?: amount(o.opt("cityTax")).takeIf { it > 0 }
                    val by = TreeMap<Int, Double>(); o.optJSONObject("byPeople")?.let { all -> for (k in all.keys()) { val n = int(k, 1, 60, 0); val v = amount(all.opt(k)); if (n > 0 && v > 0) by[n] = v } }
                    amount(o.opt("nightly")).let { if (by.isEmpty() && it > 0) by[people] = it } // one price for its people, before there was one for each number
                    s.byPeople = by
                }
                Cat.FOOD -> s.service = or("service", base.service) { amount(it) }
                else -> {}
            }
            return s
        }
    }
}
