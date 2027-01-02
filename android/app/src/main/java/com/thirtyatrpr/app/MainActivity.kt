package com.thirtyatrpr.app

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject

const val HOME = "https://thirtyatrpr.web.app/home-draft-1"

/** The screens drawn here. The page still draws the rest. */
val OWN = listOf("timetable", "attendance", "mess", "exams", "squads", "buses", "settings", "map", "rooms", "findtime", "spectate", "resources", "team", "find", "courses", "person", "hours", "bath")

private val PLACE = arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)

/** What the page and the app say to each other. The page's side is build/phone.js. */
class Bridge(private val act: MainActivity) {
    @JavascriptInterface fun state(json: String) = act.runOnUiThread { act.day = Day.of(JSONObject(json), act.resources.configuration.smallestScreenWidthDp >= 600); if (act.day.screen != "bath") act.panes.remove("bath"); act.day.pane?.let { act.panes[it.id] = it }; act.failed = false }
    @JavascriptInterface fun screens() = OWN.joinToString(",") + ",ask,setup,me,slide"
    /** Your character in one of its poses, cut out, for the notifications. */
    @JavascriptInterface fun me(pose: String, url: String) { if (pose in Poster.POSES) runCatching { val f = Poster.file(act, pose); val t = java.io.File(f.path + ".new"); t.writeBytes(Base64.decode(url.substringAfter(','), Base64.DEFAULT)); t.renameTo(f) } }
    /** Your stickers for WhatsApp, one at a time as the page draws them. */
    @JavascriptInterface fun stickersStart(n: Int) { Stickers.start(act, n) }
    @JavascriptInterface fun sticker(id: String, url: String, emoji: String, words: String) { Stickers.take(act, id, url, emoji, words) }
    @JavascriptInterface fun stickersDone(key: String) { Stickers.done(act, key) }
    /** A feature of the page wants a Google sign-in. */
    @JavascriptInterface fun google() = act.runOnUiThread { act.google() }
    /** A slice of a newer version of the app, fetched by the page because it is signed in. */
    @JavascriptInterface fun appPart(sha: String, i: Int, of: Int, b: String) { val u = act.update ?: return; val last = i == of - 1; act.runOnUiThread { act.partUpdate = (i + 1f) / of }; if (Updater.take(act.applicationContext, u, sha, i, Base64.decode(b, Base64.DEFAULT), last)) act.runOnUiThread { act.gotUpdate = u.sha; if (!MainActivity.seen) Updater.later(act.applicationContext) } }
    @JavascriptInterface fun numbered(say: String) = act.runOnUiThread { act.saving = false; act.numberSay = say }
    @JavascriptInterface fun googleOut() = act.runOnUiThread { act.googleOut() }
    @JavascriptInterface fun googled(json: String) = act.runOnUiThread { val o = JSONObject(json); act.googled(o.getString("e"), o.getString("say")) }
    @JavascriptInterface fun bathDone() = act.runOnUiThread { Alarms.bathDone(act) }
    @JavascriptInterface fun plan(json: String) = act.runOnUiThread { Alarms.save(act, json); act.planned++ }
    /** The classes this phone settled by itself, and the ones the page has now taken. */
    @JavascriptInterface fun seen(): String = Attend.tell(act.applicationContext)
    @JavascriptInterface fun took(keys: String) = Attend.told(act.applicationContext, keys)
    @JavascriptInterface fun cover(day: Boolean, url: String) { val b = Base64.decode(url.substringAfter(','), Base64.DEFAULT); runCatching { val f = act.coverFile(day); val t = java.io.File(f.path + ".new"); t.writeBytes(b); t.renameTo(f) } }
    @JavascriptInterface fun picture(key: String, url: String) {
        val b = Base64.decode(url.substringAfter(','), Base64.DEFAULT)
        val img: Bitmap = BitmapFactory.decodeByteArray(b, 0, b.size) ?: return
        act.runOnUiThread { if (act.pictures.size > 150) { act.pictures.clear(); act.js("lost()") }; act.pictures[key] = img.asImageBitmap() }
    }
}

class MainActivity : ComponentActivity() {
    var day by mutableStateOf(Day())
    var failed by mutableStateOf(false)
    val pictures = mutableStateMapOf<String, ImageBitmap>()
    val panes = mutableStateMapOf<String, Pane>()
    /** What is behind our name: "menu", "stickers" or nothing. */
    var egg by mutableStateOf("")
    private val pasted = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == RESULT_OK) { egg = ""; Toast.makeText(this, "Your stickers are in WhatsApp", Toast.LENGTH_LONG).show() } else r.data?.getStringExtra("validation_error")?.let { android.util.Log.w("stickers", it); Toast.makeText(this, "WhatsApp didn't take the stickers. Please try again.", Toast.LENGTH_LONG).show() } }
    fun paste() { Stickers.ask(this)?.let { runCatching { pasted.launch(it) }.onFailure { Toast.makeText(this, "WhatsApp didn't open. Please try again.", Toast.LENGTH_LONG).show() } } }
    /** A question a screen asks, drawn over everything. */
    var over by mutableStateOf<(@Composable () -> Unit)?>(null)
    var update by mutableStateOf<Update?>(null)
    /** Counts up when a newer version should be fetched, and the one that has arrived. */
    var wantUpdate by mutableIntStateOf(0)
    var gotUpdate by mutableStateOf("")
    /** Update was pressed, and how much of it is here. */
    var goUpdate by mutableStateOf(false)
    var partUpdate by mutableFloatStateOf(0f)
    /** Counts up when a screen wants to sit low, so the campus above it can be watched. */
    var low by mutableIntStateOf(0)
    /** And when it wants the whole height, because the keyboard takes half. */
    var high by mutableIntStateOf(0)
    /** Where each tile last was, so a screen can land on its own whoever opened it. */
    val spots = HashMap<String, androidx.compose.ui.geometry.Rect>()
    /** Whether the new-user pixelated tour overlay is currently shown. */
    var showTour by mutableStateOf(false)
    val cards = HashMap<String, String>()   // the cards over the campus
    var sliding by mutableStateOf(false)   // a finger is on the time of day
    /** How high the last sheet sat, for the one that takes its place. */
    var sheetY = -1f
    /** What was typed in Find, kept while you look at what it found. */
    var asked by mutableStateOf("")
    /** Google is being asked, or the page is still checking its answer. */
    var signing by mutableStateOf(false)
    /** The phone number is on its way, and what went wrong with it. */
    var saving by mutableStateOf(false)
    var numberSay by mutableStateOf<String?>(null)
    fun number(v: String) { if (saving) return; saving = true; numberSay = null; js("number(${JSONObject.quote(v)})") }
    fun noNumber() { if (saving) return; saving = true; numberSay = null; js("noNumber()") }
    private var selfAsked = false
    fun google(self: Boolean = false) {
        if (signing) return; signing = true
        lifecycleScope.launch {
            val a = try { Google.ask(this@MainActivity, self, day.me.isEmpty()) } catch (e: kotlinx.coroutines.CancellationException) { signing = false; throw e }
            if (a.token.isEmpty()) signing = false; if (a.say.isNotEmpty()) Toast.makeText(this@MainActivity, a.say, Toast.LENGTH_LONG).show()
            js("google(${JSONObject.quote(a.token)})")
            if (signing) { kotlinx.coroutines.delay(20_000); signing = false }   // the page never answered
        }
    }
    /** Opened and not connected: it connects by itself, once each time the app starts. */
    fun connect() { if (selfAsked || BuildConfig.SEM1 || day.google.isNotEmpty() || Google.quiet(this)) return; selfAsked = true; google(true) }
    fun googled(entry: String, say: String) { signing = false; if (entry.isNotEmpty()) { Google.quiet(this, false); Toast.makeText(this, say.ifEmpty { "Connected to ${entry.lowercase()}@iitrpr.ac.in" }, Toast.LENGTH_LONG).show() } else { if (say.startsWith("That isn't")) googleOut(); Toast.makeText(this, say, Toast.LENGTH_LONG).show() } }
    fun googleOut() { Google.quiet(this, true); lifecycleScope.launch { Google.forget(applicationContext) } }
    /** Opens a link in the browser. */
    fun visit(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    /** A count that rises when the coming classes are known better. */
    var planned by mutableIntStateOf(0)
    /** Android has already asked about notifications. */
    var offered by mutableStateOf(true)
    fun mayRemind() = getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
    /** Android's own question, once, when everything else has been asked. */
    fun offer() { offered = true; Notices.asked(this, true); if (android.os.Build.VERSION.SDK_INT >= 33 && !mayRemind()) mayAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    private val mayAsk = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) Alarms.fresh(this) }
    /** Attendance by itself: on only once Android has allowed everything it needs. */
    var attending by mutableStateOf(false)
    private val mayLook = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { attend(true, 1) }
    private val mayAlways = registerForActivityResult(ActivityResultContracts.RequestPermission()) { attend(true, 2) }
    private val mayBlue = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { planned++ }
    fun attend(on: Boolean, asked: Int = 0) {
        if (on) {
            val first = Attend.FIRST.all { Attend.has(this, it) }
            if (!first && asked == 0) return mayLook.launch(Attend.FIRST.toTypedArray())
            if (first && !Attend.has(this, Attend.ALWAYS) && asked < 2) return mayAlways.launch(Attend.ALWAYS!!)
            if (!Attend.allowed(this)) { Toast.makeText(this, if (first) "Location has to be allowed all the time for this." else "Precise location and nearby devices have to be allowed for this.", Toast.LENGTH_LONG).show()
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }; return }
            if (!Attend.blue(this)) runCatching { mayBlue.launch(Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
        }
        Attend.on(this, on); attending = on
    }
    /** The campus as it last looked, by day and by night: what the app opens on. */
    fun coverFile(day: Boolean) = java.io.File(filesDir, if (day) "cover_day.jpg" else "cover_night.jpg")
    /** A reminder was tapped: its screen opens as soon as the page can. */
    var asksFor by mutableStateOf<String?>(null)
    var fly by mutableStateOf<String?>(null)
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i.getStringExtra("open")?.takeIf { Regex("timetable|attendance|exams|news|bath|map/[a-z0-9]{2,12}").matches(it) }?.let { asksFor = it } }
    lateinit var web: WebView
    private lateinit var home: String

    fun js(call: String, then: (String) -> Unit = {}) = web.evaluateJavascript("window.PHONE&&PHONE.$call") { then(it ?: "") }
    /** While something native moves, the campus keeps its last picture, so the phone's graphics are all ours. */
    private val moving = mutableSetOf<String>()
    fun hold(who: String, on: Boolean) { val was = moving.isNotEmpty(); if (on) moving.add(who) else moving.remove(who); if (moving.isNotEmpty() != was) js("hold(${!was})") }
    /** Asks for a screen's words while it is still growing out of its tile. */
    fun peek(id: String?) { if (id != null) js("pane('$id')") { if (it.startsWith("{")) panes[id] = Pane(id, it) } }
    fun reload() { failed = false; web.loadUrl(home) }

    /** Android's own question about location, asked only when someone presses "Show where I am". */
    private var located: ((Boolean) -> Unit)? = null
    private val mayLocate = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> located?.invoke(r.values.any { it }); located = null }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        if (android.os.Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove() }   // ours starts from the same picture
        enableEdgeToEdge(SystemBarStyle.dark(AColor.TRANSPARENT), SystemBarStyle.dark(AColor.TRANSPARENT))
        home = (if (BuildConfig.TEST) intent.getStringExtra("page") else null) ?: Alarms.page(this)
        val host = Uri.parse(home).host; if (BuildConfig.TEST) Alarms.page(this, home); Notices.ready(this); offered = Notices.asked(this) || BuildConfig.SEM1; Alarms.plan(this); attending = Attend.on(this); Attend.plan(this); Alarms.watch(this); if (saved == null) onNewIntent(intent)
        if (BuildConfig.TEST) WebView.setWebContentsDebuggingEnabled(true)
        web = WebView(this).apply {
            setBackgroundColor(AColor.rgb(27, 26, 56))
            overScrollMode = WebView.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.textZoom = 100
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(Bridge(this@MainActivity), "ThirtyApp")
            webChromeClient = object : WebChromeClient() {   // without one, the page's "Are you sure?" boxes answer no by themselves
                override fun onGeolocationPermissionsShowPrompt(origin: String, answer: GeolocationPermissions.Callback) {
                    if (Uri.parse(origin).host != host) return answer.invoke(origin, false, false)
                    if (PLACE.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) answer.invoke(origin, true, false) else { located = { answer.invoke(origin, it, false) }; mayLocate.launch(PLACE) }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                    if (!r.isForMainFrame || r.url.host == host && r.url.path == Uri.parse(home).path) return false   // the site's other pages open in the browser: they know nothing of this app
                    if (r.url.scheme == "https" || r.url.scheme == "http") runCatching { startActivity(Intent(Intent.ACTION_VIEW, r.url)) }
                    return true
                }
                override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { recreate(); return true }   // short of memory: start again instead of closing
                /** A Wi-Fi sign-in page answering in our place, or a phone with the wrong date. */
                override fun onReceivedSslError(v: WebView, h: android.webkit.SslErrorHandler, e: android.net.http.SslError) { h.cancel(); if (e.url?.startsWith(home) == true) { failed = true; day = Day() } }
                override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) { failed = true; day = Day() } }
            }
            loadUrl(home)
        }
        Updater.tidy(this); Updater.watch(this); goUpdate = Updater.goes(this); lookForUpdate(this)
        setContent { App(this) }
    }

    /** The walking game takes the whole screen, sideways. */
    fun wide(on: Boolean) {
        requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (on) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); planned++; Alarms.plan(this); Alarms.watch(this); open = java.lang.ref.WeakReference(this); web.onResume(); moving.clear(); js("hold(false)") }
    override fun onStart() { super.onStart(); seen = true; Updater.notNow(this) }
    override fun onStop() { super.onStop(); seen = false; Updater.later(this) }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
    companion object { @Volatile var seen = false; private var open: java.lang.ref.WeakReference<MainActivity>? = null
        /** A class was looked at while the app may be open: the page takes the news. */
        fun tell() { open?.get()?.let { it.planned++; it.js("again()") } }
        /** An announcement came in while the app may be open. */
        fun news() { open?.get()?.let { a -> a.runOnUiThread { a.js("fresh()") } } } }
}
