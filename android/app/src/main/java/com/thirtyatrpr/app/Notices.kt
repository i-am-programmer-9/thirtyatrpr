package com.thirtyatrpr.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MIN = 60_000L
private const val HOUR = 60 * MIN

/** Something to say at a time, unless it is already too late for it. */
class Due(val at: Long, val until: Long, val say: (Context) -> Unit)

/**
 * What the phone tells you besides the reminder before class: a changed room, time or class, what tomorrow looks like, and the exams coming up. It needs no switch in the app: Android has one for each kind.
 * Everything is worked out here from the plan the page left (Alarms), so it needs no connection. Nothing is said between 11 at night and 7 in the morning.
 */
object Notices {
    val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    private fun kept(c: Context) = c.getSharedPreferences("notices", Context.MODE_PRIVATE)
    /** On from the start, for as long as Android lets the app speak. Turning them off, all or one kind, happens in Android's own settings. */
    fun on(c: Context) = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    /** Every kind, listed in Android's settings before it is first used. */
    fun ready(c: Context) = CHANNEL.keys.forEach { channel(c, it) }
    fun asked(c: Context) = kept(c).getBoolean("prompted", false)
    fun asked(c: Context, yes: Boolean) = kept(c).edit().putBoolean("prompted", yes).apply()

    private fun at(t: Long) = Instant.ofEpochMilli(t).atZone(ZONE)
    private fun ms(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(ZONE).toInstant().toEpochMilli()
    fun hour(t: Long) = at(t).let { time(it.hour * 60 + it.minute) }
    private fun long(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))
    /** "today", "tomorrow", or the day and date. */
    private fun day(d: LocalDate, now: Long) = at(now).toLocalDate().let { if (d == it) "today" else if (d == it.plusDays(1)) "tomorrow" else long(d) }
    private fun many(n: Int, one: String, more: String) = if (n == 1) "1 $one" else "$n $more"
    private fun big(s: String) = s.replaceFirstChar { it.uppercase() }

    /* ---- what is due, and when ---- */
    const val BATH = 52
    fun bath(c: Context, b: JSONObject) {
        val now = at(System.currentTimeMillis()); val day = now.toLocalDate().toString()
        if (now.hour !in 7..22 || kept(c).getString("bath", "") == day) return
        val title = b.getString("h"); val text = b.getString("b")
        val sign = Sign(title, hour(b.getLong("t")), text, "wave", null, icon = icon(c, "bath"))
        val notice = build(c, "classes", title, text, "bath", null, sign).setTimeoutAfter((b.getLong("until") - System.currentTimeMillis()).coerceAtLeast(MIN))
        c.getSystemService(NotificationManager::class.java).notify(BATH, notice.build())
        kept(c).edit().putString("bath", day).apply()
    }
    fun due(c: Context): List<Due> {
        val o = Alarms.said(c) ?: return emptyList(); val out = ArrayList<Due>(); val l = Alarms.coming(c); val days = o.list("days")
        if (on(c)) days.forEach { d -> val x = LocalDate.parse(d.getString("d")); val eve = ms(x.minusDays(1), 21); val its = l.filter { at(it.start).toLocalDate() == x }
            if (its.isNotEmpty() || d.optBoolean("t") && x.dayOfWeek < DayOfWeek.SATURDAY) out += Due(eve, eve + 2 * HOUR) { tomorrow(it, its, d.optString("n")) } }
        if (on(c)) { val ex = l.filter { it.exam }; ex.forEachIndexed { i, x -> val d = at(x.start).toLocalDate()
            val first = i == 0 || at(ex[i - 1].start).toLocalDate() < d.minusDays(3)   // in an exam week only the first one is counted down to
            if (first) out += ms(d.minusDays(3), 18).let { t -> Due(t, t + 4 * HOUR) { exam(it, x, "In 3 days", "3 days", "cross", "In 3 days: ${x.title}", big(long(d)) + ", " + hour(x.start)) } }
            out += ms(d.minusDays(1), 18).let { t -> Due(t, t + 4 * HOUR) { exam(it, x, "Exam tomorrow", "1 day", "think", "Tomorrow: ${x.title}", listOf(hour(x.start), room(x.where)).filter { s -> s.isNotBlank() }.joinToString(", ")) } }
            out += maxOf(x.start - 2 * HOUR, ms(d, 7)).let { t -> Due(t, x.start) { exam(it, x, "Exam today", "Today", "thumb", "Today: ${x.title}", listOf(hour(x.start), room(x.where)).filter { s -> s.isNotBlank() }.joinToString(", "), true) } } } }
        kept(c).getLong("at", 0).let { t -> if (kept(c).contains("wait")) out += Due(t, t + 12 * HOUR) { release(it) } }
        return out
    }

    private fun tomorrow(c: Context, l: List<Coming>, note: String) {
        if (l.isEmpty()) return (if (note.isNotEmpty()) "$note. Sleep in." else "No classes. Sleep in.").let { post(c, "tomorrow", 21, "Nothing tomorrow", it, "timetable", Sign("Tomorrow", "Nothing at all", it, "sleep", null, icon = icon(c, "timetable"))) }
        val end = l.maxOf { it.end }; val first = l.first()
        post(c, "tomorrow", 21, "Tomorrow from ${hour(first.start)}", "${many(l.size, "class", "classes")}, done by ${hour(end)}",
            "timetable", Sign("Tomorrow", "${many(l.size, "class", "classes")}, done by ${hour(end)}", "", "wave", place(c, first), slots = l.map { Slot(hour(it.start), code(it), room(it.where), it.colour) }, icon = icon(c, "timetable")))
    }
    private fun exam(c: Context, x: Coming, tag: String, stamp: String, pose: String, title: String, text: String, count: Boolean = false) = post(c, "exams", ("exam" + x.id + x.start).hashCode(), title, text, "exams", Sign(tag, x.title, text, pose, place(c, x), x.colour, stamp, icon = icon(c, "exams")), x, if (count) x.start else 0)

    /* ---- what changed ---- */
    private class Change(val title: String, val text: String, val start: Long, val x: Coming, val tag: String, val line: String, val pose: String = "think", val from: String = "", val to: String = "", val head: String = code(x), val red: Boolean = false)
    /** The plan as it was against the plan as it is: only days both know, only classes still to come, and only for the same person. */
    fun compare(c: Context, old: JSONObject, new: JSONObject) {
        if (!on(c) || old.optString("me") != new.optString("me") || old.optString("el") != new.optString("el") || new.optString("me").isEmpty()) return
        val now = System.currentTimeMillis(); val was = old.list("days").map { it.getString("d") }; val know = was.toSet() intersect new.list("days").map { it.getString("d") }.toSet(); if (know.isEmpty()) return
        val notes = new.list("days").associate { it.getString("d") to it.optString("n") }
        fun of(o: JSONObject) = Alarms.of(o).filter { it.start > now && at(it.start).toLocalDate().toString() in know }
        val a = of(old).toMutableList(); val b = of(new).toMutableList(); val said = ArrayList<Pair<String, Change>>()   // the key puts the same change in several weeks together
        fun d(x: Coming) = at(x.start).toLocalDate()
        fun whenOf(x: Coming) = big(day(d(x), now)) + ", " + hour(x.start)
        fun inRoom(x: Coming) = if (x.where.isBlank()) "" else ", ${room(x.where)}"
        fun slot(x: Coming) = "${d(x).dayOfWeek}${hour(x.start)}"
        fun match(same: (Coming, Coming) -> Boolean, tell: (Coming, Coming) -> Unit) { a.toList().forEach { x -> b.firstOrNull { same(x, it) }?.let { y -> a.remove(x); b.remove(y); tell(x, y) } } }
        match({ x, y -> x.id == y.id && x.start == y.start && room(x.where) == room(y.where) }) { _, _ -> }
        match({ x, y -> x.id == y.id && x.start == y.start }) { x, y -> said += "r${x.id}${slot(x)}${y.where}" to Change(if (y.where.isBlank()) "${code(y)}: no room yet" else "${code(y)} is in ${room(y.where)}", whenOf(y) + (if (x.where.isBlank()) "." else ". It was in ${room(x.where)}."), y.start, y, "Room changed", whenOf(y), from = if (y.where.isBlank()) "" else room(x.where).ifBlank { "No room" }, to = room(y.where)) }
        val before = of(old).groupBy { d(it) }; val after = of(new).groupBy { d(it) }
        before.forEach { (x, l) -> if (l.size > 1 && x !in after) { a.removeAll(l); val n = notes[x.toString()].orEmpty(); said += "d$x" to Change("No classes ${if (at(now).toLocalDate().plusDays(1) >= x) day(x, now) else "on " + long(x)}", if (n.isEmpty()) "All ${l.size} are off your timetable." else "$n.", l.first().start, l.first(), "Day off", big(day(x, now)) + (if (n.isEmpty()) "" else ", $n"), "cheer", head = "No classes", red = true) } }
        match({ x, y -> x.id == y.id && d(x) == d(y) }) { x, y -> said += "t${x.id}${slot(x)}${slot(y)}" to Change("${code(y)} is at ${hour(y.start)}", big(day(d(y), now)) + inRoom(y) + ". It was at ${hour(x.start)}.", y.start, y, "New time", big(day(d(y), now)) + inRoom(y), from = hour(x.start), to = hour(y.start)) }
        match({ x, y -> x.id == y.id && kotlin.math.abs(d(x).toEpochDay() - d(y).toEpochDay()) < 7 }) { x, y -> said += "m${x.id}${slot(x)}${slot(y)}" to Change("${code(y)} moved to ${long(d(y))}", hour(y.start) + inRoom(y) + ". It was ${day(d(x), now)}, ${hour(x.start)}.", minOf(x.start, y.start), y, "New day", hour(y.start) + inRoom(y), from = long(d(x)), to = long(d(y))) }
        a.forEach { x -> said += "x${x.id}${slot(x)}" to Change("${code(x)} is cancelled", whenOf(x) + inRoom(x) + ".", x.start, x, "Cancelled", whenOf(x) + inRoom(x), "cheer", red = true) }
        b.forEach { y -> said += "n${y.id}${slot(y)}${y.where}" to Change("New: ${code(y)}", whenOf(y) + inRoom(y) + ".", y.start, y, "New class", whenOf(y) + inRoom(y), "shrug") }
        if (said.isEmpty()) return
        val l = said.groupBy({ it.first }, { it.second }).values.map { g -> val f = g.minBy { it.start }; if (g.size == 1) f else Change(f.title, f.text + " Same the week after.", f.start, f.x, f.tag, f.line, f.pose, f.from, f.to, f.head, f.red) }.sortedBy { it.start }
        val held = JSONArray(kept(c).getString("wait", null) ?: "[]"); l.forEach { held.put(JSONObject().put("title", it.title).put("text", it.text).put("s", it.start).put("x", it.x.json()).put("tag", it.tag).put("line", it.line).put("pose", it.pose).put("from", it.from).put("to", it.to).put("head", it.head).put("red", it.red)) }
        kept(c).edit().putString("wait", held.toString()).putLong("at", at(now).let { z -> if (z.hour >= 23) ms(z.toLocalDate().plusDays(1), 7) else if (z.hour < 7) ms(z.toLocalDate(), 7) else now }).commit()
        if (at(now).hour in 7..22) release(c)
    }
    /** Says the changes that were found; the ones found at night wait for the morning. It is always one notification: whatever was still unread in it is kept, and two or more become a list. */
    private fun release(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java); fun read(k: String) = JSONArray(kept(c).getString(k, null) ?: "[]").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val new = read("wait"); val l = (new + if (nm.activeNotifications.any { it.id == 40 }) read("shown") else emptyList()).filter { it.getLong("s") > System.currentTimeMillis() }.distinctBy { it.getString("title") + it.getLong("s") }.sortedBy { it.getLong("s") }
        kept(c).edit().remove("wait").putString("shown", JSONArray(l).toString()).commit(); if (new.isEmpty() || l.isEmpty()) return
        if (l.size == 1) return l.first().let { val x = Alarms.one(it.getJSONObject("x")); post(c, "changes", 40, it.getString("title"), it.getString("text"), "timetable", Sign(it.optString("tag"), it.optString("head", code(x)), it.optString("line"), it.optString("pose", "think"), place(c, x), if (it.optBoolean("red")) Sign.RED else x.colour, from = it.optString("from"), to = it.optString("to"), more = if (it.getString("text").endsWith("Same the week after.")) "Same the week after" else ""), x) }
        val rows = l.map { val x = Alarms.one(it.getJSONObject("x")); Slot(it.optString("head", code(x)), it.optString("to").ifEmpty { it.optString("tag") }, at(x.start).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)), if (it.optBoolean("red")) Sign.RED else x.colour) }
        post(c, "changes", 40, "${l.size} changes", rows.map { it.time }.distinct().joinToString(", "), "timetable", Sign("Your timetable", "${l.size} changes", "", "shrug", place(c, Alarms.one(l.first().getJSONObject("x"))), slots = rows, icon = icon(c, "timetable")))
    }

    /** The room without its floor. */
    fun room(s: String) = s.replace(Regex(" \\([^)]*\\)"), "").trim()
    /** "CS100 Lab", "MA103 Tutorial", or the title of anything without a code. */
    fun code(x: Coming) = Regex("^([A-Z]{2,3}\\d{3}[A-Z]?)(?:-(LAB|TUT))?").find(x.id)?.let { it.groupValues[1] + when (it.groupValues[2]) { "LAB" -> " Lab"; "TUT" -> " Tutorial"; else -> "" } } ?: x.title
    /** Someone announced something. The one on the sign is whoever says it, not you. */
    fun news(c: Context, id: String, head: String, body: String, by: String, to: String, face: Bitmap?) {
        val now = System.currentTimeMillis(); val scene = place(c, Coming(now, now, "", "", view = "sab")); val gold = 0xFFFFC21A.toInt()
        post(c, "news", id.hashCode(), head, if (body.isEmpty()) by else "$by: $body", "news", Sign(if (to == "all") "Announcement" else "Announcement for $to", head, "", "", scene, gold, more = by, icon = icon(c, "news"), face = face, words = body))
    }
    /** A class is over and the phone saw you there. Quiet, and only the latest one stays. */
    fun thanks(c: Context, x: Coming) = c.getSystemService(NotificationManager::class.java).notify(6, build(c, "attend", "Thanks for attending", "${code(x)}, ${hour(x.start)} to ${hour(x.end)}", "attendance", x, Sign("Thanks for attending", code(x), "${hour(x.start)} to ${hour(x.end)}", "thumb", place(c, x), Sign.GREEN)).setTimeoutAfter(3 * HOUR).build())

    /** The phone couldn't tell: it asks once, quietly, and leaves the class unmarked if nobody answers. */
    fun ask(c: Context, x: Coming) {
        val id = ("ask" + x.key).hashCode(); fun to(v: String) = PendingIntent.getBroadcast(c, id + "amx".indexOf(v) + 1, Intent(c, Bell::class.java).setAction(Bell.ANSWER).putExtra("k", x.key).putExtra("v", v), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(NotificationManager::class.java).notify(id, build(c, "attend", "Were you in ${code(x)}?", "${hour(x.start)} to ${hour(x.end)}" + (if (x.where.isBlank()) "" else ", ${room(x.where)}"), "attendance", x, Sign("Were you there?", code(x), "${hour(x.start)} to ${hour(x.end)}", "shrug", place(c, x), x.colour), to("a"), to("m"), to("x")).setTimeoutAfter(12 * HOUR).build())
    }
    /** a: attended, m: missed, x: not held, the same marks as in Attendance. */
    fun answered(c: Context, key: String, v: String) {
        val x = Alarms.coming(c).firstOrNull { it.key == key } ?: return; Attend.answer(c, x, v); c.getSystemService(NotificationManager::class.java).cancel(("ask" + key).hashCode()); if (v == "a") thanks(c, x); MainActivity.tell()
    }

    /* ---- how they look ---- */
    private val CHANNEL = mapOf("classes" to Triple("Class reminders", "A few minutes before each class", NotificationManager.IMPORTANCE_HIGH), "changes" to Triple("Changes", "A class moved, cancelled or added", NotificationManager.IMPORTANCE_HIGH),
        "tomorrow" to Triple("Tomorrow", "Your next day, at 9 in the evening", NotificationManager.IMPORTANCE_DEFAULT), "exams" to Triple("Exams", "Three days, one day and two hours before", NotificationManager.IMPORTANCE_HIGH),
        "news" to Triple("Announcements", "From your branch rep and THIRTY@RPR", NotificationManager.IMPORTANCE_HIGH),
        "updates" to Triple("App updates", "When a new version is ready", NotificationManager.IMPORTANCE_HIGH),
        "attend" to Triple("Attendance checks", "While the phone looks whether you are in class, and when it saw you there", NotificationManager.IMPORTANCE_LOW))
    private fun channel(c: Context, id: String) { val (n, d, i) = CHANNEL.getValue(id); c.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(id, n, i).apply { description = d }) }
    /** Everything the app says looks like this: our own sign, drawn by Poster. The plain words go with it for a watch, a car, and whoever has it read out. */
    fun build(c: Context, channel: String, title: String, text: String, open: String, x: Coming?, sign: Sign, yes: PendingIntent? = null, no: PendingIntent? = null, off: PendingIntent? = null, count: Long = 0): Notification.Builder {
        channel(c, channel)
        val b = Notification.Builder(c, channel).setSmallIcon(R.drawable.mark).setColor(0xFF1C1B3A.toInt()).setContentTitle(title).setContentText(text).setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true).setContentIntent(tap(c, open))
        runCatching {
            val w = c.resources.configuration.let { minOf(it.screenWidthDp, it.screenHeightDp) }.toFloat().coerceIn(320f, 460f); val words = "$title. $text"
            val small = RemoteViews(c.packageName, R.layout.note_small); val left = count - System.currentTimeMillis(); val short = count > 0 || sign.stamp.isNotEmpty()   // what the plate says needn't be said twice
            small.setImageViewBitmap(R.id.note, Poster.small(c, sign, if (short) sign.title else title, text, w - INSET_SMALL, if (count == 0L) 0f else if (left > HOUR) 72f else 54f)); small.setContentDescription(R.id.note, words)
            if (count > 0) { small.setViewVisibility(R.id.clock, View.VISIBLE); small.setChronometer(R.id.clock, android.os.SystemClock.elapsedRealtime() + left, null, true); small.setChronometerCountDown(R.id.clock, true); if (Poster.ink(sign.colour) != -1) { small.setInt(R.id.clock, "setBackgroundResource", R.drawable.plate_dark); small.setTextColor(R.id.clock, 0xFFFFD21F.toInt()) } }
            val big = RemoteViews(c.packageName, R.layout.note_big); big.setImageViewBitmap(R.id.note, Poster.big(c, sign, w - INSET_BIG)); big.setContentDescription(R.id.note, words + sign.slots.joinToString("") { " ${it.time} ${it.name} ${it.room}." })
            fun button(id: Int, words: String, col: Int, ink: Int, least: Float, go: PendingIntent) { big.setViewVisibility(R.id.row, View.VISIBLE); big.setViewVisibility(id, View.VISIBLE); big.setImageViewBitmap(id, Poster.button(c, words, col, ink, least)); big.setContentDescription(id, words); big.setOnClickPendingIntent(id, go) }
            if (yes != null && no != null) { button(R.id.go, "Yes", 0xFF6FBF45.toInt(), 0xFF1C1B3A.toInt(), 74f, yes); button(R.id.no, "No", 0xFFD13220.toInt(), -1, 74f, no) }
            if (off != null) button(R.id.off, "Not held", 0xFF3A3970.toInt(), -1, 74f, off)
            b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big).setCustomHeadsUpContentView(small)
        }.onFailure { android.util.Log.w("Thirty", "sign", it) }
        return b
    }
    private const val INSET_SMALL = 132f; private const val INSET_BIG = 90f
    private fun tap(c: Context, open: String) = PendingIntent.getActivity(c, open.hashCode(), Intent(c, MainActivity::class.java).setAction("open $open").putExtra("open", open), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun post(c: Context, channel: String, id: Int, title: String, text: String, open: String, sign: Sign, x: Coming? = null, count: Long = 0) {
        val b = build(c, channel, title, text, open, x, sign, count = count)
        if (count > 0) b.countTo(count).setTimeoutAfter((count + 30 * MIN - System.currentTimeMillis()).coerceAtLeast(MIN))
        c.getSystemService(NotificationManager::class.java).notify(id, b.build())
    }
    fun Notification.Builder.countTo(t: Long): Notification.Builder = setWhen(t).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)

    /* Our own pictures of the buildings classes are held in, by day and once it is dark. */
    private val DAY = mapOf("lhc" to R.drawable.at_day_lhc, "lhc1" to R.drawable.at_day_lhc1, "cse" to R.drawable.at_day_cse, "ee" to R.drawable.at_day_ee, "me" to R.drawable.at_day_me, "chem" to R.drawable.at_day_chem, "sab" to R.drawable.at_day_sab, "aud" to R.drawable.at_day_aud, "senate" to R.drawable.at_day_senate, "tink" to R.drawable.at_day_tink)
    private val EVE = mapOf("lhc" to R.drawable.at_eve_lhc, "lhc1" to R.drawable.at_eve_lhc1, "cse" to R.drawable.at_eve_cse, "ee" to R.drawable.at_eve_ee, "me" to R.drawable.at_eve_me, "chem" to R.drawable.at_eve_chem, "sab" to R.drawable.at_eve_sab, "aud" to R.drawable.at_eve_aud, "senate" to R.drawable.at_eve_senate, "tink" to R.drawable.at_eve_tink)
    fun place(c: Context, x: Coming): Bitmap? = (if (at(x.start).hour in 7..17) DAY else EVE)[x.view]?.let { BitmapFactory.decodeResource(c.resources, it) }
    /** One of the app's own icons, for what has no building. */
    fun icon(c: Context, id: String): Bitmap { val u = 16; val out = Bitmap.createBitmap(12 * u, 12 * u, Bitmap.Config.ARGB_8888); val k = Canvas(out); val p = Paint(); PixelIcons(c)[id].forEach { (x, y, col) -> p.color = col.toArgb(); k.drawRect((x * u).toFloat(), (y * u).toFloat(), ((x + 1) * u).toFloat(), ((y + 1) * u).toFloat(), p) }; return out }
}
