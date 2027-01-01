@file:Suppress("DEPRECATION")

package app.tripplanner

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import app.tripplanner.model.Store
import app.tripplanner.model.Words.T
import app.tripplanner.ui.Dlg
import app.tripplanner.ui.Tab
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app on a pretend phone: what it keeps, what it reads in, and where back goes. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [28, 34], application = Application::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {
    private val phone get() = RuntimeEnvironment.getApplication()
    private fun idle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun start() = Robolectric.buildActivity(MainActivity::class.java).setup().also { idle() }
    /** The system's file screen answers with this file. */
    private fun MainActivity.read(text: String) {
        pickFile(); val asked = shadowOf(this).nextStartedActivityForResult; val from = Uri.parse("content://files/1")
        shadowOf(contentResolver).registerInputStream(from, ByteArrayInputStream(text.toByteArray()))
        shadowOf(this).receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(from)); repeat(100) { if (app.dialog == null) { Thread.sleep(20); idle() } }
    }

    /** Installed over version 1.0: what that one left on the phone, by its own names. */
    @Test fun updates() {
        File(phone.filesDir, "backup").mkdirs(); File(phone.filesDir, "backup/snapshot.json").writeText(javaClass.getResource("/version-1.json")!!.readText())
        phone.getSharedPreferences("drive_backup", Context.MODE_PRIVATE).edit().putString("account", "someone@example.com").putString("frequency", "weekly").commit()
        val c = start(); val a = c.get()
        assertEquals("From before", a.app.trip.name); assertTrue(a.backup().connected); assertEquals("weekly", a.backup().frequency)
        c.pause(); assertTrue("it is still there", "From before" in DriveBackup.kept(phone)!!)
    }
    @Test fun keeps() {
        val c = start(); val a = c.get(); a.app.newTrip(); a.app.change { a.app.trip.name = "Somewhere else" }; val n = a.app.store.trips.size; c.pause().stop().destroy()
        val b = start().get(); assertEquals("Somewhere else", b.app.trip.name); assertEquals(n, b.app.store.trips.size)
    }
    @Test fun back() {
        val a = start().get(); a.app.go(Tab.SETTINGS); a.app.open(Dlg.OfTrip()); fun back() { a.onBackPressedDispatcher.onBackPressed(); idle() }
        back(); assertNull(a.app.dialog); assertEquals(Tab.SETTINGS, a.app.tab); back(); assertEquals(Tab.PLAN, a.app.tab); assertFalse(a.isFinishing)
        back(); assertTrue(a.isFinishing)
    }
    @Test fun reads() {
        val a = start().get(); val n = a.app.store.trips.size; val file = Store(null, {}).exportJSON(); val more = Store.peek(file).names.size
        a.read(file); assertEquals("its trips are added", n + more, a.app.store.trips.size); assertEquals(T("Imported"), (a.app.dialog as Dlg.Message).title)
    }
    @Test fun refuses() {
        val a = start().get(); val was = a.app.store.exportJSON().substringBefore("exported"); a.read("not a backup"); assertTrue(a.app.dialog is Dlg.Message)
        assertEquals("nothing is changed", was, a.app.store.exportJSON().substringBefore("exported"))
    }
}
