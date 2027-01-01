package app.tripplanner

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import app.tripplanner.ui.Part
import app.tripplanner.ui.Zone
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper

/** The app as it opens: its first page puts itself together by itself, as any page does when its tab is tapped. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = Application::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpensTest {
    @Test fun opens() {
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val v = a.window.decorView; val b = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888)
        fun frame() { ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS); v.draw(Canvas(b)) }
        fun keep(name: String) { System.getProperty("trip.out")?.let { o -> File(o, "opens-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
        repeat(2) { frame() }; val cues = a.app.scene!!.cues; fun page() = cues.filter { it.zone != Zone.DIALOG }
        assertTrue(page().size > 20); assertTrue("nothing flashes before it moves", page().none { it.k > 0f }); keep("0")
        var n = 0; while (page().none { it.plays }) { frame(); assertTrue("it starts by itself", n++ < 60) }
        val played = HashSet<Part>()
        for (i in 1..30) { frame(); page().filter { it.plays }.mapTo(played) { it.part }; if (i % 10 == 0) keep("${i * 16}") }
        assertTrue("$played", played.containsAll(listOf(Part.PAGE, Part.BLOCK, Part.FIGURE, Part.LIT)))
        // a live rate comes in while the figures roll: shorter ones, then longer
        a.app.change { a.app.trip.people = 1; a.app.trip.sections.values.forEach { s -> s.costs.clear(); s.byPeople.clear() } }; repeat(4) { frame() }
        a.app.change { a.app.trip.people = 12; a.app.trip.days = 60 }; repeat(120) { frame() }
        assertEquals("and it ends", 0, page().count { it.plays || it.waits && !it.held }); keep("end")
    }
}
