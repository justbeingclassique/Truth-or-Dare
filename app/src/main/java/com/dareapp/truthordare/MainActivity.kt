@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.dareapp.truthordare

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import kotlin.math.floor
import kotlin.random.Random
import androidx.compose.animation.core.animateFloat

const val MIX = "Mix"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleRefresh(applicationContext)
        Thread { RemoteCards.refresh(applicationContext) }.start()
        setContent { Root() }
    }

    override fun onPause() {
        super.onPause()
        Audio.onPause()
    }

    override fun onResume() {
        super.onResume()
        Audio.onResume()
    }
}

fun loadList(p: SharedPreferences, key: String): List<String> = try {
    val a = JSONArray(p.getString(key, "[]"))
    List(a.length()) { a.getString(it) }
} catch (e: Exception) {
    emptyList()
}

fun saveList(p: SharedPreferences, key: String, v: List<String>) {
    p.edit().putString(key, JSONArray(v).toString()).apply()
}

class AppSettings(private val prefs: SharedPreferences) {
    var count by mutableIntStateOf(prefs.getInt("count", 2).coerceIn(2, 12))
    val names = mutableStateListOf<String>().apply {
        val saved = loadList(prefs, "names")
        for (i in 0 until 12) add(saved.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Player ${i + 1}")
    }
    var target by mutableIntStateOf(prefs.getInt("target", 50).coerceIn(10, 500))
    var sfx by mutableStateOf(prefs.getBoolean("sfx", true))
    var music by mutableStateOf(prefs.getBoolean("music", true))
    var customTruths by mutableStateOf(loadList(prefs, "custom_truths"))
    var customDares by mutableStateOf(loadList(prefs, "custom_dares"))

    fun save() {
        prefs.edit().putInt("count", count).putInt("target", target).putBoolean("sfx", sfx).putBoolean("music", music).apply()
        saveList(prefs, "names", names.toList())
    }

    fun addCard(isTruth: Boolean, text: String) {
        if (isTruth) {
            customTruths = customTruths + text
            saveList(prefs, "custom_truths", customTruths)
        } else {
            customDares = customDares + text
            saveList(prefs, "custom_dares", customDares)
        }
    }

    fun seated(): List<String> =
        names.take(count).mapIndexed { i, s -> s.trim().ifEmpty { "Player ${i + 1}" } }
}

data class GameConfig(
    val level: String,
    val players: List<String>,
    val cats: List<String>,
    val customTruths: List<String>,
    val customDares: List<String>,
    val target: Int
)

enum class Screen(val depth: Int) { AGE(0), HOME(1), PLAY(2), MENU(2), SETTINGS(2), GAME(3) }

@Composable
fun Root() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("app", Context.MODE_PRIVATE) }
    val settings = remember { AppSettings(prefs) }
    var ageOk by remember { mutableStateOf(prefs.getBoolean("age_ok", false)) }
    var screen by remember { mutableStateOf(Screen.HOME) }
    var game by remember { mutableStateOf<GameConfig?>(null) }
    val lastGame = remember { arrayOfNulls<GameConfig>(1) }
    game?.let { lastGame[0] = it }
    var gameTier by remember { mutableStateOf<String?>(null) }

    val shown = if (!ageOk) Screen.AGE else screen
    val themeTier = if (shown == Screen.GAME) gameTier else null
    val musicTier = if (shown == Screen.GAME) game?.level?.takeIf { it != MIX } else null

    LaunchedEffect(settings.sfx) { Audio.sfxOn = settings.sfx }
    LaunchedEffect(settings.music) { Audio.setMusic(settings.music) }
    LaunchedEffect(musicTier) { Audio.setTier(musicTier) }

    fun start(level: String) {
        val raw = settings.seated()
        val seen = mutableSetOf<String>()
        val names = raw.mapIndexed { i, s ->
            if (seen.add(s)) s else "$s ${i + 1}".also { seen.add(it) }
        }
        val hasCustom = settings.customTruths.isNotEmpty() || settings.customDares.isNotEmpty()
        val cats = when (level) {
            MIX -> Cards.categories + (if (hasCustom) listOf("Custom") else emptyList())
            else -> listOf(level)
        }
        game = GameConfig(level, names, cats, settings.customTruths, settings.customDares, settings.target)
        gameTier = if (level == MIX) null else level
        screen = Screen.GAME
    }

    AppTheme(themeTier) {
        BackHandler(enabled = shown != Screen.HOME && shown != Screen.AGE) {
            if (shown == Screen.GAME) {
                game = null
                gameTier = null
                screen = Screen.PLAY
            } else {
                screen = Screen.HOME
            }
        }
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                val fwd = targetState.depth > initialState.depth
                val same = targetState.depth == initialState.depth
                if (same) {
                    fadeIn(tween(300)) togetherWith fadeOut(tween(200))
                } else if (fwd) {
                    (fadeIn(tween(380)) + slideInHorizontally(tween(380)) { it / 6 }) togetherWith
                        (fadeOut(tween(260)) + slideOutHorizontally(tween(380)) { -it / 8 })
                } else {
                    (fadeIn(tween(380)) + slideInHorizontally(tween(380)) { -it / 6 }) togetherWith
                        (fadeOut(tween(260)) + slideOutHorizontally(tween(380)) { it / 8 })
                }
            },
            label = "screen"
        ) { s ->
            when (s) {
                Screen.AGE -> AgeGate(
                    onConfirm = {
                        prefs.edit().putBoolean("age_ok", true).apply()
                        ageOk = true
                    },
                    onDecline = { (ctx as? ComponentActivity)?.finishAffinity() }
                )
                Screen.HOME -> HomeScreen(
                    settings = settings,
                    onPlay = { Audio.tap(); screen = Screen.PLAY },
                    onMenu = { Audio.tap(); screen = Screen.MENU },
                    onSettings = { Audio.tap(); screen = Screen.SETTINGS }
                )
                Screen.PLAY -> PlayScreen(
                    settings = settings,
                    onBack = { screen = Screen.HOME },
                    onChangePlayers = { screen = Screen.SETTINGS },
                    onLevel = { Audio.tap(); start(it) }
                )
                Screen.MENU -> MenuHubScreen(settings, onBack = { screen = Screen.HOME })
                Screen.SETTINGS -> SettingsScreen(settings, onBack = { screen = Screen.HOME })
                Screen.GAME -> {
                    val cfg = game ?: lastGame[0]
                    if (cfg != null) {
                        GameScreen(
                            cfg = cfg,
                            onTier = { gameTier = it },
                            onExit = {
                                game = null
                                gameTier = null
                                screen = Screen.PLAY
                            }
                        )
                    }
                }
            }
        }
    }
}

// Appears with a short delay, sliding/scaling in. Used to "bring out" buttons and tiers.
@Composable
fun Staggered(index: Int, fromSide: Int = 0, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(80L * index)
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(380)) +
            (if (fromSide == 0) slideInVertically(tween(380)) { it / 3 } else slideInHorizontally(tween(420)) { fromSide * it }) +
            scaleIn(tween(380), initialScale = 0.92f)
    ) { content() }
}

@Composable
fun AgeGate(onConfirm: () -> Unit, onDecline: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("21+", fontSize = 72.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            "This game contains adult language and sexually explicit content. You must be 21 or older to play.",
            textAlign = TextAlign.Center,
            fontSize = 16.sp
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) {
            Text("I'm 21 or older", modifier = Modifier.padding(8.dp))
        }
        TextButton(onClick = onDecline) { Text("I'm under 21") }
    }
}

// ------------------------------------------------------------------- home
@Composable
fun HomeScreen(settings: AppSettings, onPlay: () -> Unit, onMenu: () -> Unit, onSettings: () -> Unit) {
    val spin = rememberInfiniteTransition(label = "idleSpin")
    val angle = spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
        label = "angle"
    )
    Box(Modifier.fillMaxSize()) {
        TableScene(
            names = settings.seated(),
            current = 0,
            highlight = false,
            rotation = { angle.value },
            modifier = Modifier.fillMaxSize(),
            dim = 0.6f
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))
            )
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Staggered(0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "TRUTH OR DARE",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text("21+", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Staggered(1) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth().height(60.dp)
                ) { Text("Play", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(14.dp))
            Staggered(2) {
                OutlinedButton(
                    onClick = onMenu,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Menu", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(12.dp))
            Staggered(3) {
                OutlinedButton(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Settings", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

// ---------------------------------------------------------------- play (tiers)
@Composable
fun PlayScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onChangePlayers: () -> Unit,
    onLevel: (String) -> Unit
) {
    val hasCustom = settings.customTruths.isNotEmpty() || settings.customDares.isNotEmpty()
    val levels = buildList {
        addAll(Cards.categories)
        add(MIX)
        if (hasCustom) add("Custom")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onChangePlayers) {
                Text(if (settings.count == 2) "2 players · couple mode" else "${settings.count} players · group mode")
            }
        }
        Text("Choose your level", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text("The higher the heat, the hotter it gets.", fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(16.dp))
        levels.forEachIndexed { index, level ->
            Staggered(index, fromSide = if (index % 2 == 0) -1 else 1) {
                Column {
                    LevelCard(level, onClick = { onLevel(level) })
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun LevelCard(level: String, onClick: () -> Unit) {
    val t = if (level == MIX) Themes.default else Themes.of(level)
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(t.bgBottom, lerp(t.bgBottom, t.primary, 0.55f))))
            .border(1.dp, t.primary.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (level == MIX) "Mix It Up" else level,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(Cards.blurb(level), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
        }
        val heat = Cards.heat(level)
        Row {
            repeat(5) { i ->
                Box(
                    Modifier
                        .padding(2.dp)
                        .size(8.dp)
                        .background(if (i < heat) t.secondary else Color.White.copy(alpha = 0.18f), CircleShape)
                )
            }
        }
    }
}

// ----------------------------------------------------------------- menu hub
@Composable
fun MenuHubScreen(settings: AppSettings, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    val mine = settings.customTruths.size + settings.customDares.size

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.width(8.dp))
            Text("Menu", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))
        val rows = listOf(
            Triple("How to play", "Spinning, scoring, swap and skip", { dialog = "how" }),
            Triple("House rules", "Consent, limits and staying safe", { dialog = "rules" }),
            Triple("My cards", if (mine == 0) "Write your own truths and dares" else "$mine of your own cards · tap to add more", { showAdd = true }),
            Triple("Refresh cards", "Download the newest cards from your repo", {
                Thread {
                    val ok = RemoteCards.refresh(ctx.applicationContext)
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            ctx,
                            if (ok) "New cards downloaded" else "Couldn't reach your repo (check internet)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.start()
            }),
            Triple("About", "Version, fonts and sound", { dialog = "about" })
        )
        rows.forEachIndexed { i, (title, sub, action) ->
            Staggered(i) {
                Column {
                    HubRow(title, sub) { Audio.tap(); action() }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    when (dialog) {
        "how" -> InfoDialog(
            "How to play",
            "1. Choose how many people are playing in Settings (2 to 12). With 2 players every card is written for the two of you.\n\n" +
                "2. Tap Play and pick a level. Mix It Up shuffles every level together.\n\n" +
                "3. Tap the bottle to spin it. Whoever it points at chooses Truth (+1) or Dare (+2).\n\n" +
                "4. Swap draws a new card, Skip passes with no points, Done scores.\n\n" +
                "5. Dares come with a 60 second timer.\n\n" +
                "6. First to the match points (50 by default, change it in Settings) wins, and the loser takes an ultimate dare.",
            onClose = { dialog = null }
        )
        "rules" -> InfoDialog(
            "House rules",
            "• Everyone playing must be 21 or older and want to be there.\n\n" +
                "• Agree your limits before you start. Anyone can Skip any card, no questions asked.\n\n" +
                "• Check in with each other as the heat goes up, and stop the moment anyone says stop.\n\n" +
                "• Take care with props, ties and anything edible. Check for allergies, and keep protection handy.\n\n" +
                "• Dares are suggestions, never obligations.",
            onClose = { dialog = null }
        )
        "about" -> InfoDialog(
            "About",
            "Truth or Dare 21+\n\nFont: Inter\nAll music and sound effects are generated inside the app.\nCards refresh from your GitHub repo.",
            onClose = { dialog = null }
        )
    }
    if (showAdd) {
        AddCardDialog(
            onDismiss = { showAdd = false },
            onAdd = { isTruth, text ->
                settings.addCard(isTruth, text)
                showAdd = false
            }
        )
    }
}

@Composable
fun HubRow(title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
    }
}

@Composable
fun InfoDialog(title: String, body: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(body) } },
        confirmButton = { TextButton(onClick = onClose) { Text("Got it") } }
    )
}

// ---------------------------------------------------------------- settings
@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit) {
    DisposableEffect(Unit) { onDispose { settings.save() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.width(8.dp))
            Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))

        Text("Number of players", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 2..12) {
                FilterChip(
                    selected = settings.count == n,
                    onClick = {
                        settings.count = n
                        settings.save()
                        Audio.tap()
                    },
                    label = { Text("$n") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Crossfade(targetState = settings.count == 2, label = "mode") { two ->
            Text(
                if (two) "Two players: every card is written for the two of you."
                else "${settings.count} players: cards are written for a group.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("Player names", fontWeight = FontWeight.SemiBold)
        for (i in 0 until settings.count) {
            OutlinedTextField(
                value = settings.names[i],
                onValueChange = { settings.names[i] = it.take(14) },
                singleLine = true,
                label = { Text("Player ${i + 1}") },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("Match points", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in listOf(25, 50, 75, 100)) {
                FilterChip(
                    selected = settings.target == n,
                    onClick = {
                        settings.target = n
                        settings.save()
                        Audio.tap()
                    },
                    label = { Text("$n") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "First to ${settings.target} points wins, and the loser takes an ultimate dare. Truth is worth 1, dare is worth 2.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(Modifier.height(20.dp))
        Text("Sound", fontWeight = FontWeight.SemiBold)
        SwitchRow("Sound effects", settings.sfx) {
            settings.sfx = it
            settings.save()
        }
        SwitchRow("Music", settings.music) {
            settings.music = it
            settings.save()
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun AddCardDialog(onDismiss: () -> Unit, onAdd: (Boolean, String) -> Unit) {
    var isTruth by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add your own card") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isTruth, onClick = { isTruth = true }, label = { Text("Truth") })
                    FilterChip(selected = !isTruth, onClick = { isTruth = false }, label = { Text("Dare") })
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("Type your truth or dare") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onAdd(isTruth, text.trim()) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------------------ game
enum class Phase { IDLE, SPINNING, PICKED, CARD, MATCH_OVER }

@Composable
fun GameScreen(cfg: GameConfig, onTier: (String?) -> Unit, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val remote = remember { RemoteCards.load(ctx) }
    val seen = remember { mutableSetOf<String>() }
    val scores = remember { mutableStateMapOf<String, Int>().apply { cfg.players.forEach { put(it, 0) } } }
    val rot = remember { Animatable(0f) }
    val pair = cfg.players.size == 2

    var phase by remember { mutableStateOf(Phase.IDLE) }
    var current by remember { mutableIntStateOf(0) }
    var isTruth by remember { mutableStateOf(true) }
    var card by remember { mutableStateOf("") }
    var cardCat by remember { mutableStateOf<String?>(null) }
    var secs by remember { mutableIntStateOf(60) }
    var showScores by remember { mutableStateOf(false) }
    var winnerName by remember { mutableStateOf("") }
    var loserNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var ultimate by remember { mutableStateOf("") }

    // A single level keeps its colours; Mix shifts to each card's level
    LaunchedEffect(phase, cardCat) {
        onTier(if (cfg.level == MIX) (if (phase == Phase.CARD) cardCat else null) else cfg.level)
    }

    // one click each time the bottle passes a player
    LaunchedEffect(phase) {
        if (phase == Phase.SPINNING) {
            val seg = 360f / cfg.players.size
            var last = floor(rot.value / seg).toInt()
            snapshotFlow { rot.value }.collect { v ->
                val k = floor(v / seg).toInt()
                if (k != last) {
                    last = k
                    Audio.tick()
                }
            }
        }
    }

    fun pool(truth: Boolean): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val keys = if (pair) listOf("both", "pair") else listOf("both", "group")
        for (k in keys) {
            val bank = remote[k] ?: continue
            val m = if (truth) bank.truths else bank.dares
            for (c in cfg.cats) m[c].orEmpty().forEach { out.add(c to it) }
        }
        if ("Custom" in cfg.cats) {
            (if (truth) cfg.customTruths else cfg.customDares).forEach { out.add("Custom" to it) }
        }
        return out
    }

    fun draw(truth: Boolean): Pair<String, String> {
        val fresh = pool(truth).filter { it.second !in seen }
        if (fresh.isNotEmpty() && Random.nextInt(100) < 70) {
            val c = fresh.random()
            seen.add(c.second)
            return c
        }
        val genCats = cfg.cats.filter { it != "Custom" }
        if (genCats.isNotEmpty()) {
            repeat(40) {
                val cat = genCats.random()
                val text = if (truth) Gen.truth(cat, pair) else Gen.dare(cat, pair)
                if (text.isNotEmpty() && text !in seen) {
                    seen.add(text)
                    return cat to text
                }
            }
        }
        if (fresh.isNotEmpty()) {
            val c = fresh.random()
            seen.add(c.second)
            return c
        }
        seen.clear()
        val all = pool(truth)
        return if (all.isEmpty()) {
            "Custom" to "No cards here yet. Add your own in the Menu!"
        } else {
            all.random()
        }
    }

    fun spin() {
        if (phase != Phase.IDLE) return
        val n = cfg.players.size
        val next = Random.nextInt(n)
        val base = rot.value
        val target = next * 360f / n
        val delta = (((target - base) % 360f) + 360f) % 360f
        val end = base + 5 * 360f + delta
        phase = Phase.SPINNING
        Audio.whoosh()
        scope.launch {
            rot.animateTo(end, tween(4200, easing = CubicBezierEasing(0.12f, 0.6f, 0.18f, 1f)))
            current = next
            phase = Phase.PICKED
            Audio.thud()
        }
    }

    fun choose(truth: Boolean) {
        val (cat, text) = draw(truth)
        isTruth = truth
        card = text
        cardCat = cat
        phase = Phase.CARD
        Audio.chime()
    }

    fun finish(done: Boolean) {
        if (done) {
            val name = cfg.players[current]
            val total = (scores[name] ?: 0) + (if (isTruth) 1 else 2)
            scores[name] = total
            if (total >= cfg.target) {
                val others = cfg.players.filter { it != name }
                val lowest = others.minOf { scores[it] ?: 0 }
                val level = when (cfg.level) {
                    MIX -> Cards.categories.random()
                    "Custom" -> "Real Life"
                    else -> cfg.level
                }
                winnerName = name
                loserNames = others.filter { (scores[it] ?: 0) == lowest }
                ultimate = Ultimate.pick(level, pair)
                phase = Phase.MATCH_OVER
                Audio.fanfare()
                return
            }
            Audio.done()
        } else {
            Audio.tap()
        }
        phase = Phase.IDLE
    }

    fun rematch() {
        cfg.players.forEach { scores[it] = 0 }
        winnerName = ""
        loserNames = emptyList()
        phase = Phase.IDLE
        Audio.tap()
    }

    LaunchedEffect(phase, card) {
        if (phase == Phase.CARD && !isTruth) {
            secs = 60
            while (secs > 0) {
                delay(1000)
                secs--
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cfg.players.forEach { p ->
                    AssistChip(onClick = {}, label = { Text("$p: ${scores[p] ?: 0}") })
                }
            }
            TextButton(onClick = { showScores = true }) { Text("End") }
        }

        val leader = scores.maxByOrNull { it.value }
        val leaderScore = leader?.value ?: 0
        val prog by animateFloatAsState(
            (leaderScore.toFloat() / cfg.target).coerceIn(0f, 1f),
            tween(500),
            label = "matchProgress"
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                "First to ${cfg.target}" + if (leaderScore > 0) "  ·  ${leader?.key} leads with $leaderScore" else "",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.7f)
            )
            LinearProgressIndicator(
                progress = { prog },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
        }

        TableScene(
            names = cfg.players,
            current = current,
            highlight = phase == Phase.PICKED || phase == Phase.CARD || phase == Phase.MATCH_OVER,
            rotation = { rot.value },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 5 }) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            label = "panel"
        ) { ph ->
            val name = cfg.players[current]
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when (ph) {
                    Phase.IDLE -> Button(onClick = { spin() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Spin the bottle", modifier = Modifier.padding(8.dp))
                    }
                    Phase.SPINNING -> Text("Spinning...", fontSize = 18.sp)
                    Phase.PICKED -> {
                        Text("$name, truth or dare?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FilledTonalButton(onClick = { choose(true) }, modifier = Modifier.weight(1f)) {
                                Text("Truth (+1)", modifier = Modifier.padding(6.dp))
                            }
                            Button(onClick = { choose(false) }, modifier = Modifier.weight(1f)) {
                                Text("Dare (+2)", modifier = Modifier.padding(6.dp))
                            }
                        }
                    }
                    Phase.MATCH_OVER -> {
                        Text(
                            "$winnerName wins!",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${scores[winnerName] ?: 0} points",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "ULTIMATE DARE for ${loserNames.joinToString(" & ")}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(ultimate, textAlign = TextAlign.Center, fontSize = 19.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Everyone's limits still apply. Stop if anything hurts.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = onExit, modifier = Modifier.weight(1f)) { Text("Back to levels") }
                            Button(onClick = { rematch() }, modifier = Modifier.weight(1f)) { Text("Done · Rematch") }
                        }
                    }
                    Phase.CARD -> {
                        Text(
                            "$name  ·  ${if (isTruth) "TRUTH" else "DARE"}  ·  ${cardCat.orEmpty()}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(8.dp))
                        AnimatedContent(
                            targetState = card,
                            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                            label = "cardText"
                        ) { t ->
                            Text(t, textAlign = TextAlign.Center, fontSize = 20.sp)
                        }
                        if (!isTruth) {
                            Spacer(Modifier.height(8.dp))
                            Text("0:${secs.toString().padStart(2, '0')}", fontSize = 22.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { choose(isTruth) }, modifier = Modifier.weight(1f)) { Text("Swap") }
                            OutlinedButton(onClick = { finish(false) }, modifier = Modifier.weight(1f)) { Text("Skip") }
                            Button(onClick = { finish(true) }, modifier = Modifier.weight(1f)) { Text("Done") }
                        }
                    }
                }
            }
        }
    }

    if (showScores) {
        val sorted = scores.entries.sortedByDescending { it.value }
        AlertDialog(
            onDismissRequest = { showScores = false },
            title = { Text("Scoreboard") },
            text = {
                Column {
                    sorted.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(e.key)
                            Text("${e.value}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onExit) { Text("Finish game") } },
            dismissButton = { TextButton(onClick = { showScores = false }) { Text("Keep playing") } }
        )
    }
}
