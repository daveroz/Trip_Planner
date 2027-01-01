@file:Suppress("DEPRECATION") // screens answer by number: an older way that works on every phone

package app.tripplanner

import android.accounts.AccountManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.ui.platform.ComposeView
import app.tripplanner.light.Light
import app.tripplanner.model.Rates
import app.tripplanner.model.Store
import app.tripplanner.model.Words
import app.tripplanner.ui.App
import app.tripplanner.ui.Backup
import app.tripplanner.ui.Home
import app.tripplanner.ui.Phone
import app.tripplanner.ui.Type
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The app on the phone: its one screen, and everything it asks of the phone. The exchange rates, from the web. The files: a backup saved
 * to or read from anywhere. Google Drive: DriveBackup does the work, this shows Google's own screens when it needs the owner's yes.
 */
class MainActivity : ComponentActivity(), Phone {
    private lateinit var store: Store
    internal lateinit var app: App; private set
    private lateinit var page: ComposeView
    private val main = Handler(Looper.getMainLooper())
    private val work = Executors.newSingleThreadExecutor()
    private val scope: CoroutineScope = MainScope()
    private var saving: String? = null
    /** What to do again once Google's own screen (an account's consent) comes back: connect, restore or now. */
    private var waiting: Pair<String, String?>? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Words.speak(resources.configuration.locales[0]); Type.load(assets)
        val calm = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        store = Store(DriveBackup.kept(this), { json -> try { DriveBackup.keep(this, json) } catch (e: IOException) { /* the next save tries again */ } }, { f -> main.postDelayed(f, 250) })
        val rates = Rates(runCatching { ratesFile.readText() }.getOrNull(), { json -> runCatching { ratesFile.writeText(json) } }, ::ask)
        app = App(store, rates, this); app.later = { ms, f -> main.postDelayed(f, ms) }; app.launch = { f -> scope.launch { f() } }
        val light = Light(this)
        page = ComposeView(this).apply { setContent { Home(app, light, calm) } }
        setContentView(page)
        window.decorView.setBackgroundColor(Color.parseColor("#02040B"))
        // from the very top of the screen to the very bottom, under both bars
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        DriveBackup.onChange = Runnable { runOnUiThread { app.backupChanged() } }
        // back closes the open dialog, then returns to the plan, then leaves the app
        onBackPressedDispatcher.addCallback(this) { if (!app.back()) { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true } }
        app.refresh(false)
    }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_DOWN) app.touched = e.eventTime.toDouble(); return super.dispatchTouchEvent(e) }

    /** A scheduled backup may have run meanwhile. */
    override fun onResume() { super.onResume(); app.backupChanged() }
    /** Saves the trips now, not a moment later, in case Android closes the app while it's in the background. */
    override fun onPause() { store.saveNow(); super.onPause() }
    override fun onDestroy() { DriveBackup.onChange = null; scope.cancel(); work.shutdown(); page.disposeComposition(); super.onDestroy() }

    // ---------------------------------------------------------------- the exchange rates
    private val ratesFile by lazy { File(filesDir, "rates.json") }
    /** What a page on the web answers, within a few seconds. */
    private suspend fun ask(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 7000; c.readTimeout = 7000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) TripPlanner"); c.setRequestProperty("Accept", "application/json, */*"); c.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            c.inputStream.use { it.reader().readText() }
        } finally { c.disconnect() }
    }

    // ---------------------------------------------------------------- what the app asks of the phone
    /** The phone's own touch feedback, so it follows Settings, Sound and vibration, and asks for no permission. */
    override fun feel(kind: String) {
        window.decorView.performHapticFeedback(when {
            kind == "switch" && Build.VERSION.SDK_INT >= 34 -> HapticFeedbackConstants.SEGMENT_TICK
            kind == "step" -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
            else -> HapticFeedbackConstants.CONTEXT_CLICK
        })
    }
    /** Save a backup: the system's "save as" screen, then the file is written where the owner chose. */
    override fun save(name: String, text: String) { saving = text
        ask(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, name), SAVE_FILE, R.string.no_saver) }
    override fun pickFile() = ask(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK_FILE, R.string.no_saver) // backups often come back from cloud drives without a JSON type
    private fun ask(what: Intent, number: Int, else_: Int) { try { startActivityForResult(what, number) } catch (e: ActivityNotFoundException) { toast(else_) } }
    private fun toast(text: Int) = runOnUiThread { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }

    @Deprecated("")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data); val ok = result == RESULT_OK
        when (request) {
            PICK_FILE -> data?.data?.takeIf { ok }?.let { read(it) }
            SAVE_FILE -> { val text = saving; saving = null; val to = data?.data
                if (ok && to != null && text != null) toast(try { (contentResolver.openOutputStream(to, "wt") ?: throw IOException("no stream")).use { it.write(text.toByteArray()) }; R.string.saved } catch (e: IOException) { R.string.save_failed }) }
            PICK_ACCOUNT -> data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.takeIf { ok }?.let { drive("connect", it) }
            GOOGLE_ASKS -> waiting?.let { (what, account) -> waiting = null
                if (ok) drive(what, account)
                else { // closed without a yes: cancelled, or, when it closes on its own, Google Cloud has no client for this package and signing key yet
                    DriveBackup.failed(this, getString(R.string.err_consent), what == "connect"); if (what != "now") toast(R.string.not_connected)
                } }
        }
    }
    private fun read(from: Uri) {
        val name = runCatching { contentResolver.query(from, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: ""
        work.execute { val text = runCatching { contentResolver.openInputStream(from)!!.use { it.reader().readText() } }.getOrDefault(""); runOnUiThread { app.import(text, name) } }
    }

    // ---------------------------------------------------------------- Google Drive
    override fun backup(): Backup { val s = JSONObject(DriveBackup.state(this)); fun text(k: String) = if (s.isNull(k)) null else s.optString(k).ifEmpty { null }
        return Backup(s.optBoolean("connected"), text("account"), s.optString("frequency", "off"), s.optBoolean("wifiOnly", true), s.optLong("last"), s.optLong("lastSize"), text("lastError"), s.optBoolean("busy"), s.optBoolean("setupNeeded"), s.optString("package"), s.optString("sha1")) }
    /** The system's account picker, then Google's consent, then a first backup. */
    override fun connect() = ask(AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null), PICK_ACCOUNT, R.string.not_connected)
    /** Stops the backups and forgets the account here; what is already in Drive stays there. */
    override fun disconnect() { DriveBackup.prefs(this).edit().remove("account").remove("error").putBoolean("setup", false).putLong("last", 0).putLong("lastSize", 0).apply(); DriveBackup.schedule(this); DriveBackup.changed() }
    override fun schedule(frequency: String, wifiOnly: Boolean) { DriveBackup.prefs(this).edit().putString("frequency", frequency).putBoolean("wifiOnly", wifiOnly).apply(); DriveBackup.schedule(this); DriveBackup.changed() }
    override fun backupNow() { DriveBackup.account(this)?.let { if (!DriveBackup.busy) drive("now", it) } }
    override fun fetchBackup() { DriveBackup.account(this)?.let { if (!DriveBackup.busy) drive("restore", it) } }
    /** Connects Drive, restores from it or backs up now, away from the screen's thread; when Google first wants the owner's say, shows its screen and carries on after it. */
    private fun drive(what: String, account: String?) {
        DriveBackup.busy = true; app.backupChanged()
        work.execute {
            try {
                DriveBackup.token(this, account) // Google's yes, asked for once
                when (what) {
                    "connect" -> {
                        DriveBackup.prefs(this).edit().putString("account", account).remove("error").putBoolean("setup", false).apply(); DriveBackup.schedule(this)
                        val found = DriveBackup.download(this, account); DriveBackup.busy = false // a new phone: what's in Drive comes first, before anything replaces it
                        if (found != null) runOnUiThread { app.offer(found) } else DriveBackup.run(this, true)
                    }
                    "restore" -> { val found = DriveBackup.download(this, account); if (found != null) runOnUiThread { app.offer(found) } else toast(R.string.no_backup_found) }
                    else -> DriveBackup.run(this, true)
                }
            } catch (e: DriveBackup.NeedsUser) { runOnUiThread { waiting = what to account; ask(e.intent, GOOGLE_ASKS, R.string.not_connected) }
            } catch (e: DriveBackup.Failed) { DriveBackup.failed(this, e.message, e.setup); if (what != "now") toast(if (e.setup) R.string.setup_needed else R.string.not_connected)
            } catch (e: Exception) { // neither Google's nor Drive's own answer: name it, so it can be looked into
                DriveBackup.failed(this, getString(R.string.err_other, e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")), false); if (what != "now") toast(R.string.not_connected)
            } finally { DriveBackup.busy = false; DriveBackup.changed() }
        }
    }
    private companion object {
        const val PICK_FILE = 1; const val SAVE_FILE = 2; const val PICK_ACCOUNT = 3; const val GOOGLE_ASKS = 4
    }
}
