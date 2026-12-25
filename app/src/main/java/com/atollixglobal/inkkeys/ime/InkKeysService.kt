package com.atollixglobal.inkkeys.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.atollixglobal.inkkeys.MainActivity
import com.atollixglobal.inkkeys.Prefs
import com.atollixglobal.inkkeys.Themes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.BreakIterator
import kotlin.math.roundToLong

/**
 * InkKeys input method. Everything happens on the phone:
 * no INTERNET permission exists in the manifest, so typed text
 * physically cannot leave the device through this app.
 *
 * This service is the only door to the InputConnection — the UI sends
 * key events here and never touches the editor directly.
 */
class InkKeysService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var sounds: SoundPlayer
    private var vibrator: Vibrator? = null
    private var recognizer: SpeechRecognizer? = null
    private var possessedJob: Job? = null
    private var toastJob: Job? = null
    private var clipboard: ClipboardManager? = null

    // UI state (Compose reads these directly)
    private var settings by mutableStateOf(Prefs.Settings())
    private var layout by mutableStateOf(Layout.ALPHA)
    private var panel by mutableStateOf(Panel.NONE)
    private var shift by mutableStateOf(ShiftState.OFF)
    private var secureField by mutableStateOf(false)
    private var emailField by mutableStateOf(false)
    private var suggestions by mutableStateOf<List<Suggestions.Item>>(emptyList())
    private var stripMessage by mutableStateOf<String?>(null)
    private var stripMessageError by mutableStateOf(false)
    private var stripMessageJob: Job? = null
    private var toast by mutableStateOf<String?>(null)
    private var voiceState by mutableStateOf(VoiceState.IDLE)
    private var rmsLevel by mutableFloatStateOf(0f)
    private var partialText by mutableStateOf("")
    private var waveChar by mutableStateOf<Char?>(null)
    private var waveTick by mutableIntStateOf(0)
    private var nextBoost by mutableStateOf<Map<Char, Float>>(emptyMap())
    private var clipHistory by mutableStateOf<List<Prefs.ClipItem>>(emptyList())
    private var recentEmoji by mutableStateOf<List<String>>(emptyList())
    // Incognito: session only, never saved to prefs.
    // Reset when the keyboard window hides.
    private var incognito by mutableStateOf(false)

    /**
     * True only between onWindowShown and onWindowHidden. Clipboard
     * capture is gated on this (history must never collect copies made
     * while the keyboard is hidden), and the UI cancels key-repeat /
     * long-press timers when it goes false.
     */
    private var windowShown by mutableStateOf(false)

    private var biasCache: MutableMap<String, Prefs.Bias> = mutableMapOf()
    private val tapDotsCache = mutableListOf<Prefs.TapDot>()
    private var tapFlushJob: Job? = null
    private var tapsSinceFlush = 0
    private var lastShiftTapMs = 0L
    private var lastSpaceMs = 0L
    private var suppressAutoCap = false
    private var voiceCancelled = false
    // Voice partials are typed live as composing text (the machine
    // types while you speak); the final result replaces them, so a
    // recognizer correction never duplicates text.
    private var lastPartial = ""

    // Autocorrect undo (4 s): original typed word, corrected word,
    // and the suffix that followed it (" ", ".", "", …).
    private var undoOriginal: String? = null
    private var undoFixed: String? = null
    private var undoSuffix: String = " "
    private var undoJob: Job? = null

    // Glide alternatives stay in the strip until the next key.
    private var glideAlternatives: List<String> = emptyList()
    private var lastGlideWord: String? = null

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        // Only reload what actually changed. The old listener reloaded
        // settings + clip history + recent emoji + suggestions on EVERY
        // write — including the tap-map writes that happen per
        // keypress — which made fast typing jank on the main thread.
        when (key) {
            // Resize drags write this many times a second; local state
            // is already updated, so skip the reload loop.
            Prefs.KEY_HEIGHT -> Unit
            // Our own batched tap-map writes: caches are already current.
            // But if the keys were REMOVED (Clear Tap Map in Settings),
            // drop the in-memory caches too, or the next flush would
            // resurrect the cleared data.
            Prefs.KEY_TAP_DOTS, Prefs.KEY_TAP_BIAS -> {
                if (!prefs.contains(key)) {
                    biasCache.clear()
                    tapDotsCache.clear()
                    tapsSinceFlush = 0
                    tapFlushJob?.cancel()
                    tapFlushJob = null
                }
            }
            // Learned words changed (our own learn writes, or Clear
            // in Settings): refresh the suggestion engine's copy.
            Prefs.KEY_USER_WORDS, Prefs.KEY_USER_BIGRAMS -> refreshUserData()
            Prefs.KEY_CLIP_HISTORY -> clipHistory = Prefs.clipHistory(this)
            Prefs.KEY_RECENT_EMOJI -> recentEmoji = Prefs.recentEmoji(this)
            // Real settings keys (and null = clear()): reload settings
            // only; clip history / recent emoji did not change.
            else -> {
                val fresh = Prefs.settings(this)
                val languageChanged = fresh.language != settings.language
                settings = fresh
                if (languageChanged && panel == Panel.NONE) {
                    layout = if (fresh.language == Prefs.LANG_HI) Layout.HINDI else Layout.ALPHA
                    shift = ShiftState.OFF
                }
                updateSuggestions()
            }
        }
    }

    /**
     * Clipboard history capture. The service stays alive while the
     * keyboard is hidden and Android lets the default IME read the
     * clipboard in the background, so capture is gated on
     * [windowShown]: only copies made while the keyboard is actually
     * on screen, in a non-password field, and not flagged sensitive
     * by a password manager are stored. History never leaves the phone.
     */
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (windowShown && !secureField && !incognito) capturePrimaryClip()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        sounds = SoundPlayer(this)
        Suggestions.init(this)
        refreshUserData()
        vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        settings = Prefs.settings(this)
        biasCache = Prefs.tapBias(this)
        tapDotsCache.addAll(Prefs.tapDots(this))
        clipHistory = Prefs.clipHistory(this)
        recentEmoji = Prefs.recentEmoji(this)
        Prefs.prefs(this).registerOnSharedPreferenceChangeListener(prefListener)
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onCreateInputView(): View {
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@InkKeysService)
            setViewTreeViewModelStoreOwner(this@InkKeysService)
            setViewTreeSavedStateRegistryOwner(this@InkKeysService)
            setContent {
                KeyboardUi(
                    theme = Themes.byId(settings.themeId),
                    settings = settings,
                    layout = layout,
                    panel = panel,
                    shift = shift,
                    emailField = emailField,
                    secureField = secureField,
                    suggestions = suggestions,
                    stripMessage = stripMessage,
                    stripMessageError = stripMessageError,
                    toast = toast,
                    voiceState = voiceState,
                    rmsLevel = rmsLevel,
                    partialText = partialText,
                    waveChar = waveChar,
                    waveTick = waveTick,
                    bias = if (settings.tapMap && !secureField && !incognito) {
                        biasCache
                    } else {
                        emptyMap()
                    },
                    nextBoost = if (secureField || incognito) emptyMap() else nextBoost,
                    clipHistory = clipHistory,
                    recentEmoji = recentEmoji,
                    incognito = incognito,
                    windowShown = windowShown,
                    callbacks = KbCallbacks(
                        onKey = ::handleKey,
                        onKeyRelease = {
                            // Tick during the spring return, not on
                            // top of the press clack.
                            scope.launch {
                                delay(70)
                                feedback(Feedback.RELEASE)
                            }
                        },
                        onKeyRepeat = ::handleKeyRepeat,
                        onAltPick = ::handleAltPick,
                        onPopupOpen = { feedback(Feedback.POPUP) },
                        onSuggestion = ::handleSuggestion,
                        onEmojiPick = ::handleEmojiPick,
                        onEmojiSearchPick = { emoji ->
                            handleEmojiPick(emoji)
                            panel = Panel.NONE
                        },
                        onToolbar = ::handleToolbar,
                        onResize = ::handleResize,
                        onCursorStep = { dir ->
                            moveCursor(dir)
                            feedback(Feedback.CURSOR)
                        },
                        onClipPaste = { item ->
                            commit(item.text)
                            panel = Panel.NONE
                            feedback(Feedback.PICK)
                            updateSuggestions()
                        },
                        onClipDelete = { item ->
                            clipHistory = Prefs.deleteClip(this@InkKeysService, item.text)
                            feedback(Feedback.PICK)
                        },
                        onClipPin = { item ->
                            clipHistory = Prefs.togglePinClip(this@InkKeysService, item.text)
                            feedback(Feedback.PICK)
                        },
                        onClipPasteLatest = {
                            // Pinned clips sort first in the list, so
                            // "latest" must be by time, not position.
                            clipHistory.maxByOrNull { it.timeMs }?.let { item ->
                                commit(item.text)
                                panel = Panel.NONE
                                feedback(Feedback.PICK)
                                updateSuggestions()
                            }
                        },
                        onClipCopySelection = ::copySelection,
                        onClipClear = {
                            Prefs.clearClips(this@InkKeysService)
                            clipHistory = Prefs.clipHistory(this@InkKeysService)
                            feedback(Feedback.PICK)
                        },
                        onGlidePreview = ::glidePreview,
                        onGlideCommit = ::glideCommit,
                        onGlideCancel = {
                            currentInputConnection?.setComposingText("", 1)
                            currentInputConnection?.finishComposingText()
                        },
                        onDeleteWord = ::deleteWordBeforeCursor,
                        onContextAction = { action ->
                            currentInputConnection?.performContextMenuAction(action)
                            feedback(Feedback.PICK)
                            updateSuggestions()
                        },
                    ),
                )
            }
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        settings = Prefs.settings(this)
        // Tap Map caches reload so a Clear in Settings sticks.
        biasCache = Prefs.tapBias(this)
        tapDotsCache.clear()
        tapDotsCache.addAll(Prefs.tapDots(this))
        secureField = isPasswordField(info)
        // Apps can ask for no personalised learning (banking etc.):
        // incognito turns itself on for that field.
        incognito = (info?.imeOptions ?: 0) and
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        emailField = isEmailOrUrlField(info)
        panel = Panel.NONE
        stripMessage = null
        clearUndo()
        glideAlternatives = emptyList()
        lastGlideWord = null
        suppressAutoCap = false
        lastSpaceMs = 0L
        layout = when {
            isNumberField(info) -> Layout.SYMBOLS
            settings.language == Prefs.LANG_HI -> Layout.HINDI
            else -> Layout.ALPHA
        }
        shift = ShiftState.OFF
        maybeAutoShift()
        clipHistory = Prefs.clipHistory(this)
        recentEmoji = Prefs.recentEmoji(this)
        // Deliberately NO clipboard pickup here: anything copied while
        // the keyboard was hidden must not enter history. Capture only
        // happens live, while the window is shown (see clipListener).
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        possessedJob?.cancel()
        stopVoice(cancel = true)
        flushTapMap(commit = true)
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowShown() {
        super.onWindowShown()
        windowShown = true
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onWindowHidden() {
        // First: stop clipboard capture and (via the UI effect) any
        // backspace-repeat / long-press timer still running.
        windowShown = false
        // Incognito is session-only: keyboard band, incognito off.
        incognito = false
        possessedJob?.cancel()
        stopVoice(cancel = true)
        flushTapMap(commit = true)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onWindowHidden()
    }

    override fun onDestroy() {
        windowShown = false
        possessedJob?.cancel()
        toastJob?.cancel()
        flushTapMap(commit = true)
        recognizer?.destroy()
        recognizer = null
        clipboard?.removePrimaryClipChangedListener(clipListener)
        if (::sounds.isInitialized) sounds.release()
        Prefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        scope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    // ---- toolbar -------------------------------------------------------------

    private fun handleToolbar(action: ToolbarAction) {
        stripMessage = null
        when (action) {
            ToolbarAction.CLIPBOARD -> {
                panel = if (panel == Panel.CLIPBOARD) Panel.NONE else Panel.CLIPBOARD
                if (panel == Panel.CLIPBOARD) clipHistory = Prefs.clipHistory(this)
                feedback(Feedback.CLACK)
            }
            ToolbarAction.EMOJI -> {
                panel = if (panel == Panel.EMOJI) Panel.NONE else Panel.EMOJI
                feedback(Feedback.CLACK)
            }
            ToolbarAction.VOICE -> {
                if (secureField) {
                    showToast("Voice is off in password fields")
                } else if (voiceState != VoiceState.IDLE) {
                    stopVoice(cancel = true)
                } else {
                    feedback(Feedback.VOICE_START)
                    startVoice()
                }
            }
            ToolbarAction.LANG -> toggleLanguage()
            ToolbarAction.LANG_EN -> setLanguage(Prefs.LANG_EN)
            ToolbarAction.LANG_HI -> setLanguage(Prefs.LANG_HI)
            ToolbarAction.AUTOCORRECT -> {
                val next = !settings.autocorrect
                settings = settings.copy(autocorrect = next)
                Prefs.put(this, Prefs.KEY_AUTOCORRECT, next)
                feedback(Feedback.CLACK)
                updateSuggestions()
            }
            ToolbarAction.SWIPE -> {
                val next = !settings.swipeTyping
                settings = settings.copy(swipeTyping = next)
                Prefs.put(this, Prefs.KEY_SWIPE, next)
                feedback(Feedback.CLACK)
            }
            ToolbarAction.ONE_HAND_FLIP -> {
                val next = if (settings.oneHandSide == "left") "right" else "left"
                settings = settings.copy(oneHandSide = next)
                Prefs.put(this, Prefs.KEY_ONE_HAND_SIDE, next)
                feedback(Feedback.CLACK)
            }
            ToolbarAction.CURSOR_LEFT -> {
                moveCursor(-1)
                feedback(Feedback.CURSOR)
            }
            ToolbarAction.CURSOR_RIGHT -> {
                moveCursor(1)
                feedback(Feedback.CURSOR)
            }
            ToolbarAction.RESIZE -> {
                panel = Panel.MENU
                feedback(Feedback.CLACK)
            }
            ToolbarAction.MENU -> {
                panel = if (panel == Panel.MENU) Panel.NONE else Panel.MENU
                feedback(Feedback.CLACK)
            }
            ToolbarAction.INCOGNITO -> {
                if (!secureField) {
                    incognito = !incognito
                    feedback(Feedback.CLACK)
                    showToast(
                        if (incognito) {
                            "Incognito on — nothing is learned"
                        } else {
                            "Incognito off"
                        },
                    )
                    updateSuggestions()
                }
            }
            ToolbarAction.NUMBER_ROW -> {
                val next = !settings.numberRow
                settings = settings.copy(numberRow = next)
                Prefs.put(this, Prefs.KEY_NUM_ROW, next)
                feedback(Feedback.CLACK)
            }
            ToolbarAction.THEME_CYCLE -> {
                val themes = Themes.all
                val index = themes.indexOfFirst { it.id == settings.themeId }
                val next = themes[(index + 1).mod(themes.size)]
                settings = settings.copy(themeId = next.id)
                Prefs.put(this, Prefs.KEY_THEME, next.id)
                feedback(Feedback.CLACK)
                showToast(next.name)
            }
            ToolbarAction.SETTINGS -> {
                feedback(Feedback.CLACK)
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    private fun toggleLanguage() {
        setLanguage(
            if (settings.language == Prefs.LANG_HI) Prefs.LANG_EN else Prefs.LANG_HI,
        )
    }

    private fun setLanguage(next: String) {
        Prefs.put(this, Prefs.KEY_LANGUAGE, next)
        settings = settings.copy(language = next)
        panel = Panel.NONE
        layout = if (next == Prefs.LANG_HI) Layout.HINDI else Layout.ALPHA
        shift = ShiftState.OFF
        suppressAutoCap = false
        feedback(Feedback.LANG)
        showToast(if (next == Prefs.LANG_HI) "Hindi keyboard — देवनागरी" else "English keyboard")
        maybeAutoShift()
        updateSuggestions()
    }

    private fun handleResize(percent: Int) {
        val clamped = percent.coerceIn(85, 115)
        if (clamped == settings.heightPercent) return
        settings = settings.copy(heightPercent = clamped)
        Prefs.put(this, Prefs.KEY_HEIGHT, clamped)
    }

    private fun showStripMessage(message: String, error: Boolean = false) {
        stripMessage = message
        stripMessageError = error
        stripMessageJob?.cancel()
        stripMessageJob = scope.launch {
            delay(3_000)
            stripMessage = null
            stripMessageError = false
        }
    }

    private fun showToast(message: String) {
        toast = message
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(1600)
            toast = null
        }
    }

    // ---- key handling --------------------------------------------------------

    /**
     * Tap Map recording, memory-only per keypress. Persisting used to
     * serialize bias + dots JSON and fire the preference listener on
     * every character; now writes are batched — at most one flush per
     * 2 s (or every 20 taps), plus a flush when the keyboard hides,
     * input finishes, or the service is destroyed.
     */
    private fun recordTap(
        key: KeyDef,
        dxFrac: Float,
        dyFrac: Float,
        normX: Float,
        normY: Float,
        bias: Boolean = true,
    ) {
        if (bias) Prefs.updateBias(biasCache, key.id, dxFrac, dyFrac)
        // Make Tap Map visible: once it has seen 50 real taps, say so
        // on the keyboard itself (once ever, not every session).
        val totalTaps = biasCache.values.sumOf { it.count }
        if (totalTaps >= 50 &&
            !Prefs.prefs(this).getBoolean(Prefs.KEY_TAPMAP_TOAST, false)
        ) {
            Prefs.put(this, Prefs.KEY_TAPMAP_TOAST, true)
            showToast("Tap Map is learning your thumbs — see it in Settings")
        }
        val dotLabel = when (key.action) {
            KeyAction.SPACE -> "␣"
            KeyAction.BACKSPACE -> "⌫"
            else -> key.label
        }
        tapDotsCache.add(Prefs.TapDot(normX, normY, dotLabel))
        while (tapDotsCache.size > Prefs.MAX_DOTS) tapDotsCache.removeAt(0)
        tapsSinceFlush++
        if (tapsSinceFlush >= 10) {
            flushTapMap()
        } else if (tapFlushJob?.isActive != true) {
            tapFlushJob = scope.launch {
                delay(500)
                flushTapMap()
            }
        }
    }

    private fun flushTapMap(commit: Boolean = false) {
        tapFlushJob?.cancel()
        tapFlushJob = null
        if (tapsSinceFlush == 0 && !commit) return
        tapsSinceFlush = 0
        Prefs.saveTapMap(this, biasCache, tapDotsCache, commit)
    }

    /**
     * @param dxFrac tap offset from key centre, in fractions of key width
     * @param normX/normY tap position normalized inside the keyboard area
     */
    private fun handleKey(key: KeyDef, dxFrac: Float, dyFrac: Float, normX: Float, normY: Float) {
        stripMessage = null
        if (settings.tapMap && !secureField && !incognito) {
            when (key.action) {
                KeyAction.CHAR -> recordTap(key, dxFrac, dyFrac, normX, normY)
                // Space/backspace make dots too, but no bias.
                KeyAction.SPACE, KeyAction.BACKSPACE ->
                    recordTap(key, dxFrac, dyFrac, normX, normY, bias = false)
                else -> Unit
            }
        }
        when (key.action) {
            KeyAction.CHAR -> {
                clearUndo()
                glideAlternatives = emptyList()
                commit(key.output)
                feedback(Feedback.CLACK)
                afterCharCommit()
            }
            KeyAction.PERIOD, KeyAction.COMMA -> {
                glideAlternatives = emptyList()
                if (!applyAutocorrect(key.output)) {
                    clearUndo()
                    learnCurrentWord()
                    commit(key.output)
                }
                feedback(Feedback.CLACK)
                afterCharCommit()
            }
            KeyAction.SPACE -> {
                glideAlternatives = emptyList()
                if (!applyAutocorrect(" ")) {
                    clearUndo()
                    learnCurrentWord()
                    commitSpace()
                }
                feedback(Feedback.SPACE)
                afterCharCommit()
            }
            KeyAction.BACKSPACE -> {
                if (!undoAutocorrectByBackspace()) {
                    clearUndo()
                    glideAlternatives = emptyList()
                    deleteOne()
                }
                feedback(Feedback.BACK)
                lastSpaceMs = 0L
            }
            KeyAction.ENTER -> {
                glideAlternatives = emptyList()
                if (!applyAutocorrect("")) clearUndo()
                doEnter()
                feedback(Feedback.BELL)
                lastSpaceMs = 0L
                afterCharCommit()
            }
            KeyAction.SHIFT -> handleShift()
            KeyAction.SYMBOLS -> {
                layout = Layout.SYMBOLS
                feedback(Feedback.LAYER)
            }
            KeyAction.EMOJI -> {
                panel = if (panel == Panel.EMOJI) Panel.NONE else Panel.EMOJI
                feedback(Feedback.CLACK)
            }
            KeyAction.GLOBE -> toggleLanguage()
            KeyAction.ALPHA -> {
                layout = if (settings.language == Prefs.LANG_HI) Layout.HINDI else Layout.ALPHA
                shift = ShiftState.OFF
                feedback(Feedback.LAYER)
                maybeAutoShift()
            }
        }
        updateSuggestions()
    }

    // ---- autocorrect -----------------------------------------------------------

    private fun clearUndo() {
        undoOriginal = null
        undoFixed = null
        undoJob?.cancel()
        undoJob = null
    }

    /**
     * The correction space/punctuation would apply right now, or
     * null. Context gates: English alpha only, never in secure /
     * email / incognito, never ALL-CAPS, never a mid-sentence
     * capital (a name), never a word the user has taught us.
     */
    private fun pendingCorrection(word: String): String? {
        if (!settings.autocorrect || !settings.suggestions) return null
        if (secureField || emailField || incognito) return null
        if (layout != Layout.ALPHA) return null
        if (settings.language == Prefs.LANG_HI) return null
        if (word.isEmpty() || word.contains('\'')) return null
        val letters = word.filter { it.isLetter() }
        if (letters.length >= 2 && letters.all { it.isUpperCase() }) return null
        if (word.firstOrNull()?.isUpperCase() == true && !sentenceStart()) return null
        if (Suggestions.userWordCount(word, hindi = false) >= 2) return null
        if (Suggestions.isKnownWord(word, hindi = false)) return null
        return Suggestions.correctionFor(word)
    }

    /**
     * Space / period / comma / enter: if the finished word has a
     * correction, replace it, add [suffix], and arm the undo strip.
     * Returns true when a correction was applied.
     */
    private fun applyAutocorrect(suffix: String): Boolean {
        val word = currentWord()
        val fixed = pendingCorrection(word) ?: return false
        val ic = currentInputConnection ?: return false
        val prev = previousWord(word)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(fixed + suffix, 1)
        ic.endBatchEdit()
        if (suffix == " ") lastSpaceMs = System.currentTimeMillis()
        learnWord(fixed, prev)
        if (suffix.isEmpty()) {
            // Enter: a newline/editor action follows, so the undo
            // strip's delete-count would eat the wrong characters.
            // Correct quietly, no undo arm.
            clearUndo()
            return true
        }
        undoOriginal = word
        undoFixed = fixed
        undoSuffix = suffix
        undoJob?.cancel()
        undoJob = scope.launch {
            delay(4_000)
            clearUndo()
            updateSuggestions()
        }
        return true
    }

    /** One backspace right after a correction restores the original. */
    private fun undoAutocorrectByBackspace(): Boolean {
        val original = undoOriginal ?: return false
        val fixed = undoFixed ?: return false
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(fixed.length + undoSuffix.length, 0)
            ?.toString().orEmpty()
        if (before != fixed + undoSuffix) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(fixed.length + undoSuffix.length, 0)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        // Teach it: this word is intentional, never correct it again.
        if (canLearn()) {
            Prefs.boostUserWord(this, hindi = false, original, 2)
            refreshUserData()
        }
        clearUndo()
        return true
    }

    // ---- glide -----------------------------------------------------------------

    private fun glideCase(word: String): String =
        if (shift != ShiftState.OFF || sentenceStart()) {
            word.replaceFirstChar { it.uppercaseChar() }
        } else {
            word
        }

    private fun glidePreview(candidate: String?) {
        val ic = currentInputConnection ?: return
        if (candidate == null) {
            ic.setComposingText("", 1)
        } else {
            ic.setComposingText(glideCase(candidate), 1)
        }
    }

    private fun glideCommit(word: String, alternatives: List<String>) {
        val ic = currentInputConnection ?: return
        val prev = previousWord(currentWord())
        val cased = glideCase(word)
        // commitText replaces the composing preview.
        ic.commitText("$cased ", 1)
        lastSpaceMs = System.currentTimeMillis()
        learnWord(cased, prev)
        glideAlternatives = alternatives.map { glideCase(it) }
        lastGlideWord = cased
        clearUndo()
        feedback(Feedback.CLACK)
        if (shift == ShiftState.ON) shift = ShiftState.OFF
        maybeAutoShift()
        updateSuggestions()
    }

    /** Backspace swipe-left: delete spaces + the word before cursor. */
    private fun deleteWordBeforeCursor() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var count = 0
        var i = before.length
        while (i > 0 && before[i - 1] == ' ') {
            i--
            count++
        }
        while (i > 0 && (before[i - 1].isLetterOrDigit() ||
                before[i - 1] == '\'' ||
                before[i - 1] in '\u0900'..'\u097F')
        ) {
            i--
            count++
        }
        if (count == 0) count = 1
        ic.deleteSurroundingText(count, 0)
        clearUndo()
        glideAlternatives = emptyList()
        feedback(Feedback.BACK)
        updateSuggestions()
    }

    /** After a character lands: one-shot shift/layer off, auto-cap re-check. */
    private fun afterCharCommit() {
        if (shift == ShiftState.ON) shift = ShiftState.OFF
        if (layout == Layout.HINDI_SHIFT && shift == ShiftState.OFF) {
            layout = Layout.HINDI
        }
        suppressAutoCap = false
        maybeAutoShift()
    }

    private fun handleShift() {
        val now = System.currentTimeMillis()
        val doubleTap = now - lastShiftTapMs < 320
        lastShiftTapMs = now
        val hindi = layout == Layout.HINDI || layout == Layout.HINDI_SHIFT
        shift = when {
            shift == ShiftState.CAPS -> ShiftState.OFF
            doubleTap -> ShiftState.CAPS
            shift == ShiftState.ON -> ShiftState.OFF
            else -> ShiftState.ON
        }
        if (hindi) {
            // Hindi shift = second layer (vowels, श ष स ह, matras…).
            // One-shot by default, double-tap locks it.
            layout = if (shift == ShiftState.OFF) Layout.HINDI else Layout.HINDI_SHIFT
        } else if (shift == ShiftState.OFF) {
            // User cancelled an armed auto-capital — respect it until
            // the next character is typed.
            suppressAutoCap = true
        }
        feedback(Feedback.SHIFT)
        if (shift == ShiftState.CAPS && !hindi) showToast("Caps lock ON")
    }

    /** Long-press repeat (backspace). No Tap Map recording for repeats. */
    private fun handleKeyRepeat(key: KeyDef) {
        if (key.action == KeyAction.BACKSPACE) {
            deleteOne()
            feedback(Feedback.BACK)
            updateSuggestions()
        }
    }

    private fun handleAltPick(text: String, key: KeyDef) {
        commit(text)
        feedback(Feedback.PICK)
        afterCharCommit()
        updateSuggestions()
    }

    private fun handleSuggestion(item: Suggestions.Item) {
        val word = currentWord()
        val prev = previousWord(word)
        // Undo strip: left slot restores the original word.
        if (undoOriginal != null && item.isRaw) {
            val original = undoOriginal!!
            val fixed = undoFixed!!
            val ic = currentInputConnection
            if (ic != null) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(fixed.length + undoSuffix.length, 0)
                ic.commitText(original + undoSuffix, 1)
                ic.endBatchEdit()
            }
            if (canLearn()) {
                Prefs.boostUserWord(this, hindi = false, original, 2)
                refreshUserData()
            }
            clearUndo()
            feedback(Feedback.PICK)
            updateSuggestions()
            return
        }
        if (undoFixed != null && item.text.startsWith(undoFixed!!)) {
            // Tapped the corrected word: keep it, dismiss undo.
            clearUndo()
            feedback(Feedback.PICK)
            updateSuggestions()
            return
        }
        // Glide alternatives: replace the glide word (before space).
        if (glideAlternatives.isNotEmpty() && word.isEmpty() &&
            lastGlideWord != null && !item.isEmoji
        ) {
            val ic = currentInputConnection
            val before = ic?.getTextBeforeCursor(lastGlideWord!!.length + 1, 0)
                ?.toString().orEmpty()
            if (ic != null && before == lastGlideWord + " ") {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(lastGlideWord!!.length + 1, 0)
                ic.commitText(item.text + " ", 1)
                ic.endBatchEdit()
                learnWord(item.text, previousWord(item.text))
                glideAlternatives = emptyList()
                lastGlideWord = null
                feedback(Feedback.PICK)
                updateSuggestions()
                return
            }
        }
        if (item.isEmoji) {
            val ic = currentInputConnection
            if (ic != null && word.isNotEmpty()) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(item.text + " ", 1)
                ic.endBatchEdit()
            } else {
                commit(item.text + " ")
            }
            if (!secureField && !incognito) {
                recentEmoji = Prefs.addRecentEmoji(this, item.text)
            }
        } else {
            val ic = currentInputConnection
            if (ic != null && word.isNotEmpty()) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(item.text + " ", 1)
                ic.endBatchEdit()
            } else {
                commit(item.text + " ")
            }
            if (item.isRaw) {
                // Kept exactly as typed: teach it strongly.
                if (canLearn()) {
                    Prefs.boostUserWord(
                        this,
                        hindi = settings.language == Prefs.LANG_HI,
                        item.text,
                        2,
                    )
                    refreshUserData()
                }
            } else {
                learnWord(item.text, prev)
            }
            if (shift == ShiftState.ON) shift = ShiftState.OFF
            maybeAutoShift()
        }
        feedback(Feedback.PICK)
        lastSpaceMs = 0L
        updateSuggestions()
    }

    private fun handleEmojiPick(emoji: String) {
        commit(emoji)
        if (!secureField && !incognito) {
            recentEmoji = Prefs.addRecentEmoji(this, emoji)
        }
        feedback(Feedback.PICK)
        updateSuggestions()
    }

    private fun commit(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    /** Space, with double-space → ". " when enabled. */
    private fun commitSpace() {
        val now = System.currentTimeMillis()
        val ic = currentInputConnection
        val canPeriod = settings.doubleSpace && !secureField && !emailField &&
            layout != Layout.SYMBOLS && ic != null &&
            now - lastSpaceMs < 420 && lastSpaceMs != 0L
        if (canPeriod) {
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            val beforeSpace = before.getOrNull(before.length - 2)
            if (before.endsWith(" ") && beforeSpace != null &&
                (beforeSpace.isLetterOrDigit() || beforeSpace in '\u0900'..'\u097F')
            ) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                ic.endBatchEdit()
                lastSpaceMs = 0L
                return
            }
        }
        commit(" ")
        lastSpaceMs = now
    }

    /**
     * Grapheme-safe delete: one whole cluster (matra, conjunct or ZWJ
     * emoji) at a time, never half a surrogate or a dangling sign.
     */
    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty()) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            return
        }
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(before)
        val boundary = iterator.preceding(before.length)
        val deleteCount = if (boundary == BreakIterator.DONE) 1 else before.length - boundary
        if (!ic.deleteSurroundingText(deleteCount.coerceAtLeast(1), 0)) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    private fun doEnter() {
        val ic = currentInputConnection ?: return
        val opts = currentInputEditorInfo?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noEnter = opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        val multiline = (currentInputEditorInfo?.inputType ?: 0) and
            InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
        if (!multiline && action != EditorInfo.IME_ACTION_NONE && !noEnter) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun moveCursor(direction: Int) {
        val ic = currentInputConnection ?: return
        val extracted = try {
            ic.getExtractedText(ExtractedTextRequest(), 0)
        } catch (_: Exception) {
            null
        }
        if (extracted != null && extracted.selectionStart >= 0) {
            val textLength = extracted.text?.length ?: 0
            val absolute = extracted.startOffset + extracted.selectionStart
            val pos = (absolute + direction)
                .coerceIn(0, extracted.startOffset + textLength)
            ic.setSelection(pos, pos)
        } else {
            val code = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
        updateSuggestions()
    }

    private fun maybeAutoShift() {
        if (!settings.autoCap || secureField || emailField || suppressAutoCap) return
        if (layout != Layout.ALPHA || shift == ShiftState.CAPS) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        if (before.isEmpty() || before.endsWith(". ") || before.endsWith("! ") ||
            before.endsWith("? ") || before.endsWith("\n")
        ) {
            // Armed auto-capital: the shift key fills dark so the
            // user can see the next letter will be capital — and
            // cancel it with one tap.
            shift = ShiftState.ON
        }
    }

    // ---- suggestions ---------------------------------------------------------

    /**
     * The word being typed. English keeps apostrophes inside the
     * word ("I'm" is one word, not "m"); Hindi takes the whole
     * Devanagari run including matras and joiners.
     */
    private fun currentWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val hindi = settings.language == Prefs.LANG_HI
        val regex = if (hindi) {
            Regex("[\u0900-\u097F\u200C\u200D]+$")
        } else {
            Regex("[A-Za-z]+(?:'[A-Za-z]*)?$")
        }
        return regex.find(before)?.value.orEmpty()
    }

    /**
     * The finished word before [current] (for next-word prediction
     * and bigram learning), or null at a field/sentence start.
     */
    private fun previousWord(current: String): String? {
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val head = if (current.isNotEmpty() && before.endsWith(current)) {
            before.dropLast(current.length)
        } else {
            before
        }
        val trimmed = head.trimEnd()
        if (trimmed.isEmpty()) return null
        // Sentence boundary: starters, not predictions.
        if (trimmed.last() in ".!?।\n") return null
        val hindi = settings.language == Prefs.LANG_HI
        val regex = if (hindi) {
            Regex("[\u0900-\u097F\u200C\u200D]+$")
        } else {
            Regex("[A-Za-z]+(?:'[A-Za-z]*)?$")
        }
        return regex.find(trimmed)?.value
    }

    private fun sentenceStart(): Boolean {
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val trimmed = before.trimEnd()
        return trimmed.isEmpty() || trimmed.last() in ".!?।\n"
    }

    private fun updateSuggestions() {
        // No suggestions in password or email/URL fields, in
        // incognito, or on the symbols layer. The strip centre
        // simply stays empty — no lecture text.
        if (secureField || emailField || incognito || !settings.suggestions ||
            layout == Layout.SYMBOLS
        ) {
            suggestions = emptyList()
            nextBoost = emptyMap()
            return
        }
        val hindi = settings.language == Prefs.LANG_HI
        val word = currentWord()
        suggestions = when {
            undoOriginal != null && undoFixed != null -> listOf(
                Suggestions.Item(undoOriginal!!, isRaw = true),
                Suggestions.Item(undoFixed!! + " ✓"),
                Suggestions.Item(""),
            )
            word.isEmpty() && glideAlternatives.isNotEmpty() ->
                glideAlternatives.take(3).map { Suggestions.Item(it) }
            word.isEmpty() ->
                Suggestions.nextWord(previousWord(word), hindi, sentenceStart())
            else -> Suggestions.strip(
                word,
                hindi,
                autocorrect = pendingCorrection(word) != null,
            )
        }
        // Likely next letters get a bigger invisible hitbox.
        nextBoost = Suggestions.nextLetterBoost(word, hindi)
    }

    // ---- learning (on-device personal dictionary) ---------------------------

    private fun refreshUserData() {
        val words = Prefs.userWords(this)
        val bigrams = Prefs.userBigrams(this)
        fun splitWords(lang: String): Map<String, Int> =
            words.filterKeys { it.startsWith("$lang:") }
                .mapKeys { it.key.removePrefix("$lang:") }
        fun splitBigrams(lang: String): Map<String, Map<String, Int>> =
            bigrams.filterKeys { it.startsWith("$lang:") }
                .mapKeys { it.key.removePrefix("$lang:") }
        Suggestions.setUserData(
            wordsEn = splitWords(Prefs.LANG_EN),
            wordsHi = splitWords(Prefs.LANG_HI),
            bigramsEn = splitBigrams(Prefs.LANG_EN),
            bigramsHi = splitBigrams(Prefs.LANG_HI),
        )
    }

    private fun canLearn(): Boolean =
        !secureField && !emailField && !incognito && settings.suggestions &&
            layout != Layout.SYMBOLS

    private fun learnWord(word: String, prevWord: String?) {
        if (!canLearn()) return
        val clean = word.trim()
        if (clean.length < 2) return
        if (!clean.all { it.isLetter() || it == '\'' || it in '\u0900'..'\u097F' }) return
        val hindi = settings.language == Prefs.LANG_HI
        Prefs.learnWord(this, hindi, clean, prevWord)
        refreshUserData()
    }

    /** Space pressed: the word just finished gets learned. */
    private fun learnCurrentWord() {
        val word = currentWord()
        if (word.length >= 2) learnWord(word, previousWord(word))
    }

    // ---- field types ---------------------------------------------------------

    private fun isPasswordField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun isEmailOrUrlField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        val variation = type and InputType.TYPE_MASK_VARIATION
        return variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_URI
    }

    private fun isNumberField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        val cls = type and InputType.TYPE_MASK_CLASS
        return cls == InputType.TYPE_CLASS_NUMBER ||
            cls == InputType.TYPE_CLASS_PHONE ||
            cls == InputType.TYPE_CLASS_DATETIME
    }

    // ---- clipboard -------------------------------------------------------------

    private fun capturePrimaryClip() {
        // Hard gate, independent of the caller: never capture while the
        // keyboard window is hidden or a password field is active.
        if (!windowShown || secureField || incognito) return
        val cm = clipboard ?: return
        val clip = try {
            cm.primaryClip
        } catch (_: Exception) {
            null
        } ?: return
        if (isSensitiveClip(clip)) return
        val text = clip.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        if (text.isBlank()) return
        Prefs.addClip(this, text)?.let { clipHistory = it }
    }

    private fun isSensitiveClip(clip: ClipData): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val extras: PersistableBundle = clip.description.extras ?: return false
        return extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
    }

    private fun copySelection() {
        val selected = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        if (selected.isBlank()) {
            showToast("Select some text first")
            return
        }
        clipboard?.setPrimaryClip(ClipData.newPlainText("InkKeys", selected))
        // The clip listener captures it into history (non-password field).
        feedback(Feedback.CLACK)
        showToast("Copied")
    }

    // ---- sound + haptics -------------------------------------------------------

    private enum class Feedback(
        val vibMultiplier: Float,
        val soundKind: Int, // 0 clack, 1 back, 2 space, 3 bell, 4 release, 5 soft clack
        val pitch: Float = 1f,
    ) {
        CLACK(1.0f, 0),
        SPACE(1.2f, 2),
        BACK(0.6f, 1),
        BELL(1.4f, 3),
        SHIFT(0.8f, 0, 1.18f),
        LANG(1.0f, 0, 1.1f),
        LAYER(1.0f, 0, 0.85f),
        PICK(0.8f, 0, 1.0f),
        POPUP(1.4f, 0, 1.08f),
        CURSOR(0.5f, -1),
        VOICE_START(1.4f, -1),
        // Key coming back up: soft tick, no buzz of its own.
        RELEASE(0f, 4),
        // Possessed voice typing while the mic listens.
        VOICE_CLACK(0.6f, 5),
    }

    private fun feedback(kind: Feedback) {
        // Password fields stay silent — a clack pattern can leak rhythm.
        if (settings.sound && !secureField) {
            when (kind.soundKind) {
                0 -> sounds.clack(kind.pitch)
                1 -> sounds.backspace()
                2 -> sounds.space()
                3 -> sounds.bell()
                4 -> sounds.keyRelease()
                5 -> sounds.clackSoft()
            }
        }
        val baseMs = when (settings.vibLevel) {
            1 -> 5L
            2 -> 12L
            3 -> 26L
            else -> 0L
        }
        if (baseMs > 0 && kind.vibMultiplier > 0f) {
            val baseAmp = when (settings.vibLevel) {
                1 -> 90
                2 -> 150
                else -> 210
            }
            val amp = if (kind == Feedback.SPACE || kind == Feedback.BELL) {
                (baseAmp + 35).coerceAtMost(255)
            } else {
                baseAmp
            }
            val vibrator = vibrator ?: return
            // Typewriter "thak" is two-part: the strike, a breath, then
            // the mechanism settling. A waveform double-tap feels like
            // a machine; a single one-shot feels like a phone buzz.
            val strikeMs = (baseMs * kind.vibMultiplier * 0.75f).roundToLong().coerceAtLeast(2L)
            val settleMs = (baseMs * kind.vibMultiplier * 0.5f).roundToLong().coerceAtLeast(2L)
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(
                    longArrayOf(0, strikeMs, 24, settleMs),
                    intArrayOf(0, amp, 0, (amp * 0.5f).roundToLong().toInt().coerceAtLeast(1)),
                    -1,
                )
            } else {
                VibrationEffect.createWaveform(
                    longArrayOf(0, strikeMs, 24, settleMs),
                    -1,
                )
            }
            vibrator.vibrate(effect)
        }
    }

    // ---- voice typing (possessed mode) -----------------------------------------

    private fun startVoice() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            showStripMessage("Allow microphone in InkKeys to use voice typing", error = true)
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_REQUEST_MIC, true)
            }
            startActivity(intent)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showStripMessage("Voice typing is not available on this phone", error = true)
            return
        }
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            it.setRecognitionListener(recognitionListener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (settings.language == Prefs.LANG_HI) "hi-IN" else "en-IN",
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Prefer the phone's on-device recognizer; InkKeys itself
            // has no internet permission either way.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        voiceCancelled = false
        partialText = ""
        lastPartial = ""
        rmsLevel = 0f
        voiceState = VoiceState.CONNECTING
        rec.startListening(intent)
    }

    /** Remove live partial (composing) text without committing it. */
    private fun clearPartialComposing() {
        if (lastPartial.isNotEmpty()) {
            currentInputConnection?.setComposingText("", 1)
            currentInputConnection?.finishComposingText()
        }
        lastPartial = ""
    }

    private fun stopVoice(cancel: Boolean) {
        if (voiceState == VoiceState.IDLE) return
        voiceCancelled = cancel
        recognizer?.stopListening()
        if (cancel) {
            clearPartialComposing()
            voiceState = VoiceState.IDLE
            partialText = ""
            rmsLevel = 0f
            waveChar = null
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!voiceCancelled) voiceState = VoiceState.LISTENING
        }

        override fun onBeginningOfSpeech() {
            if (!voiceCancelled) voiceState = VoiceState.LISTENING
        }

        override fun onRmsChanged(rmsdB: Float) {
            // rmsdB is roughly -2..10; normalize with asymmetric
            // smoothing — rise fast with the voice, fall slowly — so
            // the wave breathes instead of jittering.
            val level = ((rmsdB + 2f) / 12f).coerceIn(0.12f, 1f)
            rmsLevel = if (level > rmsLevel) {
                rmsLevel + (level - rmsLevel) * 0.65f
            } else {
                rmsLevel + (level - rmsLevel) * 0.12f
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            if (!voiceCancelled) voiceState = VoiceState.PROCESSING
        }

        override fun onError(error: Int) {
            voiceState = VoiceState.IDLE
            partialText = ""
            rmsLevel = 0f
            waveChar = null
            clearPartialComposing()
            if (voiceCancelled) return
            showStripMessage(
                when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "Did not catch that — try again"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — try again"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Phone voice service needs network right now"
                    else -> "Voice typing stopped — try again"
                },
                error = true,
            )
        }

        override fun onResults(results: Bundle?) {
            voiceState = VoiceState.IDLE
            partialText = ""
            rmsLevel = 0f
            if (voiceCancelled) {
                clearPartialComposing()
                return
            }
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) {
                clearPartialComposing()
                showStripMessage("Did not catch that — try again", error = true)
                return
            }
            stripMessage = null
            if (lastPartial.isNotEmpty()) {
                // The machine already typed this live as composing
                // text; the final result simply replaces it (plus the
                // margin bell). No replay, no duplicate.
                val sentence = capitalised(text)
                lastPartial = ""
                commit("$sentence ")
                feedback(Feedback.BELL)
                waveChar = null
                if (shift == ShiftState.ON) shift = ShiftState.OFF
                maybeAutoShift()
                updateSuggestions()
            } else {
                // No partials arrived on this phone: full possessed
                // type-out, keys waving as each letter lands.
                typePossessed(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (voiceCancelled) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isBlank() || text == lastPartial) return
            partialText = text
            // Live possessed typing: new words land in the text field
            // as composing text while the user is still speaking, and
            // their keys leap. A recognizer revision just replaces the
            // composing text — nothing already committed can duplicate.
            val previous = lastPartial
            lastPartial = text
            currentInputConnection?.setComposingText(capitalised(text), 1)
            // Only NEW letters wave. A recognizer revision replaces
            // the composing text quietly — no re-waving old words.
            if (text.startsWith(previous)) {
                waveClusters(text.substring(previous.length), soft = true)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun capitalised(text: String): String =
        if (text.firstOrNull()?.isLowerCase() == true) {
            text.replaceFirstChar { it.uppercaseChar() }
        } else {
            text
        }

    /** Wave the keys for each grapheme cluster in [text] (no commit). */
    private fun waveClusters(text: String, soft: Boolean) {
        val clusters = graphemeClusters(text).takeLast(14)
        if (clusters.isEmpty()) return
        possessedJob?.cancel()
        possessedJob = scope.launch {
            for (cluster in clusters) {
                waveChar = cluster.firstOrNull()?.lowercaseChar()
                waveTick++
                feedback(
                    when {
                        cluster == " " -> Feedback.SPACE
                        soft -> Feedback.VOICE_CLACK
                        else -> Feedback.CLACK
                    },
                )
                delay(clusterDelay(cluster))
            }
            waveChar = null
        }
    }

    private fun graphemeClusters(text: String): List<String> {
        // Grapheme clusters, so Devanagari matras land whole.
        val out = mutableListOf<String>()
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            out += text.substring(start, end)
            start = end
            end = iterator.next()
        }
        return out
    }

    /**
     * Fixed rhythm (v5): one key at a time, animation (270 ms) is
     * mostly done before the next letter starts it.
     */
    private fun clusterDelay(cluster: String): Long = when (cluster) {
        " " -> 180L
        ".", "!", "?", "।", ",", ";" -> 220L
        else -> 110L
    }

    /** The machine types by itself: each letter's key waves as it lands. */
    private fun typePossessed(text: String) {
        possessedJob?.cancel()
        possessedJob = scope.launch {
            val sentence = capitalised(text)
            for (cluster in graphemeClusters(sentence)) {
                waveChar = cluster.firstOrNull()?.lowercaseChar()
                waveTick++
                commit(cluster)
                feedback(if (cluster == " ") Feedback.SPACE else Feedback.CLACK)
                delay(clusterDelay(cluster))
            }
            commit(" ")
            feedback(Feedback.BELL)
            waveChar = null
            if (shift == ShiftState.ON) shift = ShiftState.OFF
            maybeAutoShift()
            updateSuggestions()
        }
    }
}
