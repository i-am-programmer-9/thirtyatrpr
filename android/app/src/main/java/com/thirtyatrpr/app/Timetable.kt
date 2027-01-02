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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun shift(iso: String, days: Long): String = if (iso.isEmpty()) iso else LocalDate.parse(iso).plusDays(days).toString()
fun Modifier.clickableTile(touch: MutableInteractionSource, onClick: () -> Unit) = clickable(touch, null, role = Role.Button, onClick = onClick)
@Composable fun MutableInteractionSource.collectIsPressed() = collectIsPressedAsState()

/** The timetable, in the sheet every screen shares. */
@Composable fun Timetable(act: MainActivity, day: Day, o: Opened, calendar: () -> Unit, gone: () -> Unit, leave: () -> Unit) = Sheet(act, day, o, gone, leave) { Body(act, day, Modifier.weight(1f).nestedScroll(it), calendar) }

@Composable private fun Body(act: MainActivity, day: Day, modifier: Modifier, calendar: () -> Unit) = Column(modifier) {
    Column(Modifier.padding(14.dp, 14.dp, 14.dp, 0.dp)) { if (day.whose.isNotEmpty() && day.me.isNotEmpty()) { BlockButton("Back to mine", size = 18.sp) { act.js("tap({act:'mine'})") }; Spacer(Modifier.height(10.dp)) }; DayBar(act, day, 7, calendar); Spacer(Modifier.height(12.dp)); Week(act, day); Spacer(Modifier.height(14.dp)) }
    Turning(act, day.iso, day, Modifier.weight(1f)) { DayList(act, it) }
}

/** A swipe across the day turns it, and the new day slides in from that side. */
@Composable fun <T> Turning(act: MainActivity, iso: String, value: T, modifier: Modifier, content: @Composable (T) -> Unit) {
    val hap = LocalHapticFeedback.current; val go = rememberCoroutineScope(); val x = remember { Animatable(0f) }; val now by rememberUpdatedState(iso)
    AnimatedContent(iso to value, modifier.fillMaxWidth().graphicsLayer { translationX = x.value }.pointerInput(Unit) {
        var far = 0f
        detectHorizontalDragGestures({ far = 0f }, onDragEnd = { if (abs(far) > 70.dp.toPx()) { hap.performHapticFeedback(HapticFeedbackType.LongPress); act.js("day('${shift(now, if (far < 0) 1 else -1)}')") }; go.launch { x.animateTo(0f, spring(.7f, 500f)) } }, onDragCancel = { go.launch { x.animateTo(0f) } }) { c, dx -> far += dx; c.consume(); go.launch { x.snapTo(far * .35f) } }
    }, transitionSpec = { val s = if (targetState.first >= initialState.first) 1 else -1; (slideInHorizontally(spring(.9f, 420f)) { s * it } + fadeIn()) togetherWith (slideOutHorizontally(spring(1f, 520f)) { -s * it / 2 } + fadeOut(tween(140))) }, contentKey = { it.first }, label = "day") { content(it.second) }
}

@Composable fun DayBar(act: MainActivity, day: Day, step: Long, calendar: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    val look = LocalLook.current
    CompositionLocalProvider(LocalLook provides look.copy(headBtn = look.well, headInk = look.ink)) {
        Step("\u2039", if (step == 7L) "Previous week" else "Previous day") { act.js("day('${shift(day.iso, -step)}')") }
        Box(Modifier.weight(1f).press(sink = 1.dp, label = "Pick a date", onClick = calendar).padding(4.dp, 8.dp), Alignment.Center) { Pixel(day.long + "  \u25be", 21.sp, maxLines = 1) }
        Step("\u203a", if (step == 7L) "Next week" else "Next day") { act.js("day('${shift(day.iso, step)}')") }
        AnimatedVisibility(day.iso != day.today) { Box(Modifier.press(label = "Today") { act.js("day('${day.today}')") }.clip(rememberNotch(4.dp)).background(look.well).padding(11.dp, 9.dp)) { Plain("Today", 13.5.sp, weight = 700) } }
    }
}

@Composable fun Week(act: MainActivity, day: Day, days: List<WeekDay> = day.week) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    val look = LocalLook.current
    days.forEachIndexed { i, x ->
        val on by animateFloatAsState(if (x.iso == day.iso) 1f else 0f, tween(180), label = "picked"); val ink = lerp(look.ink, Deep, on)
        Column(Modifier.weight(1f).press(label = x.iso) { act.js("day('${x.iso}')") }.clip(rememberNotch(4.dp)).background(lerp(look.well, Gold, on)).lit(Color(0x33FFFFFF), Color(0x22000000), 3.dp, 4.dp).padding(3.dp, 5.dp, 3.dp, 8.dp).heightIn(min = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Plain("MTWTFSS"[i].toString(), 11.5.sp, lerp(look.soft, Deep, on), 600); Pixel(x.n.toString(), 23.sp, if (x.today && on < .5f) look.rose else ink)
            Spacer(Modifier.height(3.dp)); x.colors.chunked(4).forEach { r -> Row(Modifier.padding(bottom = 2.dp), Arrangement.spacedBy(2.dp)) { r.forEach { Box(Modifier.size(7.dp, 6.dp).background(it)) } } }
        }
    }
}

@Composable private fun DayList(act: MainActivity, day: Day) {
    val look = LocalLook.current; val list = rememberLazyListState()
    LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.collect { act.hold("list", it) } }
    DisposableEffect(list) { onDispose { act.hold("list", false) } }
    LazyColumn(Modifier.fillMaxSize().imePadding(), list, contentPadding = PaddingValues(14.dp, 0.dp, 14.dp, 14.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())) {
        if (day.saved.isNotEmpty()) item { Plain(day.saved, 13.sp, modifier = Modifier.padding(bottom = 10.dp)) }
        if (day.wait.isNotEmpty()) item { Plain(day.wait) }
        else if (day.items.isEmpty()) {
            item { Drop(0) { Column(Modifier.fillMaxWidth().clip(rememberNotch(5.dp)).background(look.well2)) { act.pictures[day.rest]?.let { p -> Fade { a -> Image(p, null, Modifier.fillMaxWidth().height(170.dp).graphicsLayer { alpha = a }, contentScale = ContentScale.Crop) } }; Column(Modifier.padding(16.dp)) { Pixel("No classes", 27.sp); listOf(day.note, day.empty).filter { it.isNotEmpty() }.forEach { Plain(it, color = look.soft, modifier = Modifier.padding(top = 4.dp)) }; if (day.next.isNotEmpty()) { Spacer(Modifier.height(12.dp)); BlockButton("See that day") { act.js("day('${day.next}')") } } } } } }
            if (day.dates.isNotEmpty()) { item { Pixel("Semester 2 dates", 27.sp, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)) }; val soon = day.dates.indexOfFirst { it.inDays >= 0 }; itemsIndexed(day.dates) { i, x -> Drop(i + 1) { LeafRow(x, i == soon) } } }
        } else {
            item { val n = day.items.size; Pixel("$n ${if (n == 1) "class" else "classes"}, ${time(day.items.minOf { it.start })} to ${time(day.items.maxOf { it.end })}", 20.sp, look.soft, Modifier.padding(bottom = 10.dp)) }
            itemsIndexed(day.items, key = { i, _ -> day.items.own(i) { it.key } }) { i, x ->
                val end = day.items.take(i).maxOfOrNull { it.end } ?: x.start
                Drop(i) { Column { if (x.start - end >= 20) Gap(x.start - end, if (x.state.isEmpty() && day.items.any { it.state.isNotEmpty() } && day.t in end until x.start) x.start - day.t else null); Brick(act, day, x) } }
            }
        }
    }
}

/** Blocks land one after another when a day opens. */
@Composable fun Drop(i: Int, content: @Composable () -> Unit) {
    val k = remember { Animatable(0f) }; LaunchedEffect(Unit) { delay(minOf(i, 9) * 34L); k.animateTo(1f, spring(.68f, 360f)) }
    Box(Modifier.graphicsLayer { alpha = (k.value * 1.6f).coerceIn(0f, 1f); translationY = (k.value - 1) * 30.dp.toPx() }) { content() }
}

@Composable private fun Gap(free: Int, left: Int?) = Row(Modifier.fillMaxWidth().padding(start = 58.dp, bottom = 9.dp).height(30.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    val look = LocalLook.current; fun Modifier.dots() = height(4.dp).drawBehind { var x = 0f; while (x < size.width) { drawRect(look.rail, Offset(x, 0f), Size(minOf(8.dp.toPx(), size.width - x), size.height)); x += 14.dp.toPx() } }
    Box(Modifier.width(22.dp).dots())
    if (left != null) Box(Modifier.clip(rememberNotch(3.dp)).background(Gold).padding(9.dp, 4.dp, 9.dp, 6.dp)) { Pixel("Free now, ${long(left)} left", 18.sp, Deep) } else Plain("${long(free)} free", 13.sp, look.soft)
    Box(Modifier.weight(1f).dots())
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) @Composable private fun Brick(act: MainActivity, day: Day, x: Lesson) {
    val look = LocalLook.current; var open by rememberSaveableKey(x.key); val past = x.state == "past"; val on = x.state == "on"
    val face = if (past) faded(x.color) else vivid(x.color); val pic = if (past) null else act.pictures[x.picture]; val (h, ap) = clock(x.start)
    Column(Modifier.padding(bottom = 9.dp)) {
        Row {   // as tall as its card: measured ahead, a line that wraps would be cut off
            Column(Modifier.width(52.dp).padding(top = 8.dp)) { Pixel(h, 23.sp, if (on) look.rose else if (past) look.soft else look.ink); Plain(ap, 12.sp, look.soft) }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f).press(label = "Open ${x.title}") { open = !open }.clip(rememberNotch(5.dp)).background(face).heightIn(min = if (past) 0.dp else ((x.end - x.start) * 1.3f).coerceIn(78f, 168f).dp)) {
                if (pic != null) Fade { a -> Box(Modifier.matchParentSize(), Alignment.CenterEnd) { Image(pic, null, Modifier.fillMaxHeight().fillMaxWidth(.42f).padding(top = 9.dp, end = 5.dp, bottom = if (on) 18.dp else 10.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = a }.drawWithContent { drawContent(); drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, size.width * .58f), blendMode = BlendMode.DstIn) }, alignment = androidx.compose.ui.BiasAlignment(.2f, .1f), contentScale = ContentScale.Crop) } }
                Column(Modifier.fillMaxWidth(if (past || x.picture.isEmpty()) 1f else .61f).padding(13.dp, if (past) 7.dp else 10.dp, 10.dp, if (past) 11.dp else if (on) 26.dp else 15.dp)) {
                    Pixel(x.title, if (past) 20.sp else 22.sp, Color.White)
                    if (!past && x.who.isNotEmpty()) Plain(x.who, 13.sp, Color.White)
                    if (past) Plain(listOf(x.where, "till " + time(x.end)).filter { it.isNotEmpty() }.joinToString("  "), 13.sp, Color.White)
                    else { Spacer(Modifier.height(7.dp)); if (x.where.isNotEmpty()) Box(Modifier.padding(bottom = 4.dp).clip(rememberNotch(3.dp)).background(Color(0xCC14132E)).padding(9.dp, 3.dp, 9.dp, 4.dp)) { Plain(x.where, 13.sp, Color.White, 700) }; FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { Plain("till " + time(x.end), 13.sp, Color.White); if (on) Box(Modifier.clip(rememberNotch(3.dp)).background(Gold).padding(8.dp, 2.dp, 8.dp, 4.dp)) { Pixel(long(x.end - day.t) + " left", 17.sp, Deep, maxLines = 1) } } }
                    if (x.moved.isNotEmpty()) Plain("Moved from " + x.moved, 13.sp, Color.White, 700)
                    if (x.guess.isNotEmpty()) Plain(x.tag.ifEmpty { "Our best guess" }, 13.sp, Color.White, 700)
                    if (x.note.isNotEmpty() && !open) Box(Modifier.padding(top = 8.dp).background(look.note).padding(10.dp, 6.dp)) { Plain(x.note, 13.sp, look.noteInk) }
                }
                Box(Modifier.matchParentSize().lit(Color(0x55FFFFFF), Color(0x55000000), 4.dp, 5.dp, Color(0x22FFFFFF)))
                if (on) {
                    val part by animateFloatAsState((day.t - x.start) / (x.end - x.start).toFloat(), tween(600), label = "part")
                    Box(Modifier.matchParentSize().drawBehind { val e = 4.dp.toPx(); drawRect(Color(0xFF14132E), Offset(e, size.height - e * 3.2f), Size(size.width - 2 * e, e * 2.2f)); drawRect(Gold, Offset(e, size.height - e * 3.2f), Size((size.width - 2 * e) * part, e * 2.2f)); drawRect(Gold, Offset(e / 2, e / 2), Size(size.width - e, size.height - e), style = androidx.compose.ui.graphics.drawscope.Stroke(e)) })
                }
            }
        }
        AnimatedVisibility(open) { Note(act, x) }
    }
}
@Composable fun Fade(content: @Composable (Float) -> Unit) { val a = remember { Animatable(0f) }; LaunchedEffect(Unit) { a.animateTo(1f, tween(400)) }; content(a.value) }
@Composable private fun rememberSaveableKey(k: String) = androidx.compose.runtime.saveable.rememberSaveable(k) { mutableStateOf(false) }

@Composable private fun Note(act: MainActivity, x: Lesson) {
    val look = LocalLook.current; var text by remember(x.key) { mutableStateOf(x.note) }
    LaunchedEffect(text) { if (text != x.note) { delay(350); act.js("note(${JSONObject.quote(x.key)},${JSONObject.quote(text)})") } }
    DisposableEffect(x.key) { onDispose { if (text != x.note) act.js("note(${JSONObject.quote(x.key)},${JSONObject.quote(text)})") } }
    Column(Modifier.fillMaxWidth().background(look.well2).padding(16.dp, 14.dp), Arrangement.spacedBy(8.dp)) {
        if (x.guess.isNotEmpty()) Plain(x.guess, 14.sp, look.ink)
        if (x.desc.isNotEmpty()) Plain(x.where.substringBefore(" (") + ": " + x.desc, 12.sp, look.soft)
        val mine = act.day.whose.isEmpty(); if (mine) { Plain("Note for this class", 13.sp, look.soft); Field(text, "What was taught, or what to bring", Modifier.heightIn(min = 68.dp), false) { text = it.take(600) } }
        if (x.link.isNotEmpty()) BlockButton("Open link", size = 18.sp) { runCatching { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(x.link))) } }
        if (mine) Plain("Only you can see your note. It stays on this device.", 12.sp, look.soft)
        if (mine && act.day.rep) BlockButton("Change this class for everyone", size = 18.sp) { act.js("change(${JSONObject.quote(x.key)})") }
    }
}

@Composable fun Field(value: String, hint: String, modifier: Modifier = Modifier, one: Boolean, onDone: () -> Unit = {}, plain: Boolean = false, phone: Boolean = false, web: Boolean = false, set: (String) -> Unit) {
    val look = LocalLook.current
    BasicTextField(value, set, modifier.fillMaxWidth().clip(rememberNotch(4.dp)).background(look.well).padding(13.dp, 11.dp), textStyle = TextStyle(look.ink, 16.sp, fontFamily = Fig), singleLine = one, cursorBrush = SolidColor(look.ink),
        keyboardOptions = KeyboardOptions(if (web) KeyboardCapitalization.None else if (one && !plain) KeyboardCapitalization.Characters else if (plain) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences, autoCorrect = !one, keyboardType = if (web) androidx.compose.ui.text.input.KeyboardType.Uri else if (phone) androidx.compose.ui.text.input.KeyboardType.Phone else androidx.compose.ui.text.input.KeyboardType.Text, imeAction = if (one) ImeAction.Done else ImeAction.Default), keyboardActions = KeyboardActions(onDone = { onDone() })) { inner -> Box { if (value.isEmpty()) BasicText(hint, style = TextStyle(look.soft, 16.sp, fontFamily = Fig)); inner() } }
}

@Composable fun LeafRow(x: Leaf, next: Boolean) {
    val look = LocalLook.current; val date = LocalDate.parse(x.iso); val c = if (x.exam) Color(0xFFD13220) else if (x.text.contains("no classes", true)) Color(0xFF1F8A3B) else Color(0xFF2F86E0); val f = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).graphicsLayer { alpha = if (x.inDays < 0) .55f else 1f }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Column(Modifier.width(52.dp).clip(rememberNotch(4.dp)).background(look.well).lit(Color.Transparent, Color(0x22000000), 0.dp, 4.dp).padding(bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.fillMaxWidth().background(deepen(c, .86f)).padding(2.dp), Alignment.Center) { Plain(date.format(DateTimeFormatter.ofPattern("MMM", Locale.UK)), 11.5.sp, Color.White, 700) }; Pixel(date.dayOfMonth.toString(), 26.sp) }
        Column(Modifier.weight(1f)) { Plain(x.text, 15.sp, weight = 700); Plain(if (x.till.isNotEmpty()) "Till " + LocalDate.parse(x.till).format(f) else date.format(DateTimeFormatter.ofPattern("EEEE", Locale.UK)), 13.sp, look.soft) }
        if (next) Box(Modifier.clip(rememberNotch(3.dp)).background(Gold).padding(9.dp, 4.dp, 9.dp, 6.dp)) { Pixel(when (x.inDays) { 0 -> "today"; 1 -> "tomorrow"; else -> "in ${x.inDays} days" }, 18.sp, Deep) }
    }
}

/* ---- small windows over everything ---- */
@Composable fun Window(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val k = remember { Animatable(0f) }; LaunchedEffect(Unit) { k.animateTo(1f, spring(.7f, 480f)) }
    androidx.activity.compose.BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Color(0xFF141430).copy(alpha = .6f * k.value.coerceIn(0f, 1f))).clickable(remember { MutableInteractionSource() }, null, onClick = close).systemBarsPadding().imePadding().padding(16.dp), Alignment.Center) {
        Panel(Modifier.widthIn(max = 420.dp).graphicsLayer { scaleX = .86f + .14f * k.value; scaleY = scaleX; alpha = k.value.coerceIn(0f, 1f) }.clickable(remember { MutableInteractionSource() }, null) {}) { Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), content = content) }
    }
}

/** For someone signed in who isn't in our list, a senior say: there is nothing to ask them. */
@Composable fun NotListed(who: String, close: () -> Unit) = Window(close) {
    Pixel("Only for the 2026 batch", 27.sp); Plain("$who isn't in the 2026 batch list, so Timetable, Attendance, Exams and Squads have nothing to show. The rest is open to you.", color = LocalLook.current.soft, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
    BlockButton("Close", Modifier.fillMaxWidth(), fill = Grass, ink = Deep, onClick = close)
}

@Composable fun Login(act: MainActivity, close: () -> Unit) = Window(close) {
    var text by remember { mutableStateOf("") }; var bad by remember { mutableStateOf(false) }; val focus = remember { FocusRequester() }; val shake = remember { Animatable(0f) }; val go = rememberCoroutineScope(); val hap = LocalHapticFeedback.current; val look = LocalLook.current
    fun send() = act.js("login(${JSONObject.quote(text)})") { if (it == "true") close() else { bad = true; hap.performHapticFeedback(HapticFeedbackType.LongPress); go.launch { for (v in listOf(14f, -11f, 7f, -4f, 0f)) shake.animateTo(v, tween(55)) } } }
    Pixel("Your entry number", 30.sp); Plain("There is no password: it only looks up your schedule.", color = look.soft, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
    Field(text, "2026AIB1001", Modifier.graphicsLayer { translationX = shake.value.dp.toPx() }.takesFocus(focus, 200), true, { send() }) { text = it.uppercase().take(12); bad = false }
    AnimatedVisibility(bad) { Plain("That entry number isn't in the 2026 batch list. It looks like 2026AIB1001.", 13.sp, look.rose, 600, Modifier.padding(top = 8.dp)) }
    Spacer(Modifier.height(16.dp)); BlockButton("Continue", Modifier.fillMaxWidth(), Grass, Deep) { send() }
}

/** The app is for people we can put a name to: first the Google account, which can't be skipped (Back leaves the app), then the phone number, which can. */
@Composable fun Gate(act: MainActivity, day: Day) {
    val out = { act.moveTaskToBack(true); Unit }
    if (day.google.isEmpty()) Front(act, "Welcome to campus", "Use your institute account, the one that ends in @iitrpr.ac.in", 0, 2, out) {
        BlockButton(if (act.signing) "Connecting\u2026" else "Continue with Google", Modifier.fillMaxWidth(), Color(0xFF25234D), Color.White, icon = R.drawable.google) { act.google() }
    } else Front(act, "Your phone number", "So others can reach you", 1, 2, out) { PhoneForm(act, "", false, { act.js("skipNumber()") }) {} }
}

/** A block arrow pointing left with a cross in it. */
@Composable private fun Backspace(ink: Color, hole: Color) = androidx.compose.foundation.Canvas(Modifier.size(30.dp, 22.dp)) { val u = size.width / 15
    listOf("....###########", "...############", "..####.####.###", ".######.##.####", "########..#####", "########..#####", ".######.##.####", "..####.####.###", "...############", "....###########").forEachIndexed { y, row -> row.forEachIndexed { x, c ->
        if (c == '#' || x > 4) drawRect(if (c == '#') ink else hole, androidx.compose.ui.geometry.Offset(x * u, y * u), androidx.compose.ui.geometry.Size(u + .5f, u + .5f)) } }
}

/** Asks for the number, or changes it: ten boxes and our own keys, so the phone's keyboard never opens. Indian numbers only. */
@Composable fun ColumnScope.PhoneForm(act: MainActivity, now: String, titled: Boolean = true, skip: (() -> Unit)? = null, done: () -> Unit) {
    var text by remember { mutableStateOf(now.filter { it.isDigit() }.takeLast(10)) }; val look = LocalLook.current; val say = act.numberSay
    val good = text.length == 10 && text[0] in '6'..'9'; val wrong = text.isNotEmpty() && text[0] !in '6'..'9'
    fun send() { if (good) act.number(text) }
    fun key(k: String) { if (act.saving) return; act.numberSay = null; text = if (k == "\u232B") text.dropLast(1) else (text + k).take(10) }
    LaunchedEffect(Unit) { act.numberSay = null }
    LaunchedEffect(say) { if (say == "") { act.numberSay = null; done() } }
    if (titled) Pixel("Your phone number", 30.sp); Plain((if (titled) "So others can reach you. " else "") + "Anyone signed in with an IIT Ropar account can see it on your profile.", color = look.soft, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp), align = if (titled) TextAlign.Start else TextAlign.Center)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Phone number: " + text.toList().joinToString(" ") }, Arrangement.spacedBy(4.dp)) {
        repeat(10) { n -> if (n == 5) Spacer(Modifier.width(5.dp)); val here = n == text.length
            Box(Modifier.weight(1f).aspectRatio(1f).clip(rememberNotch(3.dp)).background(if (here) Gold else if (n < text.length) look.btn else look.well), Alignment.Center) { if (n < text.length) Pixel(text[n].toString(), 22.sp, Color.White) } }
    }
    AnimatedVisibility(wrong || !say.isNullOrEmpty()) { Plain(if (wrong) "Mobile numbers start with 6, 7, 8 or 9." else say.orEmpty(), 13.sp, look.rose, 600, Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center) }
    Column(Modifier.padding(top = 22.dp).align(Alignment.CenterHorizontally), Arrangement.spacedBy(12.dp)) { listOf("123", "456", "789", " 0<").forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { c -> val k = if (c == '<') "\u232B" else c.toString()
        if (c == ' ') Spacer(Modifier.size(62.dp)) else Box(Modifier.press(label = if (c == '<') "Delete the last digit" else k) { key(k) }.size(62.dp).clip(rememberNotch(4.dp)).background(look.well).lit(Color.Transparent, Color(0x33000000), 0.dp, 4.dp).padding(bottom = 4.dp), Alignment.Center) { if (c == '<') Backspace(look.ink, look.well) else Pixel(k, 28.sp) } } } } }
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 4.dp), Arrangement.spacedBy(12.dp)) {
        if (skip != null) BlockButton("Skip", Modifier, look.well, look.ink) { if (!act.saving) skip() }
        BlockButton(if (act.saving) "Saving\u2026" else "Save", Modifier.weight(1f).graphicsLayer { alpha = if (good) 1f else .45f }, Grass, Deep) { send() }
    }
}

@Composable fun Calendar(day: Day, close: () -> Unit, pick: (String) -> Unit) = Window(close) {
    val look = LocalLook.current; var month by remember { mutableStateOf(YearMonth.from(LocalDate.parse(day.iso))) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalLook provides look.copy(headBtn = look.well, headInk = look.ink)) { Step("\u2039", "Previous month") { month = month.minusMonths(1) }; Box(Modifier.weight(1f), Alignment.Center) { Pixel(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)), 24.sp) }; Step("\u203a", "Next month") { month = month.plusMonths(1) } }
    }
    Spacer(Modifier.height(12.dp)); Row { "MTWTFSS".forEach { Plain(it.toString(), 12.sp, look.soft, 600, Modifier.weight(1f), align = TextAlign.Center) } }; Spacer(Modifier.height(5.dp))
    AnimatedContent(month, transitionSpec = { val s = if (targetState > initialState) 1 else -1; (slideInHorizontally { s * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -s * it / 3 } + fadeOut(tween(100))) }, label = "month") { m ->
        val lead = m.atDay(1).dayOfWeek.value - 1
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { for (r in 0 until 6) Row(Modifier.height(40.dp), Arrangement.spacedBy(5.dp)) { for (c in 0 until 7) { val n = r * 7 + c - lead + 1
            if (n !in 1..m.lengthOfMonth()) Spacer(Modifier.weight(1f)) else { val iso = m.atDay(n).toString(); val on = iso == day.iso; Box(Modifier.weight(1f).fillMaxHeight().press { pick(iso) }.clip(rememberNotch(3.dp)).background(if (on) Gold else look.well).semantics { contentDescription = iso }, Alignment.Center) { Plain(n.toString(), 14.sp, if (on) Deep else if (iso == day.today) look.rose else look.ink, 700) } } } } }
    }
    Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BlockButton("Today") { pick(day.today) }; BlockButton("Close", fill = look.trayFrame, onClick = close) }
}
