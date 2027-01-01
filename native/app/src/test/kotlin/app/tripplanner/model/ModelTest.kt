package app.tripplanner.model

import app.tripplanner.ui.Say
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Every figure, against those the web app works out from the same made-up trips (cases.json, tools/cases.js). */
@RunWith(RobolectricTestRunner::class)
class ModelTest {
    private var at = ""
    private val rate = Rates(null, {}) { throw IllegalStateException("no net") }
    private fun all(what: String, want: JSONArray, vararg got: Double?) { assertEquals("$at $what", want.length(), got.size); got.forEachIndexed { i, g -> val w = if (want.isNull(i)) null else want.getDouble(i); val x = g?.takeIf(Double::isFinite)
        assertTrue("$at $what $i: $w, not $g", if (w == null || x == null) w == null && x == null else abs(w - x) <= 1e-9 * max(1.0, abs(w))) } }
    private fun JSONArray.each(f: (Int, JSONObject) -> Unit) = (0 until length()).forEach { f(it, getJSONObject(it)) }
    private fun same(t: Trip, set: Settings, want: JSONObject) {
        val f = Model.compute(t, set, rate); val a = Model.actuals(t, f); val m = Model.more(t, set, rate, f)
        all("totals", want.getJSONArray("total"), f.total, f.perPerson, f.perDay, a.budget, a.spent, f.total + m.day, f.total + m.person)
        all("cash", want.getJSONArray("cash"), f.cash.market, f.cash.rate); assertEquals(at, want.getBoolean("set"), f.cash.set); assertEquals(at, want.getBoolean("usd"), f.cash.viaDollars)
        want.getJSONArray("sections").each { i, w -> val x = f[Cat.entries[i]]; assertEquals(at, w.getString("cur"), x.cur); all(x.cat.id, w.getJSONArray("v"), x.subtotal, x.fee, x.unit, x.home, x.cashRate)
            val rows = w.getJSONArray("rows"); assertEquals("$at ${x.cat}", (0 until rows.length()).map { k -> rows.getJSONArray(k).let { it.getString(0) to it.getBoolean(2) } }, x.rows.map { it.key to it.est })
            x.rows.forEachIndexed { k, r -> all(r.key, JSONArray(listOf(rows.getJSONArray(k).get(1))), r.amount) } }
        want.getJSONArray("spent").each { i, w -> val x = a[Cat.entries[i]]; all("spent ${x.cat}", w.getJSONArray("v"), x.budget, x.spent, x.home); val lines = w.getJSONArray("lines"); assertEquals(at, lines.length(), x.lines.size)
            x.lines.forEachIndexed { k, l -> val y = lines.getJSONArray(k); assertEquals(at, listOf(y.getString(0), y.getString(1), y.getInt(4), y.getBoolean(5), y.getBoolean(6)), listOf(l.key, l.name, l.entries.size, l.extra, l.lost)); all(l.key, JSONArray(listOf(y.get(2), y.get(3))), l.budget, l.spent) } }
        val pay = want.getJSONArray("payments"); assertEquals(at, pay.length(), f.payments.size)
        f.payments.forEachIndexed { k, p -> val y = pay.getJSONArray(k); assertEquals(at, listOf(y.getBoolean(0), y.getString(1), y.getBoolean(2)), listOf(p.cash, p.cur, p.viaDollars)); all("pay", JSONArray(listOf(y.get(3))), p.amount) }
        val nights = want.getJSONArray("nights"); for (n in 1..9) { val x = Model.night(t[Cat.STAYS], n); val y = nights.getJSONArray(n - 1); all("night for $n", JSONArray(listOf(y.get(0))), x.price); assertEquals("$at $n", y.getBoolean(1), x.est) }
    }
    private fun check(text: String) = JSONArray(text).each { n, case ->
        var kept = ""; val s = Store(null, { kept = it }); s.restore(Store.peek(case.getString("state")))
        // as read, and the same after it has been written and read again
        for (again in listOf(s, Store(kept, {}))) {
            assertEquals(case.getString("home"), again.settings.home); assertEquals(case.getDouble("fee"), again.settings.cardFee, 0.0); assertEquals(case.getInt("active"), again.trips.indexOf(again.active))
            again.trips.forEachIndexed { i, t -> at = "case $n trip $i"; same(t, again.settings, case.getJSONArray("trips").getJSONObject(i)) }
        }
    }
    @Test fun `every figure is the web app's`() = check(javaClass.getResource("/cases.json")!!.readText())
    /** A real backup's figures, which never come into the repository: -Dtrip.private=<cases made from it>. */
    @Test fun `and a backup's own`() { System.getProperty("trip.private")?.let { check(File(it).readText()) } }

    @Test fun `a section priced in another currency holds its value`() {
        val t = Store.sample(); val set = Settings(); val f = Model.compute(t, set, rate); val s = t[Cat.FOOD]; val was = f[Cat.FOOD].subtotal * rate("EUR", "COP")
        s.spent["x"] = arrayListOf(Paid("1", 10.0, 0)); Model.convert(s, "EUR", "COP", rate); s.foreign = false; val now = Model.compute(t, set, rate)[Cat.FOOD]
        assertEquals("COP", now.cur); assertEquals(1.0, now.subtotal / was, .001); assertEquals(Model.round(10 * rate("EUR", "COP"), "COP"), s.spent["x"]!![0].amount, 0.0)
    }
    @Test fun `a copy stands on its own, with nothing paid`() {
        val s = Store(null, {}); val one = s.active; one[Cat.FOOD].spent["a"] = arrayListOf(Paid("1", 5.0, 0)); val two = s.duplicate(one.id)!!
        assertTrue(two[Cat.FOOD].spent.isEmpty()); assertTrue(two[Cat.FOOD].costs.none { a -> one[Cat.FOOD].costs.any { it.id == a.id } }); two[Cat.FOOD].costs[0].price = 1.0; two[Cat.STAYS].byPeople[3] = 1.0
        assertTrue(one[Cat.FOOD].costs[0].price != 1.0 && one[Cat.STAYS].byPeople[3] != 1.0); assertEquals(listOf(one.id, two.id), s.trips.map { it.id })
    }
    @Test fun `the last trip deleted leaves an empty one`() { val s = Store(null, {}); s.remove(s.active.id); assertEquals(1, s.trips.size); assertEquals(0.0, Model.compute(s.active, s.settings, rate)[Cat.FOOD].subtotal, 0.0) }
    @Test fun `a file's trips are added to these`() {
        val s = Store(null, {}); val n = s.trips.size; val file = s.exportJSON(); assertEquals(n, s.import(file)); assertEquals(2 * n, s.trips.size); assertEquals(2 * n, s.trips.map { it.id }.toSet().size)
    }
    @Test fun `what isn't a backup is refused`() { for (bad in listOf("", "[]", "{}", "{\"trips\":[]}", "{\"trips\":3}", "nonsense")) { assertTrue(bad, runCatching { Store.peek(bad) }.isFailure); assertTrue(bad, runCatching { Store(null, {}).import(bad) }.isFailure) } }

    // ---------------------------------------------------------------- the exchange rates
    private fun web(vararg of: Pair<String, String>): suspend (String) -> String = { url -> of.find { url.startsWith(it.first) }?.second ?: throw java.io.IOException("HTTP 503") }
    private fun Rates.get(force: Boolean = false, now: Long = 1_000) = runBlocking { refresh("COP", listOf("EUR", "USD"), force, { now }) {} }
    private val daily = "https://cdn.jsdelivr.net/" to """{"date":"2026-01-02","cop":{"eur":0.0002,"usd":0.00025,"cop":1}}"""
    private val er = "https://open.er-api.com/" to """{"result":"success","time_last_update_utc":"Fri, 02 Jan 2026 00:00:01 +0000","rates":{"COP":1,"EUR":0.0002,"USD":0.00025}}"""
    private val wise = "https://wise.com/" to """[{"source":"EUR","target":"COP","value":5100,"time":1}]"""
    @Test fun `the daily rates, and the live one over them`() {
        var kept = ""; val r = Rates(null, { kept = it }, web(daily)); assertEquals("seed", r.source); r.get(); assertEquals("currency-api", r.source); assertEquals(5000.0, r("EUR", "COP"), 1e-6); assertEquals(1.25, r("EUR", "USD"), 1e-9); assertEquals(null, r.error); assertTrue(r.live.isEmpty())
        val again = Rates(kept, {}, web(daily, wise)); assertEquals(5000.0, again("EUR", "COP"), 1e-6); again.get(now = 2_000); assertTrue("not asked within the hour", again.live.isEmpty()); again.get(true); assertEquals(5100.0, again("EUR", "COP"), 1e-6); assertTrue("EUR" in again.live)
    }
    @Test fun `the third source, and none`() {
        val r = Rates(null, {}, web(er)); r.get(); assertEquals("er-api", r.source); assertEquals("02 Jan 2026", r.date); assertEquals(4000.0, r("USD", "COP"), 1e-6)
        val none = Rates(null, {}, web()); val was = none("EUR", "COP"); none.get(); assertEquals("HTTP 503", none.error); assertEquals(was, none("EUR", "COP"), 0.0); assertEquals(false, none.busy)
        none.rebase("USD"); assertEquals(was / none("COP", "USD").let { 1 / rate("USD", "COP") / it }, none("EUR", "COP"), was * 1e-9)
    }

    // ---------------------------------------------------------------- how things read
    @Test fun `amounts and rates read as the web app's`() {
        Words.speak(java.util.Locale.ENGLISH)
        assertEquals(listOf("16,500,000", "0", "-3", "--"), listOf(16.5e6, .4, -3.2, Double.NaN).map { Say.money(it) }); assertEquals(listOf("7.50", "7", "1,234.56", "1,235"), listOf(7.5, 7.0, 1234.56).map { Say.price(it, "EUR") } + Say.price(1234.56, "COP"))
        assertEquals(listOf("4,410", "372.1", "3.72", "0.8634", "–"), listOf(4410.2, 372.14, 3.72, .86341, 0.0).map { Say.rate(it) }); assertEquals(listOf("0%", "<1%", "44%"), listOf(0.0, .001, .4351).map { Say.pct(it) })
        assertEquals(listOf("1,234.5", "0.1234", "7."), listOf(Say.group("1234.5"), Say.group("00.12345", 4), Say.group("7."))); assertEquals("+2% over the market", Say.over(102.0, 100.0)); assertEquals("−1.5% under the market", Say.over(98.5, 100.0))
    }
    @Test fun `every phrase keeps its blanks in Spanish`() { val blanks = { s: String -> Regex("\\{\\w+\\}").findAll(s).map { it.value }.toSet() }; for ((en, es) in Words.ES) assertEquals(en, blanks(en), blanks(es)) }
    /** The code is read for T("…"), and each phrase looked up. */
    @Test fun `every phrase has its Spanish`() {
        val code = File("src/main/kotlin").walk().filter { it.extension == "kt" && it.name !in setOf("Words.kt", "Data.kt") }.joinToString("\n") { it.readText() }
        val said = Regex("\\bT\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(code).map { it.groupValues[1] } + Regex("\\bT\\((?:if|when) ?\\(.*?\\) ?\"((?:[^\"\\\\]|\\\\.)*)\" else \"((?:[^\"\\\\]|\\\\.)*)\"").findAll(code).flatMap { it.groupValues.drop(1) } + Cat.entries.map { it.title }
        assertEquals(emptyList<String>(), said.map { it.replace("\\\"", "\"") }.filter { it !in Words.ES }.toSet().toList())
    }
}
