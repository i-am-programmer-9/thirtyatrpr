@file:OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.thirtyatrpr.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.foundation.horizontalScroll

/* ================= mess ================= */
private val MEAL = mapOf("Breakfast" to Color(0xFFD9650B), "Lunch" to Color(0xFF1F8F3A), "Dinner" to Color(0xFF6D4AE0))

@Composable fun Mess(act: MainActivity, day: Day, link: NestedScrollConnection, box: ColumnScope, calendar: () -> Unit) = with(box) {
    val p = act.panes["mess"]; val look = LocalLook.current; var menu by remember { mutableStateOf<JSONObject?>(null) }; val set = remember { Picked() }
    menu?.let { m -> Over(act, true) { Window({ menu = null }) { Menu(act, m) { act.js("show('${m.getString("id")}')"); menu = null } } } }
    Column(Modifier.weight(1f).nestedScroll(link)) {
        Column(Modifier.padding(14.dp, 14.dp, 14.dp, 0.dp)) { DayBar(act, day, 1, calendar) }
        if (p != null) Turning(act, p.d.getString("iso"), p, Modifier.weight(1f)) { q ->
            val d = q.d
            Rows(act, Modifier) {
                if (d.getString("text").isNotEmpty()) item { Plain(d.getString("text"), 13.sp, look.soft, modifier = Modifier.padding(bottom = 12.dp)) }
                itemsIndexed(d.list("meals")) { i, m -> Drop(i) { Meal(act, day, m) } }
                if (day.me.isNotEmpty()) item { Spacer(Modifier.height(6.dp)); Setting("Show meals in my timetable", "Fits 30 min to eat and 15 to wind down between your classes") { Flip(d.getBoolean("shown"), "Show meals in my timetable") { act.js("tap({flip:'mess'})") } } }
                val eats = d.list("eats"); if (eats.isNotEmpty()) { item { Heading("Eat around campus") }; eats.forEachIndexed { i, x -> item(key = "eat" + x.getString("id")) { Drop(i) { Spot(act, x) { if (x.isNull("menu")) act.js("show('${x.getString("id")}')") else menu = x } } } } }
                d.optJSONObject("times")?.let { h -> item(key = "times") { Heading("Set the timings"); Plain("Only the team sees this. Each place shows its times on its card once you add them.", 13.5.sp, look.soft) }; places(act, h.list("all"), h.getInt("t"), h.getString("say"), h.getBoolean("busy"), set) }
            }
        }
    }
}

/** What a place sells, typed from its board. With sizes, one column for each. */
@Composable private fun Menu(act: MainActivity, x: JSONObject, map: () -> Unit) {
    val look = LocalLook.current; val m = x.getJSONObject("menu")
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(rememberNotch(5.dp))) { Face(act, x) }
    Pixel(x.getString("name"), 28.sp); Plain(m.getString("say"), 13.sp, look.soft, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
        m.list("groups").forEach { g -> val sizes = g.optJSONArray("sizes"); val rows = g.getJSONArray("items")
            item { Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) { Pixel(g.getString("name"), 23.sp, modifier = Modifier.weight(1f)); if (sizes != null) repeat(sizes.length()) { i -> Plain(sizes.getString(i), 11.sp, look.soft, modifier = Modifier.width(48.dp), align = TextAlign.End) } } }
            items(rows.length()) { r -> val row = rows.getJSONArray(r)
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Plain(row.getString(0), 14.5.sp, weight = 600, modifier = Modifier.weight(1f))
                    for (i in 1 until row.length()) if (row.isNull(i)) Plain("Ask there", 13.sp, look.soft) else Box(if (sizes != null) Modifier.width(48.dp) else Modifier, Alignment.CenterEnd) { Pixel("\u20b9" + row.getInt(i), 19.sp, maxLines = 1) } } }
        }
    }
    Spacer(Modifier.height(14.dp)); BlockButton("Show on the map", size = 18.sp, onClick = map)
}
/** A place to eat, the full width: its picture as it is now, and the colour of its own sign. */
@Composable private fun Spot(act: MainActivity, x: JSONObject, click: () -> Unit) {
    val has = !x.isNull("menu"); val name = x.getString("name")
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).press(label = if (has) "See the menu of $name" else "Show $name on the map", onClick = click).clip(rememberNotch(6.dp)).background(Color(android.graphics.Color.parseColor(x.getString("c"))))) {
        Face(act, x)
        Column(Modifier.fillMaxWidth().lit(Color(0x38FFFFFF), Color(0x33000000), 4.dp, 6.dp).padding(16.dp, 14.dp, 16.dp, 20.dp)) {
            Pixel(name, 32.sp, Color.White); Plain(x.getString("say"), 14.5.sp, Color.White, 600, Modifier.padding(top = 3.dp)); x.optJSONObject("hours")?.let { h -> Pixel(h.getString("say"), 21.sp, Color.White, Modifier.padding(top = 7.dp)); Plain(h.getString("all"), 14.5.sp, Color.White) }; Spacer(Modifier.height(11.dp))
            Tag(if (has) "See the menu" else "Show on the map", if (has) Gold else Deep, if (has) Deep else Color.White)
        }
    }
}
@Composable private fun Face(act: MainActivity, x: JSONObject) = Box(Modifier.fillMaxWidth().aspectRatio(16f / 9).background(Color(0xFF3A3A7A))) { act.pictures[x.getString("pic")]?.let { p -> Fade { a -> androidx.compose.foundation.Image(p, null, Modifier.fillMaxSize().graphicsLayer { alpha = a }, contentScale = androidx.compose.ui.layout.ContentScale.Crop) } } }
/** A place on campus: its picture as it is now, its name, and what a tap does. */
@Composable fun PlaceCard(act: MainActivity, pic: String, name: String, say: String, label: String, modifier: Modifier, click: () -> Unit) { val look = LocalLook.current
    Column(modifier.press(label = label, onClick = click).clip(rememberNotch(5.dp)).background(look.well2).lit(Color.Transparent, Color(0x22000000), 0.dp, 4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).background(if (look.dark) Color(0xFF3A3A7A) else Color(0xFF9FD0F2))) { act.pictures[pic]?.let { p -> Fade { a -> androidx.compose.foundation.Image(p, null, Modifier.fillMaxSize().graphicsLayer { alpha = a }, contentScale = androidx.compose.ui.layout.ContentScale.Crop) } } }
        Pixel(name, 20.sp, modifier = Modifier.padding(11.dp, 8.dp, 11.dp, 0.dp), maxLines = 1); Plain(say, 12.5.sp, look.soft, modifier = Modifier.padding(11.dp, 1.dp, 11.dp, 11.dp), maxLines = 1)
    }
}
@Composable private fun Meal(act: MainActivity, day: Day, m: JSONObject) {
    val look = LocalLook.current; val name = m.getString("name"); val s = m.getInt("s"); val e = m.getInt("e"); val st = m.getString("st"); val c = MEAL[name] ?: Color(0xFFD9650B); val food = m.words("food")
    val face = if (st == "past") faded(c) else c
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(rememberNotch(5.dp)).background(look.well2)) {
        Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(face)) {
            if (st != "past") Side(act.pictures[m.getString("pic")], .56f, 5.dp)
            Column(Modifier.fillMaxWidth(.66f).heightIn(min = if (st == "past") 0.dp else 104.dp).padding(14.dp, 12.dp, 8.dp, 15.dp)) {
                Pixel(name, 28.sp, Color.White); Plain(time(s) + " to " + time(e), 14.sp, Color.White, 600)
                if (st == "on" || st == "next") { Spacer(Modifier.height(8.dp)); Tag(if (st == "on") "Open, ${long(e - day.t)} left" else "In ${long(s - day.t)}", if (st == "on") Gold else Color(0xCC14132E), if (st == "on") Deep else Color.White) }
            }
            Box(Modifier.matchParentSize().lit(Color(0x55FFFFFF), Color(0x44000000), 4.dp, 5.dp))
        }
        if (food.isNotEmpty()) FlowRow(Modifier.padding(12.dp, 12.dp, 12.dp, 14.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) { food.forEach { Box(Modifier.clip(rememberNotch(3.dp)).background(look.well).padding(9.dp, 5.dp)) { Plain(it, 13.5.sp, weight = 600) } } }
    }
}

/* ================= exams ================= */
@Composable fun Exams(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["exams"]?.d; val look = LocalLook.current
    SheetList(act, link) {
        if (d == null) return@SheetList
        val up = d.list("up"); val past = d.list("past"); val dates = d.list("dates").map { it.leaf() }
        if (up.isNotEmpty()) itemsIndexed(up) { i, x -> Drop(i) { Exam(act, x, i == 0) } }
        else {
            item { Drop(0) { Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(rememberNotch(5.dp)).background(look.well2).padding(16.dp)) { Pixel(if (dates.isEmpty()) "Nothing scheduled yet" else "No datesheet yet", 27.sp); if (dates.isNotEmpty()) Plain("Your halls and seats show here once it's out. These are the exam weeks.", color = look.soft, modifier = Modifier.padding(top = 4.dp)) } } }
            val soon = dates.indexOfFirst { it.inDays >= 0 }; itemsIndexed(dates) { i, x -> Drop(i + 1) { LeafRow(x, i == soon) } }
        }
        if (past.isNotEmpty()) { item { Heading("Done") }; itemsIndexed(past) { _, x -> Done(x) } }
    }
}
private fun hours(x: JSONObject): String { val s = x.getInt("s"); val e = x.getInt("e"); return if (s < 0) "" else if (e < 0) time(s) else time(s) + " to " + time(e) }
private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.UK)

@Composable private fun Exam(act: MainActivity, x: JSONObject, first: Boolean) {
    val look = LocalLook.current; val date = LocalDate.parse(x.getString("iso")); val away = x.getInt("in"); val on = first && away <= 14
    Row(Modifier.fillMaxWidth().padding(bottom = 11.dp), Arrangement.spacedBy(10.dp)) {
        Column(Modifier.width(52.dp).clip(rememberNotch(4.dp)).background(look.well).lit(Color.Transparent, Color(0x22000000), 0.dp, 4.dp).padding(bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().background(Color(0xFFBE2E20)).padding(2.dp), Alignment.Center) { Plain(date.format(DateTimeFormatter.ofPattern("MMM", Locale.UK)), 11.5.sp, Color.White, 700) }; Pixel(date.dayOfMonth.toString(), 26.sp); Plain(date.format(DateTimeFormatter.ofPattern("EEE", Locale.UK)), 12.sp, look.soft)
        }
        Box(Modifier.weight(1f).clip(rememberNotch(5.dp)).background(vivid(hex(x.getString("c")))).heightIn(min = 96.dp)) {
            Side(act.pictures[x.getString("pic")], .42f)
            Column(Modifier.fillMaxWidth(if (x.getString("pic").isEmpty()) 1f else .61f).padding(13.dp, 11.dp, 8.dp, 15.dp)) {
                Pixel(x.getString("title"), 22.sp, Color.White); if (hours(x).isNotEmpty()) Plain(hours(x), 13.sp, Color.White, 600)
                Spacer(Modifier.height(7.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (x.getString("where").isNotEmpty()) Box(Modifier.clip(rememberNotch(3.dp)).background(Color(0xCC14132E)).padding(9.dp, 3.dp, 9.dp, 4.dp)) { Plain(x.getString("where"), 13.sp, Color.White, 700) }
                    Tag(when (away) { 0 -> "Today"; 1 -> "Tomorrow"; else -> "In $away days" }, if (on) Gold else Color(0x33FFFFFF), if (on) Deep else Color.White)
                }
                if (x.getString("note").isNotEmpty()) Plain(x.getString("note"), 13.sp, Color.White, modifier = Modifier.padding(top = 7.dp))
            }
            Box(Modifier.matchParentSize().lit(Color(0x55FFFFFF), Color(0x55000000), 4.dp, 5.dp, Color(0x22FFFFFF)))
        }
    }
}
@Composable private fun Done(x: JSONObject) {
    val look = LocalLook.current
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(rememberNotch(4.dp)).background(look.well2).padding(12.dp, 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Pixel(LocalDate.parse(x.getString("iso")).format(SHORT), 19.sp, look.soft, Modifier.width(54.dp), 1); Column(Modifier.weight(1f)) { Plain(x.getString("title"), 14.sp, weight = 700); val w = listOf(hours(x), x.getString("where")).filter { it.isNotEmpty() }.joinToString(", "); if (w.isNotEmpty()) Plain(w, 13.sp, look.soft) }
    }
}

/* ================= attendance ================= */
private val HERE = Color(0xFF2F9A44); private val GONE = Color(0xFFD13220); private val OFF = Color(0xFF6B6A8C)
/** The switch for marking by itself, and what it is about to do before Android asks. */
@Composable fun AutoMark(act: MainActivity) {
    var ask by remember { mutableStateOf(false) }; val look = LocalLook.current; val no = remember(act.attending, act.planned) { if (act.attending) Attend.trouble(act) else null }
    Setting("Mark it by itself", no ?: if (act.attending) "On. Your phone looks three times in each class" else "By your location and your classmates' phones") { Flip(act.attending, "Mark attendance by itself") { if (act.attending) act.attend(false) else if (Attend.allowed(act)) act.attend(true) else ask = true } }
    Over(act, ask) { Window({ ask = false }) {
        Pixel("Attendance by itself", 28.sp)
        listOf("Three times in each class, for a minute, your phone checks two things: whether you are at the class's building, and which classmates' phones with this app are around you over Bluetooth.",
            "A phone that can't find its own location is vouched for by the ones near it.", "Your location stays on this phone. Classmates' phones only learn that someone in the same class is near, not who.",
            "It never marks you absent. If you seem to be elsewhere, it asks you.").forEach { Plain(it, color = look.soft, modifier = Modifier.padding(top = 8.dp)) }
        Plain("Android will now ask for your precise location and nearby devices, and then for location again: choose \u201cAllow all the time\u201d, or it can't check while the app is closed.", weight = 600, modifier = Modifier.padding(top = 12.dp, bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Continue") { ask = false; act.attend(true) }; BlockButton("Not now", fill = look.trayFrame) { ask = false } } } }
}
private fun colorOf(v: String) = when (v) { "a" -> HERE; "m" -> GONE; else -> OFF }

@Composable fun Attendance(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["attendance"]?.d; val look = LocalLook.current
    SheetList(act, link) {
        if (d == null) return@SheetList
        item(key = "auto") { AutoMark(act) }
        if (d.has("text")) { item { Column(Modifier.fillMaxWidth().clip(rememberNotch(5.dp)).background(look.well2).padding(16.dp)) { Pixel("Not yet", 27.sp); Plain(d.getString("text"), color = look.soft, modifier = Modifier.padding(top = 4.dp)) } }; return@SheetList }
        item(key = "month") { Month(act, d) }
        item(key = "long") { Row(Modifier.padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) { Pixel(d.getString("long"), 24.sp, modifier = Modifier.weight(1f)); if (d.list("day").any { !it.optBoolean("ahead") && it.getString("v") != "a" }) BlockButton("All attended", size = 18.sp) { act.js("tap({act:'allday'})") } } }
        val l = d.list("day"); if (l.isEmpty()) item { Plain("No classes on this day.", color = look.soft) }
        itemsIndexed(l, key = { i, _ -> l.own(i) { it.getString("k") } }) { i, x -> Drop(i) { Mark(act, x) } }
        val n = d.getInt("unmarked")
        if (d.getBoolean("undo")) item(key = "undo") { Spacer(Modifier.height(6.dp)); BlockButton("Undo", fill = look.trayFrame) { act.js("tap({act:'undo'})") } }
        else if (n > 0) item(key = "past") { Spacer(Modifier.height(6.dp)); BlockButton(if (n == 1) "Mark the last one attended" else "Mark all $n unmarked as attended") { act.js("tap({act:'allpast'})") } }
        item { Heading("Courses") }
        val courses = d.list("courses"); itemsIndexed(courses, key = { i, _ -> courses.own(i) { it.getString("name") } }) { _, x -> Course(x) }
        item { Plain("75% of each course's classes, with lectures, tutorials and labs counted together, comes from the last handbook. The new one may change it, so check it once it's out. Your phone can mark the ones held in a building it knows; the rest are yours to mark. Classes you haven't marked count as attended when working out how many you can miss. ${d.optString("sync")} The course coordinator's record is the one that counts.", 13.sp, look.soft, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable private fun Month(act: MainActivity, d: JSONObject) {
    val look = LocalLook.current; val m = YearMonth.parse(d.getString("month")); val days = d.words("days"); val cur = d.getString("iso"); val lead = m.atDay(1).dayOfWeek.value - 1
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalLook provides look.copy(headBtn = look.well, headInk = look.ink)) {
                @Composable fun step(s: String, l: String, ok: Boolean, by: Int) = Box(Modifier.graphicsLayer { alpha = if (ok) 1f else .3f }) { Step(s, l) { if (ok) act.js("tap({month:$by})") } }
                step("\u2039", "Previous month", d.getString("month") > d.getString("first"), -1)
                Box(Modifier.weight(1f), Alignment.Center) { Pixel(m.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)), 23.sp) }
                step("\u203a", "Next month", d.getString("month") < d.getString("last"), 1)
            }
        }
        Spacer(Modifier.height(10.dp)); Row(Modifier.fillMaxWidth()) { "MTWTFSS".forEach { Plain(it.toString(), 12.sp, look.soft, 600, Modifier.weight(1f), align = TextAlign.Center) } }; Spacer(Modifier.height(5.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until (lead + days.size + 6) / 7) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - lead; val l = days.getOrNull(n)
                    if (l == null) Spacer(Modifier.weight(1f)) else {
                        val iso = m.atDay(n + 1).toString(); val on = iso == cur; val any = l.isNotEmpty(); val today = iso == d.getString("today")
                        val tap = if (any) Modifier.press(label = iso) { act.js("tap({att:'$iso'})") } else Modifier
                        Column(Modifier.weight(1f).then(tap).clip(rememberNotch(3.dp)).background(if (on) Gold else if (any) look.well else look.well2).height(43.dp).padding(top = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Pixel((n + 1).toString(), 19.sp, if (on) Deep else if (today) look.rose else if (any) look.ink else look.soft.copy(alpha = .55f))
                            Spacer(Modifier.height(1.dp)); l.toList().chunked(4).take(2).forEach { q -> Row(Modifier.padding(bottom = 2.dp), Arrangement.spacedBy(2.dp)) { q.forEach { Box(Modifier.size(6.dp).background(if (it == '-') (if (on) Color(0x661C1B3A) else look.soft.copy(alpha = .5f)) else colorOf(it.toString()))) } } }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Mark(act: MainActivity, x: JSONObject) {
    val look = LocalLook.current; val k = x.getString("k"); val c = hex(x.getString("c"))
    Column(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(rememberNotch(5.dp)).background(look.well2).drawBehind { drawRect(deepen(c, .8f), size = Size(6.dp.toPx(), size.height)) }.padding(18.dp, 11.dp, 12.dp, 13.dp)) {
        Pixel(x.getString("title"), 21.sp); x.optString("course").let { if (it.isNotEmpty()) Plain(it, 13.sp, weight = 600) }; Plain(listOf(time(x.getInt("s")), x.getString("where")).filter { it.isNotEmpty() }.joinToString(", "), 13.sp, look.soft); x.optString("by").let { if (it.isNotEmpty()) Plain(it, 13.sp, if (x.getString("v").isEmpty()) look.rose else look.soft, 600) }; Spacer(Modifier.height(9.dp))
        if (x.optBoolean("ahead")) return@Column
        Choice(listOf("a" to "Attended", "m" to "Missed", "x" to "Not held"), x.getString("v"), Modifier.fillMaxWidth(), ::colorOf) { act.js("tap({v:'$it'},${JSONObject.quote(k)})") }
    }
}

/** Attended, missed, and what is left, with a post at three quarters. */
@Composable private fun Course(x: JSONObject) {
    val look = LocalLook.current; val a = x.getInt("a"); val m = x.getInt("m"); val un = x.getInt("un"); val all = x.getInt("total").coerceAtLeast(1); val ahead = x.getInt("ahead"); val ok = x.getBoolean("ok")
    val here by animateFloatAsState(a / all.toFloat(), spring(.8f, 300f), label = "here"); val gone by animateFloatAsState(m / all.toFloat(), spring(.8f, 300f), label = "gone"); val c = deepen(hex(x.getString("c")), .8f)
    Column(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(rememberNotch(5.dp)).background(look.well2).padding(14.dp, 11.dp, 14.dp, 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(62.dp).clip(rememberNotch(4.dp)).background(c).lit().padding(4.dp, 9.dp, 4.dp, 13.dp), Alignment.Center) { Pixel(if (a + m == 0) "\u2013" else "${a * 100 / (a + m)}%", 24.sp, Color.White, maxLines = 1) }
            Column(Modifier.weight(1f)) { Pixel(x.getString("name"), 22.sp); x.optString("course").let { if (it.isNotEmpty()) Plain(it, 13.sp, look.soft) }; Plain(x.getString("say"), 14.sp, if (ok) (if (look.dark) Color(0xFF7FE096) else Color(0xFF1E7A33)) else look.rose, 700) }
        }
        Spacer(Modifier.height(11.dp)); Box(Modifier.fillMaxWidth().height(18.dp).drawBehind {
            val h = 12.dp.toPx(); val y = 3.dp.toPx(); drawRect(look.rail, Offset(0f, y), Size(size.width, h)); drawRect(HERE, Offset(0f, y), Size(size.width * here, h)); drawRect(GONE, Offset(size.width * (1 - gone), y), Size(size.width * gone, h)); drawRect(look.ink, Offset(size.width * .75f - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
        })
        val kinds = x.list("kinds"); Spacer(Modifier.height(5.dp)); if (kinds.size > 1) kinds.forEach { k -> Row(Modifier.fillMaxWidth()) { Plain(k.getString("name"), 13.sp, weight = 700, modifier = Modifier.width(78.dp)); Plain(k.getString("say"), 13.sp, look.soft, modifier = Modifier.weight(1f)) } } else Plain(listOfNotNull("$a attended", "$m missed", if (un > 0) "$un not marked" else null, if (ahead > 0) "$ahead to come" else null).joinToString(", "), 13.sp, look.soft)
    }
}

@Composable fun Bath(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["bath"]?.d; val look = LocalLook.current
    SheetList(act, link) {
        if (d == null) return@SheetList
        val n = d.getInt("n"); val taken = d.optBoolean("taken")
        item {
            Pixel(d.getString("head"), 27.sp)
            if (d.optString("note").isNotEmpty()) Plain(d.getString("note"), modifier = Modifier.padding(vertical = 8.dp))
        }
        item {
            if (n > 0) BlockButton(if (taken) "Bath taken · Undo" else "I took a bath") { act.js(if (taken) "bath('undo')" else "bath('log')") }
            if (d.list("rows").isNotEmpty()) { Heading("Coming days"); Plain(d.getString("later"), 13.sp, look.soft) }
        }
        d.list("rows").forEach { row -> item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                Plain(row.getString("day"), modifier = Modifier.weight(1f)); Plain(row.getString("say"), weight = 700, modifier = Modifier.weight(1.6f))
            }
        } }
        if (d.list("strip").isNotEmpty()) item { Heading(d.getString("hours")) }
        d.list("strip").chunked(5).forEach { group ->
            item { Row(Modifier.fillMaxWidth().padding(top = 5.dp), Arrangement.spacedBy(4.dp)) {
                group.forEach { x ->
                    val mark = x.getString("mark")
                    val fill = when { mark == "Bath" -> Color(0xFFFFD21F); mark == "Class" -> Color(0xFF6547A4); mark == "Meal" -> Color(0xFF187264); else -> Color(0xFF285A88) }
                    val ink = if (mark == "Bath") Deep else Color.White
                    Column(Modifier.weight(1f).clip(rememberNotch(3.dp)).background(fill).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Plain(x.getString("time"), 12.sp, ink); Pixel(x.getString("temp"), 19.sp, ink); Plain(mark, 12.sp, ink, 700)
                    }
                }
                repeat(5 - group.size) { Spacer(Modifier.weight(1f)) }
            } }
        }
        item {
            Heading(d.getString("frequency"))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                BlockButton("−", fill = if (n <= 1) look.trayFrame else look.btn) { if (n > 1) act.js("bath('less')") }
                Pixel(n.coerceAtLeast(1).toString(), 26.sp)
                BlockButton("+", fill = if (n >= 14) look.trayFrame else look.btn) { if (n < 14) act.js("bath('more')") }
            }
            if (n == 0) BlockButton("Set every day", Modifier.padding(top = 10.dp)) { act.js("bath('start')") }
        }
        if (d.words("history").isNotEmpty()) item { Heading("Recent baths"); d.words("history").forEach { Plain(it) } }
    }
}
