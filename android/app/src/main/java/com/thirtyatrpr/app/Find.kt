@file:OptIn(ExperimentalLayoutApi::class)

package com.thirtyatrpr.app

import androidx.compose.foundation.relocation.bringIntoViewRequester
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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

/** One line of a list you can open: an icon on its block, a name, and what it is. */
@Composable fun Hit(icon: String, c: Color, name: String, sub: String, open: () -> Unit) {
    val look = LocalLook.current
    Row(Modifier.fillMaxWidth().padding(bottom = 7.dp).press(sink = 2.dp, onClick = open).clip(rememberNotch(4.dp)).background(look.well2).padding(10.dp, 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(rememberNotch(4.dp)).background(c).lit(Color(0x55FFFFFF), Color(0x33000000), 3.dp, 4.dp).padding(6.dp)) { PixelIcon(icon, Modifier.fillMaxSize()) }
        Column(Modifier.weight(1f)) { Plain(name, 15.5.sp, weight = 700); if (sub.isNotEmpty()) Plain(sub, 13.sp, look.soft) }
    }
}

/** Puts the cursor in a field once it is really on the screen: asked any sooner, a slow phone closed the app. */
@Composable fun Modifier.takesFocus(focus: FocusRequester, after: Long, wanted: Boolean = true): Modifier {
    var there by remember { mutableStateOf(false) }; val ask = remember { wanted }
    LaunchedEffect(there) { if (there && ask) { delay(after); androidx.compose.runtime.withFrameNanos { }; runCatching { focus.requestFocus() } } }
    return focusRequester(focus).onGloballyPositioned { if (!there && it.boundsInRoot().height > 0f) there = true }
}

/* ================= find ================= */
@Composable fun Find(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val look = LocalLook.current; var found by remember { mutableStateOf<List<JSONObject>?>(null) }; val focus = remember { FocusRequester() }; val keys = androidx.compose.ui.platform.LocalFocusManager.current; val list = rememberLazyListState()
    fun open(x: JSONObject) { keys.clearFocus(); if (x.has("place")) act.js("show('${x.getString("place")}')") else act.js("open(${JSONObject.quote(x.getString("go"))})") }
    LaunchedEffect(act.asked) { if (act.asked.isNotEmpty()) delay(120); act.js("seek(${JSONObject.quote(act.asked)})") { s -> found = runCatching { val a = org.json.JSONArray(s); (0 until a.length()).map { a.getJSONObject(it) } }.getOrNull() }; list.scrollToItem(0) }
    Box(Modifier.padding(14.dp, 14.dp, 14.dp, 0.dp)) { Field(act.asked, "A friend, MA101, SRC-107, library", Modifier.takesFocus(focus, 420, act.asked.isEmpty()).onFocusChanged { if (it.isFocused) act.high++ }, one = true, plain = true, onDone = { if (act.asked.isNotBlank()) found?.firstOrNull()?.let(::open) else keys.clearFocus() }) { act.asked = it } }
    SheetList(act, link, list) {
        val l = found ?: return@SheetList
        if (l.isEmpty()) item { Plain("Nothing here by that name.", color = look.soft) }
        itemsIndexed(l) { _, x -> Hit(x.getString("icon"), hex(x.getString("c")), x.getString("name"), x.optString("sub")) { open(x) } }
    }
}

/* ================= one person ================= */
@Composable fun Person(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["person"]?.d; val look = LocalLook.current; val list = rememberLazyListState(); var num by remember { mutableStateOf(false) }; var drop by remember { mutableStateOf(false) }; val e = d?.optString("e").orEmpty(); LaunchedEffect(e) { list.scrollToItem(0) }
    fun open(x: JSONObject) = act.js("open('person/${x.getString("e")}')")
    SheetList(act, link, list) {
        if (d == null) return@SheetList
        d.optJSONObject("card")?.let { card(act, it, d.words("fig"), e, { num = true }) { act.numberSay = null; drop = true }; return@SheetList }
        item { if (d.getString("name").isNotEmpty()) Pixel(d.getString("name"), 32.sp); if (d.getString("say").isNotEmpty()) Plain(d.getString("say"), color = look.soft, modifier = Modifier.padding(top = 3.dp)); Spacer(Modifier.height(14.dp)) }
        if (d.getString("see").isNotEmpty()) item { BlockButton("See ${d.getString("see")} timetable") { act.js("tap({see:'$e'})") }; Spacer(Modifier.height(14.dp)) }
        itemsIndexed(d.list("facts")) { _, f -> val tel = f.optString("tel"); Column(Modifier.fillMaxWidth().padding(bottom = 7.dp).then(if (tel.isEmpty()) Modifier else Modifier.press(label = "Call them") { runCatching { act.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$tel"))) } }).clip(rememberNotch(5.dp)).background(look.well2).padding(14.dp, 9.dp, 14.dp, 11.dp)) {
            Plain(f.getString("k"), 13.sp, look.soft); if (f.getString("v").isNotEmpty()) Plain(f.getString("v"), 15.5.sp, weight = 700); if (f.list("l").isNotEmpty()) People(f.list("l"), ::open) } }
        val sq = d.list("squads"); if (sq.isNotEmpty()) item { Heading("Your squads"); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { sq.forEach { x -> val on = x.getBoolean("on")
            Box(Modifier.semantics { selected = on }.press(label = if (on) "Take them out" else "Add them") { act.js("tap({join:${JSONObject.quote(x.getString("id"))},e:'$e'})") }.clip(rememberNotch(4.dp)).background(if (on) Color(0xFFF0559B) else look.well).lit(Color.Transparent, Color(0x33000000), 0.dp, 4.dp).padding(13.dp, 8.dp, 13.dp, 12.dp)) { Pixel((if (on) "" else "+ ") + x.getString("name"), 20.sp, if (on) Deep else look.ink, maxLines = 1) } } } }
        val l = d.list("people"); if (l.isNotEmpty()) item { Heading("Students"); People(l, ::open) }
    }
    Over(act, num) { Window({ num = false }) { PhoneForm(act, d?.optJSONObject("card")?.optString("telOut").orEmpty()) { num = false } } }
    Over(act, drop) { DropNumber(act) { drop = false } }
}
/** Your own number, taken off your profile. */
@Composable private fun DropNumber(act: MainActivity, done: () -> Unit) = Window({ if (!act.saving) done() }) { val look = LocalLook.current; val say = act.numberSay
    LaunchedEffect(say) { if (say == "") { act.numberSay = null; done() } }
    Pixel("Remove your number?", 28.sp); Plain("It goes from your profile for everyone. You can add it again any time.", color = look.soft, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
    if (!say.isNullOrEmpty()) Plain(say, 13.sp, look.rose, 600, Modifier.padding(bottom = 12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton(if (act.saving) "Removing\u2026" else "Remove", fill = Color(0xFFC02414)) { act.noNumber() }; BlockButton("Keep it", fill = look.trayFrame) { if (!act.saving) done() } }
}
/* A student: a block person on the grass in front of where they are now. The page works out every word (personCard in build/home.js). */
private fun androidx.compose.foundation.lazy.LazyListScope.card(act: MainActivity, c: JSONObject, fig: List<String>, e: String, change: () -> Unit, remove: () -> Unit) {
    val self = c.getBoolean("self"); val tel = c.getString("tel"); val first = c.getString("first"); val days = c.list("days"); val same = c.words("same")
    item(key = "scene$e") { val look = LocalLook.current
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { Face(act, c.optString("face"), 84); Pixel(c.getString("name"), 33.sp, modifier = Modifier.weight(1f)) }; Spacer(Modifier.height(11.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Tag(c.getString("branch"), hex(c.getString("shirt")), Color.White); if (c.getString("group").isNotEmpty()) Tag(c.getString("group"), hex(c.getString("cap")), hex(if (c.getString("capInk") == "#fff") "#ffffff" else c.getString("capInk"))); c.words("tags").forEach { Tag(it, look.well, look.ink) } }
        if (c.getString("did").isNotEmpty()) Plain(c.getString("did"), modifier = Modifier.padding(top = 9.dp)); Spacer(Modifier.height(14.dp)) }
    item(key = "acts$e") { val look = LocalLook.current
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            if (tel.isNotEmpty() && !self) { BlockButton("Call", Modifier.weight(1f), Grass, Deep) { runCatching { act.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$tel"))) } }; BlockButton("WhatsApp", Modifier.weight(1.25f), Grass, Deep) { act.visit("https://wa.me/" + tel.drop(1)) } }
            BlockButton("Timetable", Modifier.weight(1.25f)) { act.js("tap({see:'$e'})") } }
        if (self) Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) { BlockButton("Edit your character", Modifier.weight(1f), Grass, Deep) { act.js("tap({act:'skin'})") } }
        if (tel.isNotEmpty() && !self) Row(Modifier.padding(top = 9.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Plain(c.getString("telOut"), 15.sp, weight = 700); Plain("Typed by them, not verified", 13.sp, look.soft) }
        else if (c.optString("telSay").isNotEmpty() && !(self && (tel.isNotEmpty() || c.getString("telSay") == "Not added yet"))) Plain(c.getString("telSay").let { if (it == "Not added yet") "$first hasn't added a phone number yet" else it }, 13.5.sp, look.soft, modifier = Modifier.padding(top = 9.dp)) }
    if (self && (tel.isNotEmpty() || c.optString("telSay") == "Not added yet")) item(key = "tel$e") { val none = tel.isEmpty(); Spacer(Modifier.height(10.dp)); Setting("Phone number", if (none) "Not added. You don't have to" else c.getString("telOut") + ". Anyone signed in with an IIT Ropar account can see it", !none) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { BlockButton(if (none) "Add" else "Change", size = 18.sp, onClick = change); if (!none) BlockButton("Remove", fill = LocalLook.current.trayFrame, size = 18.sp, onClick = remove) } } }
    if (same.isNotEmpty() || days.isNotEmpty()) item(key = "both$e") { Heading(if (self) "Your day" else "You and $first")
        if (same.isNotEmpty()) FlowRow(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) { same.forEach { Tag("\u2713 $it", Grass, Deep) } }
        if (days.isNotEmpty()) { TwoDays(days, c.getInt("now")); if (c.getString("free").isNotEmpty()) Plain(c.getString("free"), modifier = Modifier.padding(top = 6.dp)) } }
    val peeps = c.list("peeps"); if (peeps.isNotEmpty()) item(key = "peeps$e") { Heading(if (self) "Your people" else "Who looks after them")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { peeps.forEach { p -> Column(Modifier.press(label = p.getString("name") + ", " + p.getString("role")) { act.js("open('person/${p.getString("e")}')") }.clip(rememberNotch(4.dp)).background(LocalLook.current.well2).widthIn(min = 102.dp).padding(11.dp, 11.dp, 11.dp, 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Face(act, p.optString("face"), 62); Spacer(Modifier.height(6.dp)); Plain(p.getString("name"), 14.5.sp, weight = 700); Plain(p.getString("role"), 12.5.sp, LocalLook.current.soft) } } } }
    val sq = c.list("squads"); if (sq.isNotEmpty()) item(key = "squads$e") { Heading("Your squads"); val look = LocalLook.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { sq.forEach { x -> val on = x.getBoolean("on")
            Box(Modifier.semantics { selected = on }.press(label = if (on) "Take them out" else "Add them") { act.js("tap({join:${JSONObject.quote(x.getString("id"))},e:'$e'})") }.clip(rememberNotch(4.dp)).background(if (on) Color(0xFFF0559B) else look.well).lit(Color.Transparent, Color(0x33000000), 0.dp, 4.dp).padding(13.dp, 8.dp, 13.dp, 12.dp)) { Pixel((if (on) "" else "+ ") + x.getString("name"), 20.sp, if (on) Deep else look.ink, maxLines = 1) } } } }
    if (self) item(key = "why$e") { Plain("Your shirt is the colour of your branch, and your cap is your group's.", 13.sp, LocalLook.current.soft, modifier = Modifier.padding(top = 14.dp)) }
}
/** The block person, 12 by 18. */
@Composable fun Figure(rows: List<String>, shirt: String, cap: String, modifier: Modifier) { val s = hex(shirt); val h = hex(cap)
    val col = remember(shirt, cap) { mapOf('c' to h, 'C' to deepen(h, .7f), 's' to Color(0xFFF2BD7C), 'S' to Color(0xFFC98A4C), 'e' to Deep, 't' to s, 'T' to deepen(s, .78f), 'b' to Color(0xFFF4F1FF), 'p' to Color(0xFF34406E), 'k' to Deep) }
    Canvas(modifier) { val u = size.height / 18f; rows.forEachIndexed { y, r -> r.forEachIndexed { x, q -> col[q]?.let { val l = (x * u).roundToInt().toFloat(); val t = (y * u).roundToInt().toFloat(); drawRect(it, Offset(l, t), Size(((x + 1) * u).roundToInt() - l, ((y + 1) * u).roundToInt() - t)) } } } } }
/** Two days, one above the other, from 8 AM to 9 PM. */
@Composable private fun TwoDays(days: List<JSONObject>, now: Int) { val look = LocalLook.current; fun x(m: Int) = ((m - 480) / 780f).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { d -> if (d.getString("name").isNotEmpty()) Plain(d.getString("name"), 13.sp, look.soft, 700)
            Canvas(Modifier.fillMaxWidth().height(30.dp).clip(rememberNotch(3.dp)).background(look.well)) { val p = 4.dp.toPx(); d.list("b").forEach { b -> val l = x(b.getInt("s")) * size.width; val w = x(b.getInt("e")) * size.width - l; val c = hex(b.getString("c")); drawRect(c, Offset(l, p), Size(w, size.height - 2 * p)); drawRect(deepen(c, .75f), Offset(l, size.height - 2 * p), Size(w, p)) }
                if (now in 480..1260) drawRect(look.rose, Offset(x(now) * size.width, 0f), Size(3.dp.toPx(), size.height)) } }
        Row(Modifier.fillMaxWidth()) { listOf(8 to 3f, 11 to 3f, 14 to 3f, 17 to 4f).forEach { (h, w) -> Plain(time(h * 60).replace(":00", ""), 12.sp, look.soft, modifier = Modifier.weight(w)) } } } }
@Composable private fun People(l: List<JSONObject>, open: (JSONObject) -> Unit) = FlowRow(Modifier.padding(top = 4.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { l.forEach { x -> Box(Modifier.press { open(x) }.clip(rememberNotch(4.dp)).background(LocalLook.current.well).lit(Color.Transparent, Color(0x22000000), 0.dp, 4.dp).padding(11.dp, 6.dp, 11.dp, 10.dp)) { Plain(x.getString("name"), 14.5.sp, weight = 700) } } }

/* ================= team ================= */
/** Everyone stands on the campus above this sheet (dressStage in build/home.js). Tap someone, there or here, to read what they did. */
@Composable fun Team(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["team"]?.d; val look = LocalLook.current; val pick = d?.optInt("mate", -1) ?: -1; val list = rememberLazyListState(); val at = d?.optString("at").orEmpty(); LaunchedEffect(at) { list.scrollToItem(0) }
    SheetList(act, link, list) {
        if (d == null) return@SheetList
        if (at == "draft") { d.optJSONObject("draft")?.let { clashes(it) }; return@SheetList }
        val all = d.list("people"); val fig = d.words("fig")
        // Everyone the same size and all in view. What someone did opens under their row, the same way for each of them.
        @Composable fun Tile(x: JSONObject, on: Boolean, modifier: Modifier, tap: () -> Unit) = Column(modifier.semantics { selected = on }.press(sink = 2.dp, label = x.getString("name"), onClick = tap).clip(rememberNotch(4.dp)).background(if (on) Gold else androidx.compose.ui.graphics.lerp(hex(x.getString("shirt")), Color(0xFF14132E), .28f))) {
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFFB9D3F3)), Alignment.BottomCenter) { if (x.optString("face").isEmpty()) Figure(fig, x.getString("shirt"), x.getString("cap"), Modifier.size(maxWidth * .58f, maxWidth * .87f)) else Face(act, x.getString("face"), maxWidth.value.toInt() + 1, false) }
            Plain(x.getString("name"), 12.5.sp, if (on) Deep else Color.White, 700, Modifier.padding(7.dp, 6.dp, 5.dp, 9.dp)) }
        @Composable fun Line(l: List<JSONObject>, first: Int, tap: (Int, JSONObject) -> Unit) = Row(Modifier.fillMaxWidth().padding(bottom = 7.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(7.dp)) { l.forEachIndexed { k, x -> Tile(x, first + k == pick, Modifier.weight(1f).fillMaxHeight()) { tap(first + k, x) } }; repeat(4 - l.size) { Spacer(Modifier.weight(1f)) } }
        all.chunked(4).forEachIndexed { r, l -> item(key = "row$r") { Line(l, r * 4) { k, _ -> act.js("tap({mate:$k})") }
            AnimatedVisibility(pick / 4 == r && pick >= 0) { val p = all.getOrNull(pick) ?: return@AnimatedVisibility; val me = hex(p.getString("shirt")); val e = p.getString("e"); val tag = p.words("tag")
                Column(Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(rememberNotch(5.dp)).background(look.well2).padding(16.dp, 12.dp, 16.dp, 15.dp)) { Pixel(p.getString("name"), 27.sp); if (tag.isNotEmpty()) Plain(tag.joinToString(", "), 13.5.sp, look.soft, 600)
                    Column(Modifier.padding(top = 9.dp), Arrangement.spacedBy(8.dp)) { p.words("did").forEach { w -> Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { Box(Modifier.padding(top = 6.dp).size(8.dp).background(me)); Plain(w, modifier = Modifier.weight(1f)) } } }
                    FlowRow(Modifier.padding(top = 13.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
                        @Composable fun link(t: String, go: () -> Unit) = Box(Modifier.press(sink = 2.dp, label = t, onClick = go).clip(rememberNotch(4.dp)).background(look.well).padding(12.dp, 7.dp, 12.dp, 9.dp)) { Plain(t, 13.5.sp, weight = 700, maxLines = 1) }
                        if (e.isNotEmpty()) link("Profile") { act.js("open('person/$e')") }; p.list("links").forEach { q -> link(q.getString("name").removePrefix("Open the ").removePrefix("Open ")) { act.visit(q.getString("url")) } } } } } } }
        item(key = "data") { Heading("Timetable data"); Plain("These students shared or checked their branch's schedule.", color = look.soft, modifier = Modifier.padding(bottom = 10.dp)) }
        d.list("data").chunked(4).forEachIndexed { r, l -> item(key = "data$r") { Line(l, -99) { _, x -> x.getString("e").let { if (it.isNotEmpty()) act.js("open('person/$it')") } } } }
        item(key = "yours") { Heading("Your name here"); Plain("An idea, a sketch, a corrected room or a line of code all count. Send it in the 30@RPR Team group.", color = look.soft); Spacer(Modifier.height(11.dp)); BlockButton("What's open, and how to help", size = 18.sp) { act.visit("https://thirtyatrpr.web.app/team") } }
        item(key = "analytics") { Heading("Analytics"); Plain("How many people open THIRTY@RPR each day. Only the team can see it.", color = look.soft); Spacer(Modifier.height(11.dp)); BlockButton("Open analytics", size = 18.sp) { act.visit("https://thirtyatrpr.web.app/analytics") } }
        val dr = d.optJSONObject("draft"); if (d.optBoolean("can") || dr != null) item(key = "for") { Heading("For the team")
            if (dr != null) { Plain(dr.getString("team"), color = look.soft); Row(Modifier.padding(top = 11.dp), Arrangement.spacedBy(8.dp)) { BlockButton("What to check", size = 18.sp, fill = Grass, ink = Deep) { act.js("open('team/draft')") }; BlockButton("Stop showing it", size = 18.sp) { act.js("tap({act:'teamoff'})") } } }
            else { Plain(d.getString("say").ifEmpty { "Some things here are only for the team." }, color = look.soft); Spacer(Modifier.height(11.dp)); BlockButton("Show them", size = 18.sp, fill = Grass, ink = Deep) { act.js("tap({act:'teamin'})") } } }
    }
}
/** What clashes in the team's copy. Every word comes with it. */
private fun androidx.compose.foundation.lazy.LazyListScope.clashes(d: JSONObject) {
    fun lines(title: String, l: List<Pair<String, String>>) { if (l.isEmpty()) return; item { Heading(title) }; items(l.size) { i -> Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(rememberNotch(4.dp)).background(LocalLook.current.well2).padding(13.dp, 8.dp, 13.dp, 10.dp)) { Plain(l[i].first, weight = 700); if (l[i].second.isNotEmpty()) Plain(l[i].second, 13.sp, LocalLook.current.soft) } } }
    item { Plain(d.getString("lead") + " Found by checking every student and every room in it.", color = LocalLook.current.soft) }
    if (d.words("mine").isEmpty()) item { Heading("Yours"); Plain("Nothing of yours clashes.") } else lines("Yours", d.words("mine").map { it to "" })
    if (d.list("all").isEmpty()) item { Heading("Two classes at once, 2026 batch"); Plain("None. Nobody has two classes at the same time.") }
    lines("Two classes at once, 2026 batch", d.list("all").map { it.getString("text") to it.getString("who") }); item { Heading("Left out of the CY101 labs"); Plain(d.getString("noLab")) }
    lines("One room, two classes: ours", d.words("ours").map { it to "" }); lines("Also unclear", d.words("notes").map { it to "" }); lines("One room, two classes: other batches", d.words("rest").map { it to "" })
}

/* ================= resources ================= */
@Composable fun Resources(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["resources"]?.d; val look = LocalLook.current; var q by remember { mutableStateOf("") }; var drop by remember { mutableStateOf<JSONObject?>(null) }; val list = rememberLazyListState(); val at = d?.optString("at").orEmpty(); LaunchedEffect(at) { list.scrollToItem(0) }
    SheetList(act, link, list) {
        if (d == null) return@SheetList
        if (d.getString("text").isNotEmpty()) { item { Plain(d.getString("text"), color = look.soft) }; return@SheetList }
        val all = d.list("all"); val shelf = d.list("shelf")
        if (at == "share") { item(key = "share" + all.count { it.optBoolean("mine") }) { AddLink(act, d) }; return@SheetList }   // empty again once a link is up
        if (at.isNotEmpty()) {
            val b = shelf.firstOrNull { it.getString("id") == at }; val l = all.filter { it.getString("course") == if (at == "general") "" else at }
            item { Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(rememberNotch(5.dp)).background(vivid(hex(b?.getString("c") ?: "#46558f"))).lit(Color(0x44FFFFFF), Color(0x44000000), 4.dp, 5.dp).padding(15.dp, 12.dp, 15.dp, 17.dp)) { Pixel(b?.getString("name") ?: at, 31.sp, Color.White); Plain(b?.getString("title").orEmpty(), 15.sp, Color.White) } }
            if (l.isEmpty()) item { Plain("Nothing has been shared here yet.", color = look.soft) }
            itemsIndexed(l) { _, x -> Shared(act, x, false) { drop = x } }
            item { Spacer(Modifier.height(8.dp)); BlockButton("Add a link here", fill = Grass, ink = Deep) { act.js("share('${if (at == "general") "" else at}')") } }
            return@SheetList
        }
        item(key = "q") { Row(Modifier.padding(bottom = 18.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) { Field(q, "Search notes", Modifier.weight(1f).onFocusChanged { if (it.isFocused) act.high++ }, one = true, plain = true) { q = it }; BlockButton("Share", fill = Grass, ink = Deep) { act.js("open('resources/share')") } } }
        val w = q.lowercase().trim().split(" ").filter { it.isNotEmpty() }
        if (w.isNotEmpty()) { val l = all.filter { x -> val hay = listOf("title", "course", "cname", "note", "by").joinToString(" ") { x.getString(it) }.lowercase(); w.all { it in hay } }; if (l.isEmpty()) item { Plain("No link matches that.", color = look.soft) }; itemsIndexed(l) { _, x -> Shared(act, x, true) { drop = x } }; return@SheetList }
        if (all.isNotEmpty()) { item { Pixel("Latest", 27.sp, modifier = Modifier.padding(bottom = 10.dp)) }; itemsIndexed(all.take(3)) { _, x -> Shared(act, x, true) { drop = x } }; item { Heading("By course") } }
        itemsIndexed(shelf.chunked(2)) { _, r -> Row(Modifier.fillMaxWidth().padding(bottom = 9.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(9.dp)) { r.forEach { b -> val n = b.getInt("n")
            Column(Modifier.weight(1f).fillMaxHeight().press { act.js("open(${JSONObject.quote("resources/" + b.getString("id"))})") }.clip(rememberNotch(5.dp)).background(vivid(hex(b.getString("c")))).lit(Color(0x44FFFFFF), Color(0x44000000), 4.dp, 5.dp).drawBehind { drawRect(Color(0x33000000), size = Size(9.dp.toPx(), size.height)) }.padding(19.dp, 10.dp, 10.dp, 14.dp)) {
                Pixel(b.getString("name"), 24.sp, Color.White, maxLines = 1); Plain(b.getString("title"), 13.sp, Color.White, modifier = Modifier.weight(1f)); Plain(if (n == 0) "Nothing yet" else if (n == 1) "1 link" else "$n links", 12.5.sp, Color.White, 700, Modifier.padding(top = 6.dp)) } }
            if (r.size == 1) Spacer(Modifier.weight(1f)) } }
    }
    Over(act, drop != null) { drop?.let { x -> Window({ drop = null }) { Pixel("Remove this link?", 28.sp); Plain(x.getString("title") + ". It goes for everyone.", color = look.soft, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Remove", fill = Color(0xFFC02414)) { drop = null; act.js("unlink(${JSONObject.quote(x.getString("id"))})") }; BlockButton("Keep it", fill = look.trayFrame) { drop = null } } } } }
}
@Composable private fun Shared(act: MainActivity, x: JSONObject, course: Boolean, remove: () -> Unit) {
    val look = LocalLook.current; val open = { act.visit(x.getString("url")) }; val code = if (course) x.getString("course") else ""
    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp).height(IntrinsicSize.Min).press(sink = 2.dp, label = "Open " + x.getString("title"), onClick = open).clip(rememberNotch(5.dp)).background(look.well2)) {
        Box(Modifier.width(66.dp).fillMaxHeight().background(hex(x.getString("c"))).lit(Color(0x44FFFFFF), Color(0x26000000), 4.dp, 5.dp), Alignment.Center) { Pixel(x.getString("kind"), 19.sp, Deep, maxLines = 1) }
        Column(Modifier.weight(1f).padding(14.dp, 11.dp, 12.dp, 13.dp)) {
            Plain(x.getString("title"), 16.5.sp, weight = 700); if (code.isNotEmpty()) Plain(code, 13.5.sp, look.soft, 600); if (x.getString("note").isNotEmpty()) Plain(x.getString("note"), 14.sp)
            Spacer(Modifier.height(5.dp)); By(act, "Added by ", listOfNotNull(x.optJSONObject("from")), x.getString("when"), open); if (x.list("credit").isNotEmpty()) By(act, "Credit to ", x.list("credit"), "", open)
        }
        if (x.optBoolean("mine")) Box(Modifier.padding(top = 9.dp, end = 10.dp).size(32.dp).press(sink = 1.dp, label = "Remove " + x.getString("title"), onClick = remove).clip(rememberNotch(3.dp)).background(Color(0xFFC02414)), Alignment.Center) { Pixel("\u00d7", 23.sp, Color.White) }
    }
}
/** The people behind a link, as one sentence. A name opens that person's profile; the rest of the line opens the link. */
@Composable private fun By(act: MainActivity, say: String, people: List<JSONObject>, end: String, open: () -> Unit) {
    val look = LocalLook.current; val t = androidx.compose.ui.text.buildAnnotatedString { append(say); people.forEachIndexed { i, p ->
        if (i > 0) append(if (i == people.size - 1) " and " else ", "); pushStringAnnotation("e", p.getString("e")); pushStyle(androidx.compose.ui.text.SpanStyle(look.ink, fontWeight = androidx.compose.ui.text.font.FontWeight(700))); append(p.getString("name")); pop(); pop() }; if (end.isNotEmpty()) append(", $end") }
    androidx.compose.foundation.text.ClickableText(t, Modifier.padding(top = 1.dp), androidx.compose.ui.text.TextStyle(look.soft, 13.5.sp, androidx.compose.ui.text.font.FontWeight(500), fontFamily = Fig, lineHeight = 19.sp)) { at -> val e = t.getStringAnnotations("e", at, at).firstOrNull()?.item.orEmpty(); if (e.isEmpty()) open() else act.js("open('person/$e')") }
}
/** Anyone at IIT Ropar adds a link, under their own name, and credits whoever else made it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class) @Composable private fun AddLink(act: MainActivity, d: JSONObject) = Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
    val look = LocalLook.current; val keys = androidx.compose.ui.platform.LocalFocusManager.current; val who = d.optString("who")
    var url by rememberSaveable { mutableStateOf("") }; var title by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }; var course by rememberSaveable { mutableStateOf(d.optString("pick")) }
    var credit by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }; var q by remember { mutableStateOf("") }; var found by remember { mutableStateOf<List<Pair<String, String>>?>(null) }; var tried by remember { mutableStateOf(false) }
    val up = Modifier.onFocusChanged { if (it.isFocused) act.high++ }
    if (who.isEmpty() || who == "other") { Pixel("Sign in to share", 27.sp); Plain("Anyone at IIT Ropar can add links. Use your IIT Ropar Google account.", color = look.soft); Spacer(Modifier.height(5.dp)); BlockButton("Sign in with Google", fill = Grass, ink = Deep) { act.google() }; return@Column }
    Pixel("Add a link", 27.sp)
    Plain("Google Drive or Docs link", weight = 700); Field(url, "https://drive.google.com/", up, one = true, web = true) { url = it.take(500) }
    Plain("What it is", weight = 700); Field(title, "MA101 tutorial solutions", up, one = true, plain = true) { title = it.take(100) }
    Plain("Course", weight = 700)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { (listOf("" to "General") + d.list("courses").map { it.getString("id") to it.getString("name") }).forEach { (id, n) -> val on = id == course
        Box(Modifier.semantics { selected = on }.press(sink = 2.dp, label = n) { course = id }.clip(rememberNotch(4.dp)).background(if (on) Gold else look.well).padding(12.dp, 7.dp, 12.dp, 9.dp)) { Plain(n, 13.5.sp, if (on) Deep else look.ink, 700, maxLines = 1) } } }
    Plain("Note, if it needs one", weight = 700); Field(note, "Units 1 to 3", up, one = false) { note = it.take(300) }
    Plain("Credit others who made it", weight = 700)
    if (credit.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { credit.forEach { p -> Row(Modifier.press(sink = 1.dp, label = "Remove " + p.second) { credit = credit - p }.clip(rememberNotch(4.dp)).background(look.well).padding(12.dp, 6.dp, 12.dp, 8.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) { Column { Plain(p.second, 13.5.sp, weight = 700); Plain(p.first, 12.sp, look.soft) }; Pixel("\u00d7", 22.sp, look.soft) } } }
    LaunchedEffect(q) { if (q.isBlank()) found = null else { delay(160); act.js("credit(${JSONObject.quote(q)}, ${org.json.JSONArray(credit.map { it.first })})") { s -> found = runCatching { val a = org.json.JSONArray(s); (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("e") to o.getString("name") } } }.getOrNull() } } }
    // The names found stay above the keyboard while you type.
    val see = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }; LaunchedEffect(found) { if (found != null) { delay(60); see.bringIntoView() } }
    Column(Modifier.bringIntoViewRequester(see), Arrangement.spacedBy(7.dp)) {
    if (credit.size < 10) Field(q, "Name or entry number", up, one = true, plain = true) { q = it } else Plain("Ten people is the most one link can credit.", 13.sp, look.soft)
    found?.let { l -> if (l.isEmpty()) Plain("Nobody by that name.", 13.sp, look.soft); l.forEach { p -> Row(Modifier.fillMaxWidth().press { credit = credit + p; q = "" }.clip(rememberNotch(4.dp)).background(look.well).padding(13.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Plain(p.second, 15.sp, weight = 700); Plain(p.first, 13.sp, look.soft) }; Pixel("+", 26.sp) } } }
    }
    Plain("In Drive, set the link to \"Anyone with the link\", or people can't open it. Everyone sees that you added it.", 13.sp, look.soft)
    if (tried && d.optString("say").isNotEmpty()) Plain(d.getString("say"), color = look.rose, weight = 700)
    val busy = d.optBoolean("busy"); BlockButton(if (busy) "Sharing" else "Share with everyone", fill = Grass, ink = Deep) { if (!busy) { keys.clearFocus(); tried = true; act.js("shareLink(" + JSONObject().put("url", url.trim()).put("title", title.trim()).put("course", course).put("note", note.trim()).put("credit", org.json.JSONArray(credit.map { it.first })) + ")") } }
}

/** When the gates and the gym are open, with a bar of the day. The team adds the times; everyone else sees only what has them. */
@Composable fun OpenNow(act: MainActivity, link: NestedScrollConnection, box: ColumnScope) = with(box) {
    val d = act.panes["hours"]?.d; val look = LocalLook.current; val set = remember { Picked() }
    SheetList(act, link) {
        if (d == null) return@SheetList
        val all = d.list("all"); val t = d.getInt("t")
        fun rows(l: List<JSONObject>) = places(act, l, t, d.getString("say"), d.optBoolean("busy"), set)
        rows(all.filter { it.getBoolean("now") }); val wait = all.filter { !it.getBoolean("now") }
        if (wait.isNotEmpty()) { item(key = "wait") { Heading("Times needed"); Plain("Only the team sees these. Each one shows to everyone once you add its times.", 13.5.sp, look.soft) }; rows(wait) }
        if (!d.getBoolean("team")) item(key = "foot") { Plain("Something changed? Tell the THIRTY@RPR team.", 13.sp, look.soft, modifier = Modifier.padding(top = 14.dp)) }
    }
}
/** The open row, and the one being changed. */
class Picked { var open by mutableStateOf(""); var edit by mutableStateOf("") }
fun androidx.compose.foundation.lazy.LazyListScope.places(act: MainActivity, l: List<JSONObject>, t: Int, say: String, busy: Boolean, on: Picked) = l.forEachIndexed { i, x -> val id = x.getString("id"); item(key = "set" + id) { val look = LocalLook.current; Column { if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(look.well))
            Place(x, t, on.open == id && on.edit != id) { if (!x.getBoolean("now")) on.edit = if (on.edit == id) "" else id else { on.open = if (on.open == id) "" else id; on.edit = "" } }
            if (on.edit == id) Box(Modifier.padding(start = 55.dp, bottom = 16.dp)) { SetHours(act, x, say, busy) { on.edit = "" } }
            else if (on.open == id && x.getBoolean("edit") || on.open == id && x.getString("at").isNotEmpty()) Row(Modifier.padding(start = 55.dp, bottom = 16.dp), Arrangement.spacedBy(9.dp)) {
                if (x.getString("at").isNotEmpty()) BlockButton("Show on map", size = 18.sp) { act.js("show('${x.getString("at")}')") }
                if (x.getBoolean("edit")) BlockButton("Change", size = 18.sp, fill = look.trayFrame) { on.edit = id } } } } }
@Composable private fun Place(x: JSONObject, t: Int, open: Boolean, tap: () -> Unit) { val look = LocalLook.current; val on = x.getBoolean("on"); val now = x.getBoolean("now")
    Row(Modifier.fillMaxWidth().press(sink = 1.dp, label = x.getString("name"), onClick = tap).padding(vertical = 13.dp), Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(42.dp).clip(rememberNotch(4.dp)).background(hex(x.getString("c"))).padding(7.dp)) { PixelIcon(x.getString("icon"), Modifier.fillMaxSize()) }
        Column(Modifier.weight(1f).heightIn(min = 42.dp), Arrangement.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Pixel(x.getString("name"), 22.sp); if (x.getString("sub").isNotEmpty()) Plain(x.getString("sub"), 13.sp, look.soft) }
                Plain(if (now) x.getString("say") else if (x.getBoolean("set")) "Exams only" else "Add times", 14.sp, if (on) (if (look.dark) Color(0xFF6FE39A) else Color(0xFF1B6B2F)) else look.soft, 700, Modifier.widthIn(max = 150.dp), align = androidx.compose.ui.text.style.TextAlign.End) }
            if (now) { val bar = x.list("bar"); Box(Modifier.padding(top = 9.dp).fillMaxWidth().height(10.dp).background(look.rail).drawBehind {
                fun at(m: Int) = (m - 360 + 1440) % 1440 / 1440f * size.width
                bar.forEach { b -> val a = at(b.getInt("s")); val w = (b.getInt("e") - b.getInt("s") + 1440) % 1440 / 1440f * size.width; val c = when (b.getString("g")) { "g" -> Color(0xFFF0559B); "b" -> Color(0xFF2F86E0); else -> Color(0xFF35B44A) }; drawRect(c, Offset(a, 0f), Size(minOf(w, size.width - a), size.height)); if (a + w > size.width) drawRect(c, Offset.Zero, Size(a + w - size.width, size.height)) }
                drawRect(look.ink, Offset(at(t) - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height)) }) }
            if (open) { Row(Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 7.dp), Arrangement.SpaceBetween) { listOf("6 AM", "Noon", "6 PM", "12 AM", "6 AM").forEach { Plain(it, 11.5.sp, look.soft, 600) } }
                if (x.getBoolean("exams")) Plain("Exam timings", 13.sp, look.soft, 700); val a = x.getJSONArray("all"); Plain((0 until a.length()).joinToString("\n") { a.getString(it) }, 15.sp)
                if (x.getString("note").isNotEmpty()) Plain(x.getString("note"), 15.sp, modifier = Modifier.padding(top = 4.dp)); Plain(x.getString("when"), 13.sp, look.soft, modifier = Modifier.padding(top = 4.dp)) }
        }
    } }
@Composable private fun SetHours(act: MainActivity, x: JSONObject, say: String, busy: Boolean, done: () -> Unit) = Column(Modifier.padding(top = 9.dp), Arrangement.spacedBy(7.dp)) {
    val look = LocalLook.current; val keys = androidx.compose.ui.platform.LocalFocusManager.current; val up = Modifier.onFocusChanged { if (it.isFocused) act.high++ }
    var t by rememberSaveable { mutableStateOf(x.getString("text")) }; var e by rememberSaveable { mutableStateOf(x.getString("exam")) }; var n by rememberSaveable { mutableStateOf(x.getString("note")) }; var sent by remember { mutableStateOf(false) }; var went by remember { mutableStateOf(false) }
    LaunchedEffect(busy, say) { if (busy) went = true else if (sent && went) { if (say.isEmpty()) done(); went = false } }
    if (x.getString("said").isNotEmpty()) Plain(x.getString("said"), 13.sp, look.soft)
    Plain("Times", weight = 700); Field(t, "7:30 AM to 9:30 AM", up, one = false) { t = it.take(300) }
    if (x.getBoolean("food")) { Plain("During exams, if they differ", weight = 700); Field(e, "7 PM to 5 AM", up, one = false) { e = it.take(300) } }
    Plain("Note, if it needs one", weight = 700); Field(n, "Closed on Sundays", up, one = true) { n = it.take(80) }
    if (sent && say.isNotEmpty()) Plain(say, color = look.rose, weight = 700)
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { BlockButton(if (busy) "Saving" else "Show to everyone", fill = Grass, ink = Deep, size = 18.sp) { if (!busy) { keys.clearFocus(); sent = true; act.js("setHours(" + listOf(x.getString("id"), t, n, e).joinToString(",") { JSONObject.quote(it) } + ")") } }; BlockButton("Not now", fill = look.trayFrame, size = 18.sp) { done() } }
    if (x.getBoolean("set")) Plain("Clear the times to stop showing this place.", 13.sp, look.soft)
}

/** Someone's Google photo, or their block face until they have one. */
@Composable fun Face(act: MainActivity, key: String, size: Int, cut: Boolean = true) = Box(Modifier.size(size.dp).clip(if (cut) rememberNotch(if (size > 50) 6.dp else 3.dp) else androidx.compose.ui.graphics.RectangleShape).background(LocalLook.current.well)) {
    act.pictures[key]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
