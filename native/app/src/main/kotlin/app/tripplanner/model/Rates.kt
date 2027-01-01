package app.tripplanner.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Exchange rates, from the same free sources as Worldly's converter and as js/rates.js asks them: a daily table of every currency
 * (jsDelivr's copy, then its mirror, then open.er-api.com), then Wise's rate right now for the trips' own currencies. Kept as
 * units of home for one of each, and asked again at most once an hour. Until the first answer, Worldly's own rates stand in.
 */
class Rates(kept: String?, private val keep: (String) -> Unit, private val ask: suspend (String) -> String) : Rate {
    var base = "COP"; private set
    var table: Map<String, Double> = Data.SEED; private set
    /** Who gave them: "seed", "currency-api" or "er-api"; the day they are for; when they came; when each live one did. */
    var source = "seed"; private set
    var date = Data.SEED_DATE; private set
    var at = 0L; private set
    val live = HashMap<String, Long>()
    /** What went wrong the last time; the last good rates stay in use. */
    var error: String? = null; private set
    var busy = false; private set

    init { kept?.let { runCatching {
        val o = JSONObject(it); val t = o.getJSONObject("table"); val all = t.keys().asSequence().associateWith(t::getDouble); require(all.isNotEmpty())
        base = o.getString("base"); source = o.getString("source"); date = o.optString("date"); at = o.getLong("at"); table = all
        o.optJSONObject("live")?.let { l -> l.keys().forEach { live[it] = l.getLong(it) } }
    } } }
    private fun save() = keep(JSONObject().put("base", base).put("table", JSONObject(table)).put("source", source).put("date", date).put("at", at).put("live", JSONObject(live as Map<*, *>)).toString())

    override fun invoke(from: String, to: String): Double {
        if (from == to) return 1.0
        val a = table[from] ?: return Double.NaN; val b = table[to] ?: return Double.NaN
        return if (a > 0 && b > 0) a / b else Double.NaN
    }
    /** The same rates in another home currency. */
    fun rebase(home: String) { val k = table[home]?.takeIf { it > 0 } ?: return; table = table.mapValues { it.value / k }; base = home; live.clear() }

    private class Daily(val table: Map<String, Double>, val source: String, val date: String)
    private fun turned(home: String, per: JSONObject, upper: Boolean) = HashMap<String, Double>().also { t -> for (k in per.keys()) per.optDouble(k).let { if (it > 0 && it.isFinite()) t[if (upper) k.uppercase(java.util.Locale.ROOT) else k] = 1 / it }; check(t.size > 1); t[home] = 1.0 }
    private suspend fun daily(home: String): Daily {
        val h = home.lowercase(java.util.Locale.ROOT); var last: Exception? = null
        for (b in listOf("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/", "https://latest.currency-api.pages.dev/v1/currencies/"))
            try { val j = JSONObject(ask("$b$h.json")); return Daily(turned(home, j.getJSONObject(h), true), "currency-api", j.optString("date")) } catch (e: CancellationException) { throw e } catch (e: Exception) { last = e }
        try { val j = JSONObject(ask("https://open.er-api.com/v6/latest/$home")); return Daily(turned(home, j.getJSONObject("rates"), false), "er-api", j.optString("time_last_update_utc").drop(5).take(11)) } catch (e: CancellationException) { throw e } catch (e: Exception) { last = e }
        throw last!!
    }
    private suspend fun wise(from: String, to: String): Double? = try {
        val all = JSONArray(ask("https://wise.com/rates/history+live?source=$from&target=$to&length=1&resolution=daily&unit=day"))
        all.getJSONObject(all.length() - 1).getDouble("value").takeIf { it > 0 && it.isFinite() }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    /** Asks again (`force`: even within the hour), and for the live rate of each of `cur`. `changed` is told as it starts and as it ends. */
    suspend fun refresh(home: String, cur: Collection<String>, force: Boolean, now: () -> Long = System::currentTimeMillis, changed: () -> Unit) {
        if (busy || !force && base == home && source != "seed" && now() - at < 3_600_000) return
        busy = true; changed()
        try {
            error = null
            try { val d = daily(home); base = home; table = d.table; source = d.source; date = d.date; at = now(); live.clear() }
            catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message?.takeIf { it.startsWith("HTTP") } ?: "no answer"; if (base != home) rebase(home) }
            val seen = HashMap<String, Double>()
            for (c in cur.toSet() - home) { val v = wise(c, home) ?: break; seen[c] = v } // no answer once is none this time
            if (base == home && seen.isNotEmpty()) { table = table + seen; seen.keys.forEach { live[it] = now() } }
            save()
        } finally { busy = false; changed() }
    }
}
