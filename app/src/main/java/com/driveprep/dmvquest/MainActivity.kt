package com.driveprep.dmvquest

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items as gridItems
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.min
import kotlin.random.Random

// ---------- Palette ----------
val Navy = Color(0xFF0B1F3A)
val Navy2 = Color(0xFF12325E)
val Gold = Color(0xFFFFC53D)
val Teal = Color(0xFF0E7C7B)
val Cream = Color(0xFFF6F3EC)
val Ink = Color(0xFF16233A)
val Muted = Color(0xFF6B7686)
val Good = Color(0xFF2E9E5B)
val Bad = Color(0xFFD64545)
val CardLight = Color(0xFFFFFFFF)
val HairlineLight = Color(0xFFE4DECF)
val DarkBg = Color(0xFF0A1626)
val DarkCard = Color(0xFF12233C)
val DarkText = Color(0xFFF2EFE6)
val HairlineDark = Color(0xFF243A5C)
// Tabular figures for metrics, timers and scores
val Tnum = TextStyle(fontFeatureSettings = "tnum")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

// ---------- Persistent store ----------
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("driveprep", Context.MODE_PRIVATE)
    var onboarded = prefs.getBoolean("onboarded", false)
    var goal = prefs.getString("goal", "First permit") ?: "First permit"
    var dailyGoal = prefs.getInt("dailyGoal", 20)
    var dark = prefs.getBoolean("dark", false)
    var haptics = prefs.getBoolean("haptics", true)
    var xp = prefs.getInt("xp", 0)
    var totalAnswered = prefs.getInt("totalAnswered", 0)
    var totalCorrect = prefs.getInt("totalCorrect", 0)
    var bestStreak = prefs.getInt("bestStreak", 0)
    var dayStreak = prefs.getInt("dayStreak", 0)
    var lastPlayDate = prefs.getString("lastPlayDate", "") ?: ""
    var todayDate = prefs.getString("todayDate", "") ?: ""
    var todayCount = prefs.getInt("todayCount", 0)
    var examsTaken = prefs.getInt("examsTaken", 0)
    var examsPassed = prefs.getInt("examsPassed", 0)
    var signBest = prefs.getInt("signBest", 0)
    // per-question: id -> [seen, correct]
    val qStats: MutableMap<Int, IntArray> = mutableMapOf()
    val mistakes: MutableSet<Int> = mutableSetOf()
    val recovery: MutableMap<Int, Int> = mutableMapOf()
    val bookmarks: MutableSet<Int> = mutableSetOf()
    val examHistory: MutableList<Int> = mutableListOf()
    val testScores: MutableMap<Int, Int> = mutableMapOf()
    val lessonScores: MutableMap<Int, Int> = mutableMapOf()

    init {
        prefs.getString("qStats", "")?.split(";")?.filter { it.isNotBlank() }?.forEach {
            val p = it.split(":"); if (p.size == 3) qStats[p[0].toInt()] = intArrayOf(p[1].toInt(), p[2].toInt())
        }
        prefs.getString("mistakes", "")?.split(",")?.filter { it.isNotBlank() }?.forEach { mistakes.add(it.toInt()) }
        prefs.getString("bookmarks", "")?.split(",")?.filter { it.isNotBlank() }?.forEach { bookmarks.add(it.toInt()) }
        prefs.getString("examHistory", "")?.split(",")?.filter { it.isNotBlank() }?.forEach { examHistory.add(it.toInt()) }
        prefs.getString("testScores", "")?.split(";")?.filter { it.isNotBlank() }?.forEach {
            val p = it.split(":"); if (p.size == 2) testScores[p[0].toInt()] = p[1].toInt()
        }
        prefs.getString("lessonScores", "")?.split(";")?.filter { it.isNotBlank() }?.forEach {
            val p = it.split(":"); if (p.size == 2) lessonScores[p[0].toInt()] = p[1].toInt()
        }
        val today = LocalDate.now().toString()
        if (todayDate != today) { todayDate = today; todayCount = 0 }
    }

    fun save() {
        prefs.edit()
            .putBoolean("onboarded", onboarded).putString("goal", goal).putInt("dailyGoal", dailyGoal)
            .putBoolean("dark", dark).putBoolean("haptics", haptics)
            .putInt("xp", xp).putInt("totalAnswered", totalAnswered).putInt("totalCorrect", totalCorrect)
            .putInt("bestStreak", bestStreak).putInt("dayStreak", dayStreak)
            .putString("lastPlayDate", lastPlayDate).putString("todayDate", todayDate).putInt("todayCount", todayCount)
            .putInt("examsTaken", examsTaken).putInt("examsPassed", examsPassed).putInt("signBest", signBest)
            .putString("qStats", qStats.entries.joinToString(";") { "${it.key}:${it.value[0]}:${it.value[1]}" })
            .putString("mistakes", mistakes.joinToString(","))
            .putString("bookmarks", bookmarks.joinToString(","))
            .putString("examHistory", examHistory.joinToString(","))
            .putString("testScores", testScores.entries.joinToString(";") { "${it.key}:${it.value}" })
            .putString("lessonScores", lessonScores.entries.joinToString(";") { "${it.key}:${it.value}" })
            .apply()
    }

    fun resetAll() {
        xp = 0; totalAnswered = 0; totalCorrect = 0; bestStreak = 0; dayStreak = 0
        lastPlayDate = ""; todayCount = 0; examsTaken = 0; examsPassed = 0; signBest = 0
        qStats.clear(); mistakes.clear(); recovery.clear(); bookmarks.clear(); examHistory.clear(); testScores.clear(); lessonScores.clear()
        save()
    }

    fun recordAnswer(q: Question, correct: Boolean) {
        val today = LocalDate.now()
        if (lastPlayDate != today.toString()) {
            dayStreak = if (lastPlayDate == today.minusDays(1).toString()) dayStreak + 1 else 1
            lastPlayDate = today.toString()
        }
        if (todayDate != today.toString()) { todayDate = today.toString(); todayCount = 0 }
        todayCount++
        totalAnswered++
        if (correct) totalCorrect++
        val st = qStats.getOrPut(q.id) { intArrayOf(0, 0) }
        st[0]++; if (correct) st[1]++
        if (!correct) { mistakes.add(q.id); recovery[q.id] = 0 }
        else if (mistakes.contains(q.id)) {
            val r = (recovery[q.id] ?: 0) + 1
            if (r >= 2) { mistakes.remove(q.id); recovery.remove(q.id) } else recovery[q.id] = r
        }
        save()
    }

    fun unlockedTests(): Int = ((testScores.keys.maxOrNull() ?: 0) + 1).coerceIn(1, 37)
    fun unlockedLessons(): Int = ((lessonScores.keys.maxOrNull() ?: 0) + 1).coerceIn(1, 20)
    fun accuracy(): Int = if (totalAnswered == 0) 0 else totalCorrect * 100 / totalAnswered
    fun level(): Int = xp / 500 + 1
    fun levelProgress(): Float = (xp % 500) / 500f

    fun categoryMastery(cat: String): Pair<Int, Int> {
        var seen = 0; var correct = 0
        QUESTIONS.filter { it.category == cat }.forEach { q ->
            qStats[q.id]?.let { seen += it[0]; correct += it[1] }
        }
        return seen to correct
    }
}

// ---------- Quiz model ----------
enum class Mode { PRACTICE, EXAM }
data class QuizItem(val q: Question, val options: List<String>, val correctIndex: Int)
data class Session(val title: String, val mode: Mode, val items: List<QuizItem>, val kind: String, val testNumber: Int = 0, val lessonNumber: Int = 0)
data class AnswerRecord(val item: QuizItem, val chosen: Int, val sure: Boolean)
data class ResultData(val session: Session, val answers: List<AnswerRecord>, val xpEarned: Int, val bestStreak: Int, val seconds: Int)

fun makeItems(questions: List<Question>): List<QuizItem> = questions.map { q ->
    val shuffled = q.options.shuffled()
    QuizItem(q, shuffled, shuffled.indexOf(q.options[q.correct]))
}

fun adaptiveQuestions(store: Store, count: Int): List<Question> {
    val scored = QUESTIONS.map { q ->
        val st = store.qStats[q.id]
        val seen = st?.get(0) ?: 0
        val correct = st?.get(1) ?: 0
        val wrong = seen - correct
        var score = Random.nextInt(0, 40)
        if (seen == 0) score += 50
        score += wrong * 35
        if (store.mistakes.contains(q.id)) score += 60
        score += q.difficulty * 5
        q to score
    }
    return scored.sortedByDescending { it.second }.take(count * 2).shuffled().take(count).map { it.first }
}

fun buzz(context: Context, store: Store, correct: Boolean) {
    if (!store.haptics) return
    try {
        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= 26) {
            if (correct) v.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
            else v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 70, 60, 70), -1))
        }
    } catch (_: Exception) { }
}

// ---------- App root ----------
@Composable
fun App() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    var tick by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var session by remember { mutableStateOf<Session?>(null) }
    var result by remember { mutableStateOf<ResultData?>(null) }
    val dark = store.dark
    val bg = if (dark) DarkBg else Cream
    val card = if (dark) DarkCard else CardLight
    val text = if (dark) DarkText else Ink
    val muted = if (dark) Color(0xFF9FB0C6) else Muted

    val scheme = if (dark) darkColorScheme(
        primary = Gold, onPrimary = Navy, background = DarkBg, surface = DarkCard,
        onSurface = DarkText, onSurfaceVariant = muted, outline = HairlineDark
    ) else lightColorScheme(
        primary = Gold, onPrimary = Navy, background = Cream, surface = CardLight,
        onSurface = Ink, onSurfaceVariant = muted, outline = HairlineLight
    )
    val type = Typography(
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    )
    val reducedMotion = remember {
        try { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        catch (_: Exception) { false }
    }
    val screenKey = when { !store.onboarded -> "onboard"; session != null -> "quiz"; result != null -> "result"; else -> "tab$tab" }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = scheme, typography = type) {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
          Crossfade(targetState = screenKey, animationSpec = tween(if (reducedMotion) 0 else 190), label = "screen") { key ->
            when {
                key == "onboard" -> Onboarding(store) { tick++ }
                key == "quiz" && session != null -> QuizScreen(store, session!!, card, text, muted,
                    onExit = { session = null; tick++ },
                    onFinish = { r -> result = r; session = null; tick++ })
                key == "result" && result != null -> ResultsScreen(store, result!!, card, text, muted,
                    onHome = { result = null; tab = 0; tick++ },
                    onRetryMistakes = {
                        val wrong = result!!.answers.filter { it.chosen != it.item.correctIndex }.map { it.item.q }
                        result = null
                        if (wrong.isNotEmpty()) session = Session("Mistake Garage", Mode.PRACTICE, makeItems(wrong.shuffled()), "mistakes")
                    })
                else -> {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            AppDrawer(store, card, text, muted,
                                goTab = { tab = it; scope.launch { drawerState.close() } },
                                start = { s -> session = s; scope.launch { drawerState.close() } },
                                refresh = { tick++ })
                        }
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TopBar(
                                title = when (tab) { 0 -> "Lessons"; 1 -> "Tests"; 2 -> "Practice"; else -> "Progress" },
                                card = card, text = text
                            ) { scope.launch { drawerState.open() } }
                            Box(modifier = Modifier.weight(1f)) {
                                when (tab) {
                                    0 -> HomeScreen(store, card, text, muted) { s -> session = s }
                                    1 -> TestsGridScreen(store, card, text, muted) { s -> session = s }
                                    2 -> PracticeScreen(store, card, text, muted) { s -> session = s }
                                    else -> StatsScreen(store, card, text, muted) { tick++ }
                                }
                            }
                            BottomBar(tab, card, text) { tab = it }
                        }
                    }
                }
            }
          }
            // keep tick referenced so state changes recompose
            if (tick < -1) Text("")
        }
    }
}

@Composable
fun BottomBar(tab: Int, card: Color, text: Color, onTab: (Int) -> Unit) {
    val items = listOf("home" to "Lessons", "grid" to "Tests", "target" to "Practice", "chart" to "Progress")
    Column(modifier = Modifier.fillMaxWidth().background(card)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEachIndexed { i, (emoji, label) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        .clickable { onTab(i) }.padding(vertical = 6.dp)
                ) {
                    Box(
                        Modifier.width(28.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (tab == i) Gold else Color.Transparent)
                    )
                    Spacer(Modifier.height(4.dp))
                    AppIcon(emoji, if (tab == i) Gold else text.copy(alpha = 0.55f), Modifier.size(24.dp))
                    Text(label, fontSize = 12.sp, color = if (tab == i) text else text.copy(alpha = 0.6f),
                        fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
fun Onboarding(store: Store, onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var goal by remember { mutableStateOf(store.goal) }
    var daily by remember { mutableIntStateOf(store.dailyGoal) }
    Column(
        modifier = Modifier.fillMaxSize().background(Navy).statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Mascot(variant = 1, gray = false, modifier = Modifier.size(120.dp))
        Text("Drive Prep", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
        Text("DMV QUEST", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
        Spacer(Modifier.height(14.dp))
        Text(
            "${QUESTIONS.size} advanced questions from the California Driver's Handbook — exam simulator, sign lab, adaptive practice and a mistake garage that fixes your weak spots.",
            color = Color(0xFFC9D6EA), fontSize = 16.sp, lineHeight = 25.sp
        )
        Spacer(Modifier.height(28.dp))
        if (step == 0) {
            Text("What are you preparing for?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(12.dp))
            listOf("First permit", "License renewal", "Brush up my driving").forEach { g ->
                OptionChip(g, goal == g) { goal = g }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            GoldButton("Continue") { step = 1 }
        } else {
            Text("Daily goal — questions per day", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(12.dp))
            listOf(10, 20, 36).forEach { d ->
                OptionChip("$d questions a day" + if (d == 36) "  (full exam)" else "", daily == d) { daily = d }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            GoldButton("Start driving  →") {
                store.goal = goal; store.dailyGoal = daily; store.onboarded = true; store.save(); onDone()
            }
        }
    }
}

@Composable
fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (selected) Gold else Navy2)
            .clickable { onClick() }.padding(16.dp)
    ) {
        Text(label, color = if (selected) Navy else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun GoldButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
    ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
}

// ---------- Home: test grid ----------
@Composable
fun TopBar(title: String, card: Color, text: Color, onMenu: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().background(card)) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable { onMenu() },
                contentAlignment = Alignment.Center
            ) { AppIcon("menu", text, Modifier.size(26.dp)) }
            Text(
                title, color = text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(48.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun AppDrawer(
    store: Store, card: Color, text: Color, muted: Color,
    goTab: (Int) -> Unit, start: (Session) -> Unit, refresh: () -> Unit
) {
    ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp), drawerContainerColor = card) {
        Column(
            modifier = Modifier.fillMaxWidth().background(Gold).statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Mascot(variant = 2, gray = false, modifier = Modifier.size(84.dp))
            Spacer(Modifier.height(10.dp))
            Text("Your DMV Test", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Level ${store.level()}  •  ${store.xp} XP  •  ${store.dayStreak} day streak",
                color = Navy.copy(alpha = 0.75f), fontSize = 14.sp, style = Tnum)
        }
        Spacer(Modifier.height(12.dp))
        DrawerRow("doc", "Tests", text) { goTab(0) }
        DrawerRow("wrench", "My Mistakes (${store.mistakes.size})", text) {
            val qs = QUESTIONS.filter { store.mistakes.contains(it.id) }.shuffled()
            if (qs.isNotEmpty()) start(Session("Mistake Garage", Mode.PRACTICE, makeItems(qs.take(15)), "mistakes"))
            else goTab(0)
        }
        DrawerRow("star", "Favorites (${store.bookmarks.size})", text) {
            val qs = (QUESTIONS + signQuestions()).filter { store.bookmarks.contains(it.id) }.shuffled()
            if (qs.isNotEmpty()) start(Session("Bookmarks", Mode.PRACTICE, makeItems(qs.take(15)), "bookmarks"))
            else goTab(0)
        }
        DrawerRow("calendar", "Daily Challenge", text) {
            val qs = QUESTIONS.shuffled(Random(LocalDate.now().toEpochDay())).take(10)
            start(Session("Daily Challenge", Mode.PRACTICE, makeItems(qs), "daily"))
        }
        DrawerRow("brain", "Adaptive Practice", text) {
            start(Session("Adaptive Practice", Mode.PRACTICE, makeItems(adaptiveQuestions(store, 12)), "adaptive"))
        }
        DrawerRow("stop", "Sign Lab", text) {
            start(Session("Sign Lab", Mode.PRACTICE, makeItems(signQuestions().shuffled()), "signs"))
        }
        DrawerRow("dice", "Random Test", text) {
            start(Session("Random Test", Mode.PRACTICE, makeItems(QUESTIONS.shuffled().take(15)), "random"))
        }
        DrawerRow("timer", "Timer Exam (36 questions)", text) {
            start(Session("Exam Simulator", Mode.EXAM, makeItems(QUESTIONS.shuffled().take(36)), "exam"))
        }
        DrawerRow("chart", "Progress", text) { goTab(3) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon("moon", text, Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text("Dark mode", color = text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = store.dark, onCheckedChange = { store.dark = it; store.save(); refresh() })
        }
        DrawerRow("shield", "Privacy — everything stays on this phone", text) { goTab(3) }
        DrawerRow("ban", "No ads", text) { goTab(0) }
        Spacer(Modifier.height(16.dp))
        Text(
            "Built from the California Driver's Handbook DL 600 (Rev. 6/2025). Not affiliated with the DMV.",
            color = muted, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
fun DrawerRow(icon: String, label: String, text: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, text, Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun HomeScreen(store: Store, card: Color, text: Color, muted: Color, start: (Session) -> Unit) {
    val unlocked = store.unlockedLessons()
    val green = Color(0xFF58CC02)
    val greenDark = Color(0xFF46A302)
    val offsets = listOf(0f, 0.16f, 0.28f, 0.16f, 0f, -0.16f, -0.28f, -0.16f)
    val units = listOf(
        "Unit 1" to "Licensing, signs & signals",
        "Unit 2" to "Right-of-way, lanes & turns",
        "Unit 3" to "Speed, parking & sharing the road",
        "Unit 4" to "Safe driving, alcohol & collisions"
    )
    val lessonCats = listOf(
        listOf("Licensing & Permits", "Signs & Signals"),
        listOf("Right-of-Way", "Lanes & Turns"),
        listOf("Speed & Parking", "Sharing the Road"),
        listOf("Safe Driving", "Alcohol & Drugs", "Insurance & Collisions", "Registration & Seniors")
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            // Duolingo-style stats strip
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Mascot(variant = 1, gray = false, modifier = Modifier.size(44.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("star", Gold, Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${store.xp} XP", color = text, fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp, style = Tnum)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("flame", if (store.dayStreak > 0) Color(0xFFFF9600) else muted, Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${store.dayStreak}", color = text, fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp, style = Tnum)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("target", Color(0xFF1CB0F6), Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${min(store.todayCount, store.dailyGoal)}/${store.dailyGoal}", color = text,
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, style = Tnum)
                }
            }
        }
        for (unit in 0..3) {
            val first = unit * 5 + 1
            val last = first + 4
            item(key = "unit$unit") {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(green).padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(units[unit].first.uppercase() + "  •  LESSONS $first–$last",
                        color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text(units[unit].second, color = Color.White, fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(18.dp))
            }
            for (n in first..last) {
                item(key = "test$n") {
                    val score = store.lessonScores[n]
                    val locked = n > unlocked
                    val current = n == unlocked && score == null
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val shift = (maxWidth * offsets[(n - 1) % offsets.size])
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (current) {
                                Mascot(variant = n % 3, gray = false, modifier = Modifier.size(72.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.offset(x = if (current) 0.dp else shift)
                            ) {
                                Box(
                                    modifier = Modifier.size(78.dp)
                                        .clip(CircleShape)
                                        .background(if (locked) muted.copy(alpha = 0.35f) else greenDark)
                                        .clickable(enabled = !locked) {
                                            val cats = lessonCats[(n - 1) / 5]
                                            val pool = QUESTIONS.filter { it.category in cats }
                                            val qs = pool.shuffled(Random(n * 104729L)).take(10)
                                            start(Session("Lesson $n", Mode.PRACTICE, makeItems(qs), "lesson", lessonNumber = n))
                                        },
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(
                                        modifier = Modifier.size(78.dp, 70.dp).clip(CircleShape)
                                            .background(if (locked) muted.copy(alpha = 0.45f) else green),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            locked -> AppIcon("lock", Color.White.copy(alpha = 0.8f), Modifier.size(30.dp))
                                            score != null -> AppIcon("star", Color.White, Modifier.size(38.dp))
                                            else -> Text("$n", color = Color.White, fontSize = 28.sp,
                                                fontWeight = FontWeight.ExtraBold, style = Tnum)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    when { score != null -> "Lesson $n • $score%"; current -> "Lesson $n • Start"; else -> "Lesson $n" },
                                    color = if (locked) muted else text, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold, style = Tnum
                                )
                            }
                            if (current) Spacer(Modifier.width(78.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            if (unit < 3) {
                item(key = "chest$unit") {
                    val unitDone = (first..last).all { store.lessonScores.containsKey(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                                    .background(if (unitDone) Gold else muted.copy(alpha = 0.3f))
                                    .clickable(enabled = unitDone) {
                                        start(Session("Random Test", Mode.PRACTICE,
                                            makeItems(QUESTIONS.shuffled().take(15)), "random"))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                AppIcon(if (unitDone) "star" else "lock",
                                    if (unitDone) Navy else Color.White.copy(alpha = 0.8f),
                                    Modifier.size(34.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(if (unitDone) "Bonus chest — tap to play" else "Finish ${units[unit].first} to open",
                                color = muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
        item {
            Column {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        SpecialTile("dice", "Random", card, text) {
                            start(Session("Random Test", Mode.PRACTICE, makeItems(QUESTIONS.shuffled().take(15)), "random"))
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SpecialTile("timer", "Timer Exam", card, text) {
                            start(Session("Exam Simulator", Mode.EXAM, makeItems(QUESTIONS.shuffled().take(36)), "exam"))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Finish a lesson to unlock the next one. Full numbered tests are in the Tests tab. Built from the California Driver's Handbook DL 600 (Rev. 6/2025).",
                    color = muted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
fun SpecialTile(icon: String, label: String, card: Color, text: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(card)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(icon, text, Modifier.size(46.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(" ", fontSize = 12.sp)
    }
}

@Composable
fun StatMini(emoji: String, value: String, label: String, card: Color, text: Color, muted: Color, modifier: Modifier) {
    Column(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .background(card, RoundedCornerShape(16.dp)).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(emoji, text, Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, color = text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, style = Tnum, maxLines = 1)
        Text(label, color = muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ModeCard(emoji: String, title: String, subtitle: String, accent: Color, card: Color, text: Color, muted: Color, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                .clickable { onClick() }.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(Gold.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) { AppIcon(emoji, text, Modifier.size(28.dp)) }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = text, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = muted, fontSize = 14.sp, lineHeight = 20.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text("›", color = muted, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}




// Repeat-free test assignment: 555 questions / 37 tests x 15, difficulty rising.
fun testQuestions(n: Int): List<Question> {
    val ordered = QUESTIONS.shuffled(Random(20261229L))
        .sortedBy { it.difficulty }
    return ordered.chunked(15).getOrElse(n - 1) { ordered.take(15) }
        .shuffled(Random(n * 7919L))
}

// ---------- Tests tab: numbered grid like the reference app ----------
@Composable
fun TestsGridScreen(store: Store, card: Color, text: Color, muted: Color, start: (Session) -> Unit) {
    val unlocked = store.unlockedTests()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 82.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("Tests", color = text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("37 tests • 15 questions each • finish one to unlock the next",
                    color = muted, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
            }
        }
        gridItems((1..37).toList()) { n ->
            val score = store.testScores[n]
            val locked = n > unlocked
            val current = n == unlocked && score == null
            Column(
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(card)
                    .border(
                        if (current) 2.dp else 1.dp,
                        if (current) Gold else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(20.dp)
                    )
                    .clickable(enabled = !locked) {
                        start(Session("Test $n", Mode.PRACTICE, makeItems(testQuestions(n)), "test", testNumber = n))
                    }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Mascot(variant = n % 3, gray = locked, modifier = Modifier.size(58.dp))
                Spacer(Modifier.height(6.dp))
                Text("Test $n", color = if (locked) muted else text,
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, style = Tnum)
                Text(
                    when { score != null -> "$score%"; current -> "Start"; else -> "Locked" },
                    color = when { score != null -> Color(0xFF58CC02); current -> Gold; else -> muted },
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, style = Tnum
                )
            }
        }
        item {
            Column(
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(card)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable {
                        start(Session("Random Test", Mode.PRACTICE, makeItems(QUESTIONS.shuffled().take(15)), "random"))
                    }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIcon("dice", text, Modifier.size(58.dp))
                Spacer(Modifier.height(6.dp))
                Text("Random", color = text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("15 questions", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Column(
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(card)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable {
                        start(Session("Exam Simulator", Mode.EXAM, makeItems(QUESTIONS.shuffled().take(36)), "exam"))
                    }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIcon("timer", text, Modifier.size(58.dp))
                Spacer(Modifier.height(6.dp))
                Text("Timer", color = text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("36 questions", color = muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------- Practice tab ----------
@Composable
fun PracticeScreen(store: Store, card: Color, text: Color, muted: Color, start: (Session) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Text("Practice by category", color = text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("${QUESTIONS.size} handbook questions • tap a category for a 12-question run",
                color = muted, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(14.dp))
        }
        item {
            ModeCard("calendar", "Daily Challenge", "10 questions picked for today — same set all day", Gold, card, text, muted) {
                val qs = QUESTIONS.shuffled(Random(LocalDate.now().toEpochDay())).take(10)
                start(Session("Daily Challenge", Mode.PRACTICE, makeItems(qs), "daily"))
            }
        }
        item {
            ModeCard("brain", "Adaptive Practice", "Targets your mistakes and unseen questions first", Gold, card, text, muted) {
                start(Session("Adaptive Practice", Mode.PRACTICE, makeItems(adaptiveQuestions(store, 12)), "adaptive"))
            }
        }
        item {
            ModeCard("stop", "Sign Lab", "Recognize real road signs drawn on screen", Gold, card, text, muted) {
                start(Session("Sign Lab", Mode.PRACTICE, makeItems(signQuestions().shuffled()), "signs"))
            }
        }
        item {
            ModeCard("id", "Numbers Drill", "Distances, speeds, fines and deadlines only", Gold, card, text, muted) {
                val qs = QUESTIONS.filter { q -> q.options.any { it.any(Char::isDigit) } }.shuffled().take(12)
                start(Session("Numbers Drill", Mode.PRACTICE, makeItems(qs), "numbers"))
            }
        }
        item {
            ModeCard("star", "Scenario Challenge", "Real-road situations — the hardest questions", Gold, card, text, muted) {
                val qs = QUESTIONS.filter { it.difficulty == 3 }.shuffled().take(12)
                start(Session("Scenario Challenge", Mode.PRACTICE, makeItems(qs), "scenario"))
            }
        }
        item {
            ModeCard("timer", "Speed Round", "20 quick questions, instant feedback", Gold, card, text, muted) {
                start(Session("Speed Round", Mode.PRACTICE, makeItems(QUESTIONS.shuffled().take(20)), "speed"))
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
        items(CATEGORIES) { cat ->
            val count = QUESTIONS.count { it.category == cat.name }
            val (seen, correct) = store.categoryMastery(cat.name)
            val mastery = if (seen == 0) 0 else correct * 100 / seen
            Column(
                modifier = Modifier.fillMaxWidth().clickable {
                    val qs = QUESTIONS.filter { it.category == cat.name }.shuffled().take(12)
                    start(Session(cat.name, Mode.PRACTICE, makeItems(qs), "category"))
                }.padding(vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(cat.icon, text, Modifier.size(30.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(cat.tagline, color = muted, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    Text("$count Q", color = muted, fontWeight = FontWeight.Bold, style = Tnum)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { mastery / 100f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(5.dp)),
                    color = Gold, trackColor = muted.copy(alpha = 0.2f)
                )
                Spacer(Modifier.height(4.dp))
                Text(if (seen == 0) "Not started yet" else "$mastery% mastery • $seen answered",
                    color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

// ---------- Quiz ----------
@Composable
fun QuizScreen(
    store: Store, session: Session, card: Color, text: Color, muted: Color,
    onExit: () -> Unit, onFinish: (ResultData) -> Unit
) {
    val context = LocalContext.current
    val items = session.items
    var index by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableIntStateOf(-1) }
    var revealed by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(true) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var xpEarned by remember { mutableIntStateOf(0) }
    var lifelines by remember { mutableIntStateOf(2) }
    var hidden by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var hintShown by remember { mutableStateOf(false) }
    var bookmarkTick by remember { mutableIntStateOf(0) }
    val celebrate = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(revealed, index) {
        if (revealed && chosen == items.getOrNull(index)?.correctIndex) {
            celebrate.snapTo(0f)
            celebrate.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        } else if (revealed) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(320))
        }
    }
    val answers = remember { mutableStateListOf<AnswerRecord>() }
    val examChoices = remember { mutableStateListOf<Int>().apply { repeat(items.size) { add(-1) } } }
    var secondsLeft by remember { mutableIntStateOf(40 * 60) }
    var elapsed by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (finished) return
        finished = true
        if (session.mode == Mode.EXAM) {
            var xp = 0; var run = 0; var best = 0
            items.forEachIndexed { i, item ->
                val c = examChoices[i]
                answers.add(AnswerRecord(item, c, true))
                val ok = c == item.correctIndex
                store.recordAnswer(item.q, ok)
                if (ok) { xp += 15; run++; if (run > best) best = run } else run = 0
            }
            xpEarned = xp; bestStreak = best
            val score = answers.count { it.chosen == it.item.correctIndex }
            store.examsTaken++
            if (score >= 30) store.examsPassed++
            store.examHistory.add(score)
            while (store.examHistory.size > 10) store.examHistory.removeAt(0)
            store.xp += xp
            if (best > store.bestStreak) store.bestStreak = best
            store.save()
        }
        if (session.lessonNumber > 0 && answers.isNotEmpty()) {
            val pct = answers.count { it.chosen == it.item.correctIndex } * 100 / answers.size
            if (pct > (store.lessonScores[session.lessonNumber] ?: -1)) store.lessonScores[session.lessonNumber] = pct
            store.save()
        }
        if (session.testNumber > 0 && answers.isNotEmpty()) {
            val pct = answers.count { it.chosen == it.item.correctIndex } * 100 / answers.size
            if (pct > (store.testScores[session.testNumber] ?: -1)) store.testScores[session.testNumber] = pct
            store.save()
        }
        if (session.kind == "signs") {
            val pct = if (answers.isEmpty()) 0 else answers.count { it.chosen == it.item.correctIndex } * 100 / answers.size
            if (pct > store.signBest) { store.signBest = pct; store.save() }
        }
        onFinish(ResultData(session, answers.toList(), xpEarned, bestStreak, elapsed))
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsed++
            if (session.mode == Mode.EXAM) {
                secondsLeft--
                if (secondsLeft <= 0) { finish(); break }
            }
        }
    }

    val item = items[index]
    val q = item.q
    val isExam = session.mode == Mode.EXAM
    val selected = if (isExam) examChoices[index] else chosen

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Column(modifier = Modifier.fillMaxWidth().background(Navy).statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(48.dp).clickable { onExit() }, contentAlignment = Alignment.Center) {
                    AppIcon("close", Color.White, Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Text("Question ${index + 1} of ${items.size}  •  ${q.category}", color = Color(0xFFC9D6EA), fontSize = 12.sp)
                }
                if (isExam) {
                    val m = secondsLeft / 60; val s = secondsLeft % 60
                    Row(verticalAlignment = Alignment.CenterVertically) { AppIcon("timer", if (secondsLeft < 300) Bad else Gold, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("%d:%02d".format(m, s), color = if (secondsLeft < 300) Bad else Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, style = Tnum) }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) { AppIcon("flame", Gold, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("$streak", color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, style = Tnum) }
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (index + if (revealed || isExam) 1 else 0).toFloat() / items.size },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp)),
                color = Gold, trackColor = Navy2
            )
        }

        // Scrollable question area, pinned footer below
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DifficultyPill(q.difficulty)
                Spacer(Modifier.width(8.dp))
                Text(q.section + " • Handbook DL 600", color = muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (!isExam && !revealed) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { hintShown = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon("star", Gold, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hint", color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                val marked = store.bookmarks.contains(q.id)
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) { AppIcon("bookmark", if (marked) Gold else muted, Modifier.size(24.dp)) }
                Text("", fontSize = 1.sp,
                    modifier = Modifier.size(48.dp).clickable {
                        if (marked) store.bookmarks.remove(q.id) else store.bookmarks.add(q.id)
                        store.save(); bookmarkTick++
                    })
                if (bookmarkTick < -1) Text("")
            }

            QuestionArt(q)

            Text(q.text, color = text, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = (-0.3).sp)


            item.options.forEachIndexed { i, option ->
                if (!hidden.contains(i)) {
                    val isChosen = selected == i
                    val isCorrect = i == item.correctIndex
                    val bg = when {
                        revealed && isCorrect -> Good.copy(alpha = 0.18f)
                        revealed && isChosen && !isCorrect -> Bad.copy(alpha = 0.18f)
                        isChosen -> Gold.copy(alpha = 0.30f)
                        else -> card
                    }
                    val border = when {
                        revealed && isCorrect -> Good
                        revealed && isChosen && !isCorrect -> Bad
                        isChosen -> Gold
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .graphicsLayer {
                                translationX = if (revealed && isChosen && !isCorrect)
                                    kotlin.math.sin(shake.value * 18.85f) * (1f - shake.value) * 14f else 0f
                            }
                            .clip(RoundedCornerShape(16.dp)).background(bg)
                            .border(if (isChosen || revealed) 2.dp else 1.dp, border, RoundedCornerShape(16.dp))
                            .clickable(enabled = !revealed) {
                                if (isExam) examChoices[index] = i else chosen = i
                            }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape)
                                .background(if (isChosen) Gold else muted.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (revealed && (isCorrect || isChosen)) {
                                AppIcon(if (isCorrect) "check" else "close",
                                    if (isCorrect) Good else Bad, Modifier.size(18.dp))
                            } else {
                                Text(('A' + i).toString(),
                                    color = if (isChosen) Navy else text, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(option, color = text, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.weight(1f))
                    }
                }
            }

            if (!isExam && !revealed && hintShown) {
                if (hintShown) {
                    Text("Hint: this rule lives in ${q.section} of the handbook. Think about what keeps everyone safest.",
                        color = muted, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }

            if (revealed) {
                val ok = chosen == item.correctIndex
                Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(if (ok) Good.copy(alpha = 0.14f) else Bad.copy(alpha = 0.14f)).padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Mascot(
                            variant = 1, gray = false,
                            modifier = Modifier.size(56.dp).graphicsLayer {
                                val t = celebrate.value
                                scaleX = if (ok) 0.6f + 0.4f * t else 1f
                                scaleY = if (ok) 0.6f + 0.4f * t else 1f
                                translationY = if (ok) -kotlin.math.sin(t * 3.14159f) * 26f else 0f
                                rotationZ = if (ok) kotlin.math.sin(t * 6.28318f) * 6f else 0f
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                if (ok) listOf("Correct!", "Nice driving!", "Exactly right!", "You got it!")[index % 4]
                                else "Not quite",
                                color = text, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp
                            )
                            if (ok) Text(
                                "+${10 * q.difficulty + min(streak, 5) * 2} XP",
                                color = Good, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, style = Tnum,
                                modifier = Modifier.graphicsLayer {
                                    alpha = celebrate.value
                                    translationY = (1f - celebrate.value) * 18f
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(q.explanation, color = text, fontSize = 15.sp, lineHeight = 23.sp)
                }
                if (ok) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val t = celebrate.value
                        val colors = listOf(Color(0xFF58CC02), Color(0xFFFFC53D), Color(0xFF1CB0F6),
                            Color(0xFFFF9600), Color(0xFFFF4B8D), Color(0xFFCE82FF))
                        val rnd = Random(index * 31 + 7)
                        repeat(46) { i ->
                            val angle = rnd.nextFloat() * 6.28318f
                            val speed = 0.25f + rnd.nextFloat() * 0.75f
                            val cxp = size.width * 0.5f + kotlin.math.cos(angle) * speed * size.width * 0.55f * t
                            val cyp = size.height * 0.35f + kotlin.math.sin(angle) * speed * size.height * 0.7f * t +
                                t * t * size.height * 0.55f
                            val alpha = (1f - t).coerceIn(0f, 1f)
                            if (i % 3 == 0) {
                                drawCircle(colors[i % colors.size].copy(alpha = alpha), 5f + (i % 4), Offset(cxp, cyp))
                            } else {
                                drawRect(colors[i % colors.size].copy(alpha = alpha),
                                    Offset(cxp, cyp), Size(9f, 5f))
                            }
                        }
                    }
                }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // Pinned footer
        Column(modifier = Modifier.fillMaxWidth().background(card)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            if (isExam) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (index > 0) {
                        OutlinedButton(onClick = { index-- }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(14.dp)) {
                            Text("← Back", color = text)
                        }
                    }
                    Button(
                        onClick = { if (index == items.lastIndex) finish() else index++ },
                        modifier = Modifier.weight(2f).height(52.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
                    ) { Text(if (index == items.lastIndex) "Submit exam" else "Next →", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
                Text("${examChoices.count { it >= 0 }} of ${items.size} answered",
                    color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally))
            } else if (!revealed) {
                Button(
                    onClick = {
                        val ok = chosen == item.correctIndex
                        revealed = true
                        answers.add(AnswerRecord(item, chosen, sure))
                        store.recordAnswer(q, ok)
                        buzz(context, store, ok)
                        if (ok) {
                            streak++
                            if (streak > bestStreak) bestStreak = streak
                            var gain = 10 * q.difficulty + min(streak, 5) * 2
                            xpEarned += gain
                            store.xp += gain
                        } else streak = 0
                        if (bestStreak > store.bestStreak) store.bestStreak = bestStreak
                        store.save()
                    },
                    enabled = chosen >= 0,
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
                ) { Text("Check answer", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            } else {
                GoldButton(if (index == items.lastIndex) "See results" else "Next question  →") {
                    if (index == items.lastIndex) finish()
                    else {
                        index++; chosen = -1; revealed = false; sure = true
                        hidden = emptySet(); hintShown = false
                    }
                }
            }
            }
        }
    }
}

@Composable
fun DifficultyPill(d: Int) {
    val label = when (d) { 1 -> "Easy"; 2 -> "Medium"; else -> "Scenario" }
    Box(
        modifier = Modifier.clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ConfidenceChip(label: String, selected: Boolean, card: Color, text: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) Gold.copy(alpha = 0.35f) else card)
            .border(1.5.dp, if (selected) Gold else MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp)
    ) { Text(label, color = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SmallAction(label: String, enabled: Boolean, card: Color, text: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(card)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }.padding(horizontal = 16.dp, vertical = 13.dp)
    ) { Text(label, color = if (enabled) text else text.copy(alpha = 0.35f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

// ---------- Results ----------
@Composable
fun ResultsScreen(
    store: Store, result: ResultData, card: Color, text: Color, muted: Color,
    onHome: () -> Unit, onRetryMistakes: () -> Unit
) {
    val total = result.answers.size
    val correct = result.answers.count { it.chosen == it.item.correctIndex }
    val pct = if (total == 0) 0 else correct * 100 / total
    val isExam = result.session.mode == Mode.EXAM
    val passed = correct >= 30
    val wrong = result.answers.filter { it.chosen != it.item.correctIndex }
    val sureRight = result.answers.count { it.sure && it.chosen == it.item.correctIndex }
    val sureTotal = result.answers.count { it.sure }
    var showReview by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Navy).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    when {
                        isExam && passed -> "PASS!"
                        isExam -> "Not yet"
                        pct >= 90 -> "Outstanding!"
                        pct >= 70 -> "Great drive!"
                        pct >= 50 -> "Keep going"
                        else -> "Time for the garage"
                    },
                    color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(16.dp))
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(150.dp)) {
                        drawArc(Color.White.copy(alpha = 0.15f), -90f, 360f, false,
                            style = Stroke(width = 26f))
                        drawArc(if (pct >= 70) Good else if (pct >= 50) Gold else Bad, -90f, 360f * pct / 100f, false,
                            style = Stroke(width = 26f))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$pct%", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, style = Tnum)
                        Text("$correct / $total", color = Color(0xFFC9D6EA), fontSize = 15.sp, style = Tnum)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    if (isExam) (if (passed) "You cleared the DMV bar of 30/36." else "The DMV bar is 30/36. Review below and retry.")
                    else result.session.title + " complete",
                    color = Color(0xFFC9D6EA), textAlign = TextAlign.Center
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMini("star", "+${result.xpEarned}", "XP earned", card, text, muted, Modifier.weight(1f))
                StatMini("flame", "${result.bestStreak}", "Best streak", card, text, muted, Modifier.weight(1f))
                StatMini("timer", "${result.seconds / 60}:${"%02d".format(result.seconds % 60)}", "Time", card, text, muted, Modifier.weight(1f))
            }
        }
        if (!isExam && sureTotal > 0) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Confidence check", color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "When you said \"I'm sure\" you were right $sureRight of $sureTotal times. " +
                            if (sureRight == sureTotal) "Perfect calibration!" else "Watch the ones you were sure about but missed — those are hidden weak spots.",
                        color = muted, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("By category", color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(10.dp))
                result.answers.groupBy { it.item.q.category }.entries.sortedBy { it.key }.forEach { (cat, list) ->
                    val c = list.count { it.chosen == it.item.correctIndex }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(cat, color = text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("$c/${list.size}", color = muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = Tnum)
                    }
                    LinearProgressIndicator(
                        progress = { if (list.isEmpty()) 0f else c.toFloat() / list.size },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (c == list.size) Good else Gold, trackColor = muted.copy(alpha = 0.2f)
                    )
                }
            }
        }
        if (wrong.isNotEmpty()) {
            item {
                Button(
                    onClick = onRetryMistakes,
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Bad, contentColor = Color.White)
                ) { Text("Retry ${wrong.size} missed questions", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            item {
                OutlinedButton(
                    onClick = { showReview = !showReview },
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)
                ) { Text(if (showReview) "Hide review" else "Review explanations", color = text, fontWeight = FontWeight.SemiBold) }
            }
            if (showReview) {
                items(wrong) { a ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        if (a.item.q.sign != null) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                SignDrawing(a.item.q.sign, Modifier.size(90.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(a.item.q.text, color = text, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Your answer: " + if (a.chosen >= 0) a.item.options[a.chosen] else "—", color = Bad, fontSize = 14.sp)
                        Text("Correct: " + a.item.options[a.item.correctIndex], color = Good, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(a.item.q.explanation, color = muted, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        item { GoldButton("Back to home") { onHome() } }
    }
}

// ---------- Stats / Progress ----------
@Composable
fun StatsScreen(store: Store, card: Color, text: Color, muted: Color, refresh: () -> Unit) {
    var confirmReset by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Your progress", color = text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("Level ${store.level()}  •  ${store.xp} XP  •  ${store.dayStreak} day streak", color = muted, fontSize = 14.sp)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMini("target", "${store.accuracy()}%", "Accuracy", card, text, muted, Modifier.weight(1f))
                StatMini("flag", "${store.examsPassed}/${store.examsTaken}", "Exams passed", card, text, muted, Modifier.weight(1f))
                StatMini("stop", "${store.signBest}%", "Best Sign Lab", card, text, muted, Modifier.weight(1f))
            }
        }
        if (store.examHistory.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Exam history (out of 36, pass = 30)", color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        store.examHistory.forEach { score ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                    .background(if (score >= 30) Good.copy(alpha = 0.2f) else Bad.copy(alpha = 0.2f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) { Text("$score", color = text, fontWeight = FontWeight.Bold, style = Tnum) }
                        }
                    }
                }
            }
        }
        item { Text("Category mastery", color = text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
        items(CATEGORIES) { cat ->
            val (seen, correct) = store.categoryMastery(cat.name)
            val mastery = if (seen == 0) 0 else correct * 100 / seen
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row {
                    AppIcon(cat.icon, text, Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)); Text(cat.name, color = text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(if (seen == 0) "—" else "$mastery%", color = muted, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { mastery / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp)),
                    color = Gold,
                    trackColor = muted.copy(alpha = 0.2f)
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
        item { Text("Achievements", color = text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
        item {
            val achievements = listOf(
                Triple("stop", "First Drive", store.totalAnswered >= 10),
                Triple("star", "Century Club", store.totalAnswered >= 100),
                Triple("target", "Sharp Shooter", store.totalAnswered >= 50 && store.accuracy() >= 90),
                Triple("flag", "Exam Ready", store.examsPassed >= 1),
                Triple("stop", "Sign Master", store.signBest >= 90),
                Triple("flame", "On Fire", store.bestStreak >= 10),
                Triple("flame", "Week Warrior", store.dayStreak >= 3),
                Triple("star", "Rising Star", store.level() >= 3)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                achievements.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (emoji, label, unlocked) ->
                            Column(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .background(if (unlocked) Gold.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)).padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIcon(if (unlocked) emoji else "lock", if (unlocked) Gold else muted, Modifier.size(28.dp))
                                Text(label, color = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
        item { Text("Settings", color = text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark mode", color = text, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(checked = store.dark, onCheckedChange = { store.dark = it; store.save(); refresh() })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibration feedback", color = text, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(checked = store.haptics, onCheckedChange = { store.haptics = it; store.save(); refresh() })
                }
                Spacer(Modifier.height(8.dp))
                Text("Daily goal", color = text, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(10, 20, 36).forEach { d ->
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (store.dailyGoal == d) Gold else muted.copy(alpha = 0.15f))
                                .clickable { store.dailyGoal = d; store.save(); refresh() }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) { Text("$d", color = if (store.dailyGoal == d) Navy else text, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        item {
            if (!confirmReset) {
                OutlinedButton(
                    onClick = { confirmReset = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)
                ) { Text("Reset all progress", color = Bad, fontWeight = FontWeight.SemiBold) }
            } else {
                Button(
                    onClick = { store.resetAll(); confirmReset = false; refresh() },
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Bad, contentColor = Color.White)
                ) { Text("Tap again to erase everything", fontWeight = FontWeight.Bold) }
            }
        }
        item {
            Text("Drive Prep DMV Quest v2.5.0 • Questions written from the California Driver's Handbook DL 600 (Rev. 6/2025). Not affiliated with the DMV.",
                color = muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Sign Lab ----------
data class SignDef(val key: String, val meaning: String, val explanation: String)

val SIGNS = listOf(
    SignDef("stop", "Stop completely, then proceed when safe", "The red octagon is used only for STOP."),
    SignDef("yield", "Yield — slow down, give right-of-way, stop if needed", "The downward triangle is always YIELD."),
    SignDef("do-not-enter", "Do not enter — traffic flows toward you", "You would be driving the wrong way. Never enter."),
    SignDef("no-uturn", "No U-turn allowed here", "Red circle and slash over a U-turn arrow = U-turns prohibited."),
    SignDef("school", "School zone / school crossing ahead", "The 5-sided pentagon marks school zones. Slow to 25 mph (or posted 15)."),
    SignDef("railroad", "Railroad crossing ahead", "The round yellow sign warns of tracks ahead. Look, listen, be ready to stop."),
    SignDef("workzone", "Road work ahead — slow down, obey flaggers", "Orange signs mark work zones. Fines are doubled."),
    SignDef("diamond", "Warning — hazard or condition change ahead", "Diamond shapes warn. Read the symbol and slow down."),
    SignDef("speed", "Speed limit 25 mph — maximum legal speed", "White rectangles are regulatory: the posted limit is the law."),
    SignDef("one-way", "One-way traffic in the direction of the arrow", "Traffic flows only the way the arrow points."),
    SignDef("merge", "Traffic merging from the right", "Adjust speed to let merging vehicles in safely."),
    SignDef("slippery", "Slippery road when wet", "Slow down on wet pavement; avoid sudden braking or steering."),
    SignDef("pedestrian", "Pedestrian crossing ahead", "Watch for people crossing and be ready to stop."),
    SignDef("hov", "HOV / carpool lane", "The diamond marks carpool lanes. Follow posted occupancy rules."),
    SignDef("no-parking", "No parking here", "Red circle and slash over P = parking prohibited."),
    SignDef("curve", "Sharp curve ahead", "Slow down before the curve, not in it.")
)

fun signQuestions(): List<Question> = SIGNS.mapIndexed { i, sign ->
    val distractors = SIGNS.filter { it.key != sign.key }.shuffled(Random(i * 7 + 3)).take(3).map { it.meaning }
    Question(
        id = 1000 + i,
        category = "Signs & Signals",
        difficulty = 2,
        text = "What does this sign mean?",
        options = listOf(sign.meaning) + distractors,
        correct = 0,
        explanation = sign.explanation,
        section = "Section 7",
        sign = sign.key
    )
}

@Composable
fun SignDrawing(key: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val cx = w / 2f; val cy = h / 2f
        fun poly(points: List<Offset>): Path = Path().apply {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        fun text(str: String, x: Float, y: Float, sizePx: Float, color: Color, bold: Boolean = true) {
            with(drawContext.canvas.nativeCanvas) {
                val paint = android.graphics.Paint().apply {
                    this.color = android.graphics.Color.argb(
                        (color.alpha * 255).toInt(), (color.red * 255).toInt(),
                        (color.green * 255).toInt(), (color.blue * 255).toInt()
                    )
                    textSize = sizePx
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                    typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                }
                drawText(str, x, y, paint)
            }
        }
        val yellow = Color(0xFFFFC53D)
        val red = Color(0xFFC1272D)
        val orange = Color(0xFFF07D18)
        when (key) {
            "stop" -> {
                val r = w * 0.48f
                val pts = (0 until 8).map {
                    val a = Math.toRadians(22.5 + it * 45)
                    Offset(cx + r * kotlin.math.cos(a).toFloat(), cy + r * kotlin.math.sin(a).toFloat())
                }
                drawPath(poly(pts), red)
                val r2 = r * 0.88f
                val pts2 = (0 until 8).map {
                    val a = Math.toRadians(22.5 + it * 45)
                    Offset(cx + r2 * kotlin.math.cos(a).toFloat(), cy + r2 * kotlin.math.sin(a).toFloat())
                }
                drawPath(poly(pts2), Color.White, style = Stroke(width = w * 0.02f))
                text("STOP", cx, cy + h * 0.09f, w * 0.24f, Color.White)
            }
            "yield" -> {
                val pts = listOf(Offset(cx, h * 0.92f), Offset(w * 0.04f, h * 0.10f), Offset(w * 0.96f, h * 0.10f))
                drawPath(poly(pts), Color.White)
                drawPath(poly(pts), red, style = Stroke(width = w * 0.10f))
            }
            "do-not-enter" -> {
                drawRoundRect(red, Offset(w * 0.03f, h * 0.14f), Size(w * 0.94f, h * 0.72f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
                drawCircle(Color.White, w * 0.30f, Offset(cx, cy - h * 0.08f))
                drawRect(red, Offset(cx - w * 0.24f, cy - h * 0.14f), Size(w * 0.48f, h * 0.12f))
                text("DO NOT ENTER", cx, cy + h * 0.32f, w * 0.13f, Color.White)
            }
            "no-uturn", "no-parking" -> {
                drawRect(Color.White, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.84f))
                drawRect(Color.Black, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.84f), style = Stroke(w * 0.02f))
                text(if (key == "no-uturn") "↩" else "P", cx, cy + h * 0.22f, w * 0.55f, Color.Black)
                drawCircle(red, w * 0.36f, Offset(cx, cy), style = Stroke(w * 0.07f))
                drawLine(red, Offset(cx - w * 0.25f, cy - h * 0.25f), Offset(cx + w * 0.25f, cy + h * 0.25f), strokeWidth = w * 0.07f)
            }
            "school" -> {
                val pts = listOf(
                    Offset(cx, h * 0.03f), Offset(w * 0.97f, h * 0.38f), Offset(w * 0.82f, h * 0.95f),
                    Offset(w * 0.18f, h * 0.95f), Offset(w * 0.03f, h * 0.38f)
                )
                drawPath(poly(pts), Color(0xFFC6D92E))
                drawPath(poly(pts), Color.Black, style = Stroke(w * 0.025f))
                text("SCHOOL", cx, cy + h * 0.05f, w * 0.20f, Color.Black)
                text("XING", cx, cy + h * 0.28f, w * 0.20f, Color.Black)
            }
            "railroad" -> {
                drawCircle(yellow, w * 0.47f, Offset(cx, cy))
                drawCircle(Color.Black, w * 0.47f, Offset(cx, cy), style = Stroke(w * 0.025f))
                drawLine(Color.Black, Offset(cx - w * 0.30f, cy - h * 0.30f), Offset(cx + w * 0.30f, cy + h * 0.30f), strokeWidth = w * 0.06f)
                drawLine(Color.Black, Offset(cx + w * 0.30f, cy - h * 0.30f), Offset(cx - w * 0.30f, cy + h * 0.30f), strokeWidth = w * 0.06f)
                text("R", cx - w * 0.27f, cy + h * 0.02f, w * 0.22f, Color.Black)
                text("R", cx + w * 0.27f, cy + h * 0.02f, w * 0.22f, Color.Black)
            }
            "workzone", "diamond", "merge", "slippery", "pedestrian", "curve" -> {
                val fill = if (key == "workzone") orange else yellow
                val pts = listOf(Offset(cx, h * 0.03f), Offset(w * 0.97f, cy), Offset(cx, h * 0.97f), Offset(w * 0.03f, cy))
                drawPath(poly(pts), fill)
                drawPath(poly(pts), Color.Black, style = Stroke(w * 0.025f))
                when (key) {
                    "workzone" -> text("WORK", cx, cy + h * 0.08f, w * 0.20f, Color.Black)
                    "diamond" -> text("!", cx, cy + h * 0.20f, w * 0.50f, Color.Black)
                    "merge" -> {
                        drawLine(Color.Black, Offset(cx - w * 0.06f, h * 0.78f), Offset(cx - w * 0.06f, h * 0.30f), strokeWidth = w * 0.05f)
                        drawLine(Color.Black, Offset(cx + w * 0.22f, h * 0.78f), Offset(cx - w * 0.02f, h * 0.45f), strokeWidth = w * 0.05f)
                        drawPath(poly(listOf(Offset(cx - w * 0.06f, h * 0.24f), Offset(cx - w * 0.14f, h * 0.38f), Offset(cx + w * 0.02f, h * 0.38f))), Color.Black)
                    }
                    "slippery" -> {
                        drawRoundRect(Color.Black, Offset(cx - w * 0.20f, cy - h * 0.22f), Size(w * 0.40f, h * 0.20f), androidx.compose.ui.geometry.CornerRadius(w * 0.05f))
                        drawLine(Color.Black, Offset(cx - w * 0.22f, cy + h * 0.20f), Offset(cx - w * 0.08f, cy + h * 0.12f), strokeWidth = w * 0.04f); drawLine(Color.Black, Offset(cx - w * 0.08f, cy + h * 0.12f), Offset(cx + w * 0.06f, cy + h * 0.20f), strokeWidth = w * 0.04f); drawLine(Color.Black, Offset(cx + w * 0.06f, cy + h * 0.20f), Offset(cx + w * 0.22f, cy + h * 0.12f), strokeWidth = w * 0.04f)
                    }
                    "pedestrian" -> {
                        drawCircle(Color.Black, w * 0.09f, Offset(cx, cy - h * 0.24f))
                        drawLine(Color.Black, Offset(cx, cy - h * 0.14f), Offset(cx - w * 0.05f, cy + h * 0.08f), strokeWidth = w * 0.06f)
                        drawLine(Color.Black, Offset(cx - w * 0.05f, cy + h * 0.08f), Offset(cx - w * 0.16f, cy + h * 0.32f), strokeWidth = w * 0.06f)
                        drawLine(Color.Black, Offset(cx - w * 0.05f, cy + h * 0.08f), Offset(cx + w * 0.14f, cy + h * 0.30f), strokeWidth = w * 0.06f)
                        drawLine(Color.Black, Offset(cx, cy - h * 0.08f), Offset(cx + w * 0.16f, cy + h * 0.06f), strokeWidth = w * 0.05f)
                    }
                    "curve" -> text("↱", cx, cy + h * 0.22f, w * 0.55f, Color.Black)
                }
            }
            "speed" -> {
                drawRect(Color.White, Offset(w * 0.16f, h * 0.05f), Size(w * 0.68f, h * 0.90f))
                drawRect(Color.Black, Offset(w * 0.16f, h * 0.05f), Size(w * 0.68f, h * 0.90f), style = Stroke(w * 0.025f))
                text("SPEED", cx, h * 0.28f, w * 0.17f, Color.Black)
                text("LIMIT", cx, h * 0.45f, w * 0.17f, Color.Black)
                text("25", cx, h * 0.82f, w * 0.42f, Color.Black)
            }
            "one-way" -> {
                drawRect(Color.Black, Offset(w * 0.03f, h * 0.28f), Size(w * 0.94f, h * 0.44f))
                text("ONE WAY →", cx, cy + h * 0.09f, w * 0.20f, Color.White)
            }
            "hov" -> {
                drawRect(Color.White, Offset(w * 0.10f, h * 0.10f), Size(w * 0.80f, h * 0.80f))
                drawRect(Color.Black, Offset(w * 0.10f, h * 0.10f), Size(w * 0.80f, h * 0.80f), style = Stroke(w * 0.02f))
                val pts = listOf(Offset(cx, h * 0.22f), Offset(w * 0.72f, cy), Offset(cx, h * 0.78f), Offset(w * 0.28f, cy))
                drawPath(poly(pts), Color.Black)
            }
            else -> {
                drawCircle(yellow, w * 0.45f, Offset(cx, cy))
                text("?", cx, cy + h * 0.15f, w * 0.4f, Color.Black)
            }
        }
    }
}

// ---------- Mascot & drawn icons (no emojis) ----------
@Composable
fun Mascot(variant: Int, gray: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        fun c(color: Color): Color = if (!gray) color else {
            val g = (color.red * 0.35f + color.green * 0.45f + color.blue * 0.2f)
            Color(g, g, g, color.alpha)
        }
        val skin = c(Color(0xFFF2B183))
        val skinDark = c(Color(0xFFDE9666))
        val hair = c(Color(0xFF2B2118))
        val shirt = c(when (variant) { 0 -> Color(0xFF12325E); 1 -> Color(0xFF0B1F3A); else -> Color(0xFFB33A2B) })
        val accent = c(Color(0xFFFFC53D))
        val cx = w / 2f
        // torso / shoulders
        val torso = Path().apply {
            moveTo(cx - w * 0.42f, h)
            cubicTo(cx - w * 0.42f, h * 0.72f, cx - w * 0.30f, h * 0.62f, cx - w * 0.16f, h * 0.58f)
            lineTo(cx + w * 0.16f, h * 0.58f)
            cubicTo(cx + w * 0.30f, h * 0.62f, cx + w * 0.42f, h * 0.72f, cx + w * 0.42f, h)
            close()
        }
        drawPath(torso, shirt)
        // collar V
        val collar = Path().apply {
            moveTo(cx - w * 0.13f, h * 0.58f); lineTo(cx, h * 0.76f); lineTo(cx + w * 0.13f, h * 0.58f); close()
        }
        drawPath(collar, c(Color.White))
        if (variant == 0) { // officer vest stripes
            drawLine(accent, Offset(cx - w * 0.30f, h * 0.86f), Offset(cx + w * 0.30f, h * 0.86f), strokeWidth = w * 0.05f)
        } else { // chest stripe
            drawLine(c(Color.White), Offset(cx - w * 0.26f, h * 0.84f), Offset(cx - w * 0.10f, h * 0.84f), strokeWidth = w * 0.045f)
        }
        // crossed arms
        drawLine(skinDark, Offset(cx - w * 0.34f, h * 0.97f), Offset(cx + w * 0.18f, h * 0.84f),
            strokeWidth = w * 0.13f, cap = StrokeCap.Round)
        drawLine(skin, Offset(cx + w * 0.34f, h * 0.97f), Offset(cx - w * 0.18f, h * 0.84f),
            strokeWidth = w * 0.13f, cap = StrokeCap.Round)
        // neck + ears + head
        drawRect(skinDark, Offset(cx - w * 0.09f, h * 0.46f), Size(w * 0.18f, h * 0.16f))
        drawCircle(skin, w * 0.055f, Offset(cx - w * 0.235f, h * 0.34f))
        drawCircle(skin, w * 0.055f, Offset(cx + w * 0.235f, h * 0.34f))
        drawCircle(skin, w * 0.24f, Offset(cx, h * 0.32f))
        // jaw shading
        drawArc(skinDark.copy(alpha = 0.35f), 20f, 140f, false,
            topLeft = Offset(cx - w * 0.24f, h * 0.32f - w * 0.24f), size = Size(w * 0.48f, w * 0.48f),
            style = Stroke(width = w * 0.03f))
        if (variant == 0) {
            // officer cap
            drawArc(shirt, 180f, 180f, true,
                topLeft = Offset(cx - w * 0.26f, h * 0.02f), size = Size(w * 0.52f, h * 0.30f))
            drawRoundRect(shirt, Offset(cx - w * 0.30f, h * 0.155f), Size(w * 0.60f, h * 0.055f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
            drawCircle(accent, w * 0.045f, Offset(cx, h * 0.10f))
        } else {
            // hair sweep
            val hairPath = Path().apply {
                moveTo(cx - w * 0.24f, h * 0.30f)
                cubicTo(cx - w * 0.26f, h * 0.08f, cx - w * 0.05f, h * 0.02f, cx + w * 0.10f, h * 0.06f)
                cubicTo(cx + w * 0.24f, h * 0.09f, cx + w * 0.25f, h * 0.20f, cx + w * 0.23f, h * 0.28f)
                cubicTo(cx + w * 0.12f, h * 0.17f, cx - w * 0.08f, h * 0.15f, cx - w * 0.24f, h * 0.30f)
                close()
            }
            drawPath(hairPath, hair)
        }
        // face: eyes, brows, nose, smile
        val ink = c(Color(0xFF241A12))
        drawCircle(ink, w * 0.028f, Offset(cx - w * 0.09f, h * 0.33f))
        drawCircle(ink, w * 0.028f, Offset(cx + w * 0.09f, h * 0.33f))
        drawLine(ink, Offset(cx - w * 0.14f, h * 0.275f), Offset(cx - w * 0.045f, h * 0.265f),
            strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(ink, Offset(cx + w * 0.045f, h * 0.265f), Offset(cx + w * 0.14f, h * 0.275f),
            strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(skinDark, Offset(cx, h * 0.35f), Offset(cx - w * 0.02f, h * 0.41f),
            strokeWidth = w * 0.02f, cap = StrokeCap.Round)
        drawArc(ink, 15f, 150f, false,
            topLeft = Offset(cx - w * 0.10f, h * 0.36f), size = Size(w * 0.20f, h * 0.14f),
            style = Stroke(width = w * 0.028f, cap = StrokeCap.Round))
    }
}

@Composable
fun AppIcon(key: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        fun x(v: Float) = v / 24f * w
        fun y(v: Float) = v / 24f * h
        val sw = w * 0.085f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = color, width: Float = sw) =
            drawLine(c, Offset(x(x1), y(y1)), Offset(x(x2), y(y2)), strokeWidth = width, cap = StrokeCap.Round)
        fun circle(cx: Float, cy: Float, r: Float, c: Color = color, fill: Boolean = false) =
            if (fill) drawCircle(c, x(r), Offset(x(cx), y(cy)))
            else drawCircle(c, x(r), Offset(x(cx), y(cy)), style = Stroke(width = sw))
        fun rect(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = color, fill: Boolean = false) =
            if (fill) drawRoundRect(c, Offset(x(x1), y(y1)), Size(x(x2 - x1), y(y2 - y1)),
                androidx.compose.ui.geometry.CornerRadius(x(2f)))
            else drawRoundRect(c, Offset(x(x1), y(y1)), Size(x(x2 - x1), y(y2 - y1)),
                androidx.compose.ui.geometry.CornerRadius(x(2f)), style = Stroke(width = sw))
        fun path(points: List<Pair<Float, Float>>, c: Color = color, fill: Boolean = false, close: Boolean = true) {
            val p = Path().apply {
                moveTo(x(points[0].first), y(points[0].second))
                points.drop(1).forEach { lineTo(x(it.first), y(it.second)) }
                if (close) close()
            }
            if (fill) drawPath(p, c) else drawPath(p, c, style = Stroke(width = sw, cap = StrokeCap.Round))
        }
        when (key) {
            "menu" -> { line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f) }
            "close" -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            "grid" -> {
            listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f).forEach { (fx, fy) ->
                drawRoundRect(color, Offset(w * fx - w * 0.16f, h * fy - h * 0.16f),
                    Size(w * 0.32f, h * 0.32f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
                    style = Stroke(width = sw))
            }
        }
        "home" -> { path(listOf(4f to 11f, 12f to 4f, 20f to 11f), close = false); path(listOf(6f to 10f, 6f to 20f, 18f to 20f, 18f to 10f), close = false); rect(10f, 14f, 14f, 20f) }
            "target" -> { circle(12f, 12f, 9f); circle(12f, 12f, 5f); circle(12f, 12f, 1.6f, fill = true) }
            "chart" -> { line(4f, 20f, 20f, 20f); line(7f, 20f, 7f, 13f); line(12f, 20f, 12f, 8f); line(17f, 20f, 17f, 11f) }
            "calendar" -> { rect(4f, 6f, 20f, 20f); line(4f, 10f, 20f, 10f); line(8f, 4f, 8f, 8f); line(16f, 4f, 16f, 8f); circle(12f, 15f, 1.6f, fill = true) }
            "flag" -> { line(6f, 21f, 6f, 4f); path(listOf(6f to 5f, 18f to 8f, 6f to 12f), fill = true) }
            "brain" -> { circle(9f, 9f, 5f); circle(15f, 9f, 5f); circle(9f, 15f, 5f); circle(15f, 15f, 5f) }
            "stop" -> {
                val pts = (0 until 8).map {
                    val a = Math.toRadians(22.5 + it * 45)
                    (12f + 8.5f * kotlin.math.cos(a).toFloat()) to (12f + 8.5f * kotlin.math.sin(a).toFloat())
                }
                path(pts, c = Color(0xFFC1272D), fill = true)
                line(8.5f, 12f, 15.5f, 12f, c = Color.White, width = sw * 1.4f)
            }
            "wrench" -> { circle(8f, 8f, 4.5f); line(11f, 11f, 19f, 19f, width = sw * 1.5f) }
            "bookmark" -> { path(listOf(7f to 4f, 17f to 4f, 17f to 20f, 12f to 16f, 7f to 20f)) }
            "star" -> {
                val pts = (0 until 10).map {
                    val a = Math.toRadians(-90.0 + it * 36)
                    val r = if (it % 2 == 0) 9f else 3.8f
                    (12f + r * kotlin.math.cos(a).toFloat()) to (12f + r * kotlin.math.sin(a).toFloat())
                }
                path(pts, fill = true)
            }
            "dice" -> {
                rect(3f, 8f, 15f, 20f); circle(6.5f, 11.5f, 1.3f, fill = true); circle(11.5f, 16.5f, 1.3f, fill = true); circle(9f, 14f, 1.3f, fill = true)
                rect(10f, 3f, 21f, 14f); circle(15.5f, 8.5f, 1.3f, fill = true)
            }
            "timer" -> { circle(12f, 13.5f, 8f); line(12f, 13.5f, 12f, 8.5f); line(12f, 13.5f, 16f, 15.5f); line(9f, 3f, 15f, 3f); line(12f, 3f, 12f, 5.5f) }
            "flame" -> {
                val p = Path().apply {
                    moveTo(x(12f), y(3f))
                    cubicTo(x(16f), y(8f), x(18.5f), y(11f), x(18.5f), y(15f))
                    cubicTo(x(18.5f), y(19f), x(15.5f), y(21.5f), x(12f), y(21.5f))
                    cubicTo(x(8.5f), y(21.5f), x(5.5f), y(19f), x(5.5f), y(15f))
                    cubicTo(x(5.5f), y(11f), x(8f), y(8f), x(12f), y(3f))
                    close()
                }
                drawPath(p, color)
            }
            "check" -> { path(listOf(4.5f to 12.5f, 9.5f to 17.5f, 19.5f to 6.5f), close = false) }
            "lock" -> { rect(6f, 11f, 18f, 20f); drawArc(color, 180f, 180f, false, topLeft = Offset(x(8.5f), y(4f)), size = Size(x(7f), y(9f)), style = Stroke(width = sw)); circle(12f, 15.5f, 1.6f, fill = true) }
            "moon" -> {
                val p = Path().apply {
                    moveTo(x(19f), y(15f))
                    cubicTo(x(15f), y(19f), x(7f), y(18f), x(5f), y(13f))
                    cubicTo(x(3.5f), y(8f), x(7f), y(4.5f), x(11f), y(4f))
                    cubicTo(x(8.5f), y(8f), x(10f), y(13f), x(14f), y(14.5f))
                    cubicTo(x(16f), y(15.2f), x(18f), y(15.2f), x(19f), y(15f))
                    close()
                }
                drawPath(p, color)
            }
            "shield" -> { path(listOf(12f to 3f, 19f to 6f, 19f to 12f, 12f to 21f, 5f to 12f, 5f to 6f)); path(listOf(9f to 12f, 11.2f to 14.2f, 15f to 9.8f), close = false) }
            "ban" -> { circle(12f, 12f, 9f); line(6f, 6f, 18f, 18f) }
            "doc" -> { rect(6f, 3f, 18f, 21f); line(9f, 8f, 15f, 8f); line(9f, 12f, 15f, 12f); line(9f, 16f, 13f, 16f) }
            "id" -> { rect(3f, 6f, 21f, 18f); circle(8f, 11f, 2.2f); path(listOf(5f to 16.5f, 8f to 14f, 11f to 16.5f), close = false); line(14f, 10f, 18f, 10f); line(14f, 14f, 18f, 14f) }
            "yield" -> { path(listOf(12f to 20f, 4f to 6f, 20f to 6f), c = Color(0xFFC1272D)); path(listOf(12f to 16.5f, 7.5f to 8.5f, 16.5f to 8.5f)) }
            "lanes" -> { line(7f, 3f, 5f, 21f); line(17f, 3f, 19f, 21f); line(12f, 4f, 12f, 8f); line(12f, 11f, 12f, 15f); line(12f, 18f, 12f, 21f) }
            "speed" -> { rect(6f, 3f, 18f, 21f); line(9f, 8f, 15f, 8f); circle(12f, 15f, 2.6f) }
            "bike" -> { circle(6.5f, 16f, 3.5f); circle(17.5f, 16f, 3.5f); path(listOf(6.5f to 16f, 10f to 9f, 15f to 9f, 17.5f to 16f, 10.5f to 16f, 12f to 9f), close = false); line(9f, 7f, 11f, 7f) }
            "crash" -> {
                val pts = (0 until 12).map {
                    val a = Math.toRadians(it * 30.0)
                    val r = if (it % 2 == 0) 9f else 4.5f
                    (12f + r * kotlin.math.cos(a).toFloat()) to (12f + r * kotlin.math.sin(a).toFloat())
                }
                path(pts)
            }
            else -> { circle(12f, 12f, 8f); circle(12f, 12f, 1.8f, fill = true) }
        }
    }
}

// ---------- Per-question scene picture ----------
@Composable
fun QuestionArt(q: Question) {
    Box(
        modifier = Modifier.fillMaxWidth().height(168.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            val rnd = Random(q.id * 131L + 17)
            val skies = listOf(
                listOf(Color(0xFF8ED8FF), Color(0xFFD9F3FF)),
                listOf(Color(0xFFFFC98A), Color(0xFFFFE9C9)),
                listOf(Color(0xFF7FB2E5), Color(0xFFCFE6FF)),
                listOf(Color(0xFFB8E6C8), Color(0xFFEAFBF0))
            )
            val sky = skies[q.id % skies.size]
            drawRect(sky[1])
            drawRect(sky[0], size = Size(w, h * 0.55f))
            // sun + clouds
            drawCircle(Color(0xFFFFD93D), h * 0.13f, Offset(w * 0.12f, h * 0.20f))
            listOf(0.34f to 0.16f, 0.62f to 0.10f, 0.85f to 0.22f).forEach { (fx, fy) ->
                val cxp = w * fx; val cyp = h * fy
                drawCircle(Color.White.copy(alpha = 0.92f), h * 0.075f, Offset(cxp, cyp))
                drawCircle(Color.White.copy(alpha = 0.92f), h * 0.10f, Offset(cxp + h * 0.09f, cyp + h * 0.02f))
                drawCircle(Color.White.copy(alpha = 0.92f), h * 0.07f, Offset(cxp + h * 0.18f, cyp))
            }
            // hills
            val hill = Path().apply {
                moveTo(0f, h * 0.62f)
                cubicTo(w * 0.25f, h * 0.38f, w * 0.40f, h * 0.58f, w * 0.58f, h * 0.52f)
                cubicTo(w * 0.78f, h * 0.45f, w * 0.90f, h * 0.58f, w, h * 0.55f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hill, Color(0xFF7BC96F))
            // road perspective
            val road = Path().apply {
                moveTo(w * 0.40f, h * 0.60f); lineTo(w * 0.60f, h * 0.60f)
                lineTo(w * 0.92f, h); lineTo(w * 0.08f, h); close()
            }
            drawPath(road, Color(0xFF3A4452))
            // center dashes shrinking to horizon
            var t = 0f
            while (t < 1f) {
                val y1 = h * (0.62f + 0.36f * t)
                val len = h * (0.02f + 0.07f * t)
                val wid = 2f + 7f * t
                drawRect(Color(0xFFFFC53D), Offset(w / 2f - wid / 2f, y1), Size(wid, len))
                t += 0.16f
            }
            // trees
            listOf(0.10f, 0.24f, 0.80f, 0.92f).forEachIndexed { i, fx ->
                val baseY = h * (0.78f - (i % 2) * 0.08f)
                drawRect(Color(0xFF7A4A21), Offset(w * fx - 3f, baseY - h * 0.10f), Size(6f, h * 0.12f))
                drawCircle(Color(0xFF2E9E5B), h * 0.085f, Offset(w * fx, baseY - h * 0.16f))
            }
            // car (color/position vary per question)
            val carColors = listOf(Color(0xFFD64545), Color(0xFF1CB0F6), Color(0xFFFF9600),
                Color(0xFF58CC02), Color(0xFFCE82FF), Color.White)
            val car = carColors[q.id % carColors.size]
            val carW = w * 0.30f; val carH = h * 0.30f
            val carX = w * (0.30f + (q.id % 3) * 0.05f)
            val carY = h * 0.98f - carH
            drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(carX, h * 0.965f),
                Size(carW, h * 0.035f), androidx.compose.ui.geometry.CornerRadius(20f))
            // body
            drawRoundRect(car, Offset(carX, carY + carH * 0.38f), Size(carW, carH * 0.52f),
                androidx.compose.ui.geometry.CornerRadius(carH * 0.22f))
            // cabin
            val cabin = Path().apply {
                moveTo(carX + carW * 0.16f, carY + carH * 0.42f)
                cubicTo(carX + carW * 0.26f, carY, carX + carW * 0.40f, carY - carH * 0.04f, carX + carW * 0.58f, carY)
                cubicTo(carX + carW * 0.76f, carY + carH * 0.04f, carX + carW * 0.86f, carY + carH * 0.24f, carX + carW * 0.90f, carY + carH * 0.42f)
                close()
            }
            drawPath(cabin, car)
            drawRoundRect(Color(0xFFBDEBFF), Offset(carX + carW * 0.30f, carY + carH * 0.08f),
                Size(carW * 0.42f, carH * 0.28f), androidx.compose.ui.geometry.CornerRadius(carH * 0.10f))
            // wheels + lights
            listOf(0.20f, 0.80f).forEach { fx ->
                drawCircle(Color(0xFF22262E), carH * 0.17f, Offset(carX + carW * fx, carY + carH * 0.90f))
                drawCircle(Color(0xFFC9D1DB), carH * 0.08f, Offset(carX + carW * fx, carY + carH * 0.90f))
            }
            drawCircle(Color(0xFFFFE58A), carH * 0.07f, Offset(carX + carW * 0.94f, carY + carH * 0.58f))
            drawCircle(Color(0xFFFF5A5A), carH * 0.06f, Offset(carX + carW * 0.05f, carY + carH * 0.58f))

            // category prop on the right
            val px = w * 0.80f; val py = h * 0.42f; val ps = h * 0.30f
            fun pole() = drawRect(Color(0xFF6B7686), Offset(px - 3f, py), Size(6f, h * 0.42f))
            when (q.category) {
                "Licensing & Permits" -> {
                    drawRoundRect(Color.White, Offset(px - ps * 0.75f, py - ps * 0.55f),
                        Size(ps * 1.5f, ps * 1.05f), androidx.compose.ui.geometry.CornerRadius(14f))
                    drawCircle(Color(0xFF1CB0F6), ps * 0.26f, Offset(px - ps * 0.38f, py - ps * 0.12f))
                    drawRect(Color(0xFFC9D1DB), Offset(px - ps * 0.02f, py - ps * 0.32f), Size(ps * 0.58f, ps * 0.13f))
                    drawRect(Color(0xFFC9D1DB), Offset(px - ps * 0.02f, py - ps * 0.08f), Size(ps * 0.58f, ps * 0.13f))
                    drawRect(Color(0xFF58CC02), Offset(px - ps * 0.60f, py + ps * 0.24f), Size(ps * 1.2f, ps * 0.14f))
                }
                "Right-of-Way" -> {
                    pole()
                    val tri = Path().apply {
                        moveTo(px, py + ps * 0.55f); lineTo(px - ps * 0.62f, py - ps * 0.45f)
                        lineTo(px + ps * 0.62f, py - ps * 0.45f); close()
                    }
                    drawPath(tri, Color.White)
                    drawPath(tri, Color(0xFFC1272D), style = Stroke(width = ps * 0.16f))
                }
                "Lanes & Turns" -> {
                    drawLine(Color.White, Offset(px, py + ps * 0.55f), Offset(px, py - ps * 0.25f),
                        strokeWidth = ps * 0.16f, cap = StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(px, py - ps * 0.62f); lineTo(px - ps * 0.34f, py - ps * 0.16f)
                        lineTo(px + ps * 0.34f, py - ps * 0.16f); close()
                    }
                    drawPath(head, Color.White)
                    drawArc(Color(0xFFFFC53D), -40f, 200f, false,
                        topLeft = Offset(px - ps * 0.55f, py - ps * 0.1f), size = Size(ps * 1.1f, ps * 1.1f),
                        style = Stroke(width = ps * 0.12f, cap = StrokeCap.Round))
                }
                "Speed & Parking" -> {
                    pole()
                    drawRect(Color.White, Offset(px - ps * 0.48f, py - ps * 0.75f), Size(ps * 0.96f, ps * 1.25f))
                    drawRect(Color.Black, Offset(px - ps * 0.48f, py - ps * 0.75f), Size(ps * 0.96f, ps * 1.25f),
                        style = Stroke(width = 4f))
                    with(drawContext.canvas.nativeCanvas) {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.BLACK
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                            textSize = ps * 0.30f
                        }
                        drawText("SPEED", px, py - ps * 0.38f, paint)
                        drawText("LIMIT", px, py - ps * 0.08f, paint)
                        paint.textSize = ps * 0.62f
                        drawText("25", px, py + ps * 0.42f, paint)
                    }
                }
                "Sharing the Road" -> {
                    // truck
                    drawRoundRect(Color(0xFF1CB0F6), Offset(px - ps * 0.85f, py - ps * 0.55f),
                        Size(ps * 1.05f, ps * 0.95f), androidx.compose.ui.geometry.CornerRadius(8f))
                    drawRoundRect(Color(0xFF0E7C7B), Offset(px + ps * 0.20f, py - ps * 0.18f),
                        Size(ps * 0.55f, ps * 0.58f), androidx.compose.ui.geometry.CornerRadius(8f))
                    drawRect(Color(0xFFBDEBFF), Offset(px + ps * 0.34f, py - ps * 0.08f), Size(ps * 0.30f, ps * 0.26f))
                    listOf(-0.55f, 0.45f).forEach { fx ->
                        drawCircle(Color(0xFF22262E), ps * 0.17f, Offset(px + ps * fx, py + ps * 0.45f))
                        drawCircle(Color(0xFFC9D1DB), ps * 0.08f, Offset(px + ps * fx, py + ps * 0.45f))
                    }
                }
                "Safe Driving" -> {
                    // rain + shield
                    repeat(9) { i ->
                        val rx = px - ps * 0.7f + (i % 3) * ps * 0.55f
                        val ry = py - ps * 0.75f + (i / 3) * ps * 0.42f
                        drawLine(Color(0xFF1CB0F6), Offset(rx, ry), Offset(rx - ps * 0.12f, ry + ps * 0.30f),
                            strokeWidth = 5f, cap = StrokeCap.Round)
                    }
                    val shield = Path().apply {
                        moveTo(px, py + ps * 0.05f)
                        lineTo(px + ps * 0.42f, py + ps * 0.22f)
                        cubicTo(px + ps * 0.42f, py + ps * 0.62f, px + ps * 0.2f, py + ps * 0.85f, px, py + ps * 0.98f)
                        cubicTo(px - ps * 0.2f, py + ps * 0.85f, px - ps * 0.42f, py + ps * 0.62f, px - ps * 0.42f, py + ps * 0.22f)
                        close()
                    }
                    drawPath(shield, Color(0xFF58CC02))
                }
                "Alcohol & Drugs" -> {
                    // bottle with ban circle
                    drawRoundRect(Color(0xFF2E7D4F), Offset(px - ps * 0.26f, py - ps * 0.25f),
                        Size(ps * 0.52f, ps * 1.05f), androidx.compose.ui.geometry.CornerRadius(12f))
                    drawRect(Color(0xFF2E7D4F), Offset(px - ps * 0.11f, py - ps * 0.72f), Size(ps * 0.22f, ps * 0.5f))
                    drawRect(Color.White, Offset(px - ps * 0.26f, py + ps * 0.12f), Size(ps * 0.52f, ps * 0.34f))
                    drawCircle(Color(0xFFD64545), ps * 0.72f, Offset(px, py), style = Stroke(width = ps * 0.15f))
                    drawLine(Color(0xFFD64545), Offset(px - ps * 0.5f, py - ps * 0.5f),
                        Offset(px + ps * 0.5f, py + ps * 0.5f), strokeWidth = ps * 0.15f, cap = StrokeCap.Round)
                }
                "Insurance & Collisions" -> {
                    val pts = (0 until 12).map {
                        val a = Math.toRadians(it * 30.0)
                        val r = if (it % 2 == 0) ps * 0.78f else ps * 0.40f
                        Offset(px + r * kotlin.math.cos(a).toFloat(), py + r * kotlin.math.sin(a).toFloat())
                    }
                    val star = Path().apply {
                        moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
                    }
                    drawPath(star, Color(0xFFFF9600))
                    drawCircle(Color(0xFFFFC53D), ps * 0.30f, Offset(px, py))
                }
                "Registration & Seniors" -> {
                    drawRoundRect(Color.White, Offset(px - ps * 0.52f, py - ps * 0.72f),
                        Size(ps * 1.04f, ps * 1.44f), androidx.compose.ui.geometry.CornerRadius(12f))
                    drawRect(Color(0xFF1CB0F6), Offset(px - ps * 0.52f, py - ps * 0.72f), Size(ps * 1.04f, ps * 0.30f))
                    repeat(3) { i ->
                        drawRect(Color(0xFFC9D1DB), Offset(px - ps * 0.36f, py - ps * 0.22f + i * ps * 0.30f),
                            Size(ps * 0.72f, ps * 0.13f))
                    }
                    drawCircle(Color(0xFF58CC02), ps * 0.20f, Offset(px + ps * 0.30f, py + ps * 0.48f))
                }
                else -> {
                    // generic warning diamond
                    pole()
                    val dia = Path().apply {
                        moveTo(px, py - ps * 0.72f); lineTo(px + ps * 0.62f, py)
                        lineTo(px, py + ps * 0.72f); lineTo(px - ps * 0.62f, py); close()
                    }
                    drawPath(dia, Color(0xFFFFC53D))
                    drawPath(dia, Color.Black, style = Stroke(width = 4f))
                    drawCircle(Color.Black, ps * 0.09f, Offset(px, py + ps * 0.34f))
                    drawRect(Color.Black, Offset(px - ps * 0.055f, py - ps * 0.42f), Size(ps * 0.11f, ps * 0.52f))
                }
            }
        }
        if (q.sign != null) {
            Box(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                SignDrawing(q.sign, Modifier.size(104.dp))
            }
        }
    }
}
