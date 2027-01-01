package com.axomiya.tinyasr.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.axomiya.tinyasr.asr.AssameseGrammarChecker
import com.axomiya.tinyasr.asr.DecodingMode
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.asr.GrammarIssue
import com.axomiya.tinyasr.asr.LanguagePackManager
import com.axomiya.tinyasr.asr.LanguagePacksState
import com.axomiya.tinyasr.asr.ModelExtractor
import com.axomiya.tinyasr.asr.NumeralStyle
import com.axomiya.tinyasr.asr.PolishOptions
import com.axomiya.tinyasr.asr.RecognitionLanguage
import com.axomiya.tinyasr.asr.SpeechUiState
import com.axomiya.tinyasr.data.TranscriptRecord
import com.axomiya.tinyasr.i18n.AppStrings
import com.axomiya.tinyasr.i18n.UiLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AppTab {
    DICTATE,
    HISTORY,
}

// Single calm ease-out curve across the entire interface (no bouncy springs).
private val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictationScreen(
    uiState: SpeechUiState,
    packsState: LanguagePacksState,
    strings: AppStrings,
    uiLanguage: UiLanguage,
    records: List<TranscriptRecord>,
    searchQuery: String,
    activeTab: AppTab,
    autoSave: Boolean,
    hasMicPermission: Boolean,
    permanentlyDenied: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onToggleLanguage: (UiLanguage) -> Unit,
    onSelectRecognitionLanguage: (RecognitionLanguage) -> Unit,
    onImportEnglishPack: () -> Unit,
    onImportTinyLid: () -> Unit,
    onRemoveEnglishPack: () -> Unit,
    onRemoveTinyLid: () -> Unit,
    onToggleMode: (DecodingMode) -> Unit,
    onUpdatePolish: (PolishOptions) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onPolishNow: () -> Unit,
    onRunGrammarCheck: (String) -> List<GrammarIssue>,
    onMicClick: () -> Unit,
    onImportAudio: () -> Unit,
    onCancelFile: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryInit: () -> Unit,
    onEditTranscript: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSaveCurrent: () -> Unit,
    onExportTxt: (title: String, text: String) -> Unit,
    onExportSrt: (title: String, srt: String) -> Unit,
    onClear: () -> String,
    onRestore: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onUpdateRecord: (id: Long, title: String, text: String) -> Unit,
    onDeleteRecord: (TranscriptRecord) -> Unit,
    onRestoreRecord: (TranscriptRecord) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCheckSheet by remember { mutableStateOf(false) }
    var checkIssues by remember { mutableStateOf<List<GrammarIssue>>(emptyList()) }
    var isChecking by remember { mutableStateOf(false) }
    var ignoredIssueIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun launchGrammarCheck() {
        val snapshot = uiState.committedText
        if (snapshot.isBlank()) return
        ignoredIssueIds = emptySet()
        showCheckSheet = true
        isChecking = true
        scope.launch {
            val found = withContext(Dispatchers.Default) {
                onRunGrammarCheck(snapshot)
            }
            checkIssues = found
            isChecking = false
        }
    }

    val isListening = uiState.phase == EnginePhase.LISTENING
    val isFinalizing = uiState.phase == EnginePhase.FINALIZING
    val isTranscribingFile = uiState.phase == EnginePhase.TRANSCRIBING_FILE
    val isBusyLoading = uiState.phase == EnginePhase.INITIALIZING ||
        uiState.phase == EnginePhase.EXTRACTING ||
        uiState.phase == EnginePhase.LOADING

    // Live elapsed timer for the signature status line while recording.
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(isListening) {
        if (isListening) {
            elapsedSeconds = 0
            while (true) {
                delay(1000L)
                elapsedSeconds += 1
            }
        } else {
            elapsedSeconds = 0
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (!msg.isNullOrBlank() && uiState.phase != EnginePhase.ERROR) {
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            TopHeaderBar(
                strings = strings,
                uiLanguage = uiLanguage,
                onToggleLanguage = onToggleLanguage,
                onOpenSettings = { showSettingsSheet = true },
            )

            Spacer(modifier = Modifier.height(12.dp))

            TabStrip(
                activeTab = activeTab,
                strings = strings,
                historyCount = records.size,
                onSelectTab = onSelectTab,
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (activeTab == AppTab.HISTORY) {
                HistoryView(
                    records = records,
                    searchQuery = searchQuery,
                    strings = strings,
                    onSearchChange = onSearchChange,
                    onCopy = { text ->
                        onCopy(text)
                        scope.launch {
                            snackbarHostState.showSnackbar(strings.copiedToast, duration = SnackbarDuration.Short)
                        }
                    },
                    onShare = onShare,
                    onExportTxt = onExportTxt,
                    onExportSrt = onExportSrt,
                    onUpdateRecord = { id, title, text ->
                        onUpdateRecord(id, title, text)
                        scope.launch {
                            snackbarHostState.showSnackbar(strings.savedToast, duration = SnackbarDuration.Short)
                        }
                    },
                    onDeleteRecord = { rec ->
                        onDeleteRecord(rec)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = strings.deletedToast,
                                actionLabel = strings.undo,
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                onRestoreRecord(rec)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                StatusAndModeStrip(
                    uiState = uiState,
                    packsState = packsState,
                    strings = strings,
                    elapsedSeconds = elapsedSeconds,
                    onCycleRecognitionLang = {
                        val next = when (uiState.recognitionLanguage) {
                            RecognitionLanguage.ASSAMESE -> RecognitionLanguage.ENGLISH
                            RecognitionLanguage.ENGLISH -> if (packsState.hasTinyLid) RecognitionLanguage.AUTO else RecognitionLanguage.ASSAMESE
                            RecognitionLanguage.AUTO -> RecognitionLanguage.ASSAMESE
                        }
                        onSelectRecognitionLanguage(next)
                    },
                    onToggleMode = onToggleMode,
                    onImportAudio = onImportAudio,
                )

                if (isTranscribingFile) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FileProgressBanner(
                        fileName = uiState.activeFileName.orEmpty(),
                        progress = uiState.fileProgress,
                        cancelLabel = strings.cancel,
                        onCancel = onCancelFile,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    when {
                        uiState.phase == EnginePhase.EXTRACTING -> {
                            ExtractingCard(
                                strings = strings,
                                progress = uiState.extractProgress,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        uiState.phase == EnginePhase.LOADING || uiState.phase == EnginePhase.INITIALIZING -> {
                            LoadingModelCard(
                                strings = strings,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        uiState.phase == EnginePhase.ERROR -> {
                            ErrorCard(
                                strings = strings,
                                error = uiState.errorMessage,
                                onRetry = onRetryInit,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        !hasMicPermission && !uiState.hasAnyText && !isTranscribingFile -> {
                            PermissionCard(
                                strings = strings,
                                permanentlyDenied = permanentlyDenied,
                                onGrant = onRequestPermission,
                                onOpenSettings = onOpenSettings,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        else -> {
                            TranscriptCanvas(
                                uiState = uiState,
                                strings = strings,
                                isListening = isListening,
                                isTranscribingFile = isTranscribingFile,
                                onEditTranscript = onEditTranscript,
                                onCheckText = { launchGrammarCheck() },
                                onSave = {
                                    onSaveCurrent()
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = strings.savedToast,
                                            duration = SnackbarDuration.Short,
                                        )
                                    }
                                },
                                onExportTxt = {
                                    val title = uiState.committedText.lineSequence()
                                        .firstOrNull { it.isNotBlank() }?.take(30) ?: "transcript"
                                    onExportTxt(title, uiState.committedText.trim())
                                },
                                onExportSrt = {
                                    val srt = uiState.lastSrtContent ?: return@TranscriptCanvas
                                    val title = uiState.committedText.lineSequence()
                                        .firstOrNull { it.isNotBlank() }?.take(30) ?: "subtitles"
                                    onExportSrt(title, srt)
                                },
                                onClearWithUndo = {
                                    val prev = onClear()
                                    if (prev.isNotBlank()) {
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar(
                                                message = strings.clearedToast,
                                                actionLabel = strings.undo,
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                onRestore(prev)
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                BottomControlDock(
                    strings = strings,
                    isListening = isListening,
                    isFinalizing = isFinalizing,
                    isTranscribingFile = isTranscribingFile,
                    isReady = uiState.phase == EnginePhase.READY,
                    isBusyLoading = isBusyLoading,
                    hasText = uiState.committedText.isNotBlank(),
                    audioLevel = uiState.audioLevel,
                    onMicClick = {
                        haptics.performHapticFeedback(
                            if (isListening) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress
                        )
                        if (!hasMicPermission && !isListening) {
                            if (permanentlyDenied) onOpenSettings() else onRequestPermission()
                        } else {
                            onMicClick()
                        }
                    },
                    onCopyClick = {
                        val text = uiState.committedText.trim()
                        if (text.isNotEmpty()) {
                            onCopy(text)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = strings.copiedToast,
                                    duration = SnackbarDuration.Short,
                                )
                            }
                        }
                    },
                    onShareClick = {
                        val text = uiState.committedText.trim()
                        if (text.isNotEmpty()) {
                            onShare(text)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCheckSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val visibleIssues = remember(checkIssues, ignoredIssueIds) {
            checkIssues.filterNot { it.id in ignoredIssueIds }
        }
        ModalBottomSheet(
            onDismissRequest = { showCheckSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            LanguageCheckSheet(
                strings = strings,
                uiLanguage = uiLanguage,
                isChecking = isChecking,
                issues = visibleIssues,
                onApply = { issue, replacement ->
                    val updated = AssameseGrammarChecker.applyIssue(uiState.committedText, issue, replacement)
                    onEditTranscript(updated)
                    scope.launch {
                        val refreshed = withContext(Dispatchers.Default) {
                            onRunGrammarCheck(updated)
                        }
                        checkIssues = refreshed
                    }
                },
                onIgnore = { issue ->
                    ignoredIssueIds = ignoredIssueIds + issue.id
                },
                onClose = { showCheckSheet = false },
            )
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            SettingsAndModelSheet(
                strings = strings,
                uiState = uiState,
                packsState = packsState,
                autoSave = autoSave,
                onSelectRecognitionLanguage = onSelectRecognitionLanguage,
                onImportEnglishPack = onImportEnglishPack,
                onImportTinyLid = onImportTinyLid,
                onRemoveEnglishPack = onRemoveEnglishPack,
                onRemoveTinyLid = onRemoveTinyLid,
                onToggleMode = onToggleMode,
                onUpdatePolish = onUpdatePolish,
                onToggleAutoSave = onToggleAutoSave,
                onPolishNow = {
                    onPolishNow()
                    scope.launch {
                        snackbarHostState.showSnackbar(strings.polishedToast, duration = SnackbarDuration.Short)
                    }
                },
                onClose = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    strings: AppStrings,
    uiLanguage: UiLanguage,
    onToggleLanguage: (UiLanguage) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        LanguageToggle(
            selected = uiLanguage,
            onSelect = onToggleLanguage,
        )

        Spacer(modifier = Modifier.width(4.dp))

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = strings.modelInfoTitle,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LanguageToggle(
    selected: UiLanguage,
    onSelect: (UiLanguage) -> Unit,
) {
    // Nested radius: 10 outer - 2 padding = 8 inner.
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            LangSegment("EN", selected == UiLanguage.ENGLISH) { onSelect(UiLanguage.ENGLISH) }
            LangSegment("অ", selected == UiLanguage.ASSAMESE) { onSelect(UiLanguage.ASSAMESE) }
        }
    }
}

@Composable
private fun LangSegment(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                fontSize = 13.sp,
            ),
            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TabStrip(
    activeTab: AppTab,
    strings: AppStrings,
    historyCount: Int,
    onSelectTab: (AppTab) -> Unit,
) {
    // Nested radius: 12 outer - 4 padding = 8 inner.
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            TabSegment(
                label = strings.tabDictate,
                isSelected = activeTab == AppTab.DICTATE,
                onClick = { onSelectTab(AppTab.DICTATE) },
                modifier = Modifier.weight(1f),
            )
            TabSegment(
                label = if (historyCount > 0) "${strings.tabHistory} ($historyCount)" else strings.tabHistory,
                isSelected = activeTab == AppTab.HISTORY,
                onClick = { onSelectTab(AppTab.HISTORY) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TabSegment(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusAndModeStrip(
    uiState: SpeechUiState,
    packsState: LanguagePacksState,
    strings: AppStrings,
    elapsedSeconds: Int,
    onCycleRecognitionLang: () -> Unit,
    onToggleMode: (DecodingMode) -> Unit,
    onImportAudio: () -> Unit,
) {
    val (statusLabel, dotColor) = when (uiState.phase) {
        EnginePhase.INITIALIZING, EnginePhase.EXTRACTING ->
            strings.statusPreparing to MaterialTheme.colorScheme.tertiary
        EnginePhase.LOADING ->
            strings.statusLoadingModel to MaterialTheme.colorScheme.tertiary
        EnginePhase.READY ->
            "${strings.statusReady} · ${strings.offlineBadge}" to MaterialTheme.colorScheme.primary
        EnginePhase.LISTENING -> {
            if (uiState.isDetectingLanguage) {
                strings.statusDetectingLang to MaterialTheme.colorScheme.tertiary
            } else {
                val mins = elapsedSeconds / 60
                val secs = elapsedSeconds % 60
                val timeStr = String.format(Locale.US, "%d:%02d", mins, secs)
                val langTag = if (packsState.hasEnglishPack && uiState.detectedLanguage != null) {
                    " · ${uiState.detectedLanguage.uppercase(Locale.US)}"
                } else {
                    ""
                }
                "${strings.statusListening}$langTag · $timeStr" to MaterialTheme.colorScheme.secondary
            }
        }
        EnginePhase.FINALIZING ->
            strings.statusFinalizing to MaterialTheme.colorScheme.tertiary
        EnginePhase.TRANSCRIBING_FILE ->
            (if (uiState.isDetectingLanguage) strings.statusDetectingLang else strings.statusTranscribingFile) to MaterialTheme.colorScheme.tertiary
        EnginePhase.ERROR ->
            strings.statusError to MaterialTheme.colorScheme.error
    }

    val isReady = uiState.phase == EnginePhase.READY
    val isFast = uiState.decodingMode == DecodingMode.FAST

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (packsState.hasEnglishPack) {
                val langLabel = when (uiState.recognitionLanguage) {
                    RecognitionLanguage.ASSAMESE -> strings.langAs
                    RecognitionLanguage.ENGLISH -> strings.langEn
                    RecognitionLanguage.AUTO -> strings.langAuto
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (uiState.recognitionLanguage != RecognitionLanguage.ASSAMESE) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = isReady, onClick = onCycleRecognitionLang),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = langLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (isReady) {
                                if (uiState.recognitionLanguage != RecognitionLanguage.ASSAMESE) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            QuietActionChip(
                icon = Icons.Outlined.AudioFile,
                label = strings.importAudio,
                enabled = isReady,
                highlighted = false,
                onClick = onImportAudio,
            )
            QuietActionChip(
                icon = Icons.Outlined.Speed,
                label = if (isFast) strings.modeFast else strings.modeAccurate,
                enabled = isReady,
                highlighted = isFast,
                onClick = { onToggleMode(if (isFast) DecodingMode.ACCURATE else DecodingMode.FAST) },
            )
        }
    }
}

@Composable
private fun QuietActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val bg = when {
        highlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun FileProgressBanner(
    fileName: String,
    progress: Float,
    cancelLabel: String,
    onCancel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$fileName · ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = cancelLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun TranscriptCanvas(
    uiState: SpeechUiState,
    strings: AppStrings,
    isListening: Boolean,
    isTranscribingFile: Boolean,
    onEditTranscript: (String) -> Unit,
    onCheckText: () -> Unit,
    onSave: () -> Unit,
    onExportTxt: () -> Unit,
    onExportSrt: () -> Unit,
    onClearWithUndo: () -> Unit,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(uiState.committedText, uiState.partialText) {
        if (isListening || isTranscribingFile) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val isActive = isListening || isTranscribingFile
    val borderColor = when {
        isListening -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
        isTranscribingFile -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                when {
                    !uiState.hasAnyText && !isActive -> {
                        EmptyTranscriptHint(
                            strings = strings,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    isActive || uiState.phase == EnginePhase.FINALIZING -> {
                        if (!uiState.hasAnyText) {
                            Text(
                                text = if (isTranscribingFile) strings.transcribingFileHint else strings.livePlaceholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        } else {
                            val primaryInk = MaterialTheme.colorScheme.onSurface
                            val partialInk = MaterialTheme.colorScheme.onSurfaceVariant
                            val annotated = buildAnnotatedString {
                                append(uiState.committedText)
                                if (uiState.partialText.isNotEmpty()) {
                                    if (uiState.partialNeedsSpace) append(' ')
                                    withStyle(SpanStyle(color = partialInk)) {
                                        append(uiState.partialText)
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyLarge,
                                color = primaryInk,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    else -> {
                        BasicTextField(
                            value = uiState.committedText,
                            onValueChange = onEditTranscript,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            if (uiState.hasAnyText || isActive) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val wc = remember(uiState.committedText) {
                        val trimmed = uiState.committedText.trim()
                        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
                    }
                    Text(
                        text = when {
                            isListening -> strings.recordingActiveHint
                            isTranscribingFile -> strings.transcribingFileHint
                            wc > 0 -> strings.wordCount(wc)
                            else -> strings.editHint
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isActive && uiState.committedText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FooterIconAction(Icons.Outlined.Spellcheck, strings.checkText, onCheckText)
                            FooterIconAction(Icons.Outlined.BookmarkAdd, strings.save, onSave)
                            FooterIconAction(Icons.Outlined.Description, strings.exportTxt, onExportTxt)
                            if (!uiState.lastSrtContent.isNullOrBlank()) {
                                FooterIconAction(Icons.Outlined.Subtitles, strings.exportSrt, onExportSrt)
                            }
                            FooterIconAction(Icons.Outlined.DeleteOutline, strings.clear, onClearWithUndo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FooterIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyTranscriptHint(
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "অ",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.tapToSpeakTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = strings.tapToSpeakHint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = strings.trySayingLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                strings.samplePhrase1,
                strings.samplePhrase2,
                strings.samplePhrase3,
            ).forEach { phrase ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = phrase,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalWaveform(
    level: Float,
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    // 5 symmetrical bars strictly driven by live mic RMS (static 4dp dots when idle).
    val weights = listOf(0.45f, 0.78f, 1.0f, 0.78f, 0.45f)
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        weights.forEach { w ->
            val targetDp = if (active) (4f + level * w * 12f).coerceIn(4f, 16f) else 4f
            val h by animateDpAsState(
                targetValue = targetDp.dp,
                animationSpec = tween(durationMillis = 120, easing = EaseOut),
                label = "waveBar",
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (active) color else color.copy(alpha = 0.25f)),
            )
        }
    }
}

@Composable
private fun BottomControlDock(
    strings: AppStrings,
    isListening: Boolean,
    isFinalizing: Boolean,
    isTranscribingFile: Boolean,
    isReady: Boolean,
    isBusyLoading: Boolean,
    hasText: Boolean,
    audioLevel: Float,
    onMicClick: () -> Unit,
    onCopyClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 120, easing = EaseOut),
        label = "micPressScale",
    )
    val cornerDp by animateDpAsState(
        targetValue = if (isListening) 24.dp else 36.dp,
        animationSpec = tween(durationMillis = 180, easing = EaseOut),
        label = "micCorner",
    )

    val canTapMic = isReady || isListening
    val isSpinner = isFinalizing || isBusyLoading || isTranscribingFile

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SecondaryDockAction(
                icon = Icons.Outlined.ContentCopy,
                label = strings.copy,
                enabled = hasText && !isListening && !isTranscribingFile,
                onClick = onCopyClick,
            )

            Surface(
                shape = RoundedCornerShape(cornerDp),
                color = when {
                    isListening -> MaterialTheme.colorScheme.secondary
                    canTapMic -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier
                    .size(72.dp)
                    .scale(pressScale)
                    .clip(RoundedCornerShape(cornerDp))
                    .clickable(
                        enabled = canTapMic,
                        interactionSource = interaction,
                        indication = null,
                        onClick = onMicClick,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = Pair(isListening, isSpinner),
                        transitionSpec = {
                            fadeIn(tween(140, easing = EaseOut)) togetherWith
                                fadeOut(tween(140, easing = EaseOut))
                        },
                        label = "micIcon",
                    ) { (listening, spinner) ->
                        when {
                            spinner -> {
                                CircularProgressIndicator(
                                    color = if (isFinalizing) {
                                        MaterialTheme.colorScheme.onSecondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            listening -> {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = strings.stopListening,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = strings.startListening,
                                    tint = if (canTapMic) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }
            }

            SecondaryDockAction(
                icon = Icons.Outlined.Share,
                label = strings.share,
                enabled = hasText && !isListening && !isTranscribingFile,
                onClick = onShareClick,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isListening) {
            SignalWaveform(
                level = audioLevel,
                active = true,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            Text(
                text = strings.startListening,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SecondaryDockAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val fg = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            },
        )
    }
}

@Composable
private fun ExtractingCard(
    strings: AppStrings,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings.extractingTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.extractingBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoadingModelCard(
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.statusLoadingModel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ErrorCard(
    strings: AppStrings,
    error: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings.statusError,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            if (!error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.retry)
            }
        }
    }
}

@Composable
private fun PermissionCard(
    strings: AppStrings,
    permanentlyDenied: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.MicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.permissionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (permanentlyDenied) strings.permissionDeniedHint else strings.permissionBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = if (permanentlyDenied) onOpenSettings else onGrant,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(if (permanentlyDenied) strings.openSettings else strings.grantPermission)
            }
        }
    }
}

@Composable
private fun SettingsAndModelSheet(
    strings: AppStrings,
    uiState: SpeechUiState,
    packsState: LanguagePacksState,
    autoSave: Boolean,
    onSelectRecognitionLanguage: (RecognitionLanguage) -> Unit,
    onImportEnglishPack: () -> Unit,
    onImportTinyLid: () -> Unit,
    onRemoveEnglishPack: () -> Unit,
    onRemoveTinyLid: () -> Unit,
    onToggleMode: (DecodingMode) -> Unit,
    onUpdatePolish: (PolishOptions) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onPolishNow: () -> Unit,
    onClose: () -> Unit,
) {
    val polish = uiState.polishOptions
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = strings.modelInfoTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.polishSectionTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))

        SwitchRow(strings.polishNormalizeRa, polish.normalizeRa) {
            onUpdatePolish(polish.copy(normalizeRa = it))
        }
        SwitchRow(strings.polishUseDari, polish.useDari) {
            onUpdatePolish(polish.copy(useDari = it))
        }
        SwitchRow(strings.polishPunctuation, polish.fixPunctuationSpacing) {
            onUpdatePolish(polish.copy(fixPunctuationSpacing = it))
        }
        SwitchRow(strings.autoSaveLabel, autoSave, onToggleAutoSave)

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.polishNumeralsLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(2.dp)) {
                listOf(
                    NumeralStyle.KEEP to strings.numeralKeep,
                    NumeralStyle.ASSAMESE to strings.numeralAssamese,
                    NumeralStyle.ASCII to strings.numeralAscii,
                ).forEach { (style, label) ->
                    val selected = polish.numeralStyle == style
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onUpdatePolish(polish.copy(numeralStyle = style)) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (uiState.committedText.isNotBlank() && uiState.phase == EnginePhase.READY) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onPolishNow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.polishNow)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.modeLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModeChoiceCard(
                title = strings.modeAccurate,
                desc = strings.modeAccurateDesc,
                selected = uiState.decodingMode == DecodingMode.ACCURATE,
                onClick = { onToggleMode(DecodingMode.ACCURATE) },
                modifier = Modifier.weight(1f),
            )
            ModeChoiceCard(
                title = strings.modeFast,
                desc = strings.modeFastDesc,
                selected = uiState.decodingMode == DecodingMode.FAST,
                onClick = { onToggleMode(DecodingMode.FAST) },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(16.dp))

        KeyboardSetupSection(strings = strings)

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(16.dp))

        LanguagePacksSection(
            strings = strings,
            packsState = packsState,
            selectedLanguage = uiState.recognitionLanguage,
            onSelectRecognitionLanguage = onSelectRecognitionLanguage,
            onImportEnglish = onImportEnglishPack,
            onImportLid = onImportTinyLid,
            onRemoveEnglish = onRemoveEnglishPack,
            onRemoveLid = onRemoveTinyLid,
        )

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(16.dp))

        InfoRow(strings.modelPackLabel, ModelExtractor.ASR_PACK_NAME)
        InfoRow(strings.modelLangLabel, strings.modelLangValue)
        InfoRow(
            strings.modelRuntimeLabel,
            if (uiState.engineVersion > 0) "TinyASR v${uiState.engineVersion} (${uiState.chunkMs} ms)" else "TinyASR",
        )
        InfoRow(strings.modelSizeLabel, strings.modelSizeValue)

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = strings.modelPrivacyNote,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onClose,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings.close)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageCheckSheet(
    strings: AppStrings,
    uiLanguage: UiLanguage,
    isChecking: Boolean,
    issues: List<GrammarIssue>,
    onApply: (GrammarIssue, String) -> Unit,
    onIgnore: (GrammarIssue) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = strings.checkSheetTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when {
                isChecking -> strings.checkingText
                issues.isEmpty() -> strings.noIssuesFound
                else -> strings.issuesCount(issues.size)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))

        when {
            isChecking -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            issues.isEmpty() -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = strings.noIssuesFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    issues.forEach { issue ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = issue.original,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { onIgnore(issue) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = strings.ignore,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = if (uiLanguage == UiLanguage.ASSAMESE) issue.noteAs else issue.noteEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    issue.suggestions.forEach { replacement ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onApply(issue, replacement) },
                                        ) {
                                            Text(
                                                text = replacement,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onClose,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings.close)
        }
    }
}

@Composable
private fun KeyboardSetupSection(strings: AppStrings) {
    val context = LocalContext.current
    val imm = remember { context.getSystemService(InputMethodManager::class.java) }
    val isEnabled = remember(context) {
        imm.enabledInputMethodList.any { it.packageName == context.packageName }
    }

    Text(
        text = strings.keyboardSectionTitle,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = if (isEnabled) strings.keyboardEnabledLabel else strings.keyboardNotEnabledLabel,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.enableKeyboard, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = { imm.showInputMethodPicker() },
            enabled = isEnabled,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(strings.chooseKeyboard, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LanguagePacksSection(
    strings: AppStrings,
    packsState: LanguagePacksState,
    selectedLanguage: RecognitionLanguage,
    onSelectRecognitionLanguage: (RecognitionLanguage) -> Unit,
    onImportEnglish: () -> Unit,
    onImportLid: () -> Unit,
    onRemoveEnglish: () -> Unit,
    onRemoveLid: () -> Unit,
) {
    val context = LocalContext.current
    fun openUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    Text(
        text = strings.packsSectionTitle,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = strings.packsSectionHint,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (packsState.isImporting) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.packImporting,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Assamese (bundled)
    PackRow(
        title = strings.packAssameseName,
        subtitle = strings.packBundled,
        installed = true,
        canRemove = false,
        strings = strings,
        onDownload = {},
        onImport = {},
        onRemove = {},
    )
    Spacer(modifier = Modifier.height(8.dp))

    // English (optional offline import)
    val enSub = if (packsState.hasEnglishPack) {
        "${strings.packInstalled} · ${String.format(Locale.US, "%.1f MiB", packsState.englishBytes / 1_048_576f)}"
    } else {
        strings.packEnglishHint
    }
    PackRow(
        title = strings.packEnglishName,
        subtitle = enSub,
        installed = packsState.hasEnglishPack,
        canRemove = true,
        strings = strings,
        onDownload = { openUrl(LanguagePackManager.ENGLISH_DOWNLOAD_URL) },
        onImport = onImportEnglish,
        onRemove = onRemoveEnglish,
    )
    Spacer(modifier = Modifier.height(8.dp))

    // tinylid (optional offline auto-detect)
    val lidSub = if (packsState.hasTinyLid) {
        "${strings.packInstalled} · ${String.format(Locale.US, "%.1f MiB", packsState.tinyLidBytes / 1_048_576f)}"
    } else {
        strings.packLidHint
    }
    PackRow(
        title = strings.packLidName,
        subtitle = lidSub,
        installed = packsState.hasTinyLid,
        canRemove = true,
        strings = strings,
        onDownload = { openUrl(LanguagePackManager.TINYLID_DOWNLOAD_URL) },
        onImport = onImportLid,
        onRemove = onRemoveLid,
    )

    if (packsState.hasEnglishPack) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(2.dp)) {
                val options = buildList {
                    add(RecognitionLanguage.ASSAMESE to strings.langAs)
                    add(RecognitionLanguage.ENGLISH to strings.langEn)
                    if (packsState.hasTinyLid) add(RecognitionLanguage.AUTO to strings.langAuto)
                }
                options.forEach { (lang, label) ->
                    val selected = selectedLanguage == lang
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectRecognitionLanguage(lang) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackRow(
    title: String,
    subtitle: String,
    installed: Boolean,
    canRemove: Boolean,
    strings: AppStrings,
    onDownload: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (installed && !canRemove) {
                    Text(
                        text = strings.packBundled,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (installed && canRemove) {
                    TextButton(
                        onClick = onRemove,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = strings.packRemove,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!installed) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDownload,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(strings.packDownload, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onImport,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(strings.packImport, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ModeChoiceCard(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
