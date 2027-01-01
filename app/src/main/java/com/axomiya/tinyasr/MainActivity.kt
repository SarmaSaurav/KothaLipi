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
import com.axomiya.tinyasr.asr.AssameseGrammarChecker
import com.axomiya.tinyasr.asr.AssameseSpeechEngine
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.asr.RecognitionLanguage
import kotlin.concurrent.thread
import com.axomiya.tinyasr.data.TranscriptStore
import com.axomiya.tinyasr.i18n.UiLanguage
import com.axomiya.tinyasr.i18n.stringsFor
import com.axomiya.tinyasr.ui.AppTab
import com.axomiya.tinyasr.ui.DictationScreen
import com.axomiya.tinyasr.ui.theme.AxomiyaVoiceTheme
import com.axomiya.tinyasr.widget.DictationWidgetProvider

class MainActivity : ComponentActivity() {
    private lateinit var app: KothaLipiApp
    private lateinit var speechEngine: AssameseSpeechEngine
    private lateinit var transcriptStore: TranscriptStore

    private val hasMicPermission = mutableStateOf(false)
    private val permanentlyDenied = mutableStateOf(false)
    private val activeTabState = mutableStateOf(AppTab.DICTATE)
    private val pendingStartMic = mutableStateOf(false)
    private var pendingExportContent: String? = null
    private var exportedToastMsg: String = "File exported"

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission.value = granted
        permanentlyDenied.value = !granted &&
            !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)
        if (granted) {
            requestNotificationPermissionIfNeeded()
            app.startDictationWithService()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Foreground service works either way; notification is optional visibility.
    }

    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            startAudioFileTranscription(uri)
        }
    }

    private val englishPackPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            thread(name = "ImportEnPack", isDaemon = true) {
                val res = app.packManager.importEnglishPack(uri)
                runOnUiThread {
                    val msg = if (res.isSuccess) {
                        stringsFor(app.currentUiLanguage()).packImportOk
                    } else {
                        res.exceptionOrNull()?.message ?: "Import failed"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private val tinyLidPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            thread(name = "ImportTinyLid", isDaemon = true) {
                val res = app.packManager.importTinyLid(uri)
                runOnUiThread {
                    val msg = if (res.isSuccess) {
                        stringsFor(app.currentUiLanguage()).packImportOk
                    } else {
                        res.exceptionOrNull()?.message ?: "Import failed"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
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

        app = application as KothaLipiApp
        transcriptStore = app.transcriptStore
        speechEngine = app.speechEngine

        val prefs = getSharedPreferences(KothaLipiApp.PREFS_NAME, Context.MODE_PRIVATE)
        val initialLang = UiLanguage.fromCode(prefs.getString(KothaLipiApp.KEY_UI_LANG, UiLanguage.ENGLISH.code))
        val initialAutoSave = prefs.getBoolean(KothaLipiApp.KEY_AUTO_SAVE, false)

        speechEngine.initialize()
        refreshPermissionState()
        handleIncomingIntent(intent)

        setContent {
            val uiState by speechEngine.state.collectAsState()
            val packsState by app.packManager.state.collectAsState()
            val records by transcriptStore.records.collectAsState()
            var uiLanguage by remember { mutableStateOf(initialLang) }
            var autoSave by remember { mutableStateOf(initialAutoSave) }
            var searchQuery by remember { mutableStateOf("") }
            val activeTab by activeTabState
            val wantStartMic by pendingStartMic
            val strings = remember(uiLanguage) { stringsFor(uiLanguage) }
            exportedToastMsg = strings.exportedToast

            // Trigger one-tap dictation once the model finishes loading (from QS tile or widget).
            LaunchedEffect(wantStartMic, uiState.phase, hasMicPermission.value) {
                if (wantStartMic && uiState.phase == EnginePhase.READY) {
                    pendingStartMic.value = false
                    activeTabState.value = AppTab.DICTATE
                    if (hasMicPermission.value) {
                        requestNotificationPermissionIfNeeded()
                        app.startDictationWithService()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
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
                    packsState = packsState,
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
                        prefs.edit().putString(KothaLipiApp.KEY_UI_LANG, lang.code).apply()
                        DictationWidgetProvider.refreshAll(this)
                    },
                    onSelectRecognitionLanguage = { recLang ->
                        speechEngine.setRecognitionLanguage(recLang)
                        prefs.edit().putString(KothaLipiApp.KEY_REC_LANG, recLang.code).apply()
                    },
                    onImportEnglishPack = {
                        englishPackPicker.launch(arrayOf("*/*"))
                    },
                    onImportTinyLid = {
                        tinyLidPicker.launch(arrayOf("*/*"))
                    },
                    onRemoveEnglishPack = {
                        speechEngine.unloadEnglishModel()
                        app.packManager.removeEnglishPack()
                        prefs.edit().putString(KothaLipiApp.KEY_REC_LANG, RecognitionLanguage.ASSAMESE.code).apply()
                    },
                    onRemoveTinyLid = {
                        speechEngine.unloadTinyLid()
                        app.packManager.removeTinyLid()
                    },
                    onToggleMode = { mode ->
                        speechEngine.setDecodingMode(mode)
                        prefs.edit().putString(KothaLipiApp.KEY_MODE, mode.name).apply()
                    },
                    onUpdatePolish = { opts ->
                        speechEngine.setPolishOptions(opts)
                        prefs.edit()
                            .putBoolean(KothaLipiApp.KEY_POLISH_RA, opts.normalizeRa)
                            .putBoolean(KothaLipiApp.KEY_POLISH_DARI, opts.useDari)
                            .putBoolean(KothaLipiApp.KEY_POLISH_PUNCT, opts.fixPunctuationSpacing)
                            .putString(KothaLipiApp.KEY_NUMERAL_STYLE, opts.numeralStyle.name)
                            .apply()
                    },
                    onToggleAutoSave = { enabled ->
                        autoSave = enabled
                        prefs.edit().putBoolean(KothaLipiApp.KEY_AUTO_SAVE, enabled).apply()
                    },
                    onPolishNow = { speechEngine.applyPolishToCurrentTranscript() },
                    onRunGrammarCheck = { text ->
                        AssameseGrammarChecker.check(text, app.spellChecker)
                    },
                    onMicClick = {
                        if (uiState.phase == EnginePhase.LISTENING) {
                            app.stopDictationService()
                        } else {
                            requestNotificationPermissionIfNeeded()
                            app.startDictationWithService()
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
                        val safeName = sanitizeFilename(title).ifEmpty { "kothalipi_transcript" }
                        exportDocumentLauncher.launch("$safeName.txt")
                    },
                    onExportSrt = { title, srt ->
                        pendingExportContent = srt
                        val safeName = sanitizeFilename(title).ifEmpty { "kothalipi_subtitles" }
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
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_START_MIC, false)) {
            intent.removeExtra(EXTRA_START_MIC)
            pendingStartMic.value = true
            return
        }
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

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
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
        const val EXTRA_START_MIC = "com.axomiya.tinyasr.extra.START_MIC"
    }
}
