package com.thirtyatrpr.app

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One class to come, in milliseconds. */
data class Coming(val start: Long, val end: Long, val title: String, val where: String, val id: String = "", val colour: Int = 0xFF1F62B8.toInt(), val view: String = "", val map: String = "", val exam: Boolean = false, val moved: String = "", val key: String = "", val marked: Boolean = false) {
    fun json(): JSONObject = JSONObject().put("s", start).put("e", end).put("title", title).put("where", where).put("i", id).put("c", String.format("#%06X", colour and 0xFFFFFF)).put("v", view).put("m", map).put("x", exam).put("was", moved)
}

/**
 * Reminders before class. The page works out the next two weeks (build/phone.js, plan) and they are kept here, so the phone needs no connection
 * to remind you. One alarm is set at a time: the next. Every few hours, when there is a connection, the page is asked again for changes.
 */
object Alarms {
    private const val CHANNEL = "classes"; private const val JOB = 30; private const val MIN = 60_000L
    private fun kept(c: Context) = c.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    private const val LEAD = 10   // minutes before a class
    /** After notifications were allowed: only what comes from now on. */
    fun fresh(c: Context) { kept(c).edit().putLong("done", System.currentTimeMillis()).apply(); plan(c); watch(c) }
    fun known(c: Context) = said(c)?.optBoolean("known") ?: false
    @Synchronized fun bathDone(c: Context) {
        c.getSystemService(NotificationManager::class.java).cancel(Notices.BATH)
        val o = said(c) ?: return
        if (o.remove("bath") != null) { kept(c).edit().putString("plan", o.toString()).commit(); plan(c) }
    }
    /** A new plan. What changed is told against the last one that knew the timetable. */
    @Synchronized fun save(c: Context, plan: String) {
        val new = runCatching { JSONObject(plan) }.getOrNull() ?: return; val knows = new.optBoolean("known") && new.has("days"); val old = if (knows) runCatching { JSONObject(kept(c).getString("base", null)!!) }.getOrNull() else null
        kept(c).edit().putString("plan", plan).apply { if (knows) putString("base", plan) }.commit(); if (knows) Post.join(c, new); if (old != null) runCatching { Notices.compare(c, old, new) }.onFailure { android.util.Log.w("Thirty", "changes", it) }; plan(c); Attend.plan(c)
    }
    fun page(c: Context, url: String?) = kept(c).edit().putString("page", url).apply()
    fun page(c: Context) = (if (BuildConfig.TEST) kept(c).getString("page", null) else null) ?: if (BuildConfig.SEM1) "$HOME?data=sem1" else HOME

    fun said(c: Context) = runCatching { JSONObject(kept(c).getString("plan", null)!!) }.getOrNull()
    fun one(o: JSONObject) = Coming(o.getLong("s"), o.getLong("e"), o.getString("title"), o.getString("where"), o.optString("i"), runCatching { android.graphics.Color.parseColor(o.getString("c")) }.getOrDefault(0xFF1F62B8.toInt()), o.optString("v"), o.optString("m"), o.optBoolean("x"), o.optString("was"), o.optString("k"), o.optInt("y") == 1)
    fun of(plan: JSONObject) = plan.list("all").map(::one).sortedBy { it.start }
    fun coming(c: Context) = said(c)?.let(::of).orEmpty()
    /** The next reminder, for the settings. */
    fun next(c: Context): Coming? { val l = LEAD * MIN; val now = System.currentTimeMillis(); return if (!Notices.on(c)) null else coming(c).firstOrNull { it.start - l > now } }

    private fun ring(c: Context) = PendingIntent.getBroadcast(c, 1, Intent(c, Bell::class.java).setAction(Bell.RING), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    /** Sets the phone's alarm for the next reminder, in place of the one before. */
    fun plan(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java); am.cancel(ring(c)); val now = System.currentTimeMillis(); val at = due(c).filter { it.at > now }.minOfOrNull { it.at } ?: return
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring(c)) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring(c))
    }

    /** Everything to be said, each with its time: the classes, and what Notices has. */
    private fun due(c: Context): List<Due> {
        val l = LEAD * MIN; val all = coming(c); val out = ArrayList(Notices.due(c)); if (Notices.on(c)) all.forEach { x -> out += Due(x.start - l, x.start + MIN) { tell(it, x) }; out += Due(x.start, x.start + 10 * MIN) { begun(it, x) } }
        if (Notices.on(c)) said(c)?.optJSONObject("bath")?.let { b ->
            out += Due(b.getLong("t"), b.getLong("until")) { Notices.bath(it, b) }
        }
        if (Attend.on(c)) all.filter { it.key.isNotEmpty() }.forEach { x -> out += Due(x.end + MIN / 2, x.end + 120 * MIN) { if (Attend.there(it, x.key)) Notices.thanks(it, x) else if (!x.marked) Notices.ask(it, x) } }
        return out
    }
    /** Says what is due and not yet said, and sets the next alarm. */
    @Synchronized fun ringNow(c: Context) {
        val now = System.currentTimeMillis(); val done = kept(c).getLong("done", now)
        due(c).filter { it.at in (done + 1)..now && it.until > now }.sortedBy { it.at }.forEach { d -> runCatching { d.say(c) }.onFailure { android.util.Log.w("Thirty", "notification", it) } }; kept(c).edit().putLong("done", now).apply(); plan(c)
    }
    private fun id(x: Coming) = (x.start / MIN).toInt() + x.title.hashCode()
    private fun card(c: Context, x: Coming, words: String, tag: String, stamp: String, count: Long = 0): Notification.Builder {
        val now = System.currentTimeMillis(); val checked = said(c)?.optLong("at") ?: 0L; val old = now - checked > 6 * 60 * MIN
        val more = if (x.moved.isNotBlank()) "Moved from ${x.moved}" else if (old) "Checked for changes " + Instant.ofEpochMilli(checked).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", Locale.UK)) + ", " + Notices.hour(checked) else ""
        val line = "${Notices.hour(x.start)} to ${Notices.hour(x.end)}"
        return Notices.build(c, CHANNEL, Notices.code(x), words, "timetable", x, Sign(tag, Notices.code(x), line, "wave", Notices.place(c, x), x.colour, stamp, to = Notices.room(x.where), more = more, icon = Notices.icon(c, "timetable")), count = count).setCategory(Notification.CATEGORY_REMINDER).setTimeoutAfter((x.end - now).coerceAtLeast(MIN))
    }
    private fun tell(c: Context, x: Coming) {
        val b = card(c, x, Notices.hour(x.start) + if (x.where.isBlank()) "" else " in ${Notices.room(x.where)}", "Next class", "", x.start); with(Notices) { b.countTo(x.start) }; c.getSystemService(NotificationManager::class.java).notify(id(x), b.build())
    }
    /** The class has begun: a card that is still there stops counting and says so, without a sound. */
    private fun begun(c: Context, x: Coming) {
        val nm = c.getSystemService(NotificationManager::class.java); if (nm.activeNotifications.none { it.id == id(x) }) return
        nm.notify(id(x), card(c, x, listOf("Until ${Notices.hour(x.end)}", Notices.room(x.where)).filter { it.isNotBlank() }.joinToString(", "), "On now", "On now").setShowWhen(false).setOnlyAlertOnce(true).build())
    }
    /** Anything at all to look out for. */
    fun wanted(c: Context) = Notices.on(c)

    /** A branch rep just changed something that may be yours: look at once. */
    fun look(c: Context) {
        if (!wanted(c) && !Attend.on(c)) return
        c.getSystemService(JobScheduler::class.java).schedule(JobInfo.Builder(JOB + 1, ComponentName(c, Checker::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).apply { if (Build.VERSION.SDK_INT >= 31) setExpedited(true) else setOverrideDeadline(0) }.build())
    }
    /** Looks for changes to the timetable every three hours, while reminders or automatic attendance are on. */
    fun watch(c: Context) {
        val js = c.getSystemService(JobScheduler::class.java); if (!wanted(c) && !Attend.on(c)) return js.cancel(JOB)
        if (js.getPendingJob(JOB) == null) js.schedule(JobInfo.Builder(JOB, ComponentName(c, Checker::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(180 * MIN).setPersisted(true).build())
    }
}

/** The alarm itself, and everything that would lose it: a restart, an update of the app, a changed clock. */
class Bell : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == ANSWER) return Notices.answered(c.applicationContext, i.getStringExtra("k") ?: return, i.getStringExtra("v") ?: if (i.getBooleanExtra("yes", false)) "a" else "m"); if (i.action in listOf(RING, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) { Alarms.ringNow(c.applicationContext); Attend.plan(c.applicationContext); Alarms.watch(c.applicationContext); if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Updater.replaced(c.applicationContext); Updater.watch(c.applicationContext) } }
    companion object { const val RING = "com.thirtyatrpr.app.RING"; const val ANSWER = "com.thirtyatrpr.app.ANSWER" }
}

/** Opens the page unseen and without its campus, waits for the coming classes, and closes it. */
class Checker : JobService() {
    private var web: WebView? = null; private val main = Handler(Looper.getMainLooper())
    @SuppressLint("SetJavaScriptEnabled")
    override fun onStartJob(p: JobParameters): Boolean {
        if (!Alarms.wanted(this) && !Attend.on(this)) return false
        val end = Runnable { shut(); jobFinished(p, false) }
        val w = runCatching { WebView(applicationContext) }.getOrNull() ?: return false; web = w
        w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true; w.settings.allowFileAccess = false; w.settings.allowContentAccess = false
        w.addJavascriptInterface(object { @JavascriptInterface fun plan(json: String) { main.post { if (web != null) { Alarms.save(applicationContext, json); main.removeCallbacksAndMessages(null); main.post(end) } } }; @JavascriptInterface fun state(json: String) {}; @JavascriptInterface fun screens() = "timetable"; @JavascriptInterface fun picture(k: String, url: String) {} }, "ThirtyApp")
        val page = Alarms.page(this); w.loadUrl(page + (if ('?' in page) "&" else "?") + "plan"); main.postDelayed(end, 45_000); return true
    }
    private fun shut() { main.removeCallbacksAndMessages(null); web?.destroy(); web = null }
    override fun onStopJob(p: JobParameters): Boolean { shut(); return true }
}
