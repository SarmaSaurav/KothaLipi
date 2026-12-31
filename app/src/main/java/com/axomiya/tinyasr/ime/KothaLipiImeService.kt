package com.axomiya.tinyasr.ime

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.axomiya.tinyasr.KothaLipiApp
import com.axomiya.tinyasr.MainActivity
import com.axomiya.tinyasr.R
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight, voice-first Assamese InputMethodService (IME).
 * Reuses the process-wide [KothaLipiApp.speechEngine] and already-unpacked TinyASR models
 * with zero extra APK size.
 */
class KothaLipiImeService : InputMethodService() {
    private val imeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    private var titleView: TextView? = null
    private var statusView: TextView? = null
    private var previewView: TextView? = null
    private var micButton: ImageButton? = null

    // Tracks whether *this* keyboard view initiated the active recording session.
    private var ownsSession = false
    private var sawListening = false
    private var committedInSession = false

    override fun onCreateInputView(): View {
        val root = layoutInflater.inflate(R.layout.ime_keyboard, null)
        titleView = root.findViewById(R.id.ime_title)
        statusView = root.findViewById(R.id.ime_status)
        previewView = root.findViewById(R.id.ime_preview)
        micButton = root.findViewById(R.id.ime_btn_mic)

        micButton?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            handleMicTap()
        }

        root.findViewById<View>(R.id.ime_btn_danda).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            commitLiteral("। ")
        }
        root.findViewById<View>(R.id.ime_btn_comma).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            commitLiteral(", ")
        }
        root.findViewById<View>(R.id.ime_btn_question).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            commitLiteral("? ")
        }
        root.findViewById<View>(R.id.ime_btn_space).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            commitLiteral(" ")
        }
        root.findViewById<View>(R.id.ime_btn_backspace).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            handleBackspace()
        }
        root.findViewById<View>(R.id.ime_btn_enter).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            handleEnter()
        }
        root.findViewById<View>(R.id.ime_btn_switch).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        root.findViewById<View>(R.id.ime_btn_settings).setOnClickListener {
            openMainApp()
        }

        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val app = application as KothaLipiApp
        app.speechEngine.initialize()
        startObserving(app)
        renderState(app)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        val app = application as KothaLipiApp
        if (ownsSession && app.speechEngine.state.value.phase == EnginePhase.LISTENING) {
            app.speechEngine.stopListening()
        }
        currentInputConnection?.finishComposingText()
        observerJob?.cancel()
        observerJob = null
    }

    override fun onDestroy() {
        observerJob?.cancel()
        imeScope.cancel()
        super.onDestroy()
    }

    private fun handleMicTap() {
        val app = application as KothaLipiApp
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            openMainApp()
            return
        }

        val phase = app.speechEngine.state.value.phase
        when (phase) {
            EnginePhase.LISTENING -> {
                app.speechEngine.stopListening()
            }
            EnginePhase.READY -> {
                ownsSession = true
                sawListening = false
                committedInSession = false
                app.speechEngine.startListening(freshSession = true)
            }
            else -> Unit
        }
    }

    private fun startObserving(app: KothaLipiApp) {
        observerJob?.cancel()
        observerJob = imeScope.launch {
            app.speechEngine.state.collect { state ->
                val strings = stringsFor(app.currentUiLanguage())
                titleView?.text = strings.appTitle

                if (ownsSession) {
                    when (state.phase) {
                        EnginePhase.LISTENING -> {
                            sawListening = true
                            val live = buildLiveText(state.committedText, state.partialText, state.partialNeedsSpace)
                            previewView?.text = live.ifEmpty { strings.livePlaceholder }
                            currentInputConnection?.setComposingText(live, 1)
                            updateMicVisual(listening = true, level = state.audioLevel)
                        }
                        EnginePhase.FINALIZING -> {
                            sawListening = true
                            statusView?.text = strings.statusFinalizing
                            updateMicVisual(listening = true, level = 0f)
                        }
                        EnginePhase.READY -> {
                            if (sawListening && !committedInSession) {
                                committedInSession = true
                                val finalText = state.committedText.trim()
                                if (finalText.isNotEmpty()) {
                                    val ic = currentInputConnection
                                    val before = ic?.getTextBeforeCursor(1, 0)
                                    val leadSpace = if (!before.isNullOrEmpty() && !before[0].isWhitespace()) " " else ""
                                    ic?.commitText("$leadSpace$finalText", 1)
                                } else {
                                    currentInputConnection?.finishComposingText()
                                }
                                previewView?.text = ""
                                ownsSession = false
                                sawListening = false
                            }
                            updateMicVisual(listening = false, level = 0f)
                        }
                        else -> Unit
                    }
                } else {
                    updateMicVisual(listening = state.phase == EnginePhase.LISTENING, level = 0f)
                }

                renderStatusText(app, state.phase)
            }
        }
    }

    private fun renderState(app: KothaLipiApp) {
        val strings = stringsFor(app.currentUiLanguage())
        titleView?.text = strings.appTitle
        if (!ownsSession) {
            previewView?.text = ""
        }
        val state = app.speechEngine.state.value
        updateMicVisual(listening = state.phase == EnginePhase.LISTENING, level = state.audioLevel)
        renderStatusText(app, state.phase)
    }

    private fun renderStatusText(app: KothaLipiApp, phase: EnginePhase) {
        val strings = stringsFor(app.currentUiLanguage())
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        statusView?.text = when {
            !hasMic -> strings.permissionTitle
            phase == EnginePhase.INITIALIZING || phase == EnginePhase.EXTRACTING -> strings.statusPreparing
            phase == EnginePhase.LOADING -> strings.statusLoadingModel
            phase == EnginePhase.LISTENING -> strings.statusListening
            phase == EnginePhase.FINALIZING -> strings.statusFinalizing
            phase == EnginePhase.TRANSCRIBING_FILE -> strings.statusTranscribingFile
            phase == EnginePhase.ERROR -> strings.statusError
            else -> strings.statusReady
        }
    }

    private fun updateMicVisual(listening: Boolean, level: Float) {
        val btn = micButton ?: return
        btn.setBackgroundResource(if (listening) R.drawable.ime_mic_active else R.drawable.ime_mic_idle)
        btn.setImageResource(if (listening) R.drawable.ic_stat_stop else R.drawable.ic_stat_mic)
        val scale = if (listening) 1f + (level.coerceIn(0f, 1f) * 0.14f) else 1f
        btn.scaleX = scale
        btn.scaleY = scale
    }

    private fun commitLiteral(text: String) {
        val ic = currentInputConnection ?: return
        ic.finishComposingText()
        ic.commitText(text, 1)
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val editorInfo = currentInputEditorInfo
        val action = editorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
    }

    private fun buildLiveText(committed: String, partial: String, needsSpace: Boolean): String {
        if (partial.isEmpty()) return committed
        if (committed.isEmpty()) return partial
        return if (needsSpace) "$committed $partial" else "$committed$partial"
    }
}
