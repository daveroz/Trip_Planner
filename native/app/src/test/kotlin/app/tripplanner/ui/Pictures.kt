package app.tripplanner.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.tripplanner.light.Light
import app.tripplanner.model.Cat
import app.tripplanner.model.Rates
import app.tripplanner.model.Store
import app.tripplanner.model.Words
import java.io.File
import java.time.Duration
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper

/** A phone that isn't there. */
open class NoPhone : Phone {
    var state = Backup(true, "someone@example.com", "weekly", true, System.currentTimeMillis() - 7_200_000, 48_000); var saved: String? = null
    override fun feel(kind: String) {}
    override fun save(name: String, text: String) { saved = text }
    override fun pickFile() {}
    override fun backup() = state
    override fun connect() {}
    override fun disconnect() {}
    override fun schedule(frequency: String, wifiOnly: Boolean) {}
    override fun backupNow() {}
    override fun fetchBackup() {}
}

/** Draws the app into pictures, to look at: -Dtrip.out=<folder>, -Dtrip.backup=<file>, -Dtrip.lang=es, -Dtrip.size=w360dp-h740dp-xhdpi, -Dtrip.only=<part of a name>. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class Pictures {
    private val out = System.getProperty("trip.out"); private val only = System.getProperty("trip.only")
    private fun idle(ms: Long) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
    private fun shot(a: Activity, name: String) {
        if (only != null && only !in name) return
        val v = a.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)) // laid out as it is drawn: what starts then shows the second time
        idle(100); v.draw(Canvas(b)); File(out!!, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun app(): App {
        Words.speak(Locale(System.getProperty("trip.lang") ?: "en"))
        val s = Store(null, {}); System.getProperty("trip.backup")?.let { s.restore(Store.peek(File(it).readText())) }; s.trips.forEach { it.updated = System.currentTimeMillis() - 5000 }
        return App(s, Rates(null, {}) { throw java.io.IOException() }, NoPhone())
    }
    @Test fun pages() {
        assumeTrue(out != null); System.getProperty("trip.size")?.let { RuntimeEnvironment.setQualifiers(it) }
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get(); Type.load(a.assets); val light = Light(a); val app = app()
        a.setContent { Home(app, light, calm = true) }; idle(300)
        for (t in app.tabs) { app.go(t); idle(100); shot(a, t.name.lowercase()) }
        app.go(Tab.PLAN); for (c in Cat.entries.drop(1)) { app.show(c); idle(100); shot(a, "plan-${c.id}") }
        app.go(Tab.EXPENSES); for (c in listOf(Cat.STAYS, Cat.FOOD, Cat.INSURANCE)) { app.showSpent(c); idle(100); shot(a, "ex-${c.id}") }
        fun dialog(name: String, d: Dlg) { app.open(d); idle(300); shot(a, "d-$name"); while (app.dialog != null) app.close(); idle(100) }
        val t = app.trip; val food = t[Cat.FOOD]
        dialog("item", Dlg.OfCost(Cat.FOOD, food.costs[2].id)); dialog("flight", Dlg.Flight()); dialog("airlines", Dlg.Flight().also { it.airlines = true }); dialog("seats", Dlg.Seats()); dialog("bags", Dlg.Bags()); dialog("nights", Dlg.Nights())
        dialog("cleaning", Dlg.Cleaning()); dialog("service", Dlg.Service()); dialog("taxes", Dlg.Taxes()); dialog("foodService", Dlg.Tips()); dialog("spend", Dlg.Spend(Cat.FOOD, food.costs[1].id)); food.extras.firstOrNull()?.let { dialog("extra", Dlg.Spend(Cat.FOOD, it.id)) }
        dialog("currency", Dlg.Currency(false)); dialog("trip", Dlg.OfTrip()); dialog("fees", Dlg.Fees()); dialog("auto", Dlg.AutoBackup()); dialog("restore", Dlg.RestoreFrom()); dialog("failed", Dlg.BackupFailed("No network.")); dialog("delete", Dlg.Delete(t.id))
        t.viaDollars = true; food.cash = true; app.ownRate(true); t.manual = true; t.manualRate = null; app.go(Tab.SETTINGS); app.draw(); idle(100); shot(a, "settings-usd")
    }
    /** The pages on the move: as the app opens, as another page comes in, and as another section opens. */
    @Test fun moving() {
        assumeTrue(out != null && (only == null || only in "move")); val app = app()
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) // or a whole motion passes in one frame
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get(); Type.load(a.assets); val light = Light(a)
        a.setContent { Home(app, light, calm = false) }; repeat(5) { idle(16) }
        val v = a.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        fun frame() { idle(16); v.draw(Canvas(b)) }
        repeat(40) { frame() }
        fun film(name: String, from: Double) { val at = ArrayDeque(listOf(60, 200, 320, 450, 600, 800, 1000, 1500)); while (at.isNotEmpty()) { frame(); if (uptime() - from >= at.first()) { val t = at.removeFirst(); File(out!!, "move-$name-$t.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } } }
        var t = uptime(); app.scene!!.arrive(t); film("arrive", t); t = uptime(); app.touched = t; app.go(Tab.EXPENSES); film("expenses", t); app.go(Tab.PLAN); repeat(100) { frame() }; t = uptime(); app.touched = t; app.show(Cat.STAYS); film("panel", t)
    }
}
