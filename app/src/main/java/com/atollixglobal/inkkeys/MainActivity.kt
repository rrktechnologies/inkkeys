package com.atollixglobal.inkkeys

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.atollixglobal.inkkeys.ui.BackspaceIcon
import com.atollixglobal.inkkeys.ui.HomeIcon
import com.atollixglobal.inkkeys.ui.PrivacyIcon
import com.atollixglobal.inkkeys.ui.SettingsIcon
import com.atollixglobal.inkkeys.ui.ThemesIcon
import kotlin.math.roundToInt

// InkKeys settings app — English UI, follows the keyboard theme,
// docked bottom nav (never floating).
class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REQUEST_MIC = "request_mic"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ink.applyTheme(Themes.byId(Prefs.settings(this).themeId))
        val askMic = intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true
        setContent { InkKeysApp(askMicOnStart = askMic) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Ink.applyTheme(Themes.byId(Prefs.settings(this).themeId))
        setIntent(intent)
        val askMic = intent.getBooleanExtra(EXTRA_REQUEST_MIC, false)
        setContent { InkKeysApp(askMicOnStart = askMic) }
    }
}

private enum class Tab(val label: String) {
    HOME("Home"), THEMES("Themes"), SETTINGS("Settings"), PRIVACY("Privacy"),
}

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

    val theme = Themes.byId(settings.themeId)
    // The app follows the machine: Midnight Black = black app.
    LaunchedEffect(settings.themeId) { Ink.applyTheme(theme) }
    MaterialTheme(
        colorScheme = if (theme.isDark) {
            darkColorScheme(
                primary = theme.control,
                background = theme.plateBottom,
                surface = theme.panelBg,
                onBackground = theme.keyText,
                onSurface = theme.keyText,
            )
        } else {
            lightColorScheme(
                primary = theme.control,
                background = theme.plateBottom,
                surface = theme.panelBg,
                onBackground = theme.keyText,
                onSurface = theme.keyText,
            )
        },
    ) {
        Scaffold(
            containerColor = Ink.Bg,
            bottomBar = {
                NavigationBar(containerColor = Ink.Surface, tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = {
                                val color = if (tab == t) Ink.Control else Ink.Faint
                                when (t) {
                                    Tab.HOME -> HomeIcon(color, Modifier.size(23.dp))
                                    Tab.THEMES -> ThemesIcon(color, Modifier.size(23.dp))
                                    Tab.SETTINGS -> SettingsIcon(color, Modifier.size(23.dp))
                                    Tab.PRIVACY -> PrivacyIcon(color, Modifier.size(23.dp))
                                }
                            },
                            label = {
                                Text(t.label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Ink.Control,
                                selectedTextColor = Ink.Control,
                                unselectedIconColor = Ink.Faint,
                                unselectedTextColor = Ink.Faint,
                                indicatorColor = Ink.SegTrack,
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
                    Tab.HOME -> HomeTab(refreshTick, theme, onThemes = { tab = Tab.THEMES })
                    Tab.THEMES -> ThemesTab(settings.themeId) { update(Prefs.KEY_THEME, it) }
                    Tab.SETTINGS -> SettingsTab(
                        settings = settings,
                        refreshTick = refreshTick,
                        onUpdate = { key, value -> update(key, value) },
                        onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onClearTapMap = {
                            Prefs.clearTapMap(context)
                            refreshTick++
                        },
                    )
                    Tab.PRIVACY -> PrivacyTab(refreshTick) { refreshTick++ }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "InkKeys v5.0.1 · Atollix Global",
                    color = Ink.Faint,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

// ---- shared pieces -----------------------------------------------------------

/**
 * The lever key from the keyboard, as a logo: thin ring, plain
 * face, a lever rod running below the disc and a small loop above.
 */
@Composable
private fun LogoKey(sizeDp: Int = 84, letter: String = "I", theme: KbTheme = Themes.Porcelain) {
    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val discR = size.width * 0.36f
            val discCy = size.height * 0.46f
            val rodColor = theme.rod
            // Rod from the loop, behind the disc, out the bottom.
            drawLine(
                color = rodColor,
                start = Offset(cx, size.height * 0.06f),
                end = Offset(cx, size.height * 0.97f),
                strokeWidth = size.width * 0.035f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            // Basket loop above the disc.
            drawArc(
                color = rodColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - size.width * 0.07f, size.height * 0.02f),
                size = androidx.compose.ui.geometry.Size(
                    size.width * 0.14f,
                    size.width * 0.14f,
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = size.width * 0.035f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                ),
            )
            // Thin ring disc.
            drawCircle(
                color = theme.ring,
                radius = discR,
                center = Offset(cx, discCy),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(theme.keyFaceTop, theme.keyFaceBottom),
                ),
                radius = discR - size.width * 0.035f,
                center = Offset(cx, discCy),
            )
        }
        Text(
            letter,
            color = theme.keyText,
            fontSize = (sizeDp * 0.34f).sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.offset(y = (-sizeDp * 0.04f).dp),
        )
    }
}

/** Q W E R on lever rods + the red backspace, on a plate strip. */
@Composable
private fun MiniKeyboardPreview(theme: KbTheme) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(theme.plateTop, theme.plateBottom)))
            .border(1.dp, theme.divider, RoundedCornerShape(18.dp))
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("Q", "W", "E", "R").forEach { letter ->
                LogoKey(sizeDp = 52, letter = letter, theme = theme)
            }
            // The one red key.
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(
                        Brush.radialGradient(listOf(theme.accent, theme.accentDeep)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                BackspaceIcon(Color.White, Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Ink.Surface)
            .border(1.5.dp, Ink.Border, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) { content() }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        color = Ink.Text,
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.SansSerif,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Sub(text: String) {
    Text(text, color = Ink.Muted, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
private fun DarkButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.Text)
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Ink.Bg, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun LightButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.Surface)
            .border(1.5.dp, Ink.BorderStrong, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Ink.InkSoft, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// ---- Home ----------------------------------------------------------------------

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
private fun HomeTab(refreshTick: Int, theme: KbTheme, onThemes: () -> Unit) {
    val context = LocalContext.current
    val enabled = remember(refreshTick) { isImeEnabled(context) }
    val current = remember(refreshTick) { isImeCurrent(context) }
    var tryText by remember { mutableStateOf("") }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(10.dp))
        MiniKeyboardPreview(theme)
        Spacer(Modifier.height(14.dp))
        Text(
            "Your keyboard,\nlike a typewriter.",
            color = Ink.Text,
            fontSize = 31.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Small round keys on lever rods, one red key. A real clack on every press. " +
                "English and Hindi, in WhatsApp, notes, everywhere.",
            color = Ink.Muted,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(18.dp))

    CardBox {
        Title("Enable InkKeys")
        Sub("Three steps, one minute.")
        Spacer(Modifier.height(6.dp))
        StepRow(1, enabled, "Turn on InkKeys", "Settings → System → Keyboard → On-screen keyboard → InkKeys ON.")
        StepRow(2, current, "Choose InkKeys", "Tap the button below and pick InkKeys, or tap the keyboard icon in any chat.")
        StepRow(3, current, "Start typing", "Sound, vibration and suggestions are on. Change them anytime in Settings.")
        Spacer(Modifier.height(14.dp))
        DarkButton("Open keyboard settings") {
            context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        Spacer(Modifier.height(10.dp))
        LightButton("Choose keyboard") {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        if (current) {
            Spacer(Modifier.height(12.dp))
            Text(
                "InkKeys is your keyboard now. Clack away.",
                color = Ink.Green,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    Spacer(Modifier.height(16.dp))

    CardBox {
        Title("Try it here")
        Sub("Tap the paper and type. Sound on for the full feel.")
        Spacer(Modifier.height(12.dp))
        TypewriterPaper(
            value = tryText,
            onValueChange = { tryText = it },
        )
    }
    Spacer(Modifier.height(16.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureCard("English + Hindi", "Full Devanagari layout — every akshar and matra.", Modifier.weight(1f))
        FeatureCard("Auto-correct", "teh becomes the on space. Undo in one tap.", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureCard("Swipe + voice", "Glide over letters, or speak — keys type by themselves.", Modifier.weight(1f))
        FeatureCard("Private by design", "No internet. Nothing you type leaves the phone.", Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    LightButton("Pick your machine — Themes", onThemes)
}

/**
 * The companion paper: ruled sheet with a red margin line and the
 * InkKeys stamp, sitting in a carriage roller with end knobs — the
 * mockup's paper, back in the app. Text line-height matches the
 * ruled lines (32dp) so typed words sit on the lines.
 */
@Composable
private fun TypewriterPaper(value: String, onValueChange: (String) -> Unit) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Ink.Surface, Ink.Bg),
                    ),
                )
                .border(
                    1.dp, Ink.Border,
                    RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineGap = 32.dp.toPx()
                var y = lineGap
                while (y < size.height) {
                    drawLine(
                        color = Color(0xFF788CAA).copy(alpha = 0.28f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    y += lineGap
                }
                // Red margin line — the bell rings near here.
                drawLine(
                    color = Color(0xFFC65A50).copy(alpha = 0.45f),
                    start = Offset(40.dp.toPx(), 0f),
                    end = Offset(40.dp.toPx(), size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
            Text(
                "InkKeys",
                color = Ink.BrandGrey,
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 9.dp, end = 13.dp),
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        "Dear friend,",
                        color = Ink.BrandGrey,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 17.sp,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 40.dp),
                shape = RoundedCornerShape(0.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = Ink.Text,
                    unfocusedTextColor = Ink.Text,
                    cursorColor = Ink.Text,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 17.sp,
                    lineHeight = 32.sp,
                ),
            )
        }
        // Carriage: roller bar with a knob at each end.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .offset(y = (-2).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CarriageKnob()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF57534C), Color(0xFF2E2B27),
                                Color(0xFF45413B), Color(0xFF201D1A),
                            ),
                        ),
                    ),
            )
            CarriageKnob()
        }
    }
}

@Composable
private fun CarriageKnob() {
    Box(
        modifier = Modifier
            .size(17.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF6D675E), Color(0xFF2C2925), Color(0xFF171512)),
                ),
            ),
    )
}

@Composable
private fun StepRow(number: Int, done: Boolean, title: String, detail: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (done) Ink.Green else Ink.Control),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (done) "✓" else number.toString(),
                color = if (done) Color.White else Ink.Bg,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
            Text(detail, color = Ink.Muted, fontSize = 13.5.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun FeatureCard(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Ink.Surface)
            .border(1.5.dp, Ink.Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Text(title, color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = Ink.Muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

// ---- Themes --------------------------------------------------------------------

@Composable
private fun ThemesTab(selectedId: String, onSelect: (String) -> Unit) {
    Title("Themes")
    Sub("Pick a machine. The keyboard changes instantly, everywhere.")
    Spacer(Modifier.height(16.dp))
    Themes.all.forEach { theme ->
        val selected = theme.id == selectedId
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Ink.Surface)
                .border(
                    width = 2.dp,
                    color = if (selected) Ink.Control else Ink.Border,
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable { onSelect(theme.id) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("I", "N", "K").forEach { letter ->
                    Box(
                        modifier = Modifier
                            .size(29.dp)
                            .clip(CircleShape)
                            .background(theme.ring),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(1.2.dp)
                                .clip(CircleShape)
                                .background(theme.keyFaceTop),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                letter,
                                color = theme.keyText,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(theme.name, color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(theme.tagline, color = Ink.Muted2, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .size(25.dp)
                    .clip(CircleShape)
                    .background(if (selected) Ink.Control else Color.Transparent)
                    .border(
                        2.dp,
                        if (selected) Ink.Control else Ink.CheckRing,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Text("✓", color = Ink.Bg, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    CardBox {
        val theme = Themes.byId(selectedId)
        Title("Mini preview")
        Sub("This is how your keys look on the ${theme.name} machine.")
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(theme.plateTop, theme.plateBottom)))
                .border(1.dp, theme.divider, RoundedCornerShape(18.dp))
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("I", "N", "K").forEach { letter ->
                    LogoKey(sizeDp = 46, letter = letter, theme = theme)
                }
                // Long plain space pill, no text.
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(theme.ring),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(1.8.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(theme.keyFaceTop, theme.keyFaceBottom),
                                ),
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.radialGradient(listOf(theme.accent, theme.accentDeep)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    BackspaceIcon(Color.White, Modifier.size(15.dp))
                }
            }
        }
    }
}

// ---- Settings ------------------------------------------------------------------

@Composable
private fun SettingsTab(
    settings: Prefs.Settings,
    refreshTick: Int,
    onUpdate: (String, Any) -> Unit,
    onRequestMic: () -> Unit,
    onClearTapMap: () -> Unit,
) {
    val context = LocalContext.current
    val micGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    Title("Settings")
    Sub("Every switch works right now — change it, then type to feel it.")
    Spacer(Modifier.height(14.dp))
    CardBox {
        // Keyboard size 85–115%
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Keyboard size", color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                Text("Smaller or bigger — keys change live.", color = Ink.Muted2, fontSize = 12.sp)
            }
            Text(
                "${settings.heightPercent}%",
                color = Ink.Control,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
        Slider(
            value = settings.heightPercent.toFloat(),
            onValueChange = {
                onUpdate(Prefs.KEY_HEIGHT, it.roundToInt().coerceIn(85, 115))
            },
            valueRange = 85f..115f,
            steps = 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Ink.Control,
                inactiveTrackColor = Ink.SwitchOff,
            ),
        )
        SettingDivider()
        // Vibration level
        Text("Vibration", color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        Text(
            "A small buzz under every key — pick the strength.",
            color = Ink.Muted2,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        Segmented(
            options = listOf("Off", "Light", "Medium", "Strong"),
            selectedIndex = settings.vibLevel,
        ) { index ->
            onUpdate(Prefs.KEY_VIB_LEVEL, index)
            testBuzz(context, index)
        }
        SettingDivider()
        ToggleRow(
            "Key sound", "Typewriter clack and the Enter bell.",
            settings.sound,
        ) { onUpdate(Prefs.KEY_SOUND, it) }
        ToggleRow(
            "Suggestions", "Word and emoji suggestions above the keys.",
            settings.suggestions,
        ) { onUpdate(Prefs.KEY_SUGGESTIONS, it) }
        ToggleRow(
            "Auto-correct", "Fix typos when you press space — teh becomes the.",
            settings.autocorrect,
        ) { onUpdate(Prefs.KEY_AUTOCORRECT, it) }
        ToggleRow(
            "Swipe typing", "Glide over letters to type a word.",
            settings.swipeTyping,
        ) { onUpdate(Prefs.KEY_SWIPE, it) }
        ToggleRow(
            "Auto-capital", "A capital letter after a full stop, by itself.",
            settings.autoCap,
        ) { onUpdate(Prefs.KEY_AUTOCAP, it) }
        ToggleRow(
            "Double-space period", "Two spaces become a full stop.",
            settings.doubleSpace,
        ) { onUpdate(Prefs.KEY_DBL_SPACE, it) }
        ToggleRow(
            "Number row", "A 1–0 row always on top.",
            settings.numberRow,
        ) { onUpdate(Prefs.KEY_NUM_ROW, it) }
        ToggleRow(
            "One-hand mode", "Keyboard shrinks to one side.",
            settings.oneHand,
        ) { onUpdate(Prefs.KEY_ONE_HAND, it) }
        if (settings.oneHand) {
            Spacer(Modifier.height(4.dp))
            Segmented(
                options = listOf("Left", "Right"),
                selectedIndex = if (settings.oneHandSide == "left") 0 else 1,
            ) { index ->
                onUpdate(Prefs.KEY_ONE_HAND_SIDE, if (index == 0) "left" else "right")
            }
            Spacer(Modifier.height(6.dp))
        }
        ToggleRow(
            "Tap Map", "Learns where your thumbs really land, so the right letter wins. Stays on this phone.",
            settings.tapMap,
        ) { onUpdate(Prefs.KEY_TAPMAP, it) }
        SettingDivider()
        Text("Language", color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        Text("English / Hindi Devanagari layout. Globe key or space long-press switches.", color = Ink.Muted2, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Segmented(
            options = listOf("English", "हिंदी"),
            selectedIndex = if (settings.language == Prefs.LANG_HI) 1 else 0,
        ) { index ->
            onUpdate(Prefs.KEY_LANGUAGE, if (index == 1) Prefs.LANG_HI else Prefs.LANG_EN)
        }
    }
    Spacer(Modifier.height(16.dp))
    CardBox {
        Title("Tap Map")
        Sub("Every dot is one of your real taps on the keyboard. InkKeys uses them to pick the letter you meant on borderline taps.")
        Spacer(Modifier.height(12.dp))
        var dots by remember { mutableStateOf(Prefs.tapDots(context)) }
        var totalLearned by remember {
            mutableIntStateOf(Prefs.tapBias(context).values.sumOf { it.count })
        }
        // Live refresh: typing on the keyboard updates this screen
        // without an app restart (v5 Tap Map fix).
        DisposableEffect(context, refreshTick) {
            dots = Prefs.tapDots(context)
            totalLearned = Prefs.tapBias(context).values.sumOf { it.count }
            val listener =
                android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == Prefs.KEY_TAP_DOTS || key == Prefs.KEY_TAP_BIAS || key == null) {
                        dots = Prefs.tapDots(context)
                        totalLearned = Prefs.tapBias(context).values.sumOf { it.count }
                    }
                }
            Prefs.prefs(context).registerOnSharedPreferenceChangeListener(listener)
            onDispose {
                Prefs.prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Ink.Surface)
                .border(1.5.dp, Ink.BorderStrong, RoundedCornerShape(14.dp)),
        ) {
            if (dots.isEmpty()) {
                Text(
                    "No taps yet — type something with InkKeys and your map appears here.",
                    color = Ink.Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Key-grid overlay (10 columns x 4 rows, like the
                    // keyboard) so the dots read as "where on the keys
                    // my thumbs land", not random specks.
                    val gridColor = Ink.Border.copy(alpha = 0.8f)
                    for (col in 1 until 10) {
                        val x = size.width * col / 10f
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                    }
                    for (row in 1 until 4) {
                        val y = size.height * row / 4f
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                    }
                    drawLine(
                        color = Ink.BorderStrong,
                        start = Offset(size.width / 2, 0f),
                        end = Offset(size.width / 2, size.height),
                        strokeWidth = 2f,
                    )
                    dots.forEach { dot ->
                        drawCircle(
                            color = Ink.TapDot,
                            radius = 9f,
                            center = Offset(
                                (0.12f + dot.x.coerceIn(0f, 1f) * 0.76f) * size.width,
                                (0.18f + dot.y.coerceIn(0f, 1f) * 0.72f) * size.height,
                            ),
                        )
                    }
                }
                Text(
                    "TAP MAP",
                    color = Ink.Faint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp, top = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${dots.size} taps remembered (last 80 kept) · $totalLearned total learned",
            color = Ink.Muted,
            fontSize = 13.sp,
        )
        Text(
            "Finger taps only — voice typing is not counted.",
            color = Ink.Muted2,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        LightButton("Clear Tap Map", onClearTapMap)
    }
    Spacer(Modifier.height(16.dp))
    CardBox {
        Title("Voice typing")
        Sub(
            if (micGranted) {
                "Microphone allowed. Tap the mic on the keyboard strip and speak — the keys wave and type by themselves."
            } else {
                "InkKeys asks for the microphone only when you use voice typing. Your phone's own speech service does the listening."
            },
        )
        if (!micGranted) {
            Spacer(Modifier.height(12.dp))
            DarkButton("Allow microphone", onRequestMic)
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "Privacy: no internet permission. Your typing never leaves this phone.",
        color = Ink.Muted,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun testBuzz(context: Context, level: Int) {
    val baseMs = when (level) {
        1 -> 5L
        2 -> 12L
        3 -> 26L
        else -> return
    }
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    val amp = when (level) {
        1 -> 90
        2 -> 150
        else -> 210
    }
    // Same two-part "thak" waveform the keys use, a little stronger.
    val strikeMs = (baseMs * 1.2f).toLong().coerceAtLeast(2L)
    val settleMs = (baseMs * 0.8f).toLong().coerceAtLeast(2L)
    val effect = if (vibrator.hasAmplitudeControl()) {
        VibrationEffect.createWaveform(
            longArrayOf(0, strikeMs, 24, settleMs),
            intArrayOf(0, amp, 0, amp / 2),
            -1,
        )
    } else {
        VibrationEffect.createWaveform(longArrayOf(0, strikeMs, 24, settleMs), -1)
    }
    vibrator.vibrate(effect)
}

@Composable
private fun SettingDivider() {
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.Border))
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Segmented(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(Ink.SegTrack)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Ink.Surface else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) Ink.Control else Ink.Muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Text(detail, color = Ink.Muted2, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            thumbContent = if (checked) {
                {
                    Text(
                        "✓",
                        color = Ink.Control,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                // Thumb = plate colour so the control check shows
                // on Midnight's light track too.
                checkedThumbColor = Ink.Bg,
                checkedTrackColor = Ink.Control,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Ink.SwitchOff,
                uncheckedBorderColor = Color.Transparent,
                checkedBorderColor = Color.Transparent,
            ),
        )
    }
}

// ---- Privacy ---------------------------------------------------------------------

@Composable
private fun PrivacyTab(refreshTick: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    val clipCount = remember(refreshTick) { Prefs.clipHistory(context).size }
    val learnedCount = remember(refreshTick) { Prefs.userWordCount(context) }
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
            "No account, no ads, no analytics. Tap Map dots, recent emoji and your settings live only in this app's storage on your phone.",
        )
        PrivacyRow(
            "Clipboard history stays on the phone",
            "The last 12 things you copy are kept (pinned clips stay until you unpin them) — kept in this app's storage so you can paste them from the keyboard. They are never synced or sent anywhere. Clips flagged sensitive by password managers are never stored, and nothing is captured while you are in a password field. Delete any item from the keyboard clipboard, or clear everything below.",
        )
        PrivacyRow(
            "Passwords stay silent",
            "In password fields, sound, suggestions, clipboard and voice turn off automatically, and taps are never recorded.",
        )
        PrivacyRow(
            "Microphone only for voice typing",
            "The mic is used only when you tap the mic button. Listening is done by your phone's own speech service, which follows its own privacy policy — InkKeys itself receives only the finished text and types it.",
        )
        PrivacyRow(
            "Two permissions, that is all",
            "Vibration for key feel, and microphone for optional voice typing. Nothing else is requested.",
        )
    }
    Spacer(Modifier.height(16.dp))
    CardBox {
        Title("Your data on this phone")
        Sub(
            if (clipCount == 0) {
                "Clipboard history is empty right now."
            } else {
                "Clipboard history holds $clipCount item${if (clipCount == 1) "" else "s"} on this phone."
            },
        )
        Spacer(Modifier.height(12.dp))
        LightButton("Clear clipboard history") {
            Prefs.clearClips(context)
            onChanged()
        }
        Spacer(Modifier.height(10.dp))
        LightButton("Clear Tap Map") {
            Prefs.clearTapMap(context)
            onChanged()
        }
        Spacer(Modifier.height(16.dp))
        Title("Learned words")
        Sub(
            if (learnedCount == 0) {
                "No learned words yet. Words you finish with a space are " +
                    "remembered on this phone so suggestions learn your names " +
                    "and Hinglish. Never from password fields or incognito."
            } else {
                "$learnedCount learned word${if (learnedCount == 1) "" else "s"} " +
                    "on this phone, used only to rank suggestions. " +
                    "Never learned from password fields or incognito."
            },
        )
        // Personal dictionary: see and delete individual words.
        val learnedWords = remember(refreshTick) {
            Prefs.userWords(context).entries
                .sortedByDescending { it.value }
                .take(30)
        }
        learnedWords.forEach { (key, count) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    key.substringAfter(":"),
                    color = Ink.Text,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (key.startsWith("hi:")) "हिंदी · $count" else "English · $count",
                    color = Ink.Muted2,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Delete",
                    color = Ink.Control,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        Prefs.deleteUserWord(context, key)
                        onChanged()
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LightButton("Clear learned words") {
            Prefs.clearUserWords(context)
            onChanged()
        }
    }
}

@Composable
private fun PrivacyRow(title: String, detail: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(Ink.Green),
            contentAlignment = Alignment.Center,
        ) {
            Text("✓", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Ink.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(detail, color = Ink.Muted, fontSize = 13.5.sp, lineHeight = 19.sp)
        }
    }
}
