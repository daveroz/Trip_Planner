package app.tripplanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.tripplanner.model.Cat
import app.tripplanner.model.Model
import app.tripplanner.model.Spent
import app.tripplanner.model.Words
import app.tripplanner.model.Words.T
import kotlin.math.abs
import kotlin.math.max

/** The plan as it goes, laid out as the plan is: what has been spent against the budget, then the six sections, one open at a time, each cost with what has been paid for it. */
@Composable
fun Expenses(app: App, stage: @Composable (@Composable ColumnScope.() -> Unit) -> Unit) {
    val a = app.actuals; val k = app.inShown
    stage {
        Block {
            val over = Model.over(a.spent, a.budget); val all = Cat.entries.map { Bit(T(it.title), a[it].home, it.tone.lamp) }.filter { it.v > 0 && it.v.isFinite() }; val sum = all.sumOf { it.v }
            val of = if (!(a.spent > 0)) T("Nothing paid yet: tap a section below, then a cost, to add what you paid") else if (a.budget > 0) T("{p} of the budget", "p" to Say.pct(a.spent / a.budget)) else null
            Headline(T("Spent so far"), a.spent * k, app.shown, of?.let { { Say(it, Type.detail, Ink.SOFT) } }, listOf(Triple(T("Budget"), a.budget * k, Ink.ECRU), Triple(T(if (over) "Over budget" else "Left"), abs(a.budget - a.spent) * k, if (over) Ink.SHORT else Ink.ECRU)),
                if (!(max(a.budget, sum) > 0)) null else ({
                    LitBar(all, if (all.isEmpty()) T("Nothing paid yet") else T("Where the money went: {list}", "list" to all.say()), rest = max(0.0, a.budget - sum), mark = if (over) (a.budget / sum).toFloat() else null)
                    if (all.isNotEmpty()) Keys(all)
                }))
        }
        Block(BLOCK) { Lead(app) { BackupButton(app) } }
    }
    Rest {
        Block(BLOCK) { Six(app.spentCat, Cat.entries.map { c -> val x = a[c]; val p = if (x.budget > 0) Say.pct(x.spent / x.budget) else "—"
            Choice(p, c.tone.sign, if (x.budget > 0) T("{name}, {p} of its budget spent", "name" to T(c.title), "p" to p) else T("{name}, nothing planned", "name" to T(c.title)), Model.over(x.spent, x.budget)) }) { app.showSpent(it) } }
        CompositionLocalProvider(LocalZone provides Zone.PANEL) { key(app.spentCat) { Block(BLOCK) { SpentPanel(app, app.spentCat) } } }
        Block { Hint(T("Budgets are the plan's. Amounts are in the currency each section is priced in, and the totals at the top in {cur}, with the card fee or the cash rate as planned.", "cur" to app.shown)) }
    }
}
fun Spent.says(c: Cat) = if (whole) T(if (c == Cat.FLIGHTS) "Flights, with seats and bags" else "Lodging, all in") else name.ifEmpty { T(if (lost) "Taken off the plan" else "Untitled cost") }

@Composable
private fun SpentPanel(app: App, c: Cat) = Card {
    val x = app.actuals[c]; val live = x.lines.filter { it.spent > 0 }; val hues = c.tone.of(live.size); val parts = live.mapIndexed { i, l -> Bit(l.says(c), l.spent, hues[i]) }
    Lit(c, if (x.budget > 0) T("{name} · {p} of its budget", "name" to T(c.title), "p" to Say.pct(x.spent / x.budget)) else T(c.title), x.spent, x.cur, x.cur) {
        if (max(x.budget, x.spent) > 0) SlimBar(parts, max(0.0, x.budget - x.spent), if (live.isEmpty()) T("Nothing paid yet") else T("Paid in this section: {list}", "list" to parts.say()), mark = if (Model.over(x.spent, x.budget)) (x.budget / x.spent).toFloat() else null)
    }
    x.lines.forEachIndexed { i, l -> key(l.key) {
        val over = Model.over(l.spent, l.budget); val paid = if (l.entries.isEmpty()) T("Nothing paid yet") else Words.n(l.entries.size, "payment")
        Column(Modifier.cue(Part.ITEM).tap(Color.Transparent, Ink.PRESS, RoundedCornerShape(0.dp), slow = 0) { app.open(Dlg.Spend(c, l.key)) }.drawBehind { if (i > 0) drawRect(Ink.DIV, Offset(16.dp.toPx(), 0f), Size(size.width - 32.dp.toPx(), 1.dp.toPx())) }.padding(16.dp, 12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Words(l.says(c), (if (l.extra) T("Not in the plan") else T("Budget {amount}", "amount" to "${Say.price(l.budget, x.cur)} ${x.cur}")) + " · " + paid, true, hues.getOrNull(live.indexOf(l)))
                Worth(l.spent, x.cur, under = if (!(l.spent > 0)) null else if (over) T("{amount} over", "amount" to Say.price(l.spent - l.budget, x.cur)) else T("{amount} left", "amount" to Say.price(l.budget - l.spent, x.cur)), ink = if (over) Ink.SHORT else Ink.SOFT)
            }
            Thin(l.spent, l.budget, c.tone.bar, Modifier.padding(start = 18.dp, top = 10.dp))
        }
    } }
    AddRow(T("Add a cost not in the plan"), x.lines.isNotEmpty(), Modifier.cue(Part.ITEM)) { app.addSpent(c) }
}
