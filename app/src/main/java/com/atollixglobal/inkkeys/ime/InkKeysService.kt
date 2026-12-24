package com.atollixglobal.inkkeys.ime

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.getValue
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
import java.util.Locale

/**
 * InkKeys input method. Everything happens on the phone:
 * no INTERNET permission exists in the manifest, so typed text
 * physically cannot leave the device through this app.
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

    // UI state (Compose reads these directly)
    private var settings by mutableStateOf(Prefs.Settings())
    private var layout by mutableStateOf(Layout.ALPHA)
    private var shift by mutableStateOf(ShiftState.ON)
    private var secureField by mutableStateOf(false)
    private var suggestions by mutableStateOf<List<String>>(emptyList())
    private var stripMessage by mutableStateOf<String?>(null)
    private var listening by mutableStateOf(false)
    private var waveChar by mutableStateOf<Char?>(null)
    private var waveTick by mutableIntStateOf(0)

    private var lastShiftTapMs = 0L

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        settings = Prefs.settings(this)
    }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        sounds = SoundPlayer(this)
        vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        settings = Prefs.settings(this)
        Prefs.prefs(this).registerOnSharedPreferenceChangeListener(prefListener)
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
                    layout = layout,
                    shift = shift,
                    suggestions = suggestions,
                    stripMessage = stripMessage,
                    listening = listening,
                    waveChar = waveChar,
                    waveTick = waveTick,
                    bias = if (settings.tapMap && !secureField) Prefs.tapBias(this@InkKeysService)
                    else emptyMap(),
                    onKey = ::handleKey,
                    onKeyRepeat = ::handleKeyRepeat,
                    onSuggestion = ::handleSuggestion,
                    onEmojiPick = ::handleEmojiPick,
                )
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        settings = Prefs.settings(this)
        secureField = isPasswordField(info)
        layout = Layout.ALPHA
        stripMessage = null
        val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        shift = if (before.isEmpty()) ShiftState.ON else ShiftState.OFF
        updateSuggestions()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onWindowHidden() {
        stopVoice()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onWindowHidden()
    }

    override fun onDestroy() {
        possessedJob?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (::sounds.isInitialized) sounds.release()
        Prefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        scope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    // ---- key handling ------------------------------------------------------

    /**
     * @param dxFrac tap offset from key centre, in fractions of key width
     * @param normX/normY tap position normalized inside the keyboard area
     */
    private fun handleKey(key: KeyDef, dxFrac: Float, dyFrac: Float, normX: Float, normY: Float) {
        stripMessage = null
        if (settings.tapMap && !secureField && key.action == KeyAction.CHAR) {
            Prefs.recordBias(this, key.id, dxFrac, dyFrac)
            Prefs.addTapDot(this, Prefs.TapDot(normX, normY, key.label))
        }
        when (key.action) {
            KeyAction.CHAR, KeyAction.COMMA, KeyAction.PERIOD -> {
                commit(key.output)
                feedback(Feedback.CLACK)
                if (shift == ShiftState.ON) shift = ShiftState.OFF
                maybeAutoShift()
            }
            KeyAction.SPACE -> {
                commit(" ")
                feedback(Feedback.SPACE)
                maybeAutoShift()
            }
            KeyAction.BACKSPACE -> {
                deleteOne()
                feedback(Feedback.BACK)
            }
            KeyAction.ENTER -> {
                doEnter()
                feedback(Feedback.BELL)
                if (shift == ShiftState.ON) shift = ShiftState.OFF
                maybeAutoShift()
            }
            KeyAction.SHIFT -> {
                val now = System.currentTimeMillis()
                shift = when {
                    shift == ShiftState.CAPS -> ShiftState.OFF
                    now - lastShiftTapMs < 350 -> ShiftState.CAPS
                    shift == ShiftState.ON -> ShiftState.OFF
                    else -> ShiftState.ON
                }
                lastShiftTapMs = now
                feedback(Feedback.CLACK)
            }
            KeyAction.SYMBOLS -> {
                layout = Layout.SYMBOLS
                feedback(Feedback.CLACK)
            }
            KeyAction.ALPHA -> {
                layout = Layout.ALPHA
                feedback(Feedback.CLACK)
            }
            KeyAction.EMOJI_PANEL -> {
                layout = if (layout == Layout.EMOJI) Layout.ALPHA else Layout.EMOJI
                feedback(Feedback.CLACK)
            }
            KeyAction.MIC -> {
                feedback(Feedback.CLACK)
                if (listening) stopVoice() else startVoice()
            }
        }
        updateSuggestions()
    }

    /** Long-press repeat (backspace). No Tap Map recording for repeats. */
    private fun handleKeyRepeat(key: KeyDef) {
        if (key.action == KeyAction.BACKSPACE) {
            deleteOne()
            feedback(Feedback.BACK)
            updateSuggestions()
        }
    }

    private fun handleSuggestion(emoji: String) {
        commit(" $emoji ")
        feedback(Feedback.CLACK)
        suggestions = emptyList()
    }

    private fun handleEmojiPick(emoji: String) {
        commit(emoji)
        feedback(Feedback.CLACK)
    }

    private fun commit(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else if (!ic.deleteSurroundingText(1, 0)) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    private fun doEnter() {
        val ic = currentInputConnection ?: return
        val opts = currentInputEditorInfo?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noEnter = opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (action != EditorInfo.IME_ACTION_NONE && !noEnter) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun maybeAutoShift() {
        if (layout != Layout.ALPHA || shift == ShiftState.CAPS) return
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        if (before.isEmpty() || before.endsWith(". ") || before.endsWith("! ") ||
            before.endsWith("? ") || before.endsWith("\n")
        ) {
            shift = ShiftState.ON
        }
    }

    private fun updateSuggestions() {
        if (secureField || !settings.emoji) {
            suggestions = emptyList()
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val word = Regex("[A-Za-z]+$").find(before)?.value.orEmpty()
        suggestions = EmojiDict.suggest(word)
    }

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

    // ---- sound + haptics ---------------------------------------------------

    private enum class Feedback { CLACK, BACK, SPACE, BELL }

    private fun feedback(kind: Feedback) {
        // Password fields stay silent — a clack pattern can leak rhythm.
        if (settings.sound && !secureField) {
            when (kind) {
                Feedback.CLACK -> sounds.clack()
                Feedback.BACK -> sounds.backspace()
                Feedback.SPACE -> sounds.space()
                Feedback.BELL -> sounds.bell()
            }
        }
        if (settings.haptics) {
            val ms = when (kind) {
                Feedback.BELL -> 20L
                Feedback.SPACE -> 14L
                else -> 11L
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    // ---- voice typing (possessed mode) -------------------------------------

    private fun startVoice() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stripMessage = "Allow microphone in InkKeys to use voice typing"
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_REQUEST_MIC, true)
            }
            startActivity(intent)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stripMessage = "Voice typing is not available on this phone"
            return
        }
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            it.setRecognitionListener(recognitionListener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        listening = true
        stripMessage = "Listening… speak now"
        rec.startListening(intent)
    }

    private fun stopVoice() {
        if (listening) {
            recognizer?.stopListening()
            listening = false
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            stripMessage = "Listening… speak now"
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            listening = false
        }

        override fun onError(error: Int) {
            listening = false
            stripMessage = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "Did not catch that — try again"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — try again"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Phone voice service needs network right now"
                else -> "Voice typing stopped — try again"
            }
        }

        override fun onResults(results: Bundle?) {
            listening = false
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) {
                stripMessage = "Did not catch that — try again"
                return
            }
            stripMessage = null
            typePossessed(text)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (!text.isNullOrBlank()) stripMessage = text
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    /** The machine types by itself: each letter's key waves as it lands. */
    private fun typePossessed(text: String) {
        possessedJob?.cancel()
        possessedJob = scope.launch {
            val sentence = if (text.firstOrNull()?.isLowerCase() == true) {
                text.replaceFirstChar { it.uppercaseChar() }
            } else {
                text
            }
            for (ch in sentence) {
                waveChar = ch.lowercaseChar()
                waveTick++
                commit(ch.toString())
                feedback(if (ch == ' ') Feedback.SPACE else Feedback.CLACK)
                delay(95)
            }
            commit(" ")
            feedback(Feedback.BELL)
            waveChar = null
            if (shift == ShiftState.ON) shift = ShiftState.OFF
            updateSuggestions()
        }
    }
}
