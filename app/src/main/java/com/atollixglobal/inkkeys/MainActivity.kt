package com.atollixglobal.inkkeys

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.atollixglobal.inkkeys.ui.HomeIcon
import com.atollixglobal.inkkeys.ui.PrivacyIcon
import com.atollixglobal.inkkeys.ui.SettingsIcon
import com.atollixglobal.inkkeys.ui.ThemesIcon

// InkKeys settings app — English UI, docked bottom navigation.
private val Bg = Color(0xFF171310)
private val Card = Color(0xFF241D17)
private val CardBorder = Color(0xFF3A2F24)
private val Ink = Color(0xFFF5EFE6)
private val Muted = Color(0xFFCBBFA9)
private val Accent = Color(0xFFE8B34B)
private val AccentInk = Color(0xFF241A08)
private val Green = Color(0xFF69B578)

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REQUEST_MIC = "request_mic"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val askMic = intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true
        setContent { InkKeysApp(askMicOnStart = askMic) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val askMic = intent.getBooleanExtra(EXTRA_REQUEST_MIC, false)
        setContent { InkKeysApp(askMicOnStart = askMic) }
    }
}

private enum class Tab(val label: String) { HOME("Home"), THEMES("Themes"), SETTINGS("Settings"), PRIVACY("Privacy") }

@Composable
private fun InkKeysApp(askMicOnStart: Boolean) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(if (askMicOnStart) Tab.SETTINGS else Tab.HOME) }
    var settings by remember { mutableStateOf(Prefs.settings(context)) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // Re-read state whenever the user returns (e.g. from system Settings).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settings = Prefs.settings(context)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { refreshTick++ }

    // Mic key in the keyboard sent us here: ask right away.
    DisposableEffect(askMicOnStart) {
        if (askMicOnStart &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        onDispose { }
    }

    fun update(key: String, value: Any) {
        Prefs.put(context, key, value)
        settings = Prefs.settings(context)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Card)) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF1F1812), tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = {
                                val color = if (tab == t) Accent else Muted
                                when (t) {
                                    Tab.HOME -> HomeIcon(color, Modifier.size(23.dp))
                                    Tab.THEMES -> ThemesIcon(color, Modifier.size(23.dp))
                                    Tab.SETTINGS -> SettingsIcon(color, Modifier.size(23.dp))
                                    Tab.PRIVACY -> PrivacyIcon(color, Modifier.size(23.dp))
                                }
                            },
                            label = { Text(t.label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted,
                                indicatorColor = Color(0xFF33291E),
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                when (tab) {
                    Tab.HOME -> HomeTab(refreshTick, onThemes = { tab = Tab.THEMES })
                    Tab.THEMES -> ThemesTab(settings.themeId) { update(Prefs.KEY_THEME, it) }
                    Tab.SETTINGS -> SettingsTab(
                        settings = settings,
                        refreshTick = refreshTick,
                        onToggle = { key, value -> update(key, value) },
                        onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onClearTapMap = {
                            Prefs.clearTapMap(context)
                            refreshTick++
                        },
                    )
                    Tab.PRIVACY -> PrivacyTab()
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "InkKeys · Atollix Global",
                    color = Muted.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

// ---- shared pieces ---------------------------------------------------------

@Composable
private fun LogoKey(sizeDp: Int = 84) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFF8EA), Color(0xFFE8DCC3), Color(0xFFB49B6D)),
                    ),
                )
                .border(4.dp, Color(0xFF8A6D3B), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "I",
                color = Color(0xFF2B2118),
                fontSize = (sizeDp * 0.46f).sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Card)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .padding(20.dp),
    ) { content() }
}

@Composable
private fun Title(text: String) {
    Text(text, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Sub(text: String) {
    Text(text, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
}

// ---- Home ------------------------------------------------------------------

private fun isImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

private fun isImeCurrent(context: Context): Boolean {
    val current = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD,
    ) ?: return false
    return current.startsWith(context.packageName)
}

@Composable
private fun HomeTab(refreshTick: Int, onThemes: () -> Unit) {
    val context = LocalContext.current
    val enabled = remember(refreshTick) { isImeEnabled(context) }
    val current = remember(refreshTick) { isImeCurrent(context) }
    var tryText by remember { mutableStateOf("") }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(10.dp))
        LogoKey()
        Spacer(Modifier.height(14.dp))
        Text(
            "Your keyboard,\nlike a typewriter.",
            color = Ink,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Sub("Round keys. A real clack on every press. A bell at the end of the line. In WhatsApp, notes, everywhere.")
    }
    Spacer(Modifier.height(18.dp))

    CardBox {
        Title("Enable InkKeys")
        Sub("Three steps, one minute.")
        Spacer(Modifier.height(8.dp))
        StepRow(1, enabled, "Turn on InkKeys", "Settings → System → Keyboard → On-screen keyboard → InkKeys ON.")
        StepRow(2, current, "Choose InkKeys", "Tap the button below and pick InkKeys, or tap the keyboard icon in any chat.")
        StepRow(3, current, "Start typing", "Sound, haptics and emoji suggestions are on. Change them anytime in Settings.")
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
        ) { Text("Open keyboard settings", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("Choose keyboard", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        if (current) {
            Spacer(Modifier.height(12.dp))
            Text("InkKeys is your keyboard now. Clack away.", color = Green, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(16.dp))

    CardBox {
        Title("Try it here")
        Sub("Tap the paper and type. Sound on for the full feel.")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = tryText,
            onValueChange = { tryText = it },
            placeholder = { Text("Dear friend,", color = Color(0xFF9A8A6D), fontFamily = FontFamily.Monospace) },
            modifier = Modifier.fillMaxWidth().height(110.dp),
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xFFFFFAF0),
                unfocusedContainerColor = Color(0xFFF3E9D2),
                focusedTextColor = Color(0xFF2B2118),
                unfocusedTextColor = Color(0xFF2B2118),
                cursorColor = Color(0xFF2B2118),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            ),
        )
    }
    Spacer(Modifier.height(16.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureCard("Key animation", "Every key presses down like a real machine.", Modifier.weight(1f))
        FeatureCard("Typewriter sound", "Clack, space thock and margin bell.", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureCard("Voice typing", "Speak — keys wave and type by themselves.", Modifier.weight(1f))
        FeatureCard("Private by design", "No internet. Nothing you type leaves the phone.", Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    OutlinedButton(
        onClick = onThemes,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
    ) { Text("Pick your machine — Themes", color = Ink, fontWeight = FontWeight.Bold) }
}

@Composable
private fun StepRow(number: Int, done: Boolean, title: String, detail: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (done) Green else Accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (done) "✓" else number.toString(),
                color = AccentInk,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(detail, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun FeatureCard(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF2B2118))
            .padding(14.dp),
    ) {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

// ---- Themes ----------------------------------------------------------------

@Composable
private fun ThemesTab(selectedId: String, onSelect: (String) -> Unit) {
    Title("Themes")
    Sub("Pick a machine. The keyboard changes instantly, everywhere.")
    Spacer(Modifier.height(16.dp))
    Themes.all.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { theme ->
                val selected = theme.id == selectedId
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF2B2118))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Accent else Color(0xFF453626),
                            shape = RoundedCornerShape(18.dp),
                        )
                        .clickable { onSelect(theme.id) }
                        .padding(14.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(theme.bodyTop, theme.keyFace, theme.accent).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(2.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(theme.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(theme.tagline, color = Muted, fontSize = 13.sp)
                    if (selected) {
                        Spacer(Modifier.height(6.dp))
                        Text("In use", color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
    }
    CardBox {
        Title("Mini preview")
        Sub("This is how your keys look on the ${Themes.byId(selectedId).name} machine.")
        Spacer(Modifier.height(14.dp))
        val theme = Themes.byId(selectedId)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(theme.bodyTop, theme.bodyBottom)))
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("I", "N", "K").forEach { letter ->
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(theme.keyFace)
                            .border(3.dp, theme.ring, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            letter,
                            color = theme.keyText,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    }
                }
            }
        }
    }
}

// ---- Settings --------------------------------------------------------------

@Composable
private fun SettingsTab(
    settings: Prefs.Settings,
    refreshTick: Int,
    onToggle: (String, Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onClearTapMap: () -> Unit,
) {
    val context = LocalContext.current
    val micGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    Title("Settings")
    CardBox {
        ToggleRow(
            "Typewriter sound", "Clack on every key, bell on Enter.",
            settings.sound,
        ) { onToggle(Prefs.KEY_SOUND, it) }
        ToggleRow(
            "Haptics", "A small vibration under every press.",
            settings.haptics,
        ) { onToggle(Prefs.KEY_HAPTICS, it) }
        ToggleRow(
            "Emoji suggestions", "Type “love”, get ❤️ above the keys.",
            settings.emoji,
        ) { onToggle(Prefs.KEY_EMOJI, it) }
        ToggleRow(
            "Tap Map", "Learns where your thumbs really land, so the right letter wins. Stays on this phone.",
            settings.tapMap,
        ) { onToggle(Prefs.KEY_TAPMAP, it) }
    }
    Spacer(Modifier.height(16.dp))
    CardBox {
        Title("Tap Map")
        Sub("Every dot is one of your real taps on the keyboard. InkKeys uses them to pick the letter you meant on borderline taps.")
        Spacer(Modifier.height(12.dp))
        val dots = remember(refreshTick) { Prefs.tapDots(context) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1D1610))
                .border(1.dp, Color(0xFF574631), RoundedCornerShape(16.dp)),
        ) {
            if (dots.isEmpty()) {
                Text(
                    "No taps yet — type something with InkKeys and your map appears here.",
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    dots.forEach { dot ->
                        drawCircle(
                            color = Accent.copy(alpha = 0.75f),
                            radius = 7f,
                            center = Offset(dot.x * size.width, dot.y * size.height),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("${dots.size} taps remembered (last 240 kept)", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onClearTapMap,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("Clear Tap Map", color = Ink, fontWeight = FontWeight.Bold) }
    }
    Spacer(Modifier.height(16.dp))
    CardBox {
        Title("Voice typing")
        Sub(
            if (micGranted) {
                "Microphone allowed. Tap the mic key on the keyboard and speak — the keys wave and type by themselves."
            } else {
                "InkKeys asks for the microphone only when you use voice typing. Your phone's own speech service does the listening."
            },
        )
        if (!micGranted) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRequestMic,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
            ) { Text("Allow microphone", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(detail, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.width(14.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Green,
                uncheckedThumbColor = Ink,
                uncheckedTrackColor = Color(0xFF4A3A28),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

// ---- Privacy ---------------------------------------------------------------

@Composable
private fun PrivacyTab() {
    Title("Privacy")
    Sub("A keyboard can see everything you type — so ours is built so nothing can leave.")
    Spacer(Modifier.height(16.dp))
    CardBox {
        PrivacyRow(
            "No internet permission",
            "InkKeys cannot send anything anywhere. Not “we promise” — Android itself blocks it. Check the app permissions: there is no internet entry.",
        )
        PrivacyRow(
            "Typed text stays on the phone",
            "No account, no ads, no analytics. Tap Map dots and your settings live only in this app's storage on your phone.",
        )
        PrivacyRow(
            "Passwords stay silent",
            "In password fields, sound and emoji suggestions turn off automatically, and taps are never recorded.",
        )
        PrivacyRow(
            "Microphone only for voice typing",
            "The mic is used only when you tap the mic key. Listening is done by your phone's own speech service, which follows its own privacy policy — InkKeys itself receives only the finished text and types it.",
        )
        PrivacyRow(
            "Two permissions, that is all",
            "Vibration for key feel, and microphone for optional voice typing. Nothing else is requested.",
        )
    }
}

@Composable
private fun PrivacyRow(title: String, detail: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(Green),
            contentAlignment = Alignment.Center,
        ) {
            Text("✓", color = AccentInk, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(detail, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
