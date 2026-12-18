package com.example.flock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** v132: where the day's entry stands, for the Entry button */
enum class EntryState { PENDING, DONE, EDITED }

/**
 * v132: the Entry button floats over the page (no Entry tab). Not entered yet: the full button with an amber dot. Entered: a
 * small round button. Changed again after it was first saved that day: the small button turns blue.
 */
@Composable
fun EntryFab(state: EntryState, onOpen: () -> Unit) {
    if (state == EntryState.PENDING) Box {
        Row(Modifier.background(Color.White, RoundedCornerShape(28.dp)).clickable { onOpen() }
            .padding(horizontal = 22.dp, vertical = 16.dp).testTag("entry_fab"), verticalAlignment = Alignment.CenterVertically) {
            Text("✏️", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text("Entry", style = MaterialTheme.typography.titleMedium, color = Color.Black)
        }
        Box(Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(16.dp)
            .background(Amber, CircleShape).border(3.dp, Color.Black, CircleShape).testTag("entry_pending"))
    } else Box(Modifier.size(52.dp).background(if (state == EntryState.EDITED) CalmBlue else CalmGreen, CircleShape).clickable { onOpen() }
        .testTag(if (state == EntryState.EDITED) "entry_fab_edited" else "entry_fab_done"), contentAlignment = Alignment.Center) {
        Text("✏️", style = MaterialTheme.typography.titleMedium)
    }
}

val CalmGreen = Color(0xFF5BD38A)
val CalmBlue = Color(0xFF7CB4F0)
val CalmGrey = Color(0xFF6B7178)
val Amber = Color(0xFFF2A93B)

/** The row over the entry form: back to the page. */
@Composable
fun EntryTopRow(onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("✕", style = MaterialTheme.typography.titleLarge, color = Color.White,
            modifier = Modifier.clickable { onClose() }.padding(12.dp).testTag("entry_close"))
        Text("Entry", style = MaterialTheme.typography.titleMedium, color = Color.White)
        SecondWord("एंट्री", Modifier.padding(start = 8.dp))
    }
}

/**
 * next-ui: the second language, small, next to the important words (names, headings, buttons) — never on numbers.
 * Kept per phone; Hindi for now ("" when off).
 */
object SecondLang {
    private val hi = mapOf(
        "Birds" to "पक्षी", "Feed" to "दाना", "Air" to "हवा", "Water" to "पानी", "Lifting" to "उठान", "Graphs" to "ग्राफ़", "Graphs & analysis" to "ग्राफ़ और विश्लेषण", "Birds & weather" to "पक्षी और मौसम",
        "House" to "घर", "Floor" to "फ़र्श", "Weather & sensors" to "मौसम और सेंसर", "Litter" to "बिछावन", "Density" to "घनत्व",
        "Entry" to "एंट्री", "Basic" to "सरल", "Advanced" to "पूरा", "Do now" to "अभी करें", "Dead" to "मृत", "Weight" to "वज़न",
        "Feed used" to "दाना खपत", "Barricades" to "बैरिकेड")
    fun on(ctx: android.content.Context) = ctx.getSharedPreferences("next_ui", 0).getBoolean("second_on", true)
    fun of(word: String): String = hi[word] ?: ""
}

@Composable
fun SecondWord(word: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (word.isBlank() || !SecondLang.on(ctx)) return
    Text(word, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), modifier = modifier)
}

/** v132: one Basic / Advanced for the whole app, kept on this phone. */
object ViewMode {
    fun advanced(ctx: android.content.Context) = ctx.getSharedPreferences("next_ui", 0).getBoolean("adv_all", false)
    fun set(ctx: android.content.Context, adv: Boolean) = ctx.getSharedPreferences("next_ui", 0).edit().putBoolean("adv_all", adv).apply()
}

/** Advanced on (the whole page shows its breakdowns, the own curve too) */
val LocalAdvanced = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun rememberAdvanced(): androidx.compose.runtime.MutableState<Boolean> {
    val ctx = LocalContext.current
    return remember { mutableStateOf(ViewMode.advanced(ctx)) }
}

/** The one Basic / Advanced switch: two words, the chosen one on white; no outline. */
@Composable
fun ModeSwitch(adv: androidx.compose.runtime.MutableState<Boolean>, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(modifier.background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).padding(3.dp).testTag("mode_switch")) {
        listOf(false to "Basic", true to "Advanced").forEach { (a, w) ->
            Text(w, style = MaterialTheme.typography.labelLarge, color = if (adv.value == a) Color.Black else Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.background(if (adv.value == a) Color.White else Color.Transparent, RoundedCornerShape(16.dp))
                    .clickable { adv.value = a; ViewMode.set(ctx, a) }.padding(horizontal = 14.dp, vertical = 6.dp).testTag("mode_" + w.lowercase()))
        }
    }
}

/** A group's heading over several cards: the name, big and white, the second language under it. */
@Composable
fun SectionHead(title: String) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1)
        SecondWord(SecondLang.of(title))
    }
}

/**
 * v132: the days of the flock as dots with their numbers, along the bottom: green entered, amber gone by and not entered,
 * grey to come; today ringed, the day shown filled white. Tap a day to open it; it scrolls to the day shown.
 */
@Composable
fun DayDots(days: Int, selected: Int, today: Int, entered: Set<Int>, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(selected) { state.animateScrollToItem((selected - 3).coerceAtLeast(0)) }
    androidx.compose.foundation.lazy.LazyRow(modifier.fillMaxWidth().background(Color.Black).padding(vertical = 6.dp).testTag("day_dots"), state = state,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
        items(days + 1) { d ->
            val on = d == selected
            val c = when { d in entered -> CalmGreen; d < today -> Amber; d == today -> Color.White; else -> CalmGrey }
            Box(Modifier.size(36.dp).background(if (on) Color.White else c.copy(alpha = 0.22f), CircleShape)
                .then(if (d == today && !on) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                .clickable { onSelect(d) }.testTag("day_dot_$d"), contentAlignment = Alignment.Center) {
                Text(d.toString(), style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = if (on) Color.Black else if (d > today) Color.White.copy(alpha = 0.6f) else Color.White)
            }
        }
    }
}

@Suppress("unused") private val keepHeight = Modifier.height(0.dp)
