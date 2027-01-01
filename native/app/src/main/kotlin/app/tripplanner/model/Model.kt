package app.tripplanner.model

import java.util.TreeMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The six categories, in the order they are planned and drawn. */
enum class Cat(val id: String, val title: String) {
    FLIGHTS("flights", "Flights"), STAYS("stays", "Stays"), FOOD("food", "Food & drink"), TRANSIT("transit", "Getting around"), EXPERIENCES("experiences", "Experiences"), INSURANCE("insurance", "Travel insurance")
}
/** A cost of the plan: bought `count` times, for the group or by each person, once, every day or every night. */
class Cost(val id: String, var name: String, var price: Double, var each: Boolean = true, var often: Often = Often.ONCE, var count: Int = 1) { fun copy(id: String) = Cost(id, name, price, each, often, count) }
enum class Often(val id: String) { ONCE("once"), DAY("day"), NIGHT("night") }
enum class Seat(val id: String) { NONE("none"), STANDARD("standard"), EXTRA("extra") }
/** What was paid, and a cost added on the way. */
class Paid(val id: String, var amount: Double, val at: Long)
class Extra(val id: String, var name: String)

/** A section of a trip: which currency it is priced in (the trip's, `foreign`, or home's), how it is paid, its costs, and, for flights, stays and food, what is theirs alone. A null price is the estimate. */
class Sec(var foreign: Boolean, var cash: Boolean = false, val costs: ArrayList<Cost> = ArrayList()) {
    var spent = LinkedHashMap<String, ArrayList<Paid>>(); var extras = ArrayList<Extra>()
    // flights
    var airline = "avianca"; var long = true; var roundTrip = true; var stops = 0; var seat = Seat.NONE; var bagCount = 2; var cabin = false
    var seatPrice: Double? = null; var bagFirst: Double? = null; var bagSecond: Double? = null; var cabinPrice: Double? = null
    // stays: a price a night for each number of people; `service` is also food's service and tips
    var platform = "airbnb"; var byPeople = TreeMap<Int, Double>(); var nights: Int? = null
    var cleaning: Double? = null; var service: Double? = null; var tax: Double? = null; var cityTaxNight: Double? = null
}
class Trip(val id: String, var name: String, var people: Int, var days: Int, var currency: String, val sections: Map<Cat, Sec>) {
    var created = 0L; var updated = 0L
    var manual = false; var manualRate: Double? = null
    /** How its cash is bought (dollars first, or its currency at home), and the exchange houses' rates; null is the market's. */
    var viaDollars = false; var cashRate: Double? = null; var usdRate: Double? = null; var usdThere: Double? = null
    operator fun get(c: Cat) = sections.getValue(c)
}
/** `inTrip`: totals are shown in the trip's currency. */
class Settings(var home: String = "COP", var cardFee: Double = 2.0, var inTrip: Boolean = false)
/** Units of `to` for one `from`; NaN when unknown. */
fun interface Rate { operator fun invoke(from: String, to: String): Double }

enum class Kind { ITEM, SEATS, BAGS, CABIN, NIGHTS, CLEANING, SERVICE, TAXES, TIPS }
/** A row of a section: what it comes to, and what that is worked out from. */
class Line(val key: String, val kind: Kind, val name: String, val amount: Double, val est: Boolean = false, val unit: Double = 0.0, val cost: Cost? = null, val times: Int = 0,
    val first: Int = 0, val second: Int = 0, val firstEach: Double = 0.0, val secondEach: Double = 0.0, val pct: Double = 0.0, val cityTax: Double = 0.0, val cityEach: Double = 0.0, val tax: Model.TaxGuess? = null)
/** `unit`: what one of its currency costs at home, paid its way; `fee`: that over the market's. */
class SecFigures(val cat: Cat, val cur: String, val rows: List<Line>, val subtotal: Double, val fee: Double, val unit: Double, val home: Double, val foreign: Boolean, val cash: Boolean, val cashRate: Double?) { fun row(key: String) = rows.find { it.key == key } }
/** What cash costs: `usdHome` and `there` when it goes through dollars; `set`: every rate it needs was typed. */
class Cash(val viaDollars: Boolean, val market: Double, val rate: Double, val set: Boolean, val there: Double = 0.0)
class Pay(val cash: Boolean, val cur: String, val viaDollars: Boolean, var amount: Double)
class Figures(val sections: Map<Cat, SecFigures>, val total: Double, val payments: List<Pay>, val cash: Cash, val perPerson: Double, val perDay: Double, val rate: Rate) {
    operator fun get(c: Cat) = sections.getValue(c)
    fun share(c: Cat) = this[c].home.let { if (total > 0 && it.isFinite()) it / total else 0.0 }
}
/** A cost against its budget. `whole`: the section's one cost; `extra`: not in the plan; `lost`: its cost has gone from the plan. */
class Spent(val key: String, val name: String, val budget: Double, val entries: List<Paid>, val cost: Cost? = null, val whole: Boolean = false, val extra: Boolean = false, val lost: Boolean = false) { val spent = entries.sumOf { max(0.0, it.amount) } }
class SecSpent(val cat: Cat, val cur: String, val lines: List<Spent>, val budget: Double, val spent: Double, val home: Double)
class Actuals(val sections: Map<Cat, SecSpent>, val budget: Double, val spent: Double) { operator fun get(c: Cat) = sections.getValue(c) }

/** The trip's arithmetic, as js/model.js does it (that file says why). Pure functions. */
object Model {
    fun nights(t: Trip) = max(0, t.days - 1)
    fun stayNights(s: Sec, t: Trip) = s.nights?.let { max(0, it) } ?: nights(t)
    /** count × (people, if each person) × (days or nights, if it repeats) */
    fun quantity(c: Cost, t: Trip) = max(0, c.count) * (if (c.each) t.people else 1) * when (c.often) { Often.ONCE -> 1; Often.DAY -> t.days; Often.NIGHT -> nights(t) }
    fun currency(s: Sec, t: Trip, set: Settings) = if (s.foreign) t.currency else set.home

    fun viaDollars(t: Trip, set: Settings) = t.viaDollars && t.currency != "USD" && t.currency != set.home
    fun cash(t: Trip, set: Settings, rate: Rate): Cash {
        val home = set.home; val cur = t.currency; val market = rate(cur, home)
        fun pos(v: Double?) = v?.takeIf { it > 0 }
        if (viaDollars(t, set)) {
            val at = if (home == "USD") 1.0 else pos(t.usdRate) ?: rate("USD", home); val there = pos(t.usdThere) ?: rate("USD", cur)
            return Cash(true, market, at / there, (home == "USD" || pos(t.usdRate) != null) && pos(t.usdThere) != null, there)
        }
        return Cash(false, market, pos(t.cashRate) ?: market, pos(t.cashRate) != null)
    }

    /** The airline's fee, in dollars a person, on this route: one that flies short-haul only has one fee. */
    fun fee(a: Airline, f: Fee, long: Boolean) = if (long && a.longHaul) f.long else f.short
    private fun flights(s: Sec, t: Trip, cur: String, rate: Rate): List<Line> {
        val legs = if (s.roundTrip) 2 else 1; val flights = legs * (1 + max(0, s.stops)); val a = Data.airline(s.airline); val usd = rate("USD", cur)
        fun est(f: Fee) = fee(a, f, s.long) * usd
        val seat = if (s.seat == Seat.NONE) 0.0 else s.seatPrice ?: est(if (s.seat == Seat.EXTRA) a.extra else a.seat)
        val rows = arrayListOf(Line("seats", Kind.SEATS, "Seats", seat * flights * t.people, s.seat != Seat.NONE && s.seatPrice == null, seat, times = flights))
        // one each first, then a second each: only a person's second bag is at the dearer price
        val count = min(2 * t.people, s.bagCount); val first = min(count, t.people); val second = count - first
        val b1 = s.bagFirst ?: est(a.bag1); val b2 = s.bagSecond ?: est(a.bag2)
        rows += Line("bags", Kind.BAGS, "Checked bags", (first * b1 + second * b2) * legs, first > 0 && s.bagFirst == null || second > 0 && s.bagSecond == null, times = legs, first = first, second = second, firstEach = b1, secondEach = b2)
        if (fee(a, a.cabin, s.long) > 0 || s.cabinPrice != null) {
            val each = if (s.cabin) s.cabinPrice ?: est(a.cabin) else 0.0
            rows += Line("cabin", Kind.CABIN, "Cabin bag", each * legs * t.people, s.cabin && s.cabinPrice == null, each, times = legs)
        }
        return rows
    }

    private fun guests(n: Int) = 1 + Data.GUEST_SHARE * max(0, n - Data.GUESTS)
    /** A night's price for so many people: typed, or an estimate from the ones typed; `base`: for the fewest typed, which its cleaning goes by. */
    class Night(val price: Double, val est: Boolean, val base: Double)
    fun night(s: Sec, people: Int): Night {
        val known = s.byPeople.entries.filter { it.key >= 1 && it.value > 0 }.map { it.key to it.value }
        if (known.isEmpty()) return Night(0.0, false, 0.0)
        val lo = known.first(); val hi = known.last(); val base = lo.second
        known.find { it.first == people }?.let { return Night(it.second, false, base) }
        fun rule(k: Pair<Int, Double>) = k.second * guests(people) / guests(k.first)
        if (people < lo.first) return Night(rule(lo), true, base)
        if (people > hi.first) {
            if (known.size < 2) return Night(rule(hi), true, base)
            val a = known[known.size - 2]; val step = (hi.second - a.second) / (hi.first - a.first)
            return Night(max(0.0, hi.second + step * (people - hi.first)), true, base)
        }
        val i = known.indexOfFirst { it.first > people }; val a = known[i - 1]; val b = known[i]
        return Night(a.second + (b.second - a.second) * (people - a.first) / (b.first - a.first), true, base)
    }
    /** What a destination adds, as far as its currency tells; `dest` is false for one not listed, which keeps the platform's. */
    class TaxGuess(val pct: Double, val city: Double, val note: String, val dest: Boolean)
    private fun taxes(s: Sec, t: Trip, set: Settings, cur: String, rate: Rate): TaxGuess {
        val p = Data.platform(s.platform); val d = Data.STAY_TAXES[t.currency] ?: return TaxGuess(p.tax, 0.0, p.taxNote, false)
        val visitor = t.currency != set.home && d.visitors != null
        return TaxGuess(if (visitor) d.visitors!! else d.pct, if (d.city > 0) d.city * rate(t.currency, cur) else 0.0, if (visitor) d.visitorNote!! else d.note, true)
    }
    private fun stays(s: Sec, t: Trip, set: Settings, cur: String, rate: Rate): List<Line> {
        val p = Data.platform(s.platform); val nights = stayNights(s, t); val night = night(s, t.people); val stay = night.price * nights
        val cleaning = s.cleaning?.let { max(0.0, it) } ?: if (nights > 0) night.base * p.cleaning else 0.0
        val service = s.service ?: p.service; val guess = taxes(s, t, set, cur, rate); val pct = s.tax ?: guess.pct; val each = s.cityTaxNight?.let { max(0.0, it) } ?: guess.city
        val base = stay + cleaning; val city = each * t.people * nights
        val rows = arrayListOf(Line("nights", Kind.NIGHTS, "Nights", stay, night.est, night.price, times = nights), Line("cleaning", Kind.CLEANING, "Cleaning", cleaning, s.cleaning == null && cleaning > 0))
        if (service > 0 || s.service != null) rows += Line("service", Kind.SERVICE, "Service fee", base * service / 100, s.service == null, pct = service)
        rows += Line("taxes", Kind.TAXES, "Taxes", base * pct / 100 + city, s.tax == null && pct > 0 || s.cityTaxNight == null && each > 0, pct = pct, cityTax = city, cityEach = each, tax = guess)
        return rows
    }

    fun compute(t: Trip, set: Settings, market: Rate, people: Int = t.people, days: Int = t.days): Figures {
        if (people != t.people || days != t.days) return compute(Trip(t.id, t.name, people, days, t.currency, t.sections).also { it.manual = t.manual; it.manualRate = t.manualRate; it.viaDollars = t.viaDollars; it.cashRate = t.cashRate; it.usdRate = t.usdRate; it.usdThere = t.usdThere }, set, market)
        val home = set.home; val own = t.manualRate?.takeIf { t.manual && it > 0 && t.currency != home }
        val rate = Rate { a, b ->
            if (a == b) 1.0 else if (own == null) market(a, b)
            else {
                fun toHome(c: String) = if (c == home) 1.0 else if (c == t.currency) own else market(c, home)
                toHome(a) / toHome(b)
            }
        }
        val cash = cash(t, set, rate); val all = LinkedHashMap<Cat, SecFigures>(); val payments = ArrayList<Pay>()
        for (c in Cat.entries) {
            val s = t[c]; val cur = currency(s, t, set)
            val costs = s.costs.map { Line(it.id, Kind.ITEM, it.name, it.price * quantity(it, t), unit = it.price, cost = it) }
            val rows = when (c) {
                Cat.FLIGHTS -> costs + flights(s, t, cur, rate); Cat.STAYS -> stays(s, t, set, cur, rate) + costs
                Cat.FOOD -> max(0.0, s.service ?: 0.0).let { p -> costs + Line("service", Kind.TIPS, "Service and tips", costs.sumOf(Line::amount) * p / 100, pct = p) }
                else -> costs
            }
            val sub = rows.sumOf(Line::amount); val toHome = rate(cur, home); val abroad = cur != home
            val fee = if (!abroad) 0.0 else if (s.cash) (if (toHome > 0) cash.rate / toHome - 1 else 0.0) else set.cardFee / 100
            val unit = if (abroad && s.cash) cash.rate else toHome * (1 + fee)
            all[c] = SecFigures(c, cur, rows, sub, fee, unit, sub * unit, abroad, s.cash, if (abroad && s.cash) cash.rate else null)
            if (sub > 0) (payments.find { it.cash == s.cash && it.cur == cur } ?: Pay(s.cash, cur, s.cash && abroad && cash.viaDollars, 0.0).also { payments += it }).amount += sub
        }
        val total = all.values.sumOf { it.home }
        return Figures(all, total, payments, cash, if (t.people > 0) total / t.people else 0.0, if (t.days > 0) total / t.days else 0.0, rate)
    }

    /** The trip as it goes: what each cost was to take, and what has been paid. Flights and stays are one cost each; extras, and payments whose cost has gone, have no budget. */
    fun actuals(t: Trip, f: Figures): Actuals {
        val all = LinkedHashMap<Cat, SecSpent>()
        for (c in Cat.entries) {
            val s = t[c]; val x = f[c]; val lines = ArrayList<Spent>(); fun paid(key: String) = s.spent[key] ?: emptyList<Paid>()
            if (c == Cat.FLIGHTS || c == Cat.STAYS) lines += Spent("all", "", x.subtotal, paid("all"), whole = true)
            else { val service = if (c == Cat.FOOD) 1 + max(0.0, s.service ?: 0.0) / 100 else 1.0
                x.rows.forEach { if (it.kind == Kind.ITEM) lines += Spent(it.key, it.name, it.amount * service, paid(it.key), it.cost) } }
            for (e in s.extras) if (lines.none { it.key == e.id }) lines += Spent(e.id, e.name, 0.0, paid(e.id), extra = true)
            for ((key, list) in s.spent) if (list.isNotEmpty() && lines.none { it.key == key }) lines += Spent(key, "", 0.0, list, extra = true, lost = true)
            val spent = lines.sumOf { it.spent }
            all[c] = SecSpent(c, x.cur, lines, x.subtotal, spent, if (spent > 0) spent * x.unit else 0.0)
        }
        return Actuals(all, f.total, all.values.sumOf { it.home })
    }
    fun over(spent: Double, budget: Double) = spent - budget > .005 && spent > 0

    /** What one more day and one more person would add, at home; `bags`: what a second bag becoming the new person's first takes off, already in `person`. */
    class More(val day: Double, val person: Double, val bags: Double)
    fun more(t: Trip, set: Settings, market: Rate, f: Figures): More {
        fun bags(x: Figures) = x[Cat.FLIGHTS].let { s -> if (s.subtotal > 0) s.row("bags")!!.amount * s.home / s.subtotal else 0.0 }
        val person = compute(t, set, market, people = t.people + 1)
        return More(compute(t, set, market, days = t.days + 1).total - f.total, person.total - f.total, max(0.0, bags(f) - bags(person)))
    }

    fun round(v: Double, cur: String): Double { val k = 10.0.pow(Data.places(cur)); return floor(v * k + .5) / k }
    /** Re-prices a section in another currency, so its value holds; what has been paid follows. */
    fun convert(s: Sec, from: String, to: String, rate: Rate) {
        val k = rate(from, to); if (!(k > 0) || from == to) return
        fun of(v: Double) = round(v * k, to)
        fun own(v: Double?) = v?.let(::of)
        s.costs.forEach { it.price = of(it.price) }
        s.seatPrice = own(s.seatPrice); s.bagFirst = own(s.bagFirst); s.bagSecond = own(s.bagSecond); s.cabinPrice = own(s.cabinPrice); s.cleaning = own(s.cleaning); s.cityTaxNight = own(s.cityTaxNight)
        s.byPeople.entries.forEach { it.setValue(of(it.value)) }
        s.spent.values.forEach { l -> l.forEach { it.amount = of(it.amount) } }
    }
    fun same(a: Double, b: Double) = abs(a - b) < .00005
}
