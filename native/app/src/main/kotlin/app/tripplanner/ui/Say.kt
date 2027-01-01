package app.tripplanner.ui

import app.tripplanner.model.Data
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** How amounts, shares and times read: the web app's own ways, whatever the phone's own formats. */
object Say {
    private val whole = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)); private val cents = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    private fun near(v: Double) = floor(v + .5) // halves up, as the web app rounds
    /** A whole amount, Nova's digits: 16,500,000. */
    fun money(v: Double): String = if (!v.isFinite()) "--" else near(v).let { (if (it < 0) "-" else "") + whole.format(abs(it)) }
    /** A price: whole, or with cents where the currency has them and the price does too (7.50). */
    fun price(v: Double, cur: String): String {
        if (!v.isFinite()) return "--"
        val c = near(v * 100) / 100
        return if (Data.places(cur) > 0 && abs(c % 1) > 1e-9 && abs(c) < 100000) (if (c < 0) "-" else "") + cents.format(abs(c)) else money(v)
    }
    fun pct(share: Double) = if (!(share > 0)) "0%" else if (share < .005) "<1%" else if (share.isInfinite()) "--" else "${near(share * 100).toLong()}%"
    /** A percentage with what decimals it has: 2, 12.5, 15.75. */
    fun points(v: Double) = plain(near(v * 100) / 100)
    /** An exchange rate as people read it off a board: 4,410 or 4,410.5; 3.72; 0.8634. */
    fun rate(v: Double) = if (v.isFinite() && v > 0) group(plain((if (v >= 1000) 1.0 else if (v >= 100) 10.0 else if (v >= 1) 1000.0 else 10000.0).let { near(v * it) / it }), 4) else "–"
    /** What a cash rate costs over the market's, in words. */
    fun over(rate: Double, market: Double): String {
        if (!(market > 0) || !rate.isFinite()) return ""
        val f = rate / market - 1
        return if (abs(f) < .00005) T("the same as the market") else if (f > 0) T("+{pct} over the market", "pct" to points(f * 100) + "%") else T("−{pct} under the market", "pct" to points(-f * 100) + "%")
    }
    private val EN = "Jan Feb Mar Apr May Jun Jul Aug Sept Oct Nov Dec".split(' ')
    private val ES = "ene feb mar abr may jun jul ago sept oct nov dic".split(' ')
    private fun at(ts: Long) = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDateTime()
    private fun day(d: LocalDateTime) = "${d.dayOfMonth} ${if (Words.es) "de " else ""}${(if (Words.es) ES else EN)[d.monthValue - 1]}"
    private fun hour(d: LocalDateTime, two: Boolean) = if (!Words.es) "%02d:%02d".format(d.hour, d.minute) else (if (two) "%02d" else "%d").format((d.hour + 11) % 12 + 1) + ":%02d %s".format(d.minute, if (d.hour < 12) "a. m." else "p. m.")
    /** When a payment was made. */
    fun moment(ts: Long) = at(ts).let { "${day(it)}, ${hour(it, true)}" }
    /** When a backup was made. */
    fun made(ts: Long) = at(ts).let { (if (Words.es) "%d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) else "${day(it)} ${it.year}") + ", " + hour(it, false) }
    fun ago(ts: Long, now: Long = System.currentTimeMillis()): String {
        if (ts == 0L) return T("never")
        val s = (now - ts) / 1000
        return if (s < 60) T("just now") else if (s < 3600) T("{n} min ago", "n" to s / 60) else if (s < 86400) T("{n} h ago", "n" to s / 3600) else day(at(ts))
    }
    fun size(n: Long) = if (n >= 1048576) String.format(Locale.US, "%.1f MB", n / 1048576.0) else "${maxOf(1, near(n / 1024.0).toLong())} KB"

    // ---------------------------------------------------------------- amounts being typed
    /** Thousands set apart while typing; a typed point stays. An exchange rate keeps four decimals. */
    fun group(raw: String, places: Int = 2): String {
        val s = raw.filter { it in '0'..'9' || it == '.' }
        val dot = s.indexOf('.')
        val int = (if (dot < 0) s else s.substring(0, dot)).replace(Regex("^0+(?=\\d)"), "")
        val dec = if (dot < 0) null else s.substring(dot + 1).replace(".", "").take(places)
        return int.replace(Regex("\\B(?=(\\d{3})+(?!\\d))"), ",") + (if (dec == null) "" else ".$dec")
    }
    fun shown(v: Double?, places: Int = 2): String = if (v == null || !v.isFinite()) "" else 10.0.pow(places).let { group(plain(near(v * it) / it), places) }
    /** A number without a needless .0: 35, 12.5. */
    fun plain(v: Double): String = java.math.BigDecimal(v.toString()).stripTrailingZeros().toPlainString()
    fun parse(s: String): Double? = s.replace(",", "").trim().let { if (it.isEmpty() || it == ".") null else it.toDoubleOrNull() }
}
