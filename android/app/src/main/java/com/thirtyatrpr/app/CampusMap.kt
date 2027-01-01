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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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

private val KINDS = listOf("Hostels" to Color(0xFFF0559B), "Eat" to Color(0xFFFF8A1F), "Study" to Color(0xFF2F86E0), "Play" to Color(0xFF35B44A), "Around campus" to Color(0xFF8A54D6))

/** The campus is the map and fills the screen. Tap a building or search, and a card says how far it is and walks you there. */
@Composable fun CampusMap(act: MainActivity, day: Day, o: Opened, gone: () -> Unit, leave: () -> Unit) {
    val d = act.panes["map"]?.d; val look = LocalLook.current; val den = LocalDensity.current; val go = rememberCoroutineScope(); val keys = androidx.compose.ui.platform.LocalFocusManager.current; val hap = LocalHapticFeedback.current
    var q by remember { mutableStateOf("") }; var start by remember { mutableStateOf(false) }; var list by remember { mutableStateOf(false) }; var only by remember { mutableStateOf("") }; var leaving by remember { mutableStateOf(false) }
    val k = remember { Animatable(0f) }; val focus = remember { FocusRequester() }; val done by rememberUpdatedState(gone)
    val to = d?.optString("to").orEmpty(); val all = d?.list("all").orEmpty()
    fun shut() { keys.clearFocus(); list = false; start = false; q = "" }
    fun show(call: String) { shut(); act.js(call) }
    fun close() { if (leaving) return; leaving = true; keys.clearFocus(); leave(); act.js("home()"); go.launch { k.animateTo(0f, tween(170)); done() } }
    fun back() = when { list -> shut(); day.deep -> act.js("back()"); to.isNotEmpty() -> act.js("place('')"); else -> close() }
    val room = WindowInsets.statusBars.getTop(den) / den.density
    LaunchedEffect(Unit) { hap.performHapticFeedback(HapticFeedbackType.TextHandleMove); val h = act.web.height / den.density; act.js("free(${(room + 116).roundToInt()},${(h - 190).roundToInt()})"); if (act.day.screen != "map") act.js("open('map')"); k.animateTo(1f, spring(.82f, 380f)) }
    val tall = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp; val was = remember { intArrayOf(tall) }
    LaunchedEffect(tall) { if (was[0] == tall) return@LaunchedEffect; was[0] = tall; delay(250); act.js("free(${(room + 116).roundToInt()},${(act.web.height / den.density - 190).roundToInt()})") }   // the phone was turned
    var reached by remember { mutableStateOf(false) }
    LaunchedEffect(day.screen) { if (day.screen == "map") reached = true else if (reached && !leaving && day.screen == "home") { delay(250); if (act.day.screen == "home") close() } else if (reached && !leaving && day.screen !in OWN) done() }
    androidx.activity.compose.BackHandler(!leaving) { back() }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = k.value.coerceIn(0f, 1f) }) {
        // What the campus can't show: every place by name.
        AnimatedVisibility(list, enter = fadeIn(tween(140)), exit = fadeOut(tween(140))) { Box(Modifier.fillMaxSize().background(look.card).clickable(remember { MutableInteractionSource() }, null) {}) {
            Box(Modifier.fillMaxWidth().height((room + 2).dp).background(Deep))
            Column(Modifier.padding(top = (room + 66).dp)) { Places(act, d, all, q, start) { show(it) } }
        } }
        Column(Modifier.graphicsLayer { translationY = (k.value - 1) * 120.dp.toPx() }.statusBarsPadding().padding(12.dp, 6.dp)) {
            Panel(Modifier.fillMaxWidth().solid(), foot = 5.dp) { Row(Modifier.padding(6.dp, 5.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                CompositionLocalProvider(LocalLook provides look.copy(headBtn = look.well, headInk = look.ink)) { Step("\u2039", if (list || day.deep) "Back" else "Close the map") { if (list || day.deep) back() else close() } }
                Field(q, if (start) "Start from where?" else "Search the campus", Modifier.weight(1f).focusRequester(focus).onFocusChanged { if (it.isFocused) list = true }, one = true, plain = true, onDone = { all.firstOrNull { it.fits(q) }?.takeIf { q.isNotBlank() }?.let { show((if (start) "from('" else "place('") + it.getString("id") + "')") } ?: keys.clearFocus() }) { q = it }
                if (list) CompositionLocalProvider(LocalLook provides look.copy(headBtn = look.well, headInk = look.ink)) { Step("\u00d7", "Clear") { if (q.isEmpty()) shut() else q = "" } }
            } }
            if (!list) Row(Modifier.padding(top = 9.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) { KINDS.forEach { (name, c) -> val on = only == name
                Box(Modifier.semantics { selected = on }.press(label = if (on) "Show every name" else "Show only $name") { only = if (on) "" else name; act.js("only('$only')") }.clip(rememberNotch(4.dp)).background(if (on) Gold else look.card).lit(Color.Transparent, Color(0x33000000), 0.dp, 4.dp).padding(10.dp, 7.dp, 11.dp, 11.dp)) {
                    Row(Modifier, Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Box(Modifier.size(11.dp).clip(rememberNotch(2.dp)).background(c)); Plain(name, 13.5.sp, if (on) Deep else look.ink, 700, maxLines = 1) } } } }
        }
        if (!list) Column(Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = (1 - k.value) * 160.dp.toPx() }.navigationBarsPadding().padding(12.dp, 0.dp, 12.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.End) {
            Box(Modifier.press(label = "Show where I am") { show("tap({act:'here'})") }.clip(rememberNotch(5.dp)).background(look.card).lit(Color.Transparent, Color(0x44000000), 0.dp, 5.dp).padding(12.dp, 11.dp, 12.dp, 16.dp).semantics { contentDescription = "Show where I am" }) { Aim(if (d?.optBoolean("here") == true) Color(0xFF2F86E0) else look.ink) }
            val say = d?.optString("say").orEmpty()
            AnimatedContent(to, transitionSpec = { (fadeIn(tween(160)) + androidx.compose.animation.slideInVertically(spring(.8f, 420f)) { it / 3 }) togetherWith fadeOut(tween(90)) }, label = "place") { name ->
                Panel(Modifier.fillMaxWidth().solid()) { Column(Modifier.fillMaxWidth().padding(14.dp, 11.dp, 14.dp, 13.dp)) {
                    if (name.isEmpty()) { Pixel("Tap any building", 24.sp); Plain(say.ifEmpty { "You'll see how far it is, and can watch the way there." }, color = look.soft) }
                    else {
                        Row(verticalAlignment = Alignment.CenterVertically) { Pixel(name, 27.sp, modifier = Modifier.weight(1f)); Box(Modifier.press(label = "Close this place") { act.js("place('')") }.padding(10.dp, 2.dp).semantics { contentDescription = "Close this place" }) { Pixel("\u00d7", 28.sp, look.soft) } }
                        val far = d?.optString("far").orEmpty(); val from = d?.optString("from").orEmpty(); if (far.isNotEmpty()) Plain(far, 15.sp, weight = 700); if (say.isNotEmpty()) Plain(say, 13.sp, look.soft)
                        Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
                            if (d?.optBoolean("ok") == true) BlockButton("Walk there") { show("tap({act:'walk'})") }
                            BlockButton(if (from.isEmpty()) "Choose a start" else "From $from", Modifier.weight(1f, false), fill = look.trayFrame, size = 18.sp) { start = true; q = ""; list = true }
                        }
                    }
                } }
            }
        }
    }
}
/** Touches stop here instead of reaching the campus behind. */
private fun Modifier.solid() = pointerInput(Unit) { detectTapGestures { } }
private fun JSONObject.fits(q: String) = getString("name").contains(q.trim(), true) || getString("also").contains(q.trim(), true)

/** A target, for "where am I". */
@Composable private fun Aim(c: Color) = androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
    val s = size.width / 12f; fun r(x: Int, y: Int, w: Int, h: Int) = drawRect(c, Offset(x * s, y * s), Size(w * s, h * s))
    r(5, 0, 2, 2); r(5, 10, 2, 2); r(0, 5, 2, 2); r(10, 5, 2, 2); r(4, 2, 4, 1); r(4, 9, 4, 1); r(2, 4, 1, 4); r(9, 4, 1, 4); r(3, 3, 1, 1); r(8, 3, 1, 1); r(3, 8, 1, 1); r(8, 8, 1, 1); r(5, 5, 2, 2)
}

@Composable private fun Places(act: MainActivity, d: JSONObject?, all: List<JSONObject>, q: String, start: Boolean, show: (String) -> Unit) {
    val look = LocalLook.current; val l = all.filter { q.isBlank() || it.fits(q) }; val chosen = d?.optString(if (start) "a" else "b")
    Rows(act, Modifier) {
        if (start && q.isBlank()) item { Hit("map", Color(0xFF2F86E0), "Where I am", "Uses this phone's location") { show("tap({act:'here'})") } }
        if (l.isEmpty() && all.isNotEmpty()) item { Plain("No place by that name.", color = look.soft) }
        KINDS.forEach { (kind, c) -> val some = l.filter { it.getString("kind") == kind }
            if (some.isNotEmpty()) item(key = kind) { Heading(kind); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { some.forEach { x -> val id = x.getString("id"); val on = id == chosen
                Row(Modifier.press { show((if (start) "from('" else "place('") + id + "')") }.clip(rememberNotch(4.dp)).background(if (on) Gold else look.well).lit(Color.Transparent, Color(0x22000000), 0.dp, 4.dp).padding(10.dp, 8.dp, 11.dp, 12.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(c)); Plain(x.getString("name"), 14.sp, if (on) Deep else look.ink, 700, maxLines = 1) } } } }
        }
        if (q.isBlank() && !start) {
            item { Heading("Where it comes from"); Plain("Your location is only used on this phone, and is never sent to us. Weather by Open-Meteo. The land around the campus comes from ESA WorldCover 2021 (CC BY 4.0, contains modified Copernicus Sentinel data) and the hills from Terrain Tiles.", 13.sp, look.soft) }
        }
    }
}
