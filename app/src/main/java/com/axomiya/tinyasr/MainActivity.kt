package com.axomiya.tinyasr

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.axomiya.tinyasr.asr.AssameseSpeechEngine
import com.axomiya.tinyasr.asr.DecodingMode
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.asr.NumeralStyle
import com.axomiya.tinyasr.asr.PolishOptions
import com.axomiya.tinyasr.data.TranscriptStore
import com.axomiya.tinyasr.i18n.UiLanguage
import com.axomiya.tinyasr.i18n.stringsFor
import com.axomiya.tinyasr.ui.AppTab
import com.axomiya.tinyasr.ui.DictationScreen
import com.axomiya.tinyasr.ui.theme.AxomiyaVoiceTheme

class MainActivity : ComponentActivity() {
    private lateinit var speechEngine: AssameseSpeechEngine
    private lateinit var transcriptStore: TranscriptStore

    private val hasMicPermission = mutableStateOf(false)
    private val permanentlyDenied = mutableStateOf(false)
    private val activeTabState = mutableStateOf(AppTab.DICTATE)
    private var pendingExportContent: String? = null
    private var exportedToastMsg: String = "File exported"

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission.value = granted
        permanentlyDenied.value = !granted &&
            !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)
        if (granted) {
            speechEngine.startListening()
        }
    }

    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            startAudioFileTranscription(uri)
        }
    }

    private val exportDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val content = pendingExportContent
        pendingExportContent = null
        if (uri != null && content != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, exportedToastMsg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, e.message ?: "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialLang = UiLanguage.fromCode(prefs.getString(KEY_UI_LANG, UiLanguage.ENGLISH.code))
        val initialMode = if (prefs.getString(KEY_MODE, null) == DecodingMode.FAST.name) {
            DecodingMode.FAST
        } else {
            DecodingMode.ACCURATE
        }
        val initialPolish = PolishOptions(
            normalizeRa = prefs.getBoolean(KEY_POLISH_RA, true),
            fixPunctuationSpacing = prefs.getBoolean(KEY_POLISH_PUNCT, true),
            numeralStyle = NumeralStyle.entries.firstOrNull {
                it.name == prefs.getString(KEY_NUMERAL_STYLE, NumeralStyle.KEEP.name)
            } ?: NumeralStyle.KEEP,
        )
        val initialAutoSave = prefs.getBoolean(KEY_AUTO_SAVE, false)

        transcriptStore = TranscriptStore(applicationContext)
        speechEngine = AssameseSpeechEngine(applicationContext)
        speechEngine.setDecodingMode(initialMode)
        speechEngine.setPolishOptions(initialPolish)
        speechEngine.initialize()
        refreshPermissionState()

        handleIncomingAudioIntent(intent)

        setContent {
            val uiState by speechEngine.state.collectAsState()
            val records by transcriptStore.records.collectAsState()
            var uiLanguage by remember { mutableStateOf(initialLang) }
            var autoSave by remember { mutableStateOf(initialAutoSave) }
            var searchQuery by remember { mutableStateOf("") }
            val activeTab by activeTabState
            val strings = remember(uiLanguage) { stringsFor(uiLanguage) }
            exportedToastMsg = strings.exportedToast

            // Auto-save finished mic or file sessions when enabled.
            LaunchedEffect(uiState.completedSession, autoSave) {
                val ev = uiState.completedSession ?: return@LaunchedEffect
                if (autoSave && ev.text.isNotBlank()) {
                    transcriptStore.save(
                        title = ev.titleHint.orEmpty(),
                        text = ev.text,
                        source = ev.source,
                        durationMs = ev.durationMs,
                        srtContent = ev.srtContent,
                    )
                    transcriptStore.refresh(searchQuery)
                }
                speechEngine.consumeCompletedSession()
            }

            DisposableEffect(uiState.phase) {
                val keepOn = uiState.phase == EnginePhase.LISTENING ||
                    uiState.phase == EnginePhase.TRANSCRIBING_FILE
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            AxomiyaVoiceTheme {
                DictationScreen(
                    uiState = uiState,
                    strings = strings,
                    uiLanguage = uiLanguage,
                    records = records,
                    searchQuery = searchQuery,
                    activeTab = activeTab,
                    autoSave = autoSave,
                    hasMicPermission = hasMicPermission.value,
                    permanentlyDenied = permanentlyDenied.value,
                    onSelectTab = { activeTabState.value = it },
                    onToggleLanguage = { lang ->
                        uiLanguage = lang
                        prefs.edit().putString(KEY_UI_LANG, lang.code).apply()
                    },
                    onToggleMode = { mode ->
                        speechEngine.setDecodingMode(mode)
                        prefs.edit().putString(KEY_MODE, mode.name).apply()
                    },
                    onUpdatePolish = { opts ->
                        speechEngine.setPolishOptions(opts)
                        prefs.edit()
                            .putBoolean(KEY_POLISH_RA, opts.normalizeRa)
                            .putBoolean(KEY_POLISH_PUNCT, opts.fixPunctuationSpacing)
                            .putString(KEY_NUMERAL_STYLE, opts.numeralStyle.name)
                            .apply()
                    },
                    onToggleAutoSave = { enabled ->
                        autoSave = enabled
                        prefs.edit().putBoolean(KEY_AUTO_SAVE, enabled).apply()
                    },
                    onPolishNow = { speechEngine.applyPolishToCurrentTranscript() },
                    onMicClick = {
                        if (uiState.phase == EnginePhase.LISTENING) {
                            speechEngine.stopListening()
                        } else {
                            speechEngine.startListening()
                        }
                    },
                    onImportAudio = {
                        audioPickerLauncher.launch(arrayOf("audio/*"))
                    },
                    onCancelFile = { speechEngine.cancelFileTranscription() },
                    onRequestPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onOpenSettings = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", packageName, null)
                        }
                        startActivity(intent)
                    },
                    onRetryInit = { speechEngine.initialize() },
                    onEditTranscript = { speechEngine.updateTranscript(it) },
                    onCopy = { text ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(strings.appTitle, text))
                    },
                    onShare = { text ->
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        startActivity(Intent.createChooser(shareIntent, strings.shareTitle))
                    },
                    onSaveCurrent = {
                        val cur = speechEngine.state.value
                        if (cur.committedText.isNotBlank()) {
                            transcriptStore.save(
                                title = "",
                                text = cur.committedText.trim(),
                                source = cur.lastSource,
                                durationMs = cur.lastDurationMs,
                                srtContent = cur.lastSrtContent,
                            )
                            transcriptStore.refresh(searchQuery)
                        }
                    },
                    onExportTxt = { title, text ->
                        pendingExportContent = text
                        val safeName = sanitizeFilename(title).ifEmpty { "axomiya_transcript" }
                        exportDocumentLauncher.launch("$safeName.txt")
                    },
                    onExportSrt = { title, srt ->
                        pendingExportContent = srt
                        val safeName = sanitizeFilename(title).ifEmpty { "axomiya_subtitles" }
                        exportDocumentLauncher.launch("$safeName.srt")
                    },
                    onClear = { speechEngine.clearTranscript() },
                    onRestore = { prev -> speechEngine.updateTranscript(prev) },
                    onSearchChange = { q ->
                        searchQuery = q
                        transcriptStore.refresh(q)
                    },
                    onUpdateRecord = { id, title, text ->
                        transcriptStore.update(id, title, text)
                        transcriptStore.refresh(searchQuery)
                    },
                    onDeleteRecord = { rec ->
                        transcriptStore.delete(rec.id)
                        transcriptStore.refresh(searchQuery)
                    },
                    onRestoreRecord = { rec ->
                        transcriptStore.restore(rec)
                        transcriptStore.refresh(searchQuery)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingAudioIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
    }

    override fun onStop() {
        super.onStop()
        if (::speechEngine.isInitialized && speechEngine.state.value.phase == EnginePhase.LISTENING) {
            speechEngine.stopListening()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::speechEngine.isInitialized) {
            speechEngine.release()
        }
        if (::transcriptStore.isInitialized) {
            transcriptStore.close()
        }
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
        if (uri != null && (intent.type?.startsWith("audio/") == true || intent.action == Intent.ACTION_SEND)) {
            startAudioFileTranscription(uri)
        }
    }

    private fun startAudioFileTranscription(uri: Uri) {
        activeTabState.value = AppTab.DICTATE
        val name = resolveDisplayName(uri)
        speechEngine.transcribeAudioUri(uri, name)
    }

    private fun resolveDisplayName(uri: Uri): String {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "audio"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "audio"
        }
    }

    private fun sanitizeFilename(raw: String): String {
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .replace(Regex("\\s+"), "_")
            .take(40)
            .trim('_')
    }

    private fun refreshPermissionState() {
        hasMicPermission.value = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission.value) {
            permanentlyDenied.value = false
        }
    }

    companion object {
        private const val PREFS_NAME = "axomiya_voice_prefs"
        private const val KEY_UI_LANG = "ui_lang"
        private const val KEY_MODE = "decoding_mode"
        private const val KEY_POLISH_RA = "polish_normalize_ra"
        private const val KEY_POLISH_PUNCT = "polish_punctuation"
        private const val KEY_NUMERAL_STYLE = "polish_numeral_style"
        private const val KEY_AUTO_SAVE = "auto_save_history"
    }
}
