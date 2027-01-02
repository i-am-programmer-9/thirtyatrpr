package com.thirtyatrpr.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A tile that was tapped: where it was, so its app can grow out of it. */
data class Opened(val tile: Tile, val from: Rect, val grown: Boolean = false)

/** The screens with no tile of their own. */
private val REST = listOf(GEAR, Tile("bath", "Bath", Color(0xFF197BB7), ""), Tile("findtime", "Find a time", Color(0xFF8A54D6), ""), Tile("courses", "Courses", Color(0xFF2F86E0), ""), Tile("person", "Person", Color(0xFFF0559B), ""), Tile("hours", "Gates and gym", Color(0xFF35B44A), ""))
fun iconOf(t: Tile) = if (t.id == "person") "squads" else t.id

/** The campus above these shows people or castles, so they sit lower. */
private val STAGED = listOf("team", "squads", "exams", "person", "settings")
private val NEEDS_ME = listOf("timetable", "attendance", "exams", "squads")

@Composable fun App(act: MainActivity) {
    val day = act.day; val look = lookFor(day.dark)
    var opened by remember { mutableStateOf<Opened?>(null) }
    var asking by remember { mutableStateOf(false) }; var calendar by remember { mutableStateOf(false) }
    val open = { t: Tile, r: Rect -> if (t.id in NEEDS_ME && act.day.me.isEmpty()) asking = true else { if (t.id == "find") act.asked = ""; act.spots[t.id] = r; act.peek(t.id.takeIf { it in OWN && it != "timetable" }); opened = Opened(t, r) } }
    var left by remember { mutableStateOf("") }   // the screen just closed here, until the page has closed it too
    var closing by remember { mutableStateOf(false) }; var lifted by remember { mutableStateOf(false) }
    LaunchedEffect(day.screen) { act.wide(day.screen == "game") }
    BackHandler(day.screen == "web" || day.screen == "game" || day.room == "Go outside") { act.js("back()") }
    CompositionLocalProvider(LocalLook provides look) {
        Box(Modifier.fillMaxSize()) {
            AndroidView({ act.web.apply { layoutParams = android.view.ViewGroup.LayoutParams(-1, -1) } }, Modifier.fillMaxSize())   // without a fixed size the page's vh is 0
            Cover(act, day)
            LaunchedEffect(act.asksFor, day.told, day.ready) { val go = act.asksFor; if (day.told && go != null) { val at = go.substringAfter("map/", ""); if (at.isEmpty() || day.ready) { act.asksFor = null; if (at.isEmpty()) act.js("open('$go')") else act.fly = at } } }
            // "Show on map": the map opens and settles first, then flies to the building.
            LaunchedEffect(act.fly) { act.fly?.let { at -> if (act.day.screen != "map") { act.js("open('map')"); while (act.day.screen != "map") delay(60); delay(1400) }; act.js("place('$at')"); act.fly = null } }
            LaunchedEffect(day.told, lifted) { if (day.told && lifted) { delay(900); if (act.day.screen == "home") act.connect() } }
            // The bars are back as soon as a screen starts to close, so it has its tile to shrink into.
            val gate = lifted && day.told && !BuildConfig.SEM1 && (day.google.isEmpty() || day.askTel); var hold by remember { mutableStateOf(false) }
            // After the last sign-in screen the page looks up what to ask first; nothing else shows until it knows.
            LaunchedEffect(gate) { if (gate) hold = true else if (hold) { delay(500); while (act.day.settling) delay(50); hold = false } }
            val heads = !act.offered && !act.showTour && lifted && !gate && !hold && day.done && day.me.isNotEmpty() && day.screen == "home" && opened == null && act.asksFor == null
            LaunchedEffect(lifted, gate, hold, day.done, day.me, day.screen, opened, act.asksFor) {
                if (lifted && !gate && !hold && day.done && day.me.isNotEmpty() && day.screen == "home" && opened == null && act.asksFor == null && !tourDone(act, day.me) && !act.showTour) {
                    delay(650)
                    if (!act.showTour && opened == null && act.day.screen == "home" && !tourDone(act, act.day.me)) act.showTour = true
                }
            }
            val fronted = gate || hold || day.ask != null
            val shown = lifted && !fronted && (closing || opened == null && (day.screen == "home" || day.screen == left) || !day.told)
            // They are kept, not drawn, behind an open screen: there is nothing left to build when it closes.
            val there by animateFloatAsState(if (shown) 1f else 0f, tween(if (closing) 110 else 170), label = "bars"); val up = there > 0f
            val kept = Modifier.graphicsLayer { alpha = there }.layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { if (up) p.place(0, 0) } }
            AnimatedVisibility(lifted, enter = fadeIn(tween(220)), exit = ExitTransition.None) { Box(kept) { Column { TopBar(act, day) { open(GEAR, it) }; Alarm(act, day.alarm) } } }
            AnimatedVisibility(lifted, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(spring(.82f, 380f)) { it / 2 } + fadeIn(), exit = ExitTransition.None) { Box(kept) { Bottom(act, day, shown, open, { asking = true }, { calendar = true }) } }
            opened?.let { o -> key(o.tile.id) { val gone = { if (act.day.screen == o.tile.id) left = o.tile.id; opened = null; closing = false }; val leave = { closing = true }
                if (o.tile.id == "timetable") Timetable(act, day, o, { calendar = true }, gone, leave) else if (o.tile.id == "map") CampusMap(act, day, o, gone, leave) else if (o.tile.id in OWN) Sheet(act, day, o, gone, leave, if (o.tile.id in STAGED) .46f else .24f) { link ->
                    when (o.tile.id) { "mess" -> Mess(act, day, link, this) { calendar = true }; "exams" -> Exams(act, link, this); "rooms" -> Rooms(act, day, link, this) { calendar = true }; "findtime" -> FindTime(act, link, this); "spectate" -> Spectate(act, day, link, this) { calendar = true }; "courses" -> Courses(act, link, this); "buses" -> Buses(act, day, link, this) { calendar = true }; "resources" -> Resources(act, link, this); "bath" -> Bath(act, link, this); "hours" -> OpenNow(act, link, this); "team" -> Team(act, link, this); "find" -> Find(act, link, this); "person" -> Person(act, link, this); "attendance" -> Attendance(act, link, this); "squads" -> Squads(act, day, link, this) { calendar = true }; else -> Settings(act, day, link, this) { asking = true } }
                } else Grow(act, o, day.screen) { opened = null } } }
            LaunchedEffect(day.screen, opened == null) { if (day.screen != left) left = ""; val now = opened
                if (now != null && !closing && day.screen in OWN && day.screen != left && day.screen != now.tile.id && now.tile.id in OWN) opened = Opened((day.tiles + REST).firstOrNull { it.id == day.screen } ?: GEAR, act.spots[day.screen] ?: now.from, true)   // one screen led to another: it takes the sheet over
                 if (day.screen in OWN && day.screen != left && opened == null) opened = Opened((day.tiles + REST).firstOrNull { it.id == day.screen } ?: GEAR, act.spots[day.screen] ?: Rect.Zero) }   // the page led there itself
            // A newer version is fetched quietly, as soon as the page is up and signed in.
            LaunchedEffect(act.wantUpdate, day.ready, day.google) { val u = act.update; if (u != null && day.ready && day.google.isNotEmpty() && !Updater.ready(act, u)) { delay(4000); act.js("fetchApp()") } }
            act.update?.let { u -> if (!fronted && lifted && day.screen == "home" && opened == null) UpdateCard(act, u) }
            Egg(act)
            act.over?.invoke()
            LaunchedEffect(gate, day.ready) { if (day.ready) act.js("hello($gate)") }
            if (lifted && !gate) day.ask?.let { Setup(act, it) }
            LaunchedEffect(heads) { if (heads) { delay(1200); act.offer() } }
            if (asking) { if (day.google.isEmpty()) Login(act) { asking = false } else NotListed(day.google) { asking = false } }
            if (calendar) Calendar(day, { calendar = false }) { act.js("day('$it')"); calendar = false }
            if (gate) Gate(act, day)
            if (act.showTour && lifted && !gate && !hold && opened == null && day.screen == "home") Tour(act, day) { act.showTour = false }
            Splash(act, day.told || act.failed) { lifted = true }
        }
    }
}

/** A picture of the campus until the living one is drawn. */
@Composable private fun Cover(act: MainActivity, day: Day) {
    val a by animateFloatAsState(if (day.ready) 0f else 1f, tween(500, 150), label = "cover"); if (a == 0f) return
    val last = remember(day.sunUp, day.told) { if (!day.told) null else runCatching { android.graphics.BitmapFactory.decodeFile(act.coverFile(day.sunUp).path)?.asImageBitmap() }.getOrNull() }
    if (last != null) Image(last, null, Modifier.fillMaxSize().alpha(a), contentScale = ContentScale.Crop)
    else Image(painterResource(R.drawable.campus), null, Modifier.fillMaxSize().alpha(a), contentScale = ContentScale.Crop, colorFilter = if (day.sunUp) null else androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFF6A68A8), BlendMode.Modulate))
}

/** The tapped block swells into the page's app, then clears. */
@Composable private fun Grow(act: MainActivity, o: Opened, screen: String, done: () -> Unit) {
    val k = remember { Animatable(0f) }; val clear = remember { Animatable(1f) }; val d = LocalDensity.current; val gone by rememberUpdatedState(done); val here by rememberUpdatedState(screen)
    DisposableEffect(o) { act.hold("grow", true); onDispose { act.hold("grow", false) } }
    LaunchedEffect(o) { launch { delay(170); act.js("open('${o.tile.id}')") }; k.animateTo(1f, spring(.86f, 420f)); var n = 0; while (here != "web" && n++ < 20) delay(16); clear.animateTo(0f, tween(180)); gone() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val top = with(d) { 48.dp.toPx() }; val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat(); val v = k.value
        fun m(a: Float, b: Float) = a + (b - a) * v
        val l = m(o.from.left, 0f); val t = m(o.from.top, top); val r = m(o.from.right, w); val b = m(o.from.bottom, h)
        Box(Modifier.offset { IntOffset(l.roundToInt(), t.roundToInt()) }.size(with(d) { (r - l).coerceAtLeast(0f).toDp() }, with(d) { (b - t).coerceAtLeast(0f).toDp() }).alpha(clear.value).clip(rememberNotch(5.dp)).background(o.tile.color), Alignment.Center) { PixelIcon(o.tile.id, Modifier.size(64.dp)) }
    }
}

@Composable private fun TopBar(act: MainActivity, day: Day, settings: (Rect) -> Unit) {
    var gear by remember { mutableStateOf(Rect.Zero) }
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp, 8.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
        val name = buildAnnotatedString { append("THIRTY"); withStyle(SpanStyle(Gold)) { append("@") }; append("RPR") }
        Box(Modifier.press(sink = 2.dp, label = "THIRTY@RPR") { if (Stickers.whatsapp(act).isEmpty()) act.js("game()") else act.egg = "menu" }) {
            for ((x, y) in listOf(3 to 3, 0 to 3, 3 to 0, -1 to 0, 0 to -1)) BasicText(name.text, Modifier.offset(x.dp * .8f, y.dp * .8f), TextStyle(Deep, 29.sp, fontFamily = Pix))
            BasicText(name, style = TextStyle(Color.White, 29.sp, fontFamily = Pix, shadow = Shadow(Color(0x55000000), Offset(0f, 4f), 6f)))
        }
        if (BuildConfig.SEM1) Box(Modifier.clip(rememberNotch(3.dp)).background(Gold).padding(7.dp, 2.dp, 7.dp, 4.dp)) { Pixel("SEM-1", 16.sp, Deep, maxLines = 1) }
        Spacer(Modifier.weight(1f))
        val tight = PaddingValues(9.dp, 8.dp, 9.dp, 12.dp)
        if (day.rep && day.room.isEmpty()) BlockButton("BR Tools", size = 16.sp, pad = tight) { act.js("open('br')") }
        if (day.room.isNotEmpty()) BlockButton(day.room, fill = LocalLook.current.trayFrame, size = 18.sp, pad = PaddingValues(11.dp, 8.dp, 11.dp, 12.dp)) { act.js("room()") }
        else BlockButton("Names", fill = if (day.names) Gold else LocalLook.current.trayFrame, ink = if (day.names) Deep else Color.White, size = if (day.rep) 16.sp else 18.sp, pad = if (day.rep) tight else PaddingValues(11.dp, 8.dp, 11.dp, 12.dp)) { act.js("names()") }
        Box(Modifier.onGloballyPositioned { gear = it.boundsInRoot(); act.spots["settings"] = gear }.press(label = "Settings") { settings(gear) }.clip(rememberNotch(4.dp)).background(Color(0xFFC9D0E4)).lit().padding(8.dp, 8.dp, 8.dp, 11.dp).semantics { contentDescription = "Settings" }) { PixelIcon("settings", Modifier.size(24.dp)) }
    }
}

private var alarmTall by mutableIntStateOf(0)
/** Something serious enough to stand over everything, in red, till it stops mattering. */
@Composable private fun Alarm(act: MainActivity, l: List<Pair<String, String>>) {
    if (l.isEmpty()) { SideEffect { alarmTall = 0 }; return }
    Column(Modifier.fillMaxWidth().onSizeChanged { alarmTall = it.height }.padding(10.dp, 0.dp, 10.dp, 6.dp), Arrangement.spacedBy(8.dp)) { l.forEach { (head, say) ->
        Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min).press(label = "$head. $say") { act.js("open('timetable')") }.clip(rememberNotch(6.dp)).background(Color(0xFFD92B1C))) {
            Row(Modifier.fillMaxWidth().padding(14.dp, 13.dp, 14.dp, 18.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) { PixelIcon("alert", Modifier.size(46.dp)); Column(Modifier.weight(1f)) { Pixel(head, 25.sp, Color.White); Spacer(Modifier.height(4.dp)); Plain(say, 14.5.sp, Color(0xFFFFE9BD), 700) } }
            Box(Modifier.matchParentSize().lit(Color(0xFFFF6A55), Color(0xFF9C1408), 5.dp, 6.dp)) } } }
}

/** The day card and the tiles: one piece you can pull down to see the whole campus. */
@Composable private fun Bottom(act: MainActivity, day: Day, up: Boolean, open: (Tile, Rect) -> Unit, login: () -> Unit, calendar: () -> Unit) {
    val d = LocalDensity.current; val hap = LocalHapticFeedback.current; val go = rememberCoroutineScope(); val drop = remember { Animatable(0f) }; var tall by remember { mutableIntStateOf(0) }; var top by remember { mutableFloatStateOf(0f) }
    val bar = WindowInsets.navigationBars.getBottom(d); val far = (tall - with(d) { 62.dp.toPx() } - bar).coerceAtLeast(0f); var down by remember { mutableStateOf(false) }; var still by remember { mutableIntStateOf(0) }; val screenH = act.resources.displayMetrics
    fun settle(to: Boolean, v: Float = 0f) { if (to != down) hap.performHapticFeedback(HapticFeedbackType.LongPress); down = to; act.hold("card", true); go.launch { drop.animateTo(if (to) far else 0f, spring(.78f, Spring.StiffnessMediumLow), v); act.hold("card", false); still++ } }
    LaunchedEffect(still, tall, day.told, day.ready, top, up, alarmTall) { if (up && day.told && tall > 0) act.js("free(${(with(d) { WindowInsets_top(act) } / d.density + 56 + alarmTall / d.density).roundToInt()},${((top + if (down) far else 0f) / d.density).roundToInt()})") }
    BackHandler(down && up) { settle(false) }
    val drag = rememberDraggableState { dy -> go.launch { drop.snapTo((drop.value + dy).coerceIn(-40f, far)) } }
    Column(Modifier.fillMaxWidth().onSizeChanged { tall = it.height }.onGloballyPositioned { if (drop.value == 0f) top = it.boundsInRoot().top }.graphicsLayer { translationY = drop.value }
        .draggable(drag, Orientation.Vertical, onDragStarted = { act.hold("card", true) }, onDragStopped = { v -> settle(if (kotlin.math.abs(v) > 900) v > 0 else drop.value > far * .4f, v) })
        .padding(10.dp, 0.dp, 10.dp, 8.dp).navigationBarsPadding(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        // A phone on its side has no height for one above the other: the day and the apps stand side by side, below the bar at the top.
        val size = androidx.compose.ui.platform.LocalConfiguration.current; val low = size.screenHeightDp < 480 && size.screenWidthDp > size.screenHeightDp
        val dayCard = @Composable { m: Modifier -> Box(m.solid(act, "card")) { Card(act, day, down, login, calendar) { settle(!down) } } }
        val apps = @Composable { m: Modifier -> Box(m.solid(act, "tray").pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); act.hold("touch", true); try { do { val e = awaitPointerEvent(PointerEventPass.Final) } while (e.changes.any { it.pressed }) } finally { go.launch { delay(260); act.hold("touch", false) } } } }) { Tray(act, day, low, open) } }
        if (low) Row(Modifier.widthIn(max = 900.dp).heightIn(max = (size.screenHeightDp - 128).dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) { Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { dayCard(Modifier) }; apps(Modifier.weight(1f)) }
        else { dayCard(Modifier.widthIn(max = 560.dp)); apps(Modifier) }
    }
}
/** Where a card lies over the campus, in the page's pixels: the page needn't paint behind it. */
private fun Modifier.solid(act: MainActivity, id: String) = onGloballyPositioned { val r = it.boundsInRoot(); val d = act.resources.displayMetrics.density; act.cards[id] = "[${r.left / d},${r.top / d},${r.right / d},${r.bottom / d}]" }
private fun WindowInsets_top(act: MainActivity): Float = act.window.decorView.rootWindowInsets?.let { @Suppress("DEPRECATION") it.systemWindowInsetTop.toFloat() } ?: 0f

@Composable private fun Card(act: MainActivity, day: Day, down: Boolean, login: () -> Unit, calendar: () -> Unit, fold: () -> Unit) {
    val look = LocalLook.current
    Panel(Modifier.fillMaxWidth()) {
        Column {
            Column(Modifier.fillMaxWidth().background(look.head).padding(14.dp, 7.dp, 14.dp, 9.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).press(sink = 0.dp, label = if (down) "Bring the day card back" else "See the whole map", onClick = fold).padding(24.dp, 2.dp, 24.dp, 6.dp).size(44.dp, 4.dp).clip(rememberNotch(1.dp)).background(look.headInk.copy(alpha = .45f)))
                if (day.hello.isNotEmpty()) Plain(day.hello, 14.sp, look.headInk, 700)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        day.clock.ifEmpty { "\u2013:\u2013\u2013" }.let { if (act.sliding) Pixel(it, 34.sp, look.clock, maxLines = 1) else Rolling(it, look.clock) }
                        if (day.weather.isNotEmpty()) Fitting(listOf(day.weather + ", " + day.wind.replaceFirstChar { it.lowercase() }, day.weather + ", " + day.wind.substringBefore(",").replaceFirstChar { it.lowercase() }, day.weather).filter { !it.endsWith(", ") }, 12.5.sp, look.headInk, 600, Modifier.press(sink = 1.dp, label = "Try another sky") { act.js("sky()") })
                    }
                    Step("\u2039", "Previous day") { act.js("day('${shift(day.iso, -1)}')") }
                    Box(Modifier.widthIn(min = 84.dp).press(sink = 1.dp, label = "Pick a date") { if (day.iso.isNotEmpty()) calendar() }.padding(6.dp, 9.dp), Alignment.Center) { Pixel(day.name.ifEmpty { "Today" }, 21.sp, look.headInk, maxLines = 1) }
                    Step("\u203a", "Next day") { act.js("day('${shift(day.iso, 1)}')") }
                }
            }
            Column(Modifier.padding(14.dp, 10.dp, 14.dp, 12.dp)) {
                day.news?.let { (head, by) -> Row(Modifier.fillMaxWidth().press(label = "Announcement: $head") { act.js("open('news')") }.clip(rememberNotch(4.dp)).background(Color(0xFFFFC21A)).padding(12.dp, 8.dp, 12.dp, 10.dp), Arrangement.spacedBy(11.dp), Alignment.CenterVertically) {
                    PixelIcon("news", Modifier.size(28.dp)); Column(Modifier.weight(1f)) { Pixel(head, 20.sp, Deep); Plain(by, 12.5.sp, Deep, 600) } }; Spacer(Modifier.height(11.dp)) }
                AnimatedContent(Triple(day.title, day.lines, day.acts), transitionSpec = { (fadeIn(tween(200)) + slideInVertically { it / 5 }) togetherWith fadeOut(tween(110)) }, contentKey = { it.first.replace(Regex("\\d+"), "") }, label = "now") { (title, lines, acts) ->
                    Column(Modifier.fillMaxWidth()) {
                        if (act.failed) { Pixel("No connection", 27.sp); Plain("The campus needs the internet the first time.", color = look.soft); Spacer(Modifier.height(9.dp)); BlockButton("Try again") { act.reload() } }
                        else {
                            Pixel(title, 27.sp); lines.forEach { Plain(it, color = look.soft, modifier = Modifier.padding(top = 3.dp)) }
                            acts.forEachIndexed { i, a ->
                                Spacer(Modifier.height(9.dp))
                                val go = { if (day.me.isEmpty()) login() else act.js("act($i)") }
                                // something left for you to do never looks like a button that only shows something
                                if (a.contains("elective", ignoreCase = true)) Row(Modifier.fillMaxWidth().padding(top = 4.dp).onGloballyPositioned { act.spots["elective"] = it.boundsInRoot() }.press(label = a) { go() }.clip(rememberNotch(5.dp)).background(Color(0xFFFFC21A)).lit(Color(0x66FFFFFF), Color(0x33000000), 4.dp, 5.dp).padding(14.dp, 11.dp, 14.dp, 15.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                                    PixelIcon("courses", Modifier.size(34.dp)); Column(Modifier.weight(1f)) { Pixel("Pick your elective", 23.sp, Deep); Plain("It's missing from your timetable", 13.5.sp, Deep, 600) }; Pixel("\u203a", 30.sp, Deep) }
                                else BlockButton(a) { go() }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp)); Track(act, day)
                AnimatedVisibility(!day.live && day.told) { Box(Modifier.padding(top = 8.dp)) { BlockButton("Back to now", size = 18.sp, pad = PaddingValues(12.dp, 7.dp, 12.dp, 11.dp)) { act.js("now()") } } }
            }
        }
    }
}
@Composable fun Step(s: String, label: String, onClick: () -> Unit) = Box(Modifier.press(label = label, onClick = onClick).size(38.dp).clip(rememberNotch(4.dp)).background(LocalLook.current.headBtn).semantics { contentDescription = label }, Alignment.Center) { Pixel(s, 27.sp, LocalLook.current.headInk, Modifier.offset(y = (-2).dp)) }

/** Each digit rolls to the next one. They are counted from the end, so 12:59 to 1:00 moves no letter along, and AM or PM never rolls. */
@Composable private fun Rolling(text: String, color: Color) = Row { val cut = text.indexOf(' ').let { if (it < 0) text.length else it }; text.take(cut).forEachIndexed { i, c -> key(cut - i) { AnimatedContent(c, transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) }, label = "digit") { Pixel(it.toString(), 34.sp, color) } } }; Pixel(text.drop(cut), 34.sp, color, maxLines = 1) }

/** The day as a strip of classes; the sun runs along it, and pulling it moves the day on the campus too. */
@Composable fun Track(act: MainActivity, day: Day, gold: List<Pair<Int, Int>>? = null) {
    val look = LocalLook.current; val hap = LocalHapticFeedback.current; var held by remember { mutableStateOf<Float?>(null) }; var drag by remember { mutableStateOf(false) }; val go = rememberCoroutineScope(); var w by remember { mutableIntStateOf(1) }; val span = (day.to - day.from).toFloat()
    val at by animateFloatAsState(held ?: ((day.t - day.from) / span).coerceIn(0f, 1f), if (drag) snap() else spring(1f, 700f), label = "sun")
    val now by rememberUpdatedState(day)
    fun five(f: Float) = ((now.from + f * span) / 5).roundToInt() * 5
    // The sun stays under the finger; the campus hears of it once a frame and glides after it.
    LaunchedEffect(Unit) { var last = -1f; while (true) { snapshotFlow { held }.first { it != null && it != last }?.let { last = it; act.js("time(${now.from + it * span},[${if (gold == null) act.cards.values.joinToString(",") else ""}])") }; withFrameNanos { } } }
    fun let() { val end = held ?: return; go.launch { withTimeoutOrNull(900) { snapshotFlow { now.t }.first { it == five(end) } }; if (!drag && held == end) held = null } }   // waits for the campus to say the same time, so the sun doesn't jump back
    fun send(x: Float) { val f = (x / w).coerceIn(0f, 1f); val m = five(f); val was = held?.let { five(it) }; held = f; if (m != was) { if (now.items.any { it.start == m || it.end == m }) hap.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    Box(Modifier.fillMaxWidth().height(36.dp).onSizeChanged { w = it.width }.semantics { contentDescription = "Time of day, " + day.clock }.pointerInput(Unit) {
        awaitEachGesture { val p = awaitFirstDown(); var ok = true
            if (gold == null) { send(p.position.x); p.consume() } else {   // inside a list that scrolls: a finger moving up or down is scrolling, not setting the time
                val s = awaitHorizontalTouchSlopOrCancellation(p.id) { c, _ -> c.consume() }
                if (s != null) send(s.position.x) else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) send(p.position.x) else ok = false
            }
            if (ok) { horizontalDrag(p.id) { drag = true; act.sliding = true; send(it.position.x); it.consume() }; drag = false; act.sliding = false; act.js("timed()"); let() } }
    }, Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(17.dp).clip(rememberNotch(3.dp)).background(if (gold == null) look.track else look.rail).drawBehind {
            gold?.forEach { (a, b) -> val x = ((a - day.from) / span).coerceIn(0f, 1f) * size.width; val e = ((b - day.from) / span).coerceIn(0f, 1f) * size.width; drawRect(Gold, Offset(x, 0f), Size(e - x, size.height)); drawRect(Color(0x55FFFFFF), Offset(x, 0f), Size(e - x, 4.dp.toPx())) }
            if (gold == null) day.items.forEach { val x = (it.start - day.from) / span * size.width; val e = (it.end - day.from) / span * size.width; drawRect(it.color, Offset(x + 1f, 0f), Size(e - x - 2f, size.height)); drawRect(Color(0x55FFFFFF), Offset(x + 1f, 0f), Size(e - x - 2f, 4.dp.toPx())); drawRect(Color(0x33000000), Offset(x + 1f, size.height - 4.dp.toPx()), Size(e - x - 2f, 4.dp.toPx())) }
        })
        Box(Modifier.offset { IntOffset((at * w - 18.dp.toPx()).roundToInt().coerceIn(-(6.dp.roundToPx()), w - 30.dp.roundToPx()), 0) }.size(36.dp).clip(rememberNotch(4.dp)).background(Deep).padding(4.dp)) { PixelIcon(if (day.sunUp) "sun" else "moon", Modifier.fillMaxSize()) }
    }
}

@Composable private fun Tray(act: MainActivity, day: Day, beside: Boolean, open: (Tile, Rect) -> Unit) {
    val look = LocalLook.current
    val wide = if (beside) 400 else androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp; val tiles = if (wide < 600) day.tiles.filter { it.id != "hours" } else day.tiles; val n = tiles.size
    // Four in a row on a phone; a tablet has room for half of them in each row, or for all in one.
    val per = if (wide < 600) 4 else if (n * 88 + 36 <= wide) n else (n + 1) / 2
    Panel((if (wide < 600) Modifier.fillMaxWidth() else Modifier.width((per * 88 + 16).dp)).onGloballyPositioned { act.spots["tray"] = it.boundsInRoot() }, look.trayFrame, look.tray) {
        Column(Modifier.padding(4.dp, if (beside) 9.dp else 12.dp, 4.dp, if (beside) 7.dp else 10.dp), Arrangement.spacedBy(if (beside) 4.dp else 9.dp)) { tiles.chunked(per).forEachIndexed { r, row -> Row(Modifier.fillMaxWidth(), Arrangement.Center) { row.forEachIndexed { c, t -> TileView(act, t, r * per + c, if (wide < 600) Modifier.weight(1f) else Modifier.width(88.dp), open) } } } }
    }
}

@Composable private fun TileView(act: MainActivity, t: Tile, i: Int, modifier: Modifier, open: (Tile, Rect) -> Unit) {
    var at by remember { mutableStateOf(Rect.Zero) }; val hap = LocalHapticFeedback.current; val touch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val down by touch.collectIsPressed(); val sink by animateFloatAsState(if (down) 1f else 0f, spring(.4f, 900f), label = "sink"); val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(i * 22L); rise.animateTo(1f, spring(.62f, 420f)) }
    Column(modifier.graphicsLayer { alpha = rise.value.coerceIn(0f, 1f); translationY = (1 - rise.value) * 26.dp.toPx() }
        .then(Modifier.semantics { contentDescription = t.name + if (t.badge.isNotEmpty()) ", " + t.badge else "" }).clickableTile(touch) { hap.performHapticFeedback(HapticFeedbackType.LongPress); open(t, at) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.TopCenter) {
            Box(Modifier.size(52.dp, 57.dp).onGloballyPositioned { at = it.boundsInRoot(); act.spots[t.id] = at }.clip(rememberNotch(5.dp)).background(deepen(t.color, .58f))) {
                Box(Modifier.offset(y = 4.dp * sink).size(52.dp).clip(rememberNotch(5.dp)).background(t.color).lit(Color(0x66FFFFFF), Color.Transparent, 4.dp, 0.dp, Color(0x33FFFFFF)).padding(8.dp)) { PixelIcon(t.id, Modifier.fillMaxSize()) }
            }
            if (t.badge.isNotEmpty()) { val gold = t.id == "exams"; Box(Modifier.offset(16.dp, (-7).dp).clip(rememberNotch(3.dp)).background(if (gold) Gold else Color(0xFFD13220)).padding(6.dp, 2.dp, 6.dp, 4.dp)) { Pixel(t.badge, 16.sp, if (gold) Deep else Color.White, maxLines = 1) } }
        }
        Spacer(Modifier.height(5.dp)); Plain(t.name, 12.sp, Color.White, 700, maxLines = 1)
    }
}
