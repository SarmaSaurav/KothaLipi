package com.axomiya.tinyasr

import android.app.Application
import android.content.Context
import com.axomiya.tinyasr.asr.AssameseSpellChecker
import com.axomiya.tinyasr.asr.AssameseSpeechEngine
import com.axomiya.tinyasr.asr.DecodingMode
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.asr.LanguagePackManager
import com.axomiya.tinyasr.asr.NumeralStyle
import com.axomiya.tinyasr.asr.PolishOptions
import com.axomiya.tinyasr.asr.RecognitionLanguage
import com.axomiya.tinyasr.data.TranscriptStore
import com.axomiya.tinyasr.i18n.UiLanguage
import com.axomiya.tinyasr.service.DictationService
import com.axomiya.tinyasr.widget.DictationWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Owns the process-wide [AssameseSpeechEngine] and [TranscriptStore] so live dictation
 * keeps running smoothly in the background via [DictationService] and can be triggered
 * from the Quick Settings tile or home-screen widget.
 */
class KothaLipiApp : Application() {
    lateinit var packManager: LanguagePackManager
        private set
    lateinit var speechEngine: AssameseSpeechEngine
        private set
    lateinit var transcriptStore: TranscriptStore
        private set
    val spellChecker: AssameseSpellChecker by lazy { AssameseSpellChecker(applicationContext) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialMode = if (prefs.getString(KEY_MODE, null) == DecodingMode.FAST.name) {
            DecodingMode.FAST
        } else {
            DecodingMode.ACCURATE
        }
        val initialPolish = PolishOptions(
            normalizeRa = prefs.getBoolean(KEY_POLISH_RA, true),
            useDari = prefs.getBoolean(KEY_POLISH_DARI, true),
            fixPunctuationSpacing = prefs.getBoolean(KEY_POLISH_PUNCT, true),
            numeralStyle = NumeralStyle.entries.firstOrNull {
                it.name == prefs.getString(KEY_NUMERAL_STYLE, NumeralStyle.KEEP.name)
            } ?: NumeralStyle.KEEP,
        )

        transcriptStore = TranscriptStore(applicationContext)
        packManager = LanguagePackManager(applicationContext)
        val initialRecLang = RecognitionLanguage.fromCode(prefs.getString(KEY_REC_LANG, RecognitionLanguage.ASSAMESE.code))
        speechEngine = AssameseSpeechEngine(applicationContext, packManager).apply {
            setDecodingMode(initialMode)
            setPolishOptions(initialPolish)
            setRecognitionLanguage(initialRecLang)
        }

        // Auto-save finished background/foreground sessions when enabled in settings.
        appScope.launch {
            speechEngine.state
                .map { it.completedSession }
                .distinctUntilChanged()
                .collect { ev ->
                    if (ev != null) {
                        val autoSave = prefs.getBoolean(KEY_AUTO_SAVE, false)
                        if (autoSave && ev.text.isNotBlank()) {
                            transcriptStore.save(
                                title = ev.titleHint.orEmpty(),
                                text = ev.text,
                                source = ev.source,
                                durationMs = ev.durationMs,
                                srtContent = ev.srtContent,
                            )
                            DictationWidgetProvider.refreshAll(applicationContext)
                        }
                        speechEngine.consumeCompletedSession()
                    }
                }
        }

        // Keep widget preview updated when saved transcripts change.
        appScope.launch {
            transcriptStore.records.collect {
                DictationWidgetProvider.refreshAll(applicationContext)
            }
        }
    }

    fun startDictationWithService() {
        val phase = speechEngine.state.value.phase
        if (phase != EnginePhase.READY) return
        DictationService.start(this)
    }

    fun stopDictationService() {
        DictationService.stop(this)
    }

    fun currentUiLanguage(): UiLanguage {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return UiLanguage.fromCode(prefs.getString(KEY_UI_LANG, UiLanguage.ENGLISH.code))
    }

    companion object {
        const val PREFS_NAME = "axomiya_voice_prefs"
        const val KEY_UI_LANG = "ui_lang"
        const val KEY_MODE = "decoding_mode"
        const val KEY_REC_LANG = "recognition_language"
        const val KEY_POLISH_RA = "polish_normalize_ra"
        const val KEY_POLISH_DARI = "polish_use_dari"
        const val KEY_POLISH_PUNCT = "polish_punctuation"
        const val KEY_NUMERAL_STYLE = "polish_numeral_style"
        const val KEY_AUTO_SAVE = "auto_save_history"
    }
}
