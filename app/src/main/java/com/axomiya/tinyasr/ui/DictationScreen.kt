package com.axomiya.tinyasr.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axomiya.tinyasr.asr.DecodingMode
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.asr.ModelExtractor
import com.axomiya.tinyasr.asr.NumeralStyle
import com.axomiya.tinyasr.asr.PolishOptions
import com.axomiya.tinyasr.asr.SpeechUiState
import com.axomiya.tinyasr.data.TranscriptRecord
import com.axomiya.tinyasr.i18n.AppStrings
import com.axomiya.tinyasr.i18n.UiLanguage
import kotlinx.coroutines.launch

enum class AppTab {
    DICTATE,
    HISTORY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictationScreen(
    uiState: SpeechUiState,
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
    onToggleMode: (DecodingMode) -> Unit,
    onUpdatePolish: (PolishOptions) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onPolishNow: () -> Unit,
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
    var showInfoSheet by remember { mutableStateOf(false) }

    val isListening = uiState.phase == EnginePhase.LISTENING
    val isFinalizing = uiState.phase == EnginePhase.FINALIZING
    val isTranscribingFile = uiState.phase == EnginePhase.TRANSCRIBING_FILE
    val isBusyLoading = uiState.phase == EnginePhase.INITIALIZING ||
        uiState.phase == EnginePhase.EXTRACTING ||
        uiState.phase == EnginePhase.LOADING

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
                onOpenInfo = { showInfoSheet = true },
            )

            Spacer(modifier = Modifier.height(12.dp))

            TabStrip(
                activeTab = activeTab,
                strings = strings,
                historyCount = records.size,
                onSelectTab = onSelectTab,
            )

            Spacer(modifier = Modifier.height(12.dp))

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
                Spacer(modifier = Modifier.height(8.dp))
            } else {
                StatusAndModeStrip(
                    uiState = uiState,
                    strings = strings,
                    onToggleMode = onToggleMode,
                    onImportAudio = onImportAudio,
                )

                if (isTranscribingFile) {
                    Spacer(modifier = Modifier.height(10.dp))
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
                                    val title = uiState.committedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(30) ?: "transcript"
                                    onExportTxt(title, uiState.committedText.trim())
                                },
                                onExportSrt = {
                                    val srt = uiState.lastSrtContent ?: return@TranscriptCanvas
                                    val title = uiState.committedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(30) ?: "subtitles"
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

                Spacer(modifier = Modifier.height(14.dp))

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

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showInfoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            SettingsAndModelSheet(
                strings = strings,
                uiState = uiState,
                autoSave = autoSave,
                onToggleMode = onToggleMode,
                onUpdatePolish = onUpdatePolish,
                onToggleAutoSave = onToggleAutoSave,
                onPolishNow = {
                    onPolishNow()
                    scope.launch {
                        snackbarHostState.showSnackbar(strings.polishedToast, duration = SnackbarDuration.Short)
                    }
                },
                onClose = { showInfoSheet = false },
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    strings: AppStrings,
    uiLanguage: UiLanguage,
    onToggleLanguage: (UiLanguage) -> Unit,
    onOpenInfo: () -> Unit,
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

        Spacer(modifier = Modifier.width(8.dp))

        LanguageTogglePill(
            selected = uiLanguage,
            onSelect = onToggleLanguage,
        )

        Spacer(modifier = Modifier.width(2.dp))

        IconButton(onClick = onOpenInfo) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = strings.modelInfoTitle,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TabStrip(
    activeTab: AppTab,
    strings: AppStrings,
    historyCount: Int,
    onSelectTab: (AppTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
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
        shape = RoundedCornerShape(11.dp),
        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (isSelected) 1.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
        )
    }
}

@Composable
private fun LanguageTogglePill(
    selected: UiLanguage,
    onSelect: (UiLanguage) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            LangSegment(
                label = "EN",
                isSelected = selected == UiLanguage.ENGLISH,
                onClick = { onSelect(UiLanguage.ENGLISH) },
            )
            LangSegment(
                label = "অ",
                isSelected = selected == UiLanguage.ASSAMESE,
                onClick = { onSelect(UiLanguage.ASSAMESE) },
            )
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
        shape = RoundedCornerShape(999.dp),
        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (isSelected) 1.dp else 0.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun StatusAndModeStrip(
    uiState: SpeechUiState,
    strings: AppStrings,
    onToggleMode: (DecodingMode) -> Unit,
    onImportAudio: () -> Unit,
) {
    val (statusText, dotColor) = when (uiState.phase) {
        EnginePhase.INITIALIZING, EnginePhase.EXTRACTING ->
            strings.statusPreparing to MaterialTheme.colorScheme.tertiary
        EnginePhase.LOADING ->
            strings.statusLoadingModel to MaterialTheme.colorScheme.tertiary
        EnginePhase.READY ->
            strings.statusReady to MaterialTheme.colorScheme.primary
        EnginePhase.LISTENING ->
            strings.statusListening to MaterialTheme.colorScheme.secondary
        EnginePhase.FINALIZING ->
            strings.statusFinalizing to MaterialTheme.colorScheme.tertiary
        EnginePhase.TRANSCRIBING_FILE ->
            strings.statusTranscribingFile to MaterialTheme.colorScheme.tertiary
        EnginePhase.ERROR ->
            strings.statusError to MaterialTheme.colorScheme.error
    }

    val isReady = uiState.phase == EnginePhase.READY
    val isFast = uiState.decodingMode == DecodingMode.FAST

    Row(
        modifier = Modifier.fillMaxWidth(),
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
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = strings.offlineBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = isReady, onClick = onImportAudio),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = strings.importAudio,
                        tint = if (isReady) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.importAudio,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isReady) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isFast) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = isReady) {
                        onToggleMode(if (isFast) DecodingMode.ACCURATE else DecodingMode.FAST)
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = if (isFast) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isFast) strings.modeFast else strings.modeAccurate,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFast) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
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
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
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
                    Text(cancelLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface,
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
    val borderColor = if (isListening) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    } else if (isTranscribingFile) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 1.dp,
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
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        } else {
                            val primaryInk = MaterialTheme.colorScheme.onSurface
                            val partialInk = MaterialTheme.colorScheme.onSurfaceVariant
                            val annotated = buildAnnotatedString {
                                append(uiState.committedText)
                                if (uiState.partialText.isNotEmpty()) {
                                    if (uiState.partialNeedsSpace) append(' ')
                                    withStyle(
                                        SpanStyle(
                                            color = partialInk,
                                            fontStyle = FontStyle.Italic,
                                        )
                                    ) {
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val wc = remember(uiState.committedText) {
                        val trimmed = uiState.committedText.trim()
                        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
                    }
                    Text(
                        text = if (isListening) {
                            strings.recordingActiveHint
                        } else if (isTranscribingFile) {
                            strings.transcribingFileHint
                        } else if (wc > 0) {
                            strings.wordCount(wc)
                        } else {
                            strings.editHint
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isActive && uiState.committedText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onSave,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = strings.save,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            IconButton(
                                onClick = onExportTxt,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = strings.exportTxt,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (!uiState.lastSrtContent.isNullOrBlank()) {
                                IconButton(
                                    onClick = onExportSrt,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Subtitles,
                                        contentDescription = strings.exportSrt,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClearWithUndo,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.clear,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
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
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "অ",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = strings.tapToSpeakTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = strings.tapToSpeakHint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = strings.trySayingLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )

        Spacer(modifier = Modifier.height(10.dp))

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
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = phrase,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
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
    val ringScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (audioLevel * 0.42f) else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "micRingScale",
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (isListening) (0.16f + audioLevel * 0.28f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "micRingAlpha",
    )
    val cornerDp by animateDpAsState(
        targetValue = if (isListening) 26.dp else 40.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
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
                icon = Icons.Rounded.ContentCopy,
                label = strings.copy,
                enabled = hasText && !isListening && !isTranscribingFile,
                onClick = onCopyClick,
            )

            Box(
                modifier = Modifier.size(100.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = ringAlpha)),
                )

                Surface(
                    shape = RoundedCornerShape(cornerDp),
                    color = when {
                        isListening -> MaterialTheme.colorScheme.secondary
                        canTapMic -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shadowElevation = if (canTapMic) 4.dp else 0.dp,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(RoundedCornerShape(cornerDp))
                        .clickable(enabled = canTapMic, onClick = onMicClick),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = Pair(isListening, isSpinner),
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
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
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                listening -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = strings.stopListening,
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = strings.startListening,
                                        tint = if (canTapMic) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SecondaryDockAction(
                icon = Icons.Rounded.Share,
                label = strings.share,
                enabled = hasText && !isListening && !isTranscribingFile,
                onClick = onShareClick,
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = if (isListening) strings.stopListening else strings.startListening,
            style = MaterialTheme.typography.labelMedium,
            color = if (isListening) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun SecondaryDockAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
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
                    tint = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.size(21.dp),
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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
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
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp),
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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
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
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(28.dp),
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
    autoSave: Boolean,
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
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = strings.modelInfoTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = strings.polishSectionTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))

        SwitchRow(
            label = strings.polishNormalizeRa,
            checked = polish.normalizeRa,
            onCheckedChange = { onUpdatePolish(polish.copy(normalizeRa = it)) },
        )
        SwitchRow(
            label = strings.polishUseDari,
            checked = polish.useDari,
            onCheckedChange = { onUpdatePolish(polish.copy(useDari = it)) },
        )
        SwitchRow(
            label = strings.polishPunctuation,
            checked = polish.fixPunctuationSpacing,
            onCheckedChange = { onUpdatePolish(polish.copy(fixPunctuationSpacing = it)) },
        )
        SwitchRow(
            label = strings.autoSaveLabel,
            checked = autoSave,
            onCheckedChange = onToggleAutoSave,
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.polishNumeralsLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                NumeralStyle.KEEP to strings.numeralKeep,
                NumeralStyle.ASSAMESE to strings.numeralAssamese,
                NumeralStyle.ASCII to strings.numeralAscii,
            ).forEach { (style, label) ->
                val selected = polish.numeralStyle == style
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onUpdatePolish(polish.copy(numeralStyle = style)) },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }

        if (uiState.committedText.isNotBlank() && uiState.phase == EnginePhase.READY) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPolishNow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.polishNow)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = strings.modeLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(14.dp))

        KeyboardSetupSection(strings = strings)

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(12.dp))

        InfoRow(strings.modelPackLabel, ModelExtractor.ASR_PACK_NAME)
        InfoRow(strings.modelLangLabel, strings.modelLangValue)
        InfoRow(
            strings.modelRuntimeLabel,
            if (uiState.engineVersion > 0) "TinyASR v${uiState.engineVersion} (${uiState.chunkMs} ms)" else "TinyASR",
        )
        InfoRow(strings.modelSizeLabel, strings.modelSizeValue)

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = strings.modelPrivacyNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(14.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onClose,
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
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Rounded.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(strings.enableKeyboard, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = { imm.showInputMethodPicker() },
            enabled = isEnabled,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(strings.chooseKeyboard, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
