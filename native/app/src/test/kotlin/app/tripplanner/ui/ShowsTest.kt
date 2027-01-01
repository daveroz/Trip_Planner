package app.tripplanner.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.tripplanner.light.Light
import app.tripplanner.model.Cat
import app.tripplanner.model.Cost
import app.tripplanner.model.Extra
import app.tripplanner.model.Paid
import app.tripplanner.model.Rates
import app.tripplanner.model.Seat
import app.tripplanner.model.Store
import app.tripplanner.model.Words
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** What changes is shown at once: after each change the open page looks as if it were drawn from nothing. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "w390dp-h2400dp-mdpi", application = android.app.Application::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShowsTest {
    private var epoch by mutableIntStateOf(0)
    private val stale = ArrayList<String>(); private val still = ArrayList<String>()
    private lateinit var a: ComponentActivity; private lateinit var app: App
    private fun idle(ms: Long = 60) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
    private fun look(): Bitmap { val v = a.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); repeat(2) { idle(); v.draw(Canvas(b)) }; return b }
    private fun start(made: App) {
        a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get(); Type.load(a.assets); val light = Light(a); app = made
        a.setContent { key(epoch) { Home(app, light, calm = true) } }; idle(300)
    }
    /** Does it, and compares what the page then shows with the same page drawn from nothing. */
    private fun does(what: String, f: App.() -> Unit) {
        val was = look(); app.f(); idle(700); val shows = look(); epoch++; idle(300); val is_ = look()
        if (!shows.sameAs(is_)) stale += what
        if (was.sameAs(is_)) still += what
    }
    private fun fresh() { Words.speak(Locale("en")); start(App(Store(null, {}), Rates(null, {}) { throw java.io.IOException() }, NoPhone())); app.store.duplicate(app.trip.id); app.trip.days = 9; app.store.open(app.store.trips[0].id); app.store.trips[1].let { it.name = "Another"; it.people = 2 }; app.draw(); idle(300) }
    private fun told() { assertTrue("the pretend phone draws: $still", still.size <= 3); assertEquals("what the page still shows as it was", emptyList<String>(), stale) }
    @Test fun shows() {
        fresh()
        does("one more person") { people(1) }; does("one day fewer") { days(-1) }
        does("the other trip") { switchTo(store.trips[1].id) }; does("the first trip again") { switchTo(store.trips[0].id) }
        does("totals in the trip's currency") { totalsIn(true) }; does("and in home's") { totalsIn(false) }
        does("the trip's name") { change { trip.name = "Somewhere else" } }
        for (c in Cat.entries) { does("the section $c") { show(c) }
            does("$c in the other currency") { price(c, !trip[c].foreign) }
            does("$c in cash") { change { trip[c].cash = !trip[c].cash } }
            trip(c)?.let { x -> does("a price of $c") { change { x.price += 77 } }; does("a name of $c") { change { x.name = "Something else" } } }
            does("a cost more in $c") { change { trip[c].costs += Cost(Store.uid(), "One more", 50.0) } }; does("it goes again from $c") { change { trip[c].costs.run { removeAt(size - 1) } } } }
        does("another airline") { show(Cat.FLIGHTS); change { trip[Cat.FLIGHTS].airline = "latam" } }; does("no seats") { change { trip[Cat.FLIGHTS].seat = Seat.NONE } }; does("more bags") { change { trip[Cat.FLIGHTS].bagCount = 4 } }
        does("a hotel") { show(Cat.STAYS); change { trip[Cat.STAYS].platform = "hotel" } }; does("nights") { change { trip[Cat.STAYS].nights = 5 } }
        does("Summary") { go(Tab.SUMMARY) }; does("one more person there") { people(1) }; does("the other trip there") { switchTo(store.trips[1].id) }
        does("Expenses") { go(Tab.EXPENSES) }
        for (c in Cat.entries) { does("$c spent") { showSpent(c) }; val k = app.actuals[c].lines.firstOrNull()?.key ?: continue
            does("something paid in $c") { change { trip[c].spent.getOrPut(k) { ArrayList() } += Paid(Store.uid(), 500.0, 0) } }
            does("$c not planned") { change { trip[c].extras += Extra(Store.uid(), "On the way") } } }
        does("Settings") { go(Tab.SETTINGS) }
        does("a rate of one's own") { ownRate(true) }; does("typed") { change { trip.manualRate = 5000.0 } }; does("the market's") { ownRate(false) }
        does("the card's fee") { cardFee(3.0) }; does("dollars first") { change { trip.viaDollars = true } }; does("the exchange house's rate") { change { trip.usdRate = 4000.0 } }
        does("a copy of a trip") { duplicate(trip.id) }; does("a trip deleted") { delete(store.trips[0].id) }
        does("the plan after all that") { go(Tab.PLAN) }
        told()
    }
    @Test @Config(qualifiers = "w1280dp-h2400dp-mdpi") fun besideThePage() {
        fresh()
        does("one more person") { people(1) }; does("the other trip") { switchTo(store.trips[1].id) }; does("a price") { change { trip[Cat.FOOD].costs[0].price += 50 } }; does("totals in the trip's currency") { totalsIn(true) }
        told()
    }
    private fun trip(c: Cat) = app.trip[c].costs.firstOrNull()
}
