package app.tripplanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.tripplanner.model.Cat
import app.tripplanner.model.Model
import app.tripplanner.model.Pay
import app.tripplanner.model.SecFigures
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T

/** The sections paid in one currency: home's before you go, the trip's there. `home`: what they come to at home. */
private class Half(app: App, val there: Boolean) {
    val cats = Cat.entries.filter { app.trip[it].foreign == there }; val cur = if (there) app.trip.currency else app.home; private val f = app.figures
    val home = cats.sumOf { f[it].home }; val amount = cats.sumOf { f[it].subtotal }; val share = if (f.total > 0) home / f.total else 0.0
    val name = T(if (there) "While you're there" else "Before you go"); val color = if (there) Ink.THERE else Ink.BEFORE
}
@Composable
fun Summary(app: App, stage: @Composable (@Composable ColumnScope.() -> Unit) -> Unit) {
    stage { Block { Sums(app) }; Block(BLOCK) { Lead(app) { BackupButton(app) } } }
    Rest { Lists(app) }
}
@Composable fun SummaryIn(app: App) { Block { Sums(app) }; Lists(app) }

/** What one more day and one more person would add, first, as the headline; then the split between what is booked from home and what is spent there. */
@Composable
private fun Sums(app: App) = Card {
    val t = app.trip; val k = app.inShown; val cur = app.shown; val more = Model.more(t, app.settings, app.rates, app.figures)
    BoxWithConstraints(Modifier.drawBehind { drawRect(Ink.DIV, Offset(size.width / 2, 0f), Size(1.dp.toPx(), size.height)) }.padding(top = 14.dp)) {
        val size = pair("+" + Say.money(more.day * k), "+" + Say.money(more.person * k), room = maxWidth / 2 - 33.dp)
        // the two share their lines, so when one's name wraps both figures stay level
        @Composable fun two(top: Int, a: @Composable () -> Unit, b: @Composable () -> Unit) = Row(Modifier.padding(top = top.dp)) { Box(Modifier.weight(1f).padding(horizontal = 16.dp)) { a() }; Box(Modifier.weight(1f).padding(start = 17.dp, end = 16.dp)) { b() } }
        @Composable fun figure(v: Double) = Money(v * k, Type(500, size, 1.1, -.01, true), mark = "+")
        @Composable fun note(what: String) = Say(T("{cur} · {what} in all", "cur" to cur, "what" to what), Type.detail, Ink.SOFT)
        Column {
            two(0, { Say(T("One more day"), Type.label, Ink.LABEL, Modifier.cue(Part.WORD)) }, { Say(T("One more person"), Type.label, Ink.LABEL, Modifier.cue(Part.WORD)) })
            two(4, { figure(more.day) }, { figure(more.person) })
            two(4, { note(Words.n(t.days + 1, "day")) }, { note(Words.n(t.people + 1, "person")) })
            // one more person can take a second bag over as their own first: what that saves is in the figure
            if (more.bags * k >= 1) two(4, {}, { Say(T("Bags {amount}: a second bag becomes a first", "amount" to "−" + Say.money(more.bags * k)), Type.detail, Ink.SOFT) })
        }
    }
    val halves = listOf(Half(app, false), Half(app, true)).filter { it.cats.isNotEmpty() }
    Column(Modifier.padding(16.dp, 14.dp)) {
        if (!(app.figures.total > 0)) Say(T("Add a price and the bar fills in"), Type(400, 14, 1.45), Ink.LABEL)
        else {
            LitBar(halves.filter { it.home > 0 }.map { Bit(it.name, it.home, it.color) }, T("Paid before you go {a}, spent there {b}", "a" to Say.pct(halves.find { !it.there }?.share ?: 0.0), "b" to Say.pct(halves.find { it.there }?.share ?: 0.0)))
            Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(3.dp)) { halves.forEach { h -> val say = Type(400, 14, 1.3)
                Row(Modifier.cue(Part.KEY), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(h.color)); Say(h.name, say, Ink.SOFT, Modifier.weight(1f))
                    Money(h.home * k, say, Ink.SOFT, mark = if (h.cur != cur && h.home > 0) "≈ " else "", unit = "$cur · ${Say.pct(h.share)}")
                } } }
        }
    }
}
@Composable
private fun Lists(app: App) {
    val t = app.trip; val f = app.figures
    for (h in listOf(Half(app, false), Half(app, true)).filter { it.cats.isNotEmpty() }) {
        Block { Head(h.name) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Money(h.amount, Type(600, 16, 1.0, -.01), modifier = Modifier.alignByBaseline(), cur = h.cur); Say(h.cur, Type.small, Ink.LABEL, Modifier.alignByBaseline(), wraps = false) } } }
        Block { Card { h.cats.forEachIndexed { i, c -> val x = f[c]
            val how = if (!(x.subtotal > 0)) T("Nothing priced yet") else if (!h.there) T(if (x.cash) "Cash, in {cur} · no fees" else "Card, in {cur} · no fees", "cur" to x.cur)
            else {
                val (by, words) = when (c) { Cat.STAYS -> Model.stayNights(t[c], t) to "{amount} a night"; Cat.FOOD, Cat.TRANSIT -> t.days to "{amount} a day"; else -> t.people to "{amount} a person" }
                if (by > 0) T(words, "amount" to "${Say.money(x.subtotal / by)} ${x.cur}") + " · " + paid(app, x) else upFirst(paid(app, x))
            }
            Item(null, Modifier.cue(Part.ITEM), i > 0) { Words(T(c.title), how); if (x.subtotal > 0) Money(x.subtotal, Type.value, cur = x.cur, unit = x.cur) else Say("0 ${x.cur}", Type.value, Ink.LABEL) }
        } } }
    }
    f.payments.find { it.cash && it.cur != app.home }?.let { Block { Hint(toGet(app, it)) } }
}
/** How a section is paid, in a few words, and what that costs over the market. */
private fun paid(app: App, x: SecFigures): String { val cash = app.figures.cash
    return if (!x.foreign) T(if (x.cash) "cash, no fees" else "card, no fees")
    else if (x.cash) (if (cash.viaDollars) T("cash, via dollars") else T("cash at {rate}", "rate" to "${Say.rate(x.cashRate!!)} ${app.home}" + if (cash.set) "" else T(" (market)")))
    else if (x.fee > 0) T("card, +{pct}% fee", "pct" to Say.points(x.fee * 100)) else T("card, no fees") }
/** How much cash to get, in the currency you buy it in. */
private fun toGet(app: App, p: Pay): String {
    val amount = "${Say.price(p.amount, p.cur)} ${p.cur}"; if (!p.viaDollars) return T("Buy about {amount} in cash before you go, or take it out there.", "amount" to amount)
    val usd = p.amount / app.figures.cash.there
    return if (usd.isFinite() && usd > 0) T("Take about {usd} in cash and change it there for the {amount} you'll spend.", "usd" to Say.price(usd, "USD") + " USD", "amount" to amount) else T("Take dollars in cash and change them there for the {amount} you'll spend.", "amount" to amount)
}
