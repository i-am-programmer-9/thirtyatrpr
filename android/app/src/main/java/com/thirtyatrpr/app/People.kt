@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.focus.onFocusChanged

private fun told_(d: JSONObject) = d.getString("text").isEmpty()
/* ================= squads ================= */
@Composable fun Squads(act: MainActivity, day: Day, link: NestedScrollConnection, box: ColumnScope, calendar: () -> Unit) = with(box) {
    val d = act.panes["squads"]?.d; val look = LocalLook.current; var make by remember { mutableStateOf(false) }; var drop by remember { mutableStateOf(false) }; val cur = d?.optString("cur").orEmpty(); var edit by remember(cur) { mutableStateOf(false) }
    val people = d?.list("members").orEmpty(); val name = d?.list("list")?.firstOrNull { it.getString("id") == cur }?.getString("name").orEmpty(); val mine = d?.list("list")?.firstOrNull { it.getString("id") == cur }; val own = mine?.optBoolean("own", true) != false; val shared = mine?.optBoolean("shared") == true; val adding = own && (edit || people.size < 2); val list = rememberLazyListState(); val go = rememberCoroutineScope()
    // With the keyboard up, the search goes to the top so the names under it can be seen.
    fun lift() { go.launch { delay(320); list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "add" }?.let { list.animateScrollToItem(it.index) } } }
    SheetList(act, link, list) {
        if (d == null) return@SheetList
        if (cur.isEmpty()) { item { Column(Modifier.fillMaxWidth().clip(rememberNotch(5.dp)).background(look.well2).padding(16.dp)) { Pixel("Make a squad", 27.sp); Plain("A squad is a group of friends whose timetables you see together. Everyone you add has the squad too.", color = look.soft, modifier = Modifier.padding(top = 4.dp)); Spacer(Modifier.height(12.dp)); BlockButton("New squad") { make = true } } }; return@SheetList }
        item(key = "squads") {
            Row(verticalAlignment = Alignment.CenterVertically) { Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) {
                d.list("list").forEach { x -> val on = x.getString("id") == cur; Box(Modifier.press { act.js("tap({sq:${JSONObject.quote(x.getString("id"))}})") }.clip(rememberNotch(4.dp)).background(if (on) Color(0xFFF0559B) else look.well).lit(Color(0x44FFFFFF), Color(0x33000000), 3.dp, 4.dp).padding(13.dp, 8.dp, 13.dp, 12.dp)) { Pixel(x.getString("name") + "  " + x.getInt("n"), 20.sp, if (on) Deep else look.ink, maxLines = 1) } }
                Box(Modifier.press { make = true }.clip(rememberNotch(4.dp)).background(look.well2).padding(13.dp, 8.dp, 13.dp, 12.dp)) { Pixel("+ New", 20.sp, look.soft, maxLines = 1) }
            }
            if (people.size > 1) BlockButton(if (edit) "Done" else "Edit", Modifier.padding(start = 9.dp), if (edit) look.btn else look.trayFrame, size = 18.sp) { edit = !edit }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (adding) item(key = "add") { Adder(act, ::lift) }
        if (edit) { item(key = "mates") { Mates(act, people, own, if (shared) day.me else "") }; if (!own) item(key = "by") { Plain("Only ${mine?.optString("by")} can add or remove people.", 13.sp, look.soft, modifier = Modifier.padding(top = 10.dp)) } else if (!shared) item(key = "share") { Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(rememberNotch(5.dp)).background(look.well).padding(15.dp, 12.dp, 15.dp, 17.dp)) { Pixel("Only you see this squad", 24.sp); Plain("Share it, and everyone in it has it too.", modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)); BlockButton("Share with them", fill = Grass, ink = Deep, size = 18.sp) { edit = false; act.js("shareSquad()") } } }; item(key = "delete") { Spacer(Modifier.height(14.dp)); BlockButton(if (own) "Delete this squad" else "Leave this squad", fill = Color(0xFFC02414)) { drop = true } }; return@SheetList }
        item(key = "days") { DayBar(act, day, 1, calendar); Spacer(Modifier.height(10.dp)) }
        val told = d.getString("text")
        if (told.isNotEmpty()) item { Plain(told, color = look.soft, modifier = Modifier.padding(bottom = 12.dp)) }
        val free = d.optJSONArray("free").let { a -> (0 until (a?.length() ?: 0)).map { a!!.getJSONArray(it).let { w -> w.getInt(0) to w.getInt(1) } } }
        if (told.isEmpty() && people.isNotEmpty()) item(key = "board") { Board(act, day, people, if (people.size > 1) free else emptyList()) }
        d.words("notes").forEach { n -> item { Plain(n, 13.sp, look.soft, modifier = Modifier.padding(top = 10.dp)) } }
        if (people.size < 2) item(key = "delete") { Spacer(Modifier.height(14.dp)); BlockButton(if (own) "Delete this squad" else "Leave this squad", fill = Color(0xFFC02414)) { drop = true } }
    }
    Over(act, make) { NewSquad(act) { make = false } }
    Over(act, drop) { Window({ drop = false }) { Pixel((if (own) "Delete" else "Leave") + " $name?", 28.sp); Plain("${if (!own) "It goes from your devices. Everyone else keeps it." else if (shared) "It goes for everyone in it, and can't be undone." else "It goes from all your devices, and can't be undone."}", color = look.soft, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton(if (own) "Delete" else "Leave", fill = Color(0xFFC02414)) { drop = false; act.js("unsquad()") }; BlockButton(if (own) "Keep it" else "Stay", fill = look.trayFrame) { drop = false } } } }
}

@Composable fun Together(free: List<Pair<Int, Int>>) = Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(rememberNotch(5.dp)).background(Gold).lit(Color(0x66FFFFFF), Color(0x33000000), 4.dp, 5.dp).padding(15.dp, 12.dp, 15.dp, 16.dp)) {
    Pixel("Everyone free", 25.sp, Deep)
    if (free.isEmpty()) Plain("No common gap of 30 minutes or more between 8 AM and 9 PM", color = Deep) else FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) { free.forEach { (a, b) -> Box(Modifier.clip(rememberNotch(3.dp)).background(Deep).padding(9.dp, 4.dp, 9.dp, 5.dp)) { Plain(time(a) + " to " + time(b), 13.5.sp, Color.White, 700) } } }
}

/** The time on top with its slider, and under it everybody's day in the same scale. Finished classes are pale, the one on now has a border. */
@Composable private fun Board(act: MainActivity, day: Day, people: List<JSONObject>, free: List<Pair<Int, Int>>) {
    val look = LocalLook.current; val busy = remember(people) { people.map { p -> p.list("busy").map { Busy(it.getInt("s"), it.getInt("e"), hex(it.getString("c")), it.getString("title"), it.getString("where"), it.optString("code")) } } }
    val span = (day.to - day.from).toFloat(); val t = day.t; val line by animateFloatAsState(((t - day.from) / span).coerceIn(0f, 1f), tween(120), label = "line"); val off = busy.count { b -> b.none { t >= it.s && t < it.e } }
    Column(Modifier.fillMaxWidth().clip(rememberNotch(5.dp)).background(look.well2).padding(13.dp, 11.dp, 13.dp, 6.dp)) {
        Row(Modifier.heightIn(min = 38.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Pixel(if (day.live) "Right now" else time(t), 27.sp, maxLines = 1); Plain(if (people.size < 2) "" else if (off == people.size) "All free" else (if (off == 0) "None" else "$off") + " of ${people.size} free", 14.sp, look.soft, 700, Modifier.weight(1f), 1)
            if (!day.live && day.iso == day.today) BlockButton("Now", size = 17.sp) { act.js("now()") }
        }
        if (people.size > 1) {
            val on = free.firstOrNull { t >= it.first && it.second - t > 10 }; val next = free.firstOrNull { it.first > t }
            Box(Modifier.heightIn(min = 38.dp), Alignment.CenterStart) {
                if (on == null && next != null) Box(Modifier.press(label = "Go to that time") { act.js("time(${next.first})"); act.js("timed()") }.clip(rememberNotch(4.dp)).background(Gold).padding(11.dp, 6.dp, 11.dp, 8.dp)) { Plain("Everyone is free " + time(next.first) + " to " + time(next.second), 13.5.sp, Deep, 700, maxLines = 1) }
                else Plain(if (on != null) "Everyone is free till " + time(on.second) else if (free.isEmpty()) "No half hour today when everyone is free" else "No more time today when everyone is free", 14.sp, weight = 600)
            }
        }
        Track(act, day, free)
        BoxWithConstraints(Modifier.fillMaxWidth().height(19.dp)) { val w = maxWidth; for (h in listOf(9, 12, 15, 18, 21)) Plain(clock(h * 60).let { it.first.substringBefore(":") + " " + it.second }, 11.5.sp, look.soft, 600, Modifier.width(44.dp).offset(x = w * ((h * 60 - day.from) / span) - 22.dp), align = TextAlign.Center) }
        people.forEachIndexed { i, p ->
            val e = p.getString("e"); val now = busy[i].firstOrNull { t >= it.s && t < it.e }; val next = busy[i].filter { it.s > t }.minByOrNull { it.s }
            Row(Modifier.fillMaxWidth().press(sink = 1.dp, label = "Open their profile") { act.js("open('person/$e')") }.padding(top = 7.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Face(act, p.optString("face"), 34)
                Column(Modifier.weight(1f)) { Plain(p.getString("name"), 15.sp, weight = 700)
                    Plain(if (now != null) kindOf(now.title) + time(now.e) + if (now.where.isEmpty()) "" else ", " + now.where else if (next != null) "Till " + time(next.s) + ", then " + next.code else if (busy[i].isEmpty()) "Nothing all day" else "Nothing after this", 12.5.sp, look.soft) }
                if (now == null) Tag("Free", Color(0xFF23803A), Color.White) else Tag(now.code, deepen(now.c, .6f), Color.White)
            }
            Box(Modifier.padding(top = 5.dp, bottom = 7.dp).fillMaxWidth().height(14.dp).clip(rememberNotch(3.dp)).background(look.rail).drawBehind {
                fun x(m: Int) = ((m - day.from) / span).coerceIn(0f, 1f) * size.width
                busy[i].forEach { b -> val a = x(b.s) + 1f; val s = Size(x(b.e) - x(b.s) - 2f, size.height); drawRect(b.c.copy(alpha = if (t >= b.e) .32f else 1f), Offset(a, 0f), s)
                    if (t >= b.s && t < b.e) { val k = 3.dp.toPx(); drawRect(look.ink, Offset(a + k / 2, k / 2), Size(s.width - k, s.height - k), style = androidx.compose.ui.graphics.drawscope.Stroke(k)) } }
                drawRect(look.rose, Offset(line * size.width - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
            })
        }
    }
}
@Composable private fun Mates(act: MainActivity, people: List<JSONObject>, own: Boolean, maker: String) = Column(Modifier.fillMaxWidth().clip(rememberNotch(5.dp)).background(LocalLook.current.well2).padding(13.dp, 9.dp)) {
    people.forEach { p -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Face(act, p.optString("face"), 34); Plain(p.getString("name"), 15.sp, weight = 700, modifier = Modifier.weight(1f))
        if (own && p.getString("e") != maker) Box(Modifier.press(label = "Remove " + p.getString("name")) { act.js("tap({kick:'${p.getString("e")}'})") }.clip(rememberNotch(3.dp)).background(Color(0xFFC02414)).padding(11.dp, 3.dp, 11.dp, 6.dp)) { Pixel("Remove", 17.sp, Color.White) } } }
}
/** The tag beside a name says which course; the line says what kind of class and till when, so nothing has to be cut short. */
private fun kindOf(title: String) = if (Regex("\\b(exam|quiz)\\b", RegexOption.IGNORE_CASE).containsMatchIn(title)) "Exam till " else if (Regex("\\blab\\b", RegexOption.IGNORE_CASE).containsMatchIn(title)) "Lab till " else if (Regex("\\btut(orial)?\\b", RegexOption.IGNORE_CASE).containsMatchIn(title)) "Tutorial till " else "Till "
private class Busy(val s: Int, val e: Int, val c: Color, val title: String, val where: String, val code: String)

@Composable private fun Adder(act: MainActivity, lift: () -> Unit) {
    val look = LocalLook.current; var q by remember { mutableStateOf("") }; var found by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(q) { if (q.isBlank()) found = null else { delay(160); act.js("find(${JSONObject.quote(q)})") { s -> lift(); found = runCatching { val a = org.json.JSONArray(s); (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("e") to o.getString("name") } } }.getOrNull() } } }
    Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(6.dp)) {
        Field(q, "Add someone by name or entry number", Modifier.onFocusChanged { if (it.isFocused) { act.high++; lift() } }, one = true, plain = true) { q = it }
        found?.let { l -> if (l.isEmpty()) Plain("Nobody by that name.", 13.sp, look.soft); l.forEach { (e, n) -> Row(Modifier.fillMaxWidth().press { act.js("tap({add:'$e'})"); q = "" }.clip(rememberNotch(4.dp)).background(look.well).padding(13.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Plain(n, 15.sp, weight = 700); Plain(e, 13.sp, look.soft) }; Pixel("+", 26.sp) } } }
    }
}

@Composable fun Slot(act: MainActivity, x: JSONObject, seats: (Int) -> Unit = {}) {
    val look = LocalLook.current; val s = x.getInt("s")
    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp)) {
        Column(Modifier.width(52.dp).padding(top = 7.dp)) { if (s >= 0) { val (h, ap) = clock(s); Pixel(h, 22.sp); Plain(ap, 12.sp, look.soft) } else Plain("No time", 12.sp, look.soft) }
        Spacer(Modifier.width(6.dp)); Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
            x.list("rows").forEachIndexed { i, r -> val room = r.optString("room"); Column(Modifier.fillMaxWidth().then(if (room.isEmpty()) Modifier else Modifier.press(sink = 2.dp, label = "Open $room") { act.js("rooms(${JSONObject.quote(room)},'${act.day.iso}',${maxOf(s, 480)})") }).clip(rememberNotch(4.dp)).background(deepen(hex(r.getString("c")), if (look.dark) .5f else .6f)).lit(Color(0x44FFFFFF), Color(0x44000000), 3.dp, 4.dp).padding(12.dp, 8.dp, 12.dp, 12.dp)) { Pixel(r.getString("title"), 20.sp, Color.White); val who = listOf(r.getString("who"), r.optString("code")).filter { it.isNotEmpty() }.joinToString("  "); if (who.isNotEmpty()) Plain(who, 13.5.sp, Color.White, 700); val w = listOf(r.getString("where"), if (r.getInt("e") >= 0) "till " + time(r.getInt("e")) else "").filter { it.isNotEmpty() }.joinToString("  "); if (w.isNotEmpty()) Plain(w, 13.sp, Color.White)
                if (r.optString("moved").isNotEmpty()) Plain("Moved from " + r.getString("moved"), 13.sp, Color.White, 700); if (r.optBoolean("live")) Tag("Live change", modifier = Modifier.padding(top = 5.dp)); if (r.optInt("seats") > 0) { Spacer(Modifier.height(8.dp)); BlockButton("Halls and seats", size = 17.sp, fill = Deep) { seats(i) } } } }
            if (x.getString("free").isNotEmpty()) Plain("Free: " + x.getString("free"), 13.sp, look.soft, 600)
        }
    }
}

@Composable private fun NewSquad(act: MainActivity, close: () -> Unit) = Window(close) {
    var text by remember { mutableStateOf("") }; val focus = remember { FocusRequester() }; fun send() { if (text.isNotBlank()) { act.js("squad(${JSONObject.quote(text)})"); close() } }
    Pixel("New squad", 30.sp); Spacer(Modifier.height(12.dp)); Field(text, "Squad name", Modifier.takesFocus(focus, 200), true, ::send, plain = true) { text = it.take(30) }
    Spacer(Modifier.height(16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Create") { send() }; BlockButton("Cancel", fill = LocalLook.current.trayFrame, onClick = close) }
}

/* ================= settings ================= */
val GEAR = Tile("settings", "Settings", Color(0xFFC9D0E4), "")

@Composable fun Settings(act: MainActivity, day: Day, link: NestedScrollConnection, box: ColumnScope, login: () -> Unit) = with(box) {
    val d = act.panes["settings"]?.d; val look = LocalLook.current; var out by remember { mutableStateOf(false) }; var num by remember { mutableStateOf(false) }; var said by remember { mutableStateOf("") }; fun set(k: String, v: String) = act.js("set('$k',${JSONObject.quote(v)})")
    val list = rememberLazyListState()
    val focusElective = d?.optString("focus") == "elective"
    LaunchedEffect(focusElective, d != null) { if (focusElective && d != null && !(BuildConfig.SEM1 && day.me.isEmpty()) && d.words("electives").isNotEmpty()) list.animateScrollToItem(3) }
    SheetList(act, link, list) {
        if (d == null) return@SheetList
        if (BuildConfig.SEM1 && day.me.isEmpty()) item { Setting("Your entry number", "Log in to see your own schedule") { BlockButton("Log in", size = 18.sp, onClick = login) } }
        else {
            // You stand on the campus above this sheet, so a new name or skin shows there at once.
            item { var name by remember { mutableStateOf(d.getString("alias")) }; Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Box(Modifier.press(label = "Change your photo") { act.js("tap({act:'face'})") }) { Face(act, d.optString("face"), 78) }; Column(Modifier.weight(1f)) { Plain("What should we call you?", weight = 700, modifier = Modifier.padding(bottom = 7.dp)); Field(name, d.getString("first"), one = true, plain = true) { name = it.take(30); set("alias", name) } } }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp)) { BlockButton("Edit your character", Modifier.weight(1.5f), Grass, Deep, 18.sp) { act.js("tap({act:'skin'})") }; BlockButton("Your profile", Modifier.weight(1f), size = 18.sp) { act.js("open('person/${day.me}')") } } }
            item { Heading("Your corner of campus"); Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), Arrangement.spacedBy(10.dp)) { val h = d.getString("hostel"); val m = d.list("messes").firstOrNull { it.getString("id") == d.getString("mess") }
                PlaceCard(act, d.optString("hostelPic"), h.ifEmpty { "Choose a hostel" }, if (h.isEmpty()) "You haven't picked one" else "Your hostel", "Change your hostel", Modifier.weight(1f)) { act.js("tap({act:'hostel'})") }
                if (m != null) PlaceCard(act, d.optString("messPic"), m.getString("name"), "Your mess", "Change your mess", Modifier.weight(1f)) { act.js("tap({act:'mess'})") } } }
            item { Setting("Meals in my timetable", "30 min to eat and 15 to wind down, fitted between classes") { Flip(d.getBoolean("meals"), "Meals in my timetable") { act.js("tap({flip:'mess'})") } } }
            val picks = d.words("electives"); if (picks.isNotEmpty()) item {
                Heading("Your elective"); val mine = d.getString("elective"); Plain(if (mine.isEmpty()) "You choose it on AIMS. Once you have, tap it here so it shows in your days." else "You picked this. The college's list will replace it when it's out.", color = look.soft, modifier = Modifier.padding(bottom = 11.dp))
                d.list("electiveCards").forEach { x -> val c = x.getString("code"); val on = c == mine; val ink = if (on) Deep else Color.White
                    Column(Modifier.fillMaxWidth().padding(bottom = 11.dp).semantics { selected = on }.press(label = c + ", " + x.getString("title")) { set("elective", c) }.clip(rememberNotch(6.dp)).background(if (on) Gold else Color(android.graphics.Color.parseColor(x.getString("c")))).lit(Color(0x38FFFFFF), Color(0x33000000), 4.dp, 6.dp).padding(16.dp, 13.dp, 16.dp, 19.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Pixel(c, 29.sp, ink); if (on) Tag("Yours", Deep, Gold) }
                        Plain(x.getString("title"), 15.sp, ink, 700, Modifier.padding(top = 2.dp)); if (x.getString("who").isNotEmpty()) Plain(x.getString("who"), 13.5.sp, ink, 600, Modifier.padding(top = 2.dp)) } }
            }
            if (day.google.isNotEmpty()) { item { Heading("Your account"); val none = day.phone.none { it.isDigit() }; Setting("Phone number", if (none) "Optional. Anyone signed in with an IIT Ropar account could see it" else day.phone + ". Anyone signed in with an IIT Ropar account can see it") { BlockButton(if (none) "Add" else "Change", size = 18.sp) { num = true } } }
                item { Setting("Google account", "${day.google.lowercase()}@iitrpr.ac.in") {} } }
        }
        item { Heading("How it looks"); Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.spacedBy(9.dp)) { listOf("light" to "Light", "dark" to "Dark", "sun" to "With the sun").forEach { (k, n) -> Mood(k, n, d.getString("look") == k, Modifier.weight(1f)) { set("look", k) } } } }
        if (d.getString("gfx").isNotEmpty()) item { Setting("High graphics", d.getString("gfxNote"), true) { Choice(listOf("auto" to "If smooth", "on" to "Always", "off" to "Never"), d.getString("gfx"), Modifier.fillMaxWidth()) { set("gfx", it) } } }
        d.optJSONObject("night")?.let { n -> item { Heading("Your night"); Night(n) } }
        item { val m = d.getString("arrive").split(":").let { it[0].toInt() * 60 + it[1].toInt() }; fun go(v: Int) = set("arrive", "%02d:%02d".format(v / 60, v % 60))
            fun step(k: String, v: Double, to: Double, min: Double, max: Double): (() -> Unit)? { val n = v + to; return if (n < min || n > max) null else { { set(k, n.toString()) } } }
            Column(Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(7.dp)) {
                val w = d.getDouble("winddown"); Part(NIGHT[0], "Winding down", long(w.toInt()), step("winddown", w, -5.0, 0.0, 90.0), step("winddown", w, 5.0, 0.0, 90.0))
                val z = d.getDouble("sleep"); Part(NIGHT[1], "Asleep", long((z * 60).toInt()), step("sleepTarget", z, -.5, 5.0, 10.0), step("sleepTarget", z, .5, 5.0, 10.0))
                val b = d.getDouble("buffer"); Part(NIGHT[2], "Slow morning", long(b.toInt()), step("buffer", b, -5.0, 0.0, 60.0), step("buffer", b, 5.0, 0.0, 60.0))
                val p = d.getDouble("prep"); Part(NIGHT[3], "Getting ready", long(p.toInt()), step("prep", p, -5.0, 15.0, 180.0), step("prep", p, 5.0, 15.0, 180.0))
                Part(NIGHT[4], "At breakfast by", time(m), if (m > 360) ({ go(m - 15) }) else null, if (m < 660) ({ go(m + 15) }) else null) }
            Box(Modifier.press(sink = 1.dp, label = "Back to how it was") { act.js("tap({act:'rhythm'})") }.padding(vertical = 9.dp)) { Plain("Back to how it was", 14.sp, look.soft, 700) } }
        item { Heading("The app") }
        item { Setting("Version ${BuildConfig.VERSION_NAME}", said.ifEmpty { "New versions go in by themselves" }) { if (act.update != null) BlockButton("Update", fill = Grass, ink = Deep, size = 18.sp) { Updater.start(act); act.js("home()") } else BlockButton("Check", size = 18.sp) { said = "Looking\u2026"; lookForUpdate(act) { said = it } } } }
        item { Heading("Where this comes from") }
        d.words("about").forEach { t -> item { Plain(t, color = look.soft, modifier = Modifier.padding(bottom = 10.dp)) } }
        if (day.me.isNotEmpty()) item { Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Take the tour") { act.js("home()"); act.showTour = true }; BlockButton("Log out", fill = Color(0xFFC02414)) { out = true } } }
    }
    Over(act, num) { Window({ num = false }) { PhoneForm(act, day.phone) { num = false } } }
    Over(act, out) { Window({ out = false }) { Pixel("Log out?", 28.sp); Plain("Your notes stay on this device. Your attendance and squads come back when you log in again, here or anywhere else.", color = look.soft, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Log out", fill = Color(0xFFC02414)) { out = false; act.panes.clear(); act.js("tap({act:'logout'})") }; BlockButton("Stay", fill = look.trayFrame) { out = false } } } }
}

/* ---- the pictures in Settings ---- */
private val NIGHT = listOf(Color(0xFF8A54D6), Color(0xFF2F4FC4), Color(0xFFF0559B), Color(0xFFFF8A1F), Color(0xFF35B44A))
/** One line under the night: its colour in the strip, and less or more of it. */
@Composable private fun Part(c: Color, name: String, now: String, less: (() -> Unit)?, more: (() -> Unit)?) = Row(Modifier.fillMaxWidth().clip(rememberNotch(4.dp)).background(LocalLook.current.well2).padding(12.dp, 6.dp, 7.dp, 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    Box(Modifier.size(15.dp).background(c)); Plain(name, 14.5.sp, weight = 700, modifier = Modifier.weight(1f)); Stepper(now, name, less, more) }
/** From winding down to breakfast, as a strip of sky. */
@Composable private fun Night(n: JSONObject) { val look = LocalLook.current; val l = n.getJSONArray("parts").let { a -> List(a.length()) { a.getDouble(it).toFloat() } }
    Canvas(Modifier.fillMaxWidth().height(112.dp).clip(rememberNotch(6.dp))) { val u = 4.dp.toPx(); val foot = 26.dp.toPx(); val h = size.height
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color(0xFF2A2A6A), .3f to Color(0xFF15163C), .62f to Color(0xFF1B1D4D), .8f to Color(0xFF6A4F9C), .92f to Color(0xFFFF9D6B), 1f to Color(0xFFFFD98A)))
        listOf(.08f to .3f, .19f to .16f, .33f to .38f, .47f to .2f, .58f to .34f).forEach { (x, y) -> drawRect(Color.White, Offset(size.width * x, h * y), Size(u, u)) }
        val mx = size.width * .22f; drawRect(Color(0xFFF1F3FF), Offset(mx, u * 5), Size(u * 8, u * 8)); drawRect(Color(0xFFCFD4EE), Offset(mx + u * 2, u * 7), Size(u * 2, u * 2)); drawRect(Color(0xFFCFD4EE), Offset(mx + u * 5, u * 10), Size(u * 1.5f, u * 1.5f))
        val sx = size.width * .955f - u * 8; drawRect(Color(0x44FFD21F), Offset(sx - u * 1.5f, h - foot - u * 9.5f), Size(u * 11, u * 9.5f)); drawRect(Gold, Offset(sx, h - foot - u * 8), Size(u * 8, u * 8))
        drawRect(Color(0xFF12122B), Offset(0f, h - foot), Size(size.width, foot)); val gap = 3.dp.toPx(); val on = l.indices.filter { l[it] > 0 }; val room = size.width - gap * (on.size - 1); val all = l.sum(); var x = 0f
        on.forEach { i -> val w = room * l[i] / all; drawRect(NIGHT[i], Offset(x, h - foot + gap), Size(w, foot - gap)); drawRect(Color(0x33FFFFFF), Offset(x, h - foot + gap), Size(w, u)); x += w + gap } }
    Row(Modifier.fillMaxWidth().padding(2.dp, 9.dp, 2.dp, 14.dp), Arrangement.SpaceBetween) { listOf("bed" to "asleep by", "up" to "up at", "eat" to "breakfast").forEachIndexed { i, (k, t) -> Column(horizontalAlignment = listOf(Alignment.Start, Alignment.CenterHorizontally, Alignment.End)[i]) { Pixel(n.getString(k), 24.sp); Plain(t, 12.5.sp, look.soft) } } }
}
/** A theme as a tiny campus with a page open on it. */
@Composable private fun Mood(id: String, name: String, on: Boolean, modifier: Modifier, click: () -> Unit) { val look = LocalLook.current
    Column(modifier.semantics { selected = on }.press(label = name, onClick = click).clip(rememberNotch(5.dp)).background(if (on) Gold else look.well2).padding(5.dp, 5.dp, 5.dp, 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(86.dp)) { val u = 3.dp.toPx(); val w = size.width; val h = size.height
            fun side(dark: Boolean) { drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(if (dark) listOf(Color(0xFF141538), Color(0xFF3D3F8A)) else listOf(Color(0xFF33A0FF), Color(0xFFB8EDFF))))
                drawRect(if (dark) Color(0xFF37603A) else Grass, Offset(0f, h - u * 5), Size(w, u * 5)); drawRect(if (dark) Color(0xFFEEF0FF) else Gold, Offset(w * .12f, u * 4), Size(u * 5, u * 5)); if (dark) drawRect(Color.White, Offset(w * .4f, u * 3), Size(u * .8f, u * .8f))
                val x = w * .42f; val t = u * 8; drawRect(if (dark) Color(0xFF1F1D47) else Color(0xFFFFF8E8), Offset(x, t), Size(w * .5f, h - t - u * 2)); drawRect(if (dark) Color(0xFF7A5CF0) else Gold, Offset(x, t), Size(w * .5f, u * 4))
                repeat(3) { drawRect(if (dark) Color(0xFF423E80) else Color(0xFFDCC99C), Offset(x + u * 2, t + u * (6 + it * 3)), Size(w * .5f - u * 4, u)) } }
            side(id == "dark"); if (id == "sun") drawContext.canvas.run { save(); clipRect(w / 2, 0f, w, h); side(true); restore() } }
        Spacer(Modifier.height(8.dp)); Pixel(name, 18.sp, if (on) Deep else look.ink, maxLines = 1) }
}
